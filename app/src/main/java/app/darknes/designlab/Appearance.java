package app.darknes.designlab;

import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.RadioButton;
import android.widget.LinearLayout;
import android.content.res.ColorStateList;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.*;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;

/** Theme mode, colours taken from the wallpaper, the app colour, palette style and language. */
final class Appearance {
    private Appearance() {}

    /** Set while the app is rebuilt for a new look, so this screen comes back. */
    static boolean again;
    static int scrolled;

    static void open(MainActivity a, Runnable behind) {
        Dialog d = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(Ui.BG);
        root.addView(PaperScreen.header(a, "Görünüm", d::dismiss));
        LinearLayout in = Ui.column(a);
        in.setPadding(dp(a, 14), dp(a, 4), dp(a, 14), dp(a, 28));
        ScrollView sv = new ScrollView(a);
        sv.addView(in);
        root.addView(sv, -1, -1);
        Runnable[] changed = {() -> {
            scrolled = sv.getScrollY();
            again = true;
            d.dismiss();
            behind.run();
            Store.save(a, a.pages());
            a.recreate();
        }};

        title(a, in, "Önizleme");
        LinearLayout.LayoutParams big = new LinearLayout.LayoutParams(dp(a, 210), dp(a, 160));
        big.gravity = Gravity.CENTER_HORIZONTAL;
        in.addView(mini(a, Theme.look(a, -1), false), big);

        title(a, in, "Tema modu");
        LinearLayout modes = card(a, in);
        LinearLayout seg = Ui.row(a);
        seg.setBackground(Ui.border(a, 0, 26));
        seg.setPadding(dp(a, 3), dp(a, 3), dp(a, 3), dp(a, 3));
        String[] names = {"Sistem", "Açık", "Koyu", "AMOLED"};
        String[] marks = {"cellphone", "white-balance-sunny", "weather-night", "circle"};
        for (int i = 0; i < names.length; i++) {
            int k = i;
            LinearLayout t = Ui.row(a);
            t.setGravity(Gravity.CENTER);
            t.addView(Icons.view(a, marks[i], Ui.INK), dp(a, 16), dp(a, 16));
            TextView word = Ui.text(a, names[i], 12);
            word.setSingleLine();
            word.setPadding(dp(a, 5), 0, 0, 0);
            t.addView(word);
            if (i == Theme.mode(a)) t.setBackground(Ui.round(a, Ui.LIGHT, 22));
            t.setOnClickListener(v -> {
                if (k == Theme.mode(a)) return;
                if (Theme.fixed(Theme.chosen(a)) || k < 2 && Theme.dim(a)) Settings.box(a).edit().putInt("theme", Theme.nearest(Theme.chosen(a))).apply();
                Settings.box(a).edit().putInt("mode", k).apply();
                changed[0].run();
            });
            seg.addView(t, new LinearLayout.LayoutParams(0, dp(a, 40), 1));
        }
        modes.addView(seg);
        boolean can = Build.VERSION.SDK_INT >= 31, on = can && Settings.box(a).getBoolean("dynamic", false);
        LinearLayout dyn = line(a, modes, "Dinamik renk", "Duvar kâğıdından renkler (Android 12 ve üzeri)");
        Switch sw = new Switch(a);
        sw.setChecked(on);
        sw.setEnabled(can);
        sw.setClickable(false);
        dyn.addView(sw);
        dyn.setOnClickListener(v -> {
            if (!can) { a.toast("Bu telefonda Android 12 gerekiyor"); return; }
            Settings.box(a).edit().putBoolean("dynamic", !on).apply();
            changed[0].run();
        });

        title(a, in, "Tema");
        LinearLayout themes = card(a, in);
        if (on) themes.addView(Ui.text(a, "Tema seçmek için Dinamik rengi kapatın.", 12));
        int chosen = Theme.chosen(a);
        themes.addView(row(a, 0, Theme.DIM, chosen, on, changed[0]));
        TextView dark = Ui.text(a, "Orta koyu temalar", 13);
        dark.setTypeface(Typeface.DEFAULT_BOLD);
        dark.setPadding(0, dp(a, 14), 0, 0);
        themes.addView(dark);
        themes.addView(row(a, Theme.DIM, Theme.VIVIDS, chosen, on, changed[0]));
        TextView vivid = Ui.text(a, "Canlı temalar", 13);
        vivid.setTypeface(Typeface.DEFAULT_BOLD);
        vivid.setPadding(0, dp(a, 14), 0, 0);
        themes.addView(vivid);
        themes.addView(row(a, Theme.VIVIDS, Theme.SETS.length, chosen, on, changed[0]));
        int style = Math.min(Theme.PALETTES.length - 1, Settings.box(a).getInt("palette", 0));
        LinearLayout pal = line(a, themes, "Palet stili", Theme.PALETTES[style]);
        pal.addView(Ui.text(a, "▸", 18));
        pal.setOnClickListener(v -> palettes(a, style, changed[0]));

        title(a, in, "Dil");
        LinearLayout languages = card(a, in);
        String[] all = {"Sistem dili", "Türkçe", "English"};
        for (int i = 0; i < all.length; i++) {
            int k = i;
            boolean now = i == Settings.box(a).getInt("language", 1);
            TextView t = Ui.text(a, all[i], 14);
            t.setGravity(Gravity.CENTER);
            if (now) t.setBackground(Ui.round(a, Ui.LIGHT, 22));
            t.setOnClickListener(v -> {
                if (k == Settings.box(a).getInt("language", 1)) return;
                Settings.box(a).edit().putInt("language", k).apply();
                changed[0].run();
            });
            languages.addView(t, -1, dp(a, 42));
        }

        d.setContentView(root);
        Window w = d.getWindow();
        w.setStatusBarColor(Ui.BAR);
        w.setNavigationBarColor(Ui.BAR);
        w.getDecorView().setSystemUiVisibility(Theme.night ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        Press.show(d);
        int back = scrolled;
        scrolled = 0;
        sv.post(() -> sv.scrollTo(0, back));
    }

    private static View row(MainActivity a, int from, int to, int chosen, boolean on, Runnable changed) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(a);
        row.setPadding(0, dp(a, 8), 0, 0);
        for (int i = from; i < to; i++) {
            int k = i;
            boolean mine = i == chosen && !on;
            LinearLayout one = Ui.column(a);
            one.addView(mini(a, Theme.look(a, i), mine), dp(a, 102), dp(a, 132));
            TextView name = Ui.text(a, Theme.NAMES[i], 12);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine();
            if (mine) { name.setTextColor(Ui.GREEN); name.setTypeface(Typeface.DEFAULT_BOLD); }
            one.addView(name, dp(a, 102), -2);
            one.setAlpha(on ? .45f : 1);
            one.setOnClickListener(v -> {
                if (on || k == chosen) return;
                Settings.box(a).edit().putInt("theme", k).apply();
                changed.run();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = dp(a, 12);
            row.addView(one, p);
        }
        hs.addView(row);
        if (chosen >= from && chosen < to) hs.post(() -> hs.scrollTo(Math.max(0, (chosen - from - 1) * dp(a, 114)), 0));
        return hs;
    }

    private static int dp(MainActivity a, float v) { return Ui.dp(a, v); }

    private static void title(MainActivity a, LinearLayout in, String s) {
        TextView t = Ui.text(a, s, 14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Ui.GREEN);
        t.setPadding(dp(a, 6), dp(a, 16), 0, dp(a, 8));
        in.addView(t);
    }

    private static LinearLayout card(MainActivity a, LinearLayout in) {
        LinearLayout c = Ui.column(a);
        c.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14));
        c.setBackground(Ui.round(a, Ui.CARD, 24));
        in.addView(c, -1, -2);
        return c;
    }

    private static LinearLayout line(MainActivity a, LinearLayout in, String title, String sub) {
        View rule = new View(a);
        rule.setBackgroundColor(Ui.LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(a, 1));
        p.setMargins(0, dp(a, 12), 0, dp(a, 12));
        in.addView(rule, p);
        LinearLayout r = Ui.row(a);
        LinearLayout words = Ui.column(a);
        words.addView(Ui.text(a, title, 15));
        words.addView(Ui.text(a, sub, 12));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        in.addView(r);
        return r;
    }

    /** A little picture of the app in one set of colours: ground, main, light, card, ink, line. */
    private static View mini(MainActivity a, int[] c, boolean chosen) {
        return new View(a) {
            @Override protected void onDraw(Canvas canvas) {
                float w = getWidth(), h = getHeight(), edge = dp(a, chosen ? 2.5f : 1);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(c[0]);
                canvas.drawRoundRect(edge, edge, w - edge, h - edge, dp(a, 18), dp(a, 18), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(edge);
                p.setColor(chosen ? c[1] : c[5]);
                canvas.drawRoundRect(edge, edge, w - edge, h - edge, dp(a, 18), dp(a, 18), p);
                p.setStyle(Paint.Style.FILL);
                float m = w * .1f;
                box(canvas, p, c[1], m, h * .08f, m + w * .1f, h * .08f + w * .1f, w);
                box(canvas, p, c[2], m + w * .15f, h * .085f, w - m, h * .085f + w * .08f, dp(a, 4));
                box(canvas, p, c[3], m, h * .24f, w - m, h * .54f, dp(a, 10));
                box(canvas, p, c[1], m * 1.6f, h * .35f, w * .45f, h * .43f, w);
                box(canvas, p, c[4], w - m * 1.6f - w * .1f, h * .39f - w * .05f, w - m * 1.6f, h * .39f + w * .05f, w);
                float one = (w - 2 * m - 2 * m * .4f) / 3;
                for (int i = 0; i < 3; i++) box(canvas, p, c[2], m + i * (one + m * .4f), h * .62f, m + i * (one + m * .4f) + one, h * .73f, dp(a, 5));
                box(canvas, p, c[4], m, h * .81f, w - m, h * .92f, w);
            }
        };
    }

    private static void box(Canvas c, Paint p, int color, float l, float t, float r, float b, float round) {
        p.setColor(color);
        float k = Math.min(round, (b - t) / 2);
        c.drawRoundRect(l, t, r, b, k, k, p);
    }

    /** The palette styles, each with dots showing its colours. */
    private static void palettes(MainActivity a, int style, Runnable changed) {
        LinearLayout list = Ui.column(a);
        list.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 14), 0);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(list);
        AlertDialog d = new Ask(a).setTitle("Palet stili").setView(scroll).setNegativeButton("İptal", null).show();
        for (int i = 0; i < Theme.PALETTES.length; i++) {
            int k = i;
            LinearLayout r = Ui.row(a);
            r.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 12), 0);
            if (k == style) r.setBackground(Ui.round(a, Ui.LIGHT, 18));
            RadioButton radio = new RadioButton(a);
            radio.setChecked(k == style);
            radio.setClickable(false);
            radio.setButtonTintList(ColorStateList.valueOf(k == style ? Ui.GREEN : Ui.EDGE));
            r.addView(radio);
            TextView name = Ui.text(a, T.t(Theme.PALETTES[k]), 15);
            name.setTextColor(Ui.INK);
            name.setPadding(Ui.dp(a, 8), 0, 0, 0);
            r.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout dots = Ui.row(a);
            dots.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            dots.setBackground(Ui.round(a, 0xFFE9E5E4, 14));
            for (int c : Theme.dots(a, k)) {
                View dot = new View(a);
                dot.setBackground(Ui.round(a, c, 8));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16));
                p.setMargins(Ui.dp(a, 1), 0, Ui.dp(a, 1), 0);
                dots.addView(dot, p);
            }
            r.addView(dots);
            r.setOnClickListener(v -> {
                d.dismiss();
                if (k == style) return;
                Settings.box(a).edit().putInt("palette", k).apply();
                changed.run();
            });
            Press.press(r, 18);
            list.addView(r, -1, Ui.dp(a, 48));
        }
    }
}
