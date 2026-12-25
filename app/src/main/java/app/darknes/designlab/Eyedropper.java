package app.darknes.designlab;

import android.graphics.Bitmap;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

/** Takes a colour out of the canvas: every visible layer as it is seen. */
final class Eyedropper {
    static void open(MainActivity a, IntConsumer done) {
        Bitmap picture = Render.bitmap(a.current(), 1600);
        Screen s = new Screen(a, "dropper", "Renk Seç");
        int[] colour = {0};
        BoardView view = new BoardView(a, picture);
        view.zoomable = true;
        view.margin = .95f;
        s.work.addView(view);
        LinearLayout row = s.row();
        View swatch = new View(a);
        swatch.setBackground(s.round(Ui.CHIP, 30));
        row.addView(swatch, s.dp(56), s.dp(56));
        TextView name = s.text("Rengini almak istediğin yere dokun veya parmağını gezdir.", 13);
        name.setPadding(s.dp(14), 0, 0, 0);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        s.controls.addView(row);
        view.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_CANCEL || x < 0 || y < 0 || x >= picture.getWidth() || y >= picture.getHeight()) return;
            int picked = picture.getPixel((int) x, (int) y);
            if (picked >>> 24 < 16) return;                       // nothing there
            colour[0] = picked | 0xFF000000;
            swatch.setBackground(s.round(colour[0], 30));
            name.setText(String.format("#%06X  ·  Tamam'a basınca renk kutusuna eklenir", colour[0] & 0xFFFFFF));
        };
        s.done = () -> { if (colour[0] != 0) done.accept(colour[0]); };
        s.show();
    }
}
