package app.darknes.designlab;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** The small bar under the canvas and the "Akıllı ızgara" sheet. */
final class GridUi {
    private final Context c;
    private final Runnable changed;
    private final int width, height;
    private LinearLayout in;
    private ScrollView scroll;
    private Dialog dialog;

    private GridUi(Context c, int width, int height, Runnable changed) {
        this.c = c;
        this.width = width;
        this.height = height;
        this.changed = changed;
    }

    static int mode(Context c) { return c.getApplicationContext().getSharedPreferences("grid", 0).getInt("mode", 0); }

    // ---------- the bar ----------

    static void fill(LinearLayout bar, int width, int height, Runnable changed) {
        Context c = bar.getContext();
        SmartGrid.load(c);
        Runnable again = () -> { fill(bar, width, height, changed); changed.run(); };
        bar.removeAllViews();
        bar.setBackground(Ui.round(c, 0xF0585C60, 26));
        int pad = Ui.dp(c, 3);
        bar.setPadding(pad, pad, pad, pad);
        GridUi u = new GridUi(c, width, height, changed);
        String[] names = {"Kılavuzlar", "Akıllı ızgara"}, icons = {"grid", "checkerboard"};
        for (int i = 0; i < 2; i++) {
            int k = i;
            boolean on = mode(c) == i;
            LinearLayout pill = Ui.row(c);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(u.dp(12), 0, u.dp(14), 0);
            pill.setBackground(Ui.round(c, on ? Ui.GREEN : Ui.BAR, 20));
            pill.addView(Icons.view(c, icons[i], on ? Color.WHITE : Ui.INK), u.dp(18), u.dp(18));
            TextView t = u.bold(names[i], 13);
            t.setTextColor(on ? Color.WHITE : Ui.INK);
            t.setPadding(u.dp(7), 0, 0, 0);
            pill.addView(t);
            pill.setOnClickListener(v -> { SmartGrid.set("mode", k); again.run(); });
            u.gap(bar, pill, -2);
        }
        boolean magnet = SmartGrid.on("smart");
        u.gap(bar, u.roundIcon("magnet", magnet ? Ui.LIGHT : Ui.BAR, () -> { SmartGrid.set("smart", !magnet); again.run(); }), 38);
        u.gap(bar, u.roundIcon("tune-variant", Ui.BAR, () -> u.sheet(again)), 38);
    }

    private void gap(LinearLayout bar, View v, int wide) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(wide < 0 ? -2 : dp(wide), dp(38));
        p.setMargins(dp(2), 0, dp(2), 0);
        bar.addView(v, p);
    }

    private View roundIcon(String name, int color, Runnable run) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(Ui.round(c, color, 20));
        f.addView(Icons.view(c, name, Ui.INK), new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        f.setOnClickListener(v -> run.run());
        return f;
    }

    // ---------- the sheet ----------

    private void sheet(Runnable again) {
        dialog = new Dialog(c, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(c);
        root.setBackgroundColor(Ui.BG);
        View handle = new View(c);
        handle.setBackground(Ui.round(c, Ui.INK, 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(28), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = dp(12);
        root.addView(handle, hp);
        handle.setOnClickListener(v -> dialog.dismiss());

        LinearLayout head = Ui.row(c);
        head.setPadding(dp(14), dp(14), dp(14), dp(10));
        head.addView(roundIcon("tune-variant", Ui.LIGHT, dialog::dismiss), dp(38), dp(38));
        LinearLayout names = Ui.column(c);
        names.setPadding(dp(12), 0, 0, 0);
        names.addView(bold("Akıllı ızgara", 19));
        names.addView(Ui.text(c, "Kılavuzlar, yapışma ve mesafeler", 12));
        head.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(roundIcon("refresh", Ui.CHIP, () -> { SmartGrid.reset(); fillSheet(); changed.run(); }), dp(38), dp(38));
        root.addView(head);
        root.addView(Dress.rule(c, 0));

        FrameLayout stage = new FrameLayout(c);
        stage.setBackground(Ui.round(c, Ui.BAR, 20));
        stage.addView(preview(), new FrameLayout.LayoutParams(dp(170), dp(170), Gravity.CENTER));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(186));
        sp.setMargins(dp(14), 0, dp(14), 0);
        root.addView(stage, sp);
        TextView about = Ui.text(c, "Canlı önizleme: ortadaki katman tasarımınızda olacağı gibi kayar ve yapışır", 12);
        about.setPadding(dp(18), dp(8), dp(18), dp(6));
        root.addView(about);

        in = Ui.column(c);
        in.setPadding(dp(18), 0, dp(18), dp(28));
        scroll = new ScrollView(c);
        scroll.addView(in);
        root.addView(scroll, -1, -1);
        fillSheet();
        dialog.setContentView(root);
        dialog.setOnDismissListener(x -> again.run());
        Press.watch(dialog.getWindow());
        Window w = dialog.getWindow();
        w.setStatusBarColor(Ui.BG);
        w.setNavigationBarColor(Ui.BG);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        Press.show(dialog);
    }

    private void fillSheet() {
        in.removeAllViews();
        section("ruler", "Akıllı kılavuzlar");
        toggle("smart", "Akıllı kılavuzlar", "Sürüklerken katmanları hizalar");
        toggle("canvas", "Tuvale yapış", "Tasarımın kenarları ve merkezi");
        toggle("layers", "Katmanlara yapış", "Diğer katmanların kenarları ve merkezleri");
        toggle("equal", "Eşit aralık", "Komşuların tam ortası veya onların bıraktığı aynı boşluk");
        toggle("diagonal", "Çapraz yapışma", "Diğer katmanlardan ve tuval köşelerinden çıkan 45 derecelik çizgilere ortalama");
        toggle("distances", "Mesafeleri göster", "Sürüklerken tasarım pikseli cinsinden boşluklar");
        slider("magnet", "Mıknatıs gücü", "strength", 0, 25, 25,
                v -> v == 0 ? "Kapalı" : v < 4 ? "Hafif" : v < 9 ? "Normal" : v < 16 ? "Güçlü" : "Çok güçlü");

        section("checkerboard", "Izgara");
        in.addView(Ui.text(c, "Izgara modu", 14));
        in.addView(Ui.segmented(c, new String[]{"Kılavuzlar", "Akıllı ızgara"}, null, mode(c), k -> { SmartGrid.set("mode", k); changed.run(); }));
        note("Katmanlara ve tuvale akıllı hizalamalı kare, noktalı veya izometrik ızgara");
        in.addView(Ui.segmented(c, new String[]{"Çizgiler", "Noktalar", "İzometrik"}, null, SmartGrid.num("gridStyle"),
                k -> { SmartGrid.set("gridStyle", k); changed.run(); }));
        slider("view-grid", "Hücre boyutu", "cell", 10, 300, 0, v -> v + " px");
        title("Kompozisyon katmanı");
        note("Tüm tuval üzerinde klasik kadraj kılavuzu: üçte bir kuralı, fi ızgarası, köşegenler, altın üçgenler ya da altın sarmal; konuyu güçlü çizgilere yerleştirmek için.");
        chips(SmartGrid.COMPOSITIONS, SmartGrid.num("composition"), k -> { SmartGrid.set("composition", k); again(); });
        slider("format-line-spacing", "Taban çizgisi ızgarası", "baseline", 0, 200, 0, v -> v == 0 ? "Kapalı" : v + " px");
        title("Kılavuz düzeni");
        chips(SmartGrid.LAYOUTS, -1, k -> { SmartGrid.set("mode", 0); SmartGrid.layout(k); again(); });

        section("view-column", "Sütunlar ve satırlar");
        note("Photoshop'un Yeni Kılavuz Düzeni gibi sütun düzeni için kılavuzlar: her kenarda kenar boşluğu ve sütun ile satırlar arasında oluk.");
        slider("view-column", "Sütunlar", "columns", 0, 24, 24, v -> v == 0 ? "Yok" : "" + v);
        slider("view-split-vertical", "Satırlar", "rows", 0, 24, 24, v -> v == 0 ? "Yok" : "" + v);
        slider("swap-horizontal", "Oluk", "gutter", 0, 200, 0, v -> v + " px");
        slider("border-all", "Kenar boşluğu", "margin", 0, 300, 0, v -> v + " px");
        LinearLayout two = Ui.row(c);
        two.setPadding(0, dp(10), 0, 0);
        TextView make = button("Kılavuz oluştur", Ui.LIGHT, () -> { SmartGrid.set("mode", 0); SmartGrid.columns(width, height); again(); });
        TextView clear = button("Kılavuzları temizle", 0, () -> { SmartGrid.clearGuides(); again(); });
        clear.setBackground(Ui.border(c, 0, 24));
        two.addView(make, new LinearLayout.LayoutParams(0, dp(46), 1));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(46), 1);
        cp.leftMargin = dp(8);
        two.addView(clear, cp);
        in.addView(two);

        section("palette-outline", "Görünüm");
        colors("Kılavuz rengi", "guideColor");
        colors("Mesafe rengi", "distanceColor");
        colors("Izgara rengi", "gridColor");
        slider("minus", "Kalınlık", "thick", 5, 40, 0, v -> (v / 10f) + " dp");
        in.addView(Ui.segmented(c, new String[]{"Düz", "Kesik çizgili", "Noktalı"}, null, SmartGrid.num("line"),
                k -> { SmartGrid.set("line", k); changed.run(); }));
        slider("format-size", "Mesafe metin boyutu", "textSize", 80, 180, 0, v -> (v / 10f) + " sp");
    }

    /** Draws the sheet again where it was. */
    private void again() {
        int at = scroll.getScrollY();
        fillSheet();
        scroll.post(() -> scroll.scrollTo(0, at));
        changed.run();
    }

    private void section(String icon, String name) {
        LinearLayout r = Ui.row(c);
        r.setPadding(0, dp(16), 0, dp(10));
        r.addView(Icons.view(c, icon, Ui.GREEN), dp(18), dp(18));
        TextView t = bold(name, 14);
        t.setTextColor(Ui.GREEN);
        t.setPadding(dp(8), 0, 0, 0);
        r.addView(t);
        in.addView(r);
    }

    private void title(String s) {
        TextView t = Ui.text(c, s, 14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(12), 0, dp(2));
        in.addView(t);
    }

    private void note(String s) {
        TextView t = Ui.text(c, s, 12);
        t.setPadding(0, 0, 0, dp(6));
        in.addView(t);
    }

    private void toggle(String key, String name, String about) {
        LinearLayout r = Ui.row(c);
        r.setPadding(0, dp(10), 0, dp(10));
        LinearLayout words = Ui.column(c);
        words.addView(Ui.text(c, name, 15));
        words.addView(Ui.text(c, about, 12));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        View knob = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float w = getWidth(), h = getHeight(), mid = h / 2;
                boolean on = SmartGrid.on(key);
                p.setStyle(Paint.Style.FILL);
                p.setColor(on ? Ui.GREEN : Ui.CHIP);
                canvas.drawRoundRect(dp(1), dp(1), w - dp(1), h - dp(1), mid, mid, p);
                if (!on) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(2));
                    p.setColor(0xFF75777A);
                    canvas.drawRoundRect(dp(1), dp(1), w - dp(1), h - dp(1), mid, mid, p);
                    p.setStyle(Paint.Style.FILL);
                } else p.setColor(Color.WHITE);
                canvas.drawCircle(on ? w - mid : mid, mid, dp(on ? 10 : 7), p);
            }
        };
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(dp(46), dp(27));
        kp.leftMargin = dp(10);
        r.addView(knob, kp);
        r.setOnClickListener(v -> { SmartGrid.set(key, !SmartGrid.on(key)); knob.invalidate(); changed.run(); });
        in.addView(r);
    }

    /** A value chip over a thick track with a bar for a thumb; dots when the steps are few. */
    private void slider(String icon, String name, String key, int min, int max, int dots, IntFunction<String> words) {
        LinearLayout head = Ui.row(c);
        head.setPadding(0, dp(8), 0, 0);
        head.addView(Icons.view(c, icon, Ui.INK), dp(16), dp(16));
        TextView t = Ui.text(c, name, 14);
        t.setPadding(dp(8), 0, 0, 0);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = Ui.text(c, words.apply(SmartGrid.num(key)), 11);
        value.setBackground(Ui.round(c, Ui.LIGHT, 14));
        value.setPadding(dp(9), dp(2), dp(9), dp(2));
        head.addView(value);
        in.addView(head);
        View track = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float w = getWidth(), mid = getHeight() / 2f, half = dp(7);
                float x = dp(2) + (w - dp(4)) * (SmartGrid.num(key) - min) / (max - min);
                p.setColor(Ui.LIGHT);
                if (x + dp(6) < w) canvas.drawRoundRect(x + dp(6), mid - half, w, mid + half, dp(4), dp(4), p);
                p.setColor(Ui.GREEN);
                if (x - dp(6) > 0) canvas.drawRoundRect(0, mid - half, x - dp(6), mid + half, dp(4), dp(4), p);
                for (int i = 1; i < dots; i++) {
                    float at = w * i / dots;
                    p.setColor(at < x ? Color.WHITE : Ui.GREEN);
                    canvas.drawCircle(at, mid, dp(1.5f), p);
                }
                p.setColor(Ui.GREEN);
                canvas.drawRoundRect(x - dp(2), dp(3), x + dp(2), getHeight() - dp(3), dp(2), dp(2), p);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
                float at = Math.max(0, Math.min(1, (e.getX() - dp(2)) / (getWidth() - dp(4))));
                int n = min + Math.round((max - min) * at);
                if (n != SmartGrid.num(key)) {
                    SmartGrid.set(key, n);
                    value.setText(words.apply(n));
                    invalidate();
                    changed.run();
                }
                return true;
            }
        };
        in.addView(track, -1, dp(36));
    }

    private void chips(String[] names, int chosen, IntConsumer pick) {
        LinearLayout row = Ui.row(c);
        for (int i = 0; i < names.length; i++) {
            int k = i;
            TextView t = button(names[i], i == chosen ? Ui.LIGHT : 0, () -> pick.accept(k));
            if (i != chosen) t.setBackground(Ui.border(c, 0, 10));
            else t.setBackground(Ui.round(c, Ui.LIGHT, 10));
            t.setPadding(dp(14), 0, dp(14), 0);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(36));
            p.rightMargin = dp(8);
            row.addView(t, p);
        }
        HorizontalScrollView h = new HorizontalScrollView(c);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(row);
        h.setPadding(0, dp(4), 0, dp(4));
        in.addView(h);
    }

    private TextView button(String s, int color, Runnable run) {
        TextView t = Ui.text(c, s, 13);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(c, color, 24));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private void colors(String name, String key) {
        TextView t = Ui.text(c, name, 14);
        t.setPadding(0, dp(6), 0, dp(6));
        in.addView(t);
        View row = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float step = getWidth() / (float) SmartGrid.COLORS.length, mid = getHeight() / 2f, r = Math.min(step, getHeight()) / 2 - dp(2);
                for (int i = 0; i < SmartGrid.COLORS.length; i++) {
                    float x = step * (i + .5f);
                    boolean on = SmartGrid.num(key) == SmartGrid.COLORS[i];
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(SmartGrid.COLORS[i]);
                    canvas.drawCircle(x, mid, on ? r - dp(3) : r, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(on ? 2 : 1));
                    p.setColor(on ? Ui.GREEN : Ui.LINE);
                    canvas.drawCircle(x, mid, on ? r : r - dp(.5f), p);
                }
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    int i = (int) (e.getX() / (getWidth() / (float) SmartGrid.COLORS.length));
                    SmartGrid.set(key, SmartGrid.COLORS[Math.max(0, Math.min(SmartGrid.COLORS.length - 1, i))]);
                    invalidate();
                    changed.run();
                }
                return true;
            }
        };
        in.addView(row, -1, dp(36));
    }

    /** Two still layers and one that wanders between them, snapping as it would on the page. */
    private View preview() {
        final float side = 600;
        final List<SmartGrid.Box> still = Arrays.asList(new SmartGrid.Box(75, 320, 110, 180), new SmartGrid.Box(525, 385, 120, 160));
        return new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final long begun = SystemClock.uptimeMillis();
            @Override protected void onDraw(Canvas canvas) {
                float scale = getWidth() / side, d = getResources().getDisplayMetrics().density;
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF2B2D31);
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), dp(8), dp(8), p);
                p.setStrokeWidth(1);
                for (int i = 1; i < 24; i++) {
                    p.setColor(i % 4 == 0 ? 0x80FFFFFF : 0x30FFFFFF);
                    canvas.drawLine(i * getWidth() / 24f, 0, i * getWidth() / 24f, getHeight(), p);
                    canvas.drawLine(0, i * getHeight() / 24f, getWidth(), i * getHeight() / 24f, p);
                }
                float t = (SystemClock.uptimeMillis() - begun) / 1000f;
                SmartGrid.Box moving = new SmartGrid.Box(300 + 130 * (float) Math.sin(t * .9), 250 + 140 * (float) Math.sin(t * .57), 125, 135);
                SmartGrid.Result r = SmartGrid.snap(moving, still, side, side, SmartGrid.num("strength") * 3, false);
                int[] tones = {0xFFD3E8EF, 0xFFE3DCFD};
                for (int i = 0; i < 2; i++) {
                    SmartGrid.Box b = still.get(i);
                    p.setColor(tones[i]);
                    canvas.drawRoundRect(b.l() * scale, b.t() * scale, b.r() * scale, b.b() * scale, dp(5), dp(5), p);
                }
                p.setColor(Ui.LIGHT);
                float x = r.cx * scale, y = r.cy * scale, hw = moving.w * scale / 2, hh = moving.h * scale / 2;
                canvas.drawRoundRect(x - hw, y - hh, x + hw, y + hh, dp(5), dp(5), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(1.5f));
                p.setColor(Ui.GREEN);
                canvas.drawRoundRect(x - hw, y - hh, x + hw, y + hh, dp(5), dp(5), p);
                SmartGrid.result(canvas, r, 0, 0, scale, side, side, d * .85f);
                postInvalidateDelayed(32);
            }
        };
    }

    private TextView bold(String s, int sp) {
        TextView t = Ui.text(c, s, sp);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(float v) { return Ui.dp(c, v); }
}
