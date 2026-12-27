package app.darknes.designlab;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Dated copies of the open work, so an earlier state can be brought back. */
final class Autosaves {
    private static final int KEEP = 15;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static String last = "";                    // what the newest copy (or the opened work) holds

    private static File root(Context c) { return new File(c.getFilesDir(), "autosaves"); }

    private static String mark(List<Page> pages) {
        StringBuilder s = new StringBuilder();
        for (Page p : pages) {
            s.append(p.w).append('x').append(p.h).append(Arrays.toString(p.bg)).append(';');
            for (Layer l : p.layers)
                s.append(System.identityHashCode(l.image)).append(l.shape).append(l.text).append(l.font)
                        .append(l.cx).append(',').append(l.cy).append(',').append(l.w).append(',').append(l.h).append(',').append(l.angle)
                        .append(l.opacity).append(Arrays.toString(l.fill)).append(l.visible).append(l.strokeWidth)
                        .append(l.shadow).append(l.blend).append(l.mask).append(l.erased).append(l.radius).append('|');
        }
        return s.toString();
    }

    private static boolean empty(List<Page> pages) {
        for (Page p : pages) if (!p.layers.isEmpty()) return false;
        return true;
    }

    /** The work as it was opened does not need a copy of its own. */
    static void opened(List<Page> pages) { if (last.isEmpty()) last = mark(pages); }

    /** Keeps a copy when something changed. Call on the screen's thread; the files are written elsewhere. */
    static void keep(Context context, List<Page> pages) {
        if (!Settings.box(context).getBoolean("autosave", true) || empty(pages)) return;
        String now = mark(pages);
        if (now.equals(last)) return;
        last = now;
        ArrayList<Page> copy = new ArrayList<>();
        for (Page p : pages) {
            Page q = new Page();
            q.w = p.w;
            q.h = p.h;
            q.name = p.name;
            q.bg = p.bg == null ? null : p.bg.clone();
            for (Layer l : p.layers) q.layers.add(l.copy());
            copy.add(q);
        }
        Context c = context.getApplicationContext();
        WRITER.execute(() -> {
            try {
                File dir = new File(root(c), String.valueOf(System.currentTimeMillis()));
                Store.saveTo(dir, copy);
                try (OutputStream out = new FileOutputStream(new File(dir, "thumb.jpg"))) {
                    Render.bitmap(copy.get(0), 180).compress(Bitmap.CompressFormat.JPEG, 85, out);
                }
                List<File> all = list(c);
                for (int i = KEEP; i < all.size(); i++) delete(all.get(i));
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.e("DesignLab", "autosave", e);
            }
        });
    }

    /** Newest first; only those that were written to the end. */
    private static List<File> list(Context c) {
        List<File> out = new ArrayList<>();
        File[] all = root(c).listFiles();
        if (all != null) for (File f : all) if (new File(f, "project.json").exists()) out.add(f);
        out.sort((x, y) -> y.getName().compareTo(x.getName()));
        return out;
    }

    private static void delete(File dir) {
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) f.delete();
        dir.delete();
    }

    private static final int RED = 0xFFD9544D;

    /** An icon in a round field. */
    private static View badge(Context c, String icon, int size, int ground, int ink) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(Ui.round(c, ground, size));
        int glyph = Ui.dp(c, size * .52f);
        f.addView(Icons.view(c, icon, ink), new FrameLayout.LayoutParams(glyph, glyph, Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, size), Ui.dp(c, size)));
        return f;
    }

    /** The question before something is brought back or deleted; the copy asked about is shown when there is one. */
    private static void ask(Context c, String icon, String title, String note, File copy, String when,
                            String yes, boolean harmful, Runnable run) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = Ui.column(c);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(c, 20), Ui.dp(c, 22), Ui.dp(c, 20), Ui.dp(c, 18));
        card.setBackground(Ui.border(c, Ui.BAR, 28));
        card.addView(badge(c, icon, 56, harmful ? 0x33D9544D : Ui.CHIP, harmful ? RED : Ui.GREEN));
        TextView head = Ui.text(c, title, 18);
        head.setTextColor(Ui.INK);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setGravity(Gravity.CENTER);
        head.setPadding(0, Ui.dp(c, 12), 0, 0);
        card.addView(head);
        TextView body = Ui.text(c, note, 13);
        body.setTextColor(Ui.INK);
        body.setAlpha(.72f);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, Ui.dp(c, 6), 0, 0);
        card.addView(body);
        if (copy != null) {
            ImageView picture = new ImageView(c);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setBackground(Ui.round(c, Ui.CHIP, 18));
            picture.setClipToOutline(true);
            picture.setImageBitmap(BitmapFactory.decodeFile(new File(copy, "thumb.jpg").getPath()));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(Ui.dp(c, 132), Ui.dp(c, 132));
            pp.topMargin = Ui.dp(c, 14);
            card.addView(picture, pp);
            TextView date = Ui.text(c, when, 12);
            date.setTextColor(Ui.INK);
            date.setPadding(0, Ui.dp(c, 8), 0, 0);
            card.addView(date);
        }
        LinearLayout buttons = Ui.row(c);
        for (int i = 0; i < 2; i++) {
            boolean go = i == 1;
            TextView b = Ui.text(c, go ? yes : "Vazgeç", 14);
            b.setGravity(Gravity.CENTER);
            int ground = !go ? Ui.CHIP : harmful ? RED : Ui.GREEN;
            b.setTextColor(!go ? Ui.INK : Color.luminance(ground) > .36f ? 0xFF1B1D12 : Color.WHITE);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setBackground(Ui.round(c, ground, 23));
            b.setOnClickListener(v -> { d.dismiss(); if (go) run.run(); });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, Ui.dp(c, 46), 1);
            bp.leftMargin = go ? Ui.dp(c, 10) : 0;
            buttons.addView(b, bp);
        }
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1, -2);
        row.topMargin = Ui.dp(c, 18);
        card.addView(buttons, row);
        d.setContentView(card);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(Math.min(Ui.dp(c, 330), c.getResources().getDisplayMetrics().widthPixels - Ui.dp(c, 40)), -2);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.55f);
    }

    static void open(MainActivity a) {
        Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = Ui.column(a);
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(Ui.BG);
        float r = Ui.dp(a, 26);
        sheet.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(sheet);
        root.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 8));

        View grip = new View(a);
        grip.setBackground(Ui.round(a, Ui.LINE, 3));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 5));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(grip, gp);

        LinearLayout head = Ui.row(a);
        head.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 8));
        head.addView(badge(a, "calendar-month", 40, Ui.CHIP, Ui.GREEN));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, 0, 0);
        TextView title = Ui.text(a, "Otomatik kayıtlar", 16);
        title.setTextColor(Ui.INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(title);
        TextView count = Ui.text(a, "", 12);
        count.setTextColor(Ui.INK);
        count.setAlpha(.65f);
        words.addView(count);
        head.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView clear = Ui.text(a, "Tümünü temizle", 13);
        clear.setTextColor(RED);
        clear.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), 0, Ui.dp(a, 10));
        head.addView(clear);
        root.addView(head);

        LinearLayout rows = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        SimpleDateFormat date = new SimpleDateFormat("d MMM yyyy HH:mm:ss", new Locale("tr", "TR"));
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            rows.removeAllViews();
            List<File> all = list(a);
            count.setText(all.size() + " " + T.t("kayıt"));
            clear.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);
            if (all.isEmpty()) {
                TextView none = Ui.text(a, "Henüz kayıt yok. Çalıştıkça burada birikir.", 13);
                none.setTextColor(Ui.INK);
                none.setGravity(Gravity.CENTER);
                none.setPadding(0, Ui.dp(a, 40), 0, 0);
                rows.addView(none);
            }
            for (File f : all) {
                LinearLayout row = Ui.row(a);
                row.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
                row.setBackground(Ui.round(a, Ui.BAR, 18));
                ImageView thumb = new ImageView(a);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumb.setBackground(Ui.round(a, Ui.CHIP, 12));
                thumb.setClipToOutline(true);
                thumb.setImageBitmap(BitmapFactory.decodeFile(new File(f, "thumb.jpg").getPath()));
                row.addView(thumb, Ui.dp(a, 54), Ui.dp(a, 54));
                long at;
                try { at = Long.parseLong(f.getName()); } catch (NumberFormatException e) { at = f.lastModified(); }
                TextView when = Ui.text(a, date.format(new Date(at)), 13);
                when.setTextColor(Ui.INK);
                when.setPadding(Ui.dp(a, 12), 0, 0, 0);
                row.addView(when, new LinearLayout.LayoutParams(0, -2, 1));
                String stamp = date.format(new Date(at));
                View bin = badge(a, "trash-can-outline", 38, 0x33D9544D, RED);
                bin.setOnClickListener(v -> ask(a, "trash-can-outline", "Kayıt silinsin mi?", "Silinen kayıt geri getirilemez.",
                        f, stamp, "Sil", true, () -> { delete(f); fill[0].run(); }));
                row.addView(bin);
                row.setOnClickListener(v -> ask(a, "backup-restore", "Bu kayıt yüklensin mi?",
                        "Açık çalışma da listeye kaydedilir, kaybolmaz.", f, stamp, "Yükle", false, () -> {
                            ArrayList<Page> back = Store.loadFrom(f);
                            if (back.isEmpty()) { a.toast("Kayıt açılamadı"); return; }
                            keep(a, a.pages());
                            dialog.dismiss();
                            last = mark(back);
                            a.replacePages(back);
                            a.saveNow();
                        }));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.topMargin = Ui.dp(a, 8);
                rows.addView(row, p);
            }
        };
        clear.setOnClickListener(v -> ask(a, "trash-can-outline", "Tümü silinsin mi?",
                "Bütün otomatik kayıtlar silinecek ve geri getirilemez.", null, null, "Tümünü sil", true,
                () -> { for (File f : list(a)) delete(f); fill[0].run(); }));

        dialog.setContentView(root);
        keep(a, a.pages());
        fill[0].run();
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, Math.round(a.getResources().getDisplayMetrics().heightPixels * .85f));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.4f);
        // a copy made just now is still being written: list again when it is done
        WRITER.execute(() -> new Handler(Looper.getMainLooper()).post(() -> { if (dialog.isShowing()) fill[0].run(); }));
    }
}
