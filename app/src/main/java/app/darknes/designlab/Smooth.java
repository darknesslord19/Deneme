package app.darknes.designlab;

import java.util.ArrayList;
import java.util.List;

/**
 * Library shapes are kept as straight pieces, so a circle arrives with 36 corners.
 * Where the outline only turns a little it is drawn as a curve; real corners and long straight sides stay.
 */
final class Smooth {
    private static final double GENTLE = Math.cos(Math.toRadians(31));

    static String of(String data) {
        for (int i = 0; i < data.length(); i++) {
            char c = data.charAt(i);
            if (Character.isLetter(c) && c != 'M' && c != 'L' && c != 'Z') return data;    // already has curves
        }
        StringBuilder out = new StringBuilder(data.length() * 3);
        for (String part : data.split("(?=M)")) {
            if (part.trim().isEmpty()) continue;
            boolean closed = part.indexOf('Z') >= 0;
            String[] n = part.replaceAll("[MLZ]", " ").replace("-", " -").trim().split("[\\s,]+");
            if (n.length % 2 != 0) return data;
            List<double[]> p = new ArrayList<>();
            for (int i = 0; i < n.length; i += 2) {
                double[] q = {Double.parseDouble(n[i]), Double.parseDouble(n[i + 1])};
                if (p.isEmpty() || length(p.get(p.size() - 1), q) > 1e-4) p.add(q);
            }
            if (p.size() > 1 && length(p.get(0), p.get(p.size() - 1)) <= 1e-4) {
                p.remove(p.size() - 1);
                closed = true;
            }
            write(out, p, closed);
        }
        return out.toString();
    }

    private static void write(StringBuilder out, List<double[]> p, boolean closed) {
        int count = p.size();
        if (count == 0) return;
        out.append('M');
        point(out, p.get(0)[0], p.get(0)[1]);
        int pieces = closed ? count : count - 1;
        for (int i = 0; i < pieces; i++) {
            double[] a = p.get(i), b = p.get((i + 1) % count);
            double[] ta = tangent(p, i, closed), tb = tangent(p, (i + 1) % count, closed);
            if (ta == null && tb == null) {
                out.append('L');
                point(out, b[0], b[1]);
                continue;
            }
            double third = length(a, b) / 3, dx = (b[0] - a[0]) / 3, dy = (b[1] - a[1]) / 3;
            out.append('C');
            point(out, ta == null ? a[0] + dx : a[0] + ta[0] * third, ta == null ? a[1] + dy : a[1] + ta[1] * third);
            out.append(' ');
            point(out, tb == null ? b[0] - dx : b[0] - tb[0] * third, tb == null ? b[1] - dy : b[1] - tb[1] * third);
            out.append(' ');
            point(out, b[0], b[1]);
        }
        if (closed) out.append('Z');
    }

    /** Which way the curve runs through a point, or null where the point is a real corner. */
    private static double[] tangent(List<double[]> p, int i, boolean closed) {
        int count = p.size();
        if (count < 3 || !closed && (i == 0 || i == count - 1)) return null;
        double[] before = p.get((i + count - 1) % count), at = p.get(i), after = p.get((i + 1) % count);
        double in = length(before, at), on = length(at, after);
        double ax = (at[0] - before[0]) / in, ay = (at[1] - before[1]) / in;
        double bx = (after[0] - at[0]) / on, by = (after[1] - at[1]) / on;
        if (ax * bx + ay * by < GENTLE) return null;
        if (in > on * 2.5) return new double[]{ax, ay};       // a long side keeps its own line
        if (on > in * 2.5) return new double[]{bx, by};
        double x = ax + bx, y = ay + by, l = Math.hypot(x, y);
        return new double[]{x / l, y / l};
    }

    private static double length(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static void point(StringBuilder out, double x, double y) {
        number(out, x);
        out.append(' ');
        number(out, y);
    }

    private static void number(StringBuilder out, double v) {
        long n = Math.round(v * 100000);
        if (n < 0) { out.append('-'); n = -n; }
        out.append(n / 100000).append('.');
        String f = Long.toString(100000 + n % 100000);
        out.append(f, 1, 6);
    }
}
