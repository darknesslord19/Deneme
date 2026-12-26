package app.darknes.designlab;

import android.graphics.*;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A canvas on paper: real size, several to a sheet, bleed and cut marks. */
final class PrintScreen {
    private PrintScreen() {}

    private static final String[] BASE = {"Kartvizit 85×55", "A6", "A5", "Davetiye 120×170", "A4", "A3"};
    private static final float[][] BASE_MM = {{85, 55}, {105, 148}, {148, 210}, {120, 170}, {210, 297}, {297, 420}};
    private static String[] SIZES = BASE;
    private static float[][] MM = BASE_MM;

    static void open(MainActivity a, Page page) {
        Screen s = new Screen(a, "export", "Yazdır");
        SIZES = BASE.clone();
        MM = BASE_MM.clone();
        java.util.regex.Matcher made = java.util.regex.Pattern.compile("(.*) · (\\d+)×(\\d+) mm").matcher(page.name);
        boolean own = made.matches();
        if (own) {                                       // the canvas was made on a chosen paper: offer it first
            SIZES = java.util.Arrays.copyOf(BASE, BASE.length + 1);
            MM = java.util.Arrays.copyOf(BASE_MM, BASE_MM.length + 1);
            SIZES[BASE.length] = made.group(1);
            MM[BASE.length] = new float[]{Integer.parseInt(made.group(2)), Integer.parseInt(made.group(3))};
        }
        s.noDone();
        Bitmap flat = Export.picture(page, 2400, false);
        boolean wide = page.w > page.h;
        int start = 4;                                     // the paper whose shape is closest, card sized canvases first
        if (Math.abs(Math.max(page.w, page.h) / (float) Math.min(page.w, page.h) - 85 / 55f) < .05f) start = 0;
        else if (Math.abs(Math.max(page.w, page.h) / (float) Math.min(page.w, page.h) - 170 / 120f) < .02f) start = 3;
        if (own) start = BASE.length;
        int[] size = {start}, sheet = {start == 0 || start == 3 ? 1 : 0}, bleed = {0}, marks = {1};

        View preview = new View(a) {
            @Override protected void onDraw(Canvas c) {
                int[] paper = paper(wide, size[0], sheet[0]);
                float k = Math.min(getWidth() / (float) paper[0], getHeight() / (float) paper[1]) * .92f;
                c.translate((getWidth() - paper[0] * k) / 2, (getHeight() - paper[1] * k) / 2);
                c.scale(k, k);
                Paint p = new Paint();
                p.setColor(Color.WHITE);
                p.setShadowLayer(10, 0, 3, 0x55000000);
                c.drawRect(0, 0, paper[0], paper[1], p);
                lay(c, flat, wide, size[0], sheet[0], bleed[0], marks[0] == 1);
            }
        };
        preview.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        s.work.addView(preview);
        Runnable redraw = preview::invalidate;
        s.into.addView(s.text("Basılacak gerçek boyut", 13));
        s.chips(SIZES, i -> { size[0] = i; redraw.run(); a.toast(SIZES[i]); });
        s.into.addView(s.text("Sayfa düzeni", 13));
        s.chips(new String[]{"Tek parça", "A4'e yan yana diz"}, i -> {
            sheet[0] = i;
            if (i == 1 && count(wide, size[0]) < 2) a.toast("Bu boyut A4'e en fazla bir kez sığar");
            redraw.run();
        });
        s.chips(new String[]{"Taşma payı yok", "Taşma payı 3 mm"}, i -> { bleed[0] = i == 0 ? 0 : 3; redraw.run(); });
        s.chips(new String[]{"Kesim çizgisi yok", "Kesim çizgili"}, i -> { marks[0] = i; redraw.run(); });
        s.chips(new String[]{"🖨  Yazıcıya gönder", "PDF kaydet"}, i -> {
            int[] paper = paper(wide, size[0], sheet[0]);
            List<Consumer<Canvas>> pages = new ArrayList<>();
            pages.add(c -> lay(c, flat, wide, size[0], sheet[0], bleed[0], marks[0] == 1));
            if (i == 0) Print.send(a, "DesignLab", pages, paper[0], paper[1]);
            else Print.save(a, "DesignLab", pages, paper[0], paper[1]);
        });
        s.show();
    }

    /** The trimmed piece in millimetres, turned the way the canvas is. */
    private static float[] piece(boolean wide, int size) {
        float a = MM[size][0], b = MM[size][1];
        float big = Math.max(a, b), small = Math.min(a, b);
        return wide ? new float[]{big, small} : new float[]{small, big};
    }

    private static int[] grid(boolean wide, int size) {
        float[] p = piece(wide, size);
        return new int[]{Math.max(1, (int) ((210 - 10) / (p[0] + 4))), Math.max(1, (int) ((297 - 10) / (p[1] + 4)))};
    }

    private static int count(boolean wide, int size) {
        int[] g = grid(wide, size);
        return g[0] * g[1];
    }

    /** Sheet size in points. */
    private static int[] paper(boolean wide, int size, int sheet) {
        if (sheet == 1) return new int[]{595, 842};
        float[] p = piece(wide, size);
        return new int[]{Math.round(Print.mm(p[0] + 12)), Math.round(Print.mm(p[1] + 12))};
    }

    private static void lay(Canvas c, Bitmap flat, boolean wide, int size, int sheet, int bleed, boolean marks) {
        int[] paper = paper(wide, size, sheet);
        float[] p = piece(wide, size);
        int[] g = sheet == 1 ? grid(wide, size) : new int[]{1, 1};
        float gap = Print.mm(marks ? 4 : 1), w = Print.mm(p[0]), h = Print.mm(p[1]), out = Print.mm(bleed);
        float left = (paper[0] - g[0] * w - (g[0] - 1) * gap) / 2, top = (paper[1] - g[1] * h - (g[1] - 1) * gap) / 2;
        Paint ink = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        for (int j = 0; j < g[1]; j++)
            for (int i = 0; i < g[0]; i++) {
                RectF trim = new RectF(left + i * (w + gap), top + j * (h + gap), left + i * (w + gap) + w, top + j * (h + gap) + h);
                RectF paint = new RectF(trim.left - out, trim.top - out, trim.right + out, trim.bottom + out);
                c.save();
                c.clipRect(sheet == 1 && bleed > 0 ? new RectF(trim.left - gap / 2, trim.top - gap / 2, trim.right + gap / 2, trim.bottom + gap / 2) : paint);
                // the picture covers the whole box without being stretched
                float k = Math.max(paint.width() / flat.getWidth(), paint.height() / flat.getHeight());
                float dw = flat.getWidth() * k, dh = flat.getHeight() * k;
                c.drawBitmap(flat, null, new RectF(paint.centerX() - dw / 2, paint.centerY() - dh / 2, paint.centerX() + dw / 2, paint.centerY() + dh / 2), ink);
                c.restore();
            }
        if (!marks) return;
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(Color.BLACK);
        line.setStrokeWidth(.35f);
        float far = Print.mm(5), near = out + Print.mm(1);
        for (int i = 0; i < g[0]; i++)
            for (float x : new float[]{left + i * (w + gap), left + i * (w + gap) + w}) {
                c.drawLine(x, top - near - far, x, top - near, line);
                float bottom = top + g[1] * h + (g[1] - 1) * gap;
                c.drawLine(x, bottom + near, x, bottom + near + far, line);
            }
        for (int j = 0; j < g[1]; j++)
            for (float y : new float[]{top + j * (h + gap), top + j * (h + gap) + h}) {
                c.drawLine(left - near - far, y, left - near, y, line);
                float right = left + g[0] * w + (g[0] - 1) * gap;
                c.drawLine(right + near, y, right + near + far, y, line);
            }
    }
}
