package app.darknes.designlab;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The lettering screens: tool dock, text editor, font browser and colour sheet. */
final class TextUi {
    static int DEEP = 0xFF2F5D3A, INK = 0xFF18241B, GREY = 0xFF56645A, PAPER = 0xFFFBFCF8,
            SOFT = 0xFFEDF1E7, TILE = 0xFFF0F3EB, PICK = 0xFFDCEBD6, EDGE = 0xFFD5DCD0, GROUND = 0xFFE9EDE4;

    static final class Tool {
        final String icon, label;
        final Runnable run;
        Tool(String icon, String label, Runnable run) { this.icon = icon; this.label = label; this.run = run; }
    }

    private static final String[] TABS = {"Yazım", "Görünüm", "Şekil", "3D", "Efekt"};
    private static final String[][] GROUPS = {
            {"Düzenle", "Yazı tipi", "Hizala", "Aralık", "Kalın / İtalik", "Dönüştür", "Harf aralığı", "Satır aralığı", "Karakter stilleri",
                    "Paragraf", "Paragraf stilleri", "Dikey", "Metin kutusu", "İç boşluk", "AI Prompt", "Yeni yazı"},
            {"Renk", "Parlak yazı", "Harf boya", "Harf ayarı", "Stil galerisi", "Doku", "Kontur", "Gölge", "İç gölge", "Arka plan", "Opaklık", "Bulanıklık", "Parlama",
                    "Noktalı kenar", "Dolgu / kontur değiştir", "Katman karışım modu"},
            {"Eğri", "Yol üzerinde", "Zarf", "Perspektif", "Çarpıt", "Ağ", "Bükme fırçası", "Kukla", "Döndür", "Boyut", "Daralt",
                    "Harfleri yeniden çiz", "Kes ve doldur", "Sıvı birleştirme", "Harfleri dokuma", "Dış hat", "Dalga"},
            {"3D metin", "3D döndürme", "Eğim ve kabartma", "3D gölge", "3D Tüy", "Maket", "Kes ve katla", "Yansıma"}};

    private static int dp(Context c, float v) { return Ui.dp(c, v); }

    private static TextView label(Context c, String s, float size, int colour, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colour);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }

    private static TextView button(Context c, String s, float size, int back, int ink, float radius, Runnable run) {
        TextView t = label(c, s, size, ink, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        t.setBackground(Ui.round(c, back, radius));
        t.setSingleLine();
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private static ImageView image(Context c, String icon, int back, int ink, Runnable run) {
        ImageView i = Ui.icon(c, icon);
        i.setColorFilter(ink);
        i.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        i.setBackground(Ui.round(c, back, 14));
        i.setOnClickListener(v -> run.run());
        return i;
    }

    private static LinearLayout.LayoutParams at(Context c, int w, int h, float weight, int left, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w > 0 ? dp(c, w) : w, h > 0 ? dp(c, h) : h, weight);
        p.setMargins(dp(c, left), dp(c, top), 0, 0);
        return p;
    }

    /** A row of equal buttons with one lit, on a soft ground. */
    private static LinearLayout segments(Context c, String[] names, int now, int lit, int litInk, java.util.function.IntConsumer pick) {
        LinearLayout row = Ui.row(c);
        row.setBackground(Ui.round(c, SOFT, 16));
        row.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            all[i] = button(c, names[i], 13, i == now ? lit : 0, i == now ? litInk : INK, 12, () -> {
                for (int j = 0; j < all.length; j++) {
                    all[j].setBackground(Ui.round(c, j == k ? lit : 0, 12));
                    all[j].setTextColor(j == k ? litInk : INK);
                }
                pick.accept(k);
            });
            all[i].setPadding(0, 0, 0, 0);
            row.addView(all[i], new LinearLayout.LayoutParams(0, dp(c, 42), 1));
        }
        return row;
    }

    // ---------- the dock under the canvas ----------

    private static int tab = 0;

    static void dock(MainActivity a, LinearLayout into, Layer l, List<Tool> tools, Runnable fonts, Consumer<Float> resize) {
        into.removeAllViews();
        LinearLayout top = Ui.row(a);
        LinearLayout font = Ui.row(a);
        font.setBackground(Ui.round(a, PAPER, 16));
        font.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        TextView name = label(a, fontName(l.font), 16, INK, false);
        name.setTypeface(Fonts.face(l.font, false));
        name.setSingleLine();
        font.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        font.addView(label(a, "Yazı tipi", 12, GREY, false));
        font.setOnClickListener(v -> fonts.run());
        top.addView(font, new LinearLayout.LayoutParams(0, dp(a, 50), 1));
        LinearLayout size = Ui.row(a);
        size.setBackground(Ui.round(a, PAPER, 16));
        TextView value = label(a, String.valueOf(Math.round(a.textSize(l))), 15, INK, true);
        value.setGravity(Gravity.CENTER);
        for (int i = 0; i < 2; i++) {
            final float by = i == 0 ? 1 / 1.08f : 1.08f;
            TextView step = button(a, i == 0 ? "−" : "+", 21, 0, INK, 14, () -> {
                resize.accept(by);
                value.setText(String.valueOf(Math.round(a.textSize(l))));
            });
            size.addView(step, new LinearLayout.LayoutParams(dp(a, 44), dp(a, 50)));
            if (i == 0) size.addView(value, new LinearLayout.LayoutParams(dp(a, 40), -2));
        }
        top.addView(size, at(a, -2, 50, 0, 8, 0));
        into.addView(top);

        LinearLayout sheet = Ui.column(a);
        sheet.setBackground(Ui.round(a, PAPER, 24));
        sheet.setPadding(dp(a, 10), dp(a, 10), dp(a, 10), dp(a, 6));
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(4);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(grid);
        Runnable fill = () -> {
            grid.removeAllViews();
            scroll.scrollTo(0, 0);
            for (Tool t : inTab(tools, tab)) {
                LinearLayout cell = Ui.column(a);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(Ui.round(a, TILE, 18));
                ImageView icon = Ui.icon(a, t.icon);
                icon.setColorFilter(t.label.equals("Sil") ? 0xFFA8321F : DEEP);
                cell.addView(icon, new LinearLayout.LayoutParams(dp(a, 24), dp(a, 24)));
                TextView s = label(a, t.label, 11, INK, false);
                s.setGravity(Gravity.CENTER);
                s.setMaxLines(2);
                cell.addView(s, at(a, -1, -2, 0, 0, 5));
                cell.setOnClickListener(v -> t.run.run());
                GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                p.width = 0;
                p.height = dp(a, 76);
                p.setMargins(dp(a, 3), dp(a, 3), dp(a, 3), dp(a, 3));
                grid.addView(cell, p);
            }
        };
        sheet.addView(segments(a, TABS, tab, DEEP, Color.WHITE, i -> { tab = i; fill.run(); }));
        sheet.addView(scroll, at(a, -1, 168, 0, 0, 8));
        fill.run();
        into.addView(sheet, at(a, -1, -2, 0, 0, 8));
    }

    /** The tools of one tab, in the listed order; whatever no list names goes to the last tab. */
    private static List<Tool> inTab(List<Tool> tools, int which) {
        ArrayList<Tool> out = new ArrayList<>();
        if (which < GROUPS.length) {
            for (String want : GROUPS[which]) for (Tool t : tools) if (t.label.equals(want)) out.add(t);
        } else for (Tool t : tools) {
            boolean listed = false;
            for (String[] g : GROUPS) for (String s : g) listed |= s.equals(t.label);
            if (!listed) out.add(t);
        }
        return out;
    }

    // ---------- the text editor ----------

    static void editor(MainActivity a, Layer old, Consumer<String> done, java.util.function.IntConsumer align, Runnable fonts) {
        Dialog d = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(GROUND);
        String start = old == null ? "" : old.text;
        String face = old == null ? "sans-serif" : old.font;

        FrameLayout stage = new FrameLayout(a);
        stage.setBackground(Ui.round(a, PAPER, 22));
        TextView show = label(a, start, 34, old != null && (old.fill[0] >>> 24) > 0 ? old.fill[0] : DEEP, false);
        show.setTypeface(Fonts.face(face, old != null && old.bold));
        show.setGravity(Gravity.CENTER);
        show.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12));
        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        sv.addView(show);
        stage.addView(sv);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1);
        sp.setMargins(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 10));
        root.addView(stage, sp);

        LinearLayout sheet = Ui.column(a);
        sheet.setBackground(Ui.sheet(a, false));
        ((GradientDrawable) sheet.getBackground()).setColor(PAPER);
        sheet.setPadding(dp(a, 16), dp(a, 10), dp(a, 16), dp(a, 14));
        EditText input = new EditText(a);

        LinearLayout head = Ui.row(a);
        head.addView(button(a, "İptal", 14, 0, GREY, 14, d::dismiss), at(a, -2, 42, 0, 0, 0));
        TextView title = label(a, old == null ? "Yeni yazı" : "Metni düzenle", 17, INK, true);
        title.setGravity(Gravity.CENTER);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Runnable ok = () -> {
            d.dismiss();
            if (!input.getText().toString().trim().isEmpty()) done.accept(input.getText().toString());
        };
        head.addView(button(a, "Tamam", 14, DEEP, Color.WHITE, 21, ok), at(a, -2, 42, 0, 0, 0));
        sheet.addView(head);
        sheet.addView(Dress.rule(a, 0));

        ArrayList<String> past = new ArrayList<>(), future = new ArrayList<>();
        String[] last = {start};
        boolean[] replaying = {false};
        Consumer<String> put = s -> { input.setText(s); input.setSelection(s.length()); };
        Consumer<String> insert = s -> {
            int from = Math.max(0, input.getSelectionStart()), to = Math.max(from, input.getSelectionEnd());
            input.getText().replace(from, to, s);
        };
        LinearLayout tools = Ui.row(a);
        Locale tr = new Locale("tr", "TR");
        View[] row = {
                image(a, "undo", SOFT, INK, () -> {
                    if (past.isEmpty()) return;
                    future.add(last[0]);
                    replaying[0] = true;
                    put.accept(past.remove(past.size() - 1));
                    replaying[0] = false;
                }),
                image(a, "redo", SOFT, INK, () -> {
                    if (future.isEmpty()) return;
                    past.add(last[0]);
                    replaying[0] = true;
                    put.accept(future.remove(future.size() - 1));
                    replaying[0] = false;
                }),
                button(a, "Aa", 16, SOFT, INK, 14, () -> {
                    String s = input.getText().toString();
                    put.accept(s.equals(s.toUpperCase(tr)) ? s.toLowerCase(tr) : s.toUpperCase(tr));
                }),
                button(a, "☺", 20, SOFT, INK, 14, () -> EmojiSheet.show(a, insert)),
                image(a, "copy", SOFT, INK, () -> {
                    ClipboardManager board = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                    ClipData clip = board.getPrimaryClip();
                    if (clip != null && clip.getItemCount() > 0) insert.accept(String.valueOf(clip.getItemAt(0).coerceToText(a)));
                }),
                image(a, "trash", 0xFFFBE9E6, 0xFFA8321F, () -> put.accept(""))};
        for (int i = 0; i < row.length; i++) tools.addView(row[i], at(a, 0, 46, 1, i == 0 ? 0 : 7, 0));
        sheet.addView(tools, at(a, -1, -2, 0, 0, 10));

        LinearLayout font = Ui.row(a);
        LinearLayout now = Ui.row(a);
        now.setBackground(Ui.border(a, PAPER, 14));
        now.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        TextView name = label(a, fontName(face), 15, INK, false);
        name.setTypeface(Fonts.face(face, false));
        now.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        now.addView(label(a, "Yazı tipini değiştir", 13, DEEP, true));
        now.setOnClickListener(v -> { ok.run(); fonts.run(); });
        font.addView(now, new LinearLayout.LayoutParams(0, dp(a, 46), 1));
        sheet.addView(font, at(a, -1, -2, 0, 0, 10));

        input.setText(start);
        input.setSelection(start.length());
        input.setHint("Bir şeyler yaz");
        input.setTextColor(INK);
        input.setTextSize(17);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        GradientDrawable box = Ui.round(a, Ui.CARD, 18);
        box.setStroke(dp(a, 2), DEEP);
        input.setBackground(box);
        sheet.addView(input, at(a, -1, 112, 0, 0, 10));
        TextView count = label(a, "", 12, GREY, false);
        Runnable counted = () -> {
            String s = input.getText().toString();
            int words = s.trim().isEmpty() ? 0 : s.trim().split("\\s+").length;
            count.setText(words + " sözcük   " + s.codePointCount(0, s.length()) + " karakter   " + (s.isEmpty() ? 0 : s.split("\n", -1).length) + " satır");
        };
        counted.run();
        sheet.addView(count, at(a, -1, -2, 0, 0, 6));
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int n, int m) {}
            @Override public void onTextChanged(CharSequence s, int i, int n, int m) {}
            @Override public void afterTextChanged(Editable s) {
                if (!replaying[0]) {
                    past.add(last[0]);
                    if (past.size() > 100) past.remove(0);
                    future.clear();
                }
                last[0] = s.toString();
                show.setText(last[0]);
                counted.run();
            }
        });
        if (old != null) {
            int[] sides = {1, 0, 2};
            int picked = old.justify ? 3 : old.align == 1 ? 0 : old.align == 0 ? 1 : 2;
            sheet.addView(segments(a, new String[]{"Sola", "Orta", "Sağa", "Yasla"}, picked, Ui.CARD, INK,
                    i -> align.accept(i == 3 ? -1 : sides[i])), at(a, -1, -2, 0, 0, 10));
        }
        root.addView(sheet);
        d.setContentView(root);
        Press.watch(d.getWindow());
        Press.show(d);
        Window w = d.getWindow();
        w.setStatusBarColor(GROUND);
        w.setLayout(-1, -1);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    // ---------- the font browser ----------

    static String fontName(String font) {
        if (font.startsWith(Fonts.ASSET)) return Fonts.label(font.substring(Fonts.ASSET.length()));
        if (font.startsWith(Fonts.PREFIX)) return Fonts.label(font.substring(Fonts.PREFIX.length()));
        return "Sistem " + font.replace("sans-serif", "düz");
    }

    private static String kind(String name) {
        if (name.contains("Kalın") || name.equals("Anton") || name.equals("Archivo Black")) return "Başlık";
        for (String s : new String[]{"Lora", "Bitter", "Gelasio", "Cardo", "Crimson", "Bonum", "Schola", "Pagella", "Termes", "Caladea", "Sistem serif"})
            if (name.startsWith(s)) return "Serif";
        if (name.contains("Chorus") || name.startsWith("Comic") || name.endsWith("cursive") || name.endsWith("casual")) return "El yazısı";
        if (name.startsWith("Anonymous") || name.startsWith("Daktilo") || name.endsWith("monospace")) return "Daktilo";
        return "Modern";
    }

    private static List<String> stored(SharedPreferences p, String key) {
        ArrayList<String> out = new ArrayList<>();
        for (String s : p.getString(key, "").split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** @param done the chosen font and the letter size */
    static void fontScreen(MainActivity a, Layer l, java.util.function.BiConsumer<String, Float> done) {
        Dialog d = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        SharedPreferences prefs = a.getSharedPreferences("fontpicks", Context.MODE_PRIVATE);
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(PAPER);
        root.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 10));
        String[] sel = {l.font};
        int[] view = {0, 0};                       // tab, category
        String[] query = {""};

        LinearLayout head = Ui.row(a);
        head.addView(image(a, "close", SOFT, INK, d::dismiss), at(a, 44, 44, 0, 0, 0));
        head.addView(label(a, "Yazı tipleri", 20, INK, true), at(a, 0, -2, 1, 12, 0));
        head.addView(button(a, "+ Font ekle", 13, SOFT, INK, 14, () -> new Ask(a).setTitle("Font ekle")
                .setItems(new String[]{"Dosya seç (.ttf / .otf)", "Klasör seç"}, (x, i) -> {
                    d.dismiss();
                    if (i == 0) a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 6);
                    else a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 7);
                }).show()), at(a, -2, 44, 0, 8, 0));
        root.addView(head);
        root.addView(Dress.rule(a, 0));

        LinearLayout card = Ui.column(a);
        card.setGravity(Gravity.CENTER);
        card.setBackground(Ui.round(a, INK, 22));
        card.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 8));
        String sample = l.text.split("\n", -1)[0];
        TextView big = label(a, sample.length() > 40 ? sample.substring(0, 40) : sample, 34, Theme.tint(0xFFF4F7F0), false);
        TextView glyphs = label(a, "ABCÇĞİÖŞÜ abcçğıöşü 0123", 14, Theme.tint(0xFFC9D6C4), false);
        TextView which = label(a, "", 12, Theme.tint(0xFFA9B8A5), false);
        for (TextView t : new TextView[]{big, glyphs, which}) {
            t.setGravity(Gravity.CENTER);
            t.setSingleLine();
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(t, at(a, -1, -2, 0, 0, 4));
        }
        Runnable preview = () -> {
            big.setTypeface(Fonts.face(sel[0], l.bold));
            glyphs.setTypeface(Fonts.face(sel[0], false));
            which.setText(fontName(sel[0]));
        };
        preview.run();
        root.addView(card, at(a, -1, 140, 0, 0, 10));

        // only the rows on screen are built, so a folder of thousands of fonts opens at once
        ArrayList<String> rows = new ArrayList<>();
        ListView list = new ListView(a);
        list.setDivider(null);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        TextView none = label(a, "", 13, GREY, false);
        none.setPadding(0, dp(a, 20), 0, 0);
        none.setGravity(Gravity.CENTER_HORIZONTAL);
        Runnable[] fill = new Runnable[1];
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Object getItem(int i) { return rows.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                LinearLayout box = (LinearLayout) old;
                if (box == null) {
                    box = Ui.column(a);
                    box.setPadding(0, 0, 0, dp(a, 6));
                    LinearLayout row = Ui.row(a);
                    row.setPadding(dp(a, 16), 0, 0, 0);
                    LinearLayout words = Ui.column(a);
                    TextView name = label(a, "", 21, INK, false);
                    name.setSingleLine();
                    words.addView(name);
                    words.addView(label(a, "", 11, GREY, false));
                    row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
                    row.addView(button(a, "☆", 22, 0, DEEP, 14, () -> {}), new LinearLayout.LayoutParams(dp(a, 54), dp(a, 60)));
                    box.addView(row, new LinearLayout.LayoutParams(-1, dp(a, 62)));
                }
                String key = rows.get(i), name = fontName(key);
                LinearLayout row = (LinearLayout) box.getChildAt(0);
                GradientDrawable back = Ui.round(a, key.equals(sel[0]) ? PICK : TILE, 16);
                if (key.equals(sel[0])) back.setStroke(dp(a, 2), DEEP);
                row.setBackground(back);
                LinearLayout words = (LinearLayout) row.getChildAt(0);
                TextView t = (TextView) words.getChildAt(0);
                t.setText(name);
                t.setTypeface(Fonts.face(key, false));
                ((TextView) words.getChildAt(1)).setText(kind(name));
                TextView star = (TextView) row.getChildAt(1);
                star.setText(stored(prefs, "fav").contains(key) ? "★" : "☆");
                star.setOnClickListener(v -> {
                    List<String> f = stored(prefs, "fav");
                    if (!f.remove(key)) f.add(key);
                    prefs.edit().putString("fav", String.join("\n", f)).apply();
                    fill[0].run();
                });
                row.setOnClickListener(v -> { sel[0] = key; preview.run(); notifyDataSetChanged(); });
                return box;
            }
        };
        list.setAdapter(adapter);
        fill[0] = () -> {
            rows.clear();
            ArrayList<String> all = new ArrayList<>();
            if (view[0] != 3) {
                for (String file : Fonts.builtIn()) all.add(Fonts.ASSET + file);
                for (String s : new String[]{"sans-serif", "sans-serif-condensed", "serif", "monospace", "cursive", "casual"}) all.add(s);
            }
            for (String file : Fonts.names()) all.add(Fonts.key(file));
            List<String> fav = stored(prefs, "fav"), recent = stored(prefs, "recent");
            if (view[0] == 2) {
                ArrayList<String> r = new ArrayList<>(recent);
                r.retainAll(all);
                all = r;
            }
            String[] cats = {"Tümü", "Modern", "Başlık", "Serif", "El yazısı", "Daktilo"};
            Locale tr = new Locale("tr", "TR");
            for (String key : all) {
                String name = fontName(key);
                if (view[0] == 1 && !fav.contains(key)) continue;
                if (view[1] > 0 && !kind(name).equals(cats[view[1]])) continue;
                if (name.toLowerCase(tr).contains(query[0].toLowerCase(tr))) rows.add(key);
            }
            none.setText(view[0] == 3 ? "Henüz font eklemedin. Üstteki “+ Font ekle” ile .ttf / .otf seç." : "Burada yazı tipi yok.");
            none.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            adapter.notifyDataSetChanged();
        };

        root.addView(segments(a, new String[]{"Tümü", "Favoriler", "Son", "Benim"}, 0, Ui.CARD, DEEP,
                i -> { view[0] = i; fill[0].run(); }), at(a, -1, -2, 0, 0, 10));
        EditText search = new EditText(a);
        search.setHint("Yazı tipi ara…");
        search.setSingleLine();
        search.setTextSize(14);
        search.setTextColor(INK);
        search.setBackground(Ui.round(a, SOFT, 23));
        search.setPadding(dp(a, 18), 0, dp(a, 18), 0);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int i, int n, int m) {}
            @Override public void onTextChanged(CharSequence s, int i, int n, int m) {}
            @Override public void afterTextChanged(Editable s) { query[0] = s.toString().trim(); fill[0].run(); }
        });
        root.addView(search, at(a, -1, 46, 0, 0, 8));
        HorizontalScrollView chips = new HorizontalScrollView(a);
        chips.setHorizontalScrollBarEnabled(false);
        LinearLayout cr = Ui.row(a);
        String[] cats = {"Tümü", "Modern", "Başlık", "Serif", "El yazısı", "Daktilo"};
        TextView[] chip = new TextView[cats.length];
        for (int i = 0; i < cats.length; i++) {
            final int k = i;
            chip[i] = button(a, cats[i], 12.5f, PAPER, INK, 21, () -> {
                view[1] = k;
                for (int j = 0; j < chip.length; j++) chip[j].setBackground(j == k ? Ui.round(a, PICK, 21) : Ui.border(a, PAPER, 21));
                fill[0].run();
            });
            chip[i].setBackground(i == 0 ? Ui.round(a, PICK, 21) : Ui.border(a, PAPER, 21));
            cr.addView(chip[i], at(a, -2, 40, 0, i == 0 ? 0 : 6, 0));
        }
        chips.addView(cr);
        root.addView(chips, at(a, -1, -2, 0, 0, 8));
        root.addView(none);
        root.addView(list, at(a, -1, 0, 1, 0, 4));
        fill[0].run();
        new Thread(() -> {                          // new files of the chosen folder, without holding the screen
            if (Fonts.scan(a) > 0) a.runOnUiThread(() -> { if (d.isShowing()) fill[0].run(); });
        }).start();

        float[] size = {a.textSize(l)};
        LinearLayout foot = Ui.row(a);
        foot.addView(Ui.slider(a, "Boyut", 12, Math.max(300, Math.round(size[0])), Math.round(size[0]), v -> size[0] = v),
                new LinearLayout.LayoutParams(0, -2, 1));
        foot.addView(button(a, "Uygula", 14, DEEP, Color.WHITE, 23, () -> {
            List<String> r = stored(prefs, "recent");
            r.remove(sel[0]);
            r.add(0, sel[0]);
            prefs.edit().putString("recent", String.join("\n", r.subList(0, Math.min(8, r.size())))).apply();
            d.dismiss();
            done.accept(sel[0], size[0]);
        }), at(a, -2, 46, 0, 10, 0));
        root.addView(foot, at(a, -1, -2, 0, 0, 6));
        d.setContentView(root);
        Press.watch(d.getWindow());
        Press.show(d);
        Window w = d.getWindow();
        w.setStatusBarColor(PAPER);
        w.setLayout(-1, -1);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
    }

    // ---------- the colour sheet ----------

    private static final int[] SOLID = {0xFF18241B, 0xFFFFFFFF, 0xFF2F5D3A, 0xFF116682, 0xFF1C3FD6, 0xFF6A35C9, 0xFFB0236B, 0xFFD6203C, 0xFFF0641E,
            0xFFF2B705, 0xFF7BC043, 0xFF19B5A5, 0xFF8A5A3A, 0xFFC9A038, 0xFF9AA0A6, 0xFFF7C6D0, 0xFFBFE3F5, 0xFFE4F0DE};
    private static final int[][] BLEND = {{0xFFF9D423, 0xFFE14F62, 2}, {0xFF43CBFF, 0xFF9708CC, 2}, {0xFF2F5D3A, 0xFFB6E36B, 2}, {0xFFFF9A9E, 0xFFFECFEF, 1},
            {0xFF0F2027, 0xFF2C7A93, 1}, {0xFFF7971E, 0xFFFFD200, 0}, {0xFF8E2DE2, 0xFF4A00E0, 2}, {0xFF11998E, 0xFF38EF7D, 0}, {0xFF232526, 0xFF9AA0A6, 1},
            {0xFFC31432, 0xFF240B36, 1}, {0xFFFDC830, 0xFFF37335, 2}, {0xFF00C6FF, 0xFF0072FF, 3}};
    private static final int[][] METAL = {{0xFF8A6A1F, 0xFFF7E39A, 7}, {0xFF6E7378, 0xFFF4F6F8, 7}, {0xFF9A5B55, 0xFFF6CFC4, 7}, {0xFF7C3F1D, 0xFFE9A578, 7},
            {0xFF23272B, 0xFFAEB8C0, 7}, {0xFF0B0724, 0xFF8E3FC4, 7}};

    static void colours(MainActivity a, LinearLayout into, int[] current, Consumer<int[]> set, Runnable pictures) {
        int[][] now = {current.clone()};
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(6);
        int[] tab = {current.length < 2 ? 0 : current.length > 2 && current[2] == 7 ? 2 : 1};
        Runnable[] fill = new Runnable[1];
        Consumer<int[]> pick = c -> { now[0] = c.clone(); set.accept(c.clone()); fill[0].run(); };
        fill[0] = () -> {
            grid.removeAllViews();
            ArrayList<int[]> values = new ArrayList<>();
            if (tab[0] == 0) {
                for (int c : Ui.kept(a)) values.add(new int[]{c});
                for (int c : SOLID) values.add(new int[]{c});
            } else {
                if (tab[0] == 1) values.addAll(Ui.keptGradients(a));
                for (int[] v : tab[0] == 1 ? BLEND : METAL) values.add(v);
            }
            for (int[] v : values) {
                View dot = new View(a);
                GradientDrawable g = v.length == 1 ? Ui.round(a, v[0], 23)
                        : new GradientDrawable(GradientDrawable.Orientation.TL_BR, v[2] == 7 ? new int[]{v[0], v[1], v[0], v[1]} : Ui.stops(v));
                g.setCornerRadius(dp(a, 23));
                boolean on = java.util.Arrays.equals(v, now[0]);
                g.setStroke(dp(a, on ? 3 : 1), on ? INK : EDGE);
                dot.setBackground(g);
                dot.setOnClickListener(x -> pick.accept(v));
                GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                p.width = 0;
                p.height = dp(a, 44);
                p.setMargins(dp(a, 5), dp(a, 5), dp(a, 5), dp(a, 5));
                grid.addView(dot, p);
            }
        };
        into.addView(segments(a, new String[]{"Düz renk", "Gradyan", "Metalik"}, tab[0], Ui.CARD, INK, i -> { tab[0] = i; fill[0].run(); }));
        LinearLayout actions = Ui.row(a);
        Runnable[] run = {
                () -> { if (Ui.eyedropper != null) Ui.eyedropper.accept(c -> pick.accept(new int[]{c})); },
                () -> Ui.picker(a, now[0][0], c -> pick.accept(new int[]{c})),
                () -> { Ui.keep(a, now[0][0], true); fill[0].run(); },
                pictures};
        String[] names = {"Damlalık", "Renk çarkı", "+ Kaydet", "Doku"};
        for (int i = 0; i < names.length; i++) {
            TextView b = button(a, names[i], 12, PAPER, INK, 14, run[i]);
            b.setBackground(Ui.border(a, PAPER, 14));
            b.setPadding(0, 0, 0, 0);
            actions.addView(b, at(a, 0, 42, 1, i == 0 ? 0 : 6, 0));
        }
        into.addView(actions, at(a, -1, -2, 0, 0, 8));
        into.addView(grid, at(a, -1, -2, 0, 0, 4));
        fill[0].run();
    }
}
