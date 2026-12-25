package app.darknes.designlab;

/**
 * The outlines a QR code is drawn with. Plain Java: everything comes out as polygons, so the same
 * code draws on the phone and in the desktop check (tools/QrCheck.java).
 * Outer outlines run clockwise and holes the other way, so one non-zero fill draws them all.
 */
final class QrShapes {
    interface Pen { void polygon(float[] xy); }

    static final String[] DOTS = {"Kare", "Yumuşak", "Nokta", "Akışkan", "Yatay", "Dikey", "Baklava", "Yıldız", "Işıltı", "Kalp",
            "Altıgen", "Artı", "Çarpı", "Yaprak", "Minik kare", "Halka", "Sekizgen", "Üçgen", "Damla", "Kelebek", "Çiçek",
            "Yonca", "Güneş", "Petek"};
    static final String[] FRAMES = {"Kare", "Hafif", "Yuvarlak", "Daire", "Yaprak", "Damla", "Sekizgen", "Kemer", "Sivri uç",
            "Pahlı", "Çapraz pah", "İçbükey", "Kabarık", "Boncuk", "Tırtık", "Parçalı", "Kalkan"};
    static final String[] BALLS = {"Kare", "Yuvarlak", "Daire", "Yaprak", "Damla", "Baklava", "Yıldız", "Kalp", "Yonca", "Parçalı",
            "Dokuz nokta", "Yatay", "Dikey", "Sekizgen", "Altıgen", "Kabarık", "Pahlı", "Çiçek", "Artı"};

    // ---------- the whole code ----------

    static boolean inEye(int n, int x, int y) { return (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7); }

    /** Data modules; hole = width in modules of the clear square for the logo (0 for none). */
    static void body(Pen pen, boolean[][] m, int style, float u, float hole) {
        int n = m.length;
        boolean[][] on = new boolean[n][n];
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++)
                on[y][x] = m[y][x] && !inEye(n, x, y)
                        && !(hole > 0 && Math.abs(x + .5f - n / 2f) < hole / 2 + .4f && Math.abs(y + .5f - n / 2f) < hole / 2 + .4f);
        boolean[][] used = new boolean[n][n];
        if (style == 23)                                        // some 2 x 2 blocks become one big cell
            for (int y = 0; y + 1 < n; y++)
                for (int x = 0; x + 1 < n; x++)
                    if (on[y][x] && on[y][x + 1] && on[y + 1][x] && on[y + 1][x + 1]
                            && !used[y][x] && !used[y][x + 1] && !used[y + 1][x] && !used[y + 1][x + 1] && (x * 7 + y * 3) % 4 == 0) {
                        used[y][x] = used[y][x + 1] = used[y + 1][x] = used[y + 1][x + 1] = true;
                        ngon(pen, (x + 1) * u, (y + 1) * u, u * 1.08f, 6, 30);
                    }
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++)
                if (on[y][x] && !used[y][x])
                    dot(pen, style, x * u, y * u, u, x + 1 < n && on[y][x + 1], y + 1 < n && on[y + 1][x]);
    }

    /** One data module in the square at (x, y) with side s. */
    static void dot(Pen p, int style, float x, float y, float s, boolean right, boolean below) {
        float cx = x + s / 2, cy = y + s / 2;
        switch (style) {
            case 0: rect(p, x, y, s * 1.01f, s * 1.01f); break;
            case 1: round(p, x + s * .02f, y + s * .02f, s * .96f, s * .96f, s * .3f); break;
            case 2: circle(p, cx, cy, s * .47f); break;
            case 3:
                circle(p, cx, cy, s * .5f);
                if (right) rect(p, cx, y, s, s);
                if (below) rect(p, x, cy, s, s);
                break;
            case 4:
                round(p, x, y + s * .08f, s, s * .84f, s * .42f);
                if (right) rect(p, cx, y + s * .08f, s, s * .84f);
                break;
            case 5:
                round(p, x + s * .08f, y, s * .84f, s, s * .42f);
                if (below) rect(p, x + s * .08f, cy, s * .84f, s);
                break;
            case 6: ngon(p, cx, cy, s * .58f, 4, 0); break;
            case 7: star(p, cx, cy + s * .03f, s * .66f, 5, .55f); break;
            case 8: star(p, cx, cy, s * .72f, 4, .5f); break;
            case 9: heart(p, x - s * .06f, y - s * .04f, s * 1.12f); break;
            case 10: ngon(p, cx, cy, s * .57f, 6, 30); break;
            case 11: cross(p, cx, cy, s * .5f, s * .46f, 0); break;
            case 12: cross(p, cx, cy, s * .62f, s * .46f, 45); break;
            case 13: corners(p, x, y, s * 1.01f, s * .5f, 0, s * .5f, 0, false); break;
            case 14: rect(p, x + s * .1f, y + s * .1f, s * .8f, s * .8f); break;
            case 15:
                circle(p, cx, cy, s * .5f);
                hole(p, cx, cy, s * .17f);
                break;
            case 16: ngon(p, cx, cy, s * .55f, 8, 22.5f); break;
            case 17: polygon(p, false, cx, y - s * .06f, x + s * 1.08f, y + s * .96f, x - s * .08f, y + s * .96f); break;
            case 18: corners(p, x + s * .02f, y + s * .02f, s * .96f, 0, s * .48f, s * .48f, s * .48f, false); break;
            case 19:
                circle(p, x + s * .3f, y + s * .34f, s * .31f);
                circle(p, x + s * .7f, y + s * .34f, s * .31f);
                circle(p, x + s * .34f, y + s * .72f, s * .25f);
                circle(p, x + s * .66f, y + s * .72f, s * .25f);
                rect(p, x + s * .32f, y + s * .28f, s * .36f, s * .5f);
                break;
            case 20: flower(p, cx, cy, s * .54f, 6); break;
            case 21: flower(p, cx, cy, s * .56f, 4); break;
            case 22: star(p, cx, cy, s * .62f, 8, .7f); break;
            default: ngon(p, cx, cy, s * .53f, 6, 30);
        }
    }

    // ---------- eyes ----------

    /** The three eyes. corner 0 is top left, 1 top right, 2 bottom left. */
    static void eyes(Pen pen, int n, int frame, int ball, float u) {
        float[][] at = {{0, 0}, {(n - 7) * u, 0}, {0, (n - 7) * u}};
        for (int k = 0; k < 3; k++) {
            frame(pen, frame, at[k][0], at[k][1], 7 * u, k);
            ball(pen, ball, at[k][0] + 2 * u, at[k][1] + 2 * u, 3 * u, k);
        }
    }

    /** Shapes with a pointed corner mirror each other, so their tips face the middle of the code. */
    private static Pen mirrored(Pen to, int k, float x, float y, float s) {
        if (k == 0) return to;
        return xy -> {
            float[] out = new float[xy.length];
            for (int i = 0; i < xy.length; i += 2) {      // reversed order keeps the winding direction
                int j = xy.length - 2 - i;
                out[j] = k == 1 ? 2 * x + s - xy[i] : xy[i];
                out[j + 1] = k == 2 ? 2 * y + s - xy[i + 1] : xy[i + 1];
            }
            to.polygon(out);
        };
    }

    static void frame(Pen to, int style, float x, float y, float s, int k) {
        float u = s / 7, in = s - 2 * u, ix = x + u, iy = y + u, cx = x + s / 2, cy = y + s / 2;
        Pen p = style == 4 || style == 5 || style == 8 || style == 10 ? mirrored(to, k, x, y, s) : to;
        switch (style) {
            case 1: ring(p, x, y, s, u, same(.14f)); break;
            case 2: ring(p, x, y, s, u, same(.28f)); break;
            case 3: circle(p, cx, cy, s / 2); hole(p, cx, cy, s / 2 - u); break;
            case 4: ring(p, x, y, s, u, new float[]{0, .45f, 0, .45f}); break;
            case 5: ring(p, x, y, s, u, new float[]{.5f, .5f, 0, .5f}); break;
            case 6: chamfer(p, x, y, s, s * .26f, 15, false); chamfer(p, ix, iy, in, in * .26f, 15, true); break;
            case 7: ring(p, x, y, s, u, new float[]{.5f, .5f, .08f, .08f}); break;
            case 8: ring(p, x, y, s, u, new float[]{0, .4f, .4f, .4f}); break;
            case 9: chamfer(p, x, y, s, s * .13f, 15, false); chamfer(p, ix, iy, in, in * .1f, 15, true); break;
            case 10: chamfer(p, x, y, s, s * .3f, 2 | 8, false); chamfer(p, ix, iy, in, in * .3f, 2 | 8, true); break;
            case 11: concave(p, x, y, s, u * 1.1f, false); concave(p, ix, iy, in, u * .7f, true); break;
            case 12: squircle(p, x, y, s, false); squircle(p, ix, iy, in, true); break;
            case 13:                                            // beads that overlap into a ring
                for (int i = 0; i < 24; i++) {
                    float t = i < 6 ? i : i < 12 ? 6 : i < 18 ? 18 - i : 0;
                    float v = i < 6 ? 0 : i < 12 ? i - 6 : i < 18 ? 6 : 24 - i;
                    circle(p, x + (t + .5f) * u, y + (v + .5f) * u, u * .58f);
                }
                break;
            case 14:                                            // small squares with hairline gaps
                for (int i = 0; i < 7; i++)
                    for (int j = 0; j < 7; j++)
                        if (i == 0 || j == 0 || i == 6 || j == 6) round(p, x + i * u + u * .04f, y + j * u + u * .04f, u * .92f, u * .92f, u * .2f);
                break;
            case 15: {                                          // four corners and four bars
                float gap = u * .18f, third = 2.2f * u;
                for (int i = 0; i < 2; i++)
                    for (int j = 0; j < 2; j++) {
                        float ax = i == 0 ? x : x + s - third, ay = j == 0 ? y : y + s - u;
                        rect(p, ax, ay, third, u);
                        rect(p, i == 0 ? x : x + s - u, j == 0 ? y + u - .5f : y + s - third, u, third - u + .5f);
                    }
                rect(p, x + third + gap, y, s - 2 * (third + gap), u);
                rect(p, x + third + gap, y + s - u, s - 2 * (third + gap), u);
                rect(p, x, y + third + gap, u, s - 2 * (third + gap));
                rect(p, x + s - u, y + third + gap, u, s - 2 * (third + gap));
                break;
            }
            case 16: ring(p, x, y, s, u, new float[]{.08f, .08f, .5f, .5f}); break;
            default: ring(p, x, y, s, u, same(0));
        }
    }

    static void ball(Pen to, int style, float x, float y, float s, int k) {
        float cx = x + s / 2, cy = y + s / 2, t = s / 3;
        Pen p = style == 3 || style == 4 ? mirrored(to, k, x, y, s) : to;
        switch (style) {
            case 1: round(p, x, y, s, s, s * .25f); break;
            case 2: circle(p, cx, cy, s / 2); break;
            case 3: corners(p, x, y, s, 0, s * .45f, 0, s * .45f, false); break;
            case 4: corners(p, x, y, s, s * .5f, s * .5f, 0, s * .5f, false); break;
            case 5: ngon(p, cx, cy, s * .66f, 4, 0); break;
            case 6: star(p, cx, cy + s * .04f, s * .72f, 5, .58f); break;
            case 7: heart(p, x - s * .06f, y - s * .04f, s * 1.12f); break;
            case 8: flower(p, cx, cy, s * .58f, 4); break;
            case 9:                                             // cut into pieces, with a plus in the middle
                for (int i = 0; i < 3; i++)
                    for (int j = 0; j < 3; j++) {
                        float g = s * .025f;
                        boolean arm = i == 1 || j == 1;
                        rect(p, x + i * t + (arm && i != 1 ? -g : g), y + j * t + (arm && j != 1 ? -g : g), t - (arm ? 0 : 2 * g), t - (arm ? 0 : 2 * g));
                    }
                break;
            case 10:
                for (int i = 0; i < 3; i++)
                    for (int j = 0; j < 3; j++) circle(p, x + (i + .5f) * t, y + (j + .5f) * t, t * .52f);
                break;
            case 11: for (int i = 0; i < 3; i++) round(p, x, y + i * t + t * .05f, s, t * .9f, t * .45f); break;
            case 12: for (int i = 0; i < 3; i++) round(p, x + i * t + t * .05f, y, t * .9f, s, t * .45f); break;
            case 13: ngon(p, cx, cy, s * .56f, 8, 22.5f); break;
            case 14: ngon(p, cx, cy, s * .58f, 6, 30); break;
            case 15: squircle(p, x, y, s, false); break;
            case 16: chamfer(p, x, y, s, s * .22f, 15, false); break;
            case 17: flower(p, cx, cy, s * .57f, 8); break;
            case 18: cross(p, cx, cy, s * .55f, s * .62f, 0); break;
            default: rect(p, x, y, s, s);
        }
    }

    // ---------- outlines ----------

    private static float[] same(float r) { return new float[]{r, r, r, r}; }

    /** A frame one module wide; r = corner radius as a share of the side (tl, tr, br, bl). */
    private static void ring(Pen p, float x, float y, float s, float u, float[] r) {
        float in = s - 2 * u;
        corners(p, x, y, s, r[0] * s, r[1] * s, r[2] * s, r[3] * s, false);
        corners(p, x + u, y + u, in, r[0] * in, r[1] * in, r[2] * in, r[3] * in, true);
    }

    /** Sends the points on, turned around if their direction is not the wanted one. */
    static void send(Pen p, float[] xy, boolean reverse) {
        double area = 0;
        for (int i = 0; i < xy.length; i += 2) {
            int j = (i + 2) % xy.length;
            area += (double) xy[i] * xy[j + 1] - (double) xy[j] * xy[i + 1];
        }
        if ((area > 0) != !reverse) {
            float[] back = new float[xy.length];
            for (int i = 0; i < xy.length; i += 2) {
                back[i] = xy[xy.length - 2 - i];
                back[i + 1] = xy[xy.length - 1 - i];
            }
            xy = back;
        }
        p.polygon(xy);
    }

    private static void polygon(Pen p, boolean reverse, float... xy) { send(p, xy, reverse); }

    static void rect(Pen p, float x, float y, float w, float h) { polygon(p, false, x, y, x + w, y, x + w, y + h, x, y + h); }

    private static void arc(float[] out, int[] at, float cx, float cy, float r, double from, double to) {
        for (int i = 0; i <= 10; i++) {
            double a = Math.toRadians(from + (to - from) * i / 10);
            out[at[0]++] = cx + (float) (r * Math.cos(a));
            out[at[0]++] = cy + (float) (r * Math.sin(a));
        }
    }

    private static void corners(Pen p, float x, float y, float s, float tl, float tr, float br, float bl, boolean reverse) {
        float[] o = new float[4 * 22];
        int[] at = {0};
        arc(o, at, x + tl, y + tl, tl, 180, 270);
        arc(o, at, x + s - tr, y + tr, tr, 270, 360);
        arc(o, at, x + s - br, y + s - br, br, 0, 90);
        arc(o, at, x + bl, y + s - bl, bl, 90, 180);
        send(p, o, reverse);
    }

    private static void round(Pen p, float x, float y, float w, float h, float r) {
        float[] o = new float[4 * 22];
        int[] at = {0};
        arc(o, at, x + r, y + r, r, 180, 270);
        arc(o, at, x + w - r, y + r, r, 270, 360);
        arc(o, at, x + w - r, y + h - r, r, 0, 90);
        arc(o, at, x + r, y + h - r, r, 90, 180);
        send(p, o, false);
    }

    private static void concave(Pen p, float x, float y, float s, float r, boolean reverse) {
        float[] o = new float[4 * 22];
        int[] at = {0};
        arc(o, at, x, y, r, 90, 0);
        arc(o, at, x + s, y, r, 180, 90);
        arc(o, at, x + s, y + s, r, 270, 180);
        arc(o, at, x, y + s, r, 360, 270);
        send(p, o, reverse);
    }

    /** Which corners are cut: 1 top left, 2 top right, 4 bottom right, 8 bottom left. */
    private static void chamfer(Pen p, float x, float y, float s, float c, int which, boolean reverse) {
        float a = (which & 1) != 0 ? c : 0, b = (which & 2) != 0 ? c : 0, d = (which & 4) != 0 ? c : 0, e = (which & 8) != 0 ? c : 0;
        polygon(p, reverse, x + a, y, x + s - b, y, x + s, y + b, x + s, y + s - d,
                x + s - d, y + s, x + e, y + s, x, y + s - e, x, y + a);
    }

    private static void squircle(Pen p, float x, float y, float s, boolean reverse) {
        float[] o = new float[96];
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, c = Math.cos(a), n = Math.sin(a);
            o[2 * i] = x + s / 2 + (float) (s / 2 * Math.signum(c) * Math.sqrt(Math.abs(c)));
            o[2 * i + 1] = y + s / 2 + (float) (s / 2 * Math.signum(n) * Math.sqrt(Math.abs(n)));
        }
        send(p, o, reverse);
    }

    static void circle(Pen p, float cx, float cy, float r) { ngon(p, cx, cy, r, 32, 0); }

    private static void hole(Pen p, float cx, float cy, float r) {
        send(p, ring(cx, cy, r, 32, 0), true);
    }

    private static float[] ring(float cx, float cy, float r, int sides, float turn) {
        float[] o = new float[sides * 2];
        for (int i = 0; i < sides; i++) {
            double a = Math.toRadians(turn) + i * 2 * Math.PI / sides;
            o[2 * i] = cx + (float) (r * Math.cos(a));
            o[2 * i + 1] = cy + (float) (r * Math.sin(a));
        }
        return o;
    }

    static void ngon(Pen p, float cx, float cy, float r, int sides, float turn) { send(p, ring(cx, cy, r, sides, turn), false); }

    private static void star(Pen p, float cx, float cy, float r, int points, float inner) {
        float[] o = new float[points * 4];
        for (int i = 0; i < points * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / points;
            float q = i % 2 == 0 ? r : r * inner;
            o[2 * i] = cx + (float) (q * Math.cos(a));
            o[2 * i + 1] = cy + (float) (q * Math.sin(a));
        }
        send(p, o, false);
    }

    private static void flower(Pen p, float cx, float cy, float r, int petals) {
        float pr = petals > 4 ? r * .36f : r * .48f, d = r - pr;
        for (int i = 0; i < petals; i++) {
            double a = (petals == 4 ? Math.PI / 4 : 0) + i * 2 * Math.PI / petals;
            circle(p, cx + (float) (d * Math.cos(a)), cy + (float) (d * Math.sin(a)), pr);
        }
        circle(p, cx, cy, d * 1.05f);
    }

    private static void cross(Pen p, float cx, float cy, float arm, float thick, float turn) {
        float h = thick / 2;
        float[] o = {-h, -arm, h, -arm, h, -h, arm, -h, arm, h, h, h, h, arm, -h, arm, -h, h, -arm, h, -arm, -h, -h, -h};
        double c = Math.cos(Math.toRadians(turn)), n = Math.sin(Math.toRadians(turn));
        float[] out = new float[o.length];
        for (int i = 0; i < o.length; i += 2) {
            out[i] = cx + (float) (o[i] * c - o[i + 1] * n);
            out[i + 1] = cy + (float) (o[i] * n + o[i + 1] * c);
        }
        send(p, out, false);
    }

    private static void heart(Pen p, float x, float y, float s) {
        float[] o = new float[80];
        for (int i = 0; i < 40; i++) {
            double t = i * Math.PI / 20, n = Math.sin(t);
            double hx = 16 * n * n * n, hy = 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t);
            o[2 * i] = x + s / 2 + (float) (hx * s / 34);
            o[2 * i + 1] = y + s * .46f - (float) (hy * s / 34);
        }
        send(p, o, false);
    }
}
