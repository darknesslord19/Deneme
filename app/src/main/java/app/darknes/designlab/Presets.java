package app.darknes.designlab;

import java.util.ArrayList;

/** Ready compositions: background, title, subtitle and devices placed on the square canvas. */
final class Presets {
    static final String[] CATEGORIES = {"Tümü", "Play Store", "Sosyal", "Vitrin"};

    static final class Preset {
        final String name, category, device, title, sub;
        final int[] bg;
        final int ink;
        final float[][] place;          // cx, cy, height, angle for each device
        final float titleX, titleY, titleSize;

        Preset(String name, String category, String device, String title, String sub, int from, int to, int ink,
               float titleX, float titleY, float titleSize, float[]... place) {
            this.name = name; this.category = category; this.device = device; this.title = title; this.sub = sub;
            this.bg = from == to ? new int[]{from} : new int[]{from, to, 2};
            this.ink = ink; this.titleX = titleX; this.titleY = titleY; this.titleSize = titleSize; this.place = place;
        }
    }

    private static float[] at(float cx, float cy, float h, float angle) { return new float[]{cx, cy, h, angle}; }

    static ArrayList<Preset> all() {
        ArrayList<Preset> a = new ArrayList<>();
        a.add(new Preset("Play Store Beşli", "Play Store", "Galaxy S", "5 ekran, tek hikâye", "Tüm özellikler bir bakışta", 0xFF12A8E8, 0xFF2563EB, 0xFFFFFFFF, 540, 110, 72,
                at(220, 480, 470, 0), at(540, 480, 470, 0), at(860, 480, 470, 0), at(380, 970, 470, 0), at(700, 970, 470, 0)));
        a.add(new Preset("Play Store Adımlar", "Play Store", "Galaxy S", "Adım adım", "Başlangıçtan sonuca", 0xFFF97316, 0xFFDB2777, 0xFFFFFFFF, 540, 110, 80,
                at(200, 800, 620, 8), at(540, 700, 640, 8), at(880, 600, 640, 8)));
        a.add(new Preset("Play Store Sade", "Play Store", "Galaxy S", "Sade tasarım", "Yalnızca ihtiyacın olan", 0xFFEEF2FF, 0xFFEEF2FF, 0xFF1E1B4B, 540, 110, 76,
                at(540, 720, 900, 0)));
        a.add(new Preset("Play Store Cesur", "Play Store", "Pixel Pro", "Daha çok yap", "Daha az dokun", 0xFFFACC15, 0xFFFACC15, 0xFF111111, 540, 120, 90,
                at(600, 760, 940, 12)));
        a.add(new Preset("Instagram Beşli", "Sosyal", "iPhone X", "Yeni görünüm", "Kaydır ve keşfet", 0xFFFBCFE8, 0xFFF0A7A7, 0xFF3F0D25, 540, 110, 78,
                at(120, 700, 520, 0), at(330, 620, 520, 0), at(540, 560, 520, 0), at(750, 620, 520, 0), at(960, 700, 520, 0)));
        a.add(new Preset("Hikâye Üçlü", "Sosyal", "iPhone X", "Bu hafta", "Üç yeni ekran", 0xFFF6B59B, 0xFFEC8C8C, 0xFF35130A, 540, 110, 80,
                at(250, 700, 600, -8), at(540, 620, 660, 0), at(830, 700, 600, 8)));
        a.add(new Preset("Yenilikler", "Sosyal", "iPhone Pro", "Neler yeni", "Beş taze ekran", 0xFF121A2B, 0xFF121A2B, 0xFFCDEB6B, 330, 110, 76,
                at(170, 520, 520, 12), at(470, 560, 520, 12), at(770, 600, 520, 12), at(320, 1010, 520, 12), at(620, 1050, 520, 12)));
        a.add(new Preset("Lansman", "Sosyal", "Galaxy S", "Yayındayız", "Hikâyenin tamamını oku", 0xFF2F66B8, 0xFF2F66B8, 0xFFFFFFFF, 760, 500, 82,
                at(90, 560, 700, 0), at(300, 640, 700, 0)));
        a.add(new Preset("Uygulama Turu", "Vitrin", "Galaxy S", "Uygulama turu", "İki dakikada gör", 0xFF101D22, 0xFF2E4A57, 0xFFFFFFFF, 290, 480, 68,
                at(640, 600, 600, 7), at(850, 560, 600, 7), at(1050, 640, 600, 7)));
        a.add(new Preset("Dizüstü Vitrin", "Vitrin", "MacBook Pro", "Her ekranda", "Masaüstünde de hazır", 0xFF1E3A8A, 0xFF38BDF8, 0xFFFFFFFF, 540, 150, 80,
                at(540, 660, 620, 0)));
        a.add(new Preset("Tarayıcı Vitrin", "Vitrin", "Safari", "Web sitemiz", "Hemen ziyaret et", 0xFF4C1D95, 0xFFDB2777, 0xFFFFFFFF, 540, 150, 80,
                at(540, 650, 640, 0)));
        a.add(new Preset("Tablet ve Telefon", "Vitrin", "iPad Pro", "Tek uygulama", "Tablet ve telefonda", 0xFF064E3B, 0xFF34D399, 0xFFFFFFFF, 540, 110, 76,
                at(470, 660, 760, -4)));
        return a;
    }
}
