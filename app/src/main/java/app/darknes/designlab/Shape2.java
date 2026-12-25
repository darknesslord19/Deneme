package app.darknes.designlab;

import java.util.ArrayList;

/**
 * Editable letter outlines on plain numbers. A node is {x, y, inX, inY, outX, outY, smooth};
 * a contour is a closed list of nodes joined by cubic curves.
 */
final class Shape2 {
    static final int X = 0, Y = 1, IX = 2, IY = 3, OX = 4, OY = 5, SMOOTH = 6;

    static float[] node(float x, float y, boolean smooth) { return new float[]{x, y, x, y, x, y, smooth ? 1 : 0}; }

    static ArrayList<ArrayList<float[]>> copy(ArrayList<ArrayList<float[]>> in) {
        ArrayList<ArrayList<float[]>> out = new ArrayList<>();
        for (ArrayList<float[]> c : in) {
            ArrayList<float[]> d = new ArrayList<>();
            for (float[] n : c) d.add(n.clone());
            out.add(d);
        }
        return out;
    }

    /** Point of the segment from a to the next node b. */
    static float[] at(float[] a, float[] b, float t) {
        float u = 1 - t, k0 = u * u * u, k1 = 3 * u * u * t, k2 = 3 * u * t * t, k3 = t * t * t;
        return new float[]{k0 * a[X] + k1 * a[OX] + k2 * b[IX] + k3 * b[X], k0 * a[Y] + k1 * a[OY] + k2 * b[IY] + k3 * b[Y]};
    }

    /** Splits the segment after node i at t, keeping the curve as it was. Returns the new index. */
    static int split(ArrayList<float[]> c, int i, float t) {
        float[] a = c.get(i), b = c.get((i + 1) % c.size());
        float[] p = {a[X], a[Y]}, q = {a[OX], a[OY]}, r = {b[IX], b[IY]}, s = {b[X], b[Y]};
        float[] pq = lerp(p, q, t), qr = lerp(q, r, t), rs = lerp(r, s, t);
        float[] l = lerp(pq, qr, t), m = lerp(qr, rs, t), mid = lerp(l, m, t);
        a[OX] = pq[0]; a[OY] = pq[1];
        b[IX] = rs[0]; b[IY] = rs[1];
        c.add(i + 1, new float[]{mid[0], mid[1], l[0], l[1], m[0], m[1], 1});
        return i + 1;
    }

    private static float[] lerp(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t}; }

    static void move(float[] n, float dx, float dy) {
        n[X] += dx; n[Y] += dy; n[IX] += dx; n[IY] += dy; n[OX] += dx; n[OY] += dy;
    }

    /** Drags one handle; on a smooth node the other one stays opposite. */
    static void handle(float[] n, boolean in, float x, float y) {
        int hx = in ? IX : OX, ox = in ? OX : IX;
        n[hx] = x; n[hx + 1] = y;
        if (n[SMOOTH] == 0) return;
        float len = (float) Math.hypot(x - n[X], y - n[Y]), other = (float) Math.hypot(n[ox] - n[X], n[ox + 1] - n[Y]);
        if (len < 1e-3f) return;
        n[ox] = n[X] - (x - n[X]) / len * other;
        n[ox + 1] = n[Y] - (y - n[Y]) / len * other;
    }

    static void toggle(ArrayList<float[]> c, int i) {
        float[] n = c.get(i), prev = c.get((i + c.size() - 1) % c.size()), next = c.get((i + 1) % c.size());
        if (n[SMOOTH] == 1) { n[SMOOTH] = 0; return; }
        n[SMOOTH] = 1;
        float[] t = unit(next[X] - prev[X], next[Y] - prev[Y]);
        float a = (float) Math.hypot(n[X] - prev[X], n[Y] - prev[Y]) / 3, b = (float) Math.hypot(next[X] - n[X], next[Y] - n[Y]) / 3;
        n[IX] = n[X] - t[0] * a; n[IY] = n[Y] - t[1] * a;
        n[OX] = n[X] + t[0] * b; n[OY] = n[Y] + t[1] * b;
    }

    private static float[] unit(float x, float y) {
        float l = (float) Math.hypot(x, y);
        return l < 1e-6f ? new float[]{0, 0} : new float[]{x / l, y / l};
    }

    // ---------- outline points to editable nodes ----------

    /** pts is a closed outline, evenly and densely sampled, as {x, y}. */
    static ArrayList<float[]> fit(ArrayList<float[]> pts, float tolerance) {
        int n = pts.size();
        ArrayList<float[]> out = new ArrayList<>();
        if (n < 8) {
            for (float[] p : pts) out.add(node(p[0], p[1], false));
            return out;
        }
        int look = 3;
        double[] turn = new double[n];
        for (int i = 0; i < n; i++) {
            float[] a = pts.get((i - look + n) % n), b = pts.get(i), c = pts.get((i + look) % n);
            double d = Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(b[1] - a[1], b[0] - a[0]);
            turn[i] = Math.abs(Math.atan2(Math.sin(d), Math.cos(d)));
        }
        ArrayList<Integer> marks = new ArrayList<>();
        ArrayList<Boolean> corner = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean peak = turn[i] > .7;
            for (int d = -look; d <= look && peak; d++) {
                int j = (i + d + n) % n;
                if (turn[j] > turn[i] || turn[j] == turn[i] && j < i) peak = false;
            }
            if (peak) { marks.add(i); corner.add(true); }
        }
        // the left, right, top and bottom ends make natural smooth points
        for (int side = 0; side < 4; side++) {
            int best = 0;
            for (int i = 1; i < n; i++) {
                float v = pts.get(i)[side / 2], w = pts.get(best)[side / 2];
                if (side % 2 == 0 ? v < w : v > w) best = i;
            }
            boolean close = false;
            for (int m : marks) if (Math.min(Math.abs(m - best), n - Math.abs(m - best)) < Math.max(4, n / 16)) close = true;
            if (close) continue;
            int at = 0;
            while (at < marks.size() && marks.get(at) < best) at++;
            marks.add(at, best);
            corner.add(at, false);
        }
        if (marks.size() < 2) {
            marks.clear(); corner.clear();
            for (int k = 0; k < 4; k++) { marks.add(k * n / 4); corner.add(false); }
        }
        for (int k = 0; k < marks.size(); k++) out.add(node(pts.get(marks.get(k))[0], pts.get(marks.get(k))[1], !corner.get(k)));
        int inserted = 0;
        for (int k = 0; k < marks.size(); k++) {
            int i0 = marks.get(k), i1 = marks.get((k + 1) % marks.size());
            ArrayList<float[]> run = new ArrayList<>();
            for (int i = i0; ; i = (i + 1) % n) {
                run.add(pts.get(i));
                if (i == i1) break;
            }
            float[] t0 = corner.get(k) ? tangent(run, true) : across(pts, i0);
            float[] t1 = corner.get((k + 1) % marks.size()) ? tangent(run, false) : neg(across(pts, i1));
            inserted += curve(out, k + inserted, run, t0, t1, tolerance, 0);
        }
        return out;
    }

    private static float[] across(ArrayList<float[]> p, int i) {
        int n = p.size();
        float[] a = p.get((i - 2 + n) % n), b = p.get((i + 2) % n);
        return unit(b[0] - a[0], b[1] - a[1]);
    }

    private static float[] tangent(ArrayList<float[]> run, boolean start) {
        int n = run.size(), k = Math.min(n - 1, 3);
        float[] a = start ? run.get(0) : run.get(n - 1), b = start ? run.get(k) : run.get(n - 1 - k);
        return unit(b[0] - a[0], b[1] - a[1]);
    }

    private static float[] neg(float[] v) { return new float[]{-v[0], -v[1]}; }

    /** Fits one cubic (Schneider's least squares) after node `from`, splitting where it misses. Returns nodes added. */
    private static int curve(ArrayList<float[]> out, int from, ArrayList<float[]> run, float[] t0, float[] t1, float tol, int depth) {
        float[] a = out.get(from), b = out.get((from + 1) % out.size());
        int n = run.size();
        float[] u = new float[n];
        for (int i = 1; i < n; i++)
            u[i] = u[i - 1] + (float) Math.hypot(run.get(i)[0] - run.get(i - 1)[0], run.get(i)[1] - run.get(i - 1)[1]);
        float length = u[n - 1];
        for (int i = 0; i < n; i++) u[i] = length == 0 ? 0 : u[i] / length;
        float[] p0 = run.get(0), p3 = run.get(n - 1);
        double c00 = 0, c01 = 0, c11 = 0, x0 = 0, x1 = 0;
        for (int i = 0; i < n; i++) {
            float t = u[i], s = 1 - t, b1 = 3 * s * s * t, b2 = 3 * s * t * t;
            float ax = t0[0] * b1, ay = t0[1] * b1, bx = t1[0] * b2, by = t1[1] * b2;
            float k0 = s * s * s + b1, k3 = b2 + t * t * t;
            float rx = run.get(i)[0] - (p0[0] * k0 + p3[0] * k3), ry = run.get(i)[1] - (p0[1] * k0 + p3[1] * k3);
            c00 += ax * ax + ay * ay; c01 += ax * bx + ay * by; c11 += bx * bx + by * by;
            x0 += ax * rx + ay * ry; x1 += bx * rx + by * ry;
        }
        double det = c00 * c11 - c01 * c01;
        double chord = Math.hypot(p3[0] - p0[0], p3[1] - p0[1]);
        double l = Math.abs(det) < 1e-9 ? 0 : (x0 * c11 - x1 * c01) / det, r = Math.abs(det) < 1e-9 ? 0 : (c00 * x1 - c01 * x0) / det;
        if (l < chord * 1e-3 || r < chord * 1e-3 || l > chord * 2 || r > chord * 2) l = r = chord / 3;
        a[OX] = (float) (p0[0] + t0[0] * l); a[OY] = (float) (p0[1] + t0[1] * l);
        b[IX] = (float) (p3[0] + t1[0] * r); b[IY] = (float) (p3[1] + t1[1] * r);
        float worst = 0;
        int split = n / 2;
        for (int i = 1; i < n - 1; i++) {
            float best = Float.MAX_VALUE;           // distance to the curve near the sample's own place
            for (int k = -4; k <= 4; k++) {
                float[] q = at(a, b, Math.max(0, Math.min(1, u[i] + k * .02f)));
                best = Math.min(best, (float) Math.hypot(q[0] - run.get(i)[0], q[1] - run.get(i)[1]));
            }
            if (best > worst) { worst = best; split = i; }
        }
        if (worst <= tol || n < 8 || depth >= 5) return 0;
        split = Math.max(3, Math.min(n - 4, split));
        float[] m = node(run.get(split)[0], run.get(split)[1], true);
        out.add(from + 1, m);
        float[] ahead = unit(run.get(split + 2)[0] - run.get(split - 2)[0], run.get(split + 2)[1] - run.get(split - 2)[1]);
        ArrayList<float[]> first = new ArrayList<>(run.subList(0, split + 1)), second = new ArrayList<>(run.subList(split, n));
        int added = curve(out, from, first, t0, neg(ahead), tol, depth + 1);
        return 1 + added + curve(out, from + 1 + added, second, ahead, t1, tol, depth + 1);
    }

    // ---------- storage ----------

    static String write(ArrayList<ArrayList<float[]>> shape) {
        StringBuilder s = new StringBuilder();
        for (ArrayList<float[]> c : shape) {
            if (s.length() > 0) s.append('|');
            for (int i = 0; i < c.size(); i++) {
                if (i > 0) s.append(';');
                float[] n = c.get(i);
                for (int k = 0; k < 7; k++) {
                    if (k > 0) s.append(',');
                    s.append(Math.round(n[k] * 10) / 10f);
                }
            }
        }
        return s.toString();
    }

    static ArrayList<ArrayList<float[]>> read(String s) {
        ArrayList<ArrayList<float[]>> shape = new ArrayList<>();
        if (s.isEmpty()) return shape;
        for (String part : s.split("\\|")) {
            ArrayList<float[]> c = new ArrayList<>();
            for (String node : part.split(";")) {
                String[] v = node.split(",");
                float[] n = new float[7];
                for (int k = 0; k < 7; k++) n[k] = Float.parseFloat(v[k]);
                c.add(n);
            }
            shape.add(c);
        }
        return shape;
    }
}
