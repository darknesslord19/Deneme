package app.darknes.designlab;

import android.graphics.*;

final class Render {
    static final String[] SHAPES = {"square", "circle", "triangle", "right", "diamond", "pentagon",
            "hexagon", "octagon", "star", "heart", "cross", "arrow"};

    static Path path(String kind, float w, float h, int radius) {
        Path p = new Path();
        float x = w / 2, y = h / 2;
        switch (kind) {
            case "square": {
                float r = Math.min(x, y) * radius / 100f;
                p.addRoundRect(-x, -y, x, y, r, r, Path.Direction.CW);
                return p;
            }
            case "circle": p.addOval(-x, -y, x, y, Path.Direction.CW); return p;
            case "right": poly(p, x, y, -1, -1, 1, 1, -1, 1); return p;
            case "triangle": poly(p, x, y, 0, -1, 1, 1, -1, 1); return p;
            case "diamond": poly(p, x, y, 0, -1, 1, 0, 0, 1, -1, 0); return p;
            case "pentagon": regular(p, x, y, 5, -90, 1); return p;
            case "hexagon": regular(p, x, y, 6, 0, 1); return p;
            case "octagon": regular(p, x, y, 8, 22.5f, 1); return p;
            case "star": regular(p, x, y, 10, -90, .45f); return p;
            case "cross":
                poly(p, x, y, -.33f, -1, .33f, -1, .33f, -.33f, 1, -.33f, 1, .33f, .33f, .33f,
                        .33f, 1, -.33f, 1, -.33f, .33f, -1, .33f, -1, -.33f, -.33f, -.33f);
                return p;
            case "arrow":
                poly(p, x, y, -1, -.35f, .1f, -.35f, .1f, -.8f, 1, 0, .1f, .8f, .1f, .35f, -1, .35f);
                return p;
            case "heart":
                p.moveTo(0, y);
                p.cubicTo(-x * 1.6f, -y * .1f, -x * .7f, -y * 1.5f, 0, -y * .45f);
                p.cubicTo(x * .7f, -y * 1.5f, x * 1.6f, -y * .1f, 0, y);
                p.close();
                return p;
            default: p.addRect(-x, -y, x, y, Path.Direction.CW); return p;
        }
    }

    private static void poly(Path p, float x, float y, float... v) {
        p.moveTo(v[0] * x, v[1] * y);
        for (int i = 2; i < v.length; i += 2) p.lineTo(v[i] * x, v[i + 1] * y);
        p.close();
    }

    private static void regular(Path p, float x, float y, int n, float start, float inner) {
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(start + 360.0 * i / n);
            float k = (i % 2 == 1) ? inner : 1;
            float px = (float) Math.cos(a) * x * k, py = (float) Math.sin(a) * y * k;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.close();
    }

    static Paint textPaint(Layer l) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(100);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(l.font, l.bold ? Typeface.BOLD : Typeface.NORMAL));
        return p;
    }

    /** Outline of the text, centred on 0,0, at text size 100. */
    static Path textPath(Layer l) {
        Paint p = textPaint(l);
        org.json.JSONObject set = Glyphs.of(l.glyphs);
        Path all = new Path();
        String[] lines = l.text.split("\n", -1);
        int at = 0;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (set.length() == 0) {
                Path one = new Path();
                p.getTextPath(line, 0, line.length(), 0, i * 115, one);
                all.addPath(one);
            } else {                    // letter by letter, so redrawn ones can stand in
                Paint left = new Paint(p);
                left.setTextAlign(Paint.Align.LEFT);
                float x = -left.measureText(line) / 2;
                for (int k = 0; k < line.length(); ) {
                    int n = Character.charCount(line.codePointAt(k));
                    String ch = line.substring(k, k + n), key = Glyphs.key(set, at + k, ch);
                    Path one = new Path();
                    if (key == null) left.getTextPath(ch, 0, ch.length(), x, i * 115, one);
                    else {
                        one = Glyphs.path(Shape2.read(set.optString(key)), 1 / Glyphs.UNIT);
                        one.offset(x, i * 115);
                    }
                    all.addPath(one);
                    x += left.measureText(ch);
                    k += n;
                }
            }
            at += line.length() + 1;
        }
        if (set.length() > 0) all.setFillType(Path.FillType.EVEN_ODD);
        RectF r = new RectF();
        all.computeBounds(r, true);
        all.offset(-r.centerX(), -r.centerY());
        return all;
    }

    /** Gives a text layer the box its words need, at the given letter size. */
    static void fit(Layer l, float size) {
        RectF r = new RectF();
        textPath(l).computeBounds(r, true);
        l.w = Math.max(20, r.width() * size / 100);
        l.h = Math.max(20, r.height() * size / 100);
    }

    static Path outlineOf(Layer l) {
        if (l.shape.equals("letter")) return sized(Glyphs.path(Shape2.read(l.outline), 1), l);
        if (!l.shape.equals("text")) return path(l.shape, l.w, l.h, l.radius);
        Path p = textPath(l);
        RectF r = new RectF();
        p.computeBounds(r, true);
        Matrix m = new Matrix();
        m.setScale(l.w / Math.max(1, r.width()), l.h / Math.max(1, r.height()));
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
        switch (kind) {
            case 0: return new LinearGradient(r.left, y, r.right, y, c[0], c[1], Shader.TileMode.CLAMP);
            case 2: return new LinearGradient(r.left, r.top, r.right, r.bottom, c[0], c[1], Shader.TileMode.CLAMP);
            case 3: return new RadialGradient(x, y, far * .7f, c[0], c[1], Shader.TileMode.CLAMP);
            case 4: return new RadialGradient(x, r.top, far, c[0], c[1], Shader.TileMode.CLAMP);
            case 5: return new RadialGradient(r.left, y, far, c[0], c[1], Shader.TileMode.CLAMP);
            case 6: return new SweepGradient(x, y, c[0], c[1]);
            default: return new LinearGradient(x, r.top, x, r.bottom, c[0], c[1], Shader.TileMode.CLAMP);
        }
    }

    static void paintColors(Paint p, int[] colors, float w, float h) {
        p.setColor(colors[0]);
        p.setShader(shader(colors, new RectF(-w / 2, -h / 2, w / 2, h / 2)));
    }

    static void background(Canvas c, int[] bg, float size) {
        Paint p = new Paint();
        if (bg == null) return;
        p.setColor(bg[0]);
        p.setShader(shader(bg, new RectF(0, 0, size, size)));
        c.drawRect(0, 0, size, size, p);
    }

    /** scale = output pixels per page unit; blur radius and offset follow it. */
    static void layer(Canvas c, Layer l, float scale) {
        if (!l.visible) return;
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
        if (l.inner > 0 || l.bevel > 0) {
            Layer flat = l.copy();
            flat.image = Fx.styled(l);
            flat.inner = 0;
            flat.bevel = 0;
            flat.depth = 0;
            flat.strokeWidth = l.image != null ? l.strokeWidth : 0;
            layer(c, flat, scale);
            return;
        }
        if (l.reflection) {
            RectF area = new RectF(-l.w, l.h / 2, l.w, l.h * 1.5f);
            c.save();
            c.translate(l.cx, l.cy);
            c.rotate(l.angle);
            c.saveLayer(area, null);
            c.save();
            c.scale(1, -1, 0, l.h / 2 + 4);
            Layer m = l.copy();
            m.cx = 0; m.cy = 0; m.angle = 0; m.reflection = false; m.shadow = false;
            layer(c, m, scale);
            c.restore();
            Paint fade = new Paint();
            fade.setShader(new LinearGradient(0, l.h / 2, 0, l.h * 1.3f, 0x88000000, 0, Shader.TileMode.CLAMP));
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
        if (l.shadow) {
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
            s.setColor(l.shadowColor);
            s.setAlpha(Math.round(l.opacity * 2.55f * .7f));
            if (l.blur > 0) s.setMaskFilter(new BlurMaskFilter(Math.max(.1f, l.blur * scale), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(l.dx, l.dy);
            if (path != null) c.drawPath(path, s);
            else {
                Bitmap alpha = l.image.extractAlpha();
                c.drawBitmap(alpha, null, box, s);
                alpha.recycle();
            }
            c.restore();
        }
        if (path != null) {
            if (l.depth > 0) {
                Paint side = new Paint(Paint.ANTI_ALIAS_FLAG);
                side.setStyle(Paint.Style.FILL_AND_STROKE);
                side.setStrokeWidth(l.strokeWidth);
                int base = l.strokeWidth > 0 ? l.stroke[0] : l.fill[Math.min(1, l.fill.length - 1)];
                for (int i = l.depth; i > 0; i--) {
                    side.setColor(darker(base, .5f + .25f * (l.depth - i) / l.depth));
                    side.setAlpha(Math.round(l.opacity * 2.55f));
                    c.save();
                    c.translate(i, i * .5f);
                    c.drawPath(path, side);
                    c.restore();
                }
            }
            paintColors(p, l.fill, l.w, l.h);
            p.setAlpha(Math.round(l.opacity * 2.55f));
            c.drawPath(path, p);
            if (l.strokeWidth > 0) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(l.strokeWidth);
                p.setStrokeJoin(Paint.Join.ROUND);
                paintColors(p, l.stroke, l.w, l.h);
                p.setAlpha(Math.round(l.opacity * 2.55f));
                c.drawPath(path, p);
            }
        } else {
            if (l.strokeWidth > 0) {          // outline that follows the picture's own shape
                Bitmap alpha = l.image.extractAlpha();
                Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                edge.setColor(l.stroke[0]);
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * i / 12;
                    float ox = (float) Math.cos(a) * l.strokeWidth, oy = (float) Math.sin(a) * l.strokeWidth;
                    c.drawBitmap(alpha, null, new RectF(box.left + ox, box.top + oy, box.right + ox, box.bottom + oy), edge);
                }
                alpha.recycle();
            }
            p.setAlpha(Math.round(l.opacity * 2.55f));
            c.drawBitmap(l.image, null, box, p);
        }
        c.restore();
    }

    static Bitmap bitmap(Page page, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float k = size / (float) Page.SIZE;
        c.scale(k, k);
        background(c, page.bg, Page.SIZE);
        for (Layer l : page.layers) layer(c, l, k);
        return b;
    }
}
