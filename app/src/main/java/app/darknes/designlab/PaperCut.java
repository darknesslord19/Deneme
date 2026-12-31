package app.darknes.designlab;

import android.graphics.*;
import java.util.Random;

/** Kâğıt kesme: the shape as a stack of coloured sheets, carved into the page or raised from it. */
final class PaperCut {
    private static final String[] PALETTES = {"Gün batımı", "Deniz", "Orman", "Gül", "Kehribar", "Kâğıt", "Toprak", "Mor"};
    private static final int[][] COLOURS = {
            {0xFFF9B56E, 0xFFE4517F, 0xFF64208C, 0xFF220A4A}, {0xFFD6F6F4, 0xFF4FC3D9, 0xFF2169A8, 0xFF0B2350},
            {0xFFE9F7C4, 0xFF85CF6A, 0xFF2E8556, 0xFF0C3B2C}, {0xFFFFE3EE, 0xFFF58FB7, 0xFFC0357B, 0xFF5A0F45},
            {0xFFFFF2C2, 0xFFF0BB4E, 0xFFD2642F, 0xFF651F14}, {0xFFFFFFFF, 0xFFE3E0DA, 0xFFBDB8AF, 0xFF89847C},
            {0xFFF2D3AC, 0xFFC18F65, 0xFF855238, 0xFF3F2218}, {0xFFE8DCFF, 0xFFA584EC, 0xFF5B35B8, 0xFF200E58}};

    static void open(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Kâğıt kesme");
        int w = s.base.getWidth(), h = s.base.getHeight();
        Path edge = new Path(Stroke.trace(s.base));
        Matrix m = new Matrix();
        m.setScale(w, h);
        m.postTranslate(w / 2f, h / 2f);
        edge.transform(m);
        edge.setFillType(Path.FillType.EVEN_ODD);
        RectF box = new RectF();
        edge.computeBounds(box, true);

        int[] palette = {0}, seed = {1};
        boolean[] raised = {false}, waves = {false}, page = {false};
        // sheets, wavy edge, wave length, spread, shadow, light, light to dark, grain
        int[] v = {5, 45, 40, 80, 55, 45, 35, 60};

        Runnable run = () -> {
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            int sheets = v[0];
            float small = Math.min(box.width(), box.height());
            double light = Math.toRadians(v[5]);
            float far = small * v[4] / 100f * .07f, dx = (float) Math.cos(light) * far, dy = (float) Math.sin(light) * far;
            float blur = Math.max(1, far * 1.3f);
            int shade = 0xB0000000;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint cast = new Paint(Paint.ANTI_ALIAS_FLAG);
            cast.setColor(0xFF000000);
            cast.setShadowLayer(blur, dx, dy, shade);
            if (page[0]) {
                RectF sheet = new RectF(box);
                sheet.inset(-small * .12f, -small * .12f);
                p.setColor(colour(palette[0], 0, sheets, v[6]));
                c.drawRect(sheet, p);
            }
            if (raised[0] && !page[0]) {
                p.setShadowLayer(blur, dx, dy, shade);
            }
            for (int i = 0; i < sheets; i++) {
                int tone = raised[0] ? sheets - 1 - i : i;
                p.setColor(colour(palette[0], tone, sheets, v[6]));
                float k = 1 - (i / (float) sheets) * v[3] / 100f;
                Path sheet = waves[0] ? band(box, i, sheets, v, seed[0]) : ring(edge, box, k, i == 0 ? 0 : v[1], v[2], seed[0] * 17 + i);
                c.save();
                if (waves[0]) c.clipPath(edge);
                if (raised[0]) {
                    p.setShadowLayer(blur, dx, dy, shade);
                    c.drawPath(sheet, p);
                } else {
                    c.clipPath(sheet);
                    c.drawPath(sheet, p);
                    // the sheet above throws its shadow onto this one, from the rim of the hole
                    Path around = new Path();
                    around.addRect(box.left - small, box.top - small, box.right + small, box.bottom + small, Path.Direction.CW);
                    around.op(sheet, Path.Op.DIFFERENCE);
                    c.drawPath(around, cast);
                }
                c.restore();
            }
            Random r = new Random(5);
            Paint grain = new Paint();
            grain.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
            int dots = w * h / 14;
            for (int i = 0; i < dots && v[7] > 0; i++) {
                grain.setColor(r.nextBoolean() ? 0xFFFFFF : 0x000000);
                grain.setAlpha(v[7] * 55 / 100);
                float x = r.nextInt(w), y = r.nextInt(h);
                c.drawRect(x, y, x + 1.5f, y + 1.5f, grain);
            }
            s.paint(out);
        };
        s.chips(new String[]{"İçe oyulmuş", "Kabartma"}, 0, i -> { raised[0] = i == 1; run.run(); });
        s.chips(new String[]{"Şekli izle", "Dalgalar"}, 0, i -> { waves[0] = i == 1; run.run(); });
        s.chips(PALETTES, 0, i -> { palette[0] = i; run.run(); });
        s.slider("Katmanlar", 2, 9, v[0], x -> { v[0] = x; run.run(); });
        s.slider("Dalgalı kenarlar %", 0, 100, v[1], x -> { v[1] = x; run.run(); });
        s.slider("Dalga boyu %", 10, 100, v[2], x -> { v[2] = x; run.run(); });
        s.slider("Yayılma %", 20, 95, v[3], x -> { v[3] = x; run.run(); });
        s.slider("Gölge derinliği %", 0, 100, v[4], x -> { v[4] = x; run.run(); });
        s.slider("Işık yönü", 0, 360, v[5], x -> { v[5] = x; run.run(); });
        s.slider("Açıktan koyuya %", 0, 100, v[6], x -> { v[6] = x; run.run(); });
        s.slider("Kâğıt dokusu %", 0, 100, v[7], x -> { v[7] = x; run.run(); });
        s.chips(new String[]{"Yalnız şekil", "Çevresinde sayfa"}, 0, i -> { page[0] = i == 1; run.run(); });
        s.chips(new String[]{"Karıştır"}, -1, i -> { seed[0]++; run.run(); });
        run.run();
        s.show();
    }

    /** The palette's colour for one sheet; the last slider pulls the far end darker. */
    private static int colour(int palette, int sheet, int sheets, int darken) {
        int[] c = COLOURS[palette];
        float t = sheets < 2 ? 0 : sheet / (float) (sheets - 1), at = t * (c.length - 1);
        int i = Math.min(c.length - 2, (int) at);
        int base = Workshop.mix(c[i], c[i + 1], at - i);
        return Workshop.mix(base, 0xFF000000, t * darken / 200f);
    }

    /** The outline drawn smaller, its edge gently waving. */
    private static Path ring(Path edge, RectF box, float k, int wavy, int length, int seed) {
        Path out = new Path();
        float small = Math.min(box.width(), box.height()), amount = small * wavy / 100f * .045f;
        float wave = Math.max(12, small * length / 100f);
        Random r = new Random(seed);
        double phase = r.nextFloat() * 6.28, phase2 = r.nextFloat() * 6.28;
        PathMeasure m = new PathMeasure(edge, true);
        float[] pos = new float[2], tan = new float[2];
        do {
            float len = m.getLength();
            if (len < 8) continue;
            int n = Math.max(24, Math.min(360, Math.round(len / 4)));
            int turns = Math.max(1, Math.round(len / wave));
            for (int i = 0; i < n; i++) {
                m.getPosTan(len * i / n, pos, tan);
                double t = 6.2831853 * i / n;
                float push = amount * (float) (Math.sin(t * turns + phase) * .7 + Math.sin(t * (turns * 2 + 1) + phase2) * .3);
                float x = box.centerX() + (pos[0] - box.centerX()) * k + tan[1] * push;
                float y = box.centerY() + (pos[1] - box.centerY()) * k - tan[0] * push;
                if (i == 0) out.moveTo(x, y); else out.lineTo(x, y);
            }
            out.close();
        } while (m.nextContour());
        out.setFillType(Path.FillType.EVEN_ODD);
        return out;
    }

    /** Everything below the i-th wavy line across the shape. */
    private static Path band(RectF box, int i, int sheets, int[] v, int seed) {
        Path out = new Path();
        float top = i == 0 ? box.top - 4 : box.top + box.height() * i / sheets;
        float amount = i == 0 ? 0 : box.height() * v[1] / 100f * .09f, wave = Math.max(12, box.width() * v[2] / 100f);
        double phase = new Random(seed * 13L + i).nextFloat() * 6.28;
        out.moveTo(box.left - 4, top + (float) Math.sin(phase) * amount);
        for (float x = box.left; x <= box.right + 4; x += 4)
            out.lineTo(x, top + (float) Math.sin((x - box.left) / wave * 6.28 + phase) * amount);
        out.lineTo(box.right + 4, box.bottom + 4);
        out.lineTo(box.left - 4, box.bottom + 4);
        out.close();
        return out;
    }
}
