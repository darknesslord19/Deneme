package app.darknes.designlab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads the drawn paths of an .eps file (Illustrator and plain PostScript); text and pictures in it are skipped. */
final class Eps {
    /** One painted path: segments are {0,x,y} move, {1,x,y} line, {2,x1,y1,x2,y2,x,y} curve, {3} close. */
    static final class Part {
        final List<float[]> path = new ArrayList<>();
        int color;
        float width;                    // of a stroked line; 0 = filled
        boolean evenOdd;
    }

    private static final class State {
        float[] m = {1, 0, 0, 1, 0, 0};
        int fill = 0xFF000000, stroke = 0xFF000000;
        float width = 1;
        State copy() {
            State s = new State();
            s.m = m.clone(); s.fill = fill; s.stroke = stroke; s.width = width;
            return s;
        }
    }

    static List<Part> read(byte[] data) throws IOException {
        int from = 0, len = data.length;
        if (len > 32 && (data[0] & 255) == 0xC5 && (data[1] & 255) == 0xD0) {   // DOS header with a preview picture
            from = le(data, 4);
            len = le(data, 8);
            if (from < 0 || len < 0 || from + len > data.length) throw new IOException("EPS okunamadı");
        }
        String s = new String(data, from, len, StandardCharsets.ISO_8859_1);
        if (!s.startsWith("%!")) throw new IOException("Bu bir EPS dosyası değil");
        // the drawing comes after the definitions
        int start = s.indexOf("%%EndPageSetup");
        if (start < 0) start = s.indexOf("%%EndSetup");
        if (start < 0) start = s.indexOf("%%EndProlog");
        if (start < 0) start = 0;
        int end = s.indexOf("%%PageTrailer", start);
        if (end < 0) end = s.indexOf("%%Trailer", start);
        if (end < 0) end = s.length();

        List<Part> out = new ArrayList<>();
        List<float[]> path = new ArrayList<>();
        ArrayList<State> saved = new ArrayList<>();
        State now = new State();
        float[] v = new float[64];
        int n = 0, points = 0;
        float x = 0, y = 0;
        boolean downwards = s.substring(start, Math.min(end, start + 4000)).contains("1 -1 scale");
        int i = start;
        while (i < end) {
            char c = s.charAt(i);
            if (c <= ' ' || c == '[' || c == ']' || c == '{' || c == '}') { i++; continue; }
            if (c == '%') { while (i < end && s.charAt(i) != '\n' && s.charAt(i) != '\r') i++; continue; }
            if (c == '(') {                                   // a string: skip it whole
                int depth = 0;
                for (; i < end; i++) {
                    char d = s.charAt(i);
                    if (d == '\\') i++;
                    else if (d == '(') depth++;
                    else if (d == ')' && --depth == 0) { i++; break; }
                }
                n = 0;
                continue;
            }
            int j = i + 1;
            while (j < end && s.charAt(j) > ' ' && "[]{}()%".indexOf(s.charAt(j)) < 0 && s.charAt(j) != '/') j++;
            String t = s.substring(i, j);
            i = j;
            if (c == '-' || c == '.' || (c >= '0' && c <= '9')) {
                try {
                    float f = Float.parseFloat(t);
                    if (n == v.length) { System.arraycopy(v, 32, v, 0, 32); n = 32; }
                    v[n++] = f;
                    continue;
                } catch (NumberFormatException ignored) {}
            }
            switch (t) {
                case "mo": case "m": case "moveto":
                    if (n >= 2) { x = v[n - 2]; y = v[n - 1]; path.add(seg(now, 0, x, y)); }
                    break;
                case "li": case "l": case "L": case "lineto":
                    if (n >= 2) { x = v[n - 2]; y = v[n - 1]; path.add(seg(now, 1, x, y)); }
                    break;
                case "cv": case "c": case "C": case "curveto":
                    if (n >= 6) { x = v[n - 2]; y = v[n - 1]; path.add(seg(now, 2, v[n - 6], v[n - 5], v[n - 4], v[n - 3], x, y)); }
                    break;
                case "v": case "V":                            // first handle is the current point
                    if (n >= 4) { path.add(seg(now, 2, x, y, v[n - 4], v[n - 3], v[n - 2], v[n - 1])); x = v[n - 2]; y = v[n - 1]; }
                    break;
                case "Y":                                      // second handle is the end point
                    if (n >= 4) { x = v[n - 2]; y = v[n - 1]; path.add(seg(now, 2, v[n - 4], v[n - 3], x, y, x, y)); }
                    break;
                case "y":
                    if (n >= 4) { x = v[n - 2]; y = v[n - 1]; path.add(seg(now, 2, v[n - 4], v[n - 3], x, y, x, y)); }
                    break;
                case "cp": case "h": case "closepath":
                    path.add(new float[]{3});
                    break;
                case "f": case "fill": case "F": case "ef": case "f*": case "eofill":
                case "@": case "S": case "stroke": case "s": case "b": case "B": {
                    if (path.isEmpty()) break;
                    boolean line = t.equals("@") || t.equals("S") || t.equals("s") || t.equals("stroke");
                    if (t.equals("s") || t.equals("b")) path.add(new float[]{3});
                    Part p = new Part();
                    p.path.addAll(path);
                    p.evenOdd = t.equals("f*") || t.equals("eofill") || t.equals("ef");
                    p.color = line ? now.stroke : now.fill;
                    if (line) p.width = Math.max(.25f, now.width * (float) Math.hypot(now.m[0], now.m[1]));
                    out.add(p);
                    if (t.equals("b") || t.equals("B")) {
                        Part edge = new Part();
                        edge.path.addAll(path);
                        edge.color = now.stroke;
                        edge.width = Math.max(.25f, now.width);
                        out.add(edge);
                    }
                    points += path.size();
                    if (points > 400_000 || out.size() > 12_000) throw new IOException("EPS çok karmaşık");
                    path.clear();
                    break;
                }
                case "clp": case "clip": case "n": case "N": case "newpath": case "eoclip":
                    path.clear();
                    break;
                case "cmyk": case "setcmykcolor":
                    if (n >= 4) now.fill = now.stroke = cmyk(v[n - 4], v[n - 3], v[n - 2], v[n - 1]);
                    break;
                case "k": case "K":
                    if (n >= 4) { int col = cmyk(v[n - 4], v[n - 3], v[n - 2], v[n - 1]); if (t.equals("k")) now.fill = col; else now.stroke = col; }
                    break;
                case "x": case "X":                            // a named colour: c m y k tint
                    if (n >= 5) {
                        float k = 1 - v[n - 1];
                        int col = cmyk(v[n - 5] * k, v[n - 4] * k, v[n - 3] * k, v[n - 2] * k);
                        if (t.equals("x")) now.fill = col; else now.stroke = col;
                    }
                    break;
                case "rgb": case "setrgbcolor": case "Xa": case "XA":
                    if (n >= 3) {
                        int col = rgb(v[n - 3], v[n - 2], v[n - 1]);
                        if (t.equals("Xa")) now.fill = col; else if (t.equals("XA")) now.stroke = col; else now.fill = now.stroke = col;
                    }
                    break;
                case "gry": case "setgray": case "g": case "G":
                    if (n >= 1) {
                        int col = rgb(v[n - 1], v[n - 1], v[n - 1]);
                        if (t.equals("g")) now.fill = col; else if (t.equals("G")) now.stroke = col; else now.fill = now.stroke = col;
                    }
                    break;
                case "lw": case "w": case "setlinewidth":
                    if (n >= 1) now.width = v[n - 1];
                    break;
                case "gsave": case "q":
                    saved.add(now.copy());
                    break;
                case "grestore": case "Q":
                    if (!saved.isEmpty()) now = saved.remove(saved.size() - 1);
                    break;
                case "concat": case "cm":
                    // the page's own turning of the y axis is not part of the art
                    if (n >= 6) now.m = times(new float[]{v[n - 6], v[n - 5], v[n - 4], v[n - 3], v[n - 2], v[n - 1]}, now.m);
                    break;
                default:
            }
            n = 0;
        }
        if (out.isEmpty()) throw new IOException("Bu EPS içinde çizim bulunamadı");
        if (!downwards) for (Part p : out) for (float[] g : p.path) for (int k = 2; k < g.length; k += 2) g[k] = -g[k];
        return out;
    }

    private static float[] seg(State now, int kind, float... at) {
        float[] out = new float[at.length + 1];
        out[0] = kind;
        float[] m = now.m;
        for (int k = 0; k < at.length; k += 2) {
            out[k + 1] = m[0] * at[k] + m[2] * at[k + 1] + m[4];
            out[k + 2] = m[1] * at[k] + m[3] * at[k + 1] + m[5];
        }
        return out;
    }

    private static float[] times(float[] a, float[] b) {
        return new float[]{a[0] * b[0] + a[1] * b[2], a[0] * b[1] + a[1] * b[3], a[2] * b[0] + a[3] * b[2], a[2] * b[1] + a[3] * b[3],
                a[4] * b[0] + a[5] * b[2] + b[4], a[4] * b[1] + a[5] * b[3] + b[5]};
    }

    private static int rgb(float r, float g, float b) {
        return 0xFF000000 | byteOf(r) << 16 | byteOf(g) << 8 | byteOf(b);
    }

    private static int cmyk(float c, float m, float y, float k) {
        return rgb((1 - c) * (1 - k), (1 - m) * (1 - k), (1 - y) * (1 - k));
    }

    private static int byteOf(float f) { return Math.round(Math.max(0, Math.min(1, f)) * 255); }

    private static int le(byte[] d, int at) {
        return (d[at] & 255) | (d[at + 1] & 255) << 8 | (d[at + 2] & 255) << 16 | (d[at + 3] & 255) << 24;
    }
}
