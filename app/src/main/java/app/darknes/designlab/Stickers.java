package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Badges, words, ribbons, bubbles, comic bursts and emojis, all drawn in code. */
final class Stickers {
    // thumbnails are drawn off the UI thread, once per run of the app
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final ConcurrentHashMap<String, Bitmap> THUMBS = new ConcurrentHashMap<>();
    private static final String[] GROUPS = {"Tümü", "Sevimli", "Kutlama", "Yılbaşı", "Doğa", "Yiyecek", "Fırsatlar", "Yazılar", "Kurdeleler", "Konuşma", "Çizgi roman", "Emoji"};
    /** group, kind, text, colour */
    private static final Object[][] ALL = {
            {6, "burst", "İNDİRİM\nSINIRLI SÜRE", 0xFFE8283C}, {6, "burst", "%50\nİNDİRİM", 0xFFF9B000},
            {6, "seal", "%70\nİNDİRİM", 0xFF5B3FE0}, {6, "seal", "YENİ\nGELDİ", 0xFF0FA3A0},
            {6, "seal", "EN ÇOK\nSATAN", 0xFF17223F}, {6, "flame", "SICAK\nFIRSAT", 0xFFFF6A00},
            {6, "tag", "ÜCRETSİZ\nKARGO", 0xFF1E9E55}, {6, "tag", "1 ALANA\n1 BEDAVA", 0xFFD81B60},
            {7, "word", "MERHABA", 0xFFFF5A5F}, {7, "word", "HARİKA!", 0xFF7B2FF7}, {7, "word", "SÜPER", 0xFF00A8E8},
            {7, "word", "TEBRİKLER", 0xFFFF9F1C}, {7, "word", "YENİ", 0xFF2EC4B6}, {7, "word", "BEDAVA", 0xFFE71D36},
            {8, "ribbon", "KAMPANYA", 0xFFC1121F}, {8, "ribbon", "ÖZEL TEKLİF", 0xFF1D4ED8}, {8, "ribbon", "BUGÜNE ÖZEL", 0xFF15803D},
            {8, "ribbon", "PREMIUM", 0xFF9A6B00}, {8, "ribbon", "AÇILIŞ", 0xFF7E22CE},
            {9, "speech", "Selam!", 0xFFFFFFFF}, {9, "speech", "Vay be!", 0xFFFFE066}, {9, "thought", "Hmm...", 0xFFFFFFFF},
            {9, "speech", "Kaçırma!", 0xFFB8F2C2}, {9, "thought", "Acaba?", 0xFFCFE8FF},
            {10, "boom", "BOOM!", 0xFFFFD000}, {10, "boom", "POW!", 0xFFFF4D4D}, {10, "boom", "BAM!", 0xFF4DD2FF},
            {10, "boom", "VAY!", 0xFFB967FF}, {10, "boom", "ZAP!", 0xFF7CF25B},
            {11, "emoji", "😀", 0}, {11, "emoji", "😂", 0}, {11, "emoji", "🥰", 0}, {11, "emoji", "😍", 0}, {11, "emoji", "😎", 0}, {11, "emoji", "🤩", 0}, {11, "emoji", "😘", 0}, {11, "emoji", "🥳", 0}, {11, "emoji", "😇", 0}, {11, "emoji", "🤔", 0}, {11, "emoji", "😴", 0}, {11, "emoji", "😭", 0}, {11, "emoji", "😡", 0}, {11, "emoji", "🤯", 0}, {11, "emoji", "🥺", 0}, {11, "emoji", "👍", 0}, {11, "emoji", "👏", 0}, {11, "emoji", "🙏", 0}, {11, "emoji", "💪", 0}, {11, "emoji", "👌", 0}, {11, "emoji", "✌️", 0}, {11, "emoji", "🤝", 0}, {11, "emoji", "❤️", 0}, {11, "emoji", "🧡", 0}, {11, "emoji", "💚", 0}, {11, "emoji", "💙", 0}, {11, "emoji", "💜", 0}, {11, "emoji", "🖤", 0}, {11, "emoji", "💔", 0}, {11, "emoji", "💕", 0}, {11, "emoji", "🔥", 0}, {11, "emoji", "✨", 0}, {11, "emoji", "⭐", 0}, {11, "emoji", "🌟", 0}, {11, "emoji", "💫", 0}, {11, "emoji", "🎉", 0}, {11, "emoji", "🎊", 0}, {11, "emoji", "🎁", 0}, {11, "emoji", "🎂", 0}, {11, "emoji", "🎈", 0}, {11, "emoji", "🌹", 0}, {11, "emoji", "🌸", 0}, {11, "emoji", "🌻", 0}, {11, "emoji", "🍀", 0}, {11, "emoji", "🌙", 0}, {11, "emoji", "☀️", 0}, {11, "emoji", "🌈", 0}, {11, "emoji", "⚡", 0}, {11, "emoji", "❄️", 0}, {11, "emoji", "🐱", 0}, {11, "emoji", "🐶", 0}, {11, "emoji", "🦋", 0}, {11, "emoji", "🐝", 0}, {11, "emoji", "🍎", 0}, {11, "emoji", "🍓", 0}, {11, "emoji", "🍕", 0}, {11, "emoji", "☕", 0}, {11, "emoji", "🚗", 0}, {11, "emoji", "✈️", 0}, {11, "emoji", "📷", 0}, {11, "emoji", "🎵", 0}, {11, "emoji", "📌", 0}, {11, "emoji", "✅", 0}, {11, "emoji", "❌", 0}, {11, "emoji", "💯", 0}, {11, "emoji", "👑", 0}};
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
        AtomicInteger shown = new AtomicInteger();                  // goes up when the list being filled is no longer on screen
        fill[0] = () -> {
            int turn = shown.incrementAndGet();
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
            for (int i = 0; i < StickerArt.ALL.length; i++) {
                int g = Integer.parseInt(StickerArt.ALL[i][0]);
                if (group[0] == 0 || group[0] == g) items.add(new Object[]{g, "art", String.valueOf(i), 0});
            }
            for (Object[] s : ALL) if (group[0] == 0 || (int) s[0] == group[0]) items.add(s);
            for (Object[] s : items) {
                ImageView i = new ImageView(a);
                String key = s[1] + "/" + s[2] + "/" + s[3];
                Bitmap ready = THUMBS.get(key);
                if (ready != null) i.setImageBitmap(ready);
                else WORKER.execute(() -> {
                    if (turn != shown.get()) return;
                    Bitmap made = draw((String) s[1], (String) s[2], (int) s[3], 200);
                    THUMBS.put(key, made);
                    i.post(() -> i.setImageBitmap(made));
                });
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
        d.setOnDismissListener(x -> shown.incrementAndGet());
        d.setContentView(v);
        d.show();
        Window w = d.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
    }

    static Bitmap draw(String kind, String text, int color, int size) {
        if (kind.equals("art")) return dieCut(art(Integer.parseInt(text), size * 86 / 100), size);
        return dieCut(flat(kind, text, color, size * 86 / 100), size);
    }

    /** One illustration from StickerArt. */
    private static Bitmap art(int index, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(size / 100f, size / 100f);
        String[] steps = StickerArt.ALL[index];
        RectF box = new RectF();
        for (int i = 1; i < steps.length; i++) {
            int cut = steps[i].indexOf('|');
            String[] head = steps[i].substring(0, cut).split(" ");
            Path path = SvgPath.parse(steps[i].substring(cut + 1));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (head[0].equals("F")) {
                path.computeBounds(box, true);
                p.setShader(new LinearGradient(0, box.top, 0, box.bottom, (int) Long.parseLong(head[1], 16),
                        (int) Long.parseLong(head[2], 16), Shader.TileMode.CLAMP));
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor((int) Long.parseLong(head[1], 16));
                p.setStrokeWidth(Float.parseFloat(head[2]));
            }
            c.drawPath(path, p);
        }
        return b;
    }

    /** The white border and soft shadow of a real sticker. */
    private static Bitmap dieCut(Bitmap art, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float edge = size * .033f, at = (size - art.getWidth()) / 2f;
        Bitmap mask = art.extractAlpha();
        Bitmap border = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas bc = new Canvas(border);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(Color.WHITE);
        for (int ring = 1; ring <= 2; ring++)
            for (int k = 0; k < 24; k++) {
                double a = Math.PI * k / 12;
                bc.drawBitmap(mask, at + edge * ring / 2 * (float) Math.cos(a), at + edge * ring / 2 * (float) Math.sin(a), p);
            }
        Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
        soft.setMaskFilter(new BlurMaskFilter(size * .018f, BlurMaskFilter.Blur.NORMAL));
        int[] off = new int[2];
        Bitmap shadow = border.extractAlpha(soft, off);
        p.setColor(0x55000000);
        c.drawBitmap(shadow, off[0], off[1] + size * .015f, p);
        p.setColor(Color.BLACK);
        c.drawBitmap(border, 0, 0, p);
        c.drawBitmap(art, at, at, p);
        return out;
    }

    private static Bitmap flat(String kind, String text, int color, int size) {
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
