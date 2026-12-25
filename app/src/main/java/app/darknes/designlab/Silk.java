package app.darknes.designlab;

/** Procedural silk, satin folds and waves; plain Java. */
final class Silk {
    static final String[] LOOKS = {"Kıvrım", "Saten", "Dalga"};
    static final String[] GRADIENT_NAMES = {"Yok", "Altın", "Gümüş", "Krom", "Bakır", "Gökkuşağı", "Gece"};
    static final int[][] GRADIENTS = {
            null,
            {0xFF6B4A0E, 0xFFC99A35, 0xFFF7E27E, 0xFFB0801F, 0xFFFFF2B8, 0xFF8A651A},
            {0xFF8D949C, 0xFFE9EDF2, 0xFFAEB4BC, 0xFFFFFFFF, 0xFF8A9098},
            {0xFF111317, 0xFFFFFFFF, 0xFF4A5662, 0xFFCFE4F7, 0xFF20242A},
            {0xFF5A2710, 0xFFD98B5F, 0xFF9A4A24, 0xFFF4BE97, 0xFF6E3015},
            {0xFFFF2D2D, 0xFFFFA012, 0xFFFFE438, 0xFF2FC76A, 0xFF2D8CFF, 0xFF8B3DF0},
            {0xFF0B0B25, 0xFF3A1C71, 0xFFB5387A, 0xFF1D2671, 0xFF07071A}};
    /** name, paper, light, second light, look, gradient */
    static final Object[][] PRESETS = {
            {"Mavi kağıt", 0xFF1E4DB0, 0xFFA9C4F5, 0xFF4FC3D9, 2, 0}, {"Kutup ışığı", 0xFF060A2A, 0xFF35D0A5, 0xFF7B4DFF, 0, 0},
            {"Gün batımı", 0xFF7A1A5C, 0xFFFF9A5A, 0xFFFFD7A0, 1, 0}, {"Tavus", 0xFF06302E, 0xFF1FB8A0, 0xFFE3D34B, 0, 0},
            {"Pamuk şeker", 0xFFC98BD9, 0xFFFFD1E8, 0xFF9AD5FF, 2, 0}, {"Derin deniz", 0xFF06405C, 0xFF38B6C9, 0xFFB9F0F2, 2, 0},
            {"Altın", 0xFF7A1A5C, 0xFFFFF1D6, 0xFFFFFFFF, 1, 1}};

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFF) / 16777215f;
    }

    private static float noise(float x, float y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float fx = x - xi, fy = y - yi, ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
        float a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
        return a + (b - a) * ux + (c - a + (a - b - c + d) * ux) * uy;
    }

    private static int mix(int a, int b, float k) {
        k = k < 0 ? 0 : k > 1 ? 1 : k;
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * k);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * k);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * k);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static int along(int[] stops, float t) {
        t = (t < 0 ? 0 : t > 1 ? 1 : t) * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) t);
        return mix(stops[i], stops[i + 1], t - i);
    }

    static int[] render(int size, int look, int paper, int light, int second, int[] gradient, int seed, float folds) {
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                float u = x / (float) size * folds, v = y / (float) size * folds;
                // bend space twice so the folds flow into each other
                float wx = noise(u, v, seed) * 2 + noise(u * 2, v * 2, seed + 1);
                float wy = noise(u + 5, v + 2, seed + 2) * 2 + noise(u * 2 + 3, v * 2 + 7, seed + 3);
                float s;
                if (look == 0) s = (float) Math.sin((u + wx * 1.3f) * 3 + (v + wy) * 2);
                else if (look == 1) s = noise(u + wx, v * .7f + wy, seed + 4) * 2 - 1 + .5f * (float) Math.sin((u + v + wx) * 2.2f);
                else s = (float) Math.sin((v + .35f * (float) Math.sin(u * 2 + wx) + wy * .15f) * 7);
                s = Math.max(-1, Math.min(1, s));
                float sheen = noise(u * 1.5f + wy, v * 1.5f + wx, seed + 9);
                int c;
                if (gradient != null) {
                    c = along(gradient, .5f + .38f * s + (sheen - .5f) * .5f);
                    c = mix(c, light, Math.max(0, s - .75f) * 1.6f);
                } else {
                    c = mix(paper, light, (float) Math.pow(Math.max(0, s), 2) * .9f);
                    c = mix(c, second, (float) Math.pow(Math.max(0, -s), 3) * sheen);
                    c = mix(c, 0xFF000000, Math.max(0, .5f - sheen) * .35f * (1 - Math.max(0, s)));
                }
                px[y * size + x] = c;
            }
        return px;
    }
}
