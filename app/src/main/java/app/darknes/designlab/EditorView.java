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
    private float snapX = Float.NaN, snapY = Float.NaN;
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
        setLayerType(LAYER_TYPE_SOFTWARE, null); // blur masks need it
    }

    @Override protected void onDraw(Canvas c) {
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
        for (Layer l : page.layers) Render.layer(c, l, scale);
        c.restore();
        if (grid) {
            line(0x66000000, 1);
            for (int i = 1; i < 3; i++) {
                c.drawLine(left + wide * i / 3, top, left + wide * i / 3, top + tall, paint);
                c.drawLine(left, top + tall * i / 3, left + wide, top + tall * i / 3, paint);
            }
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
        if (moving) guides(c, x, y, w, h, wide, tall);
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
    private boolean several(MotionEvent e, float x, float y) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            saved = false;
            under = null;
            for (int i = page.layers.size() - 1; i >= 0 && under == null; i--) {
                Layer l = page.layers.get(i);
                if (l.visible && hit(l, x, y)) under = l;
            }
            from.clear();
            for (Layer l : multi) from.put(l, new float[]{l.cx, l.cy});
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            if (!saved && Math.hypot(x - downX, y - downY) < 6 * d) return true;
            if (!saved) { page.snapshot(); saved = true; }
            for (Layer l : multi) {
                float[] at = from.get(l);
                if (at == null || l.locked) continue;
                l.cx = at[0] + (x - downX) / scale;
                l.cy = at[1] + (y - downY) / scale;
            }
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            if (!saved && under != null) {
                if (!multi.remove(under)) multi.add(under);
                onChange.run();
            } else if (saved) onChange.run();
        }
        invalidate();
        return true;
    }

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

    private void guides(Canvas c, float x, float y, float w, float h, float wide, float tall) {
        line(0xFF3B82F6, 1);
        c.drawLine(x, top, x, y - h, paint);
        c.drawLine(x, y + h, x, top + tall, paint);
        c.drawLine(left, y, x - w, y, paint);
        c.drawLine(x + w, y, left + wide, y, paint);
        line(0xFFE11D74, 1);
        paint.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
        if (!Float.isNaN(snapX)) c.drawLine(sx(snapX), top, sx(snapX), top + tall, paint);
        if (!Float.isNaN(snapY)) c.drawLine(left, sy(snapY), left + wide, sy(snapY), paint);
        paint.setPathEffect(null);
        chip(c, x, (top + y - h) / 2, selected.cy - selected.h / 2);
        chip(c, x, (top + tall + y + h) / 2, page.h - selected.cy - selected.h / 2);
        chip(c, (left + x - w) / 2, y, selected.cx - selected.w / 2);
        chip(c, (left + wide + x + w) / 2, y, page.w - selected.cx - selected.w / 2);
    }

    /** Pulls the centre so that a side or the middle meets the canvas or another layer. */
    private float snap(float centre, float size, boolean across) {
        float full = across ? page.w : page.h, reach = 4 * d / scale, best = reach, out = centre, line = Float.NaN;
        java.util.ArrayList<Float> lines = new java.util.ArrayList<>();
        lines.add(0f); lines.add(full / 2); lines.add(full);
        for (Layer l : page.layers) {
            if (l == selected || !l.visible || (selected.group != 0 && l.group == selected.group)) continue;
            float c = across ? l.cx : l.cy, s = across ? l.w : l.h;
            lines.add(c - s / 2); lines.add(c); lines.add(c + s / 2);
        }
        for (float target : lines)
            for (float part : new float[]{-size / 2, 0, size / 2}) {
                float off = Math.abs(centre + part - target);
                if (off < best) { best = off; out = target - part; line = target; }
            }
        if (across) snapX = line; else snapY = line;
        return out;
    }

    private void chip(Canvas c, float x, float y, float value) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF3B82F6);
        c.drawRoundRect(x - 15 * d, y - 8 * d, x + 15 * d, y + 8 * d, 4 * d, 4 * d, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(10 * d);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.valueOf(Math.round(value)), x, y + 3.5f * d, paint);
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
        return Math.abs(lx) <= Math.max(l.w * scale / 2, 18 * d) && Math.abs(ly) <= Math.max(l.h * scale / 2, 18 * d);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        if (multi != null) return several(e, x, y);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                handle = handleAt(x, y);
                if (handle == 0) {
                    Layer found = null;
                    for (int i = page.layers.size() - 1; i >= 0 && found == null; i--) {
                        Layer l = page.layers.get(i);
                        if (l.visible && hit(l, x, y)) found = l;
                    }
                    under = found;
                    if (selected == null || !hit(selected, x, y) || !selected.visible || selected.locked) {
                        if (found != selected) { selected = found; onChange.run(); }
                    }
                }
                downX = x; downY = y; saved = false;
                if (selected != null && selected.shape.equals("text")) startSize = text.size(selected);
                if (selected != null) { startX = selected.cx; startY = selected.cy; startW = selected.w; startH = selected.h; }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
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
                    selected.cx = snap(startX + (x - downX) / scale, selected.w, true);
                    selected.cy = snap(startY + (y - downY) / scale, selected.h, false);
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
