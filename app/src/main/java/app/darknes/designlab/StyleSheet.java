package app.darknes.designlab;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

/** The gallery of ready lettering styles, drawn with the same renderer as the canvas, and "Stillerim". */
final class StyleSheet {
    /** One look. Sizes are for letters of text size 100. */
    static final class Look {
        int[] fill = {0xFFFFFFFF}, stroke = {0xFF000000};
        float strokeWidth, blur, dx, dy, glow, depth, bevel, inner;
        int strokePos, shadowColor = 0xFF000000, shadowClear = 30, glowColor = 0xFFFFE066, glowPower = 2, slant;
        boolean shadow;
        String font = "sans-serif-black";

        Look fill(int a) { fill = new int[]{a}; return this; }
        Look fill(int a, int b, int kind) { fill = new int[]{a, b, kind}; return this; }
        Look line(int colour, float width) { stroke = new int[]{colour}; strokeWidth = width; return this; }
        Look shade(float x, float y, float soft, int colour, int clear) { shadow = true; dx = x; dy = y; blur = soft; shadowColor = colour; shadowClear = clear; return this; }
        Look glow(float size, int colour, int power) { glow = size; glowColor = colour; glowPower = power; return this; }
        Look deep(float d) { depth = d; return this; }
        Look raised(float b) { bevel = b; return this; }
        Look sunk(float i) { inner = i; return this; }
        Look face(String f) { font = f; return this; }
        Look lean(int s) { slant = s; return this; }
    }

    private static final String[] TABS = {"Stillerim", "3D", "Metalik", "Neon", "Gradyan", "Kontur", "Retro", "Gölge"};
    private static int last = 1;

    private static Look look() { return new Look(); }

    static Look[] looks(int tab) {
        ArrayList<Look> out = new ArrayList<>();
        if (tab == 1) {                                                   // 3D
            int[][] c = {{0xFFFFFFFF, 0xFF4FC3F7, 0xFF0D47A1}, {0xFFFFF176, 0xFFFF8F00, 0xFF6D2E00}, {0xFFFF8A80, 0xFFD50000, 0xFF4E0000},
                    {0xFFF8BBD0, 0xFFE91E63, 0xFF560027}, {0xFFCCFF90, 0xFF2E7D32, 0xFF0B2E0D}, {0xFFE1BEE7, 0xFF7B1FA2, 0xFF22004A}};
            for (int[] k : c) out.add(look().fill(k[0], k[1], 1).line(k[2], 3).deep(16).raised(4).shade(10, 16, 14, 0xFF000000, 45));
            for (int[] k : c) out.add(look().fill(0xFFFFFFFF).line(k[2], 2).deep(20).face("sans-serif-condensed").lean(12).shade(14, 14, 6, k[1], 20));
        } else if (tab == 2) {                                            // metal
            int[][] c = {{0xFFFFF3B0, 0xFFB8860B, 0xFF4A3200}, {0xFFFFFFFF, 0xFF7D8792, 0xFF20262E}, {0xFFFFD6C2, 0xFFB45F3C, 0xFF45190A},
                    {0xFFD6F4FF, 0xFF2979B8, 0xFF062A45}, {0xFFFFCDD2, 0xFFB3122B, 0xFF3B0009}, {0xFFD9FFE3, 0xFF2E8B57, 0xFF06301A}};
            for (int[] k : c) out.add(look().fill(k[0], k[1], 7).line(k[2], 2).deep(8).raised(7).shade(0, 10, 10, 0xFF000000, 45));
            for (int[] k : c) out.add(look().fill(k[1], k[0], 7).line(k[0], 2).raised(10).face("serif").shade(6, 8, 6, 0xFF000000, 35));
        } else if (tab == 3) {                                            // neon
            int[] c = {0xFFFF2EC4, 0xFF00E5FF, 0xFF76FF03, 0xFFFF6D00, 0xFFB388FF, 0xFFFF1744};
            for (int k : c) out.add(look().fill(0xFFFFFFFF).line(k, 2).glow(16, k, 4).face("sans-serif"));
            for (int k : c) out.add(look().fill(0x00FFFFFF).line(k, 4).glow(12, k, 3).face("cursive"));
        } else if (tab == 4) {                                            // gradient
            int[][] c = {{0xFFFF5E7E, 0xFFFFD27A}, {0xFF7F5CFF, 0xFF00D4FF}, {0xFF00C853, 0xFFD4FF3F}, {0xFFFF1744, 0xFFAA00FF},
                    {0xFFFFEA00, 0xFFFF3D00}, {0xFF00E5FF, 0xFF1565C0}};
            for (int[] k : c) out.add(look().fill(k[0], k[1], 1).shade(0, 6, 10, 0xFF000000, 50));
            for (int[] k : c) out.add(look().fill(k[0], k[1], 0).line(0xFFFFFFFF, 6).lean(10).shade(4, 8, 8, 0xFF000000, 45));
        } else if (tab == 5) {                                            // outlines
            int[][] c = {{0xFFFFFFFF, 0xFF111111}, {0xFFFFE600, 0xFF111111}, {0xFF111111, 0xFFFFFFFF}, {0xFFFF5252, 0xFFFFFFFF},
                    {0xFF18FFFF, 0xFF0D1B5E}, {0xFFFFFFFF, 0xFFD81B60}};
            for (int[] k : c) out.add(look().fill(k[0]).line(k[1], 9).shade(6, 8, 0, 0xFF000000, 30));
            for (int[] k : c) out.add(look().fill(0x00FFFFFF).line(k[0] == 0xFF111111 ? k[1] : k[0], 3).face("sans-serif"));
        } else if (tab == 6) {                                            // retro
            int[][] c = {{0xFFFFD166, 0xFF8A2B0E, 0xFFEF476F}, {0xFFFFF4E0, 0xFF1D3557, 0xFFE63946}, {0xFF8EECF5, 0xFF3A0CA3, 0xFFF72585},
                    {0xFFF4A261, 0xFF264653, 0xFF2A9D8F}, {0xFFE9F5DB, 0xFF386641, 0xFFBC4749}, {0xFFFFAFCC, 0xFF5A189A, 0xFF48BFE3}};
            for (int[] k : c) out.add(look().fill(k[0]).line(k[1], 4).shade(12, 12, 0, k[2], 0));
            for (int[] k : c) out.add(look().fill(k[0], k[2], 7).line(k[1], 4).deep(10).face("serif").lean(8));
        } else {                                                          // shadows and engraving
            int[] c = {0xFFFFFFFF, 0xFFFFEB3B, 0xFFFF7043, 0xFF4DD0E1, 0xFFAED581, 0xFFCE93D8};
            for (int k : c) out.add(look().fill(k).shade(12, 14, 4, 0xFF000000, 25));
            for (int k : c) out.add(look().fill(k).sunk(16).shade(0, 4, 18, 0xFF000000, 30).face("serif"));
        }
        return out.toArray(new Look[0]);
    }

    /** Puts the look on a text layer; size is the layer's text size, so effects grow with the letters. */
    static void apply(Layer l, Look s, float size) {
        float k = Math.max(.2f, size / 100f);
        l.fill = s.fill.clone();
        l.stroke = s.stroke.clone();
        l.strokeWidth = Math.round(s.strokeWidth * k);
        l.strokeStyle = 0;
        l.strokePos = 0;
        l.shadow = s.shadow;
        l.shadowColor = s.shadowColor;
        l.shadowClear = s.shadowClear;
        l.blur = Math.round(s.blur * k);
        l.dx = Math.round(s.dx * k);
        l.dy = Math.round(s.dy * k);
        l.glow = Math.round(s.glow * k);
        l.glowColor = s.glowColor;
        l.glowPower = s.glowPower;
        l.depth = Math.min(80, Math.round(s.depth * k));
        l.bevel = Math.round(s.bevel * k);
        l.inner = Math.round(s.inner * k);
        l.slant = s.slant;
        if (!l.font.startsWith(Fonts.PREFIX)) l.font = s.font;            // the user's own font stays
    }

    // ---------- the user's own looks ----------

    private static SharedPreferences box(MainActivity a) { return a.getSharedPreferences("styles", 0); }

    private static ArrayList<JSONObject> mine(MainActivity a) {
        ArrayList<JSONObject> out = new ArrayList<>();
        try {
            JSONArray all = new JSONArray(box(a).getString("mine", "[]"));
            for (int i = 0; i < all.length(); i++) out.add(all.getJSONObject(i));
        } catch (Exception e) { out.clear(); }
        return out;
    }

    private static void store(MainActivity a, ArrayList<JSONObject> all) {
        box(a).edit().putString("mine", new JSONArray(all).toString()).apply();
    }

    private static JSONArray array(int[] v) {
        JSONArray a = new JSONArray();
        for (int x : v) a.put(x);
        return a;
    }

    private static int[] ints(JSONArray a) {
        int[] v = new int[a == null ? 0 : a.length()];
        for (int i = 0; i < v.length; i++) v[i] = a.optInt(i);
        return v.length == 0 ? new int[]{0xFF000000} : v;
    }

    private static JSONObject keep(Layer l, float size) throws Exception {
        float k = 100f / Math.max(20, size);
        JSONObject o = new JSONObject();
        o.put("fill", array(l.fill)).put("stroke", array(l.stroke)).put("sw", l.strokeWidth * k)
                .put("shadow", l.shadow).put("sc", l.shadowColor).put("st", l.shadowClear).put("blur", l.blur * k)
                .put("dx", l.dx * k).put("dy", l.dy * k).put("glow", l.glow * k).put("gc", l.glowColor).put("gp", l.glowPower)
                .put("depth", l.depth * k).put("bevel", l.bevel * k).put("inner", l.inner * k)
                .put("slant", l.slant).put("font", l.font).put("pos", l.strokePos);
        return o;
    }

    private static Look read(JSONObject o) {
        Look s = look();
        s.fill = ints(o.optJSONArray("fill"));
        s.stroke = ints(o.optJSONArray("stroke"));
        s.strokeWidth = (float) o.optDouble("sw", 0);
        s.shadow = o.optBoolean("shadow");
        s.shadowColor = o.optInt("sc", 0xFF000000);
        s.shadowClear = o.optInt("st", 30);
        s.blur = (float) o.optDouble("blur", 0);
        s.dx = (float) o.optDouble("dx", 0);
        s.dy = (float) o.optDouble("dy", 0);
        s.glow = (float) o.optDouble("glow", 0);
        s.glowColor = o.optInt("gc", 0xFFFFE066);
        s.glowPower = o.optInt("gp", 2);
        s.depth = (float) o.optDouble("depth", 0);
        s.bevel = (float) o.optDouble("bevel", 0);
        s.inner = (float) o.optDouble("inner", 0);
        s.slant = o.optInt("slant");
        s.font = o.optString("font", "sans-serif");
        return s;
    }

    // ---------- the sheet ----------

    /** A pill with a sample word in the look, on a ground that lets it show. */
    private static View card(MainActivity a, Look s) {
        return new View(a) {
            private Bitmap cache;

            @Override protected void onDraw(Canvas c) {
                int w = getWidth(), h = getHeight();
                if (cache == null) {
                    cache = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas in = new Canvas(cache);
                    int face = s.fill[0] >>> 24 == 0 ? s.stroke[0] : s.fill[0];
                    boolean dark = Color.red(face) * 3 + Color.green(face) * 6 + Color.blue(face) > 900;
                    Paint ground = new Paint(Paint.ANTI_ALIAS_FLAG);
                    ground.setShader(new LinearGradient(0, 0, 0, h, dark ? 0xFF26324A : 0xFFF4EBDD, dark ? 0xFF0C111F : 0xFFDCCBA8, Shader.TileMode.CLAMP));
                    in.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, ground);
                    Layer l = new Layer();
                    l.shape = "text";
                    l.text = "ÖRNEK";
                    apply(l, s, 100);
                    Render.fit(l, 100);
                    float k = Math.min(w * .76f / l.w, h * .58f / l.h);
                    l.cx = w / 2f / k;
                    l.cy = h / 2f / k;
                    in.scale(k, k);
                    Render.layer(in, l, k);
                }
                c.drawBitmap(cache, 0, 0, null);
            }
        };
    }

    /** size is the text size of the chosen layer; done redraws the canvas. */
    static void show(MainActivity a, Layer target, float size, java.util.function.Consumer<Look> pick) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        v.addView(Ui.text(a, "Yazı stilleri", 20));
        HorizontalScrollView tabs = new HorizontalScrollView(a);
        tabs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = Ui.row(a);
        tabs.addView(strip);
        LinearLayout list = Ui.column(a);
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        TextView[] chips = new TextView[TABS.length];
        int across = a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 28);
        int cw = across / 3 - Ui.dp(a, 8), ch = Math.round(cw * .46f);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            for (int i = 0; i < chips.length; i++) chips[i].setBackground(Ui.round(a, i == last ? Ui.LIGHT : Ui.CHIP, 18));
            list.removeAllViews();
            sv.scrollTo(0, 0);
            ArrayList<JSONObject> own = last == 0 ? mine(a) : null;
            Look[] all;
            if (own != null) {
                TextView add = Ui.text(a, "+ Seçili yazının stilini kaydet", 15);
                add.setGravity(Gravity.CENTER);
                add.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 12));
                add.setBackground(Ui.round(a, Ui.LIGHT, 22));
                add.setOnClickListener(x -> {
                    try { own.add(0, keep(target, size)); } catch (Exception e) { return; }
                    store(a, own);
                    fill[0].run();
                });
                list.addView(add);
                TextView hint = Ui.text(a, own.isEmpty() ? "Henüz kayıtlı stilin yok." : "Silmek için stile basılı tut.", 12);
                hint.setPadding(Ui.dp(a, 4), Ui.dp(a, 8), 0, Ui.dp(a, 4));
                list.addView(hint);
                all = new Look[own.size()];
                for (int i = 0; i < all.length; i++) all[i] = read(own.get(i));
            } else all = looks(last);
            LinearLayout r = null;
            for (int i = 0; i < all.length; i++) {
                if (i % 3 == 0) { r = Ui.row(a); list.addView(r); }
                final int k = i;
                Look s = all[i];
                View c = card(a, s);
                c.setOnClickListener(x -> { d.dismiss(); pick.accept(s); });
                if (own != null) c.setOnLongClickListener(x -> {
                    new AlertDialog.Builder(a).setMessage("Bu stil silinsin mi?").setNegativeButton("Vazgeç", null)
                            .setPositiveButton("Sil", (q, w) -> { own.remove(k); store(a, own); fill[0].run(); }).show();
                    return true;
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(cw, ch);
                p.setMargins(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
                r.addView(c, p);
            }
        };
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            chips[i] = Ui.text(a, TABS[i], 14);
            chips[i].setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
            chips[i].setOnClickListener(x -> { last = k; fill[0].run(); });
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
        fill[0].run();
        d.setContentView(v);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }
}
