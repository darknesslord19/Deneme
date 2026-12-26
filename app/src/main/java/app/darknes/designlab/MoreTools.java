package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.MotionEvent;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.ArrayList;

/** Brushes, selections and generators. */
final class MoreTools {

    /** One screen for every brush: the mode decides what a stroke does. */
    static void brush(MainActivity a, Layer l, String icon, String title, String[] modes) {
        brush(a, l, icon, title, modes, false);
    }

    /** With hidden set, the picture starts fully covered and is painted back. */
    static void brush(MainActivity a, Layer l, String icon, String title, String[] modes, boolean hidden) {
        Screen s = new Screen(a, icon, title);
        Bitmap work = Fx.fitInside(l.image, 1400).copy(Bitmap.Config.ARGB_8888, true);
        work.setHasAlpha(true);
        Bitmap original = work.copy(Bitmap.Config.ARGB_8888, false);
        Bitmap soft = Fx.blur(original, 40);
        if (hidden) work.eraseColor(0);
        int[] size = {50}, mode = {0};
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.brush = () -> Math.max(3, size[0] * work.getWidth() / 900f) * v.scale();
        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
                if (action == MotionEvent.ACTION_CANCEL) return;
                if (action == MotionEvent.ACTION_DOWN) { x0 = x; y0 = y; }
                float r = Math.max(3, size[0] * work.getWidth() / 900f);
                float length = (float) Math.hypot(x - x0, y - y0);
                for (float t = 0; t <= length; t += Math.max(1, r / 3)) {
                    float k = length == 0 ? 0 : t / length;
                    stamp(modes[mode[0]], work, original, soft, x0 + (x - x0) * k, y0 + (y - y0) * k, r, x - x0, y - y0);
                    if (length == 0) break;
                }
                x0 = x;
                y0 = y;
            }
        };
        s.work.addView(v);
        if (modes.length > 1) s.chips(modes, i -> mode[0] = i);
        s.slider("Brush size", 5, 200, size[0], p -> { size[0] = p; v.invalidate(); });
        s.into.addView(v.liftSlider());
        s.done = () -> a.replaceKeepingSize(l, work);
        s.show();
    }

    private static void stamp(String mode, Bitmap work, Bitmap original, Bitmap soft, float cx, float cy, float r, float mx, float my) {
        int x0 = Math.max(0, (int) (cx - r)), y0 = Math.max(0, (int) (cy - r));
        int w = Math.min(work.getWidth(), (int) (cx + r) + 1) - x0, h = Math.min(work.getHeight(), (int) (cy + r) + 1) - y0;
        if (w <= 0 || h <= 0) return;
        int[] px = new int[w * h];
        work.getPixels(px, 0, w, x0, y0, w, h);
        int[] out = px.clone();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float dx = x0 + x - cx, dy = y0 + y - cy, d = (float) Math.hypot(dx, dy) / r;
                if (d > 1) continue;
                float k = 1 - d * d;
                int i = y * w + x, gx = x0 + x, gy = y0 + y;
                switch (mode) {
                    case "Erase": out[i] = 0; break;
                    case "Restore": out[i] = original.getPixel(gx, gy); break;
                    case "Lighten": out[i] = Fx.mix(px[i], 255, k * .12f); break;
                    case "Darken": out[i] = Fx.mix(px[i], 0, k * .12f); break;
                    case "Blur": out[i] = soft.getPixel(gx, gy); break;
                    case "Pixelate": {
                        int step = Math.max(4, (int) (r / 4));
                        out[i] = original.getPixel(Math.min(original.getWidth() - 1, gx / step * step),
                                Math.min(original.getHeight() - 1, gy / step * step));
                        break;
                    }
                    case "Heal": {      // average of the ring around the brush
                        float len = Math.max(1, (float) Math.hypot(dx, dy));
                        int ax = (int) (cx + dx / len * r * 1.25f), ay = (int) (cy + dy / len * r * 1.25f);
                        int bx = (int) (cx - dx / len * r * 1.25f), by = (int) (cy - dy / len * r * 1.25f);
                        int p = work.getPixel(clampTo(ax, work.getWidth()), clampTo(ay, work.getHeight()));
                        int q = work.getPixel(clampTo(bx, work.getWidth()), clampTo(by, work.getHeight()));
                        float wa = d / 2 + .5f;
                        out[i] = Color.argb(Color.alpha(px[i]), (int) (Color.red(p) * wa + Color.red(q) * (1 - wa)),
                                (int) (Color.green(p) * wa + Color.green(q) * (1 - wa)),
                                (int) (Color.blue(p) * wa + Color.blue(q) * (1 - wa)));
                        break;
                    }
                    case "Push": {
                        int sx = clampTo((int) (gx - mx * k * .8f), work.getWidth());
                        int sy = clampTo((int) (gy - my * k * .8f), work.getHeight());
                        out[i] = work.getPixel(sx, sy);
                        break;
                    }
                    case "Bloat": case "Pinch": {
                        float f = 1 + (mode.equals("Bloat") ? -.12f : .12f) * k;
                        out[i] = work.getPixel(clampTo((int) (cx + dx * f), work.getWidth()), clampTo((int) (cy + dy * f), work.getHeight()));
                        break;
                    }
                }
            }
        work.setPixels(out, 0, w, x0, y0, w, h);
    }

    private static int clampTo(int v, int n) { return v < 0 ? 0 : v >= n ? n - 1 : v; }

    /** Tap a colour: remove it, keep only it, or recolour it. */
    static void colorTool(MainActivity a, Layer l, String icon, String title, String kind) {
        Screen s = new Screen(a, icon, title);
        Bitmap src = Fx.fitInside(l.image, 1400);
        int w = src.getWidth(), h = src.getHeight();
        BoardView v = new BoardView(a, src);
        int[] at = {-1, -1}, tolerance = {70}, choice = {0};
        int[] colors = {0xFFE60000, 0xFF2255DD, 0xFF2E7D32, 0xFFF49343, 0xFF8E12A8, 0xFF000000, 0xFFFFFFFF};
        Runnable apply = () -> {
            if (at[0] < 0) return;
            int[] px = Fx.pixels(src);
            boolean[] in = Fx.region(px, w, h, at[0], at[1], tolerance[0], kind.equals("select"));
            for (int i = 0; i < px.length; i++) {
                if (kind.equals("select")) {
                    if (in[i] == (choice[0] == 1)) continue;   // 0 removes the selection, 1 keeps it
                    px[i] = 0;
                } else if (!in[i]) continue;
                else if (kind.equals("erase")) px[i] = 0;
                else {
                    float[] hsv = new float[3], to = new float[3];
                    Color.colorToHSV(px[i], hsv);
                    Color.colorToHSV(colors[choice[0]], to);
                    float value = choice[0] == 6 ? 1 : choice[0] == 5 ? hsv[2] * .3f : hsv[2];
                    px[i] = Color.HSVToColor(px[i] >>> 24, new float[]{to[0], choice[0] >= 5 ? 0 : Math.max(hsv[1], .4f), value});
                }
            }
            v.bitmap = Fx.of(px, w, h);
            v.invalidate();
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN && x >= 0 && y >= 0 && x < w && y < h) {
                at[0] = (int) x;
                at[1] = (int) y;
                apply.run();
            }
        };
        s.work.addView(v);
        s.controls.addView(s.text("Tap a colour in the picture.", 13));
        if (kind.equals("select")) s.chips(new String[]{"Remove selection", "Keep selection"}, i -> { choice[0] = i; apply.run(); });
        if (kind.equals("replace"))
            s.chips(new String[]{"Red", "Blue", "Green", "Orange", "Purple", "Black", "White"}, i -> { choice[0] = i; apply.run(); });
        s.slider("Tolerance", 5, 300, tolerance[0], p -> { tolerance[0] = p; apply.run(); });
        s.done = () -> a.replaceKeepingSize(l, v.bitmap);
        s.show();
    }

    /** One slider with a live preview. */
    static void adjust(MainActivity a, Layer l, String icon, String title, String label, int min, int max, int start,
                       java.util.function.BiFunction<Bitmap, Integer, Bitmap> op) {
        Screen s = new Screen(a, icon, title);
        Bitmap src = Fx.fitInside(l.image, 1400);
        BoardView v = new BoardView(a, op.apply(src, start));
        s.work.addView(v);
        s.slider(label, min, max, start, p -> { v.bitmap = op.apply(src, p); v.invalidate(); });
        s.done = () -> a.replaceKeepingSize(l, v.bitmap);
        s.show();
    }

    static void watermark(MainActivity a, Layer l) {
        EditText input = new EditText(a);
        input.setText("DesignLab");
        new Ask(a).setTitle("Filigran").setView(Ui.form(input))
                .setPositiveButton("Ekle", (d, i) -> {
                    Bitmap out = l.image.copy(Bitmap.Config.ARGB_8888, true);
                    Canvas c = new Canvas(out);
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(0x66FFFFFF);
                    p.setShadowLayer(2, 1, 1, 0x66000000);
                    float size = Math.max(14, out.getWidth() / 18f);
                    p.setTextSize(size);
                    String t = input.getText().toString();
                    float step = p.measureText(t) + size * 2, reach = out.getWidth() + out.getHeight();
                    c.rotate(-30, out.getWidth() / 2f, out.getHeight() / 2f);
                    for (float y = -reach / 2; y < reach; y += size * 4)
                        for (float x = -reach / 2; x < reach; x += Math.max(20, step)) c.drawText(t, x, y, p);
                    a.replaceImage(l, out);
                })
                .setNegativeButton("İptal", null).show();
    }

    /** Tap points; Done turns the smooth closed curve through them into a layer. */
    /** Pen: points joined by a smooth curve, drawn with a line whose width can change along the way. */
    static void bezier(MainActivity a) {
        Screen s = new Screen(a, "bezier", "Kalem");
        int cw = a.current().w, ch = a.current().h;
        Bitmap under = a.canvasPicture(Math.max(cw, ch));
        Bitmap board = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        ArrayList<float[]> pts = new ArrayList<>();
        int[] held = {-1};
        int[] color = {0xFF000000};
        int[] o = {36, 1, 0, 0};                 // width, profile, closed, filled
        String[] profiles = {"Düz", "İki ucu sivri", "Başı sivri", "Sonu sivri", "Dalgalı", "Ortası ince"};
        Runnable draw = () -> {
            board.eraseColor(0);
            Canvas c = new Canvas(board);
            Paint under2 = new Paint();
            under2.setAlpha(110);
            c.drawBitmap(under, 0, 0, under2);
            stroke(c, pts, o, color[0]);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (float[] q : pts) {
                p.setColor(Color.WHITE);
                c.drawCircle(q[0], q[1], 17, p);
                p.setColor(Ui.GREEN);
                c.drawCircle(q[0], q[1], 11, p);
            }
        };
        BoardView v = new BoardView(a, board);
        v.margin = .96f;
        v.zoomable = true;
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                held[0] = -1;
                for (int i = 0; i < pts.size(); i++)
                    if (Math.hypot(x - pts.get(i)[0], y - pts.get(i)[1]) < 44) held[0] = i;
                if (held[0] < 0) { pts.add(new float[]{x, y}); held[0] = pts.size() - 1; }
            } else if (action == MotionEvent.ACTION_MOVE && held[0] >= 0) {
                pts.get(held[0])[0] = x;
                pts.get(held[0])[1] = y;
            }
            draw.run();
        };
        s.work.addView(v);
        s.controls.addView(s.text("Nokta eklemek için dokun, taşımak için sürükle.", 12));
        s.chips(new String[]{"Son noktayı sil", "Temizle", "Açık / kapalı", "İçini doldur"}, i -> {
            if (i == 0 && !pts.isEmpty()) pts.remove(pts.size() - 1);
            if (i == 1) pts.clear();
            if (i == 2) o[2] ^= 1;
            if (i == 3) { o[3] ^= 1; if (o[3] == 1) o[2] = 1; }
            draw.run();
            v.invalidate();
        });
        s.chips(profiles, i -> { o[1] = i; draw.run(); v.invalidate(); a.toast(profiles[i]); });
        s.slider("Kalınlık", 2, 120, o[0], p -> { o[0] = p; draw.run(); v.invalidate(); });
        s.controls.addView(Ui.colors(a, color, false, c -> { color[0] = c[0]; draw.run(); v.invalidate(); }));
        s.done = () -> {
            if (pts.size() < 2) return;
            Bitmap all = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
            stroke(new Canvas(all), pts, o, color[0]);
            int[] px = Fx.pixels(all);
            Rect r = new Rect(cw, ch, 0, 0);
            for (int y = 0; y < ch; y++)
                for (int x = 0; x < cw; x++)
                    if ((px[y * cw + x] >>> 24) > 0) {
                        r.left = Math.min(r.left, x); r.top = Math.min(r.top, y);
                        r.right = Math.max(r.right, x + 1); r.bottom = Math.max(r.bottom, y + 1);
                    }
            if (r.right <= r.left) return;
            Layer l = new Layer();
            l.image = Bitmap.createBitmap(all, r.left, r.top, r.width(), r.height());
            l.w = r.width();
            l.h = r.height();
            l.cx = r.exactCenterX();
            l.cy = r.exactCenterY();
            a.addLayers(java.util.Collections.singletonList(l));
        };
        draw.run();
        s.show();
    }

    /** o = width, profile, closed, filled. */
    private static void stroke(Canvas c, ArrayList<float[]> pts, int[] o, int color) {
        int n = pts.size();
        if (n < 2) return;
        boolean closed = o[2] == 1 && n > 2;
        Path path = curve(pts, closed);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        if (o[3] == 1 && closed) c.drawPath(path, p);
        PathMeasure m = new PathMeasure(path, false);
        float length = m.getLength();
        if (length <= 0) return;
        float[] at = new float[2];
        for (float d = 0; d <= length; ) {
            float t = d / length, k;
            switch (o[1]) {
                case 1: k = (float) Math.pow(Math.max(0, Math.sin(Math.PI * t)), .7); break;
                case 2: k = (float) Math.pow(t, .7); break;
                case 3: k = (float) Math.pow(1 - t, .7); break;
                case 4: k = .6f + .4f * (float) Math.sin(t * Math.PI * 8); break;
                case 5: k = .25f + .75f * Math.abs(2 * t - 1); break;
                default: k = 1;
            }
            float r = Math.max(.8f, o[0] * k / 2);
            m.getPosTan(d, at, null);
            c.drawCircle(at[0], at[1], r, p);
            d += Math.max(.6f, r * .15f);
        }
    }

    private static Path curve(ArrayList<float[]> p, boolean closed) {
        Path path = new Path();
        int n = p.size();
        path.moveTo(p.get(0)[0], p.get(0)[1]);
        for (int i = 0; i < (closed ? n : n - 1); i++) {
            float[] a = p.get(closed ? (i + n - 1) % n : Math.max(0, i - 1)), b = p.get(i),
                    c = p.get((i + 1) % n), d = p.get(closed ? (i + 2) % n : Math.min(n - 1, i + 2));
            path.cubicTo(b[0] + (c[0] - a[0]) / 6, b[1] + (c[1] - a[1]) / 6,
                    c[0] - (d[0] - b[0]) / 6, c[1] - (d[1] - b[1]) / 6, c[0], c[1]);
        }
        if (closed) path.close();
        return path;
    }

    static void table(MainActivity a) {
        LinearLayout v = new LinearLayout(a);
        v.setOrientation(LinearLayout.VERTICAL);
        EditText cells = new EditText(a);
        cells.setHint(T.t("One row per line, cells separated by ;"));
        cells.setText("Ürün;Fiyat\nKahve;40\nÇay;25");
        v.addView(cells);
        new Ask(a).setTitle("Tablo").setView(Ui.form(v))
                .setPositiveButton("Ekle", (d, i) -> {
                    String[] rows = cells.getText().toString().split("\n");
                    int cols = 1;
                    for (String r : rows) cols = Math.max(cols, r.split(";", -1).length);
                    int cw = 260, ch = 80;
                    Bitmap b = Bitmap.createBitmap(Math.min(2000, cols * cw), Math.min(2000, rows.length * ch), Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(b);
                    c.drawColor(Color.WHITE);
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setTextSize(36);
                    for (int y = 0; y < rows.length; y++) {
                        String[] r = rows[y].split(";", -1);
                        p.setStyle(Paint.Style.FILL);
                        if (y == 0) { p.setColor(MainActivity.LIGHT); c.drawRect(0, 0, b.getWidth(), ch, p); }
                        p.setColor(MainActivity.INK);
                        for (int x = 0; x < r.length; x++) c.drawText(r[x], x * cw + 16, y * ch + 52, p);
                    }
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(3);
                    p.setColor(MainActivity.GREEN);
                    for (int x = 0; x <= cols; x++) c.drawLine(x * cw, 0, x * cw, b.getHeight(), p);
                    for (int y = 0; y <= rows.length; y++) c.drawLine(0, y * ch, b.getWidth(), y * ch, p);
                    a.addImage(b, 800);
                })
                .setNegativeButton("İptal", null).show();
    }
}
