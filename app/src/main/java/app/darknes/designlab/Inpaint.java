package app.darknes.designlab;

import java.util.Random;

/** Fills a marked hole with texture taken from around it (PatchMatch, coarse to fine). No Android here. */
final class Inpaint {
    private static final int R = 3;

    /** hole[i] true = replace. Returns new pixels; everything outside the hole is untouched. */
    static int[] fill(int[] px, boolean[] hole, int w, int h) {
        int[] out = px.clone();
        boolean any = false, all = true;
        for (boolean b : hole) { any |= b; all &= b; }
        if (!any || all) return out;
        solve(out, hole, w, h, new Random(7));
        return out;
    }

    private static void solve(int[] img, boolean[] hole, int w, int h, Random rnd) {
        boolean small = Math.min(w, h) <= 48 || Math.max(w, h) <= 72;
        if (small) spread(img, hole, w, h);
        else {
            int cw = (w + 1) / 2, ch = (h + 1) / 2;
            int[] coarse = new int[cw * ch];
            boolean[] ch2 = new boolean[cw * ch];
            for (int y = 0; y < ch; y++)
                for (int x = 0; x < cw; x++) {
                    int r = 0, g = 0, b = 0, n = 0;
                    boolean gap = false;
                    for (int v = y * 2; v < Math.min(h, y * 2 + 2); v++)
                        for (int u = x * 2; u < Math.min(w, x * 2 + 2); u++) {
                            if (hole[v * w + u]) { gap = true; continue; }
                            int p = img[v * w + u];
                            r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; n++;
                        }
                    ch2[y * cw + x] = gap;
                    if (n > 0) coarse[y * cw + x] = 0xFF000000 | (r / n) << 16 | (g / n) << 8 | b / n;
                }
            solve(coarse, ch2, cw, ch, rnd);
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++)
                    if (hole[y * w + x]) img[y * w + x] = coarse[(y / 2) * cw + x / 2];
        }
        refine(img, hole, w, h, rnd);
    }

    /** First guess on the smallest level: grow the surrounding colours inwards. */
    private static void spread(int[] img, boolean[] hole, int w, int h) {
        boolean[] todo = hole.clone();
        for (boolean more = true; more; ) {
            more = false;
            boolean[] next = todo.clone();
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    if (!todo[y * w + x]) continue;
                    int r = 0, g = 0, b = 0, n = 0;
                    for (int v = Math.max(0, y - 1); v <= Math.min(h - 1, y + 1); v++)
                        for (int u = Math.max(0, x - 1); u <= Math.min(w - 1, x + 1); u++) {
                            if (todo[v * w + u]) continue;
                            int p = img[v * w + u];
                            r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; n++;
                        }
                    if (n == 0) continue;
                    img[y * w + x] = 0xFF000000 | (r / n) << 16 | (g / n) << 8 | b / n;
                    next[y * w + x] = false;
                    more = true;
                }
            todo = next;
        }
    }

    private static void refine(int[] img, boolean[] hole, int w, int h, Random rnd) {
        // a patch may be copied from if none of it is in the hole
        boolean[] ok = new boolean[w * h];
        int[] sources = new int[w * h];
        int ns = 0;
        for (int y = R; y < h - R; y++)
            for (int x = R; x < w - R; x++) {
                boolean clean = true;
                for (int v = -R; v <= R && clean; v++)
                    for (int u = -R; u <= R; u++)
                        if (hole[(y + v) * w + x + u]) { clean = false; break; }
                if (clean) { ok[y * w + x] = true; sources[ns++] = y * w + x; }
            }
        if (ns == 0) return;
        // patches that touch the hole
        boolean[] target = new boolean[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (hole[y * w + x])
                    for (int v = Math.max(0, y - R); v <= Math.min(h - 1, y + R); v++)
                        for (int u = Math.max(0, x - R); u <= Math.min(w - 1, x + R); u++) target[v * w + u] = true;
        int[] match = new int[w * h];
        long[] cost = new long[w * h];
        for (int i = 0; i < w * h; i++)
            if (target[i]) {
                match[i] = sources[rnd.nextInt(ns)];
                cost[i] = distance(img, w, h, i, match[i], Long.MAX_VALUE);
            }
        int rounds = Math.max(w, h) > 300 ? 3 : 5;
        for (int round = 0; round < rounds; round++) {
            for (int i = 0; i < w * h; i++) if (target[i]) cost[i] = distance(img, w, h, i, match[i], Long.MAX_VALUE);
            for (int sweep = 0; sweep < 3; sweep++) {
                int dir = sweep % 2 == 0 ? 1 : -1;
                for (int k = 0; k < w * h; k++) {
                    int i = dir > 0 ? k : w * h - 1 - k;
                    if (!target[i]) continue;
                    int x = i % w, y = i / w;
                    // the neighbour's match, shifted by one, usually fits here too
                    if (x - dir >= 0 && x - dir < w && target[i - dir]) attempt(img, w, h, i, match[i - dir] + dir, ok, match, cost);
                    if (y - dir >= 0 && y - dir < h && target[i - dir * w]) attempt(img, w, h, i, match[i - dir * w] + dir * w, ok, match, cost);
                    for (int reach = Math.max(w, h); reach >= 1; reach /= 2) {
                        int bx = match[i] % w + rnd.nextInt(2 * reach + 1) - reach, by = match[i] / w + rnd.nextInt(2 * reach + 1) - reach;
                        if (bx >= 0 && by >= 0 && bx < w && by < h) attempt(img, w, h, i, by * w + bx, ok, match, cost);
                    }
                }
            }
            // every hole pixel takes a weighted vote of the patches covering it
            int[] next = img.clone();
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (!hole[i]) continue;
                    long least = Long.MAX_VALUE;
                    for (int v = -R; v <= R; v++)
                        for (int u = -R; u <= R; u++) {
                            int a = x + u, b = y + v;
                            if (a >= 0 && b >= 0 && a < w && b < h && target[b * w + a]) least = Math.min(least, cost[b * w + a]);
                        }
                    double r = 0, g = 0, bl = 0, sum = 0;
                    for (int v = -R; v <= R; v++)
                        for (int u = -R; u <= R; u++) {
                            int a = x + u, b = y + v;
                            if (a < 0 || b < 0 || a >= w || b >= h || !target[b * w + a]) continue;
                            int sx = match[b * w + a] % w - u, sy = match[b * w + a] / w - v;
                            if (sx < 0 || sy < 0 || sx >= w || sy >= h) continue;
                            int p = img[sy * w + sx];
                            // good patches count much more than bad ones, which keeps texture from washing out
                            double weight = Math.exp(-(cost[b * w + a] - least) / (least * .25 + 300.0));
                            r += ((p >> 16) & 255) * weight; g += ((p >> 8) & 255) * weight; bl += (p & 255) * weight; sum += weight;
                        }
                    if (sum > 0) next[i] = 0xFF000000 | (int) (r / sum) << 16 | (int) (g / sum) << 8 | (int) (bl / sum);
                }
            System.arraycopy(next, 0, img, 0, img.length);
        }
    }

    private static void attempt(int[] img, int w, int h, int i, int candidate, boolean[] ok, int[] match, long[] cost) {
        if (candidate < 0 || candidate >= w * h || !ok[candidate] || candidate == match[i]) return;
        long d = distance(img, w, h, i, candidate, cost[i]);
        if (d < cost[i]) { cost[i] = d; match[i] = candidate; }
    }

    private static long distance(int[] img, int w, int h, int t, int s, long limit) {
        int tx = t % w, ty = t / w;
        long sum = 0;
        int n = 0;
        for (int v = -R; v <= R; v++) {
            if (ty + v < 0 || ty + v >= h) continue;
            for (int u = -R; u <= R; u++) {
                if (tx + u < 0 || tx + u >= w) continue;
                int a = img[t + v * w + u], b = img[s + v * w + u];
                int r = ((a >> 16) & 255) - ((b >> 16) & 255), g = ((a >> 8) & 255) - ((b >> 8) & 255), bl = (a & 255) - (b & 255);
                sum += r * r + g * g + bl * bl;
                n++;
            }
            if (sum * 49 > limit && limit != Long.MAX_VALUE) return Long.MAX_VALUE;
        }
        return n == 0 ? Long.MAX_VALUE : sum * 49 / n;
    }
}
