package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.RectF;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Invitations and business cards: a few questions, then an editable design drawn from our own layers. */
final class Cards {
    private Cards() {}

    private static final String[] INVITES = {"Düğün", "Nişan", "Doğum günü", "Sünnet", "Açılış", "Mezuniyet"};
    private static final String[] HEADS = {"Düğünümüze davetlisiniz", "Nişanımıza davetlisiniz", "Doğum günü partisi",
            "Sünnet düğünümüze davetlisiniz", "Açılışımıza davetlisiniz", "Mezuniyet törenimiz"};
    private static final String[] NAMES = {"Ayşe  &  Mehmet", "Elif  &  Can", "Defne 7 yaşında", "Oğlumuz Yusuf", "Darknes Atölye", "Zeynep Yılmaz"};
    private static final String[] LOOKS = {"Zarif altın", "Gece mavisi", "Pastel gül", "Sade beyaz", "Koyu yeşil", "Canlı renkli"};
    private static final String[] CARD_LOOKS = {"Sade", "Koyu", "Yan şerit", "Üst bant", "Köşe daireler", "Altın çizgi"};

    /** paper, ink, accent */
    private static final int[][] TONES = {{0xFFFBF6EC, 0xFF3D3429, 0xFFB8923F}, {0xFF14213D, 0xFFF4F1E8, 0xFFD9B45B},
            {0xFFFCE9EC, 0xFF5B3A45, 0xFFD4778E}, {0xFFFFFFFF, 0xFF222222, 0xFF8A8A8A}, {0xFF17382F, 0xFFF1EFE4, 0xFFC9A75A},
            {0xFFFFF4D6, 0xFF2B2B52, 0xFFFF6B45}};

    static void invitation(MainActivity a) {
        new AlertDialog.Builder(a).setTitle("Davetiye türü").setItems(INVITES, (d, kind) ->
                ask(a, "Davetiye bilgileri", new String[]{"Başlık", "İsimler", "Tarih ve saat", "Yer", "Kısa not"},
                        new String[]{HEADS[kind], NAMES[kind], "12 Haziran 2027 · 19.00", "Gül Bahçesi Davet Salonu\nKadıköy, İstanbul",
                                "Sizi aramızda görmekten mutluluk duyarız."},
                        v -> new AlertDialog.Builder(a).setTitle("Görünüm").setItems(LOOKS, (d2, look) -> a.addPage(invite(v, look))).show())).show();
    }

    static void business(MainActivity a) {
        ask(a, "Kartvizit bilgileri", new String[]{"Ad soyad", "Unvan", "İşyeri", "Telefon", "E-posta", "Web", "Adres"},
                new String[]{"Ad Soyad", "Grafik Tasarımcı", "Darknes Atölye", "0 5xx xxx xx xx", "ad@ornek.com", "www.ornek.com", "Kadıköy, İstanbul"},
                v -> new AlertDialog.Builder(a).setTitle("Görünüm").setItems(CARD_LOOKS, (d, look) -> a.addPage(card(v, look))).show());
    }

    private interface Answer { void got(String[] values); }

    private static void ask(MainActivity a, String title, String[] names, String[] examples, Answer answer) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 6), Ui.dp(a, 20), 0);
        EditText[] fields = new EditText[names.length];
        for (int i = 0; i < names.length; i++) {
            box.addView(Ui.text(a, names[i], 12));
            EditText f = new EditText(a);
            f.setText(examples[i]);
            f.setSelectAllOnFocus(true);
            f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            fields[i] = f;
            box.addView(f);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a).setTitle(title).setView(scroll).setNegativeButton("Vazgeç", null)
                .setPositiveButton("Devam", (d, w) -> {
                    String[] v = new String[fields.length];
                    for (int i = 0; i < v.length; i++) v[i] = fields[i].getText().toString().trim();
                    answer.got(v);
                }).show();
    }

    // ---------- pieces ----------

    private static Layer box(Page p, String shape, int color, float cx, float cy, float w, float h) {
        Layer l = new Layer();
        l.shape = shape;
        l.fill = new int[]{color};
        l.cx = cx;
        l.cy = cy;
        l.w = w;
        l.h = h;
        p.layers.add(l);
        return l;
    }

    /** side: -1 starts at x, 0 is centred on x. Returns the bottom of the words. */
    private static float words(Page p, String s, float size, int color, float x, float y, float room, String font, boolean bold, int side) {
        if (s.isEmpty()) return y;
        Layer l = new Layer();
        l.shape = "text";
        l.text = s;
        l.fill = new int[]{color};
        l.font = font;
        l.bold = bold;
        l.align = side < 0 ? 0 : 1;
        Render.fit(l, size);
        if (l.w > room) {
            float k = room / l.w;
            l.w *= k;
            l.h *= k;
        }
        l.cx = side < 0 ? x + l.w / 2 : x;
        l.cy = y + l.h / 2;
        p.layers.add(l);
        return y + l.h;
    }

    private static Page invite(String[] v, int look) {
        Page p = new Page();
        p.w = 1417;                                        // 12 × 17 cm at 300 dots to the inch
        p.h = 2008;
        p.name = "Davetiye";
        int paper = TONES[look][0], ink = TONES[look][1], accent = TONES[look][2];
        p.bg = new int[]{paper};
        float mid = p.w / 2f;
        if (look == 5) {
            int[] dots = {0xFFFF6B45, 0xFF2EC4B6, 0xFFFFBF00, 0xFF6C5CE7};
            float[][] at = {{120, 140, 260}, {1300, 90, 180}, {1340, 1880, 300}, {90, 1900, 200}, {240, 60, 90}, {1180, 1990, 110}};
            for (int i = 0; i < at.length; i++) box(p, "circle", dots[i % 4], at[i][0], at[i][1], at[i][2], at[i][2]);
        } else {
            box(p, "square", accent, mid, 92, p.w - 184, 4);
            box(p, "square", accent, mid, p.h - 92, p.w - 184, 4);
            box(p, "square", accent, 92, p.h / 2f, 4, p.h - 184);
            box(p, "square", accent, p.w - 92, p.h / 2f, 4, p.h - 184);
            for (float x : new float[]{92, p.w - 92})
                for (float y : new float[]{92, p.h - 92}) box(p, "square", accent, x, y, 34, 34).angle = 45;
        }
        float room = p.w - 300;
        float y = words(p, v[0], 62, ink, mid, 280, room, "serif", false, 0);
        box(p, "square", accent, mid, y + 70, 180, 4);
        box(p, "square", accent, mid, y + 70, 26, 26).angle = 45;
        y = words(p, v[1], 150, accent, mid, y + 180, room, "cursive", true, 0);
        y = words(p, v[4], 46, ink, mid, y + 150, room, "serif", false, 0);
        y = words(p, v[2], 62, ink, mid, Math.max(y + 170, 1340), room, "serif", true, 0);
        words(p, v[3], 48, ink, mid, y + 90, room, "serif", false, 0);
        return p;
    }

    private static Page card(String[] v, int look) {
        Page p = new Page();
        p.w = 1004;                                        // 85 × 55 mm at 300 dots to the inch
        p.h = 650;
        p.name = "Kartvizit";
        String name = v[0], job = v[1], company = v[2];
        int paper = 0xFFFFFFFF, ink = 0xFF202124, accent = 0xFF0F766E;
        float left = 70, top = 78;
        if (look == 1) { paper = 0xFF17191C; ink = 0xFFF5F5F2; accent = 0xFFE3B341; }
        if (look == 5) { paper = 0xFFFBF7EF; ink = 0xFF2E2A24; accent = 0xFFB8923F; }
        p.bg = new int[]{paper};
        if (look == 2) { accent = 0xFF1D4ED8; box(p, "square", accent, 30, p.h / 2f, 60, p.h); left = 120; }
        if (look == 3) { accent = 0xFF7C2D12; box(p, "square", accent, p.w / 2f, 105, p.w, 210); }
        if (look == 4) {
            accent = 0xFF6D28D9;
            box(p, "circle", accent, p.w - 20, 20, 340, 340);
            box(p, "circle", 0x66A78BFA, p.w - 190, 40, 170, 170);
        }
        if (look == 5) {
            box(p, "square", accent, p.w / 2f, 34, p.w - 68, 4);
            box(p, "square", accent, p.w / 2f, p.h - 34, p.w - 68, 4);
        }
        int head = look == 3 ? 0xFFFFFFFF : ink;
        float y = words(p, name, 60, head, left, look == 3 ? 50 : top, 620, "sans-serif", true, -1);
        words(p, job, 30, look == 3 ? 0xFFFFE4D6 : accent, left, y + 18, 620, "sans-serif", false, -1);
        words(p, company, 34, accent, left, look == 3 ? 250 : 260, 700, "sans-serif", true, -1);
        box(p, "square", accent, left + 45, 334, 90, 6);
        float line = 372;
        for (int i = 3; i < 7; i++)
            if (!v[i].isEmpty()) {
                box(p, "circle", accent, left + 7, line + 17, 14, 14);
                words(p, v[i], 29, ink, left + 34, line, p.w - left - 110, "sans-serif", false, -1);
                line += 56;
            }
        return p;
    }
}
