package app.darknes.designlab;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** What can be done with one layer, opened from the three dots in the layer list. */
final class LayerSheet {
    private static final String[] TABS = {"Görünüm", "Sıralama", "Dönüştür"};
    private static final Set<Layer> SOLOED = Collections.newSetFromMap(new WeakHashMap<>());

    private final MainActivity a;
    private final Layer l;
    private final Page page;
    private final Dialog dialog;
    private final LinearLayout body;
    private boolean move;
    private int tab;
    private View notice;

    static void show(MainActivity a, Layer l) { new LayerSheet(a, l); }

    private LayerSheet(MainActivity a, Layer l) {
        this.a = a;
        this.l = l;
        page = a.current();
        a.editor.selected = l;
        a.redrawAll();
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = column();
        body.setPadding(dp(14), dp(8), dp(14), dp(14));
        GradientDrawable ground = new GradientDrawable();
        ground.setColor(Ui.BG);
        float r = dp(28);
        ground.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        body.setBackground(ground);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(body);
        dialog.setContentView(scroll);
        fill();
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.35f);
    }

    // ---------- drawing the sheet ----------

    private void fill() {
        body.removeAllViews();
        View grab = new View(a);
        grab.setBackground(round(Ui.LINE, 2));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(42), dp(4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        gp.bottomMargin = dp(10);
        body.addView(grab, gp);
        head();
        send();
        if (notice != null) body.addView(notice);
        row(new View[]{tool("content-duplicate", "Çoğalt", true, this::duplicate), tool("content-copy", "Kopyala", true, this::copy),
                tool("content-cut", "Kes", true, this::cut), tool("content-paste", "Yapıştır", a.clipboard != null, this::paste)});
        tabs();
        View[] tools = tab == 0 ? looks() : tab == 1 ? order() : change();
        for (int i = 0; i < tools.length; i += 4) row(Arrays.copyOfRange(tools, i, i + 4));
    }

    private void head() {
        LinearLayout h = line();
        ImageView thumb = a.layerThumb(l);
        h.addView(thumb, dp(52), dp(52));
        LinearLayout words = column();
        words.setPadding(dp(10), 0, 0, 0);
        TextView name = text("", 18, Ui.INK);
        name.setText(a.layerName(l));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        words.addView(name);
        TextView where = text("", 12, Ui.INK);
        where.setText(T.t("Tuval") + " " + (a.pages.indexOf(page) + 1) + " · " + Math.round(l.w) + " × " + Math.round(l.h));
        where.setAlpha(.65f);
        words.addView(where);
        h.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        h.addView(circle(l.visible ? "eye" : "eye-off", !l.visible, () -> change(() -> l.visible = !l.visible)));
        h.addView(circle(l.locked ? "lock" : "lock-open-variant", l.locked, () -> change(() -> l.locked = !l.locked)));
        View bin = circle("delete", false, this::delete);
        bin.setBackground(round(0xFFFFDAD6, 19));
        ((IconView) ((FrameLayout) bin).getChildAt(0)).color = 0xFFA8121D;
        h.addView(bin);
        body.addView(h);
    }

    /** Copy or move to another canvas with one tap. */
    private void send() {
        LinearLayout card = column();
        card.setBackground(round(Ui.BAR, 20));
        card.setPadding(dp(10), dp(10), dp(10), dp(8));
        LinearLayout top = line();
        TextView title = text("Başka tuvale gönder", 13, Ui.GREEN);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(choice("Kopyala", !move, () -> { move = false; fill(); }));
        top.addView(choice("Taşı", move, () -> { move = true; fill(); }));
        card.addView(top);
        HorizontalScrollView strip = new HorizontalScrollView(a);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout all = line();
        for (int i = 0; i < a.pages.size(); i++) {
            Page p = a.pages.get(i);
            if (p == page) continue;
            ImageView picture = new ImageView(a);
            picture.setImageBitmap(Render.bitmap(p, 160));
            picture.setPadding(dp(4), dp(4), dp(4), dp(4));
            all.addView(target(picture, p.name.isEmpty() ? T.t("Tuval") + " " + (i + 1) : p.name, () -> sendTo(p)));
        }
        IconView plus = new IconView(a, "plus", Ui.GREEN);
        plus.setPadding(dp(24), dp(17), dp(24), dp(17));
        all.addView(target(plus, T.t("Yeni tuval"), () -> sendTo(null)));
        strip.addView(all);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(8);
        card.addView(strip, sp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(12);
        body.addView(card, cp);
    }

    private View target(View picture, String name, Runnable tap) {
        LinearLayout v = column();
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable box = round(Ui.BG, 12);
        box.setStroke(dp(1), Ui.LINE);
        picture.setBackground(box);
        v.addView(picture, dp(72), dp(58));
        TextView t = text("", 11, Ui.INK);
        t.setText(name);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        v.addView(t, dp(72), -2);
        v.setOnClickListener(x -> tap.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = dp(8);
        v.setLayoutParams(p);
        return v;
    }

    private void tabs() {
        LinearLayout r = line();
        for (int i = 0; i < TABS.length; i++) {
            int k = i;
            LinearLayout one = column();
            TextView t = text(TABS[i], 13, k == tab ? Ui.GREEN : Ui.INK);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setGravity(Gravity.CENTER);
            t.setAlpha(k == tab ? 1 : .6f);
            t.setPadding(0, dp(8), 0, dp(8));
            one.addView(t, -1, -2);
            View under = new View(a);
            under.setBackgroundColor(k == tab ? Ui.GREEN : Ui.LINE);
            one.addView(under, -1, dp(k == tab ? 3 : 1));
            one.setOnClickListener(v -> { tab = k; fill(); });
            r.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(12);
        body.addView(r, p);
    }

    private View[] looks() {
        return new View[]{tool("pencil", "Yeniden adlandır", true, this::rename),
                tool("image-filter-center-focus", "Yalnız bunu göster", true, this::solo),
                tool("paperclip", "Alttakine kırp", page.layers.indexOf(l) > 0, l.clip, () -> change(() -> l.clip = !l.clip)),
                tool("circle-half-full", "Karışım modu", true, () -> { dialog.dismiss(); a.blendDialog(l); }),
                tool("circle-half", "Karıştırma koşulu", true, this::tones),
                tool("contrast-circle", "Maske", true, () -> mask(false)),
                tool("eye-off-outline", "Gizleyen maske", true, () -> mask(true))};
    }

    private View[] order() {
        int at = page.layers.indexOf(l), last = page.layers.size() - 1;
        return new View[]{tool("arrange-bring-to-front", "En öne", at < last, () -> to(last)),
                tool("chevron-up", "Bir üste", at < last, () -> to(at + 1)),
                tool("chevron-down", "Bir alta", at > MainActivity.floor(page), () -> to(at - 1)),
                tool("arrange-send-to-back", "En arkaya", at > MainActivity.floor(page), () -> to(0)),
                tool("folder-plus", "Yeni grup", true, this::newGroup),
                tool("folder-move", "Gruba taşı", true, this::intoGroup)};
    }

    private View[] change() {
        return new View[]{tool("image", "Resmi değiştir", l.image != null, () -> { close(); a.pickReplace(l); }),
                tool("cube-outline", "İçeriği düzenle", true, this::content),
                tool("view-grid", "Desen yap", true, this::pattern),
                tool("wallpaper", "Arka plan yap", true, this::background),
                tool("motion-play", "Canlandır", true, () -> { close(); a.animPanel(l); }),
                tool("file-image", "PNG kaydet", true, this::png)};
    }

    // ---------- what the buttons do ----------

    private void change(Runnable what) {
        page.snapshot();
        what.run();
        a.redrawAll();
        fill();
    }

    /** Leaves the sheet with this layer still selected. */
    private void close() {
        dialog.dismiss();
        a.editor.selected = l;
        a.redrawAll();
    }

    private Layer shifted() {
        Layer n = l.copy();
        n.cx += 40;
        n.cy += 40;
        n.group = 0;
        return n;
    }

    private void duplicate() { change(() -> page.layers.add(page.layers.indexOf(l) + 1, shifted())); }

    private void copy() {
        a.clipboard = l.copy();
        notice = bar("Kopyalandı", null, null);
        a.redrawAll();
        fill();
    }

    private void cut() {
        a.clipboard = l.copy();
        take();
        if (a.side.getVisibility() != View.VISIBLE) a.toggleSide("canvases");
        a.toast("Kesildi: hedef tuvali seç ve yapıştır");
    }

    private void paste() {
        page.snapshot();
        Layer n = a.clipboard.copy();
        n.group = 0;
        page.layers.add(n);
        notice = bar("Yapıştırıldı", null, null);
        a.redrawAll();
        fill();
    }

    /** Removes the layer and leaves the sheet. */
    private void take() {
        page.snapshot();
        page.layers.remove(l);
        dialog.dismiss();
        a.drop();
        a.redrawAll();
    }

    private void delete() {
        take();
        float_(bar("Katman silindi", () -> { page.undo(); a.redrawAll(); }, null));
    }

    private void sendTo(Page chosen) {
        Page t = chosen;
        if (t == null) {
            t = new Page();
            t.w = page.w;
            t.h = page.h;
            t.bg = page.bg == null ? null : page.bg.clone();
            a.pages.add(t);
        }
        Page into = t;
        into.snapshot();
        Layer n = l.copy();
        n.cx = l.cx * into.w / page.w;          // the same spot on a canvas of another size
        n.cy = l.cy * into.h / page.h;
        n.group = 0;
        into.layers.add(n);
        String where = T.t("Tuval") + " " + (a.pages.indexOf(into) + 1);
        Runnable go = () -> { dialog.dismiss(); a.show(into); a.redrawAll(); };
        if (move) {
            take();
            float_(bar(where + ": " + T.t("katman taşındı"), () -> {
                into.undo();
                page.undo();
                a.redrawAll();
            }, go));
        } else {
            notice = bar(where + ": " + T.t("katman kopyalandı"), () -> { into.undo(); a.redrawAll(); notice = null; fill(); }, go);
            a.redrawAll();
            fill();
        }
    }

    private void rename() {
        EditText box = new EditText(a);
        box.setSingleLine(true);
        box.setText(a.layerName(l));
        box.selectAll();
        new Ask(a).setTitle("Katman adı").setView(box)
                .setPositiveButton("Tamam", (d, i) -> change(() -> l.name = box.getText().toString().trim()))
                .setNegativeButton("İptal", null).show();
    }

    /** Hides the others; a second tap brings back the ones it hid. */
    private void solo() {
        boolean alone = true;
        for (Layer o : page.layers) if (o != l) alone &= !o.visible;
        boolean restore = alone && !SOLOED.isEmpty();
        change(() -> {
            l.visible = true;
            for (Layer o : page.layers) {
                if (o == l) continue;
                if (restore) { if (SOLOED.contains(o)) o.visible = true; }
                else if (o.visible) { o.visible = false; SOLOED.add(o); }
            }
            if (restore) SOLOED.clear();
        });
    }

    private void to(int place) {
        change(() -> {
            page.layers.remove(l);
            page.layers.add(Math.max(MainActivity.floor(page), Math.min(page.layers.size(), place)), l);
        });
    }

    private void newGroup() {
        int free = 1;
        for (Layer o : page.layers) free = Math.max(free, o.group + 1);
        int number = free;
        change(() -> l.group = number);
        notice = bar(T.t("Grup") + " " + number, null, null);
        fill();
    }

    private void intoGroup() {
        TreeSet<Integer> numbers = new TreeSet<>();
        for (Layer o : page.layers) if (o.group > 0 && o.group != l.group) numbers.add(o.group);
        List<String> names = new ArrayList<>();
        List<Integer> values = new ArrayList<>();
        for (int n : numbers) { names.add(T.t("Grup") + " " + n); values.add(n); }
        if (l.group > 0) { names.add(T.t("Gruptan çıkar")); values.add(0); }
        if (names.isEmpty()) { a.toast("Önce bir grup oluştur"); return; }
        new Ask(a).setTitle("Gruba taşı").setItems(names.toArray(new String[0]), (d, i) -> change(() -> l.group = values.get(i))).show();
    }

    private void content() {
        close();
        if (l.image != null) ImageTools.filters(a, l);
        else if (l.shape.equals("text")) a.editText(l);
        else a.shapePanel();
    }

    private void mask(boolean hidden) {
        close();
        if (l.image == null) a.rasterize(l);
        MoreTools.brush(a, l, "mask", "Maske", hidden ? new String[]{"Restore", "Erase"} : new String[]{"Erase", "Restore"}, hidden);
    }

    /** Drops the darkest or the palest tones of this layer. */
    private void tones() {
        int[] cut = {0, 255};
        LinearLayout box = column();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(Ui.slider(a, "Koyuları gizle", 0, 255, 0, v -> cut[0] = v));
        box.addView(Ui.slider(a, "Açıkları gizle", 0, 255, 0, v -> cut[1] = 255 - v));
        new Ask(a).setTitle("Karıştırma koşulu").setView(box)
                .setPositiveButton("Tamam", (d, i) -> {
                    close();
                    if (l.image == null) a.rasterize(l);
                    Bitmap out = l.image.copy(Bitmap.Config.ARGB_8888, true);
                    int w = out.getWidth(), h = out.getHeight();
                    int[] row = new int[w];
                    for (int y = 0; y < h; y++) {
                        out.getPixels(row, 0, w, 0, y, w, 1);
                        for (int x = 0; x < w; x++) {
                            int c = row[x];
                            int light = (Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10;
                            // a few steps of softness at each edge
                            float keep = Math.min(cut[0] == 0 ? 1 : (light - cut[0] + 12) / 12f, cut[1] == 255 ? 1 : (cut[1] - light + 12) / 12f);
                            if (keep < 1) row[x] = (c & 0xFFFFFF) | Math.round((c >>> 24) * Math.max(0, keep)) << 24;
                        }
                        out.setPixels(row, 0, w, 0, y, w, 1);
                    }
                    a.replaceKeepingSize(l, out);
                })
                .setNegativeButton("İptal", null).show();
    }

    /** The layer by itself, upright. */
    private Bitmap alone() {
        Layer c = l.copy();
        int pad = l.strokeWidth + l.depth + 4;
        float k = Math.min(1, 4000f / (Math.max(l.w, l.h) + pad * 2));
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round((l.w + pad * 2) * k)), Math.max(1, Math.round((l.h + pad * 2) * k)), Bitmap.Config.ARGB_8888);
        c.cx = l.w / 2 + pad;
        c.cy = l.h / 2 + pad;
        c.angle = 0;
        c.opacity = 100;
        c.blend = "Normal";
        c.visible = true;
        Canvas canvas = new Canvas(b);
        canvas.scale(k, k);
        Render.layer(canvas, c, k);
        return b;
    }

    private void pattern() {
        new Ask(a).setTitle("Desen yap").setItems(new String[]{"2 × 2", "3 × 3", "4 × 4", "6 × 6"}, (d, i) -> {
            int n = new int[]{2, 3, 4, 6}[i];
            Bitmap one = alone();
            float k = Math.min(1, 2160f / Math.max(page.w, page.h));
            Bitmap all = Bitmap.createBitmap(Math.round(page.w * k), Math.round(page.h * k), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(all);
            float cw = all.getWidth() / (float) n, ch = all.getHeight() / (float) n;
            float s = Math.min(cw / one.getWidth(), ch / one.getHeight()) * .9f;
            Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++) {
                    float left = x * cw + (cw - one.getWidth() * s) / 2, top = y * ch + (ch - one.getHeight() * s) / 2;
                    c.drawBitmap(one, null, new RectF(left, top, left + one.getWidth() * s, top + one.getHeight() * s), smooth);
                }
            Layer made = new Layer();
            made.image = all;
            made.w = page.w;
            made.h = page.h;
            made.cx = page.w / 2f;
            made.cy = page.h / 2f;
            page.snapshot();
            page.layers.add(page.layers.indexOf(l) + 1, made);
            l.visible = false;
            dialog.dismiss();
            a.editor.selected = made;
            a.redrawAll();
        }).show();
    }

    /** Fills the canvas with the layer, puts it at the back and locks it. */
    private void background() {
        page.snapshot();
        float k = Math.max(page.w / l.w, page.h / l.h);
        l.w *= k;
        l.h *= k;
        l.cx = page.w / 2f;
        l.cy = page.h / 2f;
        l.angle = 0;
        l.clip = false;
        l.locked = true;
        page.layers.removeIf(o -> o.backdrop && o != l);
        page.layers.remove(l);
        l.backdrop = true;
        page.layers.add(0, l);
        dialog.dismiss();
        a.drop();
        a.redrawAll();
    }

    private void png() {
        Bitmap b = alone();
        String name = a.layerName(l).replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        dialog.dismiss();
        Export.put(a, (name.isEmpty() ? "katman" : name) + "-" + System.currentTimeMillis() % 100000 + ".png", "image/png",
                o -> b.compress(Bitmap.CompressFormat.PNG, 100, o));
    }

    // ---------- little parts ----------

    /** A line saying what just happened, with a way back and a way there. */
    private View bar(String words, Runnable undo, Runnable go) {
        LinearLayout r = line();
        r.setBackground(round(Ui.INK, 16));
        r.setPadding(dp(14), dp(10), dp(8), dp(10));
        TextView t = text(words, 12, Ui.BG);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (go != null) r.addView(word("Tuvale git", () -> { gone(r); go.run(); }));
        if (undo != null) r.addView(word("Geri al", () -> { gone(r); undo.run(); }));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        r.setLayoutParams(p);
        return r;
    }

    private static void gone(View v) {
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
    }

    /** Shows a bar over the editor for a few seconds. */
    private void float_(View bar) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        p.setMargins(dp(12), dp(40), dp(12), 0);
        a.addContentView(bar, p);
        bar.postDelayed(() -> gone(bar), 5000);
    }

    private TextView word(String s, Runnable tap) {
        TextView t = text(s, 12, Ui.LIGHT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(8), dp(2), dp(8), dp(2));
        t.setOnClickListener(v -> tap.run());
        return t;
    }

    private TextView choice(String s, boolean on, Runnable tap) {
        TextView t = text(s, 12, on ? Color.WHITE : Ui.INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setBackground(round(on ? Ui.GREEN : Ui.BG, 12));
        t.setPadding(dp(14), dp(6), dp(14), dp(6));
        t.setOnClickListener(v -> tap.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(4);
        t.setLayoutParams(p);
        return t;
    }

    private View circle(String icon, boolean on, Runnable tap) {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(round(on ? Ui.GREEN : Ui.BAR, 19));
        f.addView(new IconView(a, icon, on ? Color.WHITE : Ui.INK), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        f.setOnClickListener(v -> tap.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(38), dp(38));
        p.leftMargin = dp(8);
        f.setLayoutParams(p);
        return f;
    }

    private View tool(String icon, String label, boolean can, Runnable tap) { return tool(icon, label, can, false, tap); }

    private View tool(String icon, String label, boolean can, boolean on, Runnable tap) {
        LinearLayout v = column();
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout box = new FrameLayout(a);
        box.setBackground(round(on ? Ui.GREEN : Ui.BAR, 16));
        box.addView(new IconView(a, icon, on ? Color.WHITE : Ui.INK), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        v.addView(box, dp(52), dp(46));
        TextView t = text(label, 11, Ui.INK);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(4), 0, 0);
        v.addView(t, -1, -2);
        if (can) v.setOnClickListener(x -> tap.run());
        else v.setAlpha(.35f);
        return v;
    }

    /** Four to a row, the last row padded so the columns stay in line. */
    private void row(View[] four) {
        LinearLayout r = line();
        r.setGravity(Gravity.TOP);
        for (int i = 0; i < 4; i++) {
            View v = i < four.length && four[i] != null ? four[i] : new View(a);
            r.addView(v, new LinearLayout.LayoutParams(0, v instanceof LinearLayout ? -2 : 1, 1));
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        body.addView(r, p);
    }

    private TextView text(String s, int size, int color) {
        TextView t = Ui.text(a, s, size);
        t.setTextColor(color);
        return t;
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private LinearLayout column() {
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private LinearLayout line() {
        LinearLayout v = Ui.row(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return v;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** A glyph from the icon library. */
    private static final class IconView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String data;
        int color;

        IconView(Context c, String name, int color) {
            super(c);
            String found = Icons.all(c).get(name);
            data = found != null ? found : Icons.all(c).get("shape");
            this.color = color;
        }

        @Override protected void onDraw(Canvas c) {
            if (data == null) return;
            float side = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom());
            p.setColor(color);
            c.save();
            c.translate((getWidth() - side) / 2, (getHeight() - side) / 2);
            c.scale(side / 24, side / 24);
            c.drawPath(Icons.path(data), p);
            c.restore();
        }
    }
}
