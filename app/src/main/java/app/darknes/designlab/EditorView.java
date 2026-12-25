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
    private int handle = 0;             // 0 none, 1 corner, 2 width, 3 height, 4 rotate
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d = getResources().getDisplayMetrics().density;

    EditorView(Context c, Page page) {
        super(c);
        this.page = page;
        setLayerType(LAYER_TYPE_SOFTWARE, null); // blur masks need it
    }

    @Override protected void onDraw(Canvas c) {
        float side = Math.min(getWidth(), getHeight()) - 6 * d;
        scale = side / Page.SIZE;
        left = (getWidth() - side) / 2;
        top = (getHeight() - side) / 2;
        c.save();
        c.translate(left, top);
        c.clipRect(0, 0, side, side);
        if (page.bg == null) checker(c, side);
        c.scale(scale, scale);
        Render.background(c, page.bg, Page.SIZE);
        for (Layer l : page.layers) Render.layer(c, l, scale);
        c.restore();
        if (grid) {
            line(0x66000000, 1);
            for (int i = 1; i < 3; i++) {
                c.drawLine(left + side * i / 3, top, left + side * i / 3, top + side, paint);
                c.drawLine(left, top + side * i / 3, left + side, top + side * i / 3, paint);
            }
        }
        if (selected == null) return;
        float x = sx(selected.cx), y = sy(selected.cy), w = selected.w * scale / 2, h = selected.h * scale / 2;
        if (moving) guides(c, x, y, w, h, side);
        c.save();
        c.rotate(selected.angle, x, y);
        line(0xCCFFFFFF, 1.5f);
        c.drawRect(x - w, y - h, x + w, y + h, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShadowLayer(3 * d, 0, d, 0x66000000);
        for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++)
                if ((i != 0 && j != 0) || (i != 0 && h > 30 * d) || (j != 0 && w > 30 * d))
                    c.drawCircle(x + i * w, y + j * h, (i != 0 && j != 0 ? (Math.min(w, h) < 30 * d ? 5 : 7.5f) : 4) * d, paint);
        line(Color.WHITE, 2.5f);
        c.drawArc(x - 11 * d, y + h + 6 * d, x + 11 * d, y + h + 24 * d, 25, 130, false, paint);
        paint.clearShadowLayer();
        c.restore();
    }

    /** Which handle is under the finger, worked out in the layer's own rotated frame. */
    private int handleAt(float px, float py) {
        if (selected == null || selected.locked) return 0;
        double a = Math.toRadians(-selected.angle);
        float dx = px - sx(selected.cx), dy = py - sy(selected.cy);
        float x = (float) (dx * Math.cos(a) - dy * Math.sin(a)), y = (float) (dx * Math.sin(a) + dy * Math.cos(a));
        float w = selected.w * scale / 2, h = selected.h * scale / 2, reach = 20 * d;
        if (Math.hypot(x, y - h - 22 * d) < reach) return 4;
        if (Math.hypot(Math.abs(x) - w, Math.abs(y) - h) < reach) return 1;
        if (Math.hypot(Math.abs(x) - w, y) < reach) return 2;
        if (Math.hypot(x, Math.abs(y) - h) < reach) return 3;
        return 0;
    }

    private void guides(Canvas c, float x, float y, float w, float h, float side) {
        line(0xFF3B82F6, 1);
        c.drawLine(x, top, x, y - h, paint);
        c.drawLine(x, y + h, x, top + side, paint);
        c.drawLine(left, y, x - w, y, paint);
        c.drawLine(x + w, y, left + side, y, paint);
        line(0xFFE11D74, 1);
        paint.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
        if (Math.abs(selected.cx - 540) < 1) c.drawLine(x, top, x, top + side, paint);
        if (Math.abs(selected.cy - 540) < 1) c.drawLine(left, y, left + side, y, paint);
        paint.setPathEffect(null);
        chip(c, x, (top + y - h) / 2, selected.cy - selected.h / 2);
        chip(c, x, (top + side + y + h) / 2, 1080 - selected.cy - selected.h / 2);
        chip(c, (left + x - w) / 2, y, selected.cx - selected.w / 2);
        chip(c, (left + side + x + w) / 2, y, 1080 - selected.cx - selected.w / 2);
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

    private void checker(Canvas c, float side) {
        Paint p = new Paint();
        float s = 8 * d;
        for (int i = 0; i * s < side; i++)
            for (int j = 0; j * s < side; j++) {
                p.setColor((i + j) % 2 == 0 ? Color.WHITE : 0xFFDDDDDD);
                c.drawRect(i * s, j * s, (i + 1) * s, (j + 1) * s, p);
            }
    }

    private float sx(float v) { return left + v * scale; }
    private float sy(float v) { return top + v * scale; }

    private boolean hit(Layer l, float x, float y) {
        return Math.abs(x - sx(l.cx)) <= l.w * scale / 2 && Math.abs(y - sy(l.cy)) <= l.h * scale / 2;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                handle = handleAt(x, y);
                if (handle == 0) {
                    Layer found = null;
                    for (int i = page.layers.size() - 1; i >= 0 && found == null; i--) {
                        Layer l = page.layers.get(i);
                        if (l.visible && hit(l, x, y)) found = l;
                    }
                    if (found != selected) { selected = found; onChange.run(); }
                }
                downX = x; downY = y; saved = false;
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
                } else if (handle == 2) selected.w = Math.max(30, Math.abs(localX) * 2 / scale);
                else if (handle == 3) selected.h = Math.max(30, Math.abs(localY) * 2 / scale);
                else if (handle == 4) {
                    float angle = (float) Math.toDegrees(Math.atan2(y - cy, x - cx)) - 90;
                    angle = (angle + 360) % 360;
                    float nearest = Math.round(angle / 45) * 45;
                    selected.angle = Math.abs(angle - nearest) < 4 ? nearest % 360 : angle;
                } else {
                    moving = true;
                    selected.cx = snap(startX + (x - downX) / scale);
                    selected.cy = snap(startY + (y - downY) / scale);
                }
                break;
            }
            default:
                moving = false;
                if (saved) onChange.run();
        }
        invalidate();
        return true;
    }

    private static float snap(float v) { return Math.abs(v - 540) < 12 ? 540 : v; }
}
