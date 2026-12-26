package app.darknes.designlab;

import android.graphics.Bitmap;

/** Drawn looks made on the phone without a model: flat colour cartoon, ink lines and pencil. */
final class Cartoon {
    private Cartoon() {}

    static Bitmap make(Bitmap source, int look, int strength) {
        Bitmap src = Fx.fitInside(source, 1400);
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        float[] grey = new float[w * h];
        for (int i = 0; i < px.length; i++) grey[i] = .299f * (px[i] >> 16 & 255) + .587f * (px[i] >> 8 & 255) + .114f * (px[i] & 255);
        float unit = Math.max(1, Math.max(w, h) / 700f);
        int[] out = new int[w * h];
        if (look == 2) {                                             // pencil: grey divided by its own blurred negative
            float[] soft = new float[w * h];
            for (int i = 0; i < soft.length; i++) soft[i] = 255 - grey[i];
            int r = Math.round(unit * (3 + strength / 8f));
            AiRun.blur(soft, w, h, r);
            AiRun.blur(soft, w, h, r);
            for (int i = 0; i < px.length; i++) {
                float v = Math.min(255, grey[i] * 255 / Math.max(1, 255 - soft[i]));
                v = 255 * (float) Math.pow(v / 255, 1.6);
                int g = Math.round(v);
                out[i] = (px[i] & 0xFF000000) | g << 16 | g << 8 | g;
            }
        } else {
            float[] near = grey.clone(), wide = grey.clone();
            AiRun.blur(near, w, h, Math.max(1, Math.round(unit)));
            AiRun.blur(wide, w, h, Math.round(unit * 4));
            int[] flat = look == 0 ? smooth(px, w, h, Math.round(unit * 2)) : null;
            float depth = .4f + strength / 60f;
            for (int i = 0; i < px.length; i++) {
                float line = Math.max(0, Math.min(1, (wide[i] - near[i] - 3) / 9f * depth));
                if (look == 1) {
                    int g = Math.round(255 * (1 - line));
                    out[i] = (px[i] & 0xFF000000) | g << 16 | g << 8 | g;
                } else {
                    int p = flat[i];
                    float y = .299f * (p >> 16 & 255) + .587f * (p >> 8 & 255) + .114f * (p & 255);
                    float step = 255 / 6f, level = (float) Math.floor(y / step) + .5f, frac = y / step - (float) Math.floor(y / step);
                    float soft = frac < .15f ? frac / .15f * .5f + .5f : 1;
                    float target = (level * step) * soft + y * (1 - soft);
                    float k = target / Math.max(1, y), keep = 1 - line * .9f;
                    int r = channel(p >> 16 & 255, y, k, keep), g = channel(p >> 8 & 255, y, k, keep), b = channel(p & 255, y, k, keep);
                    out[i] = (px[i] & 0xFF000000) | r << 16 | g << 8 | b;
                }
            }
        }
        Bitmap made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        made.setPixels(out, 0, w, 0, 0, w, h);
        return made;
    }

    private static int channel(int c, float y, float k, float keep) {
        float rich = y + (c - y) * 1.3f;                              // a little more colour
        return Math.max(0, Math.min(255, Math.round(rich * k * keep)));
    }

    /** Evens out areas while edges stay: only neighbours of a close colour are averaged, three times over. */
    private static int[] smooth(int[] px, int w, int h, int gap) {
        int[] from = px.clone(), to = new int[px.length];
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int c = from[y * w + x], r = 0, g = 0, b = 0, n = 0;
                    for (int j = -2; j <= 2; j++)
                        for (int i = -2; i <= 2; i++) {
                            int q = from[Math.max(0, Math.min(h - 1, y + j * gap)) * w + Math.max(0, Math.min(w - 1, x + i * gap))];
                            if (Math.abs((q >> 16 & 255) - (c >> 16 & 255)) + Math.abs((q >> 8 & 255) - (c >> 8 & 255)) + Math.abs((q & 255) - (c & 255)) < 70) {
                                r += q >> 16 & 255;
                                g += q >> 8 & 255;
                                b += q & 255;
                                n++;
                            }
                        }
                    to[y * w + x] = n == 0 ? c : (c & 0xFF000000) | (r / n) << 16 | (g / n) << 8 | b / n;
                }
            int[] swap = from; from = to; to = swap;
        }
        return from;
    }
}
