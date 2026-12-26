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
                p.setColor(Theme.tint(0x333F6B3A));                       // soft shadow below
                c.save();
                c.translate(0, Ui.dp(a, 2));
                c.drawPath(Render.path(kind, w, h, 0), p);
                c.restore();
                p.setColor(Ui.GREEN);
                c.drawPath(Render.path(kind, w, h, 0), p);
            }
        };
    }

    private static Runnable reload = () -> {};

    private static void cell(MainActivity a, GridLayout grid, View t, int size) {
        t.setBackground(Ui.round(a, Ui.CHIP, 18));
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = p.height = size;
        p.setMargins(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
        grid.addView(t, p);
    }

    /** The user's imported shapes: a tile to bring in a file, then each file whole and colour by colour. */
    private static void mine(MainActivity a, Dialog d, GridLayout grid, int size, int tab) {
        TextView plus = Ui.text(a, "+\nCSH/EPS", 13);
        plus.setGravity(Gravity.CENTER);
        plus.setOnClickListener(x -> a.pickFile(uri -> a.addShapeFile(uri, () -> { if (d.isShowing()) reload.run(); })));
        cell(a, grid, plus, size);
        java.util.List<String> files = Imports.files(a);
        new Thread(() -> {
            for (String file : files) {
                java.util.List<Imports.Item> items = Imports.items(a, file);
                a.runOnUiThread(() -> {
                    if (!d.isShowing() || !Integer.valueOf(tab).equals(grid.getTag())) return;
                    for (Imports.Item it : items) {
                        View t = it.picture != null ? picture(a, it) : new View(a) {
                            @Override protected void onDraw(Canvas c) {
                                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                                p.setColor(Ui.GREEN);
                                float w = getWidth() * .7f / Math.max(1, it.aspect), h = getHeight() * .7f * Math.min(1, it.aspect);
                                android.graphics.Matrix m = new android.graphics.Matrix();
                                m.setScale(w / 2, h / 2);
                                m.postTranslate(getWidth() / 2f, getHeight() / 2f);
                                android.graphics.Path path = new android.graphics.Path();
                                SvgPath.parse(it.outline).transform(m, path);
                                path.setFillType(android.graphics.Path.FillType.EVEN_ODD);
                                c.drawPath(path, p);
                            }
                        };
                        cell(a, grid, t, size);
                        t.setOnClickListener(x -> { d.dismiss(); a.insertImport(it); });
                        t.setOnLongClickListener(x -> {
                            new Ask(a).setMessage("\"" + it.file + "\" kaldırılsın mı?")
                                    .setPositiveButton("Kaldır", (q, w) -> { Imports.remove(a, it.file); reload.run(); })
                                    .setNegativeButton("İptal", null).show();
                            return true;
                        });
                    }
                });
            }
        }).start();
    }

    private static View picture(MainActivity a, Imports.Item it) {
        ImageView v = new ImageView(a);
        v.setImageBitmap(it.picture);
        v.setPadding(Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5));
        return v;
    }

    static void show(MainActivity a, Consumer<String> pick) { show(a, pick, false); }

    static void show(MainActivity a, Consumer<String> pick, boolean own) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 14));
        View handle = new View(a);
        handle.setBackground(Ui.round(a, Theme.tint(0xFF44483F), 3));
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
        v.addView(Dress.rule(a, 0));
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
        if (own) names.add("Benim (CSH/EPS)");
        TextView[] chips = new TextView[names.size()];
        IntConsumer fill = which -> {
            last = which;
            grid.setTag(which);
            for (int i = 0; i < chips.length; i++)
                chips[i].setBackground(Ui.round(a, i == which ? Ui.LIGHT : Ui.CHIP, 18));
            ArrayList<String> kinds = new ArrayList<>();
            if (which < ShapeLibrary.ALL.length) for (String[] x : ShapeLibrary.ALL[which]) kinds.add(x[0]);
            else if (which == ShapeLibrary.ALL.length) for (String[] x : ShapeData.ALL) kinds.add(x[0]);
            else if (which == ShapeLibrary.ALL.length + 1) kinds.addAll(Arrays.asList(LineShapes.NAMES));
            grid.removeAllViews();
            if (own && which == names.size() - 1) { mine(a, d, grid, cell, which); return; }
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
        reload = () -> fill.accept(names.size() - 1);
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
        Press.watch(d.getWindow());
        Press.show(d);
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }
}
