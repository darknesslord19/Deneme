package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

final class EditorView extends View {
    Page page;
    Layer selected;
    Runnable onChange = () -> {};
    boolean grid;
    boolean editing;                      // a shape is being set up: a quieter dashed frame
    private float scale = 1, left, top, downX, downY, startX, startY, startW, startH;
    private boolean moving, saved, held;
    // a rectangle dragged from an empty spot picks everything it touches
    java.util.function.BooleanSupplier bandAllowed = () -> true;
    private final android.graphics.RectF band = new android.graphics.RectF();
    private boolean waiting, banding;
    private SmartGrid.Result found;
    private int handle = 0;             // 0 none, 1 corner, 2 width, 3 height, 4 rotate
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d = getResources().getDisplayMetrics().density;

    /** What the editor needs to know about lettering. */
    interface Lettering {
        float size(Layer l);
        void width(Layer l, float size, float width);
    }
    Lettering text;
    java.util.ArrayList<Layer> multi;             // null unless several layers are being chosen
    private final java.util.HashMap<Layer, float[]> from = new java.util.HashMap<>();
    private Layer under;
    private float startSize;

    EditorView(Context c, Page page) {
        super(c);
        this.page = page;
        SmartGrid.load(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null); // blur masks need it
    }

    @Override protected void onDraw(Canvas c) {
        drawEditor(c);
        drawEcho(c);
        drawCursor(c);
        if (multi != null && !multi.isEmpty()) {
            line(0xFF3B82F6, 1.5f);
            android.graphics.RectF all = around(multi);
            all.inset(-4 * d, -4 * d);
            c.drawRect(all, paint);
        }
        if (banding) {
            Paint fill = new Paint();
            fill.setColor(0x223B82F6);
            c.drawRect(band, fill);
            line(0xFF3B82F6, 1.5f);
            paint.setPathEffect(new DashPathEffect(new float[]{6 * d, 4 * d}, 0));
            c.drawRect(band, paint);
            paint.setPathEffect(null);
        }
    }

    Layer echoOf;                         // while set, the far end of its Blend can be dragged
    Runnable echoMoved;
    private boolean echoDrag;
    boolean frozen;                       // the AI is placing layers: fingers are ignored
    float[] cursor, box;                  // its pointer and the frame it is pulling, in page pixels
    Layer shadowOf;                       // while set, a finger on the canvas drags this layer's shadow
    private float shadowX, shadowY, shadowFromX, shadowFromY;

    int guide;                            // edge margin shown as a dashed frame while placing a layer

    private void drawEcho(Canvas c) {
        if (echoOf == null || !page.layers.contains(echoOf) || echoOf.echo.isEmpty()) return;
        Echo.Set v = Echo.Set.of(echoOf.echo);
        float x = sx(echoOf.cx), y = sy(echoOf.cy), ex = sx(echoOf.cx + v.endX(echoOf)), ey = sy(echoOf.cy + v.endY(echoOf));
        line(0xFF6EA8FF, 2);
        c.drawLine(x, y, ex, ey, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF6EA8FF);
        c.drawCircle(ex, ey, 9 * d, paint);
        line(Color.WHITE, 2);
        c.drawCircle(ex, ey, 9 * d, paint);
    }

    private void drawCursor(Canvas c) {
        if (cursor == null) return;
        if (box != null) {
            android.graphics.RectF r = new android.graphics.RectF(sx(box[0]), sy(box[1]), sx(box[2]), sy(box[3]));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x222F8CFF);
            c.drawRect(r, paint);
            line(0xFF2F8CFF, 1.5f);
            c.drawRect(r, paint);
        }
        float x = sx(cursor[0]), y = sy(cursor[1]);
        android.graphics.Path arrow = new android.graphics.Path();
        float[][] points = {{0, 0}, {0, 19}, {5, 14.5f}, {8.5f, 22}, {12.5f, 20}, {9, 13}, {15, 13}};
        for (int i = 0; i < points.length; i++) {
            if (i == 0) arrow.moveTo(x, y);
            else arrow.lineTo(x + points[i][0] * d, y + points[i][1] * d);
        }
        arrow.close();
        line(Color.WHITE, 2.5f);
        c.drawPath(arrow, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.ACCENT);
        c.drawPath(arrow, paint);
        paint.setTextSize(11 * d);
        paint.setTextAlign(Paint.Align.LEFT);
        float wide = paint.measureText("DesignLab AI");
        c.drawRoundRect(x + 12 * d, y + 22 * d, x + 28 * d + wide, y + 41 * d, 10 * d, 10 * d, paint);
        paint.setColor(Ui.ON);
        c.drawText("DesignLab AI", x + 20 * d, y + 35.5f * d, paint);
    }

    private void drawEditor(Canvas c) {
        scale = Math.min((getWidth() - 6 * d) / page.w, (getHeight() - 6 * d) / page.h);
        float wide = page.w * scale, tall = page.h * scale;
        left = (getWidth() - wide) / 2;
        top = (getHeight() - tall) / 2;
        c.save();
        c.translate(left, top);
        c.clipRect(0, 0, wide, tall);
        if (page.bg == null) checker(c, wide, tall);
        c.scale(scale, scale);
        Render.background(c, page.bg, page.w, page.h);
        Render.layers(c, page.layers, scale);
        c.restore();
        if (grid) SmartGrid.overlay(c, left, top, scale, page.w, page.h, d);
        if (guide > 0) {
            float in = guide * scale;
            line(0x883B82F6, 1);
            paint.setPathEffect(new DashPathEffect(new float[]{4 * d, 3 * d}, 0));
            c.drawRect(left + in, top + in, left + wide - in, top + tall - in, paint);
            paint.setPathEffect(null);
        }
        if (multi != null) {
            line(0xFF3B82F6, 1.5f);
            paint.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
            for (Layer l : multi) {
                c.save();
                c.rotate(l.angle, sx(l.cx), sy(l.cy));
                c.drawRect(sx(l.cx - l.w / 2), sy(l.cy - l.h / 2), sx(l.cx + l.w / 2), sy(l.cy + l.h / 2), paint);
                c.restore();
            }
            paint.setPathEffect(null);
            return;
        }
        if (selected == null) return;
        float x = sx(selected.cx), y = sy(selected.cy), w = selected.w * scale / 2 + pad(), h = selected.h * scale / 2 + pad();
        if (moving) {
            SmartGrid.result(c, found, left, top, scale, page.w, page.h, d);
            margins(c);
        }
        c.save();
        c.rotate(selected.angle, x, y);
        if (editing) {
            line(0xFF6B6F78, 1.2f);
            paint.setPathEffect(new DashPathEffect(new float[]{6 * d, 5 * d}, 0));
            c.drawRect(x - w, y - h, x + w, y + h, paint);
            paint.setPathEffect(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF55585F);
            for (int i = -1; i <= 1; i++)
                for (int j = -1; j <= 1; j++)
                    if (i != 0 || j != 0) c.drawCircle(x + i * w, y + j * h, (i != 0 && j != 0 ? 6 : 4) * d, paint);
            c.restore();
            return;
        }
        line(0xCCFFFFFF, 1.5f);
        c.drawRect(x - w, y - h, x + w, y + h, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShadowLayer(3 * d, 0, d, 0x66000000);
        boolean words = selected.shape.equals("text");
        if (words) {
            c.drawCircle(x - w, y + h, 7.5f * d, paint);
            c.drawCircle(x + w, y, 7.5f * d, paint);
        } else for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++)
                if ((i != 0 && j != 0) || (i != 0 && j == 0 && (h > 30 * d || (selected.shape.equals("text") && w > 30 * d)))
                        || (i == 0 && j != 0 && w > 30 * d && !selected.shape.equals("text")))
                    c.drawCircle(x + i * w, y + j * h, (i != 0 && j != 0 ? (Math.min(w, h) < 30 * d ? 5 : 7.5f) : 4) * d, paint);
        line(Color.WHITE, 2.5f);
        c.drawArc(x - 11 * d, y + h + 6 * d, x + 11 * d, y + h + 24 * d, 25, 130, false, paint);
        paint.clearShadowLayer();
        c.restore();
    }

    /** A tap adds or drops a layer; a drag moves all chosen ones together. */
    private android.graphics.RectF shown(Layer l) {
        double a = Math.toRadians(l.angle);
        float cos = (float) Math.abs(Math.cos(a)), sin = (float) Math.abs(Math.sin(a));
        float wide = (l.w * cos + l.h * sin) / 2, tall = (l.w * sin + l.h * cos) / 2;
        return new android.graphics.RectF(sx(l.cx - wide), sy(l.cy - tall), sx(l.cx + wide), sy(l.cy + tall));
    }

    private android.graphics.RectF around(java.util.List<Layer> chosen) {
        android.graphics.RectF all = new android.graphics.RectF();
        for (Layer l : chosen) all.union(shown(l));
        return all;
    }

    /** Returns true while the finger is drawing the rectangle. */
    private boolean drawBand(float x, float y) {
        if (!banding && Math.hypot(x - downX, y - downY) < 8 * d) return false;
        banding = true;
        band.set(Math.min(downX, x), Math.min(downY, y), Math.max(downX, x), Math.max(downY, y));
        invalidate();
        return true;
    }

    private void takeBand() {
        java.util.ArrayList<Layer> in = new java.util.ArrayList<>();
        for (Layer l : page.layers)
            if (l.visible && !l.locked && !l.backdrop && !ground(l) && android.graphics.RectF.intersects(band, shown(l))) in.add(l);
        for (Layer l : page.layers)                       // a group is taken whole
            if (!in.contains(l) && l.group != 0 && !l.locked)
                for (Layer other : new java.util.ArrayList<>(in))
                    if (other.group == l.group) { in.add(l); break; }
        banding = waiting = false;
        multi = in.size() > 1 ? in : null;
        selected = in.size() == 1 ? in.get(0) : null;
        onChange.run();
        invalidate();
    }

    private boolean several(MotionEvent e, float x, float y) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            saved = false;
            under = null;
            for (int i = page.layers.size() - 1; i >= 0 && under == null; i--) {
                Layer l = page.layers.get(i);
                if (l.visible && !l.backdrop && hit(l, x, y)) under = l;
            }
            if (under != null && ground(under) && !multi.contains(under)) under = null;
            waiting = under == null && !around(multi).contains(x, y);
            banding = false;
            from.clear();
            for (Layer l : multi) from.put(l, new float[]{l.cx, l.cy});
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            if (waiting) { drawBand(x, y); return true; }
            if (!saved && Math.hypot(x - downX, y - downY) < 6 * d) return true;
            if (!saved) { page.snapshot(); saved = true; }
            for (Layer l : multi) {
                float[] at = from.get(l);
                if (at == null || l.locked) continue;
                l.cx = at[0] + (x - downX) / scale;
                l.cy = at[1] + (y - downY) / scale;
            }
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            if (waiting) {
                if (banding) takeBand();
                else { waiting = false; multi = null; onChange.run(); invalidate(); }     // a tap outside lets go
                return true;
            }
            if (!saved && under != null) {
                if (!multi.remove(under)) multi.add(under);
                onChange.run();
            } else if (saved) onChange.run();
        }
        invalidate();
        return true;
    }

    /** Blue lines from the layer to the four edges, each with its length in canvas pixels. */
    /**
     * The room left to the canvas edges while a layer is dragged. Each direction is judged alone: equal on both sides
     * turns it the guide colour with a dashed line through the layer, otherwise it shows in the distance colour.
     */
    private void margins(Canvas c) {
        if (!SmartGrid.on("distances")) return;
        SmartGrid.Box m = box(selected, selected.cx, selected.cy);
        float l = m.l(), r = page.w - m.r(), t = m.t(), u = page.h - m.b();
        boolean across = Math.abs(l - r) < 1, down = Math.abs(t - u) < 1;
        int centred = SmartGrid.num("guideColor"), off = SmartGrid.num("distanceColor");
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeWidth(1.2f * d);
        p.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
        p.setColor(centred);
        if (across) c.drawLine(sx(m.cx), sy(0), sx(m.cx), sy(page.h), p);     // centred left to right
        if (down) c.drawLine(sx(0), sy(m.cy), sx(page.w), sy(m.cy), p);       // level top and bottom
        p.setPathEffect(null);
        span(c, p, across ? centred : off, 0, m.cy, m.l(), m.cy, l, !down);
        span(c, p, across ? centred : off, m.r(), m.cy, page.w, m.cy, r, !down);
        span(c, p, down ? centred : off, m.cx, 0, m.cx, m.t(), t, !across);
        span(c, p, down ? centred : off, m.cx, m.b(), m.cx, page.h, u, !across);
    }

    /** One distance: a line with end ticks (left out where the dashed line already runs) and its number. */
    private void span(Canvas c, Paint p, int color, float x1, float y1, float x2, float y2, float length, boolean solid) {
        if (length < 1) return;
        float ax = sx(x1), ay = sy(y1), bx = sx(x2), by = sy(y2), tick = 4 * d;
        boolean flat = y1 == y2;
        p.setColor(color);
        if (solid) c.drawLine(ax, ay, bx, by, p);
        float ex = flat ? 0 : tick, ey = flat ? tick : 0;
        if (x1 == 0 && flat || y1 == 0 && !flat) c.drawLine(ax - ex, ay - ey, ax + ex, ay + ey, p);
        else c.drawLine(bx - ex, by - ey, bx + ex, by + ey, p);
        String words = String.valueOf(Math.round(length));
        float size = SmartGrid.num("textSize") / 10f * d;
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        float mx = (ax + bx) / 2, my = (ay + by) / 2, half = p.measureText(words) / 2 + 5 * d;
        c.drawRoundRect(mx - half, my - size * .8f, mx + half, my + size * .8f, 4 * d, 4 * d, p);
        p.setColor(color == 0xFFFFFFFF || color == 0xFFFDE943 ? Color.BLACK : Color.WHITE);
        c.drawText(words, mx, my + size * .36f, p);
    }

    private boolean ground(Layer l) { return l.w >= page.w - 1 && l.h >= page.h - 1; }

    private float pad() { return selected.shape.equals("text") ? 10 * d : 0; }

    /** Which handle is under the finger, worked out in the layer's own rotated frame. */
    private int handleAt(float px, float py) {
        if (selected == null || selected.locked) return 0;
        double a = Math.toRadians(-selected.angle);
        float dx = px - sx(selected.cx), dy = py - sy(selected.cy);
        float x = (float) (dx * Math.cos(a) - dy * Math.sin(a)), y = (float) (dx * Math.sin(a) + dy * Math.cos(a));
        float w = selected.w * scale / 2 + pad(), h = selected.h * scale / 2 + pad();
        if (Math.hypot(x, y - h - 22 * d) < 18 * d) return 4;
        // the inner part of the box (and all of a tiny one) always moves the layer
        if (Math.abs(x) < Math.max(w - 14 * d, w * .65f) && Math.abs(y) < Math.max(h - 14 * d, h * .65f)) return 0;
        float reach = 20 * d;
        if (selected.shape.equals("text")) {
            if (Math.hypot(x + w, y - h) < reach) return 1;
            if (Math.hypot(x - w, y) < reach) return 2;
            return 0;
        }
        if (Math.hypot(Math.abs(x) - w, Math.abs(y) - h) < reach) return 1;
        if (w > 30 * d || h > 30 * d) {
            if (h > 30 * d || selected.shape.equals("text")) if (Math.hypot(Math.abs(x) - w, y) < reach) return 2;
            if (w > 30 * d && !selected.shape.equals("text")) if (Math.hypot(x, Math.abs(y) - h) < reach) return 3;
        }
        return 0;
    }

    /** Moves the chosen layer to (cx, cy), or to the nearest thing it lines up with. */
    private void place(float cx, float cy) {
        java.util.ArrayList<SmartGrid.Box> others = new java.util.ArrayList<>();
        for (Layer l : page.layers)
            if (l != selected && l.visible && (selected.group == 0 || l.group != selected.group)) others.add(box(l, l.cx, l.cy));
        float reach = (1.5f + SmartGrid.num("strength") * .9f) * d / scale;
        found = SmartGrid.snap(box(selected, cx, cy), others, page.w, page.h, reach, grid);
        // the middle of the canvas always catches, each direction by itself
        if (Math.abs(found.cx - page.w / 2f) <= reach) found.cx = page.w / 2f;
        if (Math.abs(found.cy - page.h / 2f) <= reach) found.cy = page.h / 2f;
        selected.cx = found.cx;
        selected.cy = found.cy;
    }

    /** The upright box around a turned layer. */
    private static SmartGrid.Box box(Layer l, float cx, float cy) {
        double a = Math.toRadians(l.angle);
        float cos = (float) Math.abs(Math.cos(a)), sin = (float) Math.abs(Math.sin(a));
        return new SmartGrid.Box(cx, cy, l.w * cos + l.h * sin, l.w * sin + l.h * cos);
    }

    private void line(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width * d);
        paint.setColor(color);
    }

    private void checker(Canvas c, float wide, float tall) {
        Paint p = new Paint();
        float s = 8 * d;
        for (int i = 0; i * s < wide; i++)
            for (int j = 0; j * s < tall; j++) {
                p.setColor((i + j) % 2 == 0 ? Color.WHITE : 0xFFDDDDDD);
                c.drawRect(i * s, j * s, (i + 1) * s, (j + 1) * s, p);
            }
    }

    private float sx(float v) { return left + v * scale; }
    private float sy(float v) { return top + v * scale; }

    private boolean hit(Layer l, float x, float y) {
        double turn = Math.toRadians(-l.angle);
        float dx = x - sx(l.cx), dy = y - sy(l.cy);
        float lx = (float) (dx * Math.cos(turn) - dy * Math.sin(turn)), ly = (float) (dx * Math.sin(turn) + dy * Math.cos(turn));
        if (!(Math.abs(lx) <= Math.max(l.w * scale / 2, 18 * d) && Math.abs(ly) <= Math.max(l.h * scale / 2, 18 * d))) return false;
        if (l.image == null || !ground(l)) return true;
        // on a canvas-sized picture only what is painted can be touched, so a clear layer does not cover the rest
        int px = (int) ((lx / scale / l.w + .5f) * l.image.getWidth()), py = (int) ((ly / scale / l.h + .5f) * l.image.getHeight());
        return px >= 0 && py >= 0 && px < l.image.getWidth() && py < l.image.getHeight() && l.image.getPixel(px, py) >>> 24 > 16;
    }

    /** The box of the chosen layer on screen, or null while there is nothing to hang a menu on. */
    android.graphics.RectF resting() {
        Layer l = selected;
        if (l == null || !l.visible || multi != null || frozen || echoOf != null || shadowOf != null
                || held && (saved || banding) || !page.layers.contains(l)) return null;
        SmartGrid.Box b = box(l, l.cx, l.cy);
        return new android.graphics.RectF(sx(l.cx - b.w / 2), sy(l.cy - b.h / 2), sx(l.cx + b.w / 2), sy(l.cy + b.h / 2));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (frozen) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { held = true; saved = false; }
        else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            held = false;
            postInvalidate();                                   // one more frame, so the menu comes back
        }
        if (echoOf != null && page.layers.contains(echoOf) && !echoOf.echo.isEmpty()) {
            Echo.Set v = Echo.Set.of(echoOf.echo);
            int what = e.getActionMasked();
            if (what == MotionEvent.ACTION_DOWN)
                echoDrag = Math.hypot(e.getX() - sx(echoOf.cx + v.endX(echoOf)), e.getY() - sy(echoOf.cy + v.endY(echoOf))) < 26 * d;
            if (echoDrag) {
                if (what == MotionEvent.ACTION_MOVE) {
                    v.dx = Math.max(-150, Math.min(150, Math.round(((e.getX() - left) / scale - echoOf.cx) / echoOf.w * 100)));
                    v.dy = Math.max(-150, Math.min(150, Math.round(((e.getY() - top) / scale - echoOf.cy) / (echoOf.h * 3) * 100)));
                    echoOf.echo = v.save();
                    invalidate();
                } else if (what != MotionEvent.ACTION_DOWN) {
                    echoDrag = false;
                    if (echoMoved != null) echoMoved.run();
                }
                return true;
            }
        }
        if (shadowOf != null && page.layers.contains(shadowOf)) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                shadowX = e.getX(); shadowY = e.getY(); shadowFromX = shadowOf.dx; shadowFromY = shadowOf.dy;
                page.snapshot();
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                double a = Math.toRadians(-shadowOf.angle);      // the offset turns with the layer
                float mx = (e.getX() - shadowX) / scale, my = (e.getY() - shadowY) / scale;
                shadowOf.shadow = true;
                shadowOf.dx = Math.max(-80, Math.min(80, Math.round(shadowFromX + (float) (mx * Math.cos(a) - my * Math.sin(a)))));
                shadowOf.dy = Math.max(-80, Math.min(80, Math.round(shadowFromY + (float) (mx * Math.sin(a) + my * Math.cos(a)))));
                invalidate();
            }
            return true;
        }
        float x = e.getX(), y = e.getY();
        if (multi != null) return several(e, x, y);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                handle = handleAt(x, y);
                waiting = banding = false;
                if (handle == 0) {
                    Layer found = null;
                    for (int i = page.layers.size() - 1; i >= 0 && found == null; i--) {
                        Layer l = page.layers.get(i);
                        if (l.visible && !l.backdrop && hit(l, x, y)) found = l;
                    }
                    under = found;
                    if (bandAllowed.getAsBoolean() && (found == null || ground(found))
                            && !(selected != null && selected.visible && !selected.locked && hit(selected, x, y))) {
                        waiting = true;                       // a tap still picks; a drag draws the rectangle
                        downX = x;
                        downY = y;
                        saved = false;
                        break;
                    }
                    // a picture that covers the whole canvas never steals the finger from what lies on it
                    boolean over = found != null && selected != null && found != selected && ground(selected)
                            && page.layers.indexOf(found) > page.layers.indexOf(selected);
                    if (selected == null || over || !hit(selected, x, y) || !selected.visible || selected.locked) {
                        if (found != selected) { selected = found; onChange.run(); }
                    }
                }
                downX = x; downY = y; saved = false;
                if (selected != null && selected.shape.equals("text")) startSize = text.size(selected);
                if (selected != null) { startX = selected.cx; startY = selected.cy; startW = selected.w; startH = selected.h; }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (waiting) { drawBand(x, y); break; }
                if (selected == null || selected.locked || Math.hypot(x - downX, y - downY) < 4 * d && !saved) break;
                if (!saved) { page.snapshot(); saved = true; }
                float cx = sx(selected.cx), cy = sy(selected.cy);
                double turn = Math.toRadians(-selected.angle);
                float localX = (float) ((x - cx) * Math.cos(turn) - (y - cy) * Math.sin(turn));
                float localY = (float) ((x - cx) * Math.sin(turn) + (y - cy) * Math.cos(turn));
                if (handle == 1) {
                    float k = (float) (Math.hypot(x - cx, y - cy) / Math.max(1, Math.hypot(startW, startH) * scale / 2));
                    k = Math.max(k, 30 / Math.min(startW, startH));
                    selected.w = startW * k;
                    selected.h = startH * k;
                } else if (handle == 2 && selected.shape.equals("text")) {
                    text.width(selected, startSize, Math.max(30, Math.abs(localX) * 2 / scale));
                } else if (handle == 2) selected.w = Math.max(30, Math.abs(localX) * 2 / scale);
                else if (handle == 3) selected.h = Math.max(30, Math.abs(localY) * 2 / scale);
                else if (handle == 4) {
                    float angle = (float) Math.toDegrees(Math.atan2(y - cy, x - cx)) - 90;
                    angle = (angle + 360) % 360;
                    float nearest = Math.round(angle / 45) * 45;
                    selected.angle = Math.abs(angle - nearest) < 4 ? nearest % 360 : angle;
                } else {
                    moving = true;
                    float ox = selected.cx, oy = selected.cy;
                    place(startX + (x - downX) / scale, startY + (y - downY) / scale);
                    if (selected.group != 0)
                        for (Layer l : page.layers)
                            if (l != selected && l.group == selected.group && !l.locked) {
                                l.cx += selected.cx - ox;
                                l.cy += selected.cy - oy;
                            }
                }
                break;
            }
            default:
                if (waiting) {
                    if (banding && e.getActionMasked() == MotionEvent.ACTION_UP) takeBand();
                    else {
                        if (!banding && e.getActionMasked() == MotionEvent.ACTION_UP && selected != under) { selected = under; onChange.run(); }
                        waiting = banding = false;
                    }
                    break;
                }
                moving = false;
                if (saved) onChange.run();                  // a plain tap picks the layer on top
                else if (e.getActionMasked() == MotionEvent.ACTION_UP && handle == 0 && under != null && under != selected) {
                    selected = under;
                    onChange.run();
                }
        }
        invalidate();
        return true;
    }

}
