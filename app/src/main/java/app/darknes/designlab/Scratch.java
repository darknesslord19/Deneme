package app.darknes.designlab;

/** Finds the thin bright cracks and fold lines of an old print and fills them from around them. No Android here. */
final class Scratch {
    private Scratch() {}

    /**
     * Marks of the cracks. strength 0..100: higher also takes fainter lines. keep (may be null) marks faces:
     * eyes and lips are small bright lines too, so only a straight fold may cross them.
     */
    static boolean[] find(int[] px, int w, int h, int strength, boolean[] keep) {
        int[] grey = new int[w * h];
        for (int i = 0; i < grey.length; i++) grey[i] = grey(px[i]);
        float k = Math.max(w, h) / 640f;
        int r = Math.max(2, Math.round(4 * k));
        // top-hat: what is brighter than its surroundings and narrower than the window
        int[] opened = morph(morph(grey, w, h, r, false), w, h, r, true);
        int[] top = new int[w * h];
        for (int i = 0; i < top.length; i++) top[i] = Math.max(0, grey[i] - opened[i]);
        float ease = (strength - 60) / 100f;
        int weak = Math.round(16 * (1 - ease)), strong = Math.round(34 * (1 - ease)), fold = Math.round(12 * (1 - ease));
        boolean[] mask = new boolean[w * h], seen = new boolean[w * h];
        int[] queue = new int[w * h];
        int longest = Math.round(Math.max(10, 34 - strength / 4f) * k);
        int frame = Math.round(Math.min(w, h) * .035f);          // the white border of a print is not a crack
        for (int y = 0; y < h; y++)                               // cleared first: it would join the cracks into one blob
            for (int x = 0; x < w; x++)
                if (x < frame || y < frame || x >= w - frame || y >= h - frame) top[y * w + x] = 0;
        for (int start = 0; start < w * h; start++) {
            if (seen[start] || top[start] <= weak) continue;
            int head = 0, tail = 0, x0 = w, y0 = h, x1 = 0, y1 = 0;
            boolean bright = false;
            queue[tail++] = start;
            seen[start] = true;
            while (head < tail) {
                int i = queue[head++], x = i % w, y = i / w;
                bright |= top[i] > strong;
                x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
                for (int v = Math.max(0, y - 1); v <= Math.min(h - 1, y + 1); v++)
                    for (int u = Math.max(0, x - 1); u <= Math.min(w - 1, x + 1); u++) {
                        int j = v * w + u;
                        if (!seen[j] && top[j] > weak) { seen[j] = true; queue[tail++] = j; }
                    }
            }
            // long and thin, or a small very bright speck
            int length = Math.max(x1 - x0, y1 - y0) + 1;
            boolean line = length >= longest && tail / (float) (length * length) < .28f && tail / (float) length < 6.5f * k;
            boolean speck = strength > 40 && bright && length <= 9 * k && top[queue[0]] > strong;
            if (bright && line || speck)
                for (int i = 0; i < tail; i++) {
                    int j = queue[i];
                    if (keep == null || !keep[j]) mask[j] = true;
                }
        }
        int half = Math.max(2, Math.round(6 * k));
        fold(mask, top, w, h, fold, half, true);
        fold(mask, top, w, h, fold, half, false);
        boolean[] grown = mask.clone();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (mask[y * w + x])
                    for (int v = Math.max(0, y - 1); v <= Math.min(h - 1, y + 1); v++)
                        for (int u = Math.max(0, x - 1); u <= Math.min(w - 1, x + 1); u++) grown[v * w + u] = true;
        return grown;
    }

    /** A straight fold crosses the whole picture: taken only when one column (or row) clearly stands out. */
    private static void fold(boolean[] mask, int[] top, int w, int h, int limit, int half, boolean upright) {
        int across = upright ? w : h, along = upright ? h : w;
        float[] share = new float[across];
        for (int a = 0; a < across; a++) {
            int n = 0;
            for (int b = 0; b < along; b++) if (top[upright ? b * w + a : a * w + b] > limit) n++;
            share[a] = n / (float) along;
        }
        int best = across / 5;
        for (int a = across / 5; a < across * 4 / 5; a++) if (share[a] > share[best]) best = a;
        float[] sorted = share.clone();
        java.util.Arrays.sort(sorted);
        if (share[best] < .3f || share[best] < 2.2f * sorted[across / 2]) return;
        for (int a = Math.max(0, best - half); a <= Math.min(across - 1, best + half); a++)
            for (int b = 0; b < along; b++) {
                int i = upright ? b * w + a : a * w + b;
                if (top[i] > limit) mask[i] = true;
            }
    }

    /** The marked pixels are filled ring by ring from their neighbours; nothing else changes. */
    static int[] heal(int[] px, boolean[] hole, int w, int h) {
        int[] out = px.clone();
        boolean[] todo = hole.clone();
        int[] list = new int[w * h];
        int n = 0;
        for (int i = 0; i < w * h; i++) if (todo[i]) list[n++] = i;
        int[] ready = new int[n], value = new int[n];
        int reach = 4;
        while (n > 0) {
            int done = 0;
            for (int k = 0; k < n; k++) {
                int i = list[k], x = i % w, y = i / w;
                if (!(x > 0 && !todo[i - 1] || x < w - 1 && !todo[i + 1] || y > 0 && !todo[i - w] || y < h - 1 && !todo[i + w])) continue;
                float red = 0, green = 0, blue = 0, total = 0;
                for (int v = Math.max(0, y - reach); v <= Math.min(h - 1, y + reach); v++)
                    for (int u = Math.max(0, x - reach); u <= Math.min(w - 1, x + reach); u++) {
                        int j = v * w + u;
                        if (todo[j]) continue;
                        float d = (u - x) * (u - x) + (v - y) * (v - y);
                        float weight = 1 / (d * d);
                        int p = out[j];
                        red += weight * ((p >> 16) & 255); green += weight * ((p >> 8) & 255); blue += weight * (p & 255);
                        total += weight;
                    }
                ready[done] = i;
                value[done++] = (px[i] & 0xFF000000) | Math.round(red / total) << 16 | Math.round(green / total) << 8 | Math.round(blue / total);
            }
            if (done == 0) break;                       // everything is marked: leave it
            for (int k = 0; k < done; k++) { out[ready[k]] = value[k]; todo[ready[k]] = false; }
            int left = 0;
            for (int k = 0; k < n; k++) if (todo[list[k]]) list[left++] = list[k];
            n = left;
        }
        return out;
    }

    /** Levels spread over the whole range and a mild sharpening. strength 0..100. */
    static int[] tone(int[] px, int w, int h, int strength) {
        int[] count = new int[256];
        int seen = 0;
        for (int p : px) if ((p >>> 24) > 128) { count[grey(p)]++; seen++; }
        int low = 0, high = 255;
        for (int sum = 0; low < 254 && (sum += count[low]) <= seen / 200; ) low++;
        for (int sum = 0; high > low + 1 && (sum += count[high]) <= seen / 200; ) high--;
        float s = strength / 100f, from = low * s, to = 255 - (255 - high) * s;
        int[] levels = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            int p = px[i], out = p & 0xFF000000;
            for (int shift = 0; shift <= 16; shift += 8)
                out |= clamp(Math.round((((p >> shift) & 255) - from) * 255 / Math.max(1, to - from))) << shift;
            levels[i] = out;
        }
        int[] out = levels.clone();
        for (int y = 1; y < h - 1; y++)
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x, p = levels[i], made = p & 0xFF000000;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int sum = 0;
                    for (int v = -w; v <= w; v += w)
                        for (int u = -1; u <= 1; u++) sum += (levels[i + v + u] >> shift) & 255;
                    int c = (p >> shift) & 255;
                    made |= clamp(Math.round(c + .7f * s * (c - sum / 9f))) << shift;
                }
                out[i] = made;
            }
        return out;
    }

    /** True for black and white or sepia pictures: the channels keep the same distance everywhere. */
    static boolean colourless(int[] px) {
        double a = 0, b = 0, aa = 0, bb = 0;
        int n = 0;
        for (int i = 0; i < px.length; i += 7) {
            int p = px[i];
            if ((p >>> 24) < 128) continue;
            int x = ((p >> 16) & 255) - ((p >> 8) & 255), y = ((p >> 8) & 255) - (p & 255);
            a += x; b += y; aa += (double) x * x; bb += (double) y * y;
            n++;
        }
        if (n == 0) return false;
        return Math.sqrt(Math.max(0, aa / n - (a / n) * (a / n))) < 14 && Math.sqrt(Math.max(0, bb / n - (b / n) * (b / n))) < 14;
    }

    private static int grey(int p) { return (((p >> 16) & 255) * 77 + ((p >> 8) & 255) * 150 + (p & 255) * 29) >> 8; }

    private static int clamp(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }

    /** Smallest (or largest) value in a square window, one direction after the other. */
    private static int[] morph(int[] v, int w, int h, int r, boolean largest) {
        int[] across = new int[w * h], out = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int best = v[y * w + x];
                for (int u = Math.max(0, x - r); u <= Math.min(w - 1, x + r); u++)
                    best = largest ? Math.max(best, v[y * w + u]) : Math.min(best, v[y * w + u]);
                across[y * w + x] = best;
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int best = across[y * w + x];
                for (int u = Math.max(0, y - r); u <= Math.min(h - 1, y + r); u++)
                    best = largest ? Math.max(best, across[u * w + x]) : Math.min(best, across[u * w + x]);
                out[y * w + x] = best;
            }
        return out;
    }
}
