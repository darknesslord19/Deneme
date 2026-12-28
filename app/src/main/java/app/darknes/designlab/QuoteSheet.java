package app.darknes.designlab;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

/** The sayings by category, in a flat look (A) or a deep one (B), both in the theme's colours. */
final class QuoteSheet {
    private static final class Group {
        final String name, icon;
        final List<String> lines = new ArrayList<>();
        Group(String name, String icon) { this.name = name; this.icon = icon; }
    }

    private static List<Group> groups;
    private static final Locale TR = new Locale("tr");
    private static final int HOME = -2, FAVOURITES = -1;

    private final MainActivity a;
    private final Consumer<String> chosen;
    private final SharedPreferences box;
    private final Dialog dialog;
    private final LinearLayout root;
    private final Set<String> fav;
    private final List<String> list = new ArrayList<>(), listGroup = new ArrayList<>();
    private boolean deep;
    private int at = HOME;
    private String find = "", today;
    private FrameLayout content;
    private int all;

    static void open(MainActivity a, Consumer<String> chosen) { new QuoteSheet(a, chosen); }

    private static void load(Context c) {
        if (groups != null) return;
        List<Group> read = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("sozler.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                if (line.startsWith("#")) {
                    String[] head = line.substring(1).split("\t");
                    read.add(new Group(head[0], head.length > 1 ? head[1] : "format-quote-close"));
                } else if (!line.isEmpty() && !read.isEmpty()) read.get(read.size() - 1).lines.add(line);
            }
        } catch (java.io.IOException e) {
            android.util.Log.e("DesignLab", "sayings", e);
        }
        groups = read;
    }

    private QuoteSheet(MainActivity a, Consumer<String> chosen) {
        this.a = a;
        this.chosen = chosen;
        load(a);
        for (Group g : groups) all += g.lines.size();
        box = a.getSharedPreferences("quotes", Context.MODE_PRIVATE);
        fav = new LinkedHashSet<>(box.getStringSet("fav", new LinkedHashSet<>()));
        deep = box.getBoolean("deep", true);
        today = pick(new Random(System.currentTimeMillis() / 86_400_000L));
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        root = column();
        root.setPadding(dp(14), dp(8), dp(14), 0);
        dialog.setContentView(root);
        dialog.setOnKeyListener((d, key, e) -> {                 // back goes to the categories first
            if (key != KeyEvent.KEYCODE_BACK || at == HOME) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) go(HOME);
            return true;
        });
        build();
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, Math.round(a.getResources().getDisplayMetrics().heightPixels * .88f));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.4f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private static String pick(Random r) {
        List<String> every = new ArrayList<>();
        for (Group g : groups) every.addAll(g.lines);
        return every.isEmpty() ? "" : every.get(r.nextInt(every.size()));
    }

    // ---------- colours ----------

    private int shade(float s, float l) {
        float[] h = new float[3];
        ColorUtils.hsl(Theme.fixed(Theme.chosen(a)) ? Ui.BG : Ui.GREEN, h);
        return ColorUtils.color(255, h[0], Math.min(1, h[1] * s), l);
    }

    private static int clear(int color, float alpha) { return color & 0xFFFFFF | Math.round(alpha * 255) << 24; }

    private int edge() { return Theme.night ? 0x24FFFFFF : 0xA6FFFFFF; }

    private int shadow() { return Theme.night ? 0x7A000000 : clear(shade(.6f, .25f), .24f); }

    private int shine() { return Theme.night ? 0x38FFFFFF : 0xF2FFFFFF; }

    /** Stands out from the ground: a card, a button. */
    private void raised(View v, int radius) {
        if (!deep) { v.setBackground(round(Ui.BAR, radius)); v.setElevation(0); return; }
        lift(v, radius, Theme.night ? 0x29FFFFFF : 0xD9FFFFFF, Theme.night ? 0x0FFFFFFF : 0x59FFFFFF, 9, 5);
    }

    /** A sheet of glass floating over the ground, holding other things. */
    private void glass(View v, int radius) {
        int fill = Theme.night ? 0x12FFFFFF : 0x57FFFFFF;
        lift(v, radius, fill, fill, 17, 10);
    }

    /** The shadow is painted by the background itself: the system's own is hardly seen on dark grounds. */
    private void lift(View v, int radius, int top, int bottom, int blur, int down) {
        v.setElevation(0);
        v.setBackground(new Lift(top, bottom, edge(), shadow(), shine(), dp(radius), dp(1), dp(blur), dp(down)));
    }

    private static final class Lift extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int top, bottom, edge, shadow, shine;
        private final float radius, unit, blur, down;

        Lift(int top, int bottom, int edge, int shadow, int shine, float radius, float unit, float blur, float down) {
            this.top = top; this.bottom = bottom; this.edge = edge; this.shadow = shadow; this.shine = shine;
            this.radius = radius; this.unit = unit; this.blur = blur; this.down = down;
        }

        @Override public void draw(Canvas c) {
            RectF r = new RectF(getBounds());
            float round = Math.min(radius, r.height() / 2);
            Path shape = new Path();
            shape.addRoundRect(r, round, round, Path.Direction.CW);
            // the shadow, only outside the shape, so it does not darken the see-through face
            c.save();
            c.clipOutPath(shape);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            p.setShadowLayer(blur, 0, down, shadow);
            c.drawPath(shape, p);
            p.clearShadowLayer();
            c.restore();
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, top, bottom, Shader.TileMode.CLAMP));
            c.drawPath(shape, p);
            p.setShader(null);
            rim(c, p, shape, unit * 1.5f, shine);             // light catching the upper edge
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(unit);
            p.setColor(edge);
            r.inset(unit / 2, unit / 2);
            c.drawRoundRect(r, round, round, p);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** A thin crescent along the top (by > 0) or the bottom (by < 0) inside a shape. */
    private static void rim(Canvas c, Paint p, Path shape, float by, int color) {
        Path moved = new Path(shape);
        moved.offset(0, by);
        Path sliver = new Path(shape);
        sliver.op(moved, Path.Op.DIFFERENCE);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(sliver, p);
    }

    /** Pressed into the ground: where words and searching sit. */
    private void sunken(View v, int radius, int flat) {
        v.setElevation(0);
        if (!deep) { v.setBackground(round(flat, radius)); return; }
        int fill = Theme.night ? clear(shade(.6f, .45f), .22f) : clear(shade(.55f, .72f), .34f);
        v.setBackground(new Well(fill, edge(), shadow(), shine(), dp(radius), dp(1)));
    }

    /** A rounded hollow: the shadow falls inside, from the top. */
    private static final class Well extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int fill, edge, shadow, shine;
        private final float radius, unit;

        Well(int fill, int edge, int shadow, int shine, float radius, float unit) {
            this.fill = fill; this.edge = edge; this.shadow = shadow; this.shine = shine; this.radius = radius; this.unit = unit;
        }

        @Override public void draw(Canvas c) {
            RectF r = new RectF(getBounds());
            float round = Math.min(radius, r.height() / 2);
            Path shape = new Path();
            shape.addRoundRect(r, round, round, Path.Direction.CW);
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill);
            c.drawPath(shape, p);
            c.save();
            c.clipPath(shape);
            // a thick frame just outside the shape, of which only the shadow shows
            RectF around = new RectF(r);
            around.inset(-6 * unit, -6 * unit);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(12 * unit);
            p.setColor(0xFF000000);
            p.setShadowLayer(8 * unit, 0, 4 * unit, shadow);
            c.drawRoundRect(around, round + 6 * unit, round + 6 * unit, p);
            p.clearShadowLayer();
            c.restore();
            rim(c, p, shape, -unit * 1.5f, shine);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(unit);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, edge, shine, Shader.TileMode.CLAMP));
            p.setColor(0xFF000000);
            r.inset(unit / 2, unit / 2);
            c.drawRoundRect(r, round, round, p);
            p.setShader(null);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ---------- the frame ----------

    private void build() {
        root.removeAllViews();
        int[] ground = !deep ? new int[]{Ui.BG, Ui.BG} : Theme.fixed(Theme.chosen(a)) ? new int[]{Ui.BG, Ui.BAR} : Theme.night ? new int[]{shade(.8f, .09f), shade(1, .23f)}
                : new int[]{shade(.7f, .93f), shade(.6f, .83f)};
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, ground);
        float r = dp(28);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(g);
        View grab = new View(a);
        grab.setBackground(round(Ui.LINE, 2));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(42), dp(4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        gp.bottomMargin = dp(10);
        root.addView(grab, gp);

        LinearLayout top = line();
        top.setClipChildren(false);
        top.setClipToPadding(false);
        if (at != HOME) top.addView(circle("arrow-left", () -> go(HOME)), 0);
        LinearLayout words = line();
        words.setGravity(Gravity.BOTTOM);
        words.setPadding(at == HOME ? dp(4) : dp(10), 0, 0, 0);
        TextView title = text(at == HOME ? "Sözler" : at == FAVOURITES ? "Favoriler" : groups.get(at).name, 19, Ui.INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        words.addView(title);
        if (at == HOME) {
            TextView count = text("", 12, Ui.INK);
            count.setText("  " + all + " " + T.t("söz"));
            count.setAlpha(.6f);
            words.addView(count);
        }
        top.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        View look = circle("palette", () -> { });
        look.setOnClickListener(this::looks);
        top.addView(look);
        top.addView(circle("heart", () -> go(FAVOURITES)));
        top.addView(circle("close", dialog::dismiss));
        root.addView(top, -1, -2);

        LinearLayout search = line();
        sunken(search, 24, Ui.BAR);
        search.setPadding(dp(16), dp(2), dp(14), dp(2));
        search.addView(new Glyph(a, "magnify", clear(Ui.INK, .6f)), dp(20), dp(20));
        EditText field = new EditText(a);
        field.setBackground(null);
        field.setSingleLine(true);
        field.setTextSize(14);
        field.setTextColor(Ui.INK);
        field.setHintTextColor(clear(Ui.INK, .6f));
        field.setHint(T.t(at == HOME ? "Tüm sözlerde ara" : "Bu bölümde ara"));
        field.setText(find);
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
            public void onTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(Editable e) { find = e.toString(); show(); }
        });
        search.addView(field, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(10);
        root.addView(search, sp);

        content = new FrameLayout(a);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        show();
    }

    /** Flat or deep, and the way to the app's colour themes. */
    private void looks(View anchor) {
        Dress.Menu m = new Dress.Menu(a);
        m.add((deep ? "" : "✓ ") + T.t("A · Düz"), () -> look(false));
        m.add((deep ? "✓ " : "") + T.t("B · Derinlik"), () -> look(true));
        m.add("Renk teması", () -> { dialog.dismiss(); Appearance.open(a, () -> { }); });
        m.show(anchor);
    }

    private void look(boolean to) {
        deep = to;
        box.edit().putBoolean("deep", to).apply();
        build();
    }

    private void go(int to) {
        at = to;
        find = "";
        build();
    }

    // ---------- what is inside ----------

    private void show() {
        content.removeAllViews();
        if (at == HOME && find.trim().isEmpty()) home();
        else sayings();
    }

    private void home() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout in = column();
        in.setPadding(dp(7), dp(12), dp(7), dp(22));
        in.setClipToPadding(false);
        scroll.addView(in);

        LinearLayout day = column();
        day.setPadding(dp(14), dp(12), dp(14), dp(14));
        if (deep) glass(day, 28);
        else day.setBackground(round(Ui.LIGHT, 22));
        LinearLayout head = line();
        TextView name = text("Günün sözü", 12, Ui.GREEN);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        TextView words = text("", 16, Ui.INK);
        Glyph mix = new Glyph(a, "shuffle-variant", Ui.GREEN);
        mix.setOnClickListener(v -> { today = pick(new Random()); words.setText(today); });
        head.addView(mix, dp(26), dp(26));
        day.addView(head, -1, -2);
        words.setText(today);
        words.setTypeface(bold());
        words.setLineSpacing(0, 1.2f);
        if (deep) {
            words.setPadding(dp(18), dp(14), dp(18), dp(14));
            sunken(words, 24, Ui.LIGHT);
        }
        words.setOnClickListener(v -> take(today));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, -2);
        wp.topMargin = dp(8);
        day.addView(words, wp);
        in.addView(day, -1, -2);

        for (int i = 0; i < groups.size(); i += 2) {
            LinearLayout pair = line();
            pair.setClipChildren(false);
            for (int j = i; j < i + 2; j++) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
                if (j > i) p.leftMargin = dp(10);
                pair.addView(j < groups.size() ? card(j) : new View(a), p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = dp(10);
            in.addView(pair, p);
        }
        content.addView(scroll, -1, -1);
    }

    private View card(int i) {
        Group g = groups.get(i);
        LinearLayout v = line();
        v.setPadding(dp(9), dp(9), dp(8), dp(9));
        raised(v, deep ? 30 : 18);
        FrameLayout round = new FrameLayout(a);
        sunken(round, deep ? 20 : 13, Ui.LIGHT);
        round.addView(new Glyph(a, g.icon, Ui.GREEN), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        v.addView(round, dp(40), dp(40));
        LinearLayout words = column();
        words.setPadding(dp(8), 0, 0, 0);
        TextView name = text(g.name, 13, Ui.INK);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(name);
        TextView count = text("", 11, Ui.INK);
        count.setText(g.lines.size() + " " + T.t("söz"));
        count.setAlpha(.6f);
        words.addView(count);
        v.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        v.setOnClickListener(x -> go(i));
        return v;
    }

    private void gather() {
        list.clear();
        listGroup.clear();
        String q = find.trim().toLowerCase(TR);
        for (int i = 0; i < groups.size(); i++) {
            if (at >= 0 && at != i) continue;
            for (String s : groups.get(i).lines) {
                if (at == FAVOURITES && !fav.contains(s)) continue;
                if (!q.isEmpty() && !s.toLowerCase(TR).contains(q)) continue;
                list.add(s);
                listGroup.add(groups.get(i).name);
            }
        }
    }

    /** One saying to a row; in the deep look each lies in its own hollow under its category. */
    private void sayings() {
        gather();
        if (list.isEmpty()) {
            TextView none = text(at == FAVOURITES && find.isEmpty() ? "Henüz favori yok. Kalbe basarak ekle." : "Sonuç yok", 14, Ui.INK);
            none.setAlpha(.6f);
            none.setGravity(Gravity.CENTER);
            none.setPadding(dp(20), dp(40), dp(20), 0);
            content.addView(none, -1, -1);
            return;
        }
        ListView v = new ListView(a);
        v.setDivider(null);
        v.setSelector(new ColorDrawable(Color.TRANSPARENT));
        v.setPadding(0, 0, 0, dp(14));
        v.setClipToPadding(false);
        v.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int i) { return list.get(i); }
            @Override public long getItemId(int i) { return i; }

            @Override public View getView(int i, View reused, ViewGroup parent) {
                LinearLayout item = (LinearLayout) reused;
                if (item == null) {
                    item = column();
                    item.setPadding(dp(2), 0, dp(2), dp(deep ? 12 : 8));
                    TextView label = text("", 11, Ui.INK);
                    label.setTypeface(Typeface.DEFAULT_BOLD);
                    label.setLetterSpacing(.12f);
                    label.setAlpha(.7f);
                    label.setPadding(dp(10), 0, 0, dp(4));
                    item.addView(label);
                    LinearLayout row = line();
                    row.setPadding(dp(deep ? 18 : 14), dp(13), dp(12), dp(13));
                    sunken(row, deep ? 28 : 18, Ui.BAR);
                    TextView words = text("", 14, Ui.INK);
                    words.setLineSpacing(0, 1.2f);
                    row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
                    Glyph heart = new Glyph(a, "heart", Ui.GREEN);
                    heart.setPadding(dp(8), dp(8), 0, dp(8));
                    row.addView(heart, dp(32), dp(38));
                    item.addView(row, -1, -2);
                }
                String s = list.get(i);
                TextView label = (TextView) item.getChildAt(0);
                label.setVisibility(deep ? View.VISIBLE : View.GONE);
                label.setText(T.t(listGroup.get(i)).toUpperCase(T.english ? Locale.US : TR));
                LinearLayout row = (LinearLayout) item.getChildAt(1);
                ((TextView) row.getChildAt(0)).setText(s);          // the sayings are never translated
                Glyph heart = (Glyph) row.getChildAt(1);
                heart.set(fav.contains(s) ? "heart" : "heart-outline");
                heart.setOnClickListener(x -> {
                    if (!fav.remove(s)) fav.add(s);
                    box.edit().putStringSet("fav", new LinkedHashSet<>(fav)).apply();
                    heart.set(fav.contains(s) ? "heart" : "heart-outline");
                });
                row.setOnClickListener(x -> take(s));
                return item;
            }
        });
        FrameLayout panel = new FrameLayout(a);
        if (deep) {
            glass(panel, 28);
            panel.setPadding(dp(12), dp(12), dp(12), 0);
        }
        panel.addView(v, -1, -1);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, -1);
        pp.topMargin = dp(12);
        if (deep) {
            pp.leftMargin = pp.rightMargin = dp(2);
            pp.bottomMargin = -dp(30);                  // its foot runs off the screen, as a sheet's does
            v.setPadding(0, 0, 0, dp(44));
        }
        content.addView(panel, pp);
    }

    private void take(String s) {
        dialog.dismiss();
        chosen.accept(s);
    }

    // ---------- little parts ----------

    private View circle(String icon, Runnable tap) {
        FrameLayout f = new FrameLayout(a);
        raised(f, 19);
        f.addView(new Glyph(a, icon, Ui.INK), new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        f.setOnClickListener(v -> tap.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(38), dp(38));
        p.leftMargin = dp(8);
        f.setLayoutParams(p);
        return f;
    }

    private static int mix(int from, int to, float part) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = from >> shift & 255, y = to >> shift & 255;
            out |= Math.round(x + (y - x) * part) << shift;
        }
        return out;
    }

    private TextView text(String s, int size, int color) {
        TextView t = Ui.text(a, s, size);
        t.setTextColor(color);
        return t;
    }

    private Typeface bold() {
        try { return Typeface.createFromAsset(a.getAssets(), "fonts/Poppins Kalın.ttf"); }
        catch (RuntimeException e) { return Typeface.DEFAULT_BOLD; }
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private LinearLayout column() {
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setClipChildren(false);
        return v;
    }

    private LinearLayout line() { return Ui.row(a); }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** A glyph from the icon library. */
    private static final class Glyph extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String data;

        Glyph(Context c, String name, int color) {
            super(c);
            p.setColor(color);
            set(name);
        }

        void set(String name) {
            data = Icons.all(getContext()).get(name);
            if (data == null) data = Icons.all(getContext()).get("shape");
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (data == null) return;
            float side = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom());
            c.save();
            c.translate(getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - side) / 2,
                    getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - side) / 2);
            c.scale(side / 24, side / 24);
            c.drawPath(Icons.path(data), p);
            c.restore();
        }
    }
}
