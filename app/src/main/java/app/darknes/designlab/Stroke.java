package app.darknes.designlab;

import android.graphics.*;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Outline styles for shapes, text and pictures. The line follows the layer's own edge. */
final class Stroke {
    static final String[] STYLES = {"Düz", "Gradyan", "Şeritli", "Noktalar", "Kesik", "Noktalı", "Pürüzlü"};
    static final String[] PLACES = {"Dış", "İç", "Orta"};
    static final String[] MARKS = {"Daire", "Kare", "Elmas", "Yıldız", "Kalp", "Çiçek"};

    private static final WeakHashMap<Bitmap, Path> CONTOURS = new WeakHashMap<>();

    static void draw(Canvas c, Layer l, Path edge, int alpha) {
        float w = l.strokeWidth;
        if (w <= 0) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        int[] colors = l.stroke;
        if (l.strokeStyle == 1 && colors.length < 2) colors = new int[]{colors[0], 0xFFFFFFFF, 2};
        Render.paintColors(p, colors, l.w + w * 2, l.h + w * 2);
        p.setAlpha(alpha);
        float half = l.strokePos == 2 ? w / 2 : w;          // inside and outside clip half of a double line
        p.setStrokeWidth(half * (l.strokePos == 2 ? 2 : 2));
        boolean marks = l.strokeStyle == 3 || l.strokeStyle == 5;
        if (marks) {
            marks(c, l, edge, p);
            return;
        }
        c.save();
        if (l.strokePos == 0) c.clipOutPath(edge);
        else if (l.strokePos == 1) c.clipPath(edge);
        if (l.strokeStyle == 4) p.setPathEffect(new DashPathEffect(new float[]{w * 2.2f, w * 2}, 0));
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
        c.drawPath(edge, p);
        c.restore();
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
            int count = Math.max(1, Math.round(len / gap));
            for (int i = 0; i < count; i++) {
                if (!m.getPosTan(len * i / count, pos, tan)) continue;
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
    private static Path trace(Bitmap b) {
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
