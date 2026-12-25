package app.darknes.designlab;

import android.graphics.*;

/** Thin shapes (frames, rings, honeycomb...): the line keeps its thickness however far the shape is stretched. */
final class LineShapes {
    static final String[] NAMES = {"ln_frame", "ln_double", "ln_ring", "ln_rings", "ln_honey", "ln_grid", "ln_hex", "ln_stripes"};
    private static final java.util.LinkedHashMap<String, Path> CACHE = new java.util.LinkedHashMap<>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Path> e) { return size() > 40; }
    };

    static boolean is(String kind) { return kind.startsWith("ln_"); }

    static boolean counted(String kind) {
        return kind.equals("ln_rings") || kind.equals("ln_honey") || kind.equals("ln_grid") || kind.equals("ln_stripes");
    }

    static Path path(String kind, float w, float h, int radius, float thick, int cells) {
        String key = kind + ' ' + w + ' ' + h + ' ' + radius + ' ' + thick + ' ' + cells;
        Path done = CACHE.get(key);
        if (done != null) return new Path(done);
        float t = Math.max(1, Math.min(thick, Math.min(w, h) / 3)), x = w / 2 - t / 2, y = h / 2 - t / 2;
        float corner = Math.min(x, y) * radius / 100f;
        Path line = new Path();
        switch (kind) {
            case "ln_frame": line.addRoundRect(-x, -y, x, y, corner, corner, Path.Direction.CW); break;
            case "ln_double": {
                float g = t * 2.2f;
                line.addRoundRect(-x, -y, x, y, corner, corner, Path.Direction.CW);
                if (x > g && y > g) line.addRoundRect(-x + g, -y + g, x - g, y - g, corner, corner, Path.Direction.CW);
                break;
            }
            case "ln_ring": line.addOval(-x, -y, x, y, Path.Direction.CW); break;
            case "ln_rings":
                for (int i = 0; i < cells; i++) {
                    float k = 1 - i / (float) cells;
                    line.addOval(-x * k, -y * k, x * k, y * k, Path.Direction.CW);
                }
                break;
            case "ln_hex": hexagon(line, 0, 0, x, y); break;
            case "ln_grid": {
                float step = 2 * x / cells;
                int rows = Math.max(1, Math.round(2 * y / step));
                for (int i = 0; i <= cells; i++) { line.moveTo(-x + i * step, -y); line.lineTo(-x + i * step, y); }
                for (int j = 0; j <= rows; j++) { line.moveTo(-x, -y + j * 2 * y / rows); line.lineTo(x, -y + j * 2 * y / rows); }
                break;
            }
            case "ln_stripes":
                for (int i = 0; i < cells; i++) {
                    float at = cells == 1 ? 0 : -y + i * 2 * y / (cells - 1);
                    line.moveTo(-x, at);
                    line.lineTo(x, at);
                }
                break;
            default: {                                  // honeycomb: whole cells only, centred
                float root = (float) Math.sqrt(3), r = 2 * x / (root * (cells + .5f)), across = root * r;
                int rows = Math.max(1, (int) ((2 * y - .5f * r) / (1.5f * r)));
                rows = Math.min(rows, 60);
                float wide = across * (cells + (rows > 1 ? .5f : 0)), tall = 1.5f * r * rows + .5f * r;
                for (int j = 0; j < rows; j++)
                    for (int i = 0; i < cells; i++)
                        hexagon(line, -wide / 2 + across * (i + .5f + .5f * (j % 2)), -tall / 2 + r + 1.5f * r * j, across / 2, r);
            }
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(t);
        p.setStrokeJoin(radius > 0 ? Paint.Join.ROUND : Paint.Join.MITER);
        p.setStrokeCap(Paint.Cap.SQUARE);
        Path out = new Path();
        p.getFillPath(line, out);
        out.op(new Path(), Path.Op.UNION);              // one clean outline where lines cross
        CACHE.put(key, out);
        return new Path(out);
    }

    /** Pointed top and bottom. */
    private static void hexagon(Path p, float cx, float cy, float x, float y) {
        p.moveTo(cx, cy - y);
        p.lineTo(cx + x, cy - y / 2);
        p.lineTo(cx + x, cy + y / 2);
        p.lineTo(cx, cy + y);
        p.lineTo(cx - x, cy + y / 2);
        p.lineTo(cx - x, cy - y / 2);
        p.close();
    }
}
