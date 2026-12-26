package app.darknes.designlab;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** "My projects": every kept work with a preview. */
final class Library {
    /** The sheet from the bottom: import card, then the kept projects two across. */
    static void open(MainActivity a) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.column(a);
        sheet.setBackground(top(a, Ui.BG));
        sheet.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), 0);
        handle(a, sheet);

        LinearLayout head = Ui.row(a);
        head.addView(badge(a, "folder", Ui.CHIP, 40));
        TextView title = words(a, "Projelerim", 20, true);
        title.setPadding(dp(a, 10), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView more = Ui.round(a, "sliders", 40, Ui.CHIP, null);
        head.addView(more);
        sheet.addView(head);

        LinearLayout in = Ui.row(a);
        in.setBackground(Ui.round(a, Ui.LIGHT, 18));
        in.setPadding(dp(a, 12), dp(a, 12), dp(a, 10), dp(a, 12));
        ImageView sign = badge(a, "folder", Ui.GREEN, 44);
        sign.setColorFilter(0xFFFFFFFF);
        sign.setBackground(Ui.round(a, Ui.GREEN, 14));
        in.addView(sign);
        LinearLayout what = Ui.column(a);
        what.setPadding(dp(a, 10), 0, 0, 0);
        what.addView(words(a, "İçe aktar", 15, true));
        LinearLayout kinds = Ui.row(a);
        for (String kind : new String[]{"DESIGN", "PSD"}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, dp(a, 4), dp(a, 4), 0);
            kinds.addView(tag(a, kind), p);
        }
        what.addView(kinds);
        in.addView(what, new LinearLayout.LayoutParams(0, -2, 1));
        in.addView(words(a, "▸", 16, true));
        in.setOnClickListener(v -> importSheet(a, d));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(a, 14);
        sheet.addView(in, ip);

        ScrollView sv = new ScrollView(a);
        sv.setClipToPadding(false);
        sv.setPadding(0, dp(a, 6), 0, dp(a, 16));
        LinearLayout list = Ui.column(a);
        sv.addView(list);
        sheet.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        more.setOnClickListener(v -> menu(a, d, v, list));
        fill(a, d, list);
        place(a, d, sheet);
    }

    /** Saving, a blank canvas, backups and the order of the list, behind the button at the top. */
    private static void menu(MainActivity a, Dialog d, View anchor, LinearLayout list) {
        PopupMenu m = new PopupMenu(a, anchor);
        m.getMenu().add("Açık çalışmayı proje olarak kaydet").setOnMenuItemClickListener(i -> {
            ask(a, "Proje adı", "Proje", name -> { keep(a, name); fill(a, d, list); });
            return true;
        });
        m.getMenu().add("Yeni boş tuval (boyut seç)").setOnMenuItemClickListener(i -> { d.dismiss(); a.chooseSize(true); return true; });
        m.getMenu().add(byName ? "Tarihe göre sırala" : "Ada göre sırala").setOnMenuItemClickListener(i -> {
            byName = !byName;
            fill(a, d, list);
            return true;
        });
        m.getMenu().add("Tümünü yedekle").setOnMenuItemClickListener(i -> { a.backup(); return true; });
        m.getMenu().add("Yedekten geri yükle").setOnMenuItemClickListener(i -> { d.dismiss(); a.restoreBackup(); return true; });
        m.show();
    }

    private static boolean byName = false;

    private static void importSheet(MainActivity a, Dialog parent) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.column(a);
        sheet.setBackground(top(a, Ui.BG));
        sheet.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 24));
        handle(a, sheet);
        LinearLayout head = Ui.row(a);
        head.addView(badge(a, "folder", Ui.CHIP, 40));
        TextView title = words(a, "İçe aktar", 20, true);
        title.setPadding(dp(a, 10), 0, 0, 0);
        head.addView(title);
        sheet.addView(head);
        LinearLayout pick = Ui.row(a);
        pick.setPadding(dp(a, 8), dp(a, 12), dp(a, 8), dp(a, 12));
        pick.addView(badge(a, "export", Ui.CHIP, 40));
        LinearLayout text = Ui.column(a);
        text.setPadding(dp(a, 12), 0, 0, 0);
        text.addView(words(a, "Sistem seçiciyle seçin", 15, false));
        TextView under = words(a, "Başka yerlerdeki dosyalar için (İndirilenler, Drive, diğer uygulamalar)", 12, false);
        under.setSingleLine(false);
        text.addView(under);
        pick.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        pick.setOnClickListener(v -> { d.dismiss(); parent.dismiss(); a.openFile(); });
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(a, 10);
        sheet.addView(pick, pp);
        d.setContentView(sheet);
        Touch.watch(d.getWindow());
        bottom(d, -2);
        d.show();
    }

    private static void fill(MainActivity a, Dialog d, LinearLayout list) {
        list.removeAllViews();
        File[] all = root(a).listFiles(File::isDirectory);
        if (all == null || all.length == 0) {
            LinearLayout none = Ui.column(a);
            none.setGravity(Gravity.CENTER_HORIZONTAL);
            none.setPadding(0, dp(a, 36), 0, 0);
            none.addView(badge(a, "folder", Ui.CHIP, 68));
            TextView one = words(a, "Projelerim", 15, true);
            one.setPadding(0, dp(a, 12), 0, dp(a, 4));
            one.setGravity(Gravity.CENTER);
            none.addView(one);
            TextView two = words(a, "Bu klasör boş", 12, false);
            two.setGravity(Gravity.CENTER);
            none.addView(two);
            list.addView(none);
            return;
        }
        if (byName) Arrays.sort(all, (x, y) -> x.getName().compareToIgnoreCase(y.getName()));
        else Arrays.sort(all, (x, y) -> Long.compare(saved(y), saved(x)));
        LinearLayout line = null;
        for (int i = 0; i < all.length; i++) {
            if (i % 2 == 0) {
                line = Ui.row(a);
                line.setGravity(Gravity.TOP);
                list.addView(line);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(i % 2 == 0 ? 0 : dp(a, 6), dp(a, 8), i % 2 == 0 ? dp(a, 6) : 0, dp(a, 6));
            line.addView(card(a, d, list, all[i]), p);
        }
        if (all.length % 2 == 1) line.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private static long saved(File dir) { return new File(dir, "project.json").lastModified(); }

    private static View card(MainActivity a, Dialog d, LinearLayout list, File dir) {
        LinearLayout c = Ui.column(a);
        FrameLayout frame = new FrameLayout(a);
        ImageView picture = new ImageView(a);
        ArrayList<Page> pages = Store.loadFrom(dir);
        if (!pages.isEmpty()) picture.setImageBitmap(Render.bitmap(pages.get(0), 360));
        picture.setBackground(Ui.round(a, Ui.CHIP, 16));
        picture.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8));
        frame.addView(picture, -1, -1);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        tp.setMargins(dp(a, 8), dp(a, 8), 0, 0);
        frame.addView(tag(a, "DESIGN"), tp);
        frame.setOnClickListener(v -> confirm(a, d, dir));
        c.addView(frame, new LinearLayout.LayoutParams(-1, dp(a, 140)));
        TextView name = words(a, dir.getName(), 14, true);
        name.setPadding(0, dp(a, 8), 0, 0);
        c.addView(name);
        c.addView(words(a, new SimpleDateFormat("d MMM yyyy HH:mm:ss", new Locale("tr")).format(new Date(saved(dir))), 11, false));
        LinearLayout buttons = Ui.row(a);
        buttons.setPadding(0, dp(a, 6), 0, 0);
        View[] three = {
                Ui.round(a, "edit", 36, Ui.CHIP, v -> rename(a, d, list, dir)),
                Ui.round(a, "share", 36, Ui.CHIP, v -> share(a, dir)),
                Ui.round(a, "trash", 36, Ui.CHIP, v -> delete(a, d, list, dir))};
        for (View one : three) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(a, 36), dp(a, 36));
            p.rightMargin = dp(a, 14);
            buttons.addView(one, p);
        }
        c.addView(buttons);
        return c;
    }

    private static void rename(MainActivity a, Dialog d, LinearLayout list, File dir) {
        EditText input = new EditText(a);
        input.setSingleLine(true);
        input.setText(dir.getName());
        input.selectAll();
        box(a, "edit", "Düzenle", input, "İptal", "Tamam", () -> {
            String n = input.getText().toString().trim();
            if (!n.equals(dir.getName()) && !dir.renameTo(new File(root(a), free(a, n)))) a.toast("Ad değiştirilemedi");
            fill(a, d, list);
        });
    }

    private static void delete(MainActivity a, Dialog d, LinearLayout list, File dir) {
        TextView sure = words(a, "\"" + dir.getName() + "\" silinsin mi? Geri alınamaz.", 13, false);
        sure.setSingleLine(false);
        box(a, "trash", "Sil", sure, "Hayır", "Evet", () -> { Design.delete(dir); fill(a, d, list); });
    }

    private static void confirm(MainActivity a, Dialog d, File dir) {
        TextView sure = words(a, "Projeyi açmak istediğinize emin misiniz?", 13, false);
        sure.setSingleLine(false);
        box(a, "info", "Onay", sure, "Hayır", "Evet", () -> load(a, d, dir));
    }

    /** Reads the project away from the screen, showing that it is being opened. */
    private static void load(MainActivity a, Dialog sheet, File dir) {
        LinearLayout body = Ui.column(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        ProgressBar ring = new ProgressBar(a);
        ring.setIndeterminateTintList(ColorStateList.valueOf(Ui.GREEN));
        body.addView(ring, dp(a, 40), dp(a, 40));
        Dialog wait = box(a, "reset", "Tasarım açılıyor", body, null, null, null);
        wait.setCancelable(false);
        new Thread(() -> {
            ArrayList<Page> pages = Store.loadFrom(dir);
            a.runOnUiThread(() -> {
                if (a.isDestroyed()) return;
                wait.dismiss();
                if (pages.isEmpty()) a.toast("Proje okunamadı");
                else {
                    sheet.dismiss();
                    a.openPages(pages);      // still asks what to do with work that is open
                }
            });
        }).start();
    }

    /** Sends the project as one .design file. */
    private static void share(MainActivity a, File dir) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, dir.getName() + ".design");
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/DesignLab");
        try {
            Uri uri = a.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                Design.pack(a, Store.loadFrom(dir), out);
            }
            a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("application/octet-stream")
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Paylaş"));
        } catch (Exception e) {
            a.toast("Paylaşılamadı");
        }
    }

    // ---------- pieces ----------

    private static int dp(MainActivity a, float v) { return Ui.dp(a, v); }

    private static TextView words(MainActivity a, String s, int size, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Ui.INK);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static TextView tag(MainActivity a, String s) {
        TextView t = words(a, s, 10, true);
        t.setTextColor(0xFFFFFFFF);
        t.setBackground(Ui.round(a, Ui.GREEN, 7));
        t.setPadding(dp(a, 6), dp(a, 2), dp(a, 6), dp(a, 2));
        return t;
    }

    private static ImageView badge(MainActivity a, String icon, int colour, int size) {
        ImageView v = Ui.icon(a, icon);
        v.setBackground(Ui.round(a, colour, size / 2f));
        v.setPadding(dp(a, size / 4f), dp(a, size / 4f), dp(a, size / 4f), dp(a, size / 4f));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(a, size), dp(a, size)));
        return v;
    }

    private static GradientDrawable top(MainActivity a, int colour) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colour);
        float r = dp(a, 28);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    private static void handle(MainActivity a, LinearLayout sheet) {
        View bar = new View(a);
        bar.setBackground(Ui.round(a, Ui.EDGE, 2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(a, 32), dp(a, 4));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.bottomMargin = dp(a, 16);
        sheet.addView(bar, p);
    }

    private static void bottom(Dialog d, int height) {
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.getDecorView().setPadding(0, 0, 0, 0);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, height);
    }

    private static void place(MainActivity a, Dialog d, View sheet) {
        d.setContentView(sheet);
        Touch.watch(d.getWindow());
        bottom(d, Math.round(a.getResources().getDisplayMetrics().heightPixels * .86f));
        d.show();
    }

    /** A small centred card: a sign, a title, something under it and up to two answers. */
    private static Dialog box(MainActivity a, String icon, String title, View body, String no, String yes, Runnable run) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout c = Ui.column(a);
        c.setBackground(Ui.round(a, Ui.BG, 26));
        c.setPadding(dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 14));
        ImageView sign = Ui.icon(a, icon);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(a, 24), dp(a, 24));
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        c.addView(sign, sp);
        TextView t = words(a, title, 19, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(a, 10), 0, dp(a, 14));
        c.addView(t);
        c.addView(body);
        if (yes != null) {
            LinearLayout answers = Ui.row(a);
            answers.setGravity(Gravity.END);
            answers.setPadding(0, dp(a, 10), 0, 0);
            for (String label : new String[]{no, yes}) {
                TextView b = words(a, label, 14, true);
                b.setTextColor(Ui.GREEN);
                b.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10));
                b.setOnClickListener(v -> { d.dismiss(); if (label.equals(yes)) run.run(); });
                answers.addView(b);
            }
            c.addView(answers);
        }
        d.setContentView(c);
        Touch.watch(d.getWindow());
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        d.getWindow().setLayout(dp(a, 300), -2);
        d.show();
        return d;
    }

    private static File root(MainActivity a) { return new File(a.getFilesDir(), "projects"); }

    private static String free(MainActivity a, String wanted) {
        String name = wanted.replaceAll("[\\\\/:*?\"<>|.]", " ").trim();
        if (name.isEmpty()) name = "Proje";
        String out = name;
        for (int i = 2; new File(root(a), out).exists(); i++) out = name + " " + i;
        return out;
    }

    /** Keeps the open canvases as a new project. */
    static String keep(MainActivity a, String wanted) {
        String name = free(a, wanted);
        Store.saveTo(new File(root(a), name), a.allPages());
        Home.keepProject(a, name, a.allPages());
        return name;
    }

    static void ask(MainActivity a, String title, String start, java.util.function.Consumer<String> done) {
        EditText input = new EditText(a);
        input.setText(start);
        input.selectAll();
        new AlertDialog.Builder(a).setTitle(title).setView(Ui.form(input)).setNegativeButton("İptal", null)
                .setPositiveButton("Tamam", (d, i) -> done.accept(input.getText().toString().trim())).show();
    }
}
