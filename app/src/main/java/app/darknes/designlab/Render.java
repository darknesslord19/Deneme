package app.darknes.designlab;

import android.graphics.*;

final class Render {
    static final String[] SHAPES = new String[ShapeData.ALL.length + LineShapes.NAMES.length];
    private static final java.util.HashMap<String, Path> UNIT = new java.util.HashMap<>();
    private static final java.util.HashMap<String, String[]> LIBRARY = new java.util.HashMap<>();

    /** Height to width of a shape as it was drawn. */
    static float aspect(String kind) {
        String[] s = LIBRARY.get(kind);
        return s == null ? 1 : Float.parseFloat(s[1]);
    }

    static {
        for (String[][] group : ShapeLibrary.ALL) for (String[] s : group) LIBRARY.put(s[0], s);
        for (String[][] group : LegacyShapes.ALL) for (String[] s : group) LIBRARY.put(s[0], s);
        for (int i = 0; i < ShapeData.ALL.length; i++) SHAPES[i] = ShapeData.ALL[i][0];
        System.arraycopy(LineShapes.NAMES, 0, SHAPES, ShapeData.ALL.length, LineShapes.NAMES.length);
    }

    /** A library shape built in the -1..1 box. */
    private static synchronized Path unit(String kind) {
        Path done = UNIT.get(kind);
        if (done != null) return done;
        String[] found = LIBRARY.get(kind);
        for (String[] shape : found != null ? new String[][]{found} : ShapeData.ALL) {
            if (!shape[0].equals(kind)) continue;
            // built large, so that joining and cutting stay exact
            Matrix big = new Matrix();
            big.setScale(1000, 1000);
            Path all = null;
            for (int i = found != null ? 2 : 1; i < shape.length; i++) {
                Path part = SvgPath.parse(found != null ? Smooth.of(shape[i].substring(1)) : shape[i].substring(1));
                part.transform(big);
                if (all == null) all = part;
                else all.op(part, shape[i].charAt(0) == '-' ? Path.Op.DIFFERENCE : Path.Op.UNION);
            }
            // one outline without inner edges, so that borders and shadows follow the shape
            if (found != null && shape.length == 3 && shape[2].length() < 8000) all.op(new Path(), Path.Op.UNION);
            Matrix small = new Matrix();
            small.setScale(.001f, .001f);
            all.transform(small);
            UNIT.put(kind, all);
            return all;
        }
        return null;
    }

    static Path path(String kind, float w, float h, int radius) {
        if (LineShapes.is(kind)) return LineShapes.path(kind, w, h, radius, Math.min(w, h) * .08f, 3);
        Path p = new Path();
        float x = w / 2, y = h / 2;
        switch (kind) {
            case "square": {
                float r = Math.min(x, y) * radius / 100f;
                p.addRoundRect(-x, -y, x, y, r, r, Path.Direction.CW);
                return p;
            }
            case "circle": p.addOval(-x, -y, x, y, Path.Direction.CW); return p;
            case "arrow":
                poly(p, x, y, -1, -.35f, .1f, -.35f, .1f, -.8f, 1, 0, .1f, .8f, .1f, .35f, -1, .35f);
                return p;
            default: {
                Path shape = unit(kind);
                if (shape == null) { p.addRect(-x, -y, x, y, Path.Direction.CW); return p; }
                Matrix m = new Matrix();
                m.setScale(x, y);
                shape.transform(m, p);
                return p;
            }
        }
    }

    private static void poly(Path p, float x, float y, float... v) {
        p.moveTo(v[0] * x, v[1] * y);
        for (int i = 2; i < v.length; i += 2) p.lineTo(v[i] * x, v[i + 1] * y);
        p.close();
    }

    static Paint textPaint(Layer l) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(100);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Fonts.face(l.font, l.bold));
        return p;
    }

    /**
     * The text with long lines broken between words. A space turns into a line break, so every
     * letter keeps its position in the string (redrawn letters are found by it).
     */
    /** Lines no wider than the limit: breaks at spaces, after / - . _ ? &, and inside a word when nothing else fits. */
    static String wrapped(Layer l) {
        if (l.wrap <= 0) return l.text;
        Paint p = textPaint(l);
        p.setTextAlign(Paint.Align.LEFT);
        StringBuilder out = new StringBuilder();
        String[] paras = l.text.split("\n", -1);
        for (int n = 0; n < paras.length; n++) {
            String para = paras[n];
            if (n > 0) out.append('\n');
            int start = 0;
            while (start < para.length()) {
                int end = start, stop = -1;
                while (end < para.length()) {
                    int next = end + Character.charCount(para.codePointAt(end));
                    if (next - start > 1 && p.measureText(para, start, next) + l.track * (next - start - 1) > l.wrap) break;
                    end = next;
                    if (" /-._?&".indexOf(para.charAt(end - 1)) >= 0) stop = end;
                }
                if (end == start) end = start + Character.charCount(para.codePointAt(start));
                int cut = end < para.length() && stop > start && para.charAt(end) != ' ' ? stop : end;
                int tail = cut;
                while (tail > start && para.charAt(tail - 1) == ' ') tail--;
                out.append(para, start, tail);
                start = cut;
                while (start < para.length() && para.charAt(start) == ' ') start++;
                if (start < para.length()) out.append('\n');
            }
        }
        return out.toString();
    }

    /** One letter's outline and its place in the text. */
    static final class Piece {
        final int at;
        Path path;
        Piece(int at, Path path) { this.at = at; this.path = path; }
    }

    /** Outline of the text, centred on 0,0, at text size 100. */
    static Path textPath(Layer l) { return textPath(l, null); }

    /** As above; with a list, each letter's own outline is collected as well. */
    static Path textPath(Layer l, java.util.List<Piece> pieces) {
        Paint p = textPaint(l);
        org.json.JSONObject set = Glyphs.of(l.glyphs);
        Path all = new Path();
        String words = wrapped(l);
        if (l.vertical) {                       // one letter under the other
            StringBuilder down = new StringBuilder();
            words.replace('\n', ' ').codePoints().forEach(k -> { if (down.length() > 0) down.append('\n'); down.appendCodePoint(k); });
            words = down.toString();
        }
        String[] lines = words.split("\n", -1);
        int at = 0;
        Paint left = new Paint(p);
        left.setTextAlign(Paint.Align.LEFT);
        float[] wide = new float[lines.length];
        float widest = 0;
        org.json.JSONObject own = Spans.of(l);
        boolean apart = pieces != null || own.length() > 0 || l.wave != 0 || l.tilt != 0;
        int before = 0;
        for (int i = 0; i < lines.length; i++) {
            wide[i] = left.measureText(lines[i]) + l.track * Math.max(0, lines[i].codePointCount(0, lines[i].length()) - 1);
            if (own.length() > 0)                        // letters with their own size or font
                for (int k = 0; k < lines[i].length(); ) {
                    int n = Character.charCount(lines[i].codePointAt(k));
                    org.json.JSONObject one = Spans.at(own, before + k);
                    if (one != null) {
                        String ch = lines[i].substring(k, k + n);
                        wide[i] += letterPaint(left, l, one).measureText(ch) * one.optInt("s", 100) / 100f - left.measureText(ch);
                    }
                    k += n;
                }
            before += lines[i].length() + 1;
            widest = Math.max(widest, wide[i]);
        }
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            float x = l.align == 1 ? -widest / 2 : l.align == 2 ? widest / 2 - wide[i] : -wide[i] / 2;
            int spaces = line.length() - line.replace(" ", "").length();
            float extra = l.justify && i < lines.length - 1 && spaces > 0 ? (widest - wide[i]) / spaces : 0;
            if (extra > 0) x = -widest / 2;
            if (l.underline && !line.isEmpty()) all.addRect(x, i * l.leading + 10, x + wide[i] + extra * spaces, i * l.leading + 18, Path.Direction.CW);
            float y = i * l.leading;
            if (set.length() == 0 && l.track == 0 && extra == 0 && !apart) {
                Path one = new Path();
                left.getTextPath(line, 0, line.length(), x, y, one);
                all.addPath(one);
            } else {                    // letter by letter: spacing, and redrawn ones can stand in
                for (int k = 0; k < line.length(); ) {
                    int n = Character.charCount(line.codePointAt(k));
                    String ch = line.substring(k, k + n), key = set.length() == 0 ? null : Glyphs.key(set, at + k, ch);
                    Path one = new Path();
                    org.json.JSONObject mine = Spans.at(own, at + k);
                    Paint pen = mine == null ? left : letterPaint(left, l, mine);
                    if (key == null) pen.getTextPath(ch, 0, ch.length(), 0, 0, one);
                    else one = Glyphs.path(Shape2.read(set.optString(key)), 1 / Glyphs.UNIT);
                    float size = mine == null ? 1 : mine.optInt("s", 100) / 100f, advance = pen.measureText(ch) * size;
                    float rise = (mine == null ? 0 : mine.optInt("y")) + l.wave * (float) Math.sin((at + k) * 1.25);
                    float turn = (mine == null ? 0 : mine.optInt("r")) + l.tilt * (float) Math.sin((at + k) * 1.7);
                    Matrix place = new Matrix();
                    place.setScale(size, size);
                    place.postRotate(turn, advance / 2, -35 * size);
                    place.postTranslate(x, y + rise);
                    one.transform(place);
                    all.addPath(one);
                    if (pieces != null && !ch.equals(" ")) pieces.add(new Piece(at + k, one));
                    x += advance + l.track + (ch.equals(" ") ? extra : 0);
                    k += n;
                }
            }
            at += line.length() + 1;
        }
        if (l.slant != 0 || l.skewY != 0) {
            Matrix lean = new Matrix();
            lean.setSkew(-l.slant / 100f, -l.skewY / 100f);
            all.transform(lean);
            if (pieces != null) for (Piece q : pieces) q.path.transform(lean);
        }
        RectF over = new RectF();
        all.computeBounds(over, true);
        all = Warp.apply(all, l.warp, l.bend, over);
        if (pieces != null) for (Piece q : pieces) q.path = Warp.apply(q.path, l.warp, l.bend, over);
        all.computeBounds(over, true);
        all = Fx2.mesh(all, l.mesh, over);
        if (pieces != null) for (Piece q : pieces) q.path = Fx2.mesh(q.path, l.mesh, over);
        RectF r = new RectF();
        all.computeBounds(r, true);
        if ((l.keyX != 0 || l.keyY != 0) && r.width() > 0 && r.height() > 0) {   // one side drawn nearer than the other
            float ax = l.keyY / 200f * r.width(), ay = l.keyX / 200f * r.height();
            float[] from = {r.left, r.top, r.right, r.top, r.right, r.bottom, r.left, r.bottom};
            float[] to = {r.left + ax, r.top + ay, r.right - ax, r.top - ay, r.right + ax, r.bottom + ay, r.left - ax, r.bottom - ay};
            Matrix key = new Matrix();
            key.setPolyToPoly(from, 0, to, 0, 4);
            all.transform(key);
            if (pieces != null) for (Piece q : pieces) q.path.transform(key);
            all.computeBounds(r, true);
        }
        all.offset(-r.centerX(), -r.centerY());
        if (pieces != null) for (Piece q : pieces) q.path.offset(-r.centerX(), -r.centerY());
        return all;
    }

    private static Paint letterPaint(Paint base, Layer l, org.json.JSONObject one) {
        String font = one.optString("f");
        if (font.isEmpty()) return base;
        Paint p = new Paint(base);
        p.setTypeface(Fonts.face(font, l.bold));
        return p;
    }

    /** The letters of a text layer, placed exactly where its outline draws them. */
    static java.util.List<Piece> pieces(Layer l) {
        java.util.ArrayList<Piece> out = new java.util.ArrayList<>();
        Path whole = textPath(l, out);
        RectF r = new RectF();
        whole.computeBounds(r, true);
        Matrix m = new Matrix();
        m.setScale(Math.max(1, l.w - l.padL - l.padR) / Math.max(1, r.width()), Math.max(1, l.h - l.padT - l.padB) / Math.max(1, r.height()));
        m.postTranslate((l.padL - l.padR) / 2f, (l.padT - l.padB) / 2f);
        for (Piece q : out) q.path.transform(m);
        return out;
    }

    /** Extra outlines, outermost first; a letter's own extra width pushes all of its rings out. */
    private static void rings(Canvas c, Layer l, Path path, java.util.List<Piece> pieces, org.json.JSONObject own, int alpha) {
        boolean thicker = false;
        if (pieces != null)
            for (Piece q : pieces) {
                org.json.JSONObject one = Spans.at(own, q.at);
                if (one != null && one.optInt("o") > 0) thicker = true;
            }
        if (l.stroke2Width <= 0 && l.stroke3Width <= 0 && !thicker) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.save();
        c.clipOutPath(path);
        for (int ring = 3; ring >= 1; ring--) {
            int width = l.strokeWidth + (ring > 1 ? l.stroke2Width : 0) + (ring > 2 ? l.stroke3Width : 0);
            if (ring == 3 && l.stroke3Width <= 0 || ring == 2 && l.stroke2Width <= 0 || ring == 1 && !thicker) continue;
            paintColors(p, ring == 3 ? l.stroke3 : ring == 2 ? l.stroke2 : l.stroke, l.w + width * 2, l.h + width * 2);
            p.setAlpha(alpha);
            if (!thicker) {
                p.setStrokeWidth(width * 2);
                c.drawPath(path, p);
            } else
                for (Piece q : pieces) {
                    org.json.JSONObject one = Spans.at(own, q.at);
                    int more = one == null ? 0 : one.optInt("o");
                    if (width + more <= 0 || ring == 1 && more <= 0) continue;
                    p.setStrokeWidth((width + more) * 2);
                    c.drawPath(q.path, p);
                }
        }
        c.restore();
    }

    /** A coloured shadow falling inwards from the edge. */
    private static void innerShadow(Canvas c, Layer l, Path path, float scale) {
        RectF b = new RectF();
        path.computeBounds(b, true);
        b.inset(-200, -200);
        Path around = new Path();
        around.addRect(b, Path.Direction.CW);
        around.op(path, Path.Op.DIFFERENCE);
        around.offset(l.innerX, l.innerY);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(l.innerColor);
        p.setAlpha(Math.round(l.opacity * 2.55f * l.innerAlpha / 100f));
        if (l.innerBlur > 0) p.setMaskFilter(new BlurMaskFilter(Math.max(.1f, l.innerBlur * scale), BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.clipPath(path);
        c.drawPath(around, p);
        c.restore();
    }

    /** Gives a text layer the box its words need, at the given letter size. */
    static void fit(Layer l, float size) {
        RectF r = new RectF();
        textPath(l).computeBounds(r, true);
        l.w = Math.max(20, r.width() * size / 100) + l.padL + l.padR;
        l.h = Math.max(20, r.height() * size / 100) + l.padT + l.padB;
    }

    static Path outlineOf(Layer l) {
        if (l.shape.equals("letter")) return sized(Glyphs.path(Shape2.read(l.outline), 1), l);
        if (l.shape.equals("icon")) {                       // the 24×24 box of the library fills the layer
            Matrix m = new Matrix();
            m.setTranslate(-12, -12);
            m.postScale(l.w / 24, l.h / 24);
            Path p = new Path();
            Icons.path(l.outline).transform(m, p);
            return p;
        }
        if (l.shape.equals("vector")) {                     // an imported shape, kept in the -1..1 box
            Matrix m = new Matrix();
            m.setScale(l.w / 2, l.h / 2);
            Path p = new Path();
            Path kept = SvgPath.parse(l.outline);
            kept.setFillType(Path.FillType.EVEN_ODD);        // the outline has no overlapping parts, only holes
            kept.transform(m, p);
            p.setFillType(Path.FillType.EVEN_ODD);
            return p;
        }
        if (LineShapes.is(l.shape)) return LineShapes.path(l.shape, l.w, l.h, l.radius, l.thick, l.cells);
        if (!l.shape.equals("text")) {
            Path plain = path(l.shape, l.w, l.h, l.radius);
            if (l.radius <= 0 || l.shape.equals("square") || l.shape.equals("circle")) return plain;
            Paint round = new Paint();                       // every other shape has its corners eased
            round.setStyle(Paint.Style.FILL);
            round.setPathEffect(new CornerPathEffect(Math.min(l.w, l.h) * l.radius / 250f));
            Path eased = new Path();
            round.getFillPath(plain, eased);
            eased.setFillType(plain.getFillType());
            return eased;
        }
        Path p = textPath(l);
        RectF r = new RectF();
        p.computeBounds(r, true);
        Matrix m = new Matrix();
        m.setScale(Math.max(1, l.w - l.padL - l.padR) / Math.max(1, r.width()), Math.max(1, l.h - l.padT - l.padB) / Math.max(1, r.height()));
        m.postTranslate((l.padL - l.padR) / 2f, (l.padT - l.padB) / 2f);
        p.transform(m);
        return p;
    }

    private static Path sized(Path p, Layer l) {
        RectF r = Glyphs.bounds(p);
        Matrix m = new Matrix();
        m.setTranslate(-r.centerX(), -r.centerY());
        m.postScale(l.w / Math.max(1, r.width()), l.h / Math.max(1, r.height()));
        p.transform(m);
        return p;
    }

    static int darker(int c, float k) {
        return Color.argb(Color.alpha(c), (int) (Color.red(c) * k), (int) (Color.green(c) * k), (int) (Color.blue(c) * k));
    }

    /** {colour} or {from, to, kind}; kinds follow Ui.KINDS. */
    static Shader shader(int[] c, RectF r) {
        if (c.length < 2) return null;
        int kind = c.length > 2 ? c[2] : 1;
        float x = r.centerX(), y = r.centerY(), far = Math.max(1, Math.max(r.width(), r.height()));
        if (kind == 13 || kind == 15 || kind == 17 || kind == 21) return Gradients.picture(kind, c[0], c[1], r);
        if (kind == GradientValue.KIND) return GradientValue.shader(c, r);
        float half = Math.max(1, Math.max(r.width(), r.height()) / 2);
        switch (kind) {
            case 12: return new LinearGradient(r.left, y, r.right, y, new int[]{c[1], c[0], c[1]}, null, Shader.TileMode.CLAMP);
            case 14: {
                Shader oval = new RadialGradient(0, 0, 1, c[0], c[1], Shader.TileMode.CLAMP);
                Matrix fit = new Matrix();
                fit.setScale(Math.max(1, r.width() * .56f), Math.max(1, r.height() * .56f));
                fit.postTranslate(x, y);
                oval.setLocalMatrix(fit);
                return oval;
            }
            case 16: {
                int mid = Gradients.mix(c[0], c[1], .5f);
                return new SweepGradient(x, y, new int[]{mid, c[1], mid, c[0], mid}, null);
            }
            case 18: {                                                      // eight rays
                int[] rays = new int[17];
                for (int i = 0; i < rays.length; i++) rays[i] = c[i % 2];
                return new SweepGradient(x, y, rays, null);
            }
            case 19: return new RadialGradient(x, y, half * .5f, new int[]{c[1], c[0], c[1]}, null, Shader.TileMode.REPEAT);
            case 20: return new LinearGradient(r.left, r.top, r.left + half * .32f, r.top + half * .32f,
                    new int[]{c[0], c[0], c[1], c[1]}, new float[]{0, .49f, .51f, 1}, Shader.TileMode.REPEAT);
            case 22: return new LinearGradient(r.left, r.top, r.right, r.bottom, Ui.stops(c), null, Shader.TileMode.CLAMP);
            case 23: return new LinearGradient(r.left, r.bottom, r.right, r.top, c[0], c[1], Shader.TileMode.CLAMP);
            case 10: return new LinearGradient(r.left, y, r.right, y, Ui.stops(c), null, Shader.TileMode.CLAMP);
            case 11: return new LinearGradient(x, r.top, x, r.bottom, Ui.stops(c), null, Shader.TileMode.CLAMP);
            case 0: return new LinearGradient(r.left, y, r.right, y, c[0], c[1], Shader.TileMode.CLAMP);
            case 2: return new LinearGradient(r.left, r.top, r.right, r.bottom, c[0], c[1], Shader.TileMode.CLAMP);
            case 3: return new RadialGradient(x, y, far * .7f, c[0], c[1], Shader.TileMode.CLAMP);
            case 4: return new RadialGradient(x, r.top, far, c[0], c[1], Shader.TileMode.CLAMP);
            case 5: return new RadialGradient(r.left, y, far, c[0], c[1], Shader.TileMode.CLAMP);
            case 6: return new SweepGradient(x, y, c[0], c[1]);
            case 7: return new LinearGradient(x, r.top, x, r.bottom, new int[]{c[0], c[1], c[0], c[1]},   // metal: two bands
                    new float[]{0, .5f, .54f, 1}, Shader.TileMode.CLAMP);
            case 8: return new LinearGradient(r.left, r.top, r.left + far * .16f, r.top + far * .1f, c[0], c[1], Shader.TileMode.MIRROR);   // foil
            case 9: return new LinearGradient(r.left, r.top, r.right, r.bottom,                     // pastel rainbow between the two
                    new int[]{c[0], 0xFFF5B8F0, 0xFFFFF0A8, 0xFFB7F3C8, c[1]}, null, Shader.TileMode.CLAMP);
            default: return new LinearGradient(x, r.top, x, r.bottom, c[0], c[1], Shader.TileMode.CLAMP);
        }
    }

    static void paintColors(Paint p, int[] colors, float w, float h) {
        p.setColor(colors[0]);
        p.setShader(shader(colors, new RectF(-w / 2, -h / 2, w / 2, h / 2)));
    }

    static void background(Canvas c, int[] bg, float w, float h) {
        Paint p = new Paint();
        if (bg == null) return;
        p.setColor(bg[0]);
        p.setShader(shader(bg, new RectF(0, 0, w, h)));
        c.drawRect(0, 0, w, h, p);
    }

    /** scale = output pixels per page unit; blur radius and offset follow it. */
    static void layer(Canvas c, Layer l, float scale) {
        if (!l.visible) return;
        if (Fx2.wraps(l) && l.blend.equals("Normal")) { Fx2.layer(c, l, scale); return; }
        if (!l.blend.equals("Normal")) {
            Paint mode = new Paint();
            mode.setBlendMode(BlendMode.valueOf(l.blend));
            c.saveLayer(null, mode);
            Layer plain = l.copy();
            plain.blend = "Normal";
            layer(c, plain, scale);
            c.restore();
            return;
        }
        if (!l.echo.isEmpty() && l.image == null) { Echo.draw(c, l, scale); return; }
        if (l.inner > 0 || l.bevel > 0) {
            Layer flat = l.copy();
            flat.image = Fx.styled(l);
            flat.inner = 0;
            flat.bevel = 0;
            flat.depth = 0;
            flat.strokeWidth = l.image != null ? l.strokeWidth : 0;
            if (l.image == null && (l.depth > 0 || l.drop3d > 0)) {   // the sides first, the raised face over them
                Layer under = l.copy();
                under.inner = 0;
                under.bevel = 0;
                layer(c, under, scale);
                flat.shadow = false;
                flat.glow = 0;
                flat.drop3d = 0;
                flat.reflection = false;
                flat.back = 0;
            }
            layer(c, flat, scale);
            return;
        }
        if (l.reflection) {
            RectF area = new RectF(-l.w, l.h / 2 + Math.min(0, l.mirrorGap), l.w, l.h * 1.5f + Math.max(0, l.mirrorGap));
            c.save();
            c.translate(l.cx, l.cy);
            c.rotate(l.angle);
            c.saveLayer(area, null);
            c.save();
            c.scale(1, -1, 0, l.h / 2 + l.mirrorGap / 2f);
            Layer m = l.copy();
            m.cx = 0; m.cy = 0; m.angle = 0; m.reflection = false; m.shadow = false;
            layer(c, m, scale);
            c.restore();
            Paint fade = new Paint();
            fade.setShader(new LinearGradient(0, l.h / 2, 0, l.h / 2 + l.h * l.mirrorLength / 75f, Math.round(l.mirrorAlpha * 2.55f) << 24, 0, Shader.TileMode.CLAMP));
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            c.drawRect(area, fade);
            c.restore();
            c.restore();
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF box = new RectF(-l.w / 2, -l.h / 2, l.w / 2, l.h / 2);
        Path path = l.image == null ? outlineOf(l) : null;
        c.save();
        c.translate(l.cx, l.cy);
        c.rotate(l.angle);
        if (l.rotX != 0 || l.rotY != 0) {
            Camera camera = new Camera();
            camera.setLocation(0, 0, -Math.max(8, Math.max(l.w, l.h) / 24f));   // far enough not to tear large layers
            camera.rotateX(l.rotX);
            camera.rotateY(l.rotY);
            Matrix turned = new Matrix();
            camera.getMatrix(turned);
            c.concat(turned);
        }
        if (l.back != 0) {
            Paint behind = new Paint(Paint.ANTI_ALIAS_FLAG);
            behind.setColor(l.back);
            behind.setAlpha(Math.round(l.opacity * 2.55f));
            float round = Math.min(l.w, l.h) * l.backRound / 100f;
            c.drawRoundRect(box.left - 16, box.top - 16, box.right + 16, box.bottom + 16, round, round, behind);
        }
        if (l.drop3d > 0 && path != null) {
            Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
            solid.setColor(l.shadowColor);
            solid.setAlpha(Math.round(l.opacity * 2.55f));
            float ux = (float) Math.cos(Math.toRadians(l.drop3dAngle)), uy = (float) Math.sin(Math.toRadians(l.drop3dAngle));
            for (int i = l.drop3d; i > 0; i--) {
                c.save();
                c.translate(ux * i, uy * i);
                c.drawPath(path, solid);
                c.restore();
            }
        }
        if (l.shadow) {
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
            s.setColor(l.shadowColor);
            s.setAlpha(Math.round(l.opacity * 2.55f * (100 - l.shadowClear) / 100f));
            if (l.blur > 0) s.setMaskFilter(new BlurMaskFilter(Math.max(.1f, l.blur * scale), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(l.dx, l.dy);
            int reach = l.stroke2Width > 0 || l.stroke3Width > 0 ? l.strokeWidth + l.stroke2Width + l.stroke3Width : 0;
            if (path != null && reach > 0) {             // the shadow starts at the outermost outline
                s.setStyle(Paint.Style.FILL_AND_STROKE);
                s.setStrokeJoin(Paint.Join.ROUND);
                s.setStrokeWidth(reach * 2);
            }
            if (path != null) c.drawPath(path, s);
            else {
                Bitmap alpha = l.image.extractAlpha();
                c.drawBitmap(alpha, null, box, s);
                alpha.recycle();
            }
            c.restore();
        }
        if (l.glow > 0) glow(c, l, path, box, scale);
        if (path != null) {
            if (l.depth > 0) {
                Paint side = new Paint(Paint.ANTI_ALIAS_FLAG);
                side.setStyle(Paint.Style.FILL_AND_STROKE);
                side.setStrokeWidth(l.strokeWidth);
                int base = l.side != 0 ? l.side : l.strokeWidth > 0 ? l.stroke[0] : l.fill[Math.min(1, l.fill.length - 1)];
                for (int i = l.depth; i > 0; i--) {
                    side.setColor(darker(base, .5f + .25f * (l.depth - i) / l.depth));
                    side.setAlpha(Math.round(l.opacity * 2.55f));
                    c.save();
                    c.translate(i, i * .5f);
                    c.drawPath(path, side);
                    c.restore();
                }
            }
            org.json.JSONObject own = Spans.of(l);
            java.util.List<Piece> pieces = own.length() > 0 && l.shape.equals("text") ? pieces(l) : null;
            rings(c, l, path, pieces, own, Math.round(l.opacity * 2.55f));
            paintColors(p, l.fill, l.w, l.h);
            p.setAlpha(Math.round(l.opacity * l.fillAlpha * .0255f));
            if (l.soft > 0) p.setMaskFilter(new BlurMaskFilter(Math.max(.1f, l.soft * scale), BlurMaskFilter.Blur.NORMAL));
            if (l.fill.length > 1 || (l.fill[0] >>> 24) != 0) c.drawPath(path, p);     // a clear fill leaves only the outline
            if (pieces != null)
                for (Piece q : pieces) {
                    int[] colors = Spans.colors(Spans.at(own, q.at));
                    if (colors == null) continue;
                    RectF at = new RectF();
                    q.path.computeBounds(at, true);
                    p.setColor(colors[0]);
                    p.setShader(shader(colors, at));
                    p.setAlpha(Math.round(l.opacity * 2.55f));
                    c.drawPath(q.path, p);
                }
            if (l.innerOn) innerShadow(c, l, path, scale);
            Stroke.draw(c, l, path, Math.round(l.opacity * 2.55f));
        } else {
            p.setAlpha(Math.round(l.opacity * 2.55f));
            c.drawBitmap(l.image, null, box, p);
            if (l.strokeWidth > 0) Stroke.draw(c, l, Stroke.contour(l), Math.round(l.opacity * 2.55f));
        }
        c.restore();
    }

    /** Light spilling from the edges: a wide soft halo and a tight bright one. */
    private static void glow(Canvas c, Layer l, Path path, RectF box, float scale) {
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        g.setColor(l.glowColor);
        g.setAlpha(Math.round(l.opacity * 2.55f));
        Bitmap alpha = path == null ? l.image.extractAlpha() : null;
        for (int ring = 0; ring < 2; ring++) {
            float radius = l.glow * scale * (ring == 0 ? 1 : .3f);
            g.setMaskFilter(new BlurMaskFilter(Math.max(.5f, radius), BlurMaskFilter.Blur.NORMAL));
            for (int i = 0; i < l.glowPower; i++) {
                if (path != null) c.drawPath(path, g);
                else c.drawBitmap(alpha, null, box, g);
            }
        }
        if (alpha != null) alpha.recycle();
    }

    /** size = the longer side of the result. */
    /** All layers in order; those clipped to the one below are painted only over it. */
    static void layers(Canvas c, java.util.List<Layer> all, float scale) {
        for (int i = 0; i < all.size(); ) {
            Layer base = all.get(i);
            int end = i + 1;
            while (end < all.size() && all.get(end).clip) end++;
            if (end == i + 1) layer(c, base, scale);
            else if (base.visible) {
                c.saveLayer(null, null);
                layer(c, base, scale);
                Paint inside = new Paint();
                inside.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP));
                c.saveLayer(null, inside);
                for (int j = i + 1; j < end; j++) layer(c, all.get(j), scale);
                c.restore();
                c.restore();
            }
            i = end;
        }
    }

    static Bitmap bitmap(Page page, int size) {
        float k = size / (float) Math.max(page.w, page.h);
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(page.w * k)), Math.max(1, Math.round(page.h * k)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(k, k);
        background(c, page.bg, page.w, page.h);
        layers(c, page.layers, k);
        return b;
    }
}
