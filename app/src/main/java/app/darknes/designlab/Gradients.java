package app.darknes.designlab;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.LruCache;

/** The gradient types Android has no shader for: drawn once into a picture and stretched over the shape. */
final class Gradients {
    private static final int N = 384;
    private static final LruCache<String, Bitmap> MADE = new LruCache<>(12);

    static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8)
            out |= Math.round((a >>> shift & 255) + ((b >>> shift & 255) - (a >>> shift & 255)) * t) << shift;
        return out;
    }

    static Shader picture(int kind, int first, int second, RectF r) {
        String key = kind + ":" + first + ":" + second;
        Bitmap made = MADE.get(key);
        if (made == null) {
            int[] px = new int[N * N];
            for (int y = 0; y < N; y++)
                for (int x = 0; x < N; x++) px[y * N + x] = mix(first, second, at(kind, (x + .5f) / N * 2 - 1, (y + .5f) / N * 2 - 1));
            made = Bitmap.createBitmap(px, N, N, Bitmap.Config.ARGB_8888);
            MADE.put(key, made);
        }
        Shader s = new BitmapShader(made, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix fit = new Matrix();
        fit.setScale(Math.max(1, r.width()) / N, Math.max(1, r.height()) / N);
        fit.postTranslate(r.left, r.top);
        s.setLocalMatrix(fit);
        return s;
    }

    /** How far towards the second colour the point is; x and y run from -1 to 1. */
    private static float at(int kind, float x, float y) {
        if (kind == 13) return Math.min(1, Math.abs(x) + Math.abs(y));                        // diamond
        if (kind == 15) return Math.max(Math.abs(x), Math.abs(y));                            // rectangle
        if (kind == 17) {                                                                     // spiral
            double turn = Math.hypot(x, y) * 2.4 - Math.atan2(y, x) / (2 * Math.PI);
            return (float) (.5 - .5 * Math.cos(2 * Math.PI * turn));
        }
        // free form: a few colour points melting into each other
        float u = (x + 1) / 2, v = (y + 1) / 2;
        float[][] points = {{.2f, .2f, 0}, {.85f, .15f, 1}, {.15f, .85f, .15f}, {.8f, .8f, .9f}, {.55f, .5f, .2f}};
        float sum = 0, weight = 0;
        for (float[] p : points) {
            float d = (u - p[0]) * (u - p[0]) + (v - p[1]) * (v - p[1]);
            float w = 1 / (d * d + .002f);
            sum += w * p[2];
            weight += w;
        }
        return sum / weight;
    }
}
