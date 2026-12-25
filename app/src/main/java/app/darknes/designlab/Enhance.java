package app.darknes.designlab;

/** Sharper and larger pictures without halos. No Android here. */
final class Enhance {
    /** amount, clean: 0..100. Cleans speckle noise first, then sharpens light and dark, never past the neighbours. */
    static int[] sharpen(int[] px, int w, int h, int amount, int clean, float radius) {
        int[] src = clean > 0 ? denoise(px, w, h, clean) : px;
        if (amount == 0) return src == px ? px.clone() : src;
        float[] y = luma(src, w, h);
        float[] soft = gauss(y, w, h, radius);
        int[] out = new int[src.length];
        float k = amount / 100f * 1.8f;
        for (int row = 0; row < h; row++)
            for (int col = 0; col < w; col++) {
                int i = row * w + col;
                float d = y[i] - soft[i];
                float size = Math.abs(d);
                // flat areas with only grain stay as they are
                float gate = Math.min(1, Math.max(0, (size - .7f) / 2.5f));
                float want = y[i] + d * k * gate;
                float lo = y[i], hi = y[i];
                for (int v = Math.max(0, row - 1); v <= Math.min(h - 1, row + 1); v++)
                    for (int u = Math.max(0, col - 1); u <= Math.min(w - 1, col + 1); u++) {
                        float n = y[v * w + u];
                        if (n < lo) lo = n;
                        if (n > hi) hi = n;
                    }
                float spare = (hi - lo) * .12f;               // a little overshoot reads as crisp, more reads as a halo
                want = Math.max(lo - spare, Math.min(hi + spare, want));
                float add = want - y[i];
                int p = src[i];
                out[i] = p & 0xFF000000 | clamp(((p >> 16) & 255) + add) << 16 | clamp(((p >> 8) & 255) + add) << 8 | clamp((p & 255) + add);
            }
        return out;
    }

    private static int[] denoise(int[] px, int w, int h, int strength) {
        float range = 4 + strength * .22f;                   // differences below this count as noise
        float[] weight = new float[1024];
        for (int i = 0; i < weight.length; i++) weight[i] = (float) Math.exp(-(i * i) / (2 * range * range * 3));
        int[] out = new int[px.length];
        for (int row = 0; row < h; row++)
            for (int col = 0; col < w; col++) {
                int i = row * w + col, p = px[i];
                int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                float sr = 0, sg = 0, sb = 0, sum = 0;
                for (int v = Math.max(0, row - 2); v <= Math.min(h - 1, row + 2); v++)
                    for (int u = Math.max(0, col - 2); u <= Math.min(w - 1, col + 2); u++) {
                        int q = px[v * w + u];
                        int qr = (q >> 16) & 255, qg = (q >> 8) & 255, qb = q & 255;
                        float k = weight[Math.min(1023, Math.abs(qr - r) + Math.abs(qg - g) + Math.abs(qb - b))];
                        sr += qr * k; sg += qg * k; sb += qb * k; sum += k;
                    }
                out[i] = p & 0xFF000000 | clamp(sr / sum) << 16 | clamp(sg / sum) << 8 | clamp(sb / sum);
            }
        return out;
    }

    /** Lanczos resampling: keeps edges far better than the usual smoothing when a picture is made larger. */
    static int[] resize(int[] px, int w, int h, int nw, int nh) {
        return pass(pass(px, w, h, nw, true), nw, h, nh, false);
    }

    private static int[] pass(int[] px, int w, int h, int target, boolean across) {
        int from = across ? w : h, lines = across ? h : w;
        int outW = across ? target : w, outH = across ? h : target;
        int[] out = new int[outW * outH];
        float scale = from / (float) target;
        float[] weights = new float[6];
        for (int t = 0; t < target; t++) {
            float at = (t + .5f) * scale - .5f;
            int first = (int) Math.floor(at) - 2;
            float total = 0;
            for (int k = 0; k < 6; k++) {
                float d = at - (first + k);
                weights[k] = d == 0 ? 1 : Math.abs(d) >= 3 ? 0
                        : (float) (3 * Math.sin(Math.PI * d) * Math.sin(Math.PI * d / 3) / (Math.PI * Math.PI * d * d));
                total += weights[k];
            }
            for (int line = 0; line < lines; line++) {
                float a = 0, r = 0, g = 0, b = 0;
                for (int k = 0; k < 6; k++) {
                    int s = Math.max(0, Math.min(from - 1, first + k));
                    int p = across ? px[line * w + s] : px[s * w + line];
                    float alpha = (p >>> 24) * weights[k];
                    a += alpha;
                    r += ((p >> 16) & 255) * alpha; g += ((p >> 8) & 255) * alpha; b += (p & 255) * alpha;
                }
                int value = 0;
                if (a > .5f) value = clamp(a / total) << 24 | clamp(r / a) << 16 | clamp(g / a) << 8 | clamp(b / a);
                out[across ? line * outW + t : t * outW + line] = value;
            }
        }
        return out;
    }

    static float[] luma(int[] px, int w, int h) {
        float[] y = new float[w * h];
        for (int i = 0; i < y.length; i++) {
            int p = px[i];
            y[i] = ((p >> 16) & 255) * .3f + ((p >> 8) & 255) * .59f + (p & 255) * .11f;
        }
        return y;
    }

    static float[] gauss(float[] in, int w, int h, float sigma) {
        int r = Math.max(1, (int) Math.ceil(sigma * 2.5f));
        float[] k = new float[r * 2 + 1];
        float sum = 0;
        for (int i = -r; i <= r; i++) sum += k[i + r] = (float) Math.exp(-i * i / (2 * sigma * sigma));
        for (int i = 0; i < k.length; i++) k[i] /= sum;
        float[] mid = new float[w * h], out = new float[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float v = 0;
                for (int i = -r; i <= r; i++) v += k[i + r] * in[y * w + Math.max(0, Math.min(w - 1, x + i))];
                mid[y * w + x] = v;
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float v = 0;
                for (int i = -r; i <= r; i++) v += k[i + r] * mid[Math.max(0, Math.min(h - 1, y + i)) * w + x];
                out[y * w + x] = v;
            }
        return out;
    }

    static int clamp(float v) { return v <= 0 ? 0 : v >= 255 ? 255 : (int) (v + .5f); }
}
