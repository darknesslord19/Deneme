package app.darknes.designlab;

import android.graphics.*;
import java.util.Locale;

/** Non-destructive extras of a layer: clip shape (Maske), rubbed-out strokes (Silgi), folds (Daralt)
 *  and the control-point bending of Zarf and Ağ. */
final class Fx2 {
    static boolean wraps(Layer l) { return !l.mask.isEmpty() || !l.erased.isEmpty() || l.fold > 0; }

    /** Draws the layer with its mask, folds and eraser strokes. */
    static void layer(Canvas c, Layer l, float scale) {
        Layer plain = l.copy();
        plain.mask = "";
        plain.erased = "";
        plain.fold = 0;
        c.save();
        if (!l.mask.isEmpty()) {
            float k = l.maskSize / 100f;
            Path shape = Render.path(l.mask, l.w * k, l.h * k, 0);
            Matrix m = new Matrix();
            m.setRotate(l.angle);
            m.postTranslate(l.cx, l.cy);
            shape.transform(m);
            if (l.maskOut) c.clipOutPath(shape);
            else c.clipPath(shape);
        }
        c.saveLayer(null, null);
        if (l.fold > 0) folded(c, l, plain, scale);
        else Render.layer(c, plain, scale);
        if (!l.erased.isEmpty()) {
            c.save();
            c.translate(l.cx, l.cy);
            c.rotate(l.angle);
            rub(c, l.erased, l.w, l.h);
            c.restore();
        }
        c.restore();
        c.restore();
    }

    /** Strokes are "radius x y x y ...", all as shares of the layer's box, joined with '|'. */
    static void rub(Canvas c, String strokes, float w, float h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        for (String stroke : strokes.split("\\|")) {
            String[] v = stroke.trim().split(" ");
            if (v.length < 3) continue;
            p.setStrokeWidth(Float.parseFloat(v[0]) * w * 2);
            Path path = new Path();
            for (int i = 1; i + 1 < v.length; i += 2) {
                float x = Float.parseFloat(v[i]) * w, y = Float.parseFloat(v[i + 1]) * h;
                if (i == 1) { path.moveTo(x, y); path.lineTo(x + .01f, y); }
                else path.lineTo(x, y);
            }
            c.drawPath(path, p);
        }
    }

    /** A folded sheet: a soft shadow under every crease, nicked sides, and bands that can step aside. */
    private static void folded(Canvas c, Layer l, Layer plain, float scale) {
        int bands = l.fold + 1;
        float reach = Math.max(l.w, l.h) + 200, step = l.h / bands, shift = l.w * l.foldShift / 400f;
        if (l.foldShift == 0) Render.layer(c, plain, scale);
        else for (int i = 0; i < bands; i++) {
            float top = i == 0 ? -reach : -l.h / 2 + i * step, end = i == bands - 1 ? reach : -l.h / 2 + (i + 1) * step;
            c.save();
            c.translate(l.cx, l.cy);
            c.rotate(l.angle + l.foldAngle);
            c.clipRect(-reach, top, reach, end);
            c.translate(i % 2 == 0 ? -shift : shift, 0);
            c.rotate(-l.angle - l.foldAngle);
            c.translate(-l.cx, -l.cy);
            Render.layer(c, plain, scale);
            c.restore();
        }
        c.save();
        c.translate(l.cx, l.cy);
        c.rotate(l.angle + l.foldAngle);
        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        int dark = Math.round(l.foldShade * 2.55f) << 24;
        float wide = l.w * .52f + Math.abs(shift), tall = Math.max(1, step * l.foldHeight / 100f);
        shade.setShader(new RadialGradient(0, 0, 1, new int[]{dark, dark & 0x73FFFFFF, 0}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP));
        for (int i = 1; i < bands; i++) {
            c.save();
            c.translate(0, -l.h / 2 + i * step);
            c.clipRect(-reach, 0, reach, step);                 // the shadow falls below the crease only
            c.scale(wide, tall);
            c.drawCircle(0, 0, 1, shade);
            c.restore();
        }
        if (l.foldNotch > 0) {                              // both sides curve in to a point where the paper turns
            Paint bite = new Paint(Paint.ANTI_ALIAS_FLAG);
            bite.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            float high = step * .3f, deep = Math.min(l.w * .09f, step * .45f) * l.foldNotch / 100f;
            for (int i = 1; i < bands; i++) {
                float y = -l.h / 2 + i * step;
                for (int side = -1; side <= 1; side += 2) for (int up = -1; up <= 1; up += 2) {
                    float edge = side * l.w / 2 + (shift == 0 ? 0 : (i - (up < 0 ? 1 : 0)) % 2 == 0 ? -shift : shift);
                    Path nick = new Path();
                    nick.moveTo(edge + side * 2, y);
                    nick.quadTo(edge - side * deep * 2, y + up * high * .35f, edge + side * 2, y + up * high);
                    nick.close();
                    c.drawPath(nick, bite);
                }
            }
        }
        c.restore();
    }

    // ---------- bending with control points ----------

    static String identity(int cols, int rows) {
        float[] p = new float[cols * rows * 2];
        for (int j = 0; j < rows; j++)
            for (int i = 0; i < cols; i++) {
                p[(j * cols + i) * 2] = i / (float) (cols - 1);
                p[(j * cols + i) * 2 + 1] = j / (float) (rows - 1);
            }
        return pack(cols, rows, p);
    }

    static String pack(int cols, int rows, float[] p) {
        StringBuilder s = new StringBuilder().append(cols).append(' ').append(rows);
        for (float v : p) s.append(' ').append(String.format(Locale.US, "%.4f", v));
        return s.toString();
    }

    static float[] points(String mesh) {
        String[] v = mesh.split(" ");
        float[] p = new float[v.length - 2];
        for (int i = 0; i < p.length; i++) p[i] = Float.parseFloat(v[i + 2]);
        return p;
    }

    private static double[] weights(int n, double t) {          // Bernstein
        double[] w = new double[n];
        double c = 1;
        for (int i = 0; i < n; i++) {
            w[i] = c * Math.pow(t, i) * Math.pow(1 - t, n - 1 - i);
            c = c * (n - 1 - i) / (i + 1);
        }
        return w;
    }

    /** Moves every point of the outline through the Bezier patch; evenly spread points change nothing. */
    static Path mesh(Path path, String mesh) { return mesh(path, mesh, null); }

    static Path mesh(Path path, String mesh, RectF over) {
        if (mesh.isEmpty()) return path;
        String[] head = mesh.split(" ", 3);
        int cols = Integer.parseInt(head[0]), rows = Integer.parseInt(head[1]);
        float[] p = points(mesh);
        RectF r = new RectF();
        if (over != null) r.set(over);
        else path.computeBounds(r, true);
        float wide = Math.max(1, r.width()), tall = Math.max(1, r.height());
        Path out = new Path();
        out.setFillType(path.getFillType());
        PathMeasure m = new PathMeasure(path, false);
        float[] at = new float[2];
        do {
            float length = m.getLength();
            if (length <= 0) continue;
            int n = Math.max(8, Math.min(1200, (int) (length / 2f)));
            for (int k = 0; k < n; k++) {
                m.getPosTan(length * k / n, at, null);
                double[] a = weights(cols, (at[0] - r.left) / wide), b = weights(rows, (at[1] - r.top) / tall);
                double x = 0, y = 0;
                for (int j = 0; j < rows; j++)
                    for (int i = 0; i < cols; i++) {
                        x += a[i] * b[j] * p[(j * cols + i) * 2];
                        y += a[i] * b[j] * p[(j * cols + i) * 2 + 1];
                    }
                float px = (float) (r.left + x * wide), py = (float) (r.top + y * tall);
                if (k == 0) out.moveTo(px, py);
                else out.lineTo(px, py);
            }
            out.close();
        } while (m.nextContour());
        return out;
    }
}
