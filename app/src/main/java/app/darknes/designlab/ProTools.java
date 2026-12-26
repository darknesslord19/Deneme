package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** History, the brand kit, one design in many sizes and many designs from a list. */
final class ProTools {
    private ProTools() {}

    static void open(MainActivity a) {
        String[] names = {"Geçmiş", "Marka kiti", "Tek tasarımdan çok boyut", "Listeden toplu üretim"};
        new AlertDialog.Builder(a).setTitle("Araçlar").setItems(names, (d, k) -> {
            if (k == 0) history(a);
            else if (k == 1) brand(a);
            else if (k == 2) sizes(a);
            else bulk(a);
        }).show();
    }

    // ---------- history ----------

    static void history(MainActivity a) {
        Page page = a.current();
        List<Page> before = page.past(), after = page.future();
        LinearLayout list = Ui.column(a);
        list.setPadding(Ui.dp(a, 14), Ui.dp(a, 6), Ui.dp(a, 14), Ui.dp(a, 6));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(list);
        AlertDialog box = new AlertDialog.Builder(a).setTitle("Geçmiş").setView(scroll).setNegativeButton("Kapat", null).create();
        for (int i = Math.min(after.size(), 40) - 1; i >= 0; i--) {      // steps that were taken back, furthest first
            int steps = i + 1;
            row(a, list, after.get(i), steps + " adım ileri", false, () -> { box.dismiss(); a.travel(steps); });
        }
        row(a, list, page, "Şu an", true, box::dismiss);
        for (int i = 0; i < before.size(); i++) {
            int steps = i + 1;
            row(a, list, before.get(i), steps + " adım geri", false, () -> { box.dismiss(); a.travel(-steps); });
        }
        box.show();
    }

    private static void row(Context a, LinearLayout list, Page page, String name, boolean now, Runnable run) {
        LinearLayout r = Ui.row(a);
        r.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        if (now) r.setBackground(Ui.round(a, Ui.LIGHT, 14));
        ImageView v = new ImageView(a);
        v.setImageBitmap(Render.bitmap(page, 180));
        v.setBackground(Ui.border(a, 0, 4));
        r.addView(v, Ui.dp(a, 56), Ui.dp(a, 56));
        TextView t = Ui.text(a, name, 14);
        t.setPadding(Ui.dp(a, 14), 0, 0, 0);
        r.addView(t);
        r.setOnClickListener(x -> run.run());
        list.addView(r, -1, -2);
    }

    // ---------- brand kit ----------

    private static SharedPreferences kit(Context c) { return c.getSharedPreferences("brand", Context.MODE_PRIVATE); }

    private static int color(Context c, int i) {
        return kit(c).getInt("color" + i, new int[]{0xFF0F766E, 0xFFF59E0B, 0xFFFFFFFF}[i]);
    }

    private static File logo(Context c) { return new File(c.getFilesDir(), "brand-logo.png"); }

    static void brand(MainActivity a) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), Ui.dp(a, 8));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("Marka kiti").setView(scroll).setPositiveButton("Kapat", null).create();
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            box.addView(Ui.text(a, "Marka adı", 12));
            EditText name = new EditText(a);
            name.setSingleLine();
            name.setText(kit(a).getString("name", ""));
            name.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
                public void onTextChanged(CharSequence s, int x, int y, int z) {}
                public void afterTextChanged(android.text.Editable e) { kit(a).edit().putString("name", e.toString()).apply(); }
            });
            box.addView(name);
            box.addView(Ui.text(a, "Renkler: yazı, şekil, zemin (değiştirmek için dokun)", 12));
            LinearLayout colors = Ui.row(a);
            colors.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            for (int i = 0; i < 3; i++) {
                int k = i;
                android.view.View dot = new android.view.View(a);
                android.graphics.drawable.GradientDrawable g = Ui.round(a, color(a, i), 22);
                g.setStroke(Ui.dp(a, 1), Ui.EDGE);
                dot.setBackground(g);
                dot.setOnClickListener(v -> Ui.picker(a, color(a, k), c -> {
                    kit(a).edit().putInt("color" + k, c).apply();
                    Ui.keep(a, c, true);
                    fill[0].run();
                }, null));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44));
                p.rightMargin = Ui.dp(a, 12);
                colors.addView(dot, p);
            }
            box.addView(colors);
            if (logo(a).exists()) {
                ImageView v = new ImageView(a);
                v.setImageBitmap(BitmapFactory.decodeFile(logo(a).getPath()));
                box.addView(v, Ui.dp(a, 96), Ui.dp(a, 96));
            }
            button(a, box, "Logo seç", () -> a.pickPictures(false, list -> {
                if (list.isEmpty()) return;
                try (OutputStream out = new FileOutputStream(logo(a))) {
                    Fx.fitInside(list.get(0), 1200).compress(Bitmap.CompressFormat.PNG, 100, out);
                } catch (Exception e) {
                    a.toast("Logo kaydedilemedi");
                }
                fill[0].run();
            }));
            button(a, box, "Seçili yazının yazı tipini markaya kaydet", () -> {
                Layer l = a.chosenText();
                if (l == null) { a.toast("Önce tuvalde bir yazı seç"); return; }
                kit(a).edit().putString("font", l.font).putString("fontName", l.fontName).putBoolean("bold", l.bold).apply();
                a.toast("Yazı tipi kaydedildi");
            });
            button(a, box, "Logoyu tuvale ekle", () -> {
                Bitmap b = logo(a).exists() ? BitmapFactory.decodeFile(logo(a).getPath()) : null;
                if (b == null) { a.toast("Önce logo seç"); return; }
                dialog.dismiss();
                a.addPicture(b, .3f);
            });
            button(a, box, "Tasarıma marka renkleri ve yazı tipini uygula", () -> { dialog.dismiss(); apply(a); });
        };
        fill[0].run();
        dialog.show();
    }

    private static void button(Context a, LinearLayout box, String s, Runnable run) {
        TextView t = Ui.text(a, s, 14);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(Ui.dp(a, 12), Ui.dp(a, 11), Ui.dp(a, 12), Ui.dp(a, 11));
        t.setBackground(Ui.round(a, Ui.LIGHT, 22));
        t.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = Ui.dp(a, 8);
        box.addView(t, p);
    }

    private static void apply(MainActivity a) {
        Page page = a.current();
        page.snapshot();
        String font = kit(a).getString("font", null);
        for (Layer l : page.layers) {
            if (l.image != null) continue;
            boolean words = l.shape.equals("text");
            l.fill = new int[]{color(a, words ? 0 : 1)};
            if (words && font != null) {
                float size = a.textSize(l);
                l.font = font;
                l.fontName = kit(a).getString("fontName", "");
                l.bold = kit(a).getBoolean("bold", true);
                Render.fit(l, size);
            }
        }
        page.bg = new int[]{color(a, 2)};
        a.redrawAll();
    }

    // ---------- many sizes ----------

    private static final String[] SIZE_NAMES = {"Gönderi 1080×1080", "Dikey gönderi 1080×1350", "Hikâye 1080×1920",
            "Yatay 1920×1080", "Küçük resim 1280×720", "Kapak 1640×624"};
    private static final int[][] SIZES = {{1080, 1080}, {1080, 1350}, {1080, 1920}, {1920, 1080}, {1280, 720}, {1640, 624}};

    private static void sizes(MainActivity a) {
        Page from = a.current();
        boolean[] on = new boolean[SIZES.length];
        new AlertDialog.Builder(a).setTitle("Hangi boyutlar?")
                .setMultiChoiceItems(SIZE_NAMES, on, (d, k, v) -> on[k] = v)
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Oluştur", (d, w) -> {
                    int made = 0;
                    for (int i = 0; i < SIZES.length; i++)
                        if (on[i]) {
                            a.addPage(resized(from, SIZES[i][0], SIZES[i][1]));
                            made++;
                        }
                    a.toast(made > 0 ? made + " yeni tuval eklendi" : "Boyut seçilmedi");
                }).show();
    }

    /** Keeps every layer at the same relative place; backdrops keep covering the whole canvas. */
    private static Page resized(Page from, int w, int h) {
        Page p = new Page();
        p.w = w;
        p.h = h;
        p.bg = from.bg == null ? null : from.bg.clone();
        float k = Math.min(w / (float) from.w, h / (float) from.h), cover = Math.max(w / (float) from.w, h / (float) from.h);
        for (Layer old : from.layers) {
            Layer l = old.copy();
            boolean back = l.w >= from.w * .95f && l.h >= from.h * .95f;
            float s = back ? cover : k;
            l.w *= s;
            l.h *= s;
            l.cx = l.cx / from.w * w;
            l.cy = l.cy / from.h * h;
            l.strokeWidth = Math.round(l.strokeWidth * s);
            l.blur = Math.round(l.blur * s);
            l.dx = Math.round(l.dx * s);
            l.dy = Math.round(l.dy * s);
            p.layers.add(l);
        }
        return p;
    }

    // ---------- many from a list ----------

    private static void bulk(MainActivity a) {
        Page from = a.current();
        List<Integer> texts = new ArrayList<>();
        for (int i = 0; i < from.layers.size(); i++)
            if (from.layers.get(i).image == null && from.layers.get(i).shape.equals("text")) texts.add(i);
        if (texts.isEmpty()) { a.toast("Tuvale önce değişecek yazıyı ekle"); return; }
        String[] names = new String[texts.size()];
        boolean[] on = new boolean[texts.size()];
        for (int i = 0; i < names.length; i++) names[i] = from.layers.get(texts.get(i)).text.replace('\n', ' ');
        new AlertDialog.Builder(a).setTitle("Hangi yazılar değişsin?")
                .setMultiChoiceItems(names, on, (d, k, v) -> on[k] = v)
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Devam", (d, w) -> {
                    List<Integer> chosen = new ArrayList<>();
                    for (int i = 0; i < on.length; i++) if (on[i]) chosen.add(texts.get(i));
                    if (chosen.isEmpty()) a.toast("Yazı seçilmedi");
                    else listDialog(a, from, chosen);
                }).show();
    }

    private static void listDialog(MainActivity a, Page from, List<Integer> chosen) {
        EditText f = new EditText(a);
        f.setMinLines(6);
        f.setGravity(android.view.Gravity.TOP);
        f.setHint(chosen.size() == 1 ? "Her satıra bir değer:\nAyşe Yılmaz\nMehmet Kaya"
                : "Her satıra bir tasarım; " + chosen.size() + " değeri ; ile ayır:\nElma ; 25 TL\nArmut ; 30 TL");
        new AlertDialog.Builder(a).setTitle("Liste").setView(f).setNegativeButton("Vazgeç", null)
                .setNeutralButton("Tuval olarak ekle", (d, w) -> make(a, from, chosen, f.getText().toString(), false))
                .setPositiveButton("Galeriye kaydet", (d, w) -> make(a, from, chosen, f.getText().toString(), true)).show();
    }

    private static void make(MainActivity a, Page from, List<Integer> chosen, String list, boolean save) {
        List<String> lines = new ArrayList<>();
        for (String s : list.split("\n")) if (!s.trim().isEmpty()) lines.add(s.trim());
        if (lines.isEmpty()) { a.toast("Liste boş"); return; }
        int most = save ? 200 : 30;
        if (lines.size() > most) a.toast("İlk " + most + " satır kullanılacak");
        a.toast("Hazırlanıyor…");
        int saved = 0, added = 0;
        for (int n = 0; n < Math.min(most, lines.size()); n++) {
            String[] values = lines.get(n).split(";");
            Page p = new Page();
            p.w = from.w;
            p.h = from.h;
            p.bg = from.bg == null ? null : from.bg.clone();
            for (Layer l : from.layers) p.layers.add(l.copy());
            for (int i = 0; i < chosen.size() && i < values.length; i++) {
                Layer l = p.layers.get(chosen.get(i));
                float size = a.textSize(l), room = Math.max(l.w, p.w * .6f);
                l.text = values[i].trim();
                l.glyphs = "";
                Render.fit(l, size);
                if (l.w > room) { l.h *= room / l.w; l.w = room; }
            }
            if (!save) { a.addPage(p); added++; continue; }
            if (export(a, p, n)) saved++;
        }
        a.toast(save ? saved + " görsel galeriye kaydedildi" : added + " tuval eklendi");
    }

    private static boolean export(Context a, Page p, int n) {
        Uri uri = null;
        try {
            Bitmap b = Export.picture(p, Math.max(p.w, p.h), false);
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, "DesignLab_toplu_" + System.currentTimeMillis() + "_" + (n + 1) + ".png");
            v.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/DesignLab");
            uri = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
            b.recycle();
            return true;
        } catch (Exception | OutOfMemoryError e) {
            if (uri != null) a.getContentResolver().delete(uri, null, null);
            return false;
        }
    }
}
