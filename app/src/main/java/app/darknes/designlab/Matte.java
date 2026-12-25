package app.darknes.designlab;

/** Cut-out maths on plain arrays. A mask byte is the alpha, 0..255. */
final class Matte {

    static int a(byte b) { return b & 255; }

    /** Box mean with radius r, running sums, borders use the pixels that exist. */
    static void box(float[] in, float[] out, float[] tmp, int w, int h, int r) {
        for (int y = 0; y < h; y++) {
            int row = y * w;
            float sum = 0;
            int n = 0;
            for (int x = 0; x <= Math.min(r, w - 1); x++) { sum += in[row + x]; n++; }
            for (int x = 0; x < w; x++) {
                tmp[row + x] = sum / n;
                if (x + r + 1 < w) { sum += in[row + x + r + 1]; n++; }
                if (x - r >= 0) { sum -= in[row + x - r]; n--; }
            }
        }
        float[] sum = new float[w];
        int n = 0;
        for (int y = 0; y <= Math.min(r, h - 1); y++, n++)
            for (int x = 0; x < w; x++) sum[x] += tmp[y * w + x];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) out[y * w + x] = sum[x] / n;
            if (y + r + 1 < h) { for (int x = 0; x < w; x++) sum[x] += tmp[(y + r + 1) * w + x]; n++; }
            if (y - r >= 0) { for (int x = 0; x < w; x++) sum[x] -= tmp[(y - r) * w + x]; n--; }
        }
    }

    private static float gray(int c) { return (((c >> 16) & 255) * 3 + ((c >> 8) & 255) * 6 + (c & 255)) / 2550f; }

    /** Guided filter: pulls a rough model mask onto the real edges of the picture (hair, fur). */
    static void refine(int[] px, byte[] mask, int w, int h) {
        int n = w * h, r = Math.max(3, Math.max(w, h) / 220);
        float[] tmp = new float[n], in = new float[n];
        float[] meanI = new float[n], meanP = new float[n], varI = new float[n], cov = new float[n];
        for (int i = 0; i < n; i++) in[i] = gray(px[i]);
        box(in, meanI, tmp, w, h, r);
        for (int i = 0; i < n; i++) in[i] = a(mask[i]) / 255f;
        box(in, meanP, tmp, w, h, r);
        for (int i = 0; i < n; i++) in[i] = gray(px[i]) * gray(px[i]);
        box(in, varI, tmp, w, h, r);
        for (int i = 0; i < n; i++) in[i] = gray(px[i]) * a(mask[i]) / 255f;
        box(in, cov, tmp, w, h, r);
        float[] ka = varI, kb = cov;
        for (int i = 0; i < n; i++) {
            float k = (cov[i] - meanI[i] * meanP[i]) / (varI[i] - meanI[i] * meanI[i] + 2e-4f);
            ka[i] = k;
            kb[i] = meanP[i] - k * meanI[i];
        }
        float[] sa = meanI, sb = new float[n];
        box(ka, sa, tmp, w, h, r);
        box(kb, sb, tmp, w, h, r);
        for (int i = 0; i < n; i++) {
            if (meanP[i] < .02f || meanP[i] > .98f) continue;      // far from any edge: keep the model's answer
            float q = sa[i] * gray(px[i]) + sb[i];
            float t = Math.max(0, Math.min(1, (q - .15f) / .7f));
            mask[i] = (byte) Math.round(255 * t * t * (3 - 2 * t));
        }
    }

    /** Takes the old background's tint out of half transparent edge pixels. */
    static int[] decontaminate(int[] px, byte[] mask, int w, int h) {
        int n = w * h, r = Math.max(3, Math.max(w, h) / 250);
        float[] tmp = new float[n], in = new float[n], solid = new float[n], sum = new float[n];
        for (int i = 0; i < n; i++) in[i] = a(mask[i]) > 242 ? 1 : 0;
        box(in, solid, tmp, w, h, r);
        int[] out = px.clone();
        for (int shift = 0; shift <= 16; shift += 8) {
            for (int i = 0; i < n; i++) in[i] = a(mask[i]) > 242 ? (px[i] >> shift) & 255 : 0;
            box(in, sum, tmp, w, h, r);
            for (int i = 0; i < n; i++) {
                int al = a(mask[i]);
                if (al == 0 || al > 242 || solid[i] < .01f) continue;
                float c = (px[i] >> shift) & 255, fg = sum[i] / solid[i], k = (1 - al / 255f) * .9f;
                int v = Math.max(0, Math.min(255, Math.round(c + (fg - c) * k)));
                out[i] = (out[i] & ~(255 << shift)) | (v << shift);
            }
        }
        return out;
    }

    /** Marks the connected piece of visible pixels around the seed. Returns its size. */
    private static int piece(byte[] mask, int w, int h, int seed, int[] queue, boolean[] seen) {
        int head = 0, tail = 0;
        queue[tail++] = seed;
        seen[seed] = true;
        while (head < tail) {
            int i = queue[head++], x = i % w;
            for (int k = 0; k < 4; k++) {
                int j = k == 0 ? (x > 0 ? i - 1 : -1) : k == 1 ? (x < w - 1 ? i + 1 : -1) : k == 2 ? i - w : i + w;
                if (j < 0 || j >= w * h || seen[j] || a(mask[j]) <= 24) continue;
                seen[j] = true;
                queue[tail++] = j;
            }
        }
        return tail;
    }

    /** Removes the separate piece under (x, y). */
    static boolean erasePiece(byte[] mask, int w, int h, int x, int y) {
        if (x < 0 || y < 0 || x >= w || y >= h) return false;
        int seed = -1, reach = Math.max(4, Math.max(w, h) / 80);
        for (int d = 0; d <= reach && seed < 0; d++)          // small crumbs are hard to hit exactly
            for (int j = y - d; j <= y + d && seed < 0; j++)
                for (int i = x - d; i <= x + d; i++)
                    if (i >= 0 && j >= 0 && i < w && j < h && a(mask[j * w + i]) > 24) { seed = j * w + i; break; }
        if (seed < 0) return false;
        int[] queue = new int[w * h];
        int size = piece(mask, w, h, seed, queue, new boolean[w * h]);
        for (int k = 0; k < size; k++) {
            int i = queue[k], col = i % w;
            mask[i] = 0;
            // and the faint fringe around it
            for (int j : new int[]{col > 0 ? i - 1 : i, col < w - 1 ? i + 1 : i, i >= w ? i - w : i, i < w * (h - 1) ? i + w : i})
                if (a(mask[j]) <= 24) mask[j] = 0;
        }
        return true;
    }

    /** Drops every piece much smaller than the biggest one. */
    static int despeckle(byte[] mask, int w, int h, float share) {
        int[] queue = new int[w * h];
        boolean[] seen = new boolean[w * h];
        java.util.ArrayList<int[]> pieces = new java.util.ArrayList<>();
        int biggest = 0;
        for (int i = 0; i < w * h; i++) {
            if (seen[i] || a(mask[i]) <= 24) continue;
            int size = piece(mask, w, h, i, queue, seen);
            biggest = Math.max(biggest, size);
            pieces.add(new int[]{i, size});
        }
        boolean[] again = new boolean[w * h];
        int removed = 0;
        for (int[] p : pieces) {
            if (p[1] >= biggest * share) continue;
            int size = piece(mask, w, h, p[0], queue, again);
            for (int k = 0; k < size; k++) mask[queue[k]] = 0;
            removed++;
        }
        return removed;
    }

    private static int diff(int p, int q) {
        return Math.abs(((p >> 16) & 255) - ((q >> 16) & 255)) + Math.abs(((p >> 8) & 255) - ((q >> 8) & 255))
                + Math.abs((p & 255) - (q & 255));
    }

    /** Clears the connected area whose colour is like the tapped one. */
    static void magic(int[] px, byte[] mask, int w, int h, int x, int y, int tolerance) {
        if (x < 0 || y < 0 || x >= w || y >= h || mask[y * w + x] == 0) return;
        int[] queue = new int[w * h];
        boolean[] seen = new boolean[w * h];
        int head = 0, tail = 0, ref = px[y * w + x];
        queue[tail++] = y * w + x;
        seen[y * w + x] = true;
        while (head < tail) {
            int i = queue[head++], col = i % w, d = diff(px[i], ref);
            if (d > tolerance) {                                   // soft edge just outside the tolerance
                if (d < tolerance * 1.5f) mask[i] = (byte) Math.min(a(mask[i]), (int) (255 * (d - tolerance) / (tolerance * .5f)));
                continue;
            }
            mask[i] = 0;
            for (int k = 0; k < 4; k++) {
                int j = k == 0 ? (col > 0 ? i - 1 : -1) : k == 1 ? (col < w - 1 ? i + 1 : -1) : k == 2 ? i - w : i + w;
                if (j >= 0 && j < w * h && !seen[j] && mask[j] != 0) { seen[j] = true; queue[tail++] = j; }
            }
        }
    }

    /** Without the model: clears background colours that reach the border. */
    static void fromBorder(int[] px, byte[] mask, int w, int h) {
        int[] count = new int[4096], rs = new int[4096], gs = new int[4096], bs = new int[4096];
        int[] border = new int[2 * (w + h)];
        int n = 0;
        for (int x = 0; x < w; x++) { border[n++] = x; border[n++] = (h - 1) * w + x; }
        for (int y = 0; y < h; y++) { border[n++] = y * w; border[n++] = y * w + w - 1; }
        for (int k = 0; k < n; k++) {
            int c = px[border[k]], bin = ((c >> 12) & 0xF00) | ((c >> 8) & 0xF0) | ((c >> 4) & 0xF);
            count[bin]++; rs[bin] += (c >> 16) & 255; gs[bin] += (c >> 8) & 255; bs[bin] += c & 255;
        }
        java.util.ArrayList<Integer> main = new java.util.ArrayList<>();
        for (int b = 0; b < 4096; b++)
            if (count[b] > n / 50) main.add((rs[b] / count[b]) << 16 | (gs[b] / count[b]) << 8 | (bs[b] / count[b]));
        int[] queue = new int[w * h];
        boolean[] seen = new boolean[w * h];
        int head = 0, tail = 0;
        for (int k = 0; k < n; k++) {
            int i = border[k];
            if (seen[i]) continue;
            for (int m : main) if (diff(px[i], m) < 60) { seen[i] = true; queue[tail++] = i; break; }
        }
        while (head < tail) {
            int i = queue[head++], col = i % w;
            mask[i] = 0;
            for (int k = 0; k < 4; k++) {
                int j = k == 0 ? (col > 0 ? i - 1 : -1) : k == 1 ? (col < w - 1 ? i + 1 : -1) : k == 2 ? i - w : i + w;
                if (j < 0 || j >= w * h || seen[j]) continue;
                boolean near = diff(px[j], px[i]) < 24;            // follows gentle gradients
                for (int m = 0; m < main.size() && !near; m++) near = diff(px[j], main.get(m)) < 60;
                if (near) { seen[j] = true; queue[tail++] = j; }
            }
        }
    }

    /** Perceptual distance of two colours, 0..255. */
    static float distance(int p, int q) {
        int r = ((p >> 16) & 255) - ((q >> 16) & 255), g = ((p >> 8) & 255) - ((q >> 8) & 255), b = (p & 255) - (q & 255);
        return (float) Math.sqrt((2 * r * r + 4 * g * g + 3 * b * b) / 9.0);
    }

    /**
     * For an edge pixel that is a blend of the target and something else (a hair strand against the
     * background): how much of the something else it holds, or -1 when it is not such a blend.
     */
    private static float mixed(int[] src, int w, int h, int x, int y, int target, float inner) {
        int c = src[y * w + x], solid = c;
        float own = distance(c, target), farthest = own;
        boolean touches = false;
        for (int j = Math.max(0, y - 3); j <= Math.min(h - 1, y + 3); j++)
            for (int i = Math.max(0, x - 3); i <= Math.min(w - 1, x + 3); i++) {
                float d = distance(src[j * w + i], target);
                if (d <= inner) touches = true;
                if (d > farthest) { farthest = d; solid = src[j * w + i]; }
            }
        if (!touches || farthest < own * 1.25f) return -1;
        float dot = 0, length = 0;
        for (int s = 0; s <= 16; s += 8) {
            float b = (target >> s) & 255, f = ((solid >> s) & 255) - b;
            dot += (((c >> s) & 255) - b) * f;
            length += f * f;
        }
        float k = Math.max(0, Math.min(1, dot / Math.max(1, length))), off = 0;
        for (int s = 0; s <= 16; s += 8) {
            float b = (target >> s) & 255, miss = ((c >> s) & 255) - (b + k * (((solid >> s) & 255) - b));
            off += miss * miss;
        }
        return off < 22 * 22 * 3 ? k : -1;          // a third colour is left alone
    }

    /**
     * Erases only pixels near the target colour inside a circle. Pixels that are partly that colour
     * (thin hair over the background) become half transparent and lose the background's tint.
     */
    static void eraseColor(int[] src, int[] color, byte[] mask, int w, int h, float cx, float cy, float r, int target, int tolerance) {
        float inner = tolerance * 1.2f, outer = inner * 1.6f + 6;
        int x0 = Math.max(0, (int) (cx - r)), y0 = Math.max(0, (int) (cy - r));
        int x1 = Math.min(w, (int) (cx + r) + 1), y1 = Math.min(h, (int) (cy + r) + 1);
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                float far = (float) Math.hypot(x - cx, y - cy) / r;
                if (far > 1) continue;
                int i = y * w + x;
                float keep = Math.max(0, Math.min(1, (distance(src[i], target) - inner) / (outer - inner)));
                float part = keep > 0 ? mixed(src, w, h, x, y, target, inner) : -1;
                if (part >= 0) keep = part;
                if (far > .85f) keep = 1 - (1 - keep) * (1 - far) / .15f;       // soft rim
                int v = Math.round(255 * keep);
                if (v >= a(mask[i])) continue;
                mask[i] = (byte) v;
                if (v > 0 && v < 255) {
                    int out = src[i] & 0xFF000000;
                    for (int s = 0; s <= 16; s += 8) {
                        float back = (target >> s) & 255, mixed = (src[i] >> s) & 255;
                        float own = back + (mixed - back) / Math.max(.25f, keep);
                        out |= Math.round(Math.max(0, Math.min(255, own))) << s;
                    }
                    color[i] = out;
                }
            }
    }

    /** shift < 0 shrinks the cut-out, > 0 grows it; feather softens the edge. */
    static byte[] edges(byte[] mask, int w, int h, int shift, int feather) {
        byte[] out = mask.clone();
        if (shift != 0) {
            boolean grow = shift > 0;
            int r = Math.abs(shift);
            byte[] tmp = mask.clone();
            for (int pass = 0; pass < 2; pass++) {
                byte[] from = pass == 0 ? mask : tmp, to = pass == 0 ? tmp : out;
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int best = a(from[y * w + x]);
                        for (int d = -r; d <= r; d++) {
                            int i = pass == 0 ? x + d : y + d;
                            if (i < 0 || i >= (pass == 0 ? w : h)) continue;
                            int v = a(from[pass == 0 ? y * w + i : i * w + x]);
                            best = grow ? Math.max(best, v) : Math.min(best, v);
                        }
                        to[y * w + x] = (byte) best;
                    }
            }
        }
        if (feather > 0) {
            float[] in = new float[w * h], soft = new float[w * h], tmp = new float[w * h];
            for (int i = 0; i < in.length; i++) in[i] = a(out[i]);
            box(in, soft, tmp, w, h, feather);
            box(soft, in, tmp, w, h, feather);
            for (int i = 0; i < in.length; i++) out[i] = (byte) Math.round(in[i]);
        }
        return out;
    }
}
