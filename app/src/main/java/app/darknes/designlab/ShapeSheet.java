package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.function.Consumer;

/** The bottom sheet with every shape, six to a row. */
final class ShapeSheet {
    static View thumb(MainActivity a, String kind, float share) {
        return new View(a) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                float w = getWidth() * share, h = getHeight() * share;
                c.translate(getWidth() / 2f, getHeight() / 2f);
                p.setColor(0x333F6B3A);                       // soft shadow below
                c.save();
                c.translate(0, Ui.dp(a, 2));
                c.drawPath(Render.path(kind, w, h, 0), p);
                c.restore();
                p.setColor(Ui.GREEN);
                c.drawPath(Render.path(kind, w, h, 0), p);
            }
        };
    }

    static void show(MainActivity a, Consumer<String> pick) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 14));
        View handle = new View(a);
        handle.setBackground(Ui.round(a, 0xFF44483F, 3));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dp(a, 34), Ui.dp(a, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.setMargins(0, 0, 0, Ui.dp(a, 16));
        v.addView(handle, hp);
        LinearLayout head = Ui.row(a);
        ImageView mark = Ui.round(a, "shapes", 42, Ui.LIGHT, x -> {});
        head.addView(mark);
        TextView title = Ui.text(a, "Shapes", 20);
        title.setPadding(Ui.dp(a, 12), 0, 0, 0);
        head.addView(title);
        v.addView(head);
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(6);
        int cell = (a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 28)) / 6 - Ui.dp(a, 8);
        for (String kind : Render.SHAPES) {
            View t = thumb(a, kind, .6f);
            t.setBackground(Ui.round(a, Ui.CHIP, 18));
            t.setOnClickListener(x -> { d.dismiss(); pick.accept(kind); });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.width = p.height = cell;
            p.setMargins(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            grid.addView(t, p);
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(grid);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, (int) (a.getResources().getDisplayMetrics().heightPixels * .58f));
        sp.topMargin = Ui.dp(a, 10);
        v.addView(sv, sp);
        d.setContentView(v);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }
}
