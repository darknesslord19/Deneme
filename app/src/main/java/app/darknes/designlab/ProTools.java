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
        new Ask(a).setTitle("Araçlar").setItems(names, (d, k) -> {
            if (k == 0) history(a);
            else if (k == 1) BrandSheet.open(a);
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
        AlertDialog box = new Ask(a).setTitle("Geçmiş").setView(scroll).setNegativeButton("Kapat", null).create();
        for (int i = Math.min(after.size(), 40) - 1; i >= 0; i--) {      // steps that were taken back, furthest first
            int steps = i + 1;
            row(a, list, after.get(i), steps + " adım ileri", false, () -> { box.dismiss(); a.travel(steps); });
        }
        row(a, list, page, "Şu an", true, box::dismiss);
        for (int i = 0; i < before.size(); i++) {
            int steps = i + 1;
            row(a, list, before.get(i), steps + " adım geri", false, () -> { box.dismiss(); a.travel(-steps); });
        }
        Press.show(box);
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

    // ---------- many sizes ----------

    private static final String[] SIZE_NAMES = {"Gönderi 1080×1080", "Dikey gönderi 1080×1350", "Hikâye 1080×1920",
            "Yatay 1920×1080", "Küçük resim 1280×720", "Kapak 1640×624"};
    private static final int[][] SIZES = {{1080, 1080}, {1080, 1350}, {1080, 1920}, {1920, 1080}, {1280, 720}, {1640, 624}};

    private static void sizes(MainActivity a) {
        Page from = a.current();
        boolean[] on = new boolean[SIZES.length];
        new Ask(a).setTitle("Hangi boyutlar?")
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
        new Ask(a).setTitle("Hangi yazılar değişsin?")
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
        new Ask(a).setTitle("Liste").setView(f).setNegativeButton("Vazgeç", null)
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
