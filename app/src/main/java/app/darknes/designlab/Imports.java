package app.darknes.designlab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The user's own shapes from .eps files. Each file is kept in the app; the Shapes sheet shows it whole in its
 * colours, and one recolourable shape for each colour in it.
 */
final class Imports {
    static final class Item {
        String file;
        Bitmap picture;                 // the whole art in its colours, or
        String outline;                 // a single-colour shape, kept inside the layer itself
        float aspect = 1;
        int color;
    }

    private static final Map<String, List<Item>> CACHE = new LinkedHashMap<>();

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "shapes");
        d.mkdirs();
        return d;
    }

    static boolean is(String name) {
        String n = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
        return n.endsWith(".eps") || n.endsWith(".csh");
    }

    private static boolean csh(String name) { return name.toLowerCase(java.util.Locale.ROOT).endsWith(".csh"); }

    static List<String> files(Context c) {
        String[] all = dir(c).list();
        if (all == null) return new ArrayList<>();
        Arrays.sort(all, String.CASE_INSENSITIVE_ORDER);
        return new ArrayList<>(Arrays.asList(all));
    }

    static boolean has(Context c, String name) { return new File(dir(c), name).exists(); }

    static void remove(Context c, String name) {
        new File(dir(c), name).delete();
        synchronized (CACHE) { CACHE.remove(name); }
    }

    /** Checks that the file can be drawn and keeps a copy of it. */
    static void add(Context c, InputStream in, String name) throws IOException {
        byte[] data = all(in);
        if (csh(name)) AdobeRead.shapes(data);
        else Eps.read(data);
        try (OutputStream out = new FileOutputStream(new File(dir(c), name.replace('/', '_')))) {
            out.write(data);
        }
        synchronized (CACHE) { CACHE.remove(name); }
    }

    private static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[65536];
        for (int n; (n = in.read(part)) > 0; ) {
            all.write(part, 0, n);
            if (all.size() > 30_000_000) throw new IOException("EPS dosyası çok büyük");
        }
        return all.toByteArray();
    }

    /** What one file offers. Slow for large files: not for the screen thread. */
    static List<Item> items(Context c, String name) {
        synchronized (CACHE) {
            List<Item> done = CACHE.get(name);
            if (done != null) return done;
        }
        ArrayList<Item> out = new ArrayList<>();
        try (InputStream in = new FileInputStream(new File(dir(c), name))) {
            if (csh(name)) {
                for (AdobeRead.Shape s : AdobeRead.shapes(all(in))) {
                    Path p = new Path();
                    segments(p, s.path);
                    p.setFillType(Path.FillType.EVEN_ODD);
                    Matrix big = new Matrix();
                    big.setScale(1000, 1000 * s.aspect);
                    p.transform(big);
                    Path sum = new Path();
                    sum.op(p, Path.Op.UNION);
                    RectF r = new RectF();
                    sum.computeBounds(r, true);
                    if (r.width() < 1 || r.height() < 1) continue;
                    Item it = new Item();
                    it.file = name;
                    it.color = 0xFF222222;
                    it.aspect = r.height() / r.width();
                    it.outline = write(sum, r);
                    out.add(it);
                }
                return cached(name, out);
            }
            List<Eps.Part> parts = Eps.read(all(in));
            ArrayList<Path> paths = new ArrayList<>();
            RectF bounds = new RectF(), one = new RectF();
            for (Eps.Part p : parts) {
                Path path = path(p);
                paths.add(path);
                path.computeBounds(one, true);
                if (bounds.isEmpty()) bounds.set(one);
                else bounds.union(one);
            }
            float w = Math.max(1, bounds.width()), h = Math.max(1, bounds.height());
            // whole, in its own colours
            float k = 1600 / Math.max(w, h);
            Item whole = new Item();
            whole.file = name;
            whole.aspect = h / w;
            whole.picture = Bitmap.createBitmap(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(whole.picture);
            canvas.scale(k, k);
            canvas.translate(-bounds.left, -bounds.top);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            LinkedHashMap<Integer, Integer> colours = new LinkedHashMap<>();
            for (int i = 0; i < paths.size(); i++) {
                paint.setColor(parts.get(i).color);
                canvas.drawPath(paths.get(i), paint);
                colours.put(parts.get(i).color, i);
            }
            out.add(whole);
            // one shape for each colour (near white only cuts holes)
            for (int colour : colours.keySet()) {
                if (white(colour) || out.size() > 8) continue;
                Path sum = new Path();
                for (int i = 0; i < paths.size(); i++) {
                    int other = parts.get(i).color;
                    if (other == colour) sum.op(paths.get(i), Path.Op.UNION);
                    else if (white(other) && !sum.isEmpty()) sum.op(paths.get(i), Path.Op.DIFFERENCE);
                }
                RectF r = new RectF();
                sum.computeBounds(r, true);
                if (r.width() < 1 || r.height() < 1) continue;
                Item it = new Item();
                it.file = name;
                it.color = colour;
                it.aspect = r.height() / r.width();
                it.outline = write(sum, r);
                out.add(it);
            }
        } catch (Exception | OutOfMemoryError e) {
            return out;
        }
        return cached(name, out);
    }

    private static List<Item> cached(String name, List<Item> out) {
        synchronized (CACHE) {
            CACHE.put(name, out);
            while (CACHE.size() > 6) CACHE.remove(CACHE.keySet().iterator().next());
        }
        return out;
    }

    private static boolean white(int c) { return ((c >> 16) & 255) > 244 && ((c >> 8) & 255) > 244 && (c & 255) > 244; }

    private static void segments(Path path, List<float[]> list) {
        boolean open = false;
        for (float[] g : list) {
            if (g[0] == 0) { path.moveTo(g[1], g[2]); open = true; }
            else if (g[0] == 3) path.close();
            else {
                if (!open) { path.moveTo(g[g.length - 2], g[g.length - 1]); open = true; continue; }
                if (g[0] == 1) path.lineTo(g[1], g[2]);
                else path.cubicTo(g[1], g[2], g[3], g[4], g[5], g[6]);
            }
        }
    }

    private static Path path(Eps.Part p) {
        Path path = new Path();
        segments(path, p.path);
        if (p.evenOdd) path.setFillType(Path.FillType.EVEN_ODD);
        if (p.width <= 0) return path;
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(p.width);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        Path filled = new Path();
        Matrix big = new Matrix(), small = new Matrix();        // outlined enlarged, so thin lines stay smooth
        big.setScale(20, 20);
        small.setScale(.05f, .05f);
        line.setStrokeWidth(p.width * 20);
        path.transform(big);
        line.getFillPath(path, filled);
        filled.transform(small);
        return filled;
    }

    /** The shape in the -1..1 box, in the small path language of SvgPath. */
    private static String write(Path sum, RectF r) {
        Matrix m = new Matrix();
        m.setTranslate(-r.centerX(), -r.centerY());
        m.postScale(2 / r.width(), 2 / r.height());
        Path unit = new Path();
        sum.transform(m, unit);
        StringBuilder b = new StringBuilder();
        float[] pts = unit.approximate(.0012f);                 // {fraction, x, y}…
        float lastF = -1, lastX = 0, lastY = 0;
        for (int i = 0; i + 2 < pts.length; i += 3) {
            float f = pts[i], x = pts[i + 1], y = pts[i + 2];
            boolean move = i == 0 || (f == lastF && (x != lastX || y != lastY));   // same length, new place
            if (move) { if (i > 0) b.append('Z'); b.append('M'); }
            else if (x == lastX && y == lastY) { lastF = f; continue; }
            else b.append('L');
            b.append(n(x)).append(' ').append(n(y));
            lastF = f; lastX = x; lastY = y;
        }
        return b.append('Z').toString();
    }

    private static String n(float v) { return String.format(java.util.Locale.US, "%.4f", v); }
}
