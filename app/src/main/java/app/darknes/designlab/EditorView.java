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
    private float scale = 1, left, top, downX, downY, startX, startY, startW, startH;
    private boolean moving, saved;
    // a rectangle dragged from an empty spot picks everything it touches
    java.util.function.BooleanSupplier bandAllowed = () -> true;
    private final android.graphics.RectF band = new android.graphics.RectF();
    private boolean waiting, banding;
    private Layer measured;              // the layer last moved: its distances to the edges stay shown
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

    Layer shadowOf;                       // while set, a finger on the canvas drags this layer's shadow
    private float shadowX, shadowY, shadowFromX, shadowFromY;

    int guide;                            // edge margin shown as a dashed frame while placing a layer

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
        if (selected == measured) distances(c);
        if (moving) SmartGrid.result(c, found, left, top, scale, page.w, page.h, d);
        c.save();
        c.rotate(selected.angle, x, y);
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
        measured = null;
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
    private void distances(Canvas c) {
        double a = Math.toRadians(selected.angle);
        float cos = (float) Math.abs(Math.cos(a)), sin = (float) Math.abs(Math.sin(a));
        float wide = (selected.w * cos + selected.h * sin) / 2, tall = (selected.w * sin + selected.h * cos) / 2;
        float l = selected.cx - wide, r = selected.cx + wide, t = selected.cy - tall, u = selected.cy + tall;
        span(c, 0, selected.cy, l, selected.cy, l);
        span(c, r, selected.cy, page.w, selected.cy, page.w - r);
        span(c, selected.cx, 0, selected.cx, t, t);
        span(c, selected.cx, u, selected.cx, page.h, page.h - u);
    }

    private void span(Canvas c, float x1, float y1, float x2, float y2, float length) {
        if (length < 1) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF2F80F6);
        p.setStrokeWidth(1.2f * d);
        c.drawLine(sx(x1), sy(y1), sx(x2), sy(y2), p);
        String words = String.valueOf(Math.round(length));
        p.setTextSize(10.5f * d);
        p.setTextAlign(Paint.Align.CENTER);
        float mx = (sx(x1) + sx(x2)) / 2, my = (sy(y1) + sy(y2)) / 2, half = p.measureText(words) / 2 + 5 * d;
        if (Math.hypot(sx(x2) - sx(x1), sy(y2) - sy(y1)) < 20 * d) return;
        c.drawRoundRect(mx - half, my - 8 * d, mx + half, my + 8 * d, 5 * d, 5 * d, p);
        p.setColor(Color.WHITE);
        c.drawText(words, mx, my + 3.8f * d, p);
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

    @Override public boolean onTouchEvent(MotionEvent e) {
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
                    measured = selected;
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
