package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Shows a picture on a checker board and reports touches in picture pixels. */
class BoardView extends View {
    interface Touch { void on(int action, float x, float y); }
    interface Overlay { void draw(Canvas c, Matrix toScreen); }

    Bitmap bitmap;
    Bitmap back;                     // drawn underneath, not edited
    Touch touch = (a, x, y) -> {};
    Overlay overlay = (c, m) -> {};
    float margin = .84f;
    final Matrix toScreen = new Matrix();
    boolean zoomable;                // two fingers zoom and move the picture
    int fill;                        // a plain colour instead of the checker board
    android.graphics.ColorFilter filter;   // live preview on the picture only
    private float zoom = 1, panX, panY, span, midX, midY;
    private boolean pinching;

    float scale() { float[] v = new float[9]; toScreen.getValues(v); return Math.max(.001f, v[Matrix.MSCALE_X]); }

    BoardView(Context c, Bitmap b) { super(c); bitmap = b; }

    @Override protected void onDraw(Canvas c) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        float s = 9 * getResources().getDisplayMetrics().density;
        for (int i = 0; fill == 0 && i * s < getWidth(); i++)
            for (int j = 0; j * s < getHeight(); j++) {
                p.setColor((i + j) % 2 == 0 ? Color.WHITE : 0xFFDDDDDD);
                c.drawRect(i * s, j * s, (i + 1) * s, (j + 1) * s, p);
            }
        if (fill != 0) c.drawColor(fill);
        if (zoomable || !dragging) fit();
        p.setColor(Color.BLACK);
        if (back != null) c.drawBitmap(back, toScreen, p);
        p.setColorFilter(filter);
        c.drawBitmap(bitmap, toScreen, p);
        overlay.draw(c, toScreen);
    }

    private boolean dragging;

    private void fit() {
        float k = Math.min(getWidth() / (float) bitmap.getWidth(), getHeight() / (float) bitmap.getHeight()) * margin;
        toScreen.setScale(k, k);
        toScreen.postTranslate((getWidth() - bitmap.getWidth() * k) / 2, (getHeight() - bitmap.getHeight() * k) / 2);
        if (zoomable) {
            toScreen.postScale(zoom, zoom, getWidth() / 2f, getHeight() / 2f);
            toScreen.postTranslate(panX, panY);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (zoomable && pinch(e)) return true;
        float[] v = {e.getX(), e.getY()};
        Matrix back = new Matrix();
        toScreen.invert(back);
        back.mapPoints(v);
        int a = e.getActionMasked();
        dragging = a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE;
        getParent().requestDisallowInterceptTouchEvent(true);
        touch.on(a, v[0], v[1]);
        invalidate();
        return true;
    }

    private boolean pinch(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) pinching = false;
        if (e.getPointerCount() < 2) return pinching;       // ignore the finger left behind
        float x = (e.getX(0) + e.getX(1)) / 2, y = (e.getY(0) + e.getY(1)) / 2;
        float d = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
        if (!pinching) {
            pinching = true;
            touch.on(MotionEvent.ACTION_CANCEL, 0, 0);
        } else if (action == MotionEvent.ACTION_MOVE && span > 0) {
            float next = Math.max(1, Math.min(12, zoom * d / span)), k = next / zoom;
            panX = x - getWidth() / 2f - (midX - getWidth() / 2f - panX) * k;
            panY = y - getHeight() / 2f - (midY - getHeight() / 2f - panY) * k;
            zoom = next;
            if (zoom == 1) panX = panY = 0;
        }
        span = action == MotionEvent.ACTION_POINTER_UP ? 0 : d;
        midX = x;
        midY = y;
        invalidate();
        return true;
    }
}
