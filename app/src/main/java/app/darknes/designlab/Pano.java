package app.darknes.designlab;

/** Finds how two neighbouring photos overlap; plain Java on grey values. */
final class Pano {
    /** Returns {overlap width, vertical shift of the right picture}. */
    static int[] match(int[] left, int lw, int[] right, int rw, int h) {
        int most = (int) (Math.min(lw, rw) * .85f), least = Math.max(8, Math.min(lw, rw) / 12);
        int bestO = least, bestS = 0;
        double best = Double.MAX_VALUE;
        for (int o = least; o <= most; o += 4)
            for (int s = -h / 12; s <= h / 12; s += 4) {
                double d = score(left, lw, right, rw, h, o, s, 6);
                if (d < best) { best = d; bestO = o; bestS = s; }
            }
        int o0 = bestO, s0 = bestS;
        for (int o = Math.max(1, o0 - 4); o <= Math.min(most, o0 + 4); o++)
            for (int s = s0 - 4; s <= s0 + 4; s++) {
                double d = score(left, lw, right, rw, h, o, s, 3);
                if (d < best) { best = d; bestO = o; bestS = s; }
            }
        return new int[]{bestO, bestS};
    }

    private static double score(int[] l, int lw, int[] r, int rw, int h, int o, int s, int step) {
        long sum = 0, squares = 0;
        int n = 0;
        for (int y = Math.max(0, s); y < Math.min(h, h + s); y += step)
            for (int x = 0; x < o; x += step) {
                int d = l[y * lw + lw - o + x] - r[(y - s) * rw + x];
                sum += d;
                squares += (long) d * d;
                n++;
            }
        if (n < 20) return Double.MAX_VALUE;
        double mean = sum / (double) n;               // brightness differences between shots do not count
        return squares / (double) n - mean * mean;
    }
}
