package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;

/** Badges, words, ribbons, bubbles, comic bursts and emojis, all drawn in code. */
final class Stickers {
    private static final String[] GROUPS = {"Tümü", "Fırsatlar", "Yazılar", "Kurdeleler", "Konuşma", "Çizgi roman", "Emoji"};
    /** group, kind, text, colour */
    private static final Object[][] ALL = {
            {1, "burst", "İNDİRİM\nSINIRLI SÜRE", 0xFFE8283C}, {1, "burst", "%50\nİNDİRİM", 0xFFF9B000},
            {1, "seal", "%70\nİNDİRİM", 0xFF5B3FE0}, {1, "seal", "YENİ\nGELDİ", 0xFF0FA3A0},
            {1, "seal", "EN ÇOK\nSATAN", 0xFF17223F}, {1, "flame", "SICAK\nFIRSAT", 0xFFFF6A00},
            {1, "tag", "ÜCRETSİZ\nKARGO", 0xFF1E9E55}, {1, "tag", "1 ALANA\n1 BEDAVA", 0xFFD81B60},
            {2, "word", "MERHABA", 0xFFFF5A5F}, {2, "word", "HARİKA!", 0xFF7B2FF7}, {2, "word", "SÜPER", 0xFF00A8E8},
            {2, "word", "TEBRİKLER", 0xFFFF9F1C}, {2, "word", "YENİ", 0xFF2EC4B6}, {2, "word", "BEDAVA", 0xFFE71D36},
            {3, "ribbon", "KAMPANYA", 0xFFC1121F}, {3, "ribbon", "ÖZEL TEKLİF", 0xFF1D4ED8}, {3, "ribbon", "BUGÜNE ÖZEL", 0xFF15803D},
            {3, "ribbon", "PREMIUM", 0xFF9A6B00}, {3, "ribbon", "AÇILIŞ", 0xFF7E22CE},
            {4, "speech", "Selam!", 0xFFFFFFFF}, {4, "speech", "Vay be!", 0xFFFFE066}, {4, "thought", "Hmm...", 0xFFFFFFFF},
            {4, "speech", "Kaçırma!", 0xFFB8F2C2}, {4, "thought", "Acaba?", 0xFFCFE8FF},
            {5, "boom", "BOOM!", 0xFFFFD000}, {5, "boom", "POW!", 0xFFFF4D4D}, {5, "boom", "BAM!", 0xFF4DD2FF},
            {5, "boom", "VAY!", 0xFFB967FF}, {5, "boom", "ZAP!", 0xFF7CF25B}};
    private static final String EMOJI = "⭐ ❤️ 🔥 🎉 🎄 🦌 🎁 ❄️ 😎 🚀 🌿 📷 😀 😂 😍 🤩 🥳 👍 👏 🙌 💯 ✨ 🌈 ☀️ 🌙 ⚡ 🎵 🎈 🎂 🏆 👑 💎 📌 ✅ ❌ ❓ 🛒 💰 📱 💡";

    static void show(MainActivity a) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        TextView title = Ui.text(a, "Çıkartmalar", 16);
        title.setTextColor(Ui.GREEN);
        v.addView(title);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = Ui.row(a);
        hs.addView(tabs);
        v.addView(hs);
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(4);
        ScrollView sv = new ScrollView(a);
        sv.addView(grid);
        v.addView(sv, -1, Ui.dp(a, 320));
        Runnable[] fill = new Runnable[1];
        int[] group = {0};
        int cell = (a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 28)) / 4 - Ui.dp(a, 6);
        fill[0] = () -> {
            tabs.removeAllViews();
            for (int i = 0; i < GROUPS.length; i++) {
                final int k = i;
                TextView t = Ui.text(a, GROUPS[i], 13);
                t.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
                t.setBackground(group[0] == i ? Ui.round(a, Ui.LIGHT, 16) : Ui.border(a, Ui.BAR, 16));
                t.setOnClickListener(x -> { group[0] = k; fill[0].run(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
                p.setMargins(0, Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8));
                tabs.addView(t, p);
            }
            grid.removeAllViews();
            ArrayList<Object[]> items = new ArrayList<>();
            for (Object[] s : ALL) if (group[0] == 0 || (int) s[0] == group[0]) items.add(s);
            if (group[0] == 0 || group[0] == 6)
                for (String e : EMOJI.split(" ")) items.add(new Object[]{6, "emoji", e, 0});
            for (Object[] s : items) {
                ImageView i = new ImageView(a);
                i.setImageBitmap(draw((String) s[1], (String) s[2], (int) s[3], 200));
                i.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
                i.setBackground(Ui.border(a, Ui.BG, 14));
                i.setOnClickListener(x -> {
                    a.addImage(draw((String) s[1], (String) s[2], (int) s[3], 600), 360);
                    d.dismiss();
                });
                GridLayout.LayoutParams p = new GridLayout.LayoutParams();
                p.width = p.height = cell;
                p.setMargins(Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3));
                grid.addView(i, p);
            }
        };
        fill[0].run();
        d.setContentView(v);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }

    static Bitmap draw(String kind, String text, int color, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float u = size / 200f;
        c.scale(u, u);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        boolean light = Color.red(color) * 3 + Color.green(color) * 6 + Color.blue(color) > 1900;
        int ink = light ? 0xFF1B2118 : Color.WHITE;
        p.setColor(color);
        Path path = new Path();
        float tw = 130, th = 90, cy = 100;
        switch (kind) {
            case "burst": case "boom":
                int n = kind.equals("boom") ? 12 : 20;
                for (int i = 0; i < n * 2; i++) {
                    double a = Math.PI * i / n;
                    float r = i % 2 == 0 ? (kind.equals("boom") && i % 4 == 0 ? 99 : 94) : (kind.equals("boom") ? 62 : 80);
                    float x = 100 + r * (float) Math.cos(a), y = 100 + r * (float) Math.sin(a);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                c.drawPath(path, p);
                if (kind.equals("boom")) stroke(c, path, p, 0xFF1B2118, 5);
                break;
            case "seal":
                for (int i = 0; i < 28; i++) {
                    double a = Math.PI * i / 14;
                    c.drawCircle(100 + 82 * (float) Math.cos(a), 100 + 82 * (float) Math.sin(a), 12, p);
                }
                c.drawCircle(100, 100, 86, p);
                Paint ring = new Paint(p);
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(3);
                ring.setColor(0xAAFFFFFF);
                c.drawCircle(100, 100, 72, ring);
                break;
            case "flame":
                path.moveTo(100, 4);
                path.cubicTo(120, 50, 175, 70, 175, 125);
                path.cubicTo(175, 170, 140, 196, 100, 196);
                path.cubicTo(60, 196, 25, 170, 25, 125);
                path.cubicTo(25, 95, 45, 75, 58, 62);
                path.cubicTo(60, 85, 70, 92, 80, 95);
                path.cubicTo(72, 55, 90, 30, 100, 4);
                p.setShader(new LinearGradient(0, 0, 0, 200, 0xFFFFC300, color, Shader.TileMode.CLAMP));
                c.drawPath(path, p);
                p.setShader(null);
                cy = 135;
                break;
            case "tag":
                c.drawRoundRect(8, 50, 192, 150, 18, 18, p);
                tw = 165;
                th = 76;
                break;
            case "ribbon":
                p.setColor(Render.darker(color, .65f));
                for (int side = -1; side <= 1; side += 2) {
                    Path tail = new Path();
                    tail.moveTo(100 + side * 70, 90);
                    tail.lineTo(100 + side * 100, 90);
                    tail.lineTo(100 + side * 86, 115);
                    tail.lineTo(100 + side * 100, 140);
                    tail.lineTo(100 + side * 70, 140);
                    tail.close();
                    c.drawPath(tail, p);
                }
                p.setColor(color);
                c.drawRect(18, 70, 182, 125, p);
                tw = 150;
                th = 40;
                cy = 97;
                break;
            case "speech":
                path.addRoundRect(10, 30, 190, 140, 40, 40, Path.Direction.CW);
                Path tip = new Path();
                tip.moveTo(55, 130);
                tip.lineTo(42, 182);
                tip.lineTo(100, 135);
                path.op(tip, Path.Op.UNION);
                c.drawPath(path, p);
                stroke(c, path, p, 0xFF1B2118, 5);
                tw = 150;
                cy = 85;
                ink = 0xFF1B2118;
                break;
            case "thought":
                for (float[] o : new float[][]{{60, 85, 45}, {100, 65, 50}, {145, 85, 45}, {120, 105, 45}, {75, 108, 42}})
                    path.op(circle(o[0], o[1], o[2]), Path.Op.UNION);
                path.op(circle(55, 162, 13), Path.Op.UNION);
                path.op(circle(34, 187, 8), Path.Op.UNION);
                c.drawPath(path, p);
                stroke(c, path, p, 0xFF1B2118, 5);
                tw = 130;
                cy = 87;
                ink = 0xFF1B2118;
                break;
            case "emoji":
                p.setTextSize(160);
                c.drawText(text, 100, 155, p);
                return b;
            default:
                tw = 190;
                th = 80;
        }
        String[] lines = text.split("\n");
        p.setTextSize(40);
        float widest = 1;
        for (String s : lines) widest = Math.max(widest, p.measureText(s));
        p.setTextSize(40 * Math.min(tw / widest, th / (lines.length * 44f)));
        float step = p.getTextSize() * 1.08f, y = cy - step * (lines.length - 1) / 2 + p.getTextSize() * .36f;
        if (kind.equals("word")) {                    // fat outlined lettering
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(0xFF1B2118);
            p.setStrokeWidth(14);
            c.drawText(lines[0], 100, y + 4, p);
            p.setColor(Color.WHITE);
            p.setStrokeWidth(8);
            c.drawText(lines[0], 100, y, p);
            p.setStyle(Paint.Style.FILL);
            ink = color;
        }
        if (kind.equals("boom")) ink = 0xFF1B2118;
        p.setColor(ink);
        for (String s : lines) {
            c.drawText(s, 100, y, p);
            y += step;
        }
        return b;
    }

    private static Path circle(float x, float y, float r) {
        Path p = new Path();
        p.addCircle(x, y, r, Path.Direction.CW);
        return p;
    }

    private static void stroke(Canvas c, Path path, Paint base, int color, float width) {
        Paint p = new Paint(base);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawPath(path, p);
    }
}
