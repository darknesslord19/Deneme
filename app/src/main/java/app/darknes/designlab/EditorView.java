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
    private boolean resizing, moving, saved;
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
        line(0x99999999, 1);
        c.drawRect(x - w, y - h, x + w, y + h, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShadowLayer(3 * d, 0, d, 0x55000000);
        c.drawCircle(x, y - h, 3.5f * d, paint);
        c.drawCircle(x, y + h, 3.5f * d, paint);
        c.drawCircle(x - w, y, 3.5f * d, paint);
        c.drawCircle(x + w, y, 3.5f * d, paint);
        c.drawCircle(x + w, y + h, 8 * d, paint);
        paint.clearShadowLayer();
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
                resizing = selected != null && !selected.locked && Math.hypot(
                        x - sx(selected.cx + selected.w / 2), y - sy(selected.cy + selected.h / 2)) < 22 * d;
                if (!resizing) {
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
                float mx = (x - downX) / scale, my = (y - downY) / scale;
                if (resizing) {
                    float k = Math.max(40 / startW, Math.max((startW + mx * 2) / startW, (startH + my * 2) / startH));
                    selected.w = startW * k;
                    selected.h = startH * k;
                } else {
                    moving = true;
                    selected.cx = snap(startX + mx);
                    selected.cy = snap(startY + my);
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
