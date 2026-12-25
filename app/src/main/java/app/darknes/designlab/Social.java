package app.darknes.designlab;

import android.app.AlertDialog;

/** Ready layouts: social media canvases and lettering arrangements. */
final class Social {
    private static final String[] NAMES = {"Instagram gönderi (1080×1080)", "Instagram dikey (1080×1350)", "Hikaye / Reels (1080×1920)",
            "YouTube küçük resim (1280×720)", "Facebook kapak (1640×624)", "X / Twitter başlık (1500×500)", "Pinterest (1000×1500)"};
    private static final int[][] SIZES = {{1080, 1080}, {1080, 1350}, {1080, 1920}, {1280, 720}, {1640, 624}, {1500, 500}, {1000, 1500}};
    private static final String[] DESIGNS = {"Duyuru", "İndirim", "Alıntı", "Boş"};

    static void open(MainActivity a) {
        new AlertDialog.Builder(a).setTitle("Sosyal medya şablonu").setItems(NAMES, (d, size) ->
                new AlertDialog.Builder(a).setTitle("Tasarım").setItems(DESIGNS, (e, design) -> make(a, SIZES[size], design)).show()).show();
    }

    private static void make(MainActivity a, int[] size, int design) {
        Page p = new Page();
        p.w = size[0];
        p.h = size[1];
        float w = p.w, h = p.h, m = Math.min(w, h);
        if (design == 0) {
            p.bg = new int[]{0xFF1F4037, 0xFF99F2C8, 2};
            p.layers.add(box(w / 2, h / 2, w * .86f, h * .78f, 0x26FFFFFF, 40));
            p.layers.add(words("YENİ", w / 2, h * .3f, w * .3f, m * .09f, 0xFFFFE066));
            p.layers.add(words("BÜYÜK\nDUYURU", w / 2, h * .5f, w * .72f, h * .3f, 0xFFFFFFFF));
            p.layers.add(words("Detaylar profilde", w / 2, h * .76f, w * .5f, m * .06f, 0xFFFFFFFF));
        } else if (design == 1) {
            p.bg = new int[]{0xFFD31027, 0xFFEA384D, 1};
            p.layers.add(box(w * .5f, h * .5f, m * .82f, m * .82f, 0x22FFFFFF, 1000));
            p.layers.add(words("SEZON SONU", w / 2, h * .24f, w * .55f, m * .08f, 0xFFFFFFFF));
            p.layers.add(words("%50", w / 2, h * .5f, w * .6f, h * .32f, 0xFFFFD000));
            p.layers.add(words("İNDİRİM", w / 2, h * .72f, w * .6f, h * .13f, 0xFFFFFFFF));
        } else if (design == 2) {
            p.bg = new int[]{0xFFF6F1E7};
            p.layers.add(words("“", w * .5f, h * .22f, m * .14f, m * .14f, 0xFFC9A45C));
            Layer quote = words("Güzel şeyler\nzaman alır.", w / 2, h * .5f, w * .76f, h * .26f, 0xFF232A20);
            quote.font = "serif";
            p.layers.add(quote);
            p.layers.add(box(w / 2, h * .7f, w * .14f, Math.max(6, h * .006f), 0xFFC9A45C, 0));
            p.layers.add(words("— adın", w / 2, h * .78f, w * .3f, m * .05f, 0xFF6D6A5E));
        }
        a.addPage(p);
    }

    private static Layer box(float x, float y, float w, float h, int colour, int radius) {
        Layer l = new Layer();
        l.shape = radius >= 1000 ? "circle" : "square";
        l.radius = radius >= 1000 ? 0 : radius;
        l.fill = new int[]{colour};
        l.cx = x;
        l.cy = y;
        l.w = w;
        l.h = h;
        return l;
    }

    /** A text layer as large as fits into the given box. */
    static Layer words(String text, float x, float y, float wide, float tall, int colour) {
        Layer l = new Layer();
        l.shape = "text";
        l.text = text;
        l.fill = new int[]{colour};
        l.cx = x;
        l.cy = y;
        Render.fit(l, 100);
        float k = Math.min(wide / l.w, tall / l.h);
        l.w *= k;
        l.h *= k;
        return l;
    }

    // ---------- lettering ----------

    static final String[] STYLES = {"Neon", "Altın 3D", "Retro", "Gün batımı", "Dış çizgili", "Buz", "Çizgi roman", "Sade"};

    static void style(Layer l, int which) {
        l.stroke = new int[]{0xFF000000};
        l.strokeWidth = 0;
        l.strokeStyle = 0;
        l.strokePos = 0;
        l.shadow = false;
        l.glow = 0;
        l.depth = 0;
        l.bevel = 0;
        l.inner = 0;
        if (which == 0) { l.fill = new int[]{0xFFFFFFFF}; l.glow = 40; l.glowColor = 0xFFFF2EC4; l.glowPower = 4; }
        else if (which == 1) { l.fill = new int[]{0xFFFFF0A8, 0xFFC8921E, 1}; l.depth = 24; l.bevel = 8; }
        else if (which == 2) { l.fill = new int[]{0xFFFFD166}; l.stroke = new int[]{0xFF8A2B0E}; l.strokeWidth = 6; l.depth = 16; }
        else if (which == 3) l.fill = new int[]{0xFFFF5E7E, 0xFFFFD27A, 1};
        else if (which == 4) { l.fill = new int[]{0x00FFFFFF}; l.stroke = new int[]{0xFF1B2118}; l.strokeWidth = 5; l.strokePos = 2; }
        else if (which == 5) { l.fill = new int[]{0xFFFFFFFF, 0xFF8FD3FF, 1}; l.glow = 16; l.glowColor = 0xFFBDE8FF; l.glowPower = 2; }
        else if (which == 6) { l.fill = new int[]{0xFFFFE600}; l.stroke = new int[]{0xFF111111}; l.strokeWidth = 10; l.shadow = true; l.shadowClear = 10; }
        else l.fill = new int[]{0xFF1B2118};
    }

    private static final String[] LAYOUTS = {"Büyük başlık + alt yazı", "Neon tabela", "Davetiye", "Etiket fiyat", "Üç satır poster"};

    static void lettering(MainActivity a) {
        new AlertDialog.Builder(a).setTitle("Hazır yazı düzeni").setItems(LAYOUTS, (d, i) -> {
            Page p = a.current();
            float x = p.w / 2f, y = p.h / 2f, w = p.w, m = Math.min(p.w, p.h);
            java.util.ArrayList<Layer> made = new java.util.ArrayList<>();
            if (i == 0) {
                made.add(words("BAŞLIK", x, y - m * .08f, w * .8f, m * .2f, 0xFF1B2118));
                made.add(words("alt yazını buraya yaz", x, y + m * .1f, w * .6f, m * .06f, 0xFF4C6B3A));
            } else if (i == 1) {
                made.add(box(x, y, w * .82f, m * .42f, 0xFF12121F, 36));
                Layer open = words("AÇIK", x, y, w * .6f, m * .24f, 0xFFFFFFFF);
                style(open, 0);
                made.add(open);
            } else if (i == 2) {
                Layer top = words("Davetlisiniz", x, y - m * .16f, w * .6f, m * .09f, 0xFF7A5C2E);
                top.font = "serif";
                made.add(top);
                Layer names = words("Ayşe & Mehmet", x, y, w * .78f, m * .15f, 0xFF232A20);
                names.font = "cursive";
                made.add(names);
                made.add(words("12 HAZİRAN · 19.00", x, y + m * .16f, w * .55f, m * .05f, 0xFF7A5C2E));
            } else if (i == 3) {
                made.add(box(x, y, m * .46f, m * .46f, 0xFFE53935, 1000));
                made.add(words("SADECE", x, y - m * .11f, m * .26f, m * .06f, 0xFFFFFFFF));
                made.add(words("99₺", x, y + m * .03f, m * .34f, m * .17f, 0xFFFFF176));
            } else {
                String[] lines = {"HAYAL ET", "PLANLA", "BAŞLA"};
                int[] colours = {0xFF1B2118, 0xFFD35400, 0xFF2E7D32};
                for (int k = 0; k < 3; k++) made.add(words(lines[k], x, y + (k - 1) * m * .19f, w * .76f, m * .16f, colours[k]));
            }
            int group = 1;
            for (Layer l : p.layers) group = Math.max(group, l.group + 1);
            if (i == 1 || i == 3) for (Layer l : made) l.group = group;
            a.addLayers(made);
        }).show();
    }
}
