package app.darknes.designlab;

import android.graphics.*;
import java.io.ByteArrayOutputStream;
import java.util.Locale;

/** A canvas as SVG: plain shapes, text and icons stay vector; anything with effects is embedded as a picture. */
final class Svg {
    static String color(int c) {
        String out = String.format(Locale.US, "fill=\"#%06X\"", c & 0xFFFFFF);
        return (c >>> 24) == 255 ? out : out + String.format(Locale.US, " fill-opacity=\"%.3f\"", (c >>> 24) / 255f);
    }

    private static String n(float v) { return String.format(Locale.US, "%.2f", v).replaceAll("\\.?0+$", ""); }

    static String of(Page page, int size, boolean clear) {
        float k = size / (float) Math.max(page.w, page.h);
        StringBuilder defs = new StringBuilder(), body = new StringBuilder();
        if (page.bg != null && !clear) {
            String paint = paint(defs, page.bg, 0, 0, page.w, page.h, "bg");
            if (paint == null) body.append("<rect width=\"").append(page.w).append("\" height=\"").append(page.h).append("\" ").append(color(page.bg[0])).append("/>");
            else body.append("<rect width=\"").append(page.w).append("\" height=\"").append(page.h).append("\" ").append(paint).append("/>");
        }
        int id = 0;
        for (Layer l : page.layers) {
            if (!l.visible) continue;
            id++;
            String blend = l.blend.equals("Normal") ? "" : " style=\"mix-blend-mode:" + l.blend.toLowerCase(Locale.US).replace('_', '-') + "\"";
            String element = vector(defs, l, id);
            if (element != null) body.append("<g opacity=\"").append(n(l.opacity / 100f)).append('"').append(blend).append('>').append(element).append("</g>");
            else picture(body, page, l, k, blend);
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\""
                + Math.round(page.w * k) + "\" height=\"" + Math.round(page.h * k) + "\" viewBox=\"0 0 " + page.w + ' ' + page.h + "\">"
                + (defs.length() > 0 ? "<defs>" + defs + "</defs>" : "") + body + "</svg>\n";
    }

    /** Null when the layer cannot be said in vectors without changing its look. */
    private static String vector(StringBuilder defs, Layer l, int id) {
        if (l.image != null || l.shadow || l.glow > 0 || l.inner > 0 || l.bevel > 0 || l.reflection || l.depth > 0) return null;
        boolean line = l.strokeWidth > 0;
        // a plain line in the middle, or outside an opaque shape
        if (line && (l.strokeStyle != 0 || l.strokePos == 1 || l.stroke.length > 1 || l.strokeAlpha < 100 || l.strokeBlur > 0 || l.strokeSharp)) return null;
        boolean clear = l.fill.length == 1 && (l.fill[0] >>> 24) == 0;
        if (line && l.strokePos == 0 && (clear || l.opacity < 100 || (l.fill[0] >>> 24) < 255)) return null;
        String fill = l.fill.length > 1 ? paint(defs, l.fill, -l.w / 2, -l.h / 2, l.w, l.h, "g" + id) : color(l.fill[0]);
        if (fill == null) return null;                              // a sweep gradient has no SVG form
        String place = "translate(" + n(l.cx) + ' ' + n(l.cy) + ") rotate(" + n(l.angle) + ')';
        String geometry;
        float scale = 1;
        if (l.shape.equals("icon")) {
            if (l.fill.length > 1) return null;
            scale = Math.max(.01f, (l.w + l.h) / 48);
            geometry = "transform=\"scale(" + n(l.w / 24) + ' ' + n(l.h / 24) + ") translate(-12 -12)\" d=\"" + l.outline + '"';
        } else geometry = "d=\"" + data(Render.outlineOf(l)) + '"';
        String stroke = line ? String.format(Locale.US, " stroke=\"#%06X\" stroke-linejoin=\"round\" stroke-width=\"%s\"",
                l.stroke[0] & 0xFFFFFF, n((l.strokePos == 0 ? 2 * l.strokeWidth : l.strokeWidth) / scale)) : "";
        if (l.shape.equals("vector")) geometry += " fill-rule=\"evenodd\"";
        String path = "<path " + geometry + ' ' + fill + stroke + (line && l.strokePos == 0 ? " paint-order=\"stroke\"" : "") + "/>";
        return "<g transform=\"" + place + "\">" + path + "</g>";
    }

    /** The outline as short straight pieces. */
    private static String data(Path path) {
        StringBuilder out = new StringBuilder();
        PathMeasure m = new PathMeasure(path, false);
        float[] at = new float[2];
        do {
            float length = m.getLength();
            if (length <= 0) continue;
            int count = Math.max(4, Math.min(4000, (int) (length / 1.5f)));
            for (int i = 0; i < count; i++) {
                m.getPosTan(length * i / count, at, null);
                out.append(i == 0 ? 'M' : 'L').append(n(at[0])).append(' ').append(n(at[1]));
            }
            out.append('Z');
        } while (m.nextContour());
        return out.toString();
    }

    private static String paint(StringBuilder defs, int[] c, float x, float y, float w, float h, String id) {
        if (c.length < 2) return color(c[0]);
        int kind = c.length > 2 ? c[2] : 1;
        float mx = x + w / 2, my = y + h / 2, far = Math.max(w, h);
        String stops = "<stop offset=\"0\" stop-color=\"" + String.format(Locale.US, "#%06X", c[0] & 0xFFFFFF)
                + "\"/><stop offset=\"1\" stop-color=\"" + String.format(Locale.US, "#%06X", c[1] & 0xFFFFFF) + "\"/>";
        if (kind == 6 || kind >= 10) return null;       // sweeps and many-colour gradients are drawn as pictures
        if (kind >= 3 && kind <= 5) {
            float cx = kind == 5 ? x : mx, cy = kind == 4 ? y : my, r = kind == 3 ? far * .7f : far;
            defs.append("<radialGradient id=\"").append(id).append("\" gradientUnits=\"userSpaceOnUse\" cx=\"").append(n(cx))
                    .append("\" cy=\"").append(n(cy)).append("\" r=\"").append(n(r)).append("\">").append(stops).append("</radialGradient>");
        } else {
            float x1 = kind == 0 || kind == 2 ? x : mx, y1 = kind == 0 ? my : y;
            float x2 = kind == 0 || kind == 2 ? x + w : mx, y2 = kind == 0 ? my : y + h;
            defs.append("<linearGradient id=\"").append(id).append("\" gradientUnits=\"userSpaceOnUse\" x1=\"").append(n(x1))
                    .append("\" y1=\"").append(n(y1)).append("\" x2=\"").append(n(x2)).append("\" y2=\"").append(n(y2)).append("\">")
                    .append(stops).append("</linearGradient>");
        }
        return "fill=\"url(#" + id + ")\"";
    }

    private static void picture(StringBuilder body, Page page, Layer l, float k, String blend) {
        Layer plain = l.copy();
        plain.blend = "Normal";
        Bitmap one = Bitmap.createBitmap(Math.round(page.w * k), Math.round(page.h * k), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(one);
        c.scale(k, k);
        Render.layer(c, plain, k);
        int w = one.getWidth(), h = one.getHeight(), left = w, top = h, right = 0, bottom = 0;
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            one.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++)
                if ((row[x] >>> 24) != 0) {
                    left = Math.min(left, x); right = Math.max(right, x + 1);
                    top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
                }
        }
        if (right <= left) return;
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        Bitmap.createBitmap(one, left, top, right - left, bottom - top).compress(Bitmap.CompressFormat.PNG, 100, png);
        body.append("<image x=\"").append(n(left / k)).append("\" y=\"").append(n(top / k)).append("\" width=\"")
                .append(n((right - left) / k)).append("\" height=\"").append(n((bottom - top) / k)).append('"').append(blend)
                .append(" xlink:href=\"data:image/png;base64,")
                .append(android.util.Base64.encodeToString(png.toByteArray(), android.util.Base64.NO_WRAP)).append("\"/>");
    }
}
