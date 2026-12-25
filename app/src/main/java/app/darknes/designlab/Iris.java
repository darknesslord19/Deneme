package app.darknes.designlab;

/** Recolours an iris inside a circle, keeping its texture, the pupil, the catch-light and the white of the eye. */
final class Iris {
    /** out receives the new pixels of the circle's area; src is left alone. erased pixels are skipped. */
    static void tint(int[] src, int[] out, byte[] erased, int w, int h,
                     float cx, float cy, float r, int color, float strength, float light) {
        int x0 = Math.max(0, (int) (cx - r)), x1 = Math.min(w - 1, (int) Math.ceil(cx + r));
        int y0 = Math.max(0, (int) (cy - r)), y1 = Math.min(h - 1, (int) Math.ceil(cy + r));
        // the iris' own middle brightness, taken from the ring between pupil and rim
        int[] hist = new int[256];
        int n = 0;
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                double d = Math.hypot(x - cx, y - cy) / r;
                if (d > .35 && d < .8) { hist[(int) lum(src[y * w + x])]++; n++; }
            }
        int mid = 0;
        for (int sum = 0; mid < 255 && (sum += hist[mid]) < n / 2; ) mid++;
        float cr = color >> 16 & 255, cg = color >> 8 & 255, cb = color & 255;
        float cl = .3f * cr + .59f * cg + .11f * cb;
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                int i = y * w + x;
                if (erased != null && erased[i] != 0) continue;
                float d = (float) Math.hypot(x - cx, y - cy) / r;
                if (d >= 1) continue;
                int p = src[i];
                float l = lum(p);
                float k = strength * ramp(1 - d, 0, .22f)                 // soft rim
                        * (.25f + .75f * ramp(d, .2f, .42f))             // the pupil stays dark
                        * ramp(l, 12, 45)
                        * (1 - ramp(l, mid + 55, mid + 105));            // white of the eye, lid and catch-light
                if (k <= 0) continue;
                float to = l + (255 - l) * light * .45f;
                float shift = to - cl;
                float nr = cr + shift, ng = cg + shift, nb = cb + shift;
                float lo = Math.min(nr, Math.min(ng, nb)), hi = Math.max(nr, Math.max(ng, nb));
                if (lo < 0) { float f = to / (to - lo); nr = to + (nr - to) * f; ng = to + (ng - to) * f; nb = to + (nb - to) * f; }
                if (hi > 255) { float f = (255 - to) / (hi - to); nr = to + (nr - to) * f; ng = to + (ng - to) * f; nb = to + (nb - to) * f; }
                int q = out[i];
                out[i] = p & 0xFF000000
                        | mix(q >> 16 & 255, nr, k) << 16
                        | mix(q >> 8 & 255, ng, k) << 8
                        | mix(q & 255, nb, k);
            }
    }

    private static int mix(int a, float b, float k) {
        return Math.max(0, Math.min(255, Math.round(a + (b - a) * k)));
    }

    private static float lum(int p) {
        return .3f * (p >> 16 & 255) + .59f * (p >> 8 & 255) + .11f * (p & 255);
    }

    private static float ramp(float v, float a, float b) {
        float t = Math.max(0, Math.min(1, (v - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }
}
