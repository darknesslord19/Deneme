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

    BoardView(Context c, Bitmap b) { super(c); bitmap = b; }

    @Override protected void onDraw(Canvas c) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        float s = 9 * getResources().getDisplayMetrics().density;
        for (int i = 0; i * s < getWidth(); i++)
            for (int j = 0; j * s < getHeight(); j++) {
                p.setColor((i + j) % 2 == 0 ? Color.WHITE : 0xFFDDDDDD);
                c.drawRect(i * s, j * s, (i + 1) * s, (j + 1) * s, p);
            }
        if (!dragging) fit();
        p.setColor(Color.BLACK);
        if (back != null) c.drawBitmap(back, toScreen, p);
        c.drawBitmap(bitmap, toScreen, p);
        overlay.draw(c, toScreen);
    }

    private boolean dragging;

    private void fit() {
        float k = Math.min(getWidth() / (float) bitmap.getWidth(), getHeight() / (float) bitmap.getHeight()) * margin;
        toScreen.setScale(k, k);
        toScreen.postTranslate((getWidth() - bitmap.getWidth() * k) / 2, (getHeight() - bitmap.getHeight() * k) / 2);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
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
}
