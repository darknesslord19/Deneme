package app.darknes.designlab;

import android.graphics.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Yol efektleri: eleven ways of reworking a shape, lettering or cut-out from its own outline. */
final class PathFx {
    private static final String[] NAMES = {"Pürüzlendir", "Burgu", "Dairesel tekrar", "Yolu kaydır", "Izgaraya böl",
            "Noktalı kenar", "Ayna", "Blok gölge", "Şekillerle doldur", "Gölgeleme çizgileri", "Büz ve şişir"};
    private static final String[] WHERE = {"Eşit", "Üstte ince", "Altta ince", "Solda ince", "Sağda ince", "Ortada ince"};
    private static final String[] FILLS = {"Noktalar", "Kareler", "Üçgenler", "Yıldızlar", "Kalpler", "Yapraklar", "Şeklin kendisi"};

    private final Workshop s;
    private final int w, h;
    private final Rect box = new Rect();               // what is drawn in the base
    private final Path edge;                           // its outline, in bitmap pixels
    private final Bitmap spread;                       // its colours carried past the outline
    private int effect = 0, seed = 1;

    // one set of numbers per effect, kept while the screen is open
    private int rough = 10, detail = 80, twist = 60, copies = 8, radius = 60, shift = 15, rows = 4, cols = 4, gap = 8;
    private boolean soften, turnCopies = true, roundCorners, joinHalves;
    private int edgeMode, mark, corners = 1, dot = 8, space = 60, markColour = 0xFF6E6E73;
    private int side, apart, angle = 45, length = 25, blockGap = 0, blockColour = 0xFF6E6E73;
    private int fill, fillWhere, big = 8, small = 2, fillGap = 10, fillColour = 0xFF6E6E73;
    private int lineWhere = 1, lines = 24, thick = 55, lineAngle = 30, lineColour = 0xFF6E6E73;
    private int puff = -55;

    static void open(MainActivity a, Layer l) { new PathFx(a, l).show(); }

    private PathFx(MainActivity a, Layer l) {
        s = new Workshop(a, l, "Yol efektleri");
        w = s.base.getWidth();
        h = s.base.getHeight();
        int[] px = Workshop.pixels(s.base);
        int x0 = w, y0 = h, x1 = 0, y1 = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((px[y * w + x] >>> 24) > 110) {
                    x0 = Math.min(x0, x); x1 = Math.max(x1, x + 1);
                    y0 = Math.min(y0, y); y1 = Math.max(y1, y + 1);
                }
        if (x1 <= x0) { x0 = y0 = 0; x1 = w; y1 = h; }
        box.set(x0, y0, x1, y1);
        edge = new Path(Stroke.trace(s.base));
        Matrix m = new Matrix();
        m.setScale(w, h);
        m.postTranslate(w / 2f, h / 2f);
        edge.transform(m);
        edge.setFillType(Path.FillType.EVEN_ODD);
        spread = blank();
        Canvas c = new Canvas(spread);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (float k = 1.9f; k > 1.01f; k -= .15f) {
            c.save();
            c.scale(k, k, box.exactCenterX(), box.exactCenterY());
            c.drawBitmap(s.base, 0, 0, p);
            c.restore();
        }
        c.drawBitmap(s.base, 0, 0, p);
    }

    private void show() {
        panel();
        run();
        s.show();
    }

    private Bitmap blank() { return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); }

    // ---------- controls ----------

    private void panel() {
        s.controls.removeAllViews();
        s.chips(NAMES, effect, i -> { effect = i; panel(); run(); });
        switch (effect) {
            case 0:
                slider("Boyut %", 0, 40, rough, v -> rough = v);
                slider("Ayrıntı", 8, 240, detail, v -> detail = v);
                s.chips(new String[]{"Sivri", "Yumuşat"}, soften ? 1 : 0, i -> { soften = i == 1; run(); });
                s.chips(new String[]{"Karıştır"}, -1, i -> { seed++; run(); });
                break;
            case 1: slider("Açı", -180, 180, twist, v -> twist = v); break;
            case 2:
                slider("Kopyalar", 2, 24, copies, v -> copies = v);
                slider("Yarıçap %", 0, 150, radius, v -> radius = v);
                s.chips(new String[]{"Kopyaları döndür", "Dik dursun"}, turnCopies ? 0 : 1, i -> { turnCopies = i == 0; run(); });
                break;
            case 3:
                slider("Kaydırma %", -40, 40, shift, v -> shift = v);
                s.chips(new String[]{"Keskin köşeler", "Yuvarlak köşeler"}, roundCorners ? 1 : 0, i -> { roundCorners = i == 1; run(); });
                break;
            case 4:
                slider("Satırlar", 1, 16, rows, v -> rows = v);
                slider("Sütunlar", 1, 16, cols, v -> cols = v);
                slider("Boşluk %", 0, 60, gap, v -> gap = v);
                break;
            case 5:
                s.chips(new String[]{"Kenarlık", "Pul: kes", "Şekille birleştir"}, edgeMode, i -> { edgeMode = i; run(); });
                s.chips(new String[]{"Noktalar", "Kesikler", "Kareler"}, mark, i -> { mark = i; run(); });
                s.chips(new String[]{"Köşelerde", "Köşelerde değil", "Köşeleri yok say"}, corners, i -> { corners = i; run(); });
                slider("Boyut %", 2, 25, dot, v -> dot = v);
                slider("Boşluk %", 0, 200, space, v -> space = v);
                if (edgeMode == 0) s.colours("Renk", markColour, v -> { markColour = v; run(); });
                break;
            case 6:
                s.chips(new String[]{"Sağa", "Sola", "Aşağı", "Yukarı", "Dört yöne"}, side, i -> { side = i; run(); });
                slider("Uzaklık %", -50, 100, apart, v -> apart = v);
                s.chips(new String[]{"Tüm şekil", "Yarımları birleştir"}, joinHalves ? 1 : 0, i -> { joinHalves = i == 1; run(); });
                break;
            case 7:
                slider("Açı", 0, 360, angle, v -> angle = v);
                slider("Uzunluk %", 0, 60, length, v -> length = v);
                slider("Boşluk %", 0, 10, blockGap, v -> blockGap = v);
                s.colours("Renk", blockColour, v -> { blockColour = v; run(); });
                break;
            case 8:
                s.chips(FILLS, fill, i -> { fill = i; run(); });
                s.chips(WHERE, fillWhere, i -> { fillWhere = i; run(); });
                slider("En büyük %", 2, 25, big, v -> big = v);
                slider("En küçük %", 1, 10, small, v -> small = v);
                slider("Boşluk %", 0, 60, fillGap, v -> fillGap = v);
                s.chips(new String[]{"Karıştır"}, -1, i -> { seed++; run(); });
                s.colours("Renk", fillColour, v -> { fillColour = v; run(); });
                break;
            case 9:
                s.chips(WHERE, lineWhere, i -> { lineWhere = i; run(); });
                slider("Çizgiler", 4, 80, lines, v -> lines = v);
                slider("Kalınlık %", 5, 100, thick, v -> thick = v);
                slider("Açı", -90, 90, lineAngle, v -> lineAngle = v);
                s.colours("Renk", lineColour, v -> { lineColour = v; run(); });
                break;
            default:
                slider("Güç %", -100, 100, puff, v -> puff = v);
                s.note("0'ın altında kenarlar içeri girer: kare yıldız olur. 0'ın üstünde dışarı çıkar: çiçek olur.");
        }
    }

    private void slider(String label, int min, int max, int now, java.util.function.IntConsumer set) {
        s.slider(label, min, max, now, v -> { set.accept(v); run(); });
    }

    // ---------- drawing ----------

    private void run() {
        Bitmap out = blank();
        Canvas c = new Canvas(out);
        switch (effect) {
            case 0: rough(c); break;
            case 1: twist(out); break;
            case 2: circle(c); break;
            case 3: offset(c); break;
            case 4: grid(c); break;
            case 5: dotted(c); break;
            case 6: mirror(c); break;
            case 7: block(c); break;
            case 8: shapes(c); break;
            case 9: hatch(c); break;
            default: puff(c);
        }
        s.paint(out);
    }

    private float size() { return Math.min(box.width(), box.height()); }

    /** Fills a new outline with the layer's own colours. */
    private void body(Canvas c, Path p) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(spread, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        c.drawPath(p, paint);
    }

    /** Every closed loop of the outline as evenly spaced points. */
    private List<float[][]> loops(float step, int most) {
        List<float[][]> all = new ArrayList<>();
        PathMeasure m = new PathMeasure(edge, true);
        do {
            float len = m.getLength();
            if (len < 8) continue;
            int n = Math.max(8, Math.min(most, Math.round(len / step)));
            float[][] pts = new float[n][2];
            for (int i = 0; i < n; i++) m.getPosTan(len * i / n, pts[i], null);
            all.add(pts);
        } while (m.nextContour());
        return all;
    }

    /** Where the outline turns sharply. */
    private static List<Integer> cornersOf(float[][] p) {
        int n = p.length, reach = Math.max(2, Math.min(6, n / 16));
        float[] turn = new float[n];
        for (int i = 0; i < n; i++) {
            float[] a = p[(i - reach + n) % n], b = p[i], d = p[(i + reach) % n];
            double t = Math.atan2(d[1] - b[1], d[0] - b[0]) - Math.atan2(b[1] - a[1], b[0] - a[0]);
            turn[i] = (float) Math.abs(Math.atan2(Math.sin(t), Math.cos(t)));
        }
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (turn[i] < .65f) continue;
            boolean top = true;
            for (int k = 1; k <= reach * 2; k++) {
                if (turn[(i - k + n) % n] >= turn[i] || turn[(i + k) % n] > turn[i]) { top = false; break; }
            }
            if (top) found.add(i);
        }
        return found;
    }

    private void rough(Canvas c) {
        Random r = new Random(seed);
        Path out = new Path();
        float total = 0;
        PathMeasure m = new PathMeasure(edge, true);
        do total += m.getLength(); while (m.nextContour());
        float amount = size() * rough / 200f;
        for (float[][] p : loops(Math.max(2, total / detail), 600)) {
            int n = p.length;
            float[][] q = new float[n][2];
            for (int i = 0; i < n; i++) {
                float[] a = p[(i + n - 1) % n], b = p[(i + 1) % n];
                float dx = b[0] - a[0], dy = b[1] - a[1], d = (float) Math.max(.001, Math.hypot(dx, dy));
                float k = (i % 2 == 0 ? 1 : -1) * amount * (.45f + .55f * r.nextFloat());
                q[i][0] = p[i][0] + dy / d * k;
                q[i][1] = p[i][1] - dx / d * k;
            }
            if (!soften) {
                out.moveTo(q[0][0], q[0][1]);
                for (int i = 1; i < n; i++) out.lineTo(q[i][0], q[i][1]);
            } else {
                out.moveTo((q[n - 1][0] + q[0][0]) / 2, (q[n - 1][1] + q[0][1]) / 2);
                for (int i = 0; i < n; i++)
                    out.quadTo(q[i][0], q[i][1], (q[i][0] + q[(i + 1) % n][0]) / 2, (q[i][1] + q[(i + 1) % n][1]) / 2);
            }
            out.close();
        }
        out.setFillType(Path.FillType.EVEN_ODD);
        body(c, out);
    }

    private void twist(Bitmap out) {
        int[] src = Workshop.pixels(s.base), dst = new int[w * h];
        float cx = box.exactCenterX(), cy = box.exactCenterY();
        float far = (float) Math.hypot(box.width(), box.height()) / 2 * 1.05f;
        double whole = Math.toRadians(twist);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float dx = x - cx, dy = y - cy, d = (float) Math.hypot(dx, dy);
                if (d >= far) { dst[y * w + x] = src[y * w + x]; continue; }
                double t = Math.atan2(dy, dx) - whole * (1 - d / far);
                dst[y * w + x] = Workshop.sample(src, w, h, cx + (float) Math.cos(t) * d, cy + (float) Math.sin(t) * d);
            }
        out.setPixels(dst, 0, w, 0, 0, w, h);
    }

    private Bitmap piece() { return Bitmap.createBitmap(s.base, box.left, box.top, box.width(), box.height()); }

    private void circle(Canvas c) {
        Bitmap one = piece();
        float biggest = Math.max(one.getWidth(), one.getHeight());
        float ring = biggest * radius / 100f;
        float extent = ring + (float) Math.hypot(one.getWidth(), one.getHeight()) / 2;
        float k = Math.min(1, Math.min(w, h) / 2f / extent);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < copies; i++) {
            float deg = 360f * i / copies;
            double t = Math.toRadians(deg - 90);
            c.save();
            c.translate(w / 2f + (float) Math.cos(t) * ring * k, h / 2f + (float) Math.sin(t) * ring * k);
            if (turnCopies) c.rotate(deg);
            c.scale(k, k);
            c.drawBitmap(one, -one.getWidth() / 2f, -one.getHeight() / 2f, p);
            c.restore();
        }
    }

    private void offset(Canvas c) {
        float d = size() * shift / 100f;
        Path out = new Path(edge);
        if (Math.abs(d) >= 1) {
            Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(Math.abs(d) * 2);
            pen.setStrokeJoin(roundCorners ? Paint.Join.ROUND : Paint.Join.MITER);
            Path band = new Path();
            pen.getFillPath(edge, band);
            out.op(band, d > 0 ? Path.Op.UNION : Path.Op.DIFFERENCE);
        }
        body(c, out);
    }

    private static Paint eraser() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        return p;
    }

    private void grid(Canvas c) {
        c.drawBitmap(s.base, 0, 0, null);
        Paint p = eraser();
        float cw = box.width() / (float) cols, ch = box.height() / (float) rows, g = Math.min(cw, ch) * gap / 200f;
        if (g <= 0) return;
        for (int i = 1; i < cols; i++) c.drawRect(box.left + i * cw - g, 0, box.left + i * cw + g, h, p);
        for (int i = 1; i < rows; i++) c.drawRect(0, box.top + i * ch - g, w, box.top + i * ch + g, p);
    }

    private void dotted(Canvas c) {
        c.drawBitmap(s.base, 0, 0, null);
        float d = Math.max(3, size() * dot / 100f), step = d * (1 + space / 100f);
        Paint p = edgeMode == 1 ? eraser() : new Paint(Paint.ANTI_ALIAS_FLAG);
        if (edgeMode == 0) p.setColor(markColour);
        if (edgeMode == 2) p.setShader(new BitmapShader(spread, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        for (float[][] pts : loops(2, 3000)) {
            int n = pts.length;
            List<Integer> at = corners == 2 ? new ArrayList<>() : cornersOf(pts);
            boolean closed = at.isEmpty();
            if (closed) at.add(0);
            for (int k = 0; k < at.size(); k++) {
                int from = at.get(k), to = at.get((k + 1) % at.size());
                int run = (to - from + n) % n;
                if (run == 0) run = n;
                float each = 0;
                for (int i = 0; i < run; i++) each += (float) Math.hypot(pts[(from + i + 1) % n][0] - pts[(from + i) % n][0],
                        pts[(from + i + 1) % n][1] - pts[(from + i) % n][1]);
                int count = Math.max(1, Math.round(each / step));
                float lead = !closed && corners == 1 ? .5f : 0;
                for (int i = 0; i < count; i++) {
                    int j = (from + Math.round((i + lead) * run / count)) % n;
                    float[] q = pts[j], before = pts[(j + n - 3) % n], after = pts[(j + 3) % n];
                    c.save();
                    c.translate(q[0], q[1]);
                    c.rotate((float) Math.toDegrees(Math.atan2(after[1] - before[1], after[0] - before[0])));
                    if (mark == 0) c.drawCircle(0, 0, d / 2, p);
                    else if (mark == 1) c.drawRoundRect(-d * .7f, -d * .2f, d * .7f, d * .2f, d * .2f, d * .2f, p);
                    else c.drawRect(-d / 2, -d / 2, d / 2, d / 2, p);
                    c.restore();
                }
            }
        }
    }

    private void mirror(Canvas c) {
        Bitmap one = piece();
        boolean across = side <= 1 || side == 4, down = side >= 2;
        if (joinHalves) {
            int bw = one.getWidth(), bh = one.getHeight();
            if (across) one = Bitmap.createBitmap(one, side == 1 ? bw / 2 : 0, 0, Math.max(1, bw / 2), bh);
            bw = one.getWidth();
            if (down) one = Bitmap.createBitmap(one, 0, side == 3 ? bh / 2 : 0, bw, Math.max(1, bh / 2));
        }
        float pw = one.getWidth(), ph = one.getHeight();
        float gx = pw * apart / 100f, gy = ph * apart / 100f;
        float tw = across ? pw * 2 + gx : pw, th = down ? ph * 2 + gy : ph;
        float k = Math.min(1, Math.min(w / Math.max(1, tw), h / Math.max(1, th)));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        c.translate(w / 2f, h / 2f);
        c.scale(k, k);
        c.translate(-tw / 2, -th / 2);
        for (int i = 0; i < (across ? 2 : 1); i++)
            for (int j = 0; j < (down ? 2 : 1); j++) {
                // the first copy is the original: on the left, or on the right when mirroring leftwards
                boolean flipX = across && (i == 1) != (side == 1), flipY = down && (j == 1) != (side == 3);
                c.save();
                c.translate(i * (pw + gx) + pw / 2, j * (ph + gy) + ph / 2);
                c.scale(flipX ? -1 : 1, flipY ? -1 : 1);
                c.drawBitmap(one, -pw / 2, -ph / 2, p);
                c.restore();
            }
    }

    private void block(Canvas c) {
        double t = Math.toRadians(angle);
        float dx = (float) Math.cos(t), dy = (float) Math.sin(t), far = size() * length / 100f, open = size() * blockGap / 100f;
        Bitmap tint = s.tinted(blockColour);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (float i = far; i > 0; i -= 1) c.drawBitmap(tint, dx * i, dy * i, p);
        if (open >= 1) {
            Paint cut = new Paint(Paint.FILTER_BITMAP_FLAG);
            cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            for (int k = 0; k < 24; k++)
                c.drawBitmap(s.base, (float) Math.cos(k * Math.PI / 12) * open, (float) Math.sin(k * Math.PI / 12) * open, cut);
        }
        c.drawBitmap(s.base, 0, 0, null);
    }

    /** 0..1: how full a mark or line is at this spot. */
    private float weight(int where, float x, float y) {
        float u = Math.max(0, Math.min(1, (x - box.left) / Math.max(1f, box.width())));
        float v = Math.max(0, Math.min(1, (y - box.top) / Math.max(1f, box.height())));
        switch (where) {
            case 1: return v;
            case 2: return 1 - v;
            case 3: return u;
            case 4: return 1 - u;
            case 5: return (float) Math.min(1, Math.hypot(u - .5, v - .5) * 2);
            default: return 1;
        }
    }

    private Path glyph(int kind, float r) {
        float d = r * 2;
        switch (kind) {
            case 1: return Render.path("square", d * .86f, d * .86f, 0);
            case 2: return Render.path("triangle", d * .95f, d * .85f, 0);
            case 3: return Render.path("star", d * 1.1f, d * 1.1f, 0);
            case 4: return Render.path("heart", d, d, 0);
            case 5: {
                Path leaf = new Path();
                leaf.moveTo(-r, 0);
                leaf.quadTo(0, -r * .95f, r, 0);
                leaf.quadTo(0, r * .95f, -r, 0);
                leaf.close();
                return leaf;
            }
            case 6: {
                Path own = new Path(edge);
                Matrix m = new Matrix();
                float k = d / Math.max(box.width(), box.height());
                m.setTranslate(-box.exactCenterX(), -box.exactCenterY());
                m.postScale(k, k);
                own.transform(m);
                return own;
            }
            default: return Render.path("circle", d, d, 0);
        }
    }

    private void shapes(Canvas c) {
        c.drawBitmap(s.base, 0, 0, null);
        int[] src = Workshop.pixels(s.base);
        Random r = new Random(seed * 31L);
        float largest = Math.max(2, size() * big / 200f), least = Math.max(1, Math.min(largest, size() * small / 200f));
        float air = size() * fillGap / 1000f;
        List<float[]> placed = new ArrayList<>();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(fillColour);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        for (float ring = largest; ring >= least * .99f; ring *= .84f) {
            int tries = (int) Math.min(6000, box.width() * box.height() / (ring * ring) * 1.5f);
            for (int i = 0; i < tries && placed.size() < 2500; i++) {
                float x = box.left + r.nextFloat() * box.width(), y = box.top + r.nextFloat() * box.height();
                if ((src[Math.min(h - 1, (int) y) * w + Math.min(w - 1, (int) x)] >>> 24) < 100) continue;
                boolean free = true;
                for (float[] q : placed)
                    if (Math.hypot(q[0] - x, q[1] - y) < q[2] + ring + air) { free = false; break; }
                if (!free) continue;
                placed.add(new float[]{x, y, ring});
                float drawn = ring * weight(fillWhere, x, y);
                if (drawn < least * .35f) continue;
                c.save();
                c.translate(x, y);
                if (fill != 0) c.rotate(r.nextFloat() * (fill == 6 || fill == 4 ? 60 : 360) - (fill == 6 || fill == 4 ? 30 : 0));
                c.drawPath(glyph(fill, drawn), p);
                c.restore();
            }
        }
    }

    private void hatch(Canvas c) {
        c.drawBitmap(s.base, 0, 0, null);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(lineColour);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        float reach = (float) Math.hypot(box.width(), box.height()) / 2, step = reach * 2 / lines;
        double t = Math.toRadians(lineAngle);
        float cos = (float) Math.cos(t), sin = (float) Math.sin(t), cx = box.exactCenterX(), cy = box.exactCenterY();
        Path all = new Path();
        int cutsAlong = 48;
        for (int i = 0; i < lines; i++) {
            float v = -reach + step * (i + .5f);
            float[] half = new float[cutsAlong + 1];
            for (int k = 0; k <= cutsAlong; k++) {
                float u = -reach + 2 * reach * k / cutsAlong;
                half[k] = step * thick / 200f * weight(lineWhere, cx + u * cos - v * sin, cy + u * sin + v * cos);
            }
            for (int k = 0; k <= cutsAlong; k++) {
                float u = -reach + 2 * reach * k / cutsAlong, off = v - half[k];
                float x = cx + u * cos - off * sin, y = cy + u * sin + off * cos;
                if (k == 0) all.moveTo(x, y); else all.lineTo(x, y);
            }
            for (int k = cutsAlong; k >= 0; k--) {
                float u = -reach + 2 * reach * k / cutsAlong, off = v + half[k];
                all.lineTo(cx + u * cos - off * sin, cy + u * sin + off * cos);
            }
            all.close();
        }
        c.drawPath(all, p);
    }

    private void puff(Canvas c) {
        Path out = new Path();
        float cx = box.exactCenterX(), cy = box.exactCenterY(), k = -puff / 100f * .8f;
        for (float[][] p : loops(3, 900)) {
            int n = p.length;
            List<Integer> at = cornersOf(p);
            if (at.size() < 3) {
                at = new ArrayList<>();
                for (int i = 0; i < 4; i++) at.add(n * i / 4 + n / 8);
            }
            boolean first = true;
            for (int e = 0; e < at.size(); e++) {
                int from = at.get(e) % n, run = (at.get((e + 1) % at.size()) - from + n) % n;
                for (int i = 0; i < run; i++) {
                    float[] q = p[(from + i) % n];
                    float bow = (float) Math.sin(Math.PI * i / run) * k;
                    float x = q[0] + (cx - q[0]) * bow, y = q[1] + (cy - q[1]) * bow;
                    if (first) out.moveTo(x, y); else out.lineTo(x, y);
                    first = false;
                }
            }
            out.close();
        }
        out.setFillType(Path.FillType.EVEN_ODD);
        body(c, out);
    }
}
