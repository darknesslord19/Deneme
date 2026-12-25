package app.darknes.designlab;

/** Puts a repeating pattern on cloth in a photo: it bends with the folds and keeps their shade. No Android here. */
final class Fabric {
    // settings, by index
    static final int SIZE = 0, ANGLE = 1, WRAP = 2, SHADE = 3, GLINT = 4, OPACITY = 5, MOVE_X = 6, MOVE_Y = 7;

    static int[] defaults() { return new int[]{45, 0, 45, 65, 30, 100, 0, 0}; }

    final int w, h;
    private final int[] base;
    private final float[] fine, soft;        // brightness: barely blurred for shade, well blurred for bending

    Fabric(int[] base, int w, int h) {
        this.base = base;
        this.w = w;
        this.h = h;
        float[] lum = new float[w * h];
        for (int i = 0; i < lum.length; i++) {
            int p = base[i];
            lum[i] = ((p >> 16) & 255) * .3f + ((p >> 8) & 255) * .59f + (p & 255) * .11f;
        }
        fine = blur(lum, 1, 1);
        soft = blur(lum, Math.max(2, Math.max(w, h) / 160), 3);
    }

    private float[] blur(float[] in, int r, int passes) {
        float[] a = in.clone(), b = new float[w * h];
        for (int pass = 0; pass < passes; pass++) {
            for (int y = 0; y < h; y++) {
                float sum = 0;
                for (int x = -r; x <= r; x++) sum += a[y * w + Math.max(0, Math.min(w - 1, x))];
                for (int x = 0; x < w; x++) {
                    b[y * w + x] = sum / (2 * r + 1);
                    sum += a[y * w + Math.min(w - 1, x + r + 1)] - a[y * w + Math.max(0, x - r)];
                }
            }
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int y = -r; y <= r; y++) sum += b[Math.max(0, Math.min(h - 1, y)) * w + x];
                for (int y = 0; y < h; y++) {
                    a[y * w + x] = sum / (2 * r + 1);
                    sum += b[Math.min(h - 1, y + r + 1) * w + x] - b[Math.max(0, y - r) * w + x];
                }
            }
        }
        return a;
    }

    /** Writes the dressed pixels into out (transparent outside the mask). */
    void render(byte[] mask, int[] pattern, int pw, int ph, int[] o, int[] out) {
        int[] histogram = new int[256];
        double total = 0;
        int count = 0;
        for (int i = 0; i < mask.length; i++)
            if ((mask[i] & 255) > 127) {
                histogram[(int) Math.min(255, fine[i])]++;
                total += soft[i];
                count++;
            }
        if (count == 0) {
            java.util.Arrays.fill(out, 0);
            return;
        }
        // the lit part of the cloth: the pattern keeps its own colours there
        int ref = 255;
        for (int left = count / 8; ref > 40 && left > histogram[ref]; ref--) left -= histogram[ref];
        float mean = (float) (total / count);

        float tile = Math.max(8, Math.max(w, h) * o[SIZE] / 100f);
        float step = pw / tile;                                     // pattern pixels per picture pixel
        double turn = Math.toRadians(o[ANGLE]);
        float cos = (float) Math.cos(turn) * step, sin = (float) Math.sin(turn) * step;
        float bend = o[WRAP] / 100f * Math.max(w, h) * .09f / 128f;
        float shade = o[SHADE] / 100f * 1.5f, glint = o[GLINT] / 100f, opacity = o[OPACITY] / 100f;

        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int i = y * w + x, m = mask[i] & 255;
                if (m == 0) { out[i] = 0; continue; }
                float push = (soft[i] - mean) * bend;
                float px = x + push - o[MOVE_X], py = y + push - o[MOVE_Y];
                float u = px * cos + py * sin, v = -px * sin + py * cos;
                int color = sample(pattern, pw, ph, u, v);
                float light = (float) Math.pow(Math.max(1, fine[i]) / ref, shade);
                light = Math.min(1.1f, light);
                float r = ((color >> 16) & 255) * light, g = ((color >> 8) & 255) * light, b = (color & 255) * light;
                int under = base[i];
                float shine = Math.max(0, Math.min(1, (fine[i] - ref) / (256f - ref + 6))) * glint;
                float keep = 1 - opacity * (1 - shine);
                r = r * (1 - keep) + ((under >> 16) & 255) * keep;
                g = g * (1 - keep) + ((under >> 8) & 255) * keep;
                b = b * (1 - keep) + (under & 255) * keep;
                out[i] = m << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
            }
    }

    private static int clamp(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    /** Bilinear, repeating. */
    private static int sample(int[] p, int w, int h, float u, float v) {
        int x = (int) Math.floor(u), y = (int) Math.floor(v);
        float fx = u - x, fy = v - y;
        int x0 = Math.floorMod(x, w), x1 = x0 + 1 == w ? 0 : x0 + 1, y0 = Math.floorMod(y, h), y1 = y0 + 1 == h ? 0 : y0 + 1;
        int a = p[y0 * w + x0], b = p[y0 * w + x1], c = p[y1 * w + x0], d = p[y1 * w + x1];
        int out = 0;
        for (int s = 0; s <= 16; s += 8) {
            float top = ((a >> s) & 255) * (1 - fx) + ((b >> s) & 255) * fx;
            float low = ((c >> s) & 255) * (1 - fx) + ((d >> s) & 255) * fx;
            out |= (int) (top * (1 - fy) + low * fy) << s;
        }
        return out;
    }

    /**
     * Adds to the mask the cloth around a point: the area grows until it meets an edge, a different hue,
     * or a brightness far from where it started.
     */
    void select(byte[] mask, int x, int y, int tolerance) {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        if (smooth == null) smooth = new float[][]{channel(16), channel(8), channel(0)};
        float[] r = smooth[0], g = smooth[1], b = smooth[2];
        int seed = y * w + x;
        // judge by the lit cloth around the tap, so that a tap inside a fold means the same as one beside it
        int reach = Math.max(4, Math.max(w, h) / 45), count = 0;
        float[] around = new float[(2 * reach + 1) * (2 * reach + 1)];
        float own = (r[seed] + g[seed] + b[seed]) / 3, red = r[seed] - own, blue = b[seed] - own;
        for (int v = Math.max(0, y - reach); v <= Math.min(h - 1, y + reach); v++)
            for (int u = Math.max(0, x - reach); u <= Math.min(w - 1, x + reach); u++) {
                int i = v * w + u;
                float l = (r[i] + g[i] + b[i]) / 3;
                if (Math.abs(r[i] - l - red) < 14 && Math.abs(b[i] - l - blue) < 14) around[count++] = l;
            }
        java.util.Arrays.sort(around, 0, count);
        float light = count == 0 ? own : around[count * 4 / 5];
        light = Math.min(light, own + 12 + tolerance);                // the tapped spot itself always counts
        float step = 3 + tolerance * .2f, hue = 4 + tolerance * .35f, darker = 22 + tolerance * 1.2f;
        boolean[] seen = new boolean[w * h];
        int[] stack = new int[w * h];
        int n = 0;
        stack[n++] = seed;
        seen[seed] = true;
        while (n > 0) {
            int i = stack[--n];
            mask[i] = (byte) 255;
            int cx = i % w, cy = i / w;
            for (int k = 0; k < 4; k++) {
                int u = cx + (k == 0 ? 1 : k == 1 ? -1 : 0), v = cy + (k == 2 ? 1 : k == 3 ? -1 : 0);
                if (u < 0 || v < 0 || u >= w || v >= h) continue;
                int j = v * w + u;
                if (seen[j]) continue;
                float jump = Math.max(Math.abs(r[j] - r[i]), Math.max(Math.abs(g[j] - g[i]), Math.abs(b[j] - b[i])));
                if (jump > step) continue;
                float l = (r[j] + g[j] + b[j]) / 3;
                if (Math.abs(r[j] - l - red) > hue || Math.abs(b[j] - l - blue) > hue || light - l > darker) continue;
                seen[j] = true;
                stack[n++] = j;
            }
        }
    }

    private float[][] smooth;

    private float[] channel(int shift) {
        float[] c = new float[w * h];
        for (int i = 0; i < c.length; i++) c[i] = (base[i] >> shift) & 255;
        return blur(c, 1, 1);
    }

    // ---------- ready patterns ----------

    static final String[] PATTERNS = {"Çiçekli", "Puantiye", "Çizgili", "Ekose", "Baklava"};
    static final int TILE = 320;

    static int[] pattern(int kind) {
        int[] p = new int[TILE * TILE];
        for (int y = 0; y < TILE; y++)
            for (int x = 0; x < TILE; x++) {
                int r = 0, g = 0, b = 0;
                for (int s = 0; s < 4; s++) {                // four samples per pixel for smooth edges
                    int c = colour(kind, x + .25f + .5f * (s & 1), y + .25f + .5f * (s >> 1));
                    r += (c >> 16) & 255; g += (c >> 8) & 255; b += c & 255;
                }
                p[y * TILE + x] = 0xFF000000 | (r / 4) << 16 | (g / 4) << 8 | b / 4;
            }
        return p;
    }

    private static int colour(int kind, float x, float y) {
        if (kind == 1) {
            float u = x % 80 - 40, v = y % 80 - 40, u2 = (x + 40) % 80 - 40, v2 = (y + 40) % 80 - 40;
            return Math.min(u * u + v * v, u2 * u2 + v2 * v2) < 144 ? 0xFFF7F3EA : 0xFF9E2B3F;
        }
        if (kind == 2) {
            float t = x % 80;
            return t < 34 ? 0xFF1F4E79 : t < 40 || t >= 74 ? 0xFFE8B84B : 0xFFF4F1E8;
        }
        if (kind == 3) {
            boolean a = x % 160 < 70, b = y % 160 < 70;
            if (x % 80 > 36 && x % 80 < 41 || y % 80 > 36 && y % 80 < 41) return 0xFFF2D27A;
            return a && b ? 0xFF16352A : a || b ? 0xFF2F6B52 : 0xFFB9D3BE;
        }
        if (kind == 4) {
            float u = Math.abs((x % 80) - 40), v = Math.abs((y % 80) - 40), d = u + v;
            return d < 20 ? 0xFFD98E32 : d < 40 ? 0xFF3A2E5C : d < 44 ? 0xFFF2E8D5 : 0xFF6A5A96;
        }
        // flowers on cream
        float[][] blooms = {{70, 80, 52, 0}, {232, 50, 34, 1}, {200, 210, 58, 1}, {50, 248, 36, 0}, {292, 148, 28, 0}, {128, 165, 14, 2}, {140, 290, 22, 1}, {270, 290, 14, 2}, {150, 30, 12, 2}};
        for (float[] f : blooms) {
            float dx = x - f[0], dy = y - f[1];
            if (dx > TILE / 2) dx -= TILE; else if (dx < -TILE / 2) dx += TILE;
            if (dy > TILE / 2) dy -= TILE; else if (dy < -TILE / 2) dy += TILE;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d > f[2]) continue;
            if (d < f[2] * .22f) return f[3] == 2 ? 0xFF1E3A66 : 0xFFD29B35;
            float petal = f[2] * (.62f + .38f * (float) Math.pow(Math.abs(Math.cos(Math.atan2(dy, dx) * 2.5 + f[0])), .6));
            if (d <= petal) return f[3] == 0 ? 0xFF6FA8CF : f[3] == 1 ? 0xFF24508F : 0xFFD29B35;
        }
        float[][] leaves = {{150, 100, 30, 10, .7f}, {110, 232, 34, 11, -.9f}, {262, 110, 26, 9, -.5f}, {24, 160, 30, 10, 1.3f}, {210, 120, 24, 8, 1.9f}, {300, 240, 30, 10, .2f}, {30, 20, 26, 9, -1.2f}};
        for (float[] f : leaves) {
            float dx = x - f[0], dy = y - f[1];
            if (dx > TILE / 2) dx -= TILE; else if (dx < -TILE / 2) dx += TILE;
            if (dy > TILE / 2) dy -= TILE; else if (dy < -TILE / 2) dy += TILE;
            float u = dx * (float) Math.cos(f[4]) + dy * (float) Math.sin(f[4]), v = -dx * (float) Math.sin(f[4]) + dy * (float) Math.cos(f[4]);
            if (u * u / (f[2] * f[2]) + v * v / (f[3] * f[3]) < 1) return Math.abs(v) < 1.2f ? 0xFFF6EFDC : 0xFF1F3F6E;
        }
        return 0xFFF6EFDC;
    }
}
