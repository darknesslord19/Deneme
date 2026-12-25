package app.darknes.designlab;

/** Reads SVG path data, all commands. Plain Java: the result goes to a Sink. */
final class IconPath {
    interface Sink {
        void move(float x, float y);
        void line(float x, float y);
        void cubic(float a, float b, float c, float d, float x, float y);
        void close();
    }

    private final String d;
    private int i;

    private IconPath(String d) { this.d = d; }

    private void skip() {
        while (i < d.length() && (d.charAt(i) == ' ' || d.charAt(i) == ',')) i++;
    }

    private float number() {
        skip();
        int from = i, n = d.length();
        if (i < n && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++;
        boolean dot = false;
        while (i < n) {
            char c = d.charAt(i);
            if (c >= '0' && c <= '9') i++;
            else if (c == '.' && !dot) { dot = true; i++; }
            else if (c == 'e' || c == 'E') i += 2;
            else break;
        }
        return Float.parseFloat(d.substring(from, i));
    }

    private boolean flag() {
        skip();
        return d.charAt(i++) == '1';
    }

    static void parse(String data, Sink out) {
        IconPath p = new IconPath(data);
        float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0, qx = 0, qy = 0;
        char op = 'M', last = ' ';
        while (true) {
            p.skip();
            if (p.i >= data.length()) return;
            char c = data.charAt(p.i);
            if (Character.isLetter(c)) { op = c; p.i++; }
            else if (op == 'M') op = 'L';
            else if (op == 'm') op = 'l';
            boolean rel = Character.isLowerCase(op);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            char kind = Character.toUpperCase(op);
            switch (kind) {
                case 'M':
                    x = sx = ox + p.number(); y = sy = oy + p.number();
                    out.move(x, y);
                    break;
                case 'L': x = ox + p.number(); y = oy + p.number(); out.line(x, y); break;
                case 'H': x = ox + p.number(); out.line(x, y); break;
                case 'V': y = oy + p.number(); out.line(x, y); break;
                case 'C': case 'S': {
                    float a, b;
                    if (kind == 'C') { a = ox + p.number(); b = oy + p.number(); }
                    else if (last == 'C' || last == 'S') { a = 2 * x - cx; b = 2 * y - cy; }
                    else { a = x; b = y; }
                    cx = ox + p.number(); cy = oy + p.number();
                    x = ox + p.number(); y = oy + p.number();
                    out.cubic(a, b, cx, cy, x, y);
                    break;
                }
                case 'Q': case 'T': {
                    if (kind == 'Q') { qx = ox + p.number(); qy = oy + p.number(); }
                    else if (last == 'Q' || last == 'T') { qx = 2 * x - qx; qy = 2 * y - qy; }
                    else { qx = x; qy = y; }
                    float ex = ox + p.number(), ey = oy + p.number();
                    out.cubic(x + (qx - x) * 2 / 3, y + (qy - y) * 2 / 3, ex + (qx - ex) * 2 / 3, ey + (qy - ey) * 2 / 3, ex, ey);
                    x = ex; y = ey;
                    break;
                }
                case 'A': {
                    float rx = Math.abs(p.number()), ry = Math.abs(p.number()), turn = p.number();
                    boolean large = p.flag(), sweep = p.flag();
                    float ex = ox + p.number(), ey = oy + p.number();
                    arc(out, x, y, rx, ry, turn, large, sweep, ex, ey);
                    x = ex; y = ey;
                    break;
                }
                default:
                    out.close();
                    x = sx; y = sy;
            }
            last = kind;
        }
    }

    /** The elliptical arc of SVG as cubic pieces. */
    private static void arc(Sink out, double x1, double y1, double rx, double ry, double degrees,
                            boolean large, boolean sweep, double x2, double y2) {
        if (x1 == x2 && y1 == y2) return;
        if (rx == 0 || ry == 0) { out.line((float) x2, (float) y2); return; }
        double phi = Math.toRadians(degrees), cos = Math.cos(phi), sin = Math.sin(phi);
        double dx = (x1 - x2) / 2, dy = (y1 - y2) / 2;
        double px = cos * dx + sin * dy, py = -sin * dx + cos * dy;
        double fit = px * px / (rx * rx) + py * py / (ry * ry);
        if (fit > 1) { rx *= Math.sqrt(fit); ry *= Math.sqrt(fit); }
        double top = rx * rx * ry * ry - rx * rx * py * py - ry * ry * px * px;
        double k = Math.sqrt(Math.max(0, top / (rx * rx * py * py + ry * ry * px * px))) * (large == sweep ? -1 : 1);
        double ux = k * rx * py / ry, uy = -k * ry * px / rx;
        double mx = cos * ux - sin * uy + (x1 + x2) / 2, my = sin * ux + cos * uy + (y1 + y2) / 2;
        double start = Math.atan2((py - uy) / ry, (px - ux) / rx);
        double span = Math.atan2((-py - uy) / ry, (-px - ux) / rx) - start;
        if (sweep && span < 0) span += Math.PI * 2;
        if (!sweep && span > 0) span -= Math.PI * 2;
        int n = Math.max(1, (int) Math.ceil(Math.abs(span) / (Math.PI / 2) - 1e-6));
        double step = span / n, h = 4.0 / 3 * Math.tan(step / 4);
        for (int j = 0; j < n; j++) {
            double a = start + j * step, b = a + step;
            double[] q = {Math.cos(a) - h * Math.sin(a), Math.sin(a) + h * Math.cos(a),
                    Math.cos(b) + h * Math.sin(b), Math.sin(b) - h * Math.cos(b), Math.cos(b), Math.sin(b)};
            float[] v = new float[6];
            for (int t = 0; t < 6; t += 2) {
                v[t] = (float) (mx + cos * rx * q[t] - sin * ry * q[t + 1]);
                v[t + 1] = (float) (my + sin * rx * q[t] + cos * ry * q[t + 1]);
            }
            out.cubic(v[0], v[1], v[2], v[3], v[4], v[5]);
        }
    }
}
