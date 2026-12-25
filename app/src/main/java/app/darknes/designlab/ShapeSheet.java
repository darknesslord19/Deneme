package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** The bottom sheet with every shape, six to a row. */
final class ShapeSheet {
    private static int last = 0;               // the tab that was open

    static View thumb(MainActivity a, String kind, float share) { return thumb(a, kind, share, 1); }

    static View thumb(MainActivity a, String kind, float share, float aspect) {
        return new View(a) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                float w = getWidth() * share / Math.max(1, aspect), h = getHeight() * share * Math.min(1, aspect);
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
        TextView title = Ui.text(a, "Şekiller", 20);
        title.setPadding(Ui.dp(a, 12), 0, 0, 0);
        head.addView(title);
        v.addView(head);
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(6);
        int cell = (a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 28)) / 6 - Ui.dp(a, 8);
        ScrollView sv = new ScrollView(a);
        sv.addView(grid);
        HorizontalScrollView tabs = new HorizontalScrollView(a);
        tabs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = Ui.row(a);
        tabs.addView(strip);
        ArrayList<String> names = new ArrayList<>(Arrays.asList(ShapeLibrary.CATEGORIES));
        names.add("Klasik");
        names.add("Çerçeve");
        TextView[] chips = new TextView[names.size()];
        IntConsumer fill = which -> {
            last = which;
            for (int i = 0; i < chips.length; i++)
                chips[i].setBackground(Ui.round(a, i == which ? Ui.LIGHT : Ui.CHIP, 18));
            ArrayList<String> kinds = new ArrayList<>();
            if (which < ShapeLibrary.ALL.length) for (String[] x : ShapeLibrary.ALL[which]) kinds.add(x[0]);
            else if (which == ShapeLibrary.ALL.length) for (String[] x : ShapeData.ALL) kinds.add(x[0]);
            else kinds.addAll(Arrays.asList(LineShapes.NAMES));
            grid.removeAllViews();
            sv.scrollTo(0, 0);
            for (String kind : kinds) {
                float aspect = Math.max(.012f, Render.aspect(kind));
                View t = thumb(a, kind, .62f, aspect);
                t.setBackground(Ui.round(a, Ui.CHIP, 18));
                t.setOnClickListener(x -> { d.dismiss(); pick.accept(kind); });
                GridLayout.LayoutParams p = new GridLayout.LayoutParams();
                p.width = p.height = cell;
                p.setMargins(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
                grid.addView(t, p);
            }
        };
        for (int i = 0; i < names.size(); i++) {
            final int k = i;
            chips[i] = Ui.text(a, names.get(i), 14);
            chips[i].setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
            chips[i].setOnClickListener(x -> fill.accept(k));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, 0, Ui.dp(a, 8), 0);
            strip.addView(chips[i], p);
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = Ui.dp(a, 12);
        v.addView(tabs, tp);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, (int) (a.getResources().getDisplayMetrics().heightPixels * .52f));
        sp.topMargin = Ui.dp(a, 10);
        v.addView(sv, sp);
        fill.accept(Math.min(last, names.size() - 1));
        d.setContentView(v);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }
}
