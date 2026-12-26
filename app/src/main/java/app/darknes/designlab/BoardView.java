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
    Runnable zoomed = () -> {};
    int percent() { return Math.round(zoom * 100); }

    /** The header button: closer, closer still, then the whole picture again. */
    void zoomStep() {
        zoom = zoom < 1.9f ? 2 : zoom < 3.9f ? 4 : 1;
        panX = panY = 0;
        invalidate();
        zoomed.run();
    }
    int fill;                        // a plain colour instead of the checker board
    android.graphics.ColorFilter filter;   // live preview on the picture only
    private float zoom = 1, panX, panY, span, midX, midY;
    private boolean pinching;

    // ---------- painting with the brush held above the finger ----------

    static int lift = 70;                                     // dp between the finger and the brush, for every screen
    java.util.function.Supplier<Float> brush;                 // radius on screen; 0 while the tool only taps
    int ring = 0xFFE0533F;
    java.util.function.BiPredicate<Float, Float> direct;     // screen places that are dragged without the grip
    private boolean bypass;
    private float curX = -1, curY = -1;                       // the brush circle on screen
    private float downX, downY, fromX, fromY;
    private boolean holding, magnifying, gripping, tapping, stroking;

    private float radius() { return brush == null ? 0 : brush.get(); }

    /** Where the gripped brush is on the screen, or null when the finger itself is the brush. */
    float[] brushAt() {
        if (liftPx() == 0) return null;
        return curX < 0 ? new float[]{getWidth() / 2f, getHeight() * .45f} : new float[]{curX, curY};
    }

    private float liftPx() { return radius() > 0 ? lift * getResources().getDisplayMetrics().density : 0; }

    /** The slider that sets how far above the finger the brush paints. */
    View liftSlider() {
        return Ui.slider(getContext(), "Tutma uzaklığı (0: tutma yok, parmakla boya)", 0, 160, lift, v -> { lift = v; invalidate(); });
    }

    @Override public void draw(Canvas c) {
        super.draw(c);
        float r = radius();
        if (r <= 0) return;
        float d = getResources().getDisplayMetrics().density, up = liftPx();
        if (up == 0 && !holding) return;
        if (curX < 0) { curX = getWidth() / 2f; curY = getHeight() * .45f; }
        float x = curX, y = curY;
        float fx = x, fy = Math.max(y, Math.min(y + up, getHeight() - 16 * d));      // the grip stays reachable
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (holding) {                                        // a magnifier in the corner away from the brush
            float big = 52 * d, cx = x < getWidth() / 2f ? getWidth() - big - 8 * d : big + 8 * d, cy = big + 8 * d;
            Path lens = new Path();
            lens.addCircle(cx, cy, big, Path.Direction.CW);
            c.save();
            c.clipPath(lens);
            c.drawColor(0xFFCCCCCC);
            c.translate(cx - x * 2.2f, cy - y * 2.2f);
            c.scale(2.2f, 2.2f);
            magnifying = true;
            onDraw(c);
            magnifying = false;
            c.restore();
            mark(c, p, cx, cy, r * 2.2f, d);
            p.setColor(Color.WHITE);
            p.setStrokeWidth(3 * d);
            c.drawCircle(cx, cy, big, p);
        }
        mark(c, p, x, y, r, d);
        if (up > 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * d);
            p.setColor(Color.WHITE);
            if (fy - y > r) c.drawLine(x, y + r, fx, fy, p);
            p.setStyle(Paint.Style.FILL);
            p.setShadowLayer(3 * d, 0, d, 0x66000000);
            c.drawCircle(fx, fy, 15 * d, p);
            p.clearShadowLayer();
            p.setColor(ring);
            c.drawCircle(fx, fy, 5 * d, p);
        }
    }

    private void mark(Canvas c, Paint p, float x, float y, float r, float d) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * d);
        p.setColor(Color.WHITE);
        c.drawCircle(x, y, r, p);
        p.setStrokeWidth(1.5f * d);
        p.setColor(ring);
        c.drawCircle(x, y, r, p);
        c.drawLine(x - 4 * d, y, x + 4 * d, y, p);
        c.drawLine(x, y - 4 * d, x, y + 4 * d, p);
    }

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
        getParent().requestDisallowInterceptTouchEvent(true);
        if (zoomable && pinch(e)) return true;
        int what = e.getActionMasked();
        if (what == MotionEvent.ACTION_DOWN) bypass = direct != null && direct.test(e.getX(), e.getY());
        if (liftPx() > 0) {
            if (!bypass) return held(what, e.getX(), e.getY());
            holding = false;
            send(what, e.getX(), e.getY());
            return true;
        }
        curX = e.getX();
        curY = e.getY();
        holding = what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_MOVE;
        send(what, curX, curY);
        return true;
    }

    /** With a grip: only dragging the grip paints; a tap elsewhere only brings the brush there. */
    private boolean held(int what, float x, float y) {
        float d = getResources().getDisplayMetrics().density;
        if (curX < 0) { curX = getWidth() / 2f; curY = getHeight() * .45f; }
        if (what == MotionEvent.ACTION_DOWN) {
            float gripY = Math.max(curY, Math.min(curY + liftPx(), getHeight() - 16 * d));
            gripping = Math.hypot(x - curX, y - gripY) < 34 * d;
            tapping = !gripping;
            downX = x;
            downY = y;
            fromX = curX;
            fromY = curY;
            if (gripping) {
                holding = true;
                send(what, curX, curY);
            }
        } else if (gripping) {
            curX = Math.max(0, Math.min(getWidth(), fromX + x - downX));
            curY = Math.max(0, Math.min(getHeight(), fromY + y - downY));
            if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) gripping = holding = false;
            send(what, curX, curY);
        } else if (tapping) {
            if (Math.hypot(x - downX, y - downY) > 12 * d) tapping = false;       // a sliding finger moves nothing
            else if (what == MotionEvent.ACTION_UP) {
                curX = x;
                curY = y;
                tapping = false;
            }
        }
        invalidate();
        return true;
    }

    private void send(int what, float x, float y) {
        float[] v = {x, y};
        Matrix inverse = new Matrix();
        toScreen.invert(inverse);
        inverse.mapPoints(v);
        dragging = what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_MOVE;
        stroking = dragging;
        touch.on(what, v[0], v[1]);
        invalidate();
    }

    private boolean pinch(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) pinching = false;
        if (e.getPointerCount() < 2) return pinching;       // ignore the finger left behind
        float x = (e.getX(0) + e.getX(1)) / 2, y = (e.getY(0) + e.getY(1)) / 2;
        float d = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
        holding = false;
        if (!pinching) {
            pinching = true;
            gripping = tapping = false;
            if (stroking) touch.on(MotionEvent.ACTION_CANCEL, 0, 0);     // only a stroke in progress is taken back
            stroking = false;
        } else if (action == MotionEvent.ACTION_MOVE && span > 0) {
            float next = Math.max(1, Math.min(12, zoom * d / span)), k = next / zoom;
            panX = x - getWidth() / 2f - (midX - getWidth() / 2f - panX) * k;
            panY = y - getHeight() / 2f - (midY - getHeight() / 2f - panY) * k;
            zoom = next;
            if (zoom == 1) panX = panY = 0;
            zoomed.run();
        }
        span = action == MotionEvent.ACTION_POINTER_UP ? 0 : d;
        midX = x;
        midY = y;
        invalidate();
        return true;
    }
}
