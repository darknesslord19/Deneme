package app.darknes.designlab;

import android.graphics.*;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Outline styles for shapes, text and pictures. The line follows the layer's own edge. */
final class Stroke {
    static final String[] STYLES = {"Düz", "Gradyan", "Şeritli", "Noktalar", "Kesik", "Noktalı", "Pürüzlü",
            "Çift", "Yumuşak", "Neon", "Çift ton", "Üçlü", "Kalın + ince", "İnce + kalın", "Oluk", "Sırt", "Eğim",
            "Krom", "Altın", "Gökkuşağı"};     // new ones go at the end: projects keep the number
    static final String[] PLACES = {"Dış", "İç", "Orta"};
    static final String[] MARKS = {"Daire", "Kare", "Elmas", "Yıldız", "Kalp", "Çiçek"};

    private static final WeakHashMap<Bitmap, Path> CONTOURS = new WeakHashMap<>();

    static void draw(Canvas c, Layer l, Path edge, int alpha) {
        float w = l.strokeWidth;
        if (w <= 0) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(l.strokeSharp ? Paint.Join.MITER : Paint.Join.ROUND);
        p.setStrokeCap(l.strokeSharp ? Paint.Cap.BUTT : Paint.Cap.ROUND);
        alpha = alpha * l.strokeAlpha / 100;
        int[] colors = l.stroke;
        if (l.strokeStyle == 1 && colors.length < 2) colors = new int[]{colors[0], 0xFFFFFFFF, 2};
        Render.paintColors(p, colors, l.w + w * 2, l.h + w * 2);
        p.setAlpha(alpha);
        float half = l.strokePos == 2 ? w / 2 : w;          // inside and outside clip half of a double line
        p.setStrokeWidth(half * (l.strokePos == 2 ? 2 : 2));
        if (l.strokeBlur > 0) p.setMaskFilter(new BlurMaskFilter(Math.max(.5f, l.strokeBlur * .5f),
                l.strokeBlurKind == 1 ? BlurMaskFilter.Blur.INNER : l.strokeBlurKind == 2 ? BlurMaskFilter.Blur.OUTER : BlurMaskFilter.Blur.NORMAL));
        boolean marks = l.strokeStyle == 3 || l.strokeStyle == 5;
        if (marks) {
            marks(c, l, edge, p);
            return;
        }
        if (l.strokeStyle >= 7) {
            rich(c, l, edge, p, alpha);
            return;
        }
        c.save();
        if (l.strokePos == 0) c.clipOutPath(edge);
        else if (l.strokePos == 1) c.clipPath(edge);
        if (l.strokeStyle == 4 && l.strokeCorners == 2) p.setPathEffect(new DashPathEffect(new float[]{w * 2.2f, w * 2}, 0));
        else if (l.strokeStyle == 6) p.setPathEffect(new DiscretePathEffect(Math.max(3, w / 2), w * .45f));
        if (l.strokeStyle == 6) p.setStrokeCap(Paint.Cap.BUTT);
        if (l.strokeStyle == 2) {                            // diagonal stripes in the two colours
            int n = 32;
            Bitmap tile = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            int second = l.stroke.length > 1 ? l.stroke[1] : 0xFFFFFFFF;
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++) tile.setPixel(x, y, (x + y) % n < n / 2 ? l.stroke[0] : second);
            p.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }
        if (l.strokeStyle == 4 && l.strokeCorners != 2) {
            p.setStrokeCap(Paint.Cap.BUTT);
            dashes(c, edge, p, w * 4.2f, w * 2.2f, l.strokeCorners == 0);
        } else c.drawPath(edge, p);
        c.restore();
    }

    /** Dashes fitted to each side, so that one sits on every corner or keeps clear of all of them. */
    private static void dashes(Canvas c, Path edge, Paint p, float period, float dash, boolean onCorners) {
        PathMeasure m = new PathMeasure(edge, true);
        do {
            float len = m.getLength();
            if (len < 1) continue;
            java.util.List<Float> corners = corners(m, len);
            if (corners.isEmpty()) corners.add(0f);
            for (int k = 0; k < corners.size(); k++) {
                float from = corners.get(k), to = corners.get((k + 1) % corners.size());
                float side = to - from;
                if (side <= 0) side += len;
                int n = Math.max(1, Math.round(side / period));
                float each = side / n, half = Math.min(dash, each * .7f) / 2;
                for (int i = 0; i < n; i++) {
                    float mid = from + (onCorners ? i : i + .5f) * each;
                    Path piece = new Path();
                    float a = ((mid - half) % len + len) % len, b = a + half * 2;
                    m.getSegment(a, Math.min(b, len), piece, true);
                    if (b > len) m.getSegment(0, b - len, piece, false);
                    c.drawPath(piece, p);
                }
            }
        } while (m.nextContour());
    }

    /** How far along the contour each sharp turn is. */
    private static java.util.List<Float> corners(PathMeasure m, float len) {
        java.util.List<Float> found = new java.util.ArrayList<>();
        float[] pos = new float[2], before = new float[2], after = new float[2];
        float step = Math.max(1, len / 720), last = -100;
        for (float d = 0; d < len; d += step) {
            m.getPosTan((d - 2 + len) % len, pos, before);
            m.getPosTan((d + 2) % len, pos, after);
            if (before[0] * after[0] + before[1] * after[1] > .82f) continue;
            if (d - last > 6 && (found.isEmpty() || len - d + found.get(0) > 6)) found.add(d);
            last = d;
        }
        return found;
    }

    /**
     * The styles made of several lines. They are painted as ever narrower strokes over each other on a sheet
     * of their own, so that a gap can be cut out again and the whole line fades as one.
     */
    private static void rich(Canvas c, Layer l, Path edge, Paint p, int alpha) {
        float w = l.strokeWidth, deep = l.strokePos == 2 ? w / 2 : w;
        int one = l.stroke[0] | 0xFF000000;
        int two = l.stroke.length > 1 ? l.stroke[1] | 0xFF000000 : mix(one, lum(one) > .55f ? 0xFF000000 : 0xFFFFFFFF, .55f);
        int dark = mix(one, 0xFF000000, .5f), light = mix(one, 0xFFFFFFFF, .55f);
        RectF box = new RectF();
        edge.computeBounds(box, true);
        box.inset(-w * 4 - 8, -w * 4 - 8);
        c.saveLayerAlpha(box, alpha);
        if (l.strokePos == 0) c.clipOutPath(edge);
        else if (l.strokePos == 1) c.clipPath(edge);
        p.setShader(null);
        p.setColor(one);
        switch (l.strokeStyle) {
            case 7: bands(c, edge, p, deep, new float[]{1, .66f, .34f}, new int[]{one, 0, one}); break;
            case 8:
                p.setMaskFilter(new BlurMaskFilter(Math.max(1, deep * .45f), BlurMaskFilter.Blur.NORMAL));
                p.setStrokeWidth(deep * 1.6f);
                c.drawPath(edge, p);
                break;
            case 9: {
                int tube = lum(one) < .15f ? 0xFF00E5FF : one;
                p.setColor(tube);
                p.setMaskFilter(new BlurMaskFilter(Math.max(1, deep * .8f), BlurMaskFilter.Blur.NORMAL));
                p.setStrokeWidth(deep * 2);
                c.drawPath(edge, p);
                c.drawPath(edge, p);
                p.setMaskFilter(null);
                p.setColor(mix(tube, 0xFFFFFFFF, .7f));
                p.setStrokeWidth(deep * .7f);
                c.drawPath(edge, p);
                break;
            }
            case 10: bands(c, edge, p, deep, new float[]{1, .5f}, new int[]{two, one}); break;
            case 11: bands(c, edge, p, deep, new float[]{1, .8f, .6f, .4f, .2f}, new int[]{one, 0, one, 0, one}); break;
            case 12: bands(c, edge, p, deep, new float[]{1, .8f, .6f}, new int[]{one, 0, one}); break;
            case 13: bands(c, edge, p, deep, new float[]{1, .4f, .2f}, new int[]{one, 0, one}); break;
            case 14: bands(c, edge, p, deep, new float[]{1, .66f, .34f}, new int[]{light, dark, light}); break;
            case 15: bands(c, edge, p, deep, new float[]{1, .66f, .34f}, new int[]{dark, light, dark}); break;
            case 16: {
                float[] at = new float[10];
                int[] col = new int[10];
                for (int i = 0; i < 10; i++) {
                    at[i] = 1 - i / 10f;
                    col[i] = mix(dark, light, i / 9f);
                }
                bands(c, edge, p, deep, at, col);
                break;
            }
            default: {
                RectF r = new RectF();
                edge.computeBounds(r, true);
                if (l.strokeStyle == 19) p.setShader(new SweepGradient(r.centerX(), r.centerY(),
                        new int[]{0xFFFF004D, 0xFFFF9A00, 0xFFF5F500, 0xFF18E05A, 0xFF00D5FF, 0xFF3D4BFF, 0xFFC820FF, 0xFFFF004D}, null));
                else p.setShader(new LinearGradient(r.left - w, r.top - w, r.right + w, r.bottom + w,
                        l.strokeStyle == 17 ? new int[]{0xFF5B6470, 0xFFF4F7FA, 0xFF8A939F, 0xFFFFFFFF, 0xFF4A525D, 0xFFD5DCE4, 0xFF6C7581}
                                : new int[]{0xFF8A6014, 0xFFFFE9A6, 0xFFC9961F, 0xFFFFF4C8, 0xFFA87818, 0xFFF3CF62, 0xFF7C5410},
                        null, Shader.TileMode.CLAMP));
                p.setStrokeWidth(deep * 2);
                c.drawPath(edge, p);
            }
        }
        c.restore();
    }

    /** Strokes from the widest inwards; colour 0 cuts a gap. */
    private static void bands(Canvas c, Path edge, Paint p, float deep, float[] share, int[] colour) {
        for (int i = 0; i < share.length; i++) {
            if (colour[i] == 0) p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            else {
                p.setXfermode(null);
                p.setColor(colour[i]);
            }
            p.setStrokeWidth(deep * 2 * share[i]);
            c.drawPath(edge, p);
        }
        p.setXfermode(null);
    }

    private static float lum(int c) {
        return (.299f * Color.red(c) + .587f * Color.green(c) + .114f * Color.blue(c)) / 255;
    }

    private static int mix(int a, int b, float k) {
        return Color.rgb(Math.round(Color.red(a) * (1 - k) + Color.red(b) * k), Math.round(Color.green(a) * (1 - k) + Color.green(b) * k),
                Math.round(Color.blue(a) * (1 - k) + Color.blue(b) * k));
    }

    /** A little sample of one style, for the list to choose from. */
    static Bitmap sample(int style, int size) {
        Bitmap b = Bitmap.createBitmap(size, size * 2 / 3, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Layer l = new Layer();
        l.w = size * .66f;
        l.h = size * .34f;
        l.strokeStyle = style;
        l.strokePos = 2;
        l.strokeWidth = Math.max(4, size / 9);
        l.stroke = style == 1 || style == 2 || style == 10 ? new int[]{0xFFC9C9D4, 0xFF5C6070, 2} : new int[]{0xFFC9C9D4};
        Path edge = Render.path("square", l.w, l.h, 40);
        c.translate(size / 2f, size / 3f);
        draw(c, l, edge, 255);
        return b;
    }

    /** Small shapes placed evenly along the edge. */
    private static void marks(Canvas c, Layer l, Path edge, Paint p) {
        float w = l.strokeWidth, size = l.strokeStyle == 3 ? w * .7f : w * 1.5f;
        float gap = l.strokeStyle == 3 ? size * 1.6f : size * 1.45f;
        float out = l.strokePos == 2 ? 0 : (l.strokePos == 0 ? 1 : -1) * size / 2;
        p.setStyle(Paint.Style.FILL);
        Path mark = mark(l.strokeShape, size);
        PathMeasure m = new PathMeasure(edge, true);
        RectF bounds = new RectF();
        edge.computeBounds(bounds, true);
        Region clip = new Region((int) bounds.left - 5, (int) bounds.top - 5, (int) bounds.right + 5, (int) bounds.bottom + 5);
        Region inside = new Region();
        inside.setPath(edge, clip);
        float[] pos = new float[2], tan = new float[2];
        do {
            float len = m.getLength();
            java.util.List<Float> spots = new java.util.ArrayList<>();
            java.util.List<Float> turns = l.strokeStyle == 5 && l.strokeCorners != 2 ? corners(m, len) : new java.util.ArrayList<>();
            if (turns.isEmpty()) {
                int count = Math.max(1, Math.round(len / gap));
                for (int i = 0; i < count; i++) spots.add(len * i / count);
            } else for (int k = 0; k < turns.size(); k++) {
                float from = turns.get(k), side = turns.get((k + 1) % turns.size()) - from;
                if (side <= 0) side += len;
                int n = Math.max(1, Math.round(side / gap));
                for (int i = 0; i < n; i++) spots.add((from + (i + (l.strokeCorners == 0 ? 0 : .5f)) * side / n) % len);
            }
            for (float spot : spots) {
                if (!m.getPosTan(spot, pos, tan)) continue;
                float nx = tan[1], ny = -tan[0];
                if (inside.contains(Math.round(pos[0] + nx * 3), Math.round(pos[1] + ny * 3))) { nx = -nx; ny = -ny; }
                c.save();
                c.translate(pos[0] + nx * out, pos[1] + ny * out);
                c.rotate((float) Math.toDegrees(Math.atan2(tan[1], tan[0])));
                c.drawPath(mark, p);
                c.restore();
            }
        } while (m.nextContour());
    }

    private static Path mark(int kind, float s) {
        switch (kind) {
            case 1: return Render.path("square", s, s, 0);
            case 2: return Render.path("diamond", s, s, 0);
            case 3: return Render.path("star", s * 1.25f, s * 1.25f, 0);
            case 4: return Render.path("heart", s * 1.2f, s * 1.2f, 0);
            case 5: {
                Path f = new Path();
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI * i / 3;
                    f.addCircle((float) Math.cos(a) * s * .33f, (float) Math.sin(a) * s * .33f, s * .25f, Path.Direction.CW);
                }
                f.addCircle(0, 0, s * .3f, Path.Direction.CW);
                return f;
            }
            default: return Render.path("circle", s, s, 0);
        }
    }

    /** The outline of a picture's opaque area, centred, in layer units. */
    static Path contour(Layer l) {
        Path unit = CONTOURS.get(l.image);
        if (unit == null) {
            unit = trace(Fx.fitInside(l.image, 420));
            CONTOURS.put(l.image, unit);
        }
        Path out = new Path(unit);
        Matrix m = new Matrix();
        m.setScale(l.w, l.h);
        out.transform(m);
        return out;
    }

    /** Walks the pixel borders between opaque and clear; result spans -0.5..0.5. */
    static Path trace(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = Fx.pixels(b);
        java.util.HashMap<Long, ArrayList<int[]>> from = new java.util.HashMap<>();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if (!solid(px, w, h, x, y)) continue;
                // edges run clockwise round the filled pixel
                if (!solid(px, w, h, x, y - 1)) edge(from, x, y, x + 1, y);
                if (!solid(px, w, h, x + 1, y)) edge(from, x + 1, y, x + 1, y + 1);
                if (!solid(px, w, h, x, y + 1)) edge(from, x + 1, y + 1, x, y + 1);
                if (!solid(px, w, h, x - 1, y)) edge(from, x, y + 1, x, y);
            }
        Path path = new Path();
        while (!from.isEmpty()) {
            Long start = from.keySet().iterator().next();
            ArrayList<float[]> loop = new ArrayList<>();
            Long at = start;
            while (at != null) {
                ArrayList<int[]> next = from.get(at);
                if (next == null) break;
                int[] to = next.remove(next.size() - 1);
                if (next.isEmpty()) from.remove(at);
                loop.add(new float[]{to[0], to[1]});
                at = key(to[0], to[1]);
                if (at.equals(start)) break;
            }
            if (loop.size() < 12) continue;                  // specks get no outline
            int n = loop.size();
            for (int i = 0; i <= n; i += 3) {                // averaged over neighbours to lose the stair steps
                float sx = 0, sy = 0;
                for (int k = -3; k <= 3; k++) {
                    float[] q = loop.get(((i + k) % n + n) % n);
                    sx += q[0];
                    sy += q[1];
                }
                float x = sx / 7 / w - .5f, y = sy / 7 / h - .5f;
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
        }
        return path;
    }

    private static boolean solid(int[] px, int w, int h, int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h && (px[y * w + x] >>> 24) > 110;
    }

    private static long key(int x, int y) { return ((long) y << 20) | x; }

    private static void edge(java.util.HashMap<Long, ArrayList<int[]>> from, int x0, int y0, int x1, int y1) {
        from.computeIfAbsent(key(x0, y0), k -> new ArrayList<>(1)).add(new int[]{x1, y1});
    }
}
