package com.darkness.sahtekonum;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Yon (0 = kuzey) ve guc (0..1) ureten sanal kol. */
public class JoystickView extends View {
    interface Listener { void onMove(float bearing, float power); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Listener listener;
    private float dx, dy;

    public JoystickView(Context c) { super(c); }

    void setListener(Listener l) { listener = l; }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
        paint.setColor(0x99000000);
        c.drawCircle(cx, cy, r, paint);
        paint.setColor(0xFF00C896);
        c.drawCircle(cx + dx * r * 0.6f, cy + dy * r * 0.6f, r * 0.35f, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(r * 0.2f);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText("K", cx, cy - r * 0.75f, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            dx = dy = 0;
        } else {
            getParent().requestDisallowInterceptTouchEvent(true);
            float r = Math.min(getWidth(), getHeight()) / 2f * 0.6f;
            dx = (e.getX() - getWidth() / 2f) / r;
            dy = (e.getY() - getHeight() / 2f) / r;
            float len = (float) Math.hypot(dx, dy);
            if (len > 1) { dx /= len; dy /= len; }
        }
        if (listener != null) {
            float bearing = (float) ((Math.toDegrees(Math.atan2(dx, -dy)) + 360) % 360);
            listener.onMove(bearing, (float) Math.hypot(dx, dy));
        }
        invalidate();
        return true;
    }
}
