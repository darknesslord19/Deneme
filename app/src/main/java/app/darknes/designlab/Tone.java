package app.darknes.designlab;

import java.util.Random;

/** Photo adjustments, colour tools, ready looks and effects on plain ARGB arrays. Sizes are relative,
 *  so a small preview and the full picture look the same. */
final class Tone {
    static final int EXPOSURE = 0, BRIGHTNESS = 1, CONTRAST = 2, HIGHLIGHTS = 3, SHADOWS = 4, SATURATION = 5,
            TEMPERATURE = 6, TINT = 7, HUE = 8, CLARITY = 9, SHARPNESS = 10, FADE = 11, VIGNETTE = 12, GRAIN = 13;
    static final String[] ADJUST = {"Pozlama", "Parlaklık", "Kontrast", "Aydınlık alanlar", "Gölgeler", "Doygunluk",
            "Sıcaklık", "Tint (yeşil / mor)", "Renk tonu", "Netlik (Clarity)", "Keskinlik", "Solukluk", "Vinyet", "Gren"};
    static final int[] LOW = {-100, -100, -100, -100, -100, -100, -100, -100, -180, -100, 0, 0, -100, 0};
    static final int[] HIGH = {100, 100, 100, 100, 100, 100, 100, 100, 180, 100, 100, 100, 100, 100};

    static final String[] BANDS = {"Kırmızı", "Turuncu", "Sarı", "Yeşil", "Camgöbeği", "Mavi", "Mor", "Pembe"};
    private static final float[] CENTRE = {0, 30, 55, 115, 180, 225, 275, 325};

    static final String[] LOOKS = {"Sinematik", "Dark", "Moody", "Portre", "Manzara", "Vintage", "Sıcak", "Soğuk",
            "Siyah Beyaz", "Cyberpunk", "Golden Hour", "Film", "Lüks", "Mat", "Soft Light", "HDR"};

    static final String[] EFFECTS = {"Gaussian Blur", "Hareket bulanıklığı", "Işıltı", "Neon", "HDR", "Vintage", "Retro",
            "Sepya", "Siyah beyaz", "Glitch", "RGB Split", "Renk sapması", "Lens Flare", "Işık sızıntısı", "Bokeh",
            "Double Exposure"};
    static final int BLUR = 0, MOTION = 1, GLOW = 2, NEON = 3, HDR = 4, OLD = 5, RETRO = 6, SEPIA = 7, MONO = 8,
            GLITCH = 9, SPLIT = 10, ABERRATION = 11, FLARE = 12, LEAK = 13, BOKEH = 14, DOUBLE = 15;

    /** Everything that can be turned; a new one changes nothing. */
    static final class State {
        int[] adj = new int[ADJUST.length];
        float[][][] curves = {line(), line(), line(), line()};     // all, red, green, blue: points {x, y} 0..1
        int[][] hsl = new int[8][3];                              // hue, saturation, lightness per band
        int[][] selective = new int[8][4];                        // cyan, magenta, yellow, black per band
        int[][] balance = new int[3][3];                          // shadows, mids, lights × r, g, b
        int[] channels = new int[3];
        float[] white = {1, 1, 1};
        int[] map;                                                // gradient map colours, dark to light
        int mapAmount = 100;
        float[] match;                                            // mean and spread of another picture
        int matchAmount = 80;
        float[] lut;                                              // size³ × rgb
        int lutSize, lutAmount = 100;
        int look = -1, lookAmount = 100;
        int effect = -1, amount = 60, angle = 0;
        float x = .72f, y = .25f;                                 // where the flare sits
        int[] second;                                             // same size as the picture
        boolean auto;

        State copy() {
            State s = new State();
            s.adj = adj.clone();
            for (int i = 0; i < 4; i++) {
                s.curves[i] = new float[curves[i].length][];
                for (int k = 0; k < curves[i].length; k++) s.curves[i][k] = curves[i][k].clone();
            }
            for (int i = 0; i < 8; i++) { s.hsl[i] = hsl[i].clone(); s.selective[i] = selective[i].clone(); }
            for (int i = 0; i < 3; i++) s.balance[i] = balance[i].clone();
            s.channels = channels.clone();
            s.white = white.clone();
            s.map = map; s.mapAmount = mapAmount; s.match = match; s.matchAmount = matchAmount;
            s.lut = lut; s.lutSize = lutSize; s.lutAmount = lutAmount;
            s.look = look; s.lookAmount = lookAmount; s.effect = effect; s.amount = amount; s.angle = angle;
            s.x = x; s.y = y; s.second = second; s.auto = auto;
            return s;
        }
    }

    static float[][] line() { return new float[][]{{0, 0}, {1, 1}}; }

    static int[] apply(int[] src, int w, int h, State s) {
        int[] px = src.clone();
        if (s.auto) auto(px);
        adjust(px, w, h, s.adj);
        colour(px, s);
        if (s.look >= 0) look(px, w, h, s.look, s.lookAmount / 100f);
        if (s.effect >= 0) px = effect(px, w, h, s);
        finish(px, w, h, s.adj);
        for (int i = 0; i < px.length; i++) px[i] = px[i] & 0x00FFFFFF | src[i] & 0xFF000000;
        return px;
    }

    // ---------- light and colour ----------

    private static void adjust(int[] px, int w, int h, int[] a) {
        float gain = (float) Math.pow(2, a[EXPOSURE] / 60.0);
        float contrast = a[CONTRAST] >= 0 ? 1 + a[CONTRAST] / 80f : 1 + a[CONTRAST] / 140f;
        float fade = a[FADE] / 100f;
        float[] curve = new float[256];
        for (int i = 0; i < 256; i++) {
            float v = i / 255f;
            if (a[EXPOSURE] > 0) v = 1 - (float) Math.pow(1 - v, gain);       // bright parts roll off, not clip
            else v *= gain;
            v += a[BRIGHTNESS] / 250f;
            v = (v - .5f) * contrast + .5f;
            v = clamp01(v);
            curve[i] = (v * (1 - .28f * fade) + .14f * fade) * 255;
        }
        float warm = a[TEMPERATURE] / 100f, tint = a[TINT] / 100f;
        float[] k = {curve.length > 0 ? 1 + .22f * warm + .08f * tint : 1, 1 - .16f * tint, 1 - .22f * warm + .08f * tint};
        float high = a[HIGHLIGHTS] / 100f, low = a[SHADOWS] / 100f, sat = 1 + a[SATURATION] / 100f;
        float cos = (float) Math.cos(Math.toRadians(a[HUE])), sin = (float) Math.sin(Math.toRadians(a[HUE]));
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float r = curve[p >> 16 & 255] * k[0], g = curve[p >> 8 & 255] * k[1], b = curve[p & 255] * k[2];
            float l = .299f * r + .587f * g + .114f * b, v = clamp01(l / 255);
            if (high != 0 || low != 0) {
                float lift = low * 90 * (1 - v) * (1 - v) * (.3f + v) * 1.6f + high * 90 * v * v * (1.3f - v) * 1.6f;
                r += lift; g += lift; b += lift;
                l += lift;
            }
            if (a[HUE] != 0) {                    // turn the colour around the grey axis
                float u = -.147f * r - .289f * g + .436f * b, q = .615f * r - .515f * g - .1f * b;
                float nu = u * cos - q * sin, nq = u * sin + q * cos;
                r = l + 1.14f * nq; g = l - .395f * nu - .581f * nq; b = l + 2.032f * nu;
            }
            if (sat != 1) { r = l + (r - l) * sat; g = l + (g - l) * sat; b = l + (b - l) * sat; }
            px[i] = p & 0xFF000000 | rgb(r, g, b);
        }
        if (a[CLARITY] != 0) unsharp(px, w, h, Math.max(2, Math.max(w, h) / 60), a[CLARITY] / 110f, true);
        if (a[SHARPNESS] != 0) unsharp(px, w, h, Math.max(1, Math.max(w, h) / 900), a[SHARPNESS] / 45f, false);
    }

    /** Vignette and grain come last so that looks do not wash them out. */
    private static void finish(int[] px, int w, int h, int[] a) {
        if (a[VIGNETTE] != 0) vignette(px, w, h, a[VIGNETTE] / 100f);
        if (a[GRAIN] != 0) grain(px, w, h, a[GRAIN] / 100f);
    }

    static void vignette(int[] px, int w, int h, float k) {
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float dx = (x - w / 2f) / (w / 2f), dy = (y - h / 2f) / (h / 2f);
                float d = clamp01(((float) Math.sqrt(dx * dx + dy * dy) - .45f) / .85f);
                if (d == 0) continue;
                d = d * d * (3 - 2 * d) * Math.abs(k);
                int i = y * w + x, p = px[i];
                px[i] = p & 0xFF000000 | mix(p, k > 0 ? 0 : 0xFFFFFF, d * .85f);
            }
    }

    static void grain(int[] px, int w, int h, float k) {
        int cell = Math.max(1, Math.max(w, h) / 1100);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float n = (noise(x / cell, y / cell) - .5f) * 90 * k;
                int i = y * w + x, p = px[i];
                px[i] = p & 0xFF000000 | rgb((p >> 16 & 255) + n, (p >> 8 & 255) + n, (p & 255) + n);
            }
    }

    private static float noise(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65535f;
    }

    private static void colour(int[] px, State s) {
        boolean bands = false, chosen = false, balance = false;
        for (int[] b : s.hsl) bands |= (b[0] | b[1] | b[2]) != 0;
        for (int[] b : s.selective) chosen |= (b[0] | b[1] | b[2] | b[3]) != 0;
        for (int[] b : s.balance) balance |= (b[0] | b[1] | b[2]) != 0;
        float[] all = curve(s.curves[0]);
        float[][] own = {curve(s.curves[1]), curve(s.curves[2]), curve(s.curves[3])};
        int[][] table = new int[3][256];
        for (int c = 0; c < 3; c++)
            for (int i = 0; i < 256; i++) {
                float v = clamp01(i / 255f * s.white[c] * (1 + s.channels[c] / 100f));
                v = own[c][Math.round(all[Math.round(v * 255)] * 255)];
                table[c][i] = Math.round(v * 255);
            }
        float[] hsv = new float[3];
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float r = table[0][p >> 16 & 255], g = table[1][p >> 8 & 255], b = table[2][p & 255];
            if (balance) {
                float v = (.299f * r + .587f * g + .114f * b) / 255;
                float dark = (1 - v) * (1 - v), light = v * v, mid = 4 * v * (1 - v);
                r += .6f * (s.balance[0][0] * dark + s.balance[1][0] * mid + s.balance[2][0] * light);
                g += .6f * (s.balance[0][1] * dark + s.balance[1][1] * mid + s.balance[2][1] * light);
                b += .6f * (s.balance[0][2] * dark + s.balance[1][2] * mid + s.balance[2][2] * light);
            }
            if (bands || chosen) {
                toHsv(r, g, b, hsv);
                float grey = clamp01(hsv[1] * 4);           // greys belong to no colour
                float hue = 0, sat = 0, val = 0, cy = 0, ma = 0, ye = 0, bk = 0;
                for (int k = 0; k < 8; k++) {
                    float weight = weight(hsv[0], k) * grey;
                    if (weight == 0) continue;
                    hue += s.hsl[k][0] * weight; sat += s.hsl[k][1] * weight; val += s.hsl[k][2] * weight;
                    cy += s.selective[k][0] * weight; ma += s.selective[k][1] * weight;
                    ye += s.selective[k][2] * weight; bk += s.selective[k][3] * weight;
                }
                if (hue != 0 || sat != 0 || val != 0) {
                    int c = fromHsv((hsv[0] + hue * .45f + 360) % 360, clamp01(hsv[1] * (1 + sat / 100)),
                            clamp01(hsv[2] * (1 + val / 200)));
                    r = c >> 16 & 255; g = c >> 8 & 255; b = c & 255;
                }
                r -= cy * 1.1f + bk; g -= ma * 1.1f + bk; b -= ye * 1.1f + bk;
            }
            px[i] = p & 0xFF000000 | rgb(r, g, b);
        }
        if (s.match != null) match(px, s.match, s.matchAmount / 100f);
        if (s.map != null) map(px, s.map, s.mapAmount / 100f);
        if (s.lut != null) lut(px, s.lut, s.lutSize, s.lutAmount / 100f);
    }

    private static float weight(float hue, int k) {
        float at = CENTRE[k], before = CENTRE[(k + 7) % 8], after = CENTRE[(k + 1) % 8];
        float d = (hue - at + 540) % 360 - 180;
        float reach = d < 0 ? (at - before + 360) % 360 : (after - at + 360) % 360;
        return Math.max(0, 1 - Math.abs(d) / reach);
    }

    /** A smooth curve through the points that never overshoots, as a table. */
    static float[] curve(float[][] p) {
        int n = p.length;
        float[] slope = new float[n - 1], m = new float[n];
        for (int i = 0; i < n - 1; i++) slope[i] = (p[i + 1][1] - p[i][1]) / Math.max(1e-4f, p[i + 1][0] - p[i][0]);
        m[0] = slope[0];
        m[n - 1] = slope[n - 2];
        for (int i = 1; i < n - 1; i++) m[i] = slope[i - 1] * slope[i] <= 0 ? 0 : 2 / (1 / slope[i - 1] + 1 / slope[i]);
        float[] out = new float[256];
        int k = 0;
        for (int i = 0; i < 256; i++) {
            float x = i / 255f;
            while (k < n - 2 && x > p[k + 1][0]) k++;
            if (x <= p[0][0]) out[i] = p[0][1];
            else if (x >= p[n - 1][0]) out[i] = p[n - 1][1];
            else {
                float d = p[k + 1][0] - p[k][0], t = (x - p[k][0]) / d, t2 = t * t, t3 = t2 * t;
                out[i] = clamp01((2 * t3 - 3 * t2 + 1) * p[k][1] + (t3 - 2 * t2 + t) * d * m[k]
                        + (-2 * t3 + 3 * t2) * p[k + 1][1] + (t3 - t2) * d * m[k + 1]);
            }
        }
        return out;
    }

    /** White balance from a point that should be grey. */
    static float[] neutral(int colour) {
        float r = Math.max(8, colour >> 16 & 255), g = Math.max(8, colour >> 8 & 255), b = Math.max(8, colour & 255);
        float grey = (r + g + b) / 3;
        return new float[]{grey / r, grey / g, grey / b};
    }

    /** White balance assuming the picture averages to grey. */
    static float[] neutral(int[] px) {
        long r = 0, g = 0, b = 0;
        int n = 0;
        for (int p : px) {
            if ((p >>> 24) < 128) continue;
            r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255;
            n++;
        }
        if (n == 0) return new float[]{1, 1, 1};
        return neutral(0xFF000000 | rgb((float) r / n, (float) g / n, (float) b / n));
    }

    /** Stretches every channel so the darkest and lightest half percent reach the ends. */
    static void auto(int[] px) {
        int[][] count = histogram(px);
        int[][] table = new int[3][256];
        for (int c = 0; c < 3; c++) {
            int total = 0;
            for (int v : count[c]) total += v;
            int lo = 0, hi = 255, sum = 0;
            while (lo < 254 && sum + count[c][lo] <= total / 200) sum += count[c][lo++];
            sum = 0;
            while (hi > lo + 1 && sum + count[c][hi] <= total / 200) sum += count[c][hi--];
            for (int i = 0; i < 256; i++) table[c][i] = clamp((i - lo) * 255f / (hi - lo));
        }
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            px[i] = p & 0xFF000000 | table[0][p >> 16 & 255] << 16 | table[1][p >> 8 & 255] << 8 | table[2][p & 255];
        }
    }

    static int[][] histogram(int[] px) {
        int[][] count = new int[3][256];
        for (int p : px) {
            if ((p >>> 24) < 128) continue;
            count[0][p >> 16 & 255]++;
            count[1][p >> 8 & 255]++;
            count[2][p & 255]++;
        }
        return count;
    }

    /** Mean and spread of brightness and the two colour axes. */
    static float[] stats(int[] px) {
        double[] sum = new double[3], square = new double[3];
        int n = 0;
        float[] v = new float[3];
        for (int p : px) {
            if ((p >>> 24) < 128) continue;
            yuv(p, v);
            for (int c = 0; c < 3; c++) { sum[c] += v[c]; square[c] += v[c] * v[c]; }
            n++;
        }
        float[] out = new float[6];
        for (int c = 0; c < 3 && n > 0; c++) {
            out[c] = (float) (sum[c] / n);
            out[c + 3] = (float) Math.sqrt(Math.max(0, square[c] / n - out[c] * out[c]));
        }
        return out;
    }

    private static void yuv(int p, float[] v) {
        int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
        v[0] = .299f * r + .587f * g + .114f * b;
        v[1] = -.169f * r - .331f * g + .5f * b;
        v[2] = .5f * r - .419f * g - .081f * b;
    }

    private static void match(int[] px, float[] to, float k) {
        float[] from = stats(px), v = new float[3];
        float[] scale = new float[3];
        for (int c = 0; c < 3; c++) scale[c] = Math.max(.6f, Math.min(1.7f, to[c + 3] / Math.max(1, from[c + 3])));
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            yuv(p, v);
            for (int c = 0; c < 3; c++) v[c] = (v[c] - from[c]) * scale[c] + to[c];
            px[i] = p & 0xFF000000 | mix(p, rgb(v[0] + 1.402f * v[2], v[0] - .344f * v[1] - .714f * v[2], v[0] + 1.772f * v[1]), k);
        }
    }

    private static void map(int[] px, int[] colours, float k) {
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float at = (.299f * (p >> 16 & 255) + .587f * (p >> 8 & 255) + .114f * (p & 255)) / 255 * (colours.length - 1);
            int a = Math.min(colours.length - 2, (int) at);
            px[i] = p & 0xFF000000 | mix(p, mix(colours[a], colours[a + 1], at - a), k);
        }
    }

    /** Reads the text of a .cube file; returns null when it is not a 3D table. */
    static float[] cube(String text, int[] size) {
        float[] out = null;
        int n = 0, at = 0;
        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] part = line.split("\\s+");
            try {
                if (part[0].equals("LUT_3D_SIZE")) {
                    n = Integer.parseInt(part[1]);
                    if (n < 2 || n > 65) return null;
                    out = new float[n * n * n * 3];
                } else if (out != null && part.length == 3 && at < out.length) {
                    float a = Float.parseFloat(part[0]), b = Float.parseFloat(part[1]), c = Float.parseFloat(part[2]);
                    out[at++] = a; out[at++] = b; out[at++] = c;
                }
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException notANumber) {
                return null;
            }
        }
        size[0] = n;
        return out != null && at == out.length ? out : null;
    }

    private static void lut(int[] px, float[] t, int n, float k) {
        float[] out = new float[3];
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float r = (p >> 16 & 255) / 255f * (n - 1), g = (p >> 8 & 255) / 255f * (n - 1), b = (p & 255) / 255f * (n - 1);
            int r0 = Math.min(n - 2, (int) r), g0 = Math.min(n - 2, (int) g), b0 = Math.min(n - 2, (int) b);
            float fr = r - r0, fg = g - g0, fb = b - b0;
            out[0] = out[1] = out[2] = 0;
            for (int corner = 0; corner < 8; corner++) {
                int cr = corner & 1, cg = corner >> 1 & 1, cb = corner >> 2 & 1;
                float w = (cr == 1 ? fr : 1 - fr) * (cg == 1 ? fg : 1 - fg) * (cb == 1 ? fb : 1 - fb);
                int at = ((b0 + cb) * n * n + (g0 + cg) * n + r0 + cr) * 3;
                out[0] += t[at] * w; out[1] += t[at + 1] * w; out[2] += t[at + 2] * w;
            }
            px[i] = p & 0xFF000000 | mix(p, rgb(out[0] * 255, out[1] * 255, out[2] * 255), k);
        }
    }

    // ---------- ready looks ----------

    // exposure, brightness, contrast, highlights, shadows, saturation, temperature, tint, clarity, fade, vignette, grain
    private static final int[][] RECIPE = {
            {0, 0, 22, -10, 5, -8, 0, 0, 12, 6, 25, 0}, {-22, -6, 20, -25, -10, -15, -5, 0, 10, 0, 45, 0},
            {-10, 0, 14, -30, 10, -30, -8, -5, 15, 18, 35, 8}, {10, 4, -6, -10, 18, 2, 10, 4, -15, 4, 12, 0},
            {0, 0, 18, -20, 25, 30, 4, -4, 30, 0, 8, 0}, {0, 4, -8, -10, 10, -28, 24, 6, 0, 32, 30, 22},
            {4, 0, 6, 0, 0, 10, 40, 4, 0, 0, 0, 0}, {0, 0, 8, 0, 0, -4, -40, -2, 0, 0, 0, 0},
            {0, 0, 28, -8, 6, -100, 0, 0, 18, 0, 18, 6}, {-6, 0, 28, 0, 10, 35, -28, 30, 18, 0, 20, 0},
            {8, 2, 6, -15, 14, 14, 42, 8, -5, 8, 14, 0}, {0, 0, 10, -15, 8, -12, 8, -3, 0, 20, 16, 30},
            {-6, 0, 24, -18, -4, -10, 14, 0, 14, 0, 28, 0}, {0, 4, -22, -18, 24, -14, 2, 0, -6, 38, 0, 0},
            {10, 6, -16, 6, 16, 4, 8, 4, -35, 10, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
    /** Colours laid into the shadows and the lights; 0 for none. */
    private static final int[][] SPLIT_TONE = {{0x0E5F73, 0xFFA352}, {0x101A30, 0}, {0x123A3A, 0xC9A078}, {0, 0xFFD9C4},
            {0x14466E, 0xFFD27A}, {0x4A3418, 0xF2D9A6}, {0, 0xFFB45E}, {0x123C78, 0xBFE4FF}, {0, 0}, {0x3B0A8C, 0x00E5FF},
            {0x5A2A45, 0xFFB03B}, {0x123F3A, 0xF6D7B0}, {0x1C1208, 0xD9B36C}, {0, 0}, {0, 0xFFE9DE}, {0, 0}};

    static void look(int[] px, int w, int h, int which, float amount) {
        int[] before = px.clone();
        int[] r = RECIPE[which], a = new int[ADJUST.length];
        int[] into = {EXPOSURE, BRIGHTNESS, CONTRAST, HIGHLIGHTS, SHADOWS, SATURATION, TEMPERATURE, TINT, CLARITY, FADE, VIGNETTE, GRAIN};
        for (int i = 0; i < into.length; i++) a[into[i]] = r[i];
        if (which == 15) hdr(px, w, h, 1);
        if (which == 8) a[SATURATION] = -100;
        adjust(px, w, h, a);
        int dark = SPLIT_TONE[which][0], light = SPLIT_TONE[which][1];
        for (int i = 0; i < px.length && (dark | light) != 0; i++) {
            int p = px[i];
            float v = (.299f * (p >> 16 & 255) + .587f * (p >> 8 & 255) + .114f * (p & 255)) / 255;
            if (dark != 0) p = p & 0xFF000000 | softLight(p, dark, (1 - v) * (1 - v) * .75f);
            if (light != 0) p = p & 0xFF000000 | softLight(p, light, v * v * .6f);
            px[i] = p;
        }
        if (which == 14) {
            int[] soft = blur(px, w, h, Math.max(2, Math.max(w, h) / 120));
            for (int i = 0; i < px.length; i++) px[i] = px[i] & 0xFF000000 | mix(px[i], screen(px[i], soft[i]), .35f);
        }
        finish(px, w, h, a);
        for (int i = 0; i < px.length; i++) px[i] = before[i] & 0xFF000000 | mix(before[i], px[i], amount);
    }

    // ---------- effects ----------

    static int[] effect(int[] px, int w, int h, State s) {
        float k = s.amount / 100f;
        int big = Math.max(w, h);
        int[] out = px.clone();
        switch (s.effect) {
            case BLUR:
                return blur(px, w, h, Math.max(1, Math.round(big * .025f * k)));
            case MOTION: {
                double a = Math.toRadians(s.angle);
                float dx = (float) Math.cos(a), dy = (float) Math.sin(a), length = big * .09f * k;
                int n = Math.max(2, Math.min(48, (int) length));
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int r = 0, g = 0, b = 0;
                        for (int t = 0; t < n; t++) {
                            float at = (t / (n - 1f) - .5f) * length;
                            int p = at(px, w, h, x + dx * at, y + dy * at);
                            r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255;
                        }
                        out[y * w + x] = 0xFF000000 | r / n << 16 | g / n << 8 | b / n;
                    }
                return out;
            }
            case GLOW: {
                int[] soft = blur(px, w, h, Math.max(2, big / 60));
                for (int i = 0; i < px.length; i++) out[i] = mix(px[i], screen(px[i], soft[i]), k) | 0xFF000000;
                return out;
            }
            case NEON: {
                float[] l = luma(px);
                int step = Math.max(1, big / 700);
                int[] edge = new int[px.length];
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int x0 = Math.max(0, x - step), x1 = Math.min(w - 1, x + step), y0 = Math.max(0, y - step), y1 = Math.min(h - 1, y + step);
                        float gx = l[y * w + x1] - l[y * w + x0], gy = l[y1 * w + x] - l[y0 * w + x];
                        float e = clamp01(((float) Math.sqrt(gx * gx + gy * gy) - 10) / 55);
                        int hue = fromHsv((x * 260f / w + y * 160f / h + 170) % 360, .9f, 1);
                        edge[y * w + x] = mix(0, hue, e);
                    }
                int[] soft = blur(edge, w, h, Math.max(2, big / 130));
                for (int i = 0; i < px.length; i++) {
                    int lit = screen(screen(edge[i], soft[i]), soft[i]);
                    out[i] = 0xFF000000 | mix(px[i], screen(mix(px[i], 0, .82f), lit), k);
                }
                return out;
            }
            case HDR:
                hdr(out, w, h, k);
                return out;
            case OLD: {
                for (int i = 0; i < out.length; i++) out[i] = 0xFF000000 | mix(px[i], mix(sepia(px[i]), px[i], .35f), k);
                State faded = new State();
                faded.adj[FADE] = Math.round(35 * k);
                adjust(out, w, h, faded.adj);
                vignette(out, w, h, .6f * k);
                grain(out, w, h, .45f * k);
                Random random = new Random(7);
                for (int n = 0; n < 9 * k; n++) {            // scratches
                    int x = random.nextInt(w), from = random.nextInt(h), to = Math.min(h, from + random.nextInt(h));
                    for (int y = from; y < to; y++) out[y * w + x] = 0xFF000000 | mix(out[y * w + x], 0xFFF4E2, .35f);
                }
                return out;
            }
            case RETRO: {
                for (int i = 0; i < out.length; i++) {
                    int p = px[i];
                    float r = (p >> 16 & 255), g = (p >> 8 & 255), b = (p & 255);
                    r = 28 + r * .95f; g = 14 + g * .9f; b = 46 + b * .68f;
                    out[i] = 0xFF000000 | mix(p, rgb(r, g, b), k);
                }
                int line = Math.max(2, big / 360);
                for (int y = 0; y < h; y++)
                    if (y / line % 2 == 0)
                        for (int x = 0; x < w; x++) out[y * w + x] = 0xFF000000 | mix(out[y * w + x], 0, .13f * k);
                return out;
            }
            case SEPIA:
                for (int i = 0; i < out.length; i++) out[i] = 0xFF000000 | mix(px[i], sepia(px[i]), k);
                return out;
            case MONO:
                for (int i = 0; i < out.length; i++) {
                    int p = px[i];
                    float l = .299f * (p >> 16 & 255) + .587f * (p >> 8 & 255) + .114f * (p & 255);
                    out[i] = 0xFF000000 | mix(p, rgb(l, l, l), k);
                }
                return out;
            case GLITCH: {
                Random random = new Random(11 + s.angle);
                int[] shift = new int[h];
                for (int n = 0; n < 4 + 22 * k; n++) {
                    int from = random.nextInt(h), tall = 2 + random.nextInt(Math.max(1, h / 18));
                    int by = Math.round((random.nextFloat() - .5f) * w * .22f * k);
                    for (int y = from; y < Math.min(h, from + tall); y++) shift[y] = by;
                }
                int apart = Math.round(w * .012f * k);
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int at = x + shift[y];
                        int r = at(px, w, h, at + apart, y), g = at(px, w, h, at, y), b = at(px, w, h, at - apart, y);
                        out[y * w + x] = 0xFF000000 | r & 0xFF0000 | g & 0x00FF00 | b & 0xFF;
                    }
                return out;
            }
            case SPLIT: {
                double a = Math.toRadians(s.angle);
                float dx = (float) Math.cos(a) * big * .025f * k, dy = (float) Math.sin(a) * big * .025f * k;
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++)
                        out[y * w + x] = 0xFF000000 | at(px, w, h, x + dx, y + dy) & 0xFF0000 | px[y * w + x] & 0x00FF00
                                | at(px, w, h, x - dx, y - dy) & 0xFF;
                return out;
            }
            case ABERRATION: {
                float grow = .035f * k;                     // red spreads out, blue draws in, more towards the edges
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        float dx = x - w / 2f, dy = y - h / 2f;
                        out[y * w + x] = 0xFF000000 | at(px, w, h, w / 2f + dx * (1 - grow), h / 2f + dy * (1 - grow)) & 0xFF0000
                                | px[y * w + x] & 0x00FF00 | at(px, w, h, w / 2f + dx * (1 + grow), h / 2f + dy * (1 + grow)) & 0xFF;
                    }
                return out;
            }
            case FLARE: {
                float fx = s.x * w, fy = s.y * h, mx = w / 2f, my = h / 2f;
                float[][] ghosts = {{.45f, .05f, 1.2f}, {.8f, .025f, 1.8f}, {1.25f, .08f, .7f}, {1.6f, .04f, 1.1f}, {1.95f, .11f, .5f}};
                int[] tones = {0x66CCFF, 0xFFAA66, 0x99FF99, 0xFF66CC, 0x8899FF};
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        float d = (float) Math.hypot(x - fx, y - fy) / big;
                        float core = (float) Math.exp(-d * d / .0012) * 1.2f + (float) Math.exp(-d / .16) * .55f;
                        float streak = (float) Math.exp(-Math.abs(y - fy) / (big * .004f)) * (float) Math.exp(-Math.abs(x - fx) / (big * .3f));
                        float r = 255 * (core + streak * .7f) * k, g = 225 * (core + streak * .7f) * k, b = 180 * core * k + 230 * streak * k;
                        for (int n = 0; n < ghosts.length; n++) {
                            float cx = fx + (mx - fx) * ghosts[n][0], cy = fy + (my - fy) * ghosts[n][0], rad = ghosts[n][1] * big;
                            float q = (float) Math.hypot(x - cx, y - cy) / rad;
                            if (q >= 1) continue;
                            float a = (.12f + .2f * q * q) * ghosts[n][2] * k * clamp01((1 - q) * 8);
                            r += (tones[n] >> 16 & 255) * a; g += (tones[n] >> 8 & 255) * a; b += (tones[n] & 255) * a;
                        }
                        out[y * w + x] = 0xFF000000 | screen(px[y * w + x], rgb(r, g, b));
                    }
                return out;
            }
            case LEAK: {
                double a = Math.toRadians(s.angle);
                float ux = (float) Math.cos(a), uy = (float) Math.sin(a);
                float[][] spots = {{-.55f, -.15f, .62f}, {-.45f, .42f, .45f}, {.6f, -.5f, .35f}};
                int[] tones = {0xFF5A1F, 0xFFC23A, 0xFF2D7A};
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        float nx = (x - w / 2f) / big, ny = (y - h / 2f) / big;
                        float rx = nx * ux + ny * uy, ry = -nx * uy + ny * ux;
                        int p = px[y * w + x];
                        for (int n = 0; n < 3; n++) {
                            float d = (float) Math.hypot(rx - spots[n][0], (ry - spots[n][1]) * .6f) / spots[n][2];
                            if (d < 1) p = screen(p, mix(0, tones[n], (1 - d) * (1 - d) * 1.3f * k));
                        }
                        out[y * w + x] = 0xFF000000 | p;
                    }
                return out;
            }
            case BOKEH: {
                Random random = new Random(23 + s.angle);
                int[] tones = {0xFFE6B3, 0xFFC46B, 0xFFF4DD, 0xFFB3C6, 0xBFE0FF};
                for (int n = 0; n < 20 + 90 * k; n++) {
                    float cx = random.nextFloat() * w, cy = random.nextFloat() * h;
                    float rad = big * (.008f + random.nextFloat() * random.nextFloat() * .06f);
                    float light = (.18f + random.nextFloat() * .4f) * (.4f + .6f * k);
                    int tone = tones[random.nextInt(tones.length)];
                    for (int y = Math.max(0, (int) (cy - rad)); y <= Math.min(h - 1, (int) (cy + rad)); y++)
                        for (int x = Math.max(0, (int) (cx - rad)); x <= Math.min(w - 1, (int) (cx + rad)); x++) {
                            float q = (float) Math.hypot(x - cx, y - cy) / rad;
                            if (q >= 1) continue;
                            float e = (.65f + .35f * q * q) * Math.min(1, (1 - q) * 6);
                            out[y * w + x] = 0xFF000000 | screen(out[y * w + x], mix(0, tone, e * light));
                        }
                }
                return out;
            }
            case DOUBLE:
                if (s.second == null || s.second.length != px.length) return out;
                for (int i = 0; i < out.length; i++) out[i] = 0xFF000000 | mix(px[i], screen(px[i], s.second[i]), k);
                return out;
            default:
                return out;
        }
    }

    /** Opens shadows, holds highlights and lifts local detail. */
    private static void hdr(int[] px, int w, int h, float k) {
        float[] l = luma(px);
        float[] base = box(l, w, h, Math.max(3, Math.max(w, h) / 30));
        for (int i = 0; i < px.length; i++) {
            float v = Math.max(1, l[i]);
            float tone = 127 + (base[i] - 127) * (1 - .45f * k);
            float to = tone + (l[i] - base[i]) * (1 + .9f * k);
            float f = Math.min(2.5f, Math.max(0, to) / v), sat = 1 + .2f * k;
            int p = px[i];
            float r = (p >> 16 & 255) * f, g = (p >> 8 & 255) * f, b = (p & 255) * f, m = v * f;
            px[i] = p & 0xFF000000 | rgb(m + (r - m) * sat, m + (g - m) * sat, m + (b - m) * sat);
        }
    }

    // ---------- small tools ----------

    private static void unsharp(int[] px, int w, int h, int radius, float k, boolean middle) {
        float[] l = luma(px), soft = box(box(l, w, h, radius), w, h, radius);
        for (int i = 0; i < px.length; i++) {
            float d = (l[i] - soft[i]) * k;
            if (middle) d *= 1 - Math.abs(l[i] / 127.5f - 1) * .7f;
            int p = px[i];
            px[i] = p & 0xFF000000 | rgb((p >> 16 & 255) + d, (p >> 8 & 255) + d, (p & 255) + d);
        }
    }

    private static float[] luma(int[] px) {
        float[] l = new float[px.length];
        for (int i = 0; i < px.length; i++)
            l[i] = .299f * (px[i] >> 16 & 255) + .587f * (px[i] >> 8 & 255) + .114f * (px[i] & 255);
        return l;
    }

    private static float[] box(float[] in, int w, int h, int r) {
        float[] mid = new float[in.length], out = new float[in.length];
        for (int y = 0; y < h; y++) {
            float sum = 0;
            for (int x = -r; x <= r; x++) sum += in[y * w + Math.max(0, Math.min(w - 1, x))];
            for (int x = 0; x < w; x++) {
                mid[y * w + x] = sum / (2 * r + 1);
                sum += in[y * w + Math.min(w - 1, x + r + 1)] - in[y * w + Math.max(0, x - r)];
            }
        }
        for (int x = 0; x < w; x++) {
            float sum = 0;
            for (int y = -r; y <= r; y++) sum += mid[Math.max(0, Math.min(h - 1, y)) * w + x];
            for (int y = 0; y < h; y++) {
                out[y * w + x] = sum / (2 * r + 1);
                sum += mid[Math.min(h - 1, y + r + 1) * w + x] - mid[Math.max(0, y - r) * w + x];
            }
        }
        return out;
    }

    /** Two box passes, close to a Gaussian. */
    static int[] blur(int[] px, int w, int h, int r) {
        float[][] c = new float[3][px.length];
        for (int i = 0; i < px.length; i++) {
            c[0][i] = px[i] >> 16 & 255;
            c[1][i] = px[i] >> 8 & 255;
            c[2][i] = px[i] & 255;
        }
        for (int n = 0; n < 3; n++) c[n] = box(box(c[n], w, h, r), w, h, r);
        int[] out = new int[px.length];
        for (int i = 0; i < px.length; i++) out[i] = px[i] & 0xFF000000 | rgb(c[0][i], c[1][i], c[2][i]);
        return out;
    }

    private static int at(int[] px, int w, int h, float x, float y) {
        int ix = (int) x, iy = (int) y;
        return px[Math.max(0, Math.min(h - 1, iy)) * w + Math.max(0, Math.min(w - 1, ix))];
    }

    private static int sepia(int p) {
        float l = .299f * (p >> 16 & 255) + .587f * (p >> 8 & 255) + .114f * (p & 255);
        return rgb(l * 1.07f + 12, l * .92f + 6, l * .70f);
    }

    static int screen(int a, int b) {
        int r = 255 - (255 - (a >> 16 & 255)) * (255 - (b >> 16 & 255)) / 255;
        int g = 255 - (255 - (a >> 8 & 255)) * (255 - (b >> 8 & 255)) / 255;
        int u = 255 - (255 - (a & 255)) * (255 - (b & 255)) / 255;
        return r << 16 | g << 8 | u;
    }

    private static int softLight(int p, int tone, float k) {
        float[] out = new float[3];
        for (int c = 0; c < 3; c++) {
            float a = (p >> (16 - 8 * c) & 255) / 255f, b = (tone >> (16 - 8 * c) & 255) / 255f;
            out[c] = ((1 - 2 * b) * a * a + 2 * b * a) * 255;
        }
        return mix(p, rgb(out[0], out[1], out[2]), k);
    }

    static int mix(int a, int b, float k) {
        return rgb((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k, (a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k,
                (a & 255) + ((b & 255) - (a & 255)) * k);
    }

    private static void toHsv(float r, float g, float b, float[] out) {
        r = Math.max(0, Math.min(255, r)); g = Math.max(0, Math.min(255, g)); b = Math.max(0, Math.min(255, b));
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d > 0) h = max == r ? 60 * ((g - b) / d) : max == g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4);
        out[0] = (h + 360) % 360;
        out[1] = max == 0 ? 0 : d / max;
        out[2] = max / 255;
    }

    static int fromHsv(float h, float s, float v) {
        float c = v * s, x = c * (1 - Math.abs(h / 60 % 2 - 1)), m = v - c;
        int k = (int) (h / 60) % 6;
        float r = k == 0 || k == 5 ? c : k == 1 || k == 4 ? x : 0;
        float g = k == 1 || k == 2 ? c : k == 0 || k == 3 ? x : 0;
        float b = k == 3 || k == 4 ? c : k == 2 || k == 5 ? x : 0;
        return rgb((r + m) * 255, (g + m) * 255, (b + m) * 255);
    }

    static int rgb(float r, float g, float b) { return clamp(r) << 16 | clamp(g) << 8 | clamp(b); }
    static int clamp(float v) { return v <= 0 ? 0 : v >= 255 ? 255 : (int) (v + .5f); }
    private static float clamp01(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
}
