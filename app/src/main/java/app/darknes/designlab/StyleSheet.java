package app.darknes.designlab;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;

/** The gallery of ready lettering styles, drawn with the same renderer as the canvas, and "Stillerim". The ready ones are in {@link Styles}. */
final class StyleSheet {
    /** One look. Sizes are for letters of text size 100. */
    static final class Look {
        int[] fill = {0xFFFFFFFF}, stroke = {0xFF000000};
        float strokeWidth, blur, dx, dy, glow, depth, bevel, inner;
        int strokePos, shadowColor = 0xFF000000, shadowClear = 30, glowColor = 0xFFFFE066, glowPower = 2, slant;
        boolean shadow;
        String font = "sans-serif-black";
        float drop, track;
        int dropAngle = 45, side;
        boolean mirror;
        String word = "SAMPLE";                 // what the card shows
        int ground;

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

    private static int last = 0;                        // 0 the ready styles, 1 the user's own
    private static Look[] ready;

    private static Look look() { return new Look(); }

    /** The ready styles, built once from the recipes in {@link Styles}. */
    static Look[] looks() {
        if (ready == null) {
            ready = new Look[Styles.ALL.length];
            for (int i = 0; i < ready.length; i++) ready[i] = parse(Styles.ALL[i]);
        }
        return ready;
    }

    private static int hex(String s) {
        long v = Long.parseLong(s, 16);
        return s.length() > 6 ? (int) v : (int) (0xFF000000L | v);
    }

    /** "word|font|ground|effects", effects as letter=values separated by spaces; see {@link Styles}. */
    private static Look parse(String recipe) {
        String[] part = recipe.split("\\|");
        Look s = look();
        s.word = part[0];
        s.font = Styles.font(part[1]);
        s.ground = Integer.parseInt(part[2]);
        for (String token : part[3].trim().split(" +")) {
            char key = token.charAt(0);
            String[] v = token.length() > 2 ? token.substring(2).split(",") : new String[0];
            switch (key) {
                case 'f': s.fill = v.length == 1 ? new int[]{hex(v[0])} : new int[]{hex(v[0]), hex(v[1]), Integer.parseInt(v[2])}; break;
                case 'o': s.fill = new int[]{0x00FFFFFF}; break;
                case 'l': s.stroke = new int[]{hex(v[0])}; s.strokeWidth = Float.parseFloat(v[1]); break;
                case 'd': s.depth = Float.parseFloat(v[0]); s.side = hex(v[1]); break;
                case 's': s.shade(Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2]), hex(v[3]), Integer.parseInt(v[4])); break;
                case 'g': s.glow(Float.parseFloat(v[0]), hex(v[1]), Integer.parseInt(v[2])); break;
                case 'b': s.bevel = Float.parseFloat(v[0]); break;
                case 'i': s.inner = Float.parseFloat(v[0]); break;
                case 'k': s.slant = Integer.parseInt(v[0]); break;
                case 't': s.track = Float.parseFloat(v[0]); break;
                case 'x': s.drop = Float.parseFloat(v[0]); s.dropAngle = Integer.parseInt(v[1]); s.shadowColor = hex(v[2]); break;
                case 'm': s.mirror = true; break;
                default: throw new IllegalArgumentException(recipe);
            }
        }
        return s;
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
        l.side = s.side;
        l.track = Math.round(s.track);
        l.drop3d = Math.round(s.drop * k);
        l.drop3dAngle = s.dropAngle;
        l.reflection = s.mirror;
        if (s.mirror) { l.mirrorGap = 0; l.mirrorAlpha = 45; l.mirrorLength = 40; }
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

    /** Styles read from an .asl file, put into "Stillerim". */
    static void addImported(android.content.Context c, java.util.List<java.util.Map<String, Object>> list) {
        SharedPreferences box = c.getSharedPreferences("styles", 0);
        try {
            JSONArray all = new JSONArray(box.getString("mine", "[]"));
            for (java.util.Map<String, Object> s : list) {
                JSONObject o = new JSONObject();
                for (java.util.Map.Entry<String, Object> e : s.entrySet()) {
                    Object v = e.getValue();
                    o.put(e.getKey(), v instanceof int[] ? array((int[]) v) : v);
                }
                if (s.containsKey("grad")) o.put("fill", array(Adobe.fill((int[]) s.get("grad"), Boolean.TRUE.equals(s.get("down")))));
                o.put("font", "sans-serif-black");
                all.put(o);
            }
            box.edit().putString("mine", all.toString()).apply();
        } catch (org.json.JSONException ignored) {}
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
                .put("slant", l.slant).put("font", l.font).put("pos", l.strokePos)
                .put("side", l.side).put("track", l.track).put("drop", l.drop3d * k).put("da", l.drop3dAngle).put("mirror", l.reflection);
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
        s.side = o.optInt("side");
        s.track = (float) o.optDouble("track", 0);
        s.drop = (float) o.optDouble("drop", 0);
        s.dropAngle = o.optInt("da", 45);
        s.mirror = o.optBoolean("mirror");
        s.font = o.optString("font", "sans-serif");
        return s;
    }

    // ---------- the sheet ----------

    /** Grounds of the cards, top and bottom colour. */
    private static final int[][] GROUNDS = {
            {0xFF1D2743, 0xFF0A0E1C}, {0xFF46301F, 0xFF180E07}, {0xFF27451F, 0xFF0C1807}, {0xFF1D3D40, 0xFF081718}, {0xFF2A1D45, 0xFF0D0718},
            {0xFF45203A, 0xFF18060F}, {0xFF45451D, 0xFF161607}, {0xFFE1E5FA, 0xFFAEB8E6}, {0xFFF1E3FB, 0xFFC9ADE6}, {0xFFFDE5E2, 0xFFE4B4B0},
            {0xFFFCF3E3, 0xFFE3D0AC}, {0xFFE3F6FC, 0xFFADD4E6}, {0xFFE4FBF8, 0xFFABE4DF}, {0xFFF0FBE4, 0xFFCBE5AC}, {0xFFFBE3F6, 0xFFE6ADD2}};

    /** One capsule: the word in its look on its ground. */
    private static Bitmap picture(Look s, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas in = new Canvas(b);
        Paint ground = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] g = GROUNDS[s.ground % GROUNDS.length];
        ground.setShader(new LinearGradient(0, 0, 0, h, g[0], g[1], Shader.TileMode.CLAMP));
        in.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, ground);
        Layer l = new Layer();
        l.shape = "text";
        l.text = s.word;
        apply(l, s, 100);
        Render.fit(l, 100);
        float k = Math.min(w * .80f / (l.w + l.depth), h * .62f / (l.h + l.depth * .5f));
        l.cx = (w / 2f) / k - l.depth / 2f;
        l.cy = (h / 2f) / k - l.depth / 4f - (s.mirror ? l.h * .15f : 0);
        in.scale(k, k);
        Render.layer(in, l, k);
        return b;
    }

    /** size is the text size of the chosen layer; done redraws the canvas. */
    static void show(MainActivity a, Layer target, float size, java.util.function.Consumer<Look> pick) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), 0);
        View bar = new View(a);
        bar.setBackground(Ui.round(a, Ui.EDGE, 2));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(Ui.dp(a, 32), Ui.dp(a, 4));
        bp.gravity = Gravity.CENTER_HORIZONTAL;
        bp.bottomMargin = Ui.dp(a, 14);
        v.addView(bar, bp);
        LinearLayout head = Ui.row(a);
        ImageView sign = Ui.round(a, "roller", 40, Ui.CHIP, null);
        head.addView(sign);
        TextView title = Ui.text(a, "Stil", 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(Ui.dp(a, 12), 0, 0, 0);
        head.addView(title);
        v.addView(head);
        v.addView(Dress.rule(a, 0));

        int across = a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 28);
        int cw = across / 3 - Ui.dp(a, 8), ch = Math.round(cw * .40f);
        ArrayList<JSONObject> own = mine(a);
        ArrayList<Look> shown = new ArrayList<>();
        LruCache<Look, Bitmap> drawn = new LruCache<Look, Bitmap>(24 << 20) {
            @Override protected int sizeOf(Look k, Bitmap b) { return b.getByteCount(); }
        };
        ArrayDeque<ImageView> waiting = new ArrayDeque<>();
        Handler later = new Handler(Looper.getMainLooper());
        Runnable[] draw = new Runnable[1];
        draw[0] = () -> {                               // one card a turn, so scrolling stays free
            ImageView next = waiting.pollFirst();
            if (next == null || !d.isShowing()) return;
            Look s = (Look) next.getTag();
            Bitmap b = drawn.get(s);
            if (b == null) {
                try { b = picture(s, cw, ch); } catch (RuntimeException | OutOfMemoryError e) { b = null; }
                if (b != null) drawn.put(s, b);
            }
            if (b != null) next.setImageBitmap(b);
            if (!waiting.isEmpty()) later.post(draw[0]);
        };
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                ImageView card = old != null ? (ImageView) old : new ImageView(a);
                if (old == null) card.setLayoutParams(new AbsListView.LayoutParams(cw, ch));
                Look s = shown.get(i);
                card.setTag(s);
                Bitmap b = drawn.get(s);
                card.setImageBitmap(b);
                card.setBackground(b == null ? Ui.round(a, GROUNDS[s.ground % GROUNDS.length][1], 60) : null);
                waiting.remove(card);
                if (b == null) {
                    if (waiting.isEmpty()) later.post(draw[0]);
                    waiting.add(card);
                }
                return card;
            }
        };
        GridView grid = new GridView(a);
        grid.setNumColumns(3);
        grid.setVerticalSpacing(Ui.dp(a, 10));
        grid.setStretchMode(GridView.STRETCH_SPACING_UNIFORM);
        grid.setColumnWidth(cw);
        grid.setSelector(new ColorDrawable(0));
        grid.setClipToPadding(false);
        grid.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 20));
        grid.setAdapter(adapter);

        TextView add = Ui.text(a, "+ Seçili yazının stilini kaydet", 14);
        add.setGravity(Gravity.CENTER);
        add.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        add.setBackground(Ui.round(a, Ui.LIGHT, 22));
        TextView hint = Ui.text(a, "", 12);
        hint.setPadding(Ui.dp(a, 4), Ui.dp(a, 6), 0, 0);
        Runnable fill = () -> {
            shown.clear();
            waiting.clear();
            if (last == 0) Collections.addAll(shown, looks());
            else for (JSONObject o : own) shown.add(read(o));
            for (Look s : shown) if (last == 1) s.word = "Stil";
            add.setVisibility(last == 1 ? View.VISIBLE : View.GONE);
            hint.setVisibility(last == 1 ? View.VISIBLE : View.GONE);
            hint.setText(own.isEmpty() ? "Henüz kayıtlı stilin yok." : "Silmek için stile basılı tut.");
            adapter.notifyDataSetChanged();
            grid.setSelection(0);
        };
        add.setOnClickListener(x -> {
            try { own.add(0, keep(target, size)); } catch (Exception e) { return; }
            store(a, own);
            fill.run();
        });
        grid.setOnItemClickListener((p, view, i, id) -> { d.dismiss(); pick.accept(shown.get(i)); });
        grid.setOnItemLongClickListener((p, view, i, id) -> {
            if (last != 1) return false;
            new Ask(a).setMessage("Bu stil silinsin mi?").setNegativeButton("Vazgeç", null)
                    .setPositiveButton("Sil", (q, w) -> { own.remove(i); store(a, own); fill.run(); }).show();
            return true;
        });

        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.setMargins(0, Ui.dp(a, 12), 0, Ui.dp(a, 8));
        v.addView(Ui.segmented(a, new String[]{"Varsayılan", "Stillerim"}, new String[]{"grid", "contact"}, last,
                i -> { last = i; fill.run(); }), tp);
        v.addView(add);
        v.addView(hint);
        v.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        fill.run();
        d.setContentView(v);
        Press.watch(d.getWindow());
        Press.show(d);
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.getDecorView().setPadding(0, 0, 0, 0);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, Math.round(a.getResources().getDisplayMetrics().heightPixels * .84f));
    }
}
