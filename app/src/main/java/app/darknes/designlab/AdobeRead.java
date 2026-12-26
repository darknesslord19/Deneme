package app.darknes.designlab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Readers for Adobe's preset files: custom shapes, patterns, gradients, layer styles, swatches and curves. */
final class AdobeRead {
    static final class Shape {
        String name;
        float aspect = 1;                       // height / width
        final List<float[]> path = new ArrayList<>();   // as Eps.Part, in the 0..1 box of the shape
    }

    static final class Pattern {
        String name;
        int w, h;
        int[] argb;
    }

    /** A gradient as evenly spaced colours. */
    static final class Gradient {
        String name = "";
        int[] colours;
    }

    private static final class In {
        final byte[] d;
        int at;
        In(byte[] d) { this.d = d; }
        int left() { return d.length - at; }
        void need(int n) throws IOException { if (n < 0 || n > left()) throw new IOException("Dosya eksik ya da bozuk"); }
        int u8() throws IOException { need(1); return d[at++] & 255; }
        int u16() throws IOException { return u8() << 8 | u8(); }
        int s16() throws IOException { return (short) u16(); }
        int i32() throws IOException { return u16() << 16 | u16(); }
        long i64() throws IOException { return (long) i32() << 32 | (i32() & 0xFFFFFFFFL); }
        float f32() throws IOException { return Float.intBitsToFloat(i32()); }
        double f64() throws IOException { return Double.longBitsToDouble(i64()); }
        void skip(int n) throws IOException { need(n); at += n; }
        String ascii(int n) throws IOException { need(n); at += n; return new String(d, at - n, n, StandardCharsets.ISO_8859_1); }
        /** A length in characters, then UTF-16; a closing zero is dropped. */
        String text() throws IOException {
            int n = i32();
            need(n < 0 || n > left() / 2 ? -1 : n * 2);
            String s = new String(d, at, n * 2, StandardCharsets.UTF_16BE);
            at += n * 2;
            return s.replace("\0", "");
        }
    }

    // ---------- .csh ----------

    static List<Shape> shapes(byte[] data) throws IOException {
        In in = new In(data);
        if (!in.ascii(4).equals("cush")) throw new IOException("Bu bir CSH dosyası değil");
        in.i32();
        int count = in.i32();
        List<Shape> out = new ArrayList<>();
        for (int n = 0; n < count && n < 2000 && in.left() > 16; n++) {
            Shape s = new Shape();
            int from = in.at;
            s.name = in.text();
            in.at = from + (in.at - from + 3 & ~3);
            in.i32();                                   // version
            int length = in.i32();
            in.need(length);
            int end = in.at + length;
            int id = in.u8();
            in.skip(id);
            int top = in.i32(), left = in.i32(), bottom = in.i32(), right = in.i32();
            s.aspect = Math.max(1, bottom - top) / (float) Math.max(1, right - left);
            float[] first = null, last = null;          // knots: in-handle, anchor, out-handle
            int want = 0, got = 0;
            boolean closed = true;
            while (end - in.at >= 26) {
                int next = in.at + 26;
                int kind = in.u16();
                if (kind == 0 || kind == 3) {
                    want = in.u16();
                    got = 0;
                    closed = kind == 0;
                } else if (kind == 1 || kind == 2 || kind == 4 || kind == 5) {
                    float[] k = new float[6];
                    for (int i = 0; i < 6; i += 2) {    // stored as y, x in 8.24 fixed point
                        k[i + 1] = in.i32() / 16777216f;
                        k[i] = in.i32() / 16777216f;
                    }
                    if (got == 0) { first = k; s.path.add(new float[]{0, k[2], k[3]}); }
                    else s.path.add(new float[]{2, last[4], last[5], k[0], k[1], k[2], k[3]});
                    last = k;
                    if (++got == want && closed) {
                        s.path.add(new float[]{2, k[4], k[5], first[0], first[1], first[2], first[3]});
                        s.path.add(new float[]{3});
                    }
                }
                in.at = next;
            }
            in.at = end;
            if (!s.path.isEmpty()) out.add(s);
        }
        if (out.isEmpty()) throw new IOException("Bu CSH içinde şekil bulunamadı");
        return out;
    }

    // ---------- .pat ----------

    static List<Pattern> patterns(byte[] data) throws IOException {
        In in = new In(data);
        if (!in.ascii(4).equals("8BPT")) throw new IOException("Bu bir PAT dosyası değil");
        in.u16();
        int count = in.i32();
        List<Pattern> out = new ArrayList<>();
        long pixels = 0;
        for (int n = 0; n < count && n < 500 && in.left() > 24; n++) {
            in.i32();                                   // version
            int mode = in.i32(), h = in.u16(), w = in.u16();
            Pattern p = new Pattern();
            p.name = in.text();
            in.skip(in.u8());                           // id
            byte[] table = null;
            if (mode == 2) {
                in.need(768);
                table = new byte[768];
                System.arraycopy(in.d, in.at, table, 0, 768);
                in.skip(772);
            }
            in.i32();                                   // version of the channel list
            int length = in.i32();
            in.need(length);
            int end = in.at + length;
            in.skip(16);
            int channels = in.i32();
            byte[][] plane = new byte[4][];             // up to three colours, then transparency
            int colours = mode == 3 ? 3 : 1, read = 0;
            boolean usable = (mode == 1 || mode == 2 || mode == 3) && w > 0 && h > 0 && w <= 4096 && h <= 4096
                    && (pixels += (long) w * h) <= 40_000_000;
            for (int c = 0; usable && c < channels + 2 && end - in.at >= 4; c++) {
                if (in.i32() == 0) continue;            // not written
                int size = in.i32();
                if (size <= 0) continue;
                in.need(size);
                int next = in.at + size;
                int depth = in.i32();
                int top = in.i32(), left = in.i32(), bottom = in.i32(), right = in.i32();
                in.u16();
                int packed = in.u8();
                if ((depth == 8 || depth == 16) && bottom - top == h && right - left == w) {
                    int slot = read < colours ? read : 3;
                    byte[] whole = channel(in, w, h, depth, packed == 1);
                    plane[slot] = whole;
                    read++;
                }
                in.at = next;
            }
            in.at = end;
            if (!usable || plane[0] == null) continue;
            p.w = w;
            p.h = h;
            p.argb = new int[w * h];
            for (int i = 0; i < p.argb.length; i++) {
                int r = plane[0][i] & 255, g = r, b = r, a = plane[3] == null ? 255 : plane[3][i] & 255;
                if (mode == 3) { g = plane[1] == null ? r : plane[1][i] & 255; b = plane[2] == null ? r : plane[2][i] & 255; }
                if (table != null) { g = table[256 + r] & 255; b = table[512 + r] & 255; r = table[r] & 255; }
                p.argb[i] = a << 24 | r << 16 | g << 8 | b;
            }
            out.add(p);
        }
        if (out.isEmpty()) throw new IOException("Bu PAT içinde okunabilen desen yok");
        return out;
    }

    /** One plane as bytes; 16-bit planes keep their high byte. */
    private static byte[] channel(In in, int w, int h, int depth, boolean packed) throws IOException {
        int step = depth / 8, row = w * step;
        byte[] raw = new byte[row * h];
        if (!packed) {
            in.need(raw.length);
            System.arraycopy(in.d, in.at, raw, 0, raw.length);
            in.at += raw.length;
        } else {
            int[] sizes = new int[h];
            for (int y = 0; y < h; y++) sizes[y] = in.u16();
            for (int y = 0; y < h; y++) {
                in.need(sizes[y]);
                int stop = in.at + sizes[y], to = y * row, edge = to + row;
                while (in.at < stop && to < edge) {
                    int n = (byte) in.u8();
                    if (n >= 0) for (int i = 0; i <= n && to < edge && in.at < stop; i++) raw[to++] = (byte) in.u8();
                    else if (n != -128) {
                        byte v = (byte) in.u8();
                        for (int i = 0; i <= -n && to < edge; i++) raw[to++] = v;
                    }
                }
                in.at = stop;
            }
        }
        if (step == 1) return raw;
        byte[] out = new byte[w * h];
        for (int i = 0; i < out.length; i++) out[i] = raw[i * 2];
        return out;
    }

    // ---------- Photoshop's descriptors, used by .grd and .asl ----------

    private static String id(In in) throws IOException {
        int n = in.i32();
        return in.ascii(n == 0 ? 4 : n).trim();
    }

    /** key → value: a map, a list, a Double, a Boolean or a String. */
    private static Map<String, Object> object(In in, int depth) throws IOException {
        if (depth > 24) throw new IOException("Dosya bozuk");
        in.text();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("class", id(in));
        int count = in.i32();
        for (int i = 0; i < count; i++) {
            String key = id(in);
            out.put(key, value(in, in.ascii(4), depth));
        }
        return out;
    }

    private static Object value(In in, String type, int depth) throws IOException {
        switch (type) {
            case "Objc": case "GlbO": return object(in, depth + 1);
            case "VlLs": {
                int n = in.i32();
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < n; i++) list.add(value(in, in.ascii(4), depth + 1));
                return list;
            }
            case "doub": return in.f64();
            case "UntF": in.skip(4); return in.f64();
            case "long": return (double) in.i32();
            case "comp": return (double) in.i64();
            case "bool": return in.u8() != 0;
            case "TEXT": return in.text();
            case "enum": id(in); return id(in);
            case "type": case "GlbC": in.text(); return id(in);
            case "alis": case "tdta": in.skip(in.i32()); return "";
            case "obj": {
                int n = in.i32();
                for (int i = 0; i < n; i++) {
                    String kind = in.ascii(4);
                    if (kind.equals("prop")) { in.text(); id(in); id(in); }
                    else if (kind.equals("Clss")) { in.text(); id(in); }
                    else if (kind.equals("Enmr")) { in.text(); id(in); id(in); id(in); }
                    else if (kind.equals("rele")) { in.text(); id(in); in.i32(); }
                    else if (kind.equals("Idnt") || kind.equals("indx")) in.i32();
                    else if (kind.equals("name")) { in.text(); id(in); in.text(); }
                    else throw new IOException("Dosya okunamadı");
                }
                return "";
            }
            default: throw new IOException("Bilinmeyen alan: " + type);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : null; }

    private static double num(Map<String, Object> m, String key, double or) {
        Object v = m == null ? null : m.get(key);
        return v instanceof Double ? (Double) v : or;
    }

    private static int argb(double r, double g, double b) {
        return 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
    }

    private static int clamp(double v) { return (int) Math.round(Math.max(0, Math.min(255, v))); }

    static int hsv(double h, double s, double v) {
        double hh = ((h % 360) + 360) % 360 / 60, c = v * s, x = c * (1 - Math.abs(hh % 2 - 1)), m = v - c;
        double[] p = hh < 1 ? new double[]{c, x, 0} : hh < 2 ? new double[]{x, c, 0} : hh < 3 ? new double[]{0, c, x}
                : hh < 4 ? new double[]{0, x, c} : hh < 5 ? new double[]{x, 0, c} : new double[]{c, 0, x};
        return argb((p[0] + m) * 255, (p[1] + m) * 255, (p[2] + m) * 255);
    }

    private static int cmyk(double c, double m, double y, double k) {
        return argb(255 * (1 - c) * (1 - k), 255 * (1 - m) * (1 - k), 255 * (1 - y) * (1 - k));
    }

    static int lab(double l, double a, double b) {
        double fy = (l + 16) / 116, fx = fy + a / 500, fz = fy - b / 200;
        double x = .9642 * back(fx), y = back(fy), z = .8249 * back(fz);
        return argb(gamma(3.1339 * x - 1.6169 * y - .4906 * z), gamma(-.9785 * x + 1.9160 * y + .0333 * z),
                gamma(.0719 * x - .2290 * y + 1.4057 * z));
    }

    private static double back(double f) { return f * f * f > .008856 ? f * f * f : (f - 16 / 116.0) / 7.787; }

    private static double gamma(double v) {
        return 255 * (v <= .0031308 ? 12.92 * v : 1.055 * Math.pow(Math.max(0, v), 1 / 2.4) - .055);
    }

    /** A colour descriptor in any of Photoshop's models. */
    private static int colour(Map<String, Object> c, int or) {
        if (c == null) return or;
        switch (String.valueOf(c.get("class"))) {
            case "RGBC": return argb(num(c, "Rd", 0), num(c, "Grn", 0), num(c, "Bl", 0));
            case "HSBC": return hsv(num(c, "H", 0), num(c, "Strt", 0) / 100, num(c, "Brgh", 0) / 100);
            case "CMYC": return cmyk(num(c, "Cyn", 0) / 100, num(c, "Mgnt", 0) / 100, num(c, "Ylw", 0) / 100, num(c, "Blck", 0) / 100);
            case "Grsc": { double g = 255 * (1 - num(c, "Gry", 0) / 100); return argb(g, g, g); }
            case "LbCl": return lab(num(c, "Lmnc", 0), num(c, "A", 0), num(c, "B", 0));
            default: return or;
        }
    }

    /** Up to eight evenly spaced colours of a gradient descriptor, or null for noise gradients. */
    private static int[] stops(Map<String, Object> g) {
        if (g == null || !(g.get("Clrs") instanceof List)) return null;
        List<double[]> at = new ArrayList<>();
        for (Object o : (List<?>) g.get("Clrs")) {
            Map<String, Object> stop = map(o);
            if (stop == null) continue;
            String type = String.valueOf(stop.get("Type"));
            int c = colour(map(stop.get("Clr")), type.equals("BckC") ? 0xFFFFFFFF : 0xFF000000);
            at.add(new double[]{num(stop, "Lctn", 0) / 4096, c});
        }
        if (at.isEmpty()) return null;
        at.sort((x, y) -> Double.compare(x[0], y[0]));
        int n = at.size() <= 2 ? 2 : 8;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0);
            int j = 0;
            while (j < at.size() && at.get(j)[0] < t) j++;
            if (at.size() == 2 && n == 2) out[i] = (int) at.get(i)[1];
            else if (j == 0) out[i] = (int) at.get(0)[1];
            else if (j == at.size()) out[i] = (int) at.get(j - 1)[1];
            else {
                double[] p = at.get(j - 1), q = at.get(j);
                double k = (t - p[0]) / Math.max(1e-6, q[0] - p[0]);
                int a = (int) p[1], b = (int) q[1];
                out[i] = argb((a >> 16 & 255) + k * ((b >> 16 & 255) - (a >> 16 & 255)), (a >> 8 & 255) + k * ((b >> 8 & 255) - (a >> 8 & 255)),
                        (a & 255) + k * ((b & 255) - (a & 255)));
            }
        }
        return out;
    }

    // ---------- .grd ----------

    static List<Gradient> gradients(byte[] data) throws IOException {
        In in = new In(data);
        if (!in.ascii(4).equals("8BGR")) throw new IOException("Bu bir GRD dosyası değil");
        if (in.u16() != 5) throw new IOException("Eski GRD sürümü desteklenmiyor");
        in.i32();
        Map<String, Object> root = object(in, 0);
        List<Gradient> out = new ArrayList<>();
        if (root.get("GrdL") instanceof List) for (Object o : (List<?>) root.get("GrdL")) {
            Map<String, Object> g = map(map(o) == null ? null : map(o).get("Grad"));
            int[] c = stops(g);
            if (c == null) continue;
            Gradient one = new Gradient();
            one.name = String.valueOf(g.get("Nm"));
            one.colours = c;
            out.add(one);
        }
        if (out.isEmpty()) throw new IOException("Bu GRD içinde gradyan bulunamadı");
        return out;
    }

    // ---------- .asl ----------

    /** A layer style as plain numbers; keys as in StyleSheet's saved looks, gradients under "grad". */
    static List<Map<String, Object>> styles(byte[] data) throws IOException {
        In in = new In(data);
        in.u16();
        if (!in.ascii(4).equals("8BSL")) throw new IOException("Bu bir ASL dosyası değil");
        in.u16();
        in.skip(in.i32());                                // embedded patterns
        int count = in.i32();
        List<Map<String, Object>> out = new ArrayList<>();
        for (int n = 0; n < count && n < 500 && in.left() > 8; n++) {
            int length = in.i32();
            in.need(length);
            int end = in.at + length;
            try {
                in.i32();
                object(in, 0);                            // name and id
                in.i32();
                Map<String, Object> fx = map(object(in, 0).get("Lefx"));
                if (fx != null) out.add(look(fx));
            } catch (IOException skipped) { /* that style only */ }
            in.at = Math.min(data.length, end + (4 - length % 4) % 4);
        }
        if (out.isEmpty()) throw new IOException("Bu ASL içinde stil bulunamadı");
        return out;
    }

    /** An effect that is switched on; newer files keep lists of them. */
    private static Map<String, Object> effect(Map<String, Object> fx, String key, String many) {
        Map<String, Object> one = map(fx.get(key));
        if (one == null && fx.get(many) instanceof List)
            for (Object o : (List<?>) fx.get(many))
                if (map(o) != null && Boolean.TRUE.equals(map(o).get("enab"))) return map(o);
        return one != null && Boolean.TRUE.equals(one.get("enab")) ? one : null;
    }

    private static Map<String, Object> look(Map<String, Object> fx) {
        Map<String, Object> s = new LinkedHashMap<>();
        double scale = num(fx, "Scl", 100) / 100;
        int[] fill = {0xFFFFFFFF};
        Map<String, Object> e = effect(fx, "SoFi", "solidFillMulti");
        if (e != null) fill = new int[]{colour(map(e.get("Clr")), 0xFFFFFFFF)};
        e = effect(fx, "GrFl", "gradientFillMulti");
        if (e != null) {
            int[] g = stops(map(e.get("Grad")));
            if (g != null) {
                if (Boolean.TRUE.equals(e.get("Rvrs"))) for (int i = 0; i < g.length / 2; i++) { int t = g[i]; g[i] = g[g.length - 1 - i]; g[g.length - 1 - i] = t; }
                s.put("grad", g);
                s.put("down", Math.abs(Math.sin(Math.toRadians(num(e, "Angl", 90)))) > .7);
            }
        }
        s.put("fill", fill);
        e = effect(fx, "FrFX", "frameFXMulti");
        if (e != null) {
            s.put("stroke", new int[]{colour(map(e.get("Clr")), 0xFF000000)});
            s.put("sw", num(e, "Sz", 3) * scale);
        }
        e = effect(fx, "DrSh", "dropShadowMulti");
        if (e != null) {
            double turn = Math.toRadians(num(e, "lagl", 120)), far = num(e, "Dstn", 5) * scale;
            s.put("shadow", true);
            s.put("sc", colour(map(e.get("Clr")), 0xFF000000));
            s.put("st", 100 - num(e, "Opct", 75));
            s.put("blur", num(e, "blur", 5) * scale);
            s.put("dx", -Math.cos(turn) * far);
            s.put("dy", Math.sin(turn) * far);
        }
        e = effect(fx, "OrGl", "outerGlowMulti");
        if (e != null) {
            s.put("glow", Math.max(1, num(e, "blur", 5) * scale));
            s.put("gc", colour(map(e.get("Clr")), 0xFFFFE066));
        }
        e = effect(fx, "ebbl", "bevelEmbossMulti");
        if (e != null) s.put("bevel", num(e, "blur", 5) * scale);
        e = effect(fx, "IrSh", "innerShadowMulti");
        if (e != null) s.put("inner", num(e, "blur", 5) * scale);
        return s;
    }

    // ---------- swatches ----------

    static List<Integer> aco(byte[] data) throws IOException {
        In in = new In(data);
        int version = in.u16(), count = in.u16();
        if (version != 1 && version != 2) throw new IOException("Bu bir ACO dosyası değil");
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < count && in.left() >= 10; i++) {
            int space = in.u16(), w = in.u16(), x = in.u16(), y = in.u16(), z = in.u16();
            if (version == 2) { int n = in.i32(); in.skip(n * 2); }
            if (space == 0) out.add(argb(w / 257.0, x / 257.0, y / 257.0));
            else if (space == 1) out.add(hsv(w / 65535.0 * 360, x / 65535.0, y / 65535.0));
            else if (space == 2) out.add(cmyk(1 - w / 65535.0, 1 - x / 65535.0, 1 - y / 65535.0, 1 - z / 65535.0));
            else if (space == 7) out.add(lab(w / 100.0, (short) x / 100.0, (short) y / 100.0));
            else if (space == 8) { double g = 255 * (1 - w / 10000.0); out.add(argb(g, g, g)); }
        }
        return out;
    }

    static List<Integer> ase(byte[] data) throws IOException {
        In in = new In(data);
        if (!in.ascii(4).equals("ASEF")) throw new IOException("Bu bir ASE dosyası değil");
        in.i32();
        int count = in.i32();
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < count && in.left() >= 6; i++) {
            int type = in.u16(), length = in.i32();
            in.need(length);
            int end = in.at + length;
            if (type == 1) {
                in.skip(in.u16() * 2);
                String model = in.ascii(4).trim();
                if (model.equals("RGB")) out.add(argb(in.f32() * 255, in.f32() * 255, in.f32() * 255));
                else if (model.equals("CMYK")) out.add(cmyk(in.f32(), in.f32(), in.f32(), in.f32()));
                else if (model.equals("LAB")) out.add(lab(in.f32() * 100, in.f32(), in.f32()));
                else if (model.equalsIgnoreCase("Gray")) { float g = in.f32() * 255; out.add(argb(g, g, g)); }
            }
            in.at = end;
        }
        return out;
    }

    // ---------- curves ----------

    /** Composite, red, green, blue: points {x, y} in 0..1. */
    static float[][][] acv(byte[] data) throws IOException {
        In in = new In(data);
        int version = in.u16(), count = in.u16();
        if (version != 1 && version != 4) throw new IOException("Bu bir ACV dosyası değil");
        float[][][] out = new float[4][][];
        for (int c = 0; c < 4; c++) out[c] = new float[][]{{0, 0}, {1, 1}};
        for (int c = 0; c < count && c < 4 && in.left() >= 2; c++) {
            int n = in.u16();
            if (n < 2 || n > 19) throw new IOException("ACV okunamadı");
            float[][] p = new float[n][];
            for (int i = 0; i < n; i++) {
                int y = in.u16(), x = in.u16();
                p[i] = new float[]{Math.min(255, x) / 255f, Math.min(255, y) / 255f};
            }
            out[c] = p;
        }
        return out;
    }
}
