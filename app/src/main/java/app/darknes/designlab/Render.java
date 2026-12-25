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

    static void paintColors(Paint p, int[] colors, float w, float h) {
        p.setShader(null);
        p.setColor(colors[0]);
        if (colors.length > 1)
            p.setShader(new LinearGradient(0, -h / 2, 0, h / 2, colors[0], colors[1], Shader.TileMode.CLAMP));
    }

    static void background(Canvas c, int[] bg, float size) {
        Paint p = new Paint();
        if (bg == null) return;
        p.setColor(bg[0]);
        if (bg.length > 1)
            p.setShader(new LinearGradient(0, size, size, 0, bg[0], bg[1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, size, size, p);
    }

    /** scale = output pixels per page unit; blur radius and offset follow it. */
    static void layer(Canvas c, Layer l, float scale) {
        if (!l.visible) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF box = new RectF(-l.w / 2, -l.h / 2, l.w / 2, l.h / 2);
        Path path = l.image == null ? path(l.shape, l.w, l.h, l.radius) : null;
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
