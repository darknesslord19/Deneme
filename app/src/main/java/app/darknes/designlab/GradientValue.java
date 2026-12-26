package app.darknes.designlab;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.LruCache;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

/**
 * A gradient made in the editor. It travels as the same int[] as every other gradient:
 * first colour, last colour, 24, type, repeat, blend, x0, y0, x1, y1 (thousandths of the box), count, then position and colour pairs.
 */
final class GradientValue {
    static final int KIND = 24;
    static final int ONCE = 0, REPEAT = 1, MIRROR = 2;
    static final int EVEN = 0, SOFT = 1, VIVID = 2, STEPS = 3;

    static final class Stop {
        float at;
        int color;
        Stop(float at, int color) { this.at = at; this.color = color; }
    }

    int type = 3, repeat = ONCE, blend = EVEN;
    final float[] p = {.5f, .5f, 1, 1};
    final ArrayList<Stop> stops = new ArrayList<>();

    void sort() { Collections.sort(stops, (a, b) -> Float.compare(a.at, b.at)); }

    /** Where the two points start for a type. */
    void home(int kind) {
        type = kind;
        float[] to;
        switch (kind) {
            case 0: to = new float[]{0, .5f, 1, .5f}; break;
            case 1: to = new float[]{.5f, 0, .5f, 1}; break;
            case 2: case 20: to = new float[]{0, 0, 1, 1}; break;
            case 4: to = new float[]{.5f, 0, .5f, 1}; break;
            case 5: to = new float[]{0, .5f, 1, .5f}; break;
            case 6: case 12: case 14: case 15: case 18: to = new float[]{.5f, .5f, 1, .5f}; break;
            case 16: to = new float[]{.5f, .5f, .5f, 0}; break;
            case 21: to = new float[]{.2f, .2f, .8f, .8f}; break;
            default: to = new float[]{.5f, .5f, 1, 1};
        }
        System.arraycopy(to, 0, p, 0, 4);
    }

    static GradientValue of(int[] v) {
        GradientValue g = new GradientValue();
        if (v != null && v.length > 11 && v[2] == KIND) {
            g.type = v[3];
            g.repeat = v[4];
            g.blend = v[5];
            for (int i = 0; i < 4; i++) g.p[i] = v[6 + i] / 1000f;
            for (int i = 0; i < v[10] && 12 + 2 * i < v.length; i++) g.stops.add(new Stop(v[11 + 2 * i] / 1000f, v[12 + 2 * i]));
            if (g.stops.size() >= 2) return g;
            g.stops.clear();
        }
        int[] colors = v != null && v.length > 1 ? Ui.stops(v) : new int[]{v != null && v.length == 1 ? v[0] : 0xFF98CC48, 0xFF007C7C};
        for (int i = 0; i < colors.length; i++) g.stops.add(new Stop(i / (colors.length - 1f), colors[i]));
        int kind = v != null && v.length > 2 ? v[2] : 3;
        g.home(kind == 10 ? 0 : kind == 11 || kind >= 7 && kind <= 9 ? 1 : kind == 22 || kind == 23 ? 2 : kind == KIND ? 3 : kind);
        if (kind == 23) { g.p[1] = 1; g.p[3] = 0; }
        return g;
    }

    int[] value() {
        sort();
        int[] v = new int[11 + 2 * stops.size()];
        v[0] = stops.get(0).color;
        v[1] = stops.get(stops.size() - 1).color;
        v[2] = KIND;
        v[3] = type;
        v[4] = repeat;
        v[5] = blend;
        for (int i = 0; i < 4; i++) v[6 + i] = Math.round(p[i] * 1000);
        v[10] = stops.size();
        for (int i = 0; i < stops.size(); i++) {
            v[11 + 2 * i] = Math.round(stops.get(i).at * 1000);
            v[12 + 2 * i] = stops.get(i).color;
        }
        return v;
    }

    /** The colour at t, between the stops, in the chosen way of blending. */
    int color(float t) {
        if (blend == STEPS) t = Math.min(7, (int) (t * 8)) / 7f;
        Stop a = stops.get(0);
        if (t <= a.at) return a.color;
        for (int i = 1; i < stops.size(); i++) {
            Stop b = stops.get(i);
            if (t <= b.at) {
                float u = (t - a.at) / Math.max(1e-6f, b.at - a.at);
                if (blend == SOFT) u = u * u * (3 - 2 * u);
                return blend == VIVID ? vivid(a.color, b.color, u) : Gradients.mix(a.color, b.color, u);
            }
            a = b;
        }
        return a.color;
    }

    /** Round the colour wheel, so the middle stays bright instead of turning grey. */
    private static int vivid(int a, int b, float u) {
        float[] x = new float[3], y = new float[3];
        Color.colorToHSV(a, x);
        Color.colorToHSV(b, y);
        if (x[1] < .05f) x[0] = y[0];
        if (y[1] < .05f) y[0] = x[0];
        float turn = ((y[0] - x[0]) % 360 + 540) % 360 - 180;
        float[] out = {(x[0] + turn * u + 360) % 360, x[1] + (y[1] - x[1]) * u, x[2] + (y[2] - x[2]) * u};
        return Color.HSVToColor(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * u), out);
    }

    private static float wave(float t) {
        float f = t - (float) Math.floor(t);
        return 1 - Math.abs(2 * f - 1);
    }

    /** How far along the gradient the point (x, y) of a w × h box is. */
    private float at(float x, float y, float w, float h) {
        float ax = p[0] * w, ay = p[1] * h, dx = p[2] * w - ax, dy = p[3] * h - ay;
        float rx = x - ax, ry = y - ay, len = Math.max(1, (float) Math.hypot(dx, dy));
        float along = (rx * dx + ry * dy) / len, across = (ry * dx - rx * dy) / len;
        float turn = (float) (Math.atan2(across, along) / (2 * Math.PI));
        float t;
        switch (type) {
            case 0: case 1: case 2: t = along / len; break;
            case 6: t = turn < 0 ? turn + 1 : turn; break;
            case 12: t = Math.abs(along) / len; break;
            case 13: t = (Math.abs(along) + Math.abs(across)) / len; break;
            case 14: t = (float) (Math.hypot(rx / w, ry / h) / Math.max(1e-3, Math.hypot(dx / w, dy / h))); break;
            case 15: t = Math.max(Math.abs(rx / w), Math.abs(ry / h)) / Math.max(1e-3f, Math.max(Math.abs(dx / w), Math.abs(dy / h))); break;
            case 16: t = Math.abs(turn) * 2; break;
            case 17: return wave((float) Math.hypot(rx, ry) / len * 1.7f - turn);
            case 18: return wave(turn * 8);
            case 19: return wave((float) Math.hypot(rx, ry) / len * 1.5f);
            case 20: return along / len * 4 - (float) Math.floor(along / len * 4) < .5f ? 0 : 1;
            case 21: {                                                 // the two points and two helpers melt together
                float[][] at = {{p[0], p[1], 0}, {p[2], p[3], 1}, {p[2], p[1], .7f}, {p[0], p[3], .3f}};
                float sum = 0, weight = 0;
                for (float[] one : at) {
                    float d = (x / w - one[0]) * (x / w - one[0]) + (y / h - one[1]) * (y / h - one[1]);
                    float k = 1 / (d * d + .002f);
                    sum += k * one[2];
                    weight += k;
                }
                return sum / weight;
            }
            default: t = (float) Math.hypot(rx, ry) / len;             // the three radial types
        }
        if (repeat == REPEAT) return t - (float) Math.floor(t);
        if (repeat == MIRROR) return 1 - Math.abs(t - 2 * (float) Math.floor(t / 2) - 1);
        return Math.max(0, Math.min(1, t));
    }

    Bitmap picture(int w, int h) {
        sort();
        int[] table = new int[1024], px = new int[w * h];
        for (int i = 0; i < table.length; i++) table[i] = color(i / 1023f);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                px[y * w + x] = table[Math.round(Math.max(0, Math.min(1, at(x + .5f, y + .5f, w, h))) * 1023)];
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    private static final LruCache<String, Bitmap> MADE = new LruCache<>(16);

    static Shader shader(int[] v, RectF r) {
        float w = Math.max(1, r.width()), h = Math.max(1, r.height()), most = Math.max(w, h);
        float scale = Math.min(1, 640 / most);
        int bw = Math.max(2, Math.round(w * scale)), bh = Math.max(2, Math.round(h * scale));
        String key = Arrays.toString(v) + bw + "x" + bh;
        Bitmap made = MADE.get(key);
        if (made == null) MADE.put(key, made = of(v).picture(bw, bh));
        Shader s = new BitmapShader(made, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix fit = new Matrix();
        fit.setScale(w / bw, h / bh);
        fit.postTranslate(r.left, r.top);
        s.setLocalMatrix(fit);
        return s;
    }
}
