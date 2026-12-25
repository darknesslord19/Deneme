package app.darknes.designlab;

import android.graphics.*;
import java.util.Random;

/** Ready surfaces for lettering, drawn by code. */
final class Textures {
    static final String[] NAMES = {"Altın folyo", "Rose gold", "Fırçalanmış çelik", "Krom", "Bakır", "Ahşap", "Deri", "Kot", "Pas", "Galaksi", "Holografik", "Lav"};

    static Bitmap make(int kind) {
        int size = 384;
        int[][] tones = {{0xFF9C7420, 0xFFFFF0A8, 0xFFC9A038}, {0xFFA8645C, 0xFFFFD9CE, 0xFFC98A7E}, {0xFF8D9398, 0xFFE9EDF0, 0xFFB4BABF},
                {0xFF23272B, 0xFFFFFFFF, 0xFF7A848D}, {0xFF6E3214, 0xFFF0AE7C, 0xFFA85A30}, {0xFF5A3418, 0xFFB57A45, 0xFF81502A},
                {0xFF3E2314, 0xFF8A5533, 0xFF5E371F}, {0xFF1C2C52, 0xFF5B74A8, 0xFF2F457A}, {0xFF4A1E0C, 0xFFD97722, 0xFF8A3A12},
                {0xFF0B0724, 0xFF8E3FC4, 0xFF2B1B6B}, {0xFF6FE7E0, 0xFFFF9BE0, 0xFFFFF28A}, {0xFF3A0500, 0xFFFFC21A, 0xFFD6300A}};
        float[][] grid = new float[65][65];
        Random r = new Random(kind * 31 + 5);
        for (float[] row : grid) for (int i = 0; i < row.length; i++) row[i] = r.nextFloat();
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                float u = x / (float) size, v = y / (float) size;
                float n = noise(grid, u * 6, v * 6) * .6f + noise(grid, u * 17, v * 17) * .4f;
                float t;
                if (kind == 2) t = noise(grid, u * 2, v * 60) * .8f + .1f;                              // brushed
                else if (kind == 3) t = (float) (.5 + .5 * Math.sin(v * 14 + n * 9));                  // chrome
                else if (kind == 5) t = (float) (.5 + .5 * Math.sin((u + noise(grid, u * 3, v * .8f) * .25f) * 70));
                else if (kind == 7) t = ((x + y) % 6 < 3 ? .65f : .25f) + (r.nextFloat() - .5f) * .35f;
                else if (kind == 6) t = noise(grid, u * 40, v * 40);
                else if (kind == 10) t = (u + v + n) % 1;
                else if (kind == 11 || kind == 8) t = (n - .5f) * 2.4f + .5f;
                else t = (float) (.5 + .5 * Math.sin((u + v) * 9 + n * 6));                            // foils
                t = Math.max(0, Math.min(1, t));
                int[] c = tones[kind];
                int col = kind == 10 ? (t < .33f ? mix(c[0], c[1], t * 3) : t < .66f ? mix(c[1], c[2], t * 3 - 1) : mix(c[2], c[0], t * 3 - 2))
                        : t < .5f ? mix(c[0], c[2], t * 2) : mix(c[2], c[1], t * 2 - 1);
                if (kind == 9 && r.nextInt(240) == 0) col = 0xFFFFFFFF;
                px[y * size + x] = col;
            }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888);
    }

    private static float noise(float[][] g, float x, float y) {
        int x0 = (int) x, y0 = (int) y;
        float fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = g[y0 & 63][x0 & 63], b = g[y0 & 63][(x0 & 63) + 1], c = g[(y0 & 63) + 1][x0 & 63], d = g[(y0 & 63) + 1][(x0 & 63) + 1];
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    private static int mix(int a, int b, float t) {
        int out = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) out |= (int) ((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return out;
    }
}
