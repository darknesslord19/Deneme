package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Move and zoom the picture inside a device's screen: drag, pinch or the slider. */
final class ScreenFit {
    static void open(MainActivity a, Layer l) {
        Screen s = new Screen(a, "zoom", "Ekranı Ayarla");
        Object[] device = Mockup.find(l.device);
        float dw = (int) device[3], dh = (int) device[4];
        float[] zoom = {l.screenZoom}, at = {l.screenX, l.screenY};
        Runnable[] controls = new Runnable[1];
        View view = new View(a) {
            private final RectF glass = new RectF();
            private float scale = 1, lx, ly, span;

            @Override protected void onDraw(Canvas c) {
                scale = Math.min(getWidth() / dw, getHeight() / dh) * .92f;
                c.translate((getWidth() - dw * scale) / 2, (getHeight() - dh * scale) / 2);
                c.scale(scale, scale);
                Mockup.draw(c, device, l.screen, zoom[0], at[0], at[1], glass);
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                getParent().requestDisallowInterceptTouchEvent(true);
                int action = e.getActionMasked();
                float x = 0, y = 0;
                int fingers = e.getPointerCount(), lifted = action == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1, n = 0;
                for (int i = 0; i < fingers; i++)
                    if (i != lifted) { x += e.getX(i); y += e.getY(i); n++; }
                x /= n;
                y /= n;
                float d = fingers >= 2 ? (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)) : 0;
                if (action == MotionEvent.ACTION_MOVE && glass.width() > 0) {
                    if (d > 0 && span > 0) zoom[0] = Math.max(.3f, Math.min(4, zoom[0] * d / span));
                    at[0] += (x - lx) / scale / glass.width();
                    at[1] += (y - ly) / scale / glass.height();
                    Mockup.place(glass, l.screen, zoom[0], at);
                }
                // a finger added or lifted moves the middle point: start measuring again
                if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_DOWN) span = d;
                else span = action == MotionEvent.ACTION_POINTER_UP ? 0 : d;
                lx = x;
                ly = y;
                if (action == MotionEvent.ACTION_UP && controls[0] != null) controls[0].run();
                invalidate();
                return true;
            }
        };
        s.work.addView(view);
        controls[0] = () -> {
            s.controls.removeAllViews();
            s.controls.addView(s.text("Resmi parmağınla sürükle, iki parmakla büyütüp küçült.", 12));
            s.slider("Yakınlık (%)", 30, 400, Math.round(zoom[0] * 100), v -> { zoom[0] = v / 100f; view.invalidate(); });
            s.chips(new String[]{"Ekranı doldur", "Tamamını sığdır", "Üste hizala", "Ortala"}, i -> {
                RectF glass = new RectF();
                Mockup.draw(new Canvas(), device, null, 1, 0, 0, glass);
                float cover = Math.max(glass.width() / l.screen.getWidth(), glass.height() / l.screen.getHeight());
                float contain = Math.min(glass.width() / l.screen.getWidth(), glass.height() / l.screen.getHeight());
                if (i == 0) { zoom[0] = 1; at[0] = at[1] = 0; }
                else if (i == 1) { zoom[0] = Math.max(.3f, contain / cover); at[0] = at[1] = 0; }
                else if (i == 2) { at[1] = 100; Mockup.place(glass, l.screen, zoom[0], at); }
                else at[0] = at[1] = 0;
                view.invalidate();
                controls[0].run();
            });
        };
        controls[0].run();
        s.done = () -> {
            Bitmap out = Mockup.render(device, l.screen, 1400, zoom[0], at[0], at[1]);
            a.setScreen(l, out, zoom[0], at[0], at[1]);
        };
        s.show();
    }
}
