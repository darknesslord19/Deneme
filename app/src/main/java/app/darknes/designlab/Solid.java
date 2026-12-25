package app.darknes.designlab;

import java.util.Arrays;

/**
 * Turns a flat cut-out into a solid and draws it with a small software renderer. The outline comes from
 * marching squares, so the silhouette is smooth, and light is worked out per pixel. No Android here.
 */
final class Solid {
    // settings, by index
    static final int YAW = 0, PITCH = 1, ROLL = 2, THICK = 3, ROUND = 4, SHADE = 5, GLOSS = 6, LIGHT = 7,
            LENS = 8, MATERIAL = 9, PROFILE = 10, SHADOW = 11, BACK = 12;

    static int[] defaults() { return new int[]{-22, -10, 0, 35, 70, 55, 35, -40, 35, 0, 0, 1, 0}; }

    private final int tw, th, step, cols, rows;
    private final int[] tex;
    private final float[] dist;
    private final float maxDist;

    // mesh: x, y (picture pixels, centred), depth factor, texture u, v
    private float[] px = new float[1024], py = new float[1024], pd = new float[1024];
    private int[] pu = new int[1024], pv = new int[1024];
    private int points;
    private int[] caps = new int[4096], walls = new int[1024];
    private int capCount, wallCount;

    Solid(int[] pixels, int w, int h) {
        tw = w;
        th = h;
        tex = bleed(pixels, w, h);
        dist = distance(pixels, w, h);
        float m = 1;
        for (float d : dist) m = Math.max(m, d);
        maxDist = m;
        step = Math.max(2, Math.round(Math.max(w, h) / 220f));
        cols = (w - 1) / step + 3;          // one empty ring around closes outlines that touch the border
        rows = (h - 1) / step + 3;
        build(pixels);
        smoothOutline();
    }

    /** Spreads edge colours outwards so that the rim never samples an empty pixel. */
    private static int[] bleed(int[] px, int w, int h) {
        int[] out = px.clone();
        for (int pass = 0; pass < 4; pass++) {
            int[] from = out.clone();
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if ((from[i] >>> 24) >= 200) continue;
                    int best = from[i];
                    if (x > 0 && (from[i - 1] >>> 24) > (best >>> 24)) best = from[i - 1];
                    if (x < w - 1 && (from[i + 1] >>> 24) > (best >>> 24)) best = from[i + 1];
                    if (y > 0 && (from[i - w] >>> 24) > (best >>> 24)) best = from[i - w];
                    if (y < h - 1 && (from[i + w] >>> 24) > (best >>> 24)) best = from[i + w];
                    out[i] = best;
                }
        }
        return out;
    }

    private static float[] distance(int[] px, int w, int h) {
        float[] d = new float[w * h];
        for (int i = 0; i < d.length; i++) d[i] = (px[i] >>> 24) >= 128 ? 1e9f : 0;
        for (int pass = 0; pass < 2; pass++) {
            int s = pass == 0 ? 1 : -1;
            for (int b = 0; b < h; b++)
                for (int a = 0; a < w; a++) {
                    int x = pass == 0 ? a : w - 1 - a, y = pass == 0 ? b : h - 1 - b, i = y * w + x;
                    if (d[i] == 0) continue;
                    int xp = x - s, xn = x + s, yp = y - s;
                    d[i] = Math.min(d[i], xp < 0 || xp >= w ? 1 : d[i - s] + 1);
                    d[i] = Math.min(d[i], yp < 0 || yp >= h ? 1 : d[i - s * w] + 1);
                    if (yp >= 0 && yp < h && xp >= 0 && xp < w) d[i] = Math.min(d[i], d[i - s * w - s] + 1.414f);
                    if (yp >= 0 && yp < h && xn >= 0 && xn < w) d[i] = Math.min(d[i], d[i - s * w + s] + 1.414f);
                }
        }
        return d;
    }

    private int point(float x, float y, float d, int u, int v) {
        if (points == px.length) {
            int n = points * 2;
            px = Arrays.copyOf(px, n); py = Arrays.copyOf(py, n); pd = Arrays.copyOf(pd, n);
            pu = Arrays.copyOf(pu, n); pv = Arrays.copyOf(pv, n);
        }
        px[points] = x - tw / 2f; py[points] = y - th / 2f; pd[points] = d; pu[points] = u; pv[points] = v;
        return points++;
    }

    private void build(int[] pixels) {
        float[] field = new float[cols * rows];         // positive inside the picture
        int[] corner = new int[cols * rows], acrossId = new int[cols * rows], downId = new int[cols * rows];
        Arrays.fill(corner, -1);
        Arrays.fill(acrossId, -1);
        Arrays.fill(downId, -1);
        for (int j = 0; j < rows; j++)
            for (int i = 0; i < cols; i++) {
                int x = (i - 1) * step, y = (j - 1) * step;
                boolean outside = i == 0 || j == 0 || i == cols - 1 || j == rows - 1;
                int u = Math.max(0, Math.min(tw - 1, x)), v = Math.max(0, Math.min(th - 1, y));
                field[j * cols + i] = outside ? -127.5f : coverage(pixels, u, v) - 127.5f;
            }
        int[] poly = new int[8];
        boolean[] cut = new boolean[8];
        for (int j = 0; j < rows - 1; j++)
            for (int i = 0; i < cols - 1; i++) {
                int[] c = {j * cols + i, j * cols + i + 1, (j + 1) * cols + i + 1, (j + 1) * cols + i};
                int n = 0;
                for (int k = 0; k < 4; k++) {
                    int a = c[k], b = c[(k + 1) % 4];
                    boolean in = field[a] > 0;
                    if (in) {
                        if (corner[a] < 0) corner[a] = cornerPoint(a);
                        cut[n] = false;
                        poly[n++] = corner[a];
                    }
                    if (in != field[b] > 0) {
                        boolean flat = k % 2 == 0;                  // top and bottom sides run across
                        int key = Math.min(a, b);
                        int[] ids = flat ? acrossId : downId;
                        if (ids[key] < 0) ids[key] = crossing(a, b, field);
                        cut[n] = true;
                        poly[n++] = ids[key];
                    }
                }
                for (int k = 1; k + 1 < n; k++) {
                    if (capCount + 3 > caps.length) caps = Arrays.copyOf(caps, caps.length * 2);
                    caps[capCount++] = poly[0];
                    caps[capCount++] = poly[k];
                    caps[capCount++] = poly[k + 1];
                }
                for (int k = 0; k < n; k++) {
                    int m = (k + 1) % n;
                    if (!cut[k] || !cut[m]) continue;
                    if (wallCount + 2 > walls.length) walls = Arrays.copyOf(walls, walls.length * 2);
                    walls[wallCount++] = poly[k];
                    walls[wallCount++] = poly[m];
                }
            }
    }

    /** Mean alpha around a grid point, so that the outline lands between pixels instead of on steps. */
    private float coverage(int[] pixels, int u, int v) {
        int r = step / 2, sum = 0, n = 0;
        for (int y = v - r; y <= v + r; y++)
            for (int x = u - r; x <= u + r; x++) {
                sum += x < 0 || y < 0 || x >= tw || y >= th ? 0 : pixels[y * tw + x] >>> 24;
                n++;
            }
        return sum / (float) n;
    }

    /** Evens out the small zigzags of the outline; real corners (sharper than 40 degrees) stay put. */
    private void smoothOutline() {
        int[] one = new int[points], two = new int[points];
        Arrays.fill(one, -1);
        Arrays.fill(two, -1);
        for (int t = 0; t < wallCount; t += 2) { two[walls[t]] = walls[t + 1]; one[walls[t + 1]] = walls[t]; }
        for (int pass = 0; pass < 3; pass++) {
            float[] x = Arrays.copyOf(px, points), y = Arrays.copyOf(py, points);
            for (int i = 0; i < points; i++) {
                int a = one[i], b = two[i];
                if (a < 0 || b < 0) continue;
                // look two points away so that one grid step does not pass for a corner
                int aa = one[a] < 0 ? a : one[a], bb = two[b] < 0 ? b : two[b];
                double d = Math.atan2(y[bb] - y[i], x[bb] - x[i]) - Math.atan2(y[i] - y[aa], x[i] - x[aa]);
                if (Math.abs(Math.atan2(Math.sin(d), Math.cos(d))) > .7) continue;
                px[i] = (x[a] + 2 * x[i] + x[b]) / 4;
                py[i] = (y[a] + 2 * y[i] + y[b]) / 4;
            }
        }
    }

    private int cornerPoint(int a) {
        int x = (a % cols - 1) * step, y = (a / cols - 1) * step;
        int u = Math.max(0, Math.min(tw - 1, x)), v = Math.max(0, Math.min(th - 1, y));
        return point(x, y, dist[v * tw + u], u, v);
    }

    private int crossing(int a, int b, float[] field) {
        float t = field[a] / (field[a] - field[b]);
        float ax = (a % cols - 1) * step, ay = (a / cols - 1) * step, bx = (b % cols - 1) * step, by = (b / cols - 1) * step;
        float x = ax + (bx - ax) * t, y = ay + (by - ay) * t;
        float ix = field[a] > 0 ? ax : bx, iy = field[a] > 0 ? ay : by;       // colour from just inside
        int u = Math.max(0, Math.min(tw - 1, Math.round(x + (ix - x) * .6f)));
        int v = Math.max(0, Math.min(th - 1, Math.round(y + (iy - y) * .6f)));
        return point(Math.max(0, Math.min(tw, x)), Math.max(0, Math.min(th, y)), 0, u, v);
    }

    /** Side of the square picture that render() returns at scale 1. */
    int side() { return (int) (Math.hypot(tw, th) * 1.25); }

    /** ARGB pixels of a square of side() * scale. */
    int[] render(int[] o, float scale) {
        int side = Math.max(8, Math.round(side() * scale));
        int[] out = new int[side * side];
        float[] z = new float[side * side];
        Arrays.fill(z, Float.MAX_VALUE);
        float half = o[THICK] * Math.max(tw, th) / 1000f + .5f;
        float round = o[ROUND] / 100f, reach = Math.max(2, o[PROFILE] == 1 ? Math.min(maxDist, Math.max(tw, th) * .06f) : maxDist);

        float[] depth = new float[points];
        for (int i = 0; i < points; i++) {
            float t = Math.min(1, pd[i] / reach);
            float shape = o[PROFILE] == 2 ? 1 : o[PROFILE] == 1 ? t : (float) Math.sqrt(Math.max(0, 1 - (1 - t) * (1 - t)));
            depth[i] = half * (o[PROFILE] == 2 ? 1 : 1 - round + round * shape);
        }

        double ry = Math.toRadians(o[YAW]), rx = Math.toRadians(o[PITCH]), rz = Math.toRadians(o[ROLL]);
        float cy = (float) Math.cos(ry), sy = (float) Math.sin(ry), cx = (float) Math.cos(rx), sx = (float) Math.sin(rx),
                cz = (float) Math.cos(rz), sz = (float) Math.sin(rz);
        float camera = side() * (6f - o[LENS] * .045f);

        // two copies of every point: front (0) and back (1)
        float[][] view = new float[3][points * 2], screen = new float[2][points * 2];
        for (int i = 0; i < points; i++)
            for (int f = 0; f < 2; f++) {
                int k = i * 2 + f;
                float x = px[i], y = py[i], w = f == 0 ? -depth[i] : depth[i];
                float x1 = x * cz - y * sz, y1 = x * sz + y * cz;
                float x2 = x1 * cy + w * sy, w2 = -x1 * sy + w * cy;
                float y3 = y1 * cx - w2 * sx, w3 = y1 * sx + w2 * cx;
                view[0][k] = x2; view[1][k] = y3; view[2][k] = w3;
                float p = camera / (camera + w3) * scale;
                screen[0][k] = side / 2f + x2 * p;
                screen[1][k] = side / 2f + y3 * p;
            }

        // smooth normals, pointing out of the solid
        float[][] cap = new float[3][points * 2], wall = new float[3][points * 2];
        float[] mirror = {sz, cz};
        for (int t = 0; t < capCount; t += 3)
            for (int f = 0; f < 2; f++) {
                int a = caps[t] * 2 + f, b = caps[t + 1] * 2 + f, c = caps[t + 2] * 2 + f;
                float[] n = cross(view, a, b, c);
                // the flat direction of this face of the solid, after rotation
                float s = f == 0 ? -1 : 1;
                if (n[0] * (sy) * s + n[1] * (-cy * sx) * s + n[2] * (cy * cx) * s < 0) { n[0] = -n[0]; n[1] = -n[1]; n[2] = -n[2]; }
                add(cap, a, n); add(cap, b, n); add(cap, c, n);
            }
        float[] ox = new float[points], oy = new float[points];        // outward direction in the picture plane
        for (int t = 0; t < wallCount; t += 2) {
            int a = walls[t], b = walls[t + 1];
            float len = (float) Math.hypot(py[b] - py[a], px[b] - px[a]);
            if (len < 1e-4f) continue;
            float nx = (py[b] - py[a]) / len, ny = -(px[b] - px[a]) / len;
            ox[a] += nx; oy[a] += ny; ox[b] += nx; oy[b] += ny;
        }
        for (int t = 0; t < wallCount; t += 2) {
            int a = walls[t], b = walls[t + 1];
            // the polygon walk has the inside on its right hand side (screen axes), so (dy, -dx) points out
            float nx = py[b] - py[a], ny = -(px[b] - px[a]);
            float len = (float) Math.hypot(nx, ny);
            if (len < 1e-4f) continue;
            nx /= len; ny /= len;
            for (int end : new int[]{a, b}) {
                // at a sharp corner each side keeps its own direction
                float l = (float) Math.hypot(ox[end], oy[end]);
                float ex = l > 0 ? ox[end] / l : nx, ey = l > 0 ? oy[end] / l : ny;
                if (ex * nx + ey * ny < .8f) { ex = nx; ey = ny; }
                float x1 = ex * cz - ey * sz, y1 = ex * sz + ey * cz;
                float x2 = x1 * cy, w2 = -x1 * sy;
                float[] n = {x2, y1 * cx - w2 * sx, y1 * sx + w2 * cx};
                for (int f = 0; f < 2; f++) add(wall, end * 2 + f, n);
            }
        }

        double la = Math.toRadians(o[LIGHT]);
        float[] light = norm((float) Math.sin(la) * .75f, -.55f, -(float) Math.cos(la) * .75f - .1f);
        float[] halfway = norm(light[0], light[1], light[2] - 1);
        Raster r = new Raster(out, z, side, screen, view, o, light, halfway);

        for (int t = 0; t < capCount; t += 3)
            for (int f = 0; f < 2; f++) {
                int a = caps[t], b = caps[t + 1], c = caps[t + 2];
                r.triangle(a * 2 + f, b * 2 + f, c * 2 + f, cap, pu[a], pv[a], pu[b], pv[b], pu[c], pv[c],
                        f == 1 && o[BACK] == 1, 1);
            }
        for (int t = 0; t < wallCount; t += 2) {
            int a = walls[t], b = walls[t + 1];
            if (depth[a] + depth[b] < 1) continue;
            r.triangle(a * 2, b * 2, a * 2 + 1, wall, pu[a], pv[a], pu[b], pv[b], pu[a], pv[a], false, .8f);
            r.triangle(b * 2, b * 2 + 1, a * 2 + 1, wall, pu[b], pv[b], pu[b], pv[b], pu[a], pv[a], false, .8f);
        }
        if (o[SHADOW] == 1) floorShadow(out, side);
        return out;
    }

    private static void add(float[][] n, int i, float[] v) { n[0][i] += v[0]; n[1][i] += v[1]; n[2][i] += v[2]; }

    private static float[] cross(float[][] v, int a, int b, int c) {
        float ux = v[0][b] - v[0][a], uy = v[1][b] - v[1][a], uz = v[2][b] - v[2][a];
        float vx = v[0][c] - v[0][a], vy = v[1][c] - v[1][a], vz = v[2][c] - v[2][a];
        return new float[]{uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx};
    }

    private static float[] norm(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    private final class Raster {
        final int[] out, o;
        final float[] z, light, halfway;
        final int side;
        final float[][] screen, view;

        Raster(int[] out, float[] z, int side, float[][] screen, float[][] view, int[] o, float[] light, float[] halfway) {
            this.out = out; this.z = z; this.side = side; this.screen = screen; this.view = view;
            this.o = o; this.light = light; this.halfway = halfway;
        }

        void triangle(int a, int b, int c, float[][] n, int ua, int va, int ub, int vb, int uc, int vc, boolean plain, float tone) {
            float ax = screen[0][a], ay = screen[1][a], bx = screen[0][b], by = screen[1][b], cx = screen[0][c], cy = screen[1][c];
            float area = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay);
            if (Math.abs(area) < 1e-5f) return;
            int x0 = Math.max(0, (int) Math.min(ax, Math.min(bx, cx))), x1 = Math.min(side - 1, (int) Math.max(ax, Math.max(bx, cx)) + 1);
            int y0 = Math.max(0, (int) Math.min(ay, Math.min(by, cy))), y1 = Math.min(side - 1, (int) Math.max(ay, Math.max(by, cy)) + 1);
            float za = view[2][a], zb = view[2][b], zc = view[2][c];
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++) {
                    float qx = x + .5f, qy = y + .5f;
                    float wa = ((bx - qx) * (cy - qy) - (cx - qx) * (by - qy)) / area;
                    float wb = ((cx - qx) * (ay - qy) - (ax - qx) * (cy - qy)) / area;
                    float wc = 1 - wa - wb;
                    if (wa < -.001f || wb < -.001f || wc < -.001f) continue;
                    int i = y * side + x;
                    float deep = wa * za + wb * zb + wc * zc;
                    if (deep >= z[i]) continue;
                    z[i] = deep;
                    int u = Math.max(0, Math.min(tw - 1, Math.round(wa * ua + wb * ub + wc * uc)));
                    int v = Math.max(0, Math.min(th - 1, Math.round(wa * va + wb * vb + wc * vc)));
                    float nx = wa * n[0][a] + wb * n[0][b] + wc * n[0][c], ny = wa * n[1][a] + wb * n[1][b] + wc * n[1][c],
                            nz = wa * n[2][a] + wb * n[2][b] + wc * n[2][c];
                    float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (len > 0) { nx /= len; ny /= len; nz /= len; }
                    out[i] = shade(plain ? 0xFFB8BDB2 : tex[v * tw + u], nx, ny, nz, tone);
                }
        }

        private int shade(int color, float nx, float ny, float nz, float tone) {
            float r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
            float diffuse = Math.max(0, nx * light[0] + ny * light[1] + nz * light[2]);
            float s = Math.max(0, nx * halfway[0] + ny * halfway[1] + nz * halfway[2]);
            s *= s; s *= s; s *= s; float broad = s; s *= s; s *= s;            // s = dot^32
            float shade = o[SHADE] / 100f, gloss = o[GLOSS] / 100f;
            float shine = s * gloss * 210;
            float lit = (1 + shade * (diffuse - .72f) * 1.15f) * (1 - (1 - tone) * Math.min(1, shade * 2));
            int material = o[MATERIAL];
            if (material == 1 || material == 2) {                  // gold, chrome: a painted sky and floor to reflect
                float lum = (r * .3f + g * .59f + b * .11f) / 255f;
                float mirror = .5f - ny * .9f + nx * .25f;
                float band = .55f + .45f * (float) Math.sin(mirror * 5.2f);
                float v = (.45f + .2f * lum + .5f * band) * lit;
                if (material == 1) { r = 232 * v; g = 180 * v; b = 66 * v; }
                else { r = 190 * v; g = 200 * v; b = 214 * v; }
                shine = broad * (.35f + gloss) * 190;
            } else if (material == 3) {                            // glossy plastic
                r *= lit; g *= lit; b *= lit;
                shine = s * 160 + broad * 45 + s * gloss * 90;
            } else if (material == 4) {                            // clay
                r = 214 * lit; g = 196 * lit; b = 176 * lit;
                shine = 0;
            } else {
                r *= lit; g *= lit; b *= lit;
            }
            return 0xFF000000 | byteOf(r + shine) << 16 | byteOf(g + shine) << 8 | byteOf(b + shine * (material == 1 ? .6f : 1));
        }
    }

    private static int byteOf(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    /** A soft patch on the floor below the object. */
    private static void floorShadow(int[] out, int side) {
        int left = side, right = 0, bottom = 0;
        for (int y = 0; y < side; y++)
            for (int x = 0; x < side; x++)
                if (out[y * side + x] >>> 24 > 0) { left = Math.min(left, x); right = Math.max(right, x); bottom = y; }
        if (right <= left) return;
        float cx = (left + right) / 2f, rx = (right - left) * .55f, ry = Math.max(2, side * .028f);
        float cy = Math.min(side - ry - 1, bottom + ry * 1.3f);
        for (int y = (int) (cy - ry); y <= (int) (cy + ry) && y < side; y++)
            for (int x = Math.max(0, (int) (cx - rx)); x <= Math.min(side - 1, (int) (cx + rx)); x++) {
                if (y < 0 || out[y * side + x] != 0) continue;
                float dx = (x - cx) / rx, dy = (y - cy) / ry, d = dx * dx + dy * dy;
                if (d < 1) out[y * side + x] = Math.round(105 * (1 - d) * (1 - d)) << 24;
            }
    }
}
