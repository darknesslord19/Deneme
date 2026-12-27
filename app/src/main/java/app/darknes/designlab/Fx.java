package app.darknes.designlab;

import android.graphics.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** Pixel operations. */
final class Fx {

    static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    static Bitmap of(int[] px, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    static Bitmap fitInside(Bitmap b, int max) {
        float k = Math.min(1, max / (float) Math.max(b.getWidth(), b.getHeight()));
        return Bitmap.createScaledBitmap(b, Math.max(1, (int) (b.getWidth() * k)), Math.max(1, (int) (b.getHeight() * k)), true);
    }

    /** Distance from every opaque pixel to the nearest clear one (chamfer). */
    static float[] distance(int[] px, int w, int h) {
        float[] d = new float[w * h];
        for (int i = 0; i < d.length; i++) d[i] = (px[i] >>> 24) > 100 ? 1e6f : 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (d[i] == 0) continue;
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) d[i] = 1;
                if (x > 0) d[i] = Math.min(d[i], d[i - 1] + 1);
                if (y > 0) d[i] = Math.min(d[i], d[i - w] + 1);
                if (x > 0 && y > 0) d[i] = Math.min(d[i], d[i - w - 1] + 1.414f);
                if (x < w - 1 && y > 0) d[i] = Math.min(d[i], d[i - w + 1] + 1.414f);
            }
        for (int y = h - 1; y >= 0; y--)
            for (int x = w - 1; x >= 0; x--) {
                int i = y * w + x;
                if (x < w - 1) d[i] = Math.min(d[i], d[i + 1] + 1);
                if (y < h - 1) d[i] = Math.min(d[i], d[i + w] + 1);
                if (x < w - 1 && y < h - 1) d[i] = Math.min(d[i], d[i + w + 1] + 1.414f);
                if (x > 0 && y < h - 1) d[i] = Math.min(d[i], d[i + w - 1] + 1.414f);
            }
        return d;
    }

    private static final Map<String, Bitmap> CACHE = new LinkedHashMap<String, Bitmap>(8, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 8; }
    };

    /** The layer's own content with inner shadow and bevel baked in. */
    static Bitmap styled(Layer l) {
        String key = System.identityHashCode(l.image) + "|" + l.shape + l.text + l.font + l.glyphs.hashCode() + l.outline.hashCode() + l.radius + java.util.Arrays.toString(l.fill)
                + java.util.Arrays.toString(l.stroke) + l.strokeWidth + "," + l.strokeStyle + "," + l.strokePos + "," + l.strokeShape + "|" + (int) l.w + "x" + (int) l.h + "|" + l.inner + "," + l.bevel + "," + l.light + "|" + l.spans.hashCode() + "," + l.wave + "," + l.tilt + ","
                + l.innerOn + l.innerColor + "," + l.innerBlur + "," + l.innerX + "," + l.innerY + "," + l.innerAlpha + "," + l.stroke2Width + "," + l.stroke3Width
                + java.util.Arrays.toString(l.stroke2) + java.util.Arrays.toString(l.stroke3);
        Bitmap hit = CACHE.get(key);
        if (hit != null) return hit;
        float k = Math.min(1, 700 / Math.max(l.w, l.h));
        int w = Math.max(1, (int) (l.w * k)), h = Math.max(1, (int) (l.h * k));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Layer flat = l.copy();
        flat.cx = w / (2 * k); flat.cy = h / (2 * k); flat.angle = 0; flat.opacity = 100; flat.blend = "Normal";
        flat.shadow = false; flat.reflection = false; flat.inner = 0; flat.bevel = 0; flat.depth = 0;
        if (flat.image != null) flat.strokeWidth = 0;
        Canvas c = new Canvas(b);
        c.scale(k, k);
        Render.layer(c, flat, k);
        int[] px = pixels(b);
        float[] dist = distance(px, w, h);
        double a = Math.toRadians(l.light);
        float lx = (float) Math.cos(a), ly = (float) -Math.sin(a);
        int reach = Math.max(1, (int) (l.bevel * k)), in = (int) (l.inner * k);
        int[] out = px.clone();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if ((px[i] >>> 24) == 0) continue;
                float shade = 0;
                if (l.bevel > 0 && dist[i] < reach) {
                    float gx = dist[x < w - 1 ? i + 1 : i] - dist[x > 0 ? i - 1 : i];
                    float gy = dist[y < h - 1 ? i + w : i] - dist[y > 0 ? i - w : i];
                    float len = (float) Math.hypot(gx, gy);
                    if (len > 0) shade = -(gx * lx + gy * ly) / len * (1 - dist[i] / reach) * .65f;
                }
                if (l.inner > 0) {          // darken where the shape shifted towards the light is empty
                    float edge = 0;
                    for (int s = 1; s <= in; s++) {
                        int sx = x + (int) (lx * s), sy = y + (int) (ly * s);
                        if (sx < 0 || sy < 0 || sx >= w || sy >= h || (px[sy * w + sx] >>> 24) < 100) { edge = 1 - (s - 1f) / in; break; }
                    }
                    shade -= edge * .6f;
                }
                if (shade != 0) out[i] = mix(px[i], shade > 0 ? 255 : 0, Math.min(1, Math.abs(shade)));
            }
        Bitmap result = of(out, w, h);
        CACHE.put(key, result);
        return result;
    }

    static int mix(int c, int to, float k) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return (c & 0xFF000000) | (int) (r + (to - r) * k) << 16 | (int) (g + (to - g) * k) << 8 | (int) (b + (to - b) * k);
    }

    /** Fast blur: shrink, then grow back with filtering, a few passes. */
    static Bitmap blur(Bitmap b, int strength) {
        if (strength <= 0) return b;
        int w = b.getWidth(), h = b.getHeight();
        Bitmap cur = b;
        float target = 1 + strength / 4f;
        for (float k = 2; k < target; k *= 2)
            cur = Bitmap.createScaledBitmap(cur, Math.max(1, (int) (w / k)), Math.max(1, (int) (h / k)), true);
        cur = Bitmap.createScaledBitmap(cur, Math.max(1, (int) (w / target)), Math.max(1, (int) (h / target)), true);
        return Bitmap.createScaledBitmap(cur, w, h, true);
    }

    static Bitmap autoEnhance(Bitmap b) {
        int[] px = pixels(b);
        int[] hist = new int[256];
        int total = 0;
        for (int c : px)
            if ((c >>> 24) > 100) { hist[(Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10]++; total++; }
        if (total == 0) return b;
        int lo = 0, hi = 255;
        for (int n = 0; lo < 254 && (n += hist[lo]) < total / 100; lo++) {}
        for (int n = 0; hi > lo + 1 && (n += hist[hi]) < total / 100; hi--) {}
        float k = 255f / Math.max(40, hi - lo);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            px[i] = Color.argb(c >>> 24, clamp((Color.red(c) - lo) * k), clamp((Color.green(c) - lo) * k), clamp((Color.blue(c) - lo) * k));
        }
        return of(px, b.getWidth(), b.getHeight());
    }

    static int clamp(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    /** Flat colour bands, like a traced drawing. */
    static Bitmap trace(Bitmap b, int levels) {
        int[] px = pixels(fitInside(blur(b, 4), 1600));
        Bitmap small = fitInside(b, 1600);
        float step = 255f / Math.max(1, levels - 1);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            px[i] = Color.argb((c >>> 24) > 120 ? 255 : 0, clamp(Math.round(Color.red(c) / step) * step),
                    clamp(Math.round(Color.green(c) / step) * step), clamp(Math.round(Color.blue(c) / step) * step));
        }
        return of(px, small.getWidth(), small.getHeight());
    }

    static boolean near(int a, int b, int tolerance) {
        return Math.abs(Color.red(a) - Color.red(b)) + Math.abs(Color.green(a) - Color.green(b))
                + Math.abs(Color.blue(a) - Color.blue(b)) <= tolerance;
    }

    /** Pixels like the one at (x, y): only the connected area, or everywhere. */
    static boolean[] region(int[] px, int w, int h, int x, int y, int tolerance, boolean connected) {
        boolean[] in = new boolean[w * h];
        if (x < 0 || y < 0 || x >= w || y >= h) return in;
        int ref = px[y * w + x];
        if (!connected) {
            for (int i = 0; i < px.length; i++) in[i] = (px[i] >>> 24) > 0 && near(px[i], ref, tolerance);
            return in;
        }
        boolean[] seen = new boolean[w * h];
        int[] stack = new int[w * h];
        int n = 0;
        stack[n++] = y * w + x;
        seen[y * w + x] = true;
        while (n > 0) {
            int i = stack[--n];
            if ((px[i] >>> 24) == 0 || !near(px[i], ref, tolerance)) continue;
            in[i] = true;
            int col = i % w;
            int[] next = {col > 0 ? i - 1 : -1, col < w - 1 ? i + 1 : -1, i - w, i + w};
            for (int j : next)
                if (j >= 0 && j < w * h && !seen[j]) { seen[j] = true; stack[n++] = j; }
        }
        return in;
    }
}
