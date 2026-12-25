package app.darknes.designlab;

import android.graphics.Bitmap;
import java.util.Arrays;

/** Inflates a flat cut-out into a solid and renders it with a small software rasteriser. */
final class Solid {
    private final int cols, rows;
    private final int[] tex;
    private final int tw, th;
    private final float[] dist;
    private final float maxDist;

    Solid(Bitmap source) {
        Bitmap b = Fx.fitInside(source, 480);
        tw = b.getWidth();
        th = b.getHeight();
        tex = Fx.pixels(b);
        dist = Fx.distance(tex, tw, th);
        float m = 1;
        for (float d : dist) m = Math.max(m, d);
        maxDist = m;
        cols = Math.max(2, tw / 3);
        rows = Math.max(2, th / 3);
    }

    /** o = horizontal, vertical, roll, thickness, roundness, shading (0..100). */
    Bitmap render(int[] o, boolean plainBack) {
        int side = (int) (Math.hypot(tw, th) * 1.25);
        int[] out = new int[side * side];
        float[] z = new float[side * side];
        Arrays.fill(z, Float.MAX_VALUE);
        double ry = Math.toRadians(o[0]), rx = Math.toRadians(o[1]), rz = Math.toRadians(o[2]);
        float cy = (float) Math.cos(ry), sy = (float) Math.sin(ry), cx = (float) Math.cos(rx), sx = (float) Math.sin(rx),
                cz = (float) Math.cos(rz), sz = (float) Math.sin(rz);
        float half = o[3] * Math.max(tw, th) / 1000f + .5f;
        float round = o[4] / 100f, roll = Math.max(2, maxDist);
        float camera = side * 2.6f;
        float[][] front = new float[(cols + 1) * (rows + 1)][], back = new float[(cols + 1) * (rows + 1)][];
        boolean[] solid = new boolean[front.length];
        for (int j = 0; j <= rows; j++)
            for (int i = 0; i <= cols; i++) {
                int u = Math.min(tw - 1, i * tw / cols), v = Math.min(th - 1, j * th / rows), k = j * (cols + 1) + i;
                float d = dist[v * tw + u];
                solid[k] = d > 0;
                float t = Math.min(1, d / roll);
                float profile = (float) Math.sqrt(Math.max(0, 1 - (1 - t) * (1 - t)));
                float depth = half * (1 - round + round * profile);
                for (int face = 0; face < 2; face++) {
                    float x = i * tw / (float) cols - tw / 2f, y = j * th / (float) rows - th / 2f,
                            w = face == 0 ? -depth : depth;
                    float x1 = x * cz - y * sz, y1 = x * sz + y * cz;
                    float x2 = x1 * cy + w * sy, w2 = -x1 * sy + w * cy;
                    float y3 = y1 * cx - w2 * sx, w3 = y1 * sx + w2 * cx;
                    float p = camera / (camera + w3);
                    (face == 0 ? front : back)[k] = new float[]{side / 2f + x2 * p, side / 2f + y3 * p, w3, u, v, x2, y3, w3};
                }
            }
        float light = o[5] / 100f;
        for (int j = 0; j < rows; j++)
            for (int i = 0; i < cols; i++) {
                int a = j * (cols + 1) + i, b = a + 1, c = a + cols + 1, d = c + 1;
                if (!(solid[a] || solid[b] || solid[c] || solid[d])) continue;
                quad(out, z, side, front, a, b, c, d, light, false);
                quad(out, z, side, back, a, b, c, d, light, plainBack);
                // close the rim
                int[][] edges = {{a, b, i, j - 1}, {c, d, i, j + 1}, {a, c, i - 1, j}, {b, d, i + 1, j}};
                for (int[] e : edges) {
                    if (e[2] >= 0 && e[3] >= 0 && e[2] < cols && e[3] < rows && cell(solid, e[2], e[3])) continue;
                    triangle(out, z, side, front[e[0]], front[e[1]], back[e[0]], light, false, .72f);
                    triangle(out, z, side, front[e[1]], back[e[1]], back[e[0]], light, false, .72f);
                }
            }
        return Fx.of(out, side, side);
    }

    private boolean cell(boolean[] solid, int i, int j) {
        int a = j * (cols + 1) + i;
        return solid[a] || solid[a + 1] || solid[a + cols + 1] || solid[a + cols + 2];
    }

    private void quad(int[] out, float[] z, int side, float[][] v, int a, int b, int c, int d, float light, boolean plain) {
        triangle(out, z, side, v[a], v[b], v[c], light, plain, 1);
        triangle(out, z, side, v[b], v[d], v[c], light, plain, 1);
    }

    private void triangle(int[] out, float[] z, int side, float[] a, float[] b, float[] c, float light, boolean plain, float tone) {
        float area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
        if (Math.abs(area) < 1e-4f) return;
        float ux = b[5] - a[5], uy = b[6] - a[6], uz = b[7] - a[7], vx = c[5] - a[5], vy = c[6] - a[6], vz = c[7] - a[7];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        float lit = 1;
        if (len > 0) {
            float flip = nz > 0 ? -1 : 1;                 // face the viewer
            float dot = flip * (nx * -.45f + ny * -.55f + nz * -.7f) / len;
            lit = 1 + light * (dot - .7f) * 1.1f;
        }
        lit *= tone;
        int x0 = Math.max(0, (int) Math.min(a[0], Math.min(b[0], c[0]))), x1 = Math.min(side - 1, (int) Math.max(a[0], Math.max(b[0], c[0])) + 1);
        int y0 = Math.max(0, (int) Math.min(a[1], Math.min(b[1], c[1]))), y1 = Math.min(side - 1, (int) Math.max(a[1], Math.max(b[1], c[1])) + 1);
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                float px = x + .5f, py = y + .5f;
                float wa = ((b[0] - px) * (c[1] - py) - (c[0] - px) * (b[1] - py)) / area;
                float wb = ((c[0] - px) * (a[1] - py) - (a[0] - px) * (c[1] - py)) / area;
                float wc = 1 - wa - wb;
                if (wa < -.01f || wb < -.01f || wc < -.01f) continue;
                int i = y * side + x;
                float depth = wa * a[2] + wb * b[2] + wc * c[2];
                if (depth >= z[i]) continue;
                int u = Math.max(0, Math.min(tw - 1, (int) (wa * a[3] + wb * b[3] + wc * c[3])));
                int v = Math.max(0, Math.min(th - 1, (int) (wa * a[4] + wb * b[4] + wc * c[4])));
                int color = tex[v * tw + u];
                if ((color >>> 24) < 100) continue;
                if (plain) color = 0xFFB8BDB2;
                z[i] = depth;
                out[i] = 0xFF000000 | Fx.clamp(((color >> 16) & 255) * lit) << 16
                        | Fx.clamp(((color >> 8) & 255) * lit) << 8 | Fx.clamp((color & 255) * lit);
            }
    }
}
