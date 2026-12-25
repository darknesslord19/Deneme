package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.widget.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;

/** "My projects": every kept work with a preview. */
final class Library {
    static void open(MainActivity a) {
        Screen s = new Screen(a, "canvases", "Projelerim");
        s.noDone();
        s.fullList();
        ScrollView sv = new ScrollView(a);
        LinearLayout list = s.column();
        list.setPadding(s.dp(12), s.dp(12), s.dp(12), s.dp(12));
        sv.addView(list);
        s.work.addView(sv);
        fill(a, s, list);
        s.show();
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
        return name;
    }

    private static void fill(MainActivity a, Screen s, LinearLayout list) {
        list.removeAllViews();
        button(s, list, "＋  Açık çalışmayı proje olarak kaydet", true, () -> ask(a, "Proje adı", "Proje", name -> {
            keep(a, name);
            fill(a, s, list);
        }));
        button(s, list, "Dosya aç (.design veya .psd)", false, () -> { s.dialog.dismiss(); a.openFile(); });
        button(s, list, "Yeni boş tuval (boyut seç)", false, () -> { s.dialog.dismiss(); a.chooseSize(true); });
        button(s, list, "Tümünü yedekle", false, a::backup);
        button(s, list, "Yedekten geri yükle", false, () -> { s.dialog.dismiss(); a.restoreBackup(); });
        File[] all = root(a).listFiles();
        if (all == null || all.length == 0) {
            list.addView(s.text("Henüz kayıtlı proje yok.", 14));
            return;
        }
        Arrays.sort(all, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        for (File dir : all) {
            LinearLayout row = s.row();
            row.setBackground(s.round(Ui.CHIP, 18));
            row.setPadding(s.dp(8), s.dp(8), s.dp(8), s.dp(8));
            ImageView thumb = new ImageView(a);
            ArrayList<Page> pages = Store.loadFrom(dir);
            if (!pages.isEmpty()) thumb.setImageBitmap(Render.bitmap(pages.get(0), 200));
            row.addView(thumb, s.dp(72), s.dp(72));
            TextView name = s.text("  " + dir.getName() + "\n  " + pages.size() + " tuval", 14);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle(dir.getName())
                    .setItems(new String[]{"Aç", "Kopyala", "Adını değiştir", "Sil"}, (d, i) -> {
                        if (i == 0) {
                            ArrayList<Page> p = Store.loadFrom(dir);
                            if (p.isEmpty()) a.toast("Proje okunamadı");
                            else {
                                s.dialog.dismiss();
                                a.openPages(p);
                            }
                        } else if (i == 1) {
                            Store.saveTo(new File(root(a), free(a, dir.getName() + " kopya")), Store.loadFrom(dir));
                            fill(a, s, list);
                        } else if (i == 2) ask(a, "Yeni ad", dir.getName(), n -> {
                            if (!n.equals(dir.getName())) dir.renameTo(new File(root(a), free(a, n)));
                            fill(a, s, list);
                        });
                        else new AlertDialog.Builder(a).setMessage("\"" + dir.getName() + "\" silinsin mi? Geri alınamaz.")
                                    .setPositiveButton("Sil", (x, y) -> { Design.delete(dir); fill(a, s, list); })
                                    .setNegativeButton("İptal", null).show();
                    }).show());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, s.dp(8), 0, 0);
            list.addView(row, lp);
        }
    }

    private static void button(Screen s, LinearLayout list, String label, boolean main, Runnable run) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, s.dp(3), 0, s.dp(3));
        list.addView(s.button(label, main, run), lp);
    }

    static void ask(MainActivity a, String title, String start, java.util.function.Consumer<String> done) {
        EditText input = new EditText(a);
        input.setText(start);
        input.selectAll();
        new AlertDialog.Builder(a).setTitle(title).setView(Ui.form(input)).setNegativeButton("İptal", null)
                .setPositiveButton("Tamam", (d, i) -> done.accept(input.getText().toString().trim())).show();
    }
}
