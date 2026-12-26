package app.darknes.designlab;

import android.app.AlertDialog;

/** A short tour, shown once. */
final class Intro {
    private Intro() {}

    private static final String[][] CARDS = {
            {"DesignLab'e hoş geldin", "Sol üstteki + ile yazı, şekil, resim, belge, davetiye ve kartvizit eklersin."},
            {"Katmanlar", "Bir katmana dokun: alttaki şeritte o katmanın araçları çıkar. Sürükleyerek taşı, köşelerden boyutlandır."},
            {"Araç bul", "Şeritteki Ara düğmesiyle her aracı adıyla bulursun. Bir araca basılı tutarak favorilerine ekle."},
            {"Kaydet", "İndirme simgesiyle PNG, JPG, PDF, PSD ve proje olarak kaydedersin."}};

    static void showOnce(MainActivity a) {
        if (a.getSharedPreferences("intro", 0).getBoolean("seen", false)) return;
        show(a, 0);
    }

    private static void show(MainActivity a, int i) {
        boolean last = i == CARDS.length - 1;
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(CARDS[i][0]).setMessage(CARDS[i][1]).setCancelable(false)
                .setPositiveButton(last ? "Başla" : "İleri", (d, w) -> {
                    if (last) done(a);
                    else show(a, i + 1);
                });
        if (!last) b.setNegativeButton("Atla", (d, w) -> done(a));
        b.show();
    }

    private static void done(MainActivity a) { a.getSharedPreferences("intro", 0).edit().putBoolean("seen", true).apply(); }
}
