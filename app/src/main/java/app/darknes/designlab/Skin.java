package app.darknes.designlab;

/** Softer skin that keeps eyes, brows, lips edges and pores. No Android here. */
final class Skin {
    /** Where skin probably is, by colour; 0..255. */
    static byte[] find(int[] px, int w, int h) {
        float[] m = new float[w * h];
        for (int i = 0; i < m.length; i++) {
            int p = px[i], r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
            float y = .299f * r + .587f * g + .114f * b;
            float cb = 128 - .169f * r - .331f * g + .5f * b, cr = 128 + .5f * r - .419f * g - .081f * b;
            float a = ramp(cb, 72, 80) * ramp(-cb, -130, -122) * ramp(cr, 134, 142) * ramp(-cr, -180, -170) * ramp(y, 40, 70);
            m[i] = (p >>> 24) < 128 ? 0 : a * ramp(r - b, 18, 34);      // white cloth is warm too, but barely
        }
        float[] soft = box(m, w, h, Math.max(1, Math.max(w, h) / 300));
        byte[] out = new byte[w * h];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Math.round(255 * ramp(soft[i], .25f, .75f));
        return out;
    }

    private static float ramp(float v, float a, float b) { return v <= a ? 0 : v >= b ? 1 : (v - a) / (b - a); }

    /** smooth, spots, bright, even: 0..100. */
    static int[] apply(int[] px, byte[] mask, int w, int h, int smooth, int spots, int bright, int even) {
        int size = Math.max(w, h);
        int r = Math.max(3, size / 90);
        float[][] in = new float[3][w * h];
        for (int i = 0; i < w * h; i++) {
            in[0][i] = (px[i] >> 16) & 255;
            in[1][i] = (px[i] >> 8) & 255;
            in[2][i] = px[i] & 255;
        }
        float[] luma = Enhance.luma(px, w, h);
        float[] wide = box(box(luma, w, h, r * 2), w, h, r * 2);
        float[][] base = new float[3][], grain = new float[3][];
        float eps = 40 + smooth * 6f;
        for (int c = 0; c < 3; c++) {
            base[c] = guided(in[c], w, h, r, eps);
            grain[c] = box(in[c], w, h, Math.max(1, size / 700));
        }
        float[][] mean = even > 0 ? new float[][]{box(base[0], w, h, r * 3), box(base[1], w, h, r * 3), box(base[2], w, h, r * 3)} : null;
        int[] out = new int[px.length];
        float s = smooth / 100f, sp = spots / 100f, br = bright / 100f, ev = even / 100f * .7f;
        float[] v = new float[3];
        for (int i = 0; i < w * h; i++) {
            float m = (mask[i] & 255) / 255f;
            if (m == 0) { out[i] = px[i]; continue; }
            // darker than its surroundings by a little: a spot; by a lot: a brow, lash or nostril, left alone
            float dip = wide[i] - luma[i];
            float spot = sp * ramp(dip, 3, 12) * (1 - ramp(dip, 38, 60));
            for (int c = 0; c < 3; c++) {
                float o = in[c][i];
                float soft = base[c][i] + (o - grain[c][i]) * .7f;            // smoothed tone, real pores on top
                float x = o + (soft - o) * s;
                x += spot * dip * .9f;
                v[c] = x;
            }
            if (ev > 0) {                                                      // even out red patches, not light and shade
                float here = (v[0] + v[1] + v[2]) / 3, there = (mean[0][i] + mean[1][i] + mean[2][i]) / 3;
                for (int c = 0; c < 3; c++) v[c] += ((mean[c][i] - there) - (v[c] - here)) * ev;
            }
            int p = px[i];
            int result = p & 0xFF000000;
            for (int c = 0; c < 3; c++) {
                float x = v[c];
                x += br * 34 * (x / 255f) * (1 - x / 255f) * 2.4f;             // lifts the middle tones only
                float o = in[c][i];
                result |= Enhance.clamp(o + (x - o) * m) << (16 - c * 8);
            }
            out[i] = result;
        }
        return out;
    }

    /** Edge-keeping blur: flat skin is averaged, strong edges stay. */
    private static float[] guided(float[] p, int w, int h, int r, float eps) {
        float[] sq = new float[p.length];
        for (int i = 0; i < p.length; i++) sq[i] = p[i] * p[i];
        float[] mean = box(p, w, h, r), corr = box(sq, w, h, r);
        float[] a = new float[p.length], b = new float[p.length];
        for (int i = 0; i < p.length; i++) {
            float var = Math.max(0, corr[i] - mean[i] * mean[i]);
            a[i] = var / (var + eps);
            b[i] = mean[i] * (1 - a[i]);
        }
        float[] ma = box(a, w, h, r), mb = box(b, w, h, r);
        for (int i = 0; i < p.length; i++) a[i] = ma[i] * p[i] + mb[i];
        return a;
    }

    static float[] box(float[] in, int w, int h, int r) {
        float[] mid = new float[w * h], out = new float[w * h];
        for (int y = 0; y < h; y++) {
            float sum = 0;
            for (int x = -r; x <= r; x++) sum += in[y * w + Math.max(0, Math.min(w - 1, x))];
            for (int x = 0; x < w; x++) {
                mid[y * w + x] = sum / (2 * r + 1);
                sum += in[y * w + Math.min(w - 1, x + r + 1)] - in[y * w + Math.max(0, x - r)];
            }
        }
        float[] sum = new float[w];
        for (int y = -r; y <= r; y++)
            for (int x = 0; x < w; x++) sum[x] += mid[Math.max(0, Math.min(h - 1, y)) * w + x];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                out[y * w + x] = sum[x] / (2 * r + 1);
                sum[x] += mid[Math.min(h - 1, y + r + 1) * w + x] - mid[Math.max(0, y - r) * w + x];
            }
        return out;
    }
}
