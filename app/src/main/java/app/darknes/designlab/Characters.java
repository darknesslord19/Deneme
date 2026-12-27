package app.darknes.designlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.*;

/** The user's ready characters: pictures kept by category, brought in from the gallery or the DesignLab folder. */
final class Characters {
    private static final String[] FIRST = {"Genel", "Amblemler", "Kuru kafa", "Hayvanlar"};
    private static final Locale TR = new Locale("tr");
    private static final LruCache<String, Bitmap> thumbs = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    // ---------- what is kept ----------

    static File root(Context c) {
        File d = new File(c.getFilesDir(), "characters");
        d.mkdirs();
        return d;
    }

    private static SharedPreferences box(Context c) { return c.getSharedPreferences("characters", Context.MODE_PRIVATE); }

    static synchronized ArrayList<String> categories(Context c) {
        ArrayList<String> out = new ArrayList<>();
        try {
            org.json.JSONArray a = new org.json.JSONArray(box(c).getString("categories", ""));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (org.json.JSONException first) {
            Collections.addAll(out, FIRST);
        }
        File[] made = root(c).listFiles();
        if (made != null) for (File f : made) if (f.isDirectory() && !out.contains(f.getName()) && count(f) > 0) out.add(f.getName());
        if (out.isEmpty()) out.add(FIRST[0]);
        return out;
    }

    private static synchronized void keep(Context c, List<String> categories) {
        box(c).edit().putString("categories", new org.json.JSONArray(categories).toString()).apply();
    }

    static synchronized void addCategory(Context c, String name) {
        ArrayList<String> all = categories(c);
        if (!all.contains(name)) {
            all.add(name);
            keep(c, all);
        }
    }

    /** A name that can be a folder or file. */
    static String safe(String name) {
        String s = name.replaceAll("[\\\\/:*?\"<>|\\x00-\\x1f]", " ").trim();
        while (s.startsWith(".")) s = s.substring(1);
        return s.length() > 40 ? s.substring(0, 40).trim() : s;
    }

    static boolean isPicture(String name) { return name.toLowerCase(Locale.ROOT).matches(".+\\.(png|jpe?g|webp)"); }

    private static int count(File dir) {
        String[] all = dir.list();
        int n = 0;
        if (all != null) for (String s : all) if (isPicture(s)) n++;
        return n;
    }

    private static ArrayList<File> pictures(Context c, String category) {
        ArrayList<File> out = new ArrayList<>();
        File[] all = new File(root(c), category).listFiles();
        if (all != null) for (File f : all) if (isPicture(f.getName())) out.add(f);
        Collections.sort(out, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        return out;
    }

    /** A free file of this name in a category. */
    private static File free(Context c, String category, String name) {
        File dir = new File(root(c), category);
        dir.mkdirs();
        int dot = name.lastIndexOf('.');
        String base = safe(dot > 0 ? name.substring(0, dot) : name), end = dot > 0 ? name.substring(dot).toLowerCase(Locale.ROOT) : ".png";
        if (base.isEmpty()) base = "Karakter";
        File f = new File(dir, base + end);
        for (int i = 2; f.exists(); i++) f = new File(dir, base + " " + i + end);
        return f;
    }

    /** Copies a stream in as a new picture; used by the gallery and the folder. Returns the file, or null. */
    static File take(Context c, String category, String name, InputStream in) {
        File to = free(c, category, name);
        try (OutputStream out = new FileOutputStream(to)) {
            byte[] part = new byte[65536];
            for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
            return to;
        } catch (IOException e) {
            to.delete();
            return null;
        }
    }

    private static Bitmap decode(File f, int longest) {
        try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), (dec, info, src) -> {
                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                if (big > longest) dec.setTargetSize(Math.max(1, info.getSize().getWidth() * longest / big),
                        Math.max(1, info.getSize().getHeight() * longest / big));
            });
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    // ---------- the screen ----------

    private final MainActivity a;
    private final Screen s;
    private final LinearLayout chips, grid, bar;
    private final TextView apply, under, add;
    private final LinkedHashSet<String> chosen = new LinkedHashSet<>();       // "category/file"
    private String category = null, query = "";
    private boolean favourites = false;

    static void open(MainActivity a) { new Characters(a); }

    private Characters(MainActivity a) {
        this.a = a;
        s = new Screen(a, "face", "Karakterler");
        s.fullList();
        apply = s.doneButton();
        s.done = this::put;

        LinearLayout top = s.column();
        top.setPadding(s.dp(14), s.dp(8), s.dp(14), 0);
        under = s.text("", 11);
        top.addView(under);
        EditText search = new EditText(a);
        search.setHint("Karakter ara");
        search.setSingleLine();
        search.setTextSize(14);
        search.setTextColor(MainActivity.INK);
        search.setBackground(Ui.border(a, Ui.BG, 8));
        search.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(10));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
            public void onTextChanged(CharSequence c, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(TR); fill(); }
        });
        top.addView(search);
        top.addView(Ui.segmented(a, new String[]{"Tümü", "Favoriler"}, null, 0, i -> { favourites = i == 1; fill(); }));
        chips = s.row();
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(chips);
        top.addView(hs);
        if (!Home.ready(a)) {
            TextView folder = s.button("DesignLab klasörü seç (dosya atıp buraya aktarmak için)", false, () -> {
                s.dialog.dismiss();
                a.chooseHome();
            });
            folder.setTextSize(12);
            top.addView(folder);
        }

        LinearLayout page = s.column();
        page.addView(top);
        ScrollView sv = new ScrollView(a);
        grid = s.column();
        grid.setPadding(s.dp(10), s.dp(6), s.dp(10), s.dp(90));
        sv.addView(grid);
        page.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        s.work.addView(page);

        add = s.button("+  Resim ekle", true, this::pick);
        add.setTextColor(Color.BLACK);
        add.setBackground(Ui.round(a, 0xFFBCC955, 28));
        add.setPadding(s.dp(20), s.dp(14), s.dp(20), s.dp(14));
        add.setElevation(s.dp(6));
        FrameLayout.LayoutParams fab = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        fab.setMargins(0, 0, s.dp(16), s.dp(18));
        s.work.addView(add, fab);
        bar = s.row();
        bar.setBackground(Ui.round(a, Ui.CHIP, 22));
        bar.setPadding(s.dp(4), s.dp(4), s.dp(4), s.dp(4));
        bar.setElevation(s.dp(6));
        FrameLayout.LayoutParams low = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        low.setMargins(s.dp(10), 0, s.dp(10), s.dp(12));
        s.work.addView(bar, low);

        fill();
        s.show();
        if (Home.ready(a)) new Thread(() -> {                 // anything newly dropped into the folder
            Home.sync(a);
            a.runOnUiThread(() -> { if (s.dialog.isShowing()) fill(); });
        }).start();
    }

    private Set<String> fav() { return new HashSet<>(box(a).getStringSet("fav", new HashSet<>())); }

    private void fav(Set<String> set) { box(a).edit().putStringSet("fav", set).apply(); }

    private static String key(File f) { return f.getParentFile().getName() + "/" + f.getName(); }

    private File file(String key) { return new File(root(a), key); }

    private static String label(File f) { return f.getName().substring(0, f.getName().lastIndexOf('.')); }

    private TextView chip(String text, boolean on, Runnable tap) {
        TextView t = s.button(text, false, tap);
        t.setTextSize(12);
        if (on) t.setBackground(Ui.round(a, Ui.LIGHT, 18));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(0, s.dp(6), s.dp(6), s.dp(4));
        chips.addView(t, p);
        return t;
    }

    private void fill() {
        ArrayList<String> cats = categories(a);
        if (category != null && !cats.contains(category)) category = null;
        int total = 0;
        HashMap<String, Integer> counts = new HashMap<>();
        for (String n : cats) {
            int k = count(new File(root(a), n));
            counts.put(n, k);
            total += k;
        }
        chips.removeAllViews();
        TextView more = chip("+ Kategori", false, () -> newCategory(null));
        more.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable dashed = s.round(0, 18);
        dashed.setStroke(s.dp(1), 0xFFBCC955, s.dp(4), s.dp(3));
        more.setBackground(dashed);
        chip("Hepsi  " + total, category == null, () -> { category = null; fill(); });
        for (String n : cats) chip(n + "  " + counts.get(n), n.equals(category), () -> { category = n; fill(); });
        chip("✎ Düzenle", false, this::manage);

        Set<String> marked = fav();
        ArrayList<File> shown = new ArrayList<>();
        for (String n : category == null ? cats : Collections.singletonList(category))
            for (File f : pictures(a, n))
                if ((!favourites || marked.contains(key(f))) && f.getName().toLowerCase(TR).contains(query)) shown.add(f);
        chosen.removeIf(k -> !file(k).exists());

        grid.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < shown.size(); i++) {
            if (i % 3 == 0) {
                row = s.row();
                row.setGravity(Gravity.TOP);
                grid.addView(row);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(s.dp(4), s.dp(4), s.dp(4), s.dp(4));
            row.addView(card(shown.get(i), marked), p);
        }
        if (row != null)
            for (int i = shown.size(); i % 3 != 0; i++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        if (shown.isEmpty()) {
            TextView none = s.text(favourites ? "Favori yok. Karttaki yıldıza dokun." : "Burada resim yok. “+ Resim ekle” ile galeriden toplu seç.", 13);
            none.setGravity(Gravity.CENTER);
            none.setPadding(s.dp(20), s.dp(40), s.dp(20), 0);
            grid.addView(none);
        }
        state(shown, total);
    }

    /** Header text, the add button and the bar for what is selected. */
    private void state(List<File> shown, int total) {
        int n = chosen.size();
        under.setText(n > 0 ? n + " seçildi" : "DesignLab/Karakterler · " + total + " resim");
        apply.setText(n > 0 ? "Uygula (" + n + ")" : "Uygula");
        apply.setAlpha(n > 0 ? 1 : .45f);
        add.setVisibility(n > 0 ? View.GONE : View.VISIBLE);
        bar.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        bar.removeAllViews();
        action("Tümünü seç", () -> { for (File f : shown) chosen.add(key(f)); fill(); });
        action("Taşı", () -> choose("Hangi kategoriye?", to -> {
            Set<String> marked = fav();
            for (String k : chosen) {
                File f = file(k);
                if (f.getParentFile().getName().equals(to)) continue;
                File target = free(a, to, f.getName());
                if (f.renameTo(target) && marked.remove(k)) marked.add(key(target));
            }
            fav(marked);
            chosen.clear();
            fill();
        }));
        if (n == 1) action("Adlandır", () -> {
            String k = chosen.iterator().next();
            File f = file(k);
            ask("Resmin adı", label(f), name -> {
                Set<String> marked = fav();
                File target = free(a, f.getParentFile().getName(), name + f.getName().substring(f.getName().lastIndexOf('.')));
                if (f.renameTo(target) && marked.remove(k)) marked.add(key(target));
                fav(marked);
                chosen.clear();
                fill();
            });
        });
        action("Sil", () -> new Ask(a).setTitle(n + " resim silinsin mi?")
                .setMessage("Uygulamadaki listeden silinir. DesignLab klasörüne attığın dosyalar durur.")
                .setPositiveButton("Sil", (d, i) -> {
                    for (String k : chosen) file(k).delete();
                    chosen.clear();
                    fill();
                }).setNegativeButton("Vazgeç", null).show());
        action("Vazgeç", () -> { chosen.clear(); fill(); });
    }

    private void action(String name, Runnable tap) {
        TextView t = s.text(name, 12);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine();
        t.setPadding(0, s.dp(12), 0, s.dp(12));
        if (name.equals("Sil")) t.setTextColor(0xFFFF8B80);
        t.setOnClickListener(v -> tap.run());
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private View card(File f, Set<String> marked) {
        String k = key(f);
        LinearLayout c = s.column();
        GradientDrawable back = s.round(chosen.contains(k) ? Ui.LIGHT : Ui.CHIP, 18);
        if (chosen.contains(k)) back.setStroke(s.dp(2), 0xFFBCC955);
        c.setBackground(back);
        c.setPadding(s.dp(6), s.dp(6), s.dp(6), s.dp(8));
        FrameLayout frame = new FrameLayout(a);
        ImageView i = new ImageView(a);
        String id = f.getPath() + f.lastModified();
        Bitmap small = thumbs.get(id);
        if (small == null && (small = decode(f, 300)) != null) thumbs.put(id, small);
        i.setImageBitmap(small);
        i.setBackground(Ui.round(a, Ui.CARD, 12));
        i.setPadding(s.dp(6), s.dp(6), s.dp(6), s.dp(6));
        frame.addView(i, -1, s.dp(100));
        TextView star = s.text(marked.contains(k) ? "★" : "☆", 20);
        star.setTextColor(marked.contains(k) ? 0xFFE0A100 : 0xFFBCC955);
        star.setGravity(Gravity.CENTER);
        star.setOnClickListener(v -> {
            Set<String> set = fav();
            if (!set.remove(k)) set.add(k);
            fav(set);
            fill();
        });
        frame.addView(star, new FrameLayout.LayoutParams(s.dp(34), s.dp(34), Gravity.TOP | Gravity.END));
        if (chosen.contains(k)) {
            TextView tick = s.text("✓", 13);
            tick.setTextColor(Color.BLACK);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(s.round(0xFFBCC955, 11));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(s.dp(22), s.dp(22), Gravity.TOP | Gravity.START);
            p.setMargins(s.dp(4), s.dp(4), 0, 0);
            frame.addView(tick, p);
        }
        c.addView(frame);
        TextView name = s.text(label(f), 12);
        name.setSingleLine();
        c.addView(name);
        TextView under = s.text(f.getParentFile().getName(), 10);
        under.setSingleLine();
        c.addView(under);
        c.setOnClickListener(v -> {
            if (!chosen.remove(k)) chosen.add(k);
            fill();
        });
        return c;
    }

    /** The selected characters go on the canvas. */
    private void put() {
        ArrayList<Layer> made = new ArrayList<>();
        Page page = a.current();
        int n = chosen.size();
        for (String k : chosen) {
            Bitmap b = decode(file(k), n > 6 ? 900 : 1600);
            if (b == null) continue;
            Layer l = new Layer();
            l.image = b;
            float fit = (n == 1 ? 700f : 440f) / Math.max(b.getWidth(), b.getHeight());
            l.w = b.getWidth() * fit;
            l.h = b.getHeight() * fit;
            int i = made.size();
            l.cx = n == 1 ? page.w / 2f : page.w * (i % 2 == 0 ? .3f : .7f);
            l.cy = n == 1 ? page.h / 2f : page.h * (.25f + .25f * (i / 2 % 3));
            made.add(l);
        }
        if (!made.isEmpty()) a.addLayers(made);
    }

    // ---------- bringing pictures in ----------

    private void pick() {
        a.pickFiles(uris -> {
            if (category != null) bring(uris, category);
            else choose(uris.size() + " resim hangi kategoriye?", to -> bring(uris, to));
        });
    }

    private void bring(List<Uri> uris, String to) {
        category = to;
        a.toast("Resimler aktarılıyor…");
        new Thread(() -> {
            int failed = 0;
            for (Uri u : uris) {
                String name = "Karakter.png";
                try (Cursor q = a.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (q != null && q.moveToFirst() && q.getString(0) != null) name = q.getString(0);
                } catch (Exception ignored) {}
                try (InputStream in = a.getContentResolver().openInputStream(u)) {
                    if (!isPicture(name)) name += ".png";
                    File made = take(a, to, name, in);
                    if (made == null) failed++;
                    else Home.keepCharacter(a, made);
                } catch (Exception e) {
                    failed++;
                }
            }
            final int missed = failed;
            a.runOnUiThread(() -> {
                if (missed > 0) a.toast(missed + " resim alınamadı");
                if (s.dialog.isShowing()) fill();
            });
        }).start();
    }

    // ---------- categories ----------

    private interface Named { void on(String name); }

    private void ask(String title, String value, Named done) {
        EditText field = new EditText(a);
        field.setText(value);
        field.setSingleLine();
        field.setHint("Ad");
        new Ask(a).setTitle(title).setView(field)
                .setPositiveButton("Kaydet", (d, i) -> {
                    String name = safe(field.getText().toString());
                    if (!name.isEmpty()) done.on(name);
                })
                .setNegativeButton("Vazgeç", null).show();
    }

    private void newCategory(Named then) {
        ask("Yeni kategori", "", name -> {
            addCategory(a, name);
            category = name;
            if (then != null) then.on(name);
            fill();
        });
    }

    private void choose(String title, Named done) {
        ArrayList<String> cats = categories(a);
        String[] rows = new String[cats.size() + 1];
        for (int i = 0; i < cats.size(); i++) rows[i] = cats.get(i);
        rows[cats.size()] = "+ Yeni kategori";
        new Ask(a).setTitle(title).setItems(rows, (d, i) -> {
            if (i < cats.size()) done.on(cats.get(i));
            else newCategory(done);
        }).setNegativeButton("Vazgeç", null).show();
    }

    /** The category editor: each row can go up, be renamed or be removed. */
    private void manage() {
        LinearLayout list = s.column();
        list.setPadding(s.dp(18), s.dp(6), s.dp(10), 0);
        rows(list);
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        new Ask(a).setTitle("Kategorileri düzenle").setView(sv).setPositiveButton("Tamam", null).show();
    }

    private void rows(LinearLayout list) {
        list.removeAllViews();
        ArrayList<String> cats = categories(a);
        Runnable again = () -> { rows(list); fill(); };
        for (int at = 0; at < cats.size(); at++) {
            final int k = at;
            String name = cats.get(at);
            LinearLayout row = s.row();
            TextView t = s.text(name + " · " + count(new File(root(a), name)), 14);
            t.setSingleLine();
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            small(row, "↑", () -> {
                if (k == 0) return;
                Collections.swap(cats, k - 1, k);
                keep(a, cats);
                again.run();
            });
            small(row, "✎", () -> ask("Kategori adı", name, to -> {
                if (to.equals(name)) return;
                if (cats.contains(to)) { a.toast("Bu adda bir kategori var"); return; }
                empty(name, to);
                cats.set(k, to);
                keep(a, cats);
                if (name.equals(category)) category = to;
                again.run();
            }));
            small(row, "🗑", () -> {
                if (cats.size() < 2) { a.toast("Son kategori silinemez"); return; }
                String to = cats.get(k == 0 ? 1 : 0);
                new Ask(a).setTitle("“" + name + "” silinsin mi?")
                        .setMessage("İçindeki resimler silinmez, “" + to + "” kategorisine geçer.")
                        .setPositiveButton("Sil", (x, y) -> {
                            empty(name, to);
                            cats.remove(name);
                            keep(a, cats);
                            again.run();
                        }).setNegativeButton("Vazgeç", null).show();
            });
            list.addView(row);
        }
        TextView more = s.button("+ Yeni kategori", false, () -> newCategory(n -> rows(list)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, s.dp(10), s.dp(8), s.dp(4));
        list.addView(more, p);
    }

    private void small(LinearLayout row, String mark, Runnable tap) {
        TextView t = s.text(mark, 17);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(v -> tap.run());
        row.addView(t, s.dp(42), s.dp(46));
    }

    /** Moves every picture of one category into another and removes the old folder. */
    private void empty(String from, String to) {
        Set<String> marked = fav();
        for (File f : pictures(a, from)) {
            String old = key(f);
            File target = free(a, to, f.getName());
            if (f.renameTo(target) && marked.remove(old)) marked.add(key(target));
        }
        fav(marked);
        chosen.clear();
        new File(root(a), from).delete();
    }
}
