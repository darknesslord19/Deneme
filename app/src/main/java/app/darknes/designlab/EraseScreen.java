package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** "Silgi" for lettering and shapes: rub parts away; the layer itself stays editable. */
final class EraseScreen {
    private static int brush = 18;

    static void open(MainActivity a, Layer l) {
        Screen s = new Screen(a, "erase", "Silgi");
        ArrayList<String> strokes = new ArrayList<>();
        if (!l.erased.isEmpty()) strokes.addAll(Arrays.asList(l.erased.split("\\|")));
        Layer shown = l.copy();
        shown.angle = 0;
        shown.cx = 0;
        shown.cy = 0;
        shown.visible = true;
        View view = new View(a) {
            private float k = 1;
            private StringBuilder now;

            @Override protected void onDraw(Canvas c) {
                k = Math.min(getWidth() * .9f / Math.max(1, shown.w), getHeight() * .8f / Math.max(1, shown.h));
                c.translate(getWidth() / 2f, getHeight() / 2f);
                c.scale(k, k);
                shown.erased = String.join("|", strokes) + (now == null ? "" : "|" + now);
                if (shown.erased.startsWith("|")) shown.erased = shown.erased.substring(1);
                Render.layer(c, shown, k);
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                float x = (e.getX() - getWidth() / 2f) / k / Math.max(1, shown.w);
                float y = (e.getY() - getHeight() / 2f) / k / Math.max(1, shown.h);
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    float r = s.dp(brush) / 2f / k / Math.max(1, shown.w);
                    now = new StringBuilder(String.format(Locale.US, "%.4f %.4f %.4f", r, x, y));
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && now != null) {
                    now.append(String.format(Locale.US, " %.4f %.4f", x, y));
                } else if (now != null) {
                    strokes.add(now.toString());
                    now = null;
                }
                invalidate();
                return true;
            }
        };
        view.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        view.setBackgroundColor(0xFFDDE2E7);
        s.work.addView(view);
        s.slider("Fırça boyutu", 4, 80, brush, v -> brush = v);
        s.chips(new String[]{"Geri al", "Hepsini geri getir"}, i -> {
            if (i == 1) strokes.clear();
            else if (!strokes.isEmpty()) strokes.remove(strokes.size() - 1);
            view.invalidate();
        });
        s.done = () -> a.rubbed(l, String.join("|", strokes));
        s.show();
    }
}
