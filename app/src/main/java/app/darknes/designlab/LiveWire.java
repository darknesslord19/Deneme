package app.darknes.designlab;

import java.util.ArrayList;

/** Magnetic selection: the cheapest path between two points, where strong picture edges are cheap. No Android here. */
final class LiveWire {
    final int w, h;
    private final byte[] cost;          // 1 on a strong edge .. 41 on flat ground
    private final float[] edge;         // gradient strength 0..1

    LiveWire(int[] px, int w, int h) {
        this.w = w;
        this.h = h;
        edge = new float[w * h];
        float max = 1;
        for (int y = 1; y < h - 1; y++)
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                float best = 0;
                for (int shift = 0; shift <= 24; shift += 8) {      // the strongest of blue, green, red and alpha
                    float gx = c(px, i - w + 1, shift) + 2 * c(px, i + 1, shift) + c(px, i + w + 1, shift)
                            - c(px, i - w - 1, shift) - 2 * c(px, i - 1, shift) - c(px, i + w - 1, shift);
                    float gy = c(px, i + w - 1, shift) + 2 * c(px, i + w, shift) + c(px, i + w + 1, shift)
                            - c(px, i - w - 1, shift) - 2 * c(px, i - w, shift) - c(px, i - w + 1, shift);
                    best = Math.max(best, gx * gx + gy * gy);
                }
                edge[i] = (float) Math.sqrt(best);
                max = Math.max(max, edge[i]);
            }
        // a clear edge should count as an edge even if the picture has a much harsher one somewhere
        float top = Math.max(60, max * .45f);
        cost = new byte[w * h];
        for (int i = 0; i < edge.length; i++) {
            edge[i] = Math.min(1, edge[i] / top);
            float flat = 1 - edge[i];
            cost[i] = (byte) (1 + Math.round(40 * flat * flat));
        }
    }

    private static int c(int[] px, int i, int shift) {
        int p = px[i];
        if (shift == 24) return p >>> 24;
        return (p >>> 24) == 0 ? 0 : (p >> shift) & 255;
    }

    /** The strongest edge pixel within r of the point, nearer ones preferred; the point itself on flat ground. */
    int snap(int x, int y, int r) {
        x = Math.max(0, Math.min(w - 1, x));
        y = Math.max(0, Math.min(h - 1, y));
        int best = y * w + x;
        float score = .12f;
        for (int v = Math.max(0, y - r); v <= Math.min(h - 1, y + r); v++)
            for (int u = Math.max(0, x - r); u <= Math.min(w - 1, x + r); u++) {
                double d = Math.hypot(u - x, v - y);
                if (d > r) continue;
                float s = edge[v * w + u] * (float) (1 - .5 * d / Math.max(1, r));
                if (s > score) { score = s; best = v * w + u; }
            }
        return best;
    }

    /** Pixel indices from a to b, both included. */
    int[] path(int a, int b) {
        if (a == b) return new int[]{a};
        int ax = a % w, ay = a / w, bx = b % w, by = b / w;
        int pad = 24 + Math.max(Math.abs(ax - bx), Math.abs(ay - by)) / 4;
        int x0 = Math.max(0, Math.min(ax, bx) - pad), x1 = Math.min(w - 1, Math.max(ax, bx) + pad);
        int y0 = Math.max(0, Math.min(ay, by) - pad), y1 = Math.min(h - 1, Math.max(ay, by) + pad);
        int bw = x1 - x0 + 1, bh = y1 - y0 + 1, n = bw * bh;
        int[] dist = new int[n], from = new int[n];
        java.util.Arrays.fill(dist, Integer.MAX_VALUE);
        // Dial's bucket queue: step costs are small whole numbers
        final int ring = 64 * 14;
        int[] head = new int[ring], next = new int[n * 8], item = new int[n * 8], at = new int[n * 8];
        java.util.Arrays.fill(head, -1);
        int used = 0, waiting = 0;
        int start = (ay - y0) * bw + ax - x0, goal = (by - y0) * bw + bx - x0;
        dist[start] = 0;
        item[0] = start; at[0] = 0; next[0] = -1; head[0] = 0; used = 1; waiting = 1;
        for (int d = 0; waiting > 0; d++) {
            int slot = d % ring;
            while (head[slot] >= 0) {
                int e = head[slot];
                head[slot] = next[e];
                waiting--;
                int i = item[e];
                if (at[e] != dist[i]) continue;
                if (i == goal) return trace(from, start, goal, bw, x0, y0);
                int x = i % bw, y = i / bw;
                for (int k = 0; k < 9; k++) {
                    int dx = k % 3 - 1, dy = k / 3 - 1, u = x + dx, v = y + dy;
                    if (k == 4 || u < 0 || v < 0 || u >= bw || v >= bh) continue;
                    int j = v * bw + u;
                    int nd = d + (cost[(v + y0) * w + u + x0] & 255) * (dx != 0 && dy != 0 ? 14 : 10) / 1;
                    if (nd >= dist[j]) continue;
                    dist[j] = nd;
                    from[j] = i;
                    int s = nd % ring;
                    item[used] = j; at[used] = nd; next[used] = head[s]; head[s] = used++;
                    waiting++;
                }
            }
        }
        return new int[]{a, b};
    }

    private int[] trace(int[] from, int start, int goal, int bw, int x0, int y0) {
        ArrayList<Integer> back = new ArrayList<>();
        for (int i = goal; ; i = from[i]) {
            back.add((i / bw + y0) * w + i % bw + x0);
            if (i == start) break;
        }
        int[] out = new int[back.size()];
        for (int i = 0; i < out.length; i++) out[i] = back.get(out.length - 1 - i);
        return out;
    }
}
