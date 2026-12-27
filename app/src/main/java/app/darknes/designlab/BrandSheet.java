package app.darknes.designlab;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** The brand kit: a live card of the brand, then logo, name, four colours and the lettering. */
final class BrandSheet {
    private static final String[] ROLES = {"Yazı", "Şekil", "Zemin", "Vurgu"};
    private static final int[] START = {0xFF0F766E, 0xFFF59E0B, 0xFFFFFFFF, 0xFF134E4A};
    private static final int[][] PALETTES = {START,
            {0xFFF8FAFC, 0xFFD4A24E, 0xFF14161C, 0xFF8A6A2F}, {0xFF3B1D5E, 0xFFFF6FAE, 0xFFFDF0F7, 0xFF7C4DFF},
            {0xFF10345F, 0xFF4CC9F0, 0xFFEEF6FF, 0xFF1B6FD1}, {0xFF2D3B14, 0xFFBFC95A, 0xFFF4F1DE, 0xFF8A9A3C},
            {0xFF5A1A12, 0xFFE4572E, 0xFFFBEEE2, 0xFFA8321F}};
    private static final String[][] FONTS = {{"Kalın", "Poppins Kalın.ttf"}, {"Serif", "Lora.ttf"},
            {"El yazısı", "Chorus El Yazısı.otf"}, {"Daktilo", "Daktilo.otf"}, {"Sade", "Inter.otf"}};

    private final MainActivity a;
    private final Dialog dialog;
    private final LinearLayout body;
    private LinearLayout hero;
    private TextView heroMark, heroName, heroNote, heroButton;

    static void open(MainActivity a) { new BrandSheet(a); }

    static SharedPreferences kit(Context c) { return c.getSharedPreferences("brand", Context.MODE_PRIVATE); }

    static int color(Context c, int i) { return kit(c).getInt("color" + i, START[i]); }

    private static File logo(Context c) { return new File(c.getFilesDir(), "brand-logo.png"); }

    private BrandSheet(MainActivity a) {
        this.a = a;
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = Ui.column(a);
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(Ui.BG);
        float r = dp(26);
        sheet.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(sheet);
        root.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout head = Ui.row(a);
        head.addView(Ui.round(a, "close", 36, Ui.CHIP, v -> dialog.dismiss()));
        TextView title = Ui.text(a, "Marka kiti", 19);
        title.setTextColor(Ui.INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(12), 0, 0, 0);
        head.addView(title);
        root.addView(head);

        body = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        Switch sign = new Switch(a);
        sign.setText(T.t("Logo ve marka adını da tasarıma koy"));
        sign.setTextSize(13);
        sign.setTextColor(Ui.INK);
        sign.setChecked(kit(a).getBoolean("sign", true));
        sign.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.GREEN));
        sign.setPadding(dp(6), dp(8), dp(6), 0);
        sign.setOnCheckedChangeListener((v, on) -> kit(a).edit().putBoolean("sign", on).apply());
        root.addView(sign, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout foot = Ui.row(a);
        foot.setPadding(0, dp(10), 0, 0);
        foot.addView(pill("+ Logoyu ekle", Ui.CHIP, Ui.INK, () -> {
            Bitmap b = picture();
            if (b == null) { a.toast("Önce logo seç"); return; }
            dialog.dismiss();
            a.addPicture(b, .3f);
        }), new LinearLayout.LayoutParams(-2, dp(46)));
        LinearLayout.LayoutParams go = new LinearLayout.LayoutParams(0, dp(46), 1);
        go.leftMargin = dp(8);
        foot.addView(pill("Tasarıma uygula", Ui.GREEN, on(Ui.GREEN), () -> { dialog.dismiss(); apply(); }), go);
        root.addView(foot);

        dialog.setContentView(root);
        fill();
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, Math.round(a.getResources().getDisplayMetrics().heightPixels * .9f));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.4f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private static int on(int ground) {
        return Color.luminance(ground) > .36f ? 0xFF1B1D12 : Color.WHITE;
    }

    private Bitmap picture() {
        return logo(a).exists() ? BitmapFactory.decodeFile(logo(a).getPath()) : null;
    }

    private TextView pill(String s, int ground, int ink, Runnable run) {
        TextView t = Ui.text(a, s, 14);
        t.setTextColor(ink);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), 0, dp(16), 0);
        t.setBackground(Ui.round(a, ground, 23));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private LinearLayout card(String title, String note) {
        LinearLayout c = Ui.column(a);
        c.setPadding(dp(13), dp(11), dp(13), dp(13));
        c.setBackground(Ui.border(a, Ui.BAR, 20));
        LinearLayout line = Ui.row(a);
        TextView t = Ui.text(a, title, 12);
        t.setTextColor(Ui.INK);
        line.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView n = Ui.text(a, note, 11);
        n.setTextColor(Ui.INK);
        n.setAlpha(.65f);
        line.addView(n);
        c.addView(line);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        body.addView(c, p);
        return c;
    }

    /** The logo, or the first letters of the name when there is none yet. */
    private void mark(TextView into, String name, int ink, int ring) {
        Bitmap b = picture();
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.TRANSPARENT);
        circle.setStroke(dp(3), ring);
        if (b != null) {
            into.setText("");
            float k = dp(52) / (float) Math.max(b.getWidth(), b.getHeight());
            android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(a.getResources(),
                    Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true));
            d.setGravity(Gravity.CENTER);
            into.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{circle, d}));
            return;
        }
        StringBuilder caps = new StringBuilder();
        for (char ch : name.toCharArray()) if (Character.isUpperCase(ch) && caps.length() < 2) caps.append(ch);
        into.setText(caps.length() > 0 ? caps.toString() : name.substring(0, Math.min(2, name.length())));
        into.setTextColor(ink);
        into.setBackground(circle);
    }

    private void preview() {
        String name = kit(a).getString("name", "");
        if (name.trim().isEmpty()) name = "Markan";
        Typeface face = Fonts.face(kit(a).getString("font", Fonts.ASSET + FONTS[0][1]), kit(a).getBoolean("bold", false));
        hero.setBackground(Ui.border(a, color(a, 2), 22));
        mark(heroMark, name, color(a, 0), color(a, 1));
        heroMark.setTypeface(face);
        heroName.setText(name);
        heroName.setTextColor(color(a, 0));
        heroName.setTypeface(face);
        heroNote.setTextColor(color(a, 3));
        heroButton.setTextColor(color(a, 2));
        heroButton.setBackground(Ui.round(a, color(a, 1), 18));
    }

    private void choose(int[] colours) {
        SharedPreferences.Editor e = kit(a).edit();
        for (int i = 0; i < colours.length; i++) e.putInt("color" + i, colours[i]);
        e.apply();
        fill();
    }

    private void fill() {
        body.removeAllViews();
        hero = Ui.column(a);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(12), dp(16), dp(12), dp(16));
        heroMark = new TextView(a);
        heroMark.setTextSize(24);
        heroMark.setGravity(Gravity.CENTER);
        hero.addView(heroMark, dp(72), dp(72));
        heroName = new TextView(a);
        heroName.setTextSize(23);
        heroName.setSingleLine();
        heroName.setGravity(Gravity.CENTER);
        hero.addView(heroName);
        heroNote = new TextView(a);
        heroNote.setText(T.t("Tasarımın böyle görünecek"));
        heroNote.setTextSize(12);
        hero.addView(heroNote);
        heroButton = new TextView(a);
        heroButton.setText(T.t("HEMEN İNCELE"));
        heroButton.setTextSize(11);
        heroButton.setTypeface(Typeface.DEFAULT_BOLD);
        heroButton.setPadding(dp(18), dp(6), dp(18), dp(6));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-2, -2);
        hp.topMargin = dp(9);
        hero.addView(heroButton, hp);
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(-1, -2);
        first.topMargin = dp(10);
        body.addView(hero, first);

        LinearLayout who = card("Logo ve marka adı", "");
        LinearLayout line = Ui.row(a);
        line.setPadding(0, dp(8), 0, 0);
        EditText name = new EditText(a);
        name.setSingleLine();
        name.setTextSize(15);
        name.setTextColor(Ui.INK);
        name.setHint(T.t("Marka adı"));
        name.setHintTextColor(Ui.EDGE);
        name.setBackground(Ui.border(a, Ui.BG, 14));
        name.setPadding(dp(13), 0, dp(13), 0);
        name.setText(kit(a).getString("name", ""));
        name.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { kit(a).edit().putString("name", e.toString()).apply(); preview(); }
        });
        line.addView(name, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(44));
        lp.leftMargin = dp(8);
        line.addView(pill("Logo seç", Ui.CHIP, Ui.INK, () -> a.pickPictures(false, list -> {
            if (list.isEmpty()) return;
            try (OutputStream out = new FileOutputStream(logo(a))) {
                Fx.fitInside(list.get(0), 1200).compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                a.toast("Logo kaydedilemedi");
            }
            fill();
        })), lp);
        who.addView(line);

        LinearLayout colours = card("Renkler", "değiştirmek için dokun");
        LinearLayout four = Ui.row(a);
        four.setPadding(0, dp(8), 0, 0);
        for (int i = 0; i < ROLES.length; i++) {
            int k = i;
            LinearLayout one = Ui.column(a);
            one.setGravity(Gravity.CENTER_HORIZONTAL);
            View dot = new View(a);
            GradientDrawable g = Ui.round(a, color(a, i), 14);
            g.setStroke(dp(1), Ui.EDGE);
            dot.setBackground(g);
            one.addView(dot, -1, dp(50));
            TextView role = Ui.text(a, ROLES[i], 11);
            role.setTextColor(Ui.INK);
            role.setGravity(Gravity.CENTER);
            one.addView(role);
            TextView hex = Ui.text(a, String.format("#%06X", color(a, i) & 0xFFFFFF), 10);
            hex.setTextColor(Ui.INK);
            hex.setAlpha(.6f);
            hex.setGravity(Gravity.CENTER);
            one.addView(hex);
            one.setOnClickListener(v -> Ui.picker(a, color(a, k), c -> {
                kit(a).edit().putInt("color" + k, c).apply();
                Ui.keep(a, c, true);
                fill();
            }, null));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.leftMargin = i == 0 ? 0 : dp(8);
            four.addView(one, p);
        }
        colours.addView(four);
        LinearLayout sets = Ui.row(a);
        for (int[] set : PALETTES) {
            boolean now = true;
            for (int i = 0; i < set.length; i++) now &= color(a, i) == set[i];
            LinearLayout strip = Ui.row(a);
            strip.setPadding(dp(3), dp(3), dp(3), dp(3));
            strip.setBackground(Ui.round(a, now ? Ui.GREEN : Color.TRANSPARENT, 17));
            for (int i = 0; i < set.length; i++) {
                View v = new View(a);
                v.setBackgroundColor(set[i]);
                strip.addView(v, dp(17), dp(26));
            }
            strip.setOnClickListener(v -> choose(set));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = dp(8);
            sets.addView(strip, p);
        }
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setPadding(0, dp(10), 0, 0);
        hs.addView(sets);
        colours.addView(hs);

        String chosen = kit(a).getString("font", Fonts.ASSET + FONTS[0][1]);
        LinearLayout lettering = card("Yazı tipi", TextUi.fontName(chosen));
        LinearLayout faces = Ui.row(a);
        for (String[] f : FONTS) {
            String key = Fonts.ASSET + f[1];
            faces.addView(face(f[0], key, key.equals(chosen), () -> font(key, TextUi.fontName(key), false)));
        }
        faces.addView(face("Seçili yazıdan", chosen, false, () -> {
            Layer l = a.chosenText();
            if (l == null) { a.toast("Önce tuvalde bir yazı seç"); return; }
            font(l.font, l.fontName, l.bold);
        }));
        HorizontalScrollView fs = new HorizontalScrollView(a);
        fs.setHorizontalScrollBarEnabled(false);
        fs.setPadding(0, dp(8), 0, 0);
        fs.addView(faces);
        lettering.addView(fs);
        preview();
    }

    private View face(String label, String key, boolean now, Runnable run) {
        LinearLayout v = Ui.column(a);
        v.setGravity(Gravity.CENTER);
        v.setBackground(now ? Ui.border(a, Ui.LIGHT, 14) : Ui.round(a, Ui.CHIP, 14));
        TextView sample = Ui.text(a, "Ab", 23);
        sample.setTypeface(Fonts.face(key, false));
        sample.setTextColor(Ui.INK);
        sample.setGravity(Gravity.CENTER);
        v.addView(sample);
        TextView t = Ui.text(a, label, 10);
        t.setTextColor(Ui.INK);
        t.setGravity(Gravity.CENTER);
        v.addView(t);
        v.setOnClickListener(x -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(86), dp(70));
        p.rightMargin = dp(8);
        v.setLayoutParams(p);
        return v;
    }

    private void font(String key, String name, boolean bold) {
        kit(a).edit().putString("font", key).putString("fontName", name).putBoolean("bold", bold).apply();
        fill();
    }

    /** Text colour for the biggest words, accent for the other words, shape colour and ground. */
    private void apply() {
        Page page = a.current();
        page.snapshot();
        page.layers.removeIf(l -> l.name != null && (l.name.equals(LOGO_LAYER) || l.name.equals(NAME_LAYER)));
        String font = kit(a).getString("font", Fonts.ASSET + FONTS[0][1]);
        Layer head = null;
        for (Layer l : page.layers)
            if (l.image == null && l.shape.equals("text") && (head == null || a.textSize(l) > a.textSize(head))) head = l;
        for (Layer l : page.layers) {
            if (l.image != null) continue;
            boolean words = l.shape.equals("text");
            l.fill = new int[]{color(a, !words ? 1 : l == head ? 0 : 3)};
            if (words) {
                float size = a.textSize(l);
                l.font = font;
                l.fontName = kit(a).getString("fontName", TextUi.fontName(font));
                l.bold = kit(a).getBoolean("bold", false);
                Render.fit(l, size);
            }
        }
        page.bg = new int[]{color(a, 2)};
        if (kit(a).getBoolean("sign", true)) signature(page, font);
        a.redrawAll();
        a.toast("Marka tasarıma uygulandı");
    }

    private static final String LOGO_LAYER = "Marka logosu", NAME_LAYER = "Marka adı";

    /** The logo on a disc and the name beside it, in the lower left corner: seen even over a full picture. */
    private void signature(Page page, String font) {
        float unit = Math.min(page.w, page.h), edge = unit * .045f, x = edge, high = unit * .12f;
        Bitmap b = picture();
        if (b != null) {
            Bitmap disc = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(disc);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setColor(color(a, 2));
            c.drawCircle(200, 200, 198, p);
            float k = 290f / Math.max(b.getWidth(), b.getHeight()), bw = b.getWidth() * k, bh = b.getHeight() * k;
            c.drawBitmap(b, null, new RectF(200 - bw / 2, 200 - bh / 2, 200 + bw / 2, 200 + bh / 2), p);
            Layer l = new Layer();
            l.image = disc;
            l.name = LOGO_LAYER;
            l.w = l.h = high;
            l.cx = x + high / 2;
            l.cy = page.h - edge - high / 2;
            page.layers.add(l);
            x += high + unit * .02f;
        }
        String name = kit(a).getString("name", "").trim();
        if (name.isEmpty()) return;
        Layer t = new Layer();
        t.shape = "text";
        t.text = name;
        t.name = NAME_LAYER;
        t.font = font;
        t.fontName = kit(a).getString("fontName", TextUi.fontName(font));
        t.bold = kit(a).getBoolean("bold", false);
        t.fill = new int[]{color(a, 0)};
        t.back = color(a, 2);
        t.backRound = 60;
        t.padL = t.padR = Math.round(unit * .022f);
        t.padT = t.padB = Math.round(unit * .014f);
        Render.fit(t, unit * .05f);
        float k = Math.min(1, (page.w - edge - x) / t.w);
        t.w *= k;
        t.h *= k;
        t.cx = x + t.w / 2;
        t.cy = page.h - edge - high / 2;
        page.layers.add(t);
    }
}
