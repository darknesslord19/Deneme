package app.darknes.designlab;

/** Colour to hue, saturation, lightness and back. */
final class ColorUtils {
    static void hsl(int color, float[] out) {
        float r = (color >> 16 & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f;
        float high = Math.max(r, Math.max(g, b)), low = Math.min(r, Math.min(g, b)), d = high - low, l = (high + low) / 2;
        float h = d == 0 ? 0 : high == r ? ((g - b) / d + 6) % 6 : high == g ? (b - r) / d + 2 : (r - g) / d + 4;
        out[0] = h * 60;
        out[1] = d == 0 ? 0 : d / (1 - Math.abs(2 * l - 1));
        out[2] = l;
    }

    static int color(int alpha, float h, float s, float l) {
        float a = s * Math.min(l, 1 - l);
        int out = alpha << 24;
        float[] shift = {0, 8, 4};
        for (int i = 0; i < 3; i++) {
            float k = (shift[i] + h / 30) % 12;
            float v = l - a * Math.max(-1, Math.min(1, Math.min(k - 3, 9 - k)));
            out |= Math.round(Math.max(0, Math.min(1, v)) * 255) << (16 - 8 * i);
        }
        return out;
    }

    /** The colour greyed and deepened, for the solid bar of a preview. */
    static int mix(int c) {
        float[] h = new float[3];
        hsl(c, h);
        return color(255, h[0], h[1] * .35f, .33f);
    }
}
