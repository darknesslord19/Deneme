package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** The two full screen pages over faded artwork: the tour and "carry on where you left off". */
final class Cinema {
    private final MainActivity a;
    final Dialog dialog;
    private final FrameLayout root;
    private final ImageView art;
    private final View fade;
    private final LinearLayout body;

    private Cinema(MainActivity a) {
        this.a = a;
        dialog = new Dialog(a, android.R.style.Theme_Material_NoActionBar);
        root = new FrameLayout(a);
        art = new ImageView(a);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int high = a.getResources().getDisplayMetrics().heightPixels;
        root.addView(art, new FrameLayout.LayoutParams(-1, Math.round(high * .64f)));
        fade = new View(a);
        FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(-1, Math.round(high * .36f) + 2);
        f.topMargin = Math.round(high * .28f);
        root.addView(fade, f);
        body = Ui.column(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(20), 0, dp(20), dp(18));
        root.addView(body, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        dialog.setContentView(root);
        Window w = dialog.getWindow();
        w.setStatusBarColor(0);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private void show(Bitmap picture, int ground) {
        root.setBackgroundColor(ground);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{ground & 0x00FFFFFF, ground & 0x00FFFFFF | 0xC0000000, ground}));
        art.setImageBitmap(picture);
        art.setAlpha(0f);
        art.setScaleX(1.07f);
        art.setScaleY(1.07f);
        art.animate().alpha(1).scaleX(1).scaleY(1).setDuration(600);
        dialog.getWindow().setNavigationBarColor(ground);
    }

    private TextView words(String s, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(T.t(s));
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable glass(float radius, int color) {
        GradientDrawable g = Ui.round(a, color, radius);
        g.setStroke(dp(1), 0x38FFFFFF);
        return g;
    }

    private void head(String tag, String title, String facts, String desc) {
        TextView pill = words(tag, 11, Color.WHITE, false);
        pill.setLetterSpacing(.18f);
        pill.setPadding(dp(18), dp(7), dp(18), dp(7));
        pill.setBackground(glass(20, 0x1CFFFFFF));
        body.addView(pill, -2, -2);
        TextView t = words(title, 27, Color.WHITE, true);
        t.setPadding(0, dp(12), 0, dp(8));
        t.setShadowLayer(dp(6), 0, dp(2), 0x66000000);
        body.addView(t, -1, -2);
        body.addView(words(facts, 12.5f, 0xD9FFFFFF, false), -1, -2);
        TextView d = words(desc, 13, 0xA6FFFFFF, false);
        d.setPadding(dp(4), dp(9), dp(4), dp(16));
        d.setMinLines(2);
        body.addView(d, -1, -2);
    }

    private TextView button(LinearLayout row, String s, int width, float size, Runnable run) {
        TextView t = words(s, size, Color.WHITE, width > 60);
        t.setBackground(glass(40, 0x1FFFFFFF));
        t.setSingleLine();
        if (run != null) t.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(width), dp(56));
        p.setMargins(dp(7), 0, dp(7), 0);
        row.addView(t, p);
        return t;
    }

    private LinearLayout buttons() {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER);
        body.addView(r, -1, -2);
        return r;
    }

    // ---------- tour ----------

    private static final String[][] PAGES = {
            {"HOŞ GELDİN", "Tasarım stüdyon\ncebinde", "Afiş|Kartvizit|Davetiye|Sosyal medya", "Fikirden baskıya kadar her şey tek uygulamada."},
            {"KATMANLAR", "Her parça\nsenin kontrolünde", "Yazı|Şekil|Resim|Geçmiş", "Katman katman çalış, akıllı ızgarayla hizala, istediğin adıma dön."},
            {"YAPAY ZEKÂ", "Tek dokunuşla\nkusursuz fotoğraf", "Arka plan silme|Netleştirme|Onarma", "Her şey telefonunda işlenir, fotoğrafların dışarı çıkmaz."},
            {"BASKI", "Ekrandan\nkâğıda", "A0–A8|Zarf|Kartvizit|PDF", "Taşma payı ve kesim çizgileriyle yazıcıya hazır çıktı."},
            {"MARKAN", "Renklerin,\nlogon, tarzın", "Tema|Marka kiti|Koyu mod", "Bir kez kaydet, her tasarımda tek dokunuşla uygula."}};
    private static final int[] GROUNDS = {0xFF14302F, 0xFF1B2147, 0xFF241734, 0xFF3A1F1A, 0xFF16232C};

    static void tourOnce(MainActivity a) {
        if (!a.getSharedPreferences("intro", 0).getBoolean("seen2", false)) tour(a);
    }

    static void tour(MainActivity a) {
        Cinema c = new Cinema(a);
        int[] n = {0};
        Runnable[] fill = new Runnable[1];
        Runnable leave = c.dialog::dismiss;
        fill[0] = () -> {
            int i = n[0];
            c.body.removeAllViews();
            c.show(Art.page(i), GROUNDS[i]);
            StringBuilder facts = new StringBuilder();
            for (String one : PAGES[i][2].split("\\|")) facts.append(facts.length() > 0 ? "  •  " : "").append(T.t(one));
            c.head(PAGES[i][0], PAGES[i][1], facts.toString(), PAGES[i][3]);
            LinearLayout r = c.buttons();
            TextView back = c.button(r, "‹", 56, 24, () -> { n[0]--; fill[0].run(); });
            if (i == 0) back.setVisibility(View.INVISIBLE);
            boolean last = i == PAGES.length - 1;
            c.button(r, last ? "▶  " + T.t("Başla") : T.t("İleri") + "  ›", 170, 16, () -> {
                if (last) leave.run();
                else { n[0]++; fill[0].run(); }
            });
            c.button(r, "✕", 56, 18, leave);
            LinearLayout dots = Ui.row(c.a);
            dots.setPadding(c.dp(12), c.dp(8), c.dp(12), c.dp(8));
            dots.setBackground(c.glass(20, 0x40000000));
            for (int k = 0; k < PAGES.length; k++) {
                View dot = new View(c.a);
                dot.setBackground(Ui.round(c.a, k == i ? Color.WHITE : 0x66FFFFFF, 4));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(c.dp(k == i ? 26 : 7), c.dp(7));
                p.setMargins(c.dp(4), 0, c.dp(4), 0);
                dots.addView(dot, p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.topMargin = c.dp(16);
            c.body.addView(dots, p);
        };
        float[] down = new float[1];
        c.art.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) down[0] = e.getX();
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float moved = e.getX() - down[0];
                if (moved < -c.dp(50) && n[0] < PAGES.length - 1) { n[0]++; fill[0].run(); }
                if (moved > c.dp(50) && n[0] > 0) { n[0]--; fill[0].run(); }
            }
            return true;
        });
        c.dialog.setOnDismissListener(d -> a.getSharedPreferences("intro", 0).edit().putBoolean("seen2", true).apply());
        fill[0].run();
        Press.show(c.dialog);
    }

    // ---------- carry on ----------

    static void restore(MainActivity a, long saved) {
        Cinema c = new Cinema(a);
        List<Page> pages = a.pages();
        int[] n = {0};
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            Page page = pages.get(n[0]);
            Bitmap picture = Render.bitmap(page, 700);
            c.body.removeAllViews();
            c.show(Art.draft(picture), Theme.night ? Ui.BG | 0xFF000000 : 0xFF222222);
            if (pages.size() > 1) {
                LinearLayout strip = Ui.row(c.a);
                for (int i = 0; i < Math.min(pages.size(), 12); i++) {
                    int k = i;
                    ImageView one = new ImageView(c.a);
                    one.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    one.setImageBitmap(Render.bitmap(pages.get(i), 160));
                    one.setPadding(c.dp(2), c.dp(2), c.dp(2), c.dp(2));
                    one.setBackground(Ui.round(c.a, i == n[0] ? Color.WHITE : 0x30FFFFFF, 10));
                    one.setOnClickListener(v -> { n[0] = k; fill[0].run(); });
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(c.dp(54), c.dp(66));
                    p.setMargins(c.dp(5), 0, c.dp(5), c.dp(16));
                    strip.addView(one, p);
                }
                HorizontalScrollView scroll = new HorizontalScrollView(c.a);
                scroll.setHorizontalScrollBarEnabled(false);
                scroll.addView(strip);
                c.body.addView(scroll, -2, -2);
            }
            String name = page.name.isEmpty() ? T.t("Yarım kalan çalışman") : page.name;
            String facts = T.t("Tuval") + " " + (n[0] + 1) + " / " + pages.size() + "  •  " + page.layers.size() + " " + T.t("katman")
                    + "  •  " + page.w + "×" + page.h;
            c.head("KALDIĞIN YERDEN", name, facts, ago(saved) + "\n" + T.t("Her katman bıraktığın gibi duruyor."));
            LinearLayout r = c.buttons();
            c.button(r, "＋", 56, 22, () -> {
                Library.keep(a, "Yedek " + new java.text.SimpleDateFormat("dd.MM HH.mm", java.util.Locale.US).format(new java.util.Date()));
                a.startOver();
                c.dialog.dismiss();
                a.toast("Eski çalışma Projelerim'de duruyor");
            });
            c.button(r, "▶  " + T.t("Devam et"), 170, 16, () -> { a.showPage(n[0]); c.dialog.dismiss(); });
            c.button(r, "▤", 56, 20, () -> { c.dialog.dismiss(); Library.open(a); });
            LinearLayout labels = c.buttons();
            labels.setPadding(0, c.dp(6), 0, 0);
            String[] under = {"Yeni", "", "Projelerim"};
            for (int i = 0; i < 3; i++) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(c.dp(i == 1 ? 170 : 70), -2);
                labels.addView(c.words(under[i], 11, 0x99FFFFFF, false), p);
            }
        };
        fill[0].run();
        Press.show(c.dialog);
    }

    private static String ago(long saved) {
        long m = Math.max(0, (System.currentTimeMillis() - saved) / 60000);
        boolean day = m >= 1440, hour = m >= 60;
        long n = day ? m / 1440 : hour ? m / 60 : m;
        if (T.english) return m < 1 ? "Auto saved just now." : "Auto saved " + n + (day ? " day(s)" : hour ? " hour(s)" : " minute(s)") + " ago.";
        return m < 1 ? "Çalışman az önce otomatik kaydedildi." : "Çalışman " + n + (day ? " gün" : hour ? " saat" : " dakika") + " önce otomatik kaydedildi.";
    }
}
