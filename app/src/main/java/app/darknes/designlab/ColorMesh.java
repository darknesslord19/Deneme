package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.Random;

/** Renk geçişi ağı: colours on a net of points; dragging a point bends the blend. */
final class ColorMesh {
    private static final String[] PRESET_NAMES = {"Gökkuşağı", "Nane", "Pembe", "Çimen", "Gün batımı", "Pastel", "Gümüş", "Bakır"};
    private static final int[][] PRESETS = {
            {0xFFE4008C, 0xFF8A2BE2, 0xFF2F6BFF, 0xFFFF8A00, 0xFFFF2D55}, {0xFF1B2A6B, 0xFFD8FFF0, 0xFF4EF0C4, 0xFF348BD8, 0xFF101C46},
            {0xFFF86CA7, 0xFFFFD6C9, 0xFFF9A8C4, 0xFFFDE4EC, 0xFFEE5A8B}, {0xFF15432D, 0xFFF6FAC2, 0xFFB6EC85, 0xFF2F9656, 0xFF1D6042},
            {0xFF2B0A52, 0xFFF9D56E, 0xFFF3703A, 0xFFA8216B, 0xFF550F66}, {0xFFCFE8FF, 0xFFFFF3C4, 0xFFFFC2E2, 0xFFBBAEFF, 0xFFCBFBE3},
            {0xFF2F333A, 0xFFF5F7FA, 0xFF9AA2AE, 0xFF5B616B, 0xFFD6DBE2}, {0xFF5A2415, 0xFFFFE0C8, 0xFFD98556, 0xFF8E4228, 0xFFF6B98E}};
    private static final class Dot {
        float x, y;
        int colour;
        Dot(float x, float y, int colour) { this.x = x; this.y = y; this.colour = colour; }
    }

    private final Workshop s;
    private final int w, h;
    private final RectF box = new RectF();
    private final ArrayList<ArrayList<Dot>> net = new ArrayList<>();     // rows of points, shares of the box
    private int preset = 4, chosenRow = 0, chosenCol = 0;
    private boolean adding, showNet = true, follow = true;
    private Dot held;

    static void open(MainActivity a, Layer l) { new ColorMesh(a, l); }

    private ColorMesh(MainActivity a, Layer l) {
        s = new Workshop(a, l, "Renk geçişi ağı");
        w = s.base.getWidth();
        h = s.base.getHeight();
        int[] px = Workshop.pixels(s.base);
        int x0 = w, y0 = h, x1 = 0, y1 = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((px[y * w + x] >>> 24) > 110) {
                    x0 = Math.min(x0, x); x1 = Math.max(x1, x + 1);
                    y0 = Math.min(y0, y); y1 = Math.max(y1, y + 1);
                }
        if (x1 <= x0) { x0 = y0 = 0; x1 = w; y1 = h; }
        box.set(x0, y0, x1, y1);
        reset();
        s.touch = this::touch;
        s.over = this::overlay;
        panel();
        run();
        s.show();
    }

    private void reset() {
        net.clear();
        int[] c = PRESETS[preset];
        for (int j = 0; j < 4; j++) {
            ArrayList<Dot> row = new ArrayList<>();
            for (int i = 0; i < 4; i++) row.add(new Dot(i / 3f, j / 3f, c[(i + j * 2) % c.length]));
            net.add(row);
        }
        chosenRow = chosenCol = 0;
    }

    private void panel() {
        s.controls.removeAllViews();
        s.chips(new String[]{"Noktaları taşı", "Nokta ekle"}, adding ? 1 : 0, i -> { adding = i == 1; panel(); });
        s.note(adding ? "Yeni noktanın yerine dokun: çizgiler oradan geçer." : "Renkleri bükmek için bir noktayı sürükle. Renk vermek için birine dokun.");
        s.colours("Nokta rengi", net.get(chosenRow).get(chosenCol).colour, v -> { net.get(chosenRow).get(chosenCol).colour = v; run(); });
        s.note("Hazır renkler");
        s.chips(PRESET_NAMES, preset, i -> { preset = i; recolour(PRESETS[i], null); panel(); run(); });
        s.chips(new String[]{"Karıştır", "Sütunu kaldır", "Satırı kaldır", "Sıfırla"}, -1, i -> {
            if (i == 0) recolour(PRESETS[preset], new Random());
            else if (i == 1 && net.get(0).size() > 2) {
                for (ArrayList<Dot> row : net) row.remove(Math.min(chosenCol, row.size() - 1));
                chosenCol = 0;
            } else if (i == 2 && net.size() > 2) {
                net.remove(chosenRow);
                chosenRow = 0;
            } else if (i == 3) reset();
            panel();
            run();
        });
        s.chips(new String[]{"Ağı göster", "Ağı gizle"}, showNet ? 0 : 1, i -> { showNet = i == 0; s.preview.invalidate(); });
        s.chips(new String[]{"Şekli izle", "Tüm kutu"}, follow ? 0 : 1, i -> { follow = i == 0; run(); });
    }

    private void recolour(int[] c, Random r) {
        for (int j = 0; j < net.size(); j++)
            for (int i = 0; i < net.get(j).size(); i++)
                net.get(j).get(i).colour = c[r == null ? (i + j * 2) % c.length : r.nextInt(c.length)];
    }

    private float sx(Dot d) { return box.left + d.x * box.width(); }
    private float sy(Dot d) { return box.top + d.y * box.height(); }

    private void touch(int action, float x, float y) {
        float u = (x - box.left) / box.width(), v = (y - box.top) / box.height();
        if (action == MotionEvent.ACTION_DOWN) {
            held = null;
            if (adding) {
                if (u > 0 && u < 1 && v > 0 && v < 1) insert(u, v);
                return;
            }
            float best = Math.max(box.width(), box.height()) * .1f;
            for (int j = 0; j < net.size(); j++)
                for (int i = 0; i < net.get(j).size(); i++) {
                    Dot d = net.get(j).get(i);
                    float far = (float) Math.hypot(sx(d) - x, sy(d) - y);
                    if (far < best) { best = far; held = d; chosenRow = j; chosenCol = i; }
                }
        } else if (action == MotionEvent.ACTION_MOVE && held != null) {
            held.x = Math.max(-.1f, Math.min(1.1f, u));
            held.y = Math.max(-.1f, Math.min(1.1f, v));
            run();
        } else if (action == MotionEvent.ACTION_UP && held != null) {
            held = null;
            panel();                                             // the colour row follows the chosen point
        }
    }

    /** A new row and a new column through the tapped spot, coloured as the blend already is there. */
    private void insert(float u, float v) {
        if (net.size() >= 9 || net.get(0).size() >= 9) return;
        int col = 1, row = 1;
        while (col < net.get(0).size() - 1 && net.get(0).get(col).x < u) col++;
        while (row < net.size() - 1 && net.get(row).get(0).y < v) row++;
        for (ArrayList<Dot> line : net) {
            Dot a = line.get(col - 1), b = line.get(col);
            float t = b.x == a.x ? .5f : Math.max(0, Math.min(1, (u - a.x) / (b.x - a.x)));
            line.add(col, new Dot(u, a.y + (b.y - a.y) * t, Workshop.mix(a.colour, b.colour, t)));
        }
        ArrayList<Dot> fresh = new ArrayList<>();
        for (int i = 0; i < net.get(0).size(); i++) {
            Dot a = net.get(row - 1).get(i), b = net.get(row).get(i);
            float t = b.y == a.y ? .5f : Math.max(0, Math.min(1, (v - a.y) / (b.y - a.y)));
            fresh.add(new Dot(a.x + (b.x - a.x) * t, v, Workshop.mix(a.colour, b.colour, t)));
        }
        net.add(row, fresh);
        chosenRow = row;
        chosenCol = col;
        adding = false;
        panel();
        run();
    }

    private void run() {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        int rows = net.size(), cols = net.get(0).size(), fine = 12;
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        // the points at rest go underneath, so a point pulled inwards leaves no hole
        for (int pass = 0; pass < 2; pass++)
            for (int j = 0; j < rows - 1; j++)
                for (int i = 0; i < cols - 1; i++) {
                    Dot a = net.get(j).get(i), b = net.get(j).get(i + 1), d = net.get(j + 1).get(i), e = net.get(j + 1).get(i + 1);
                    int[] px = new int[(fine + 1) * (fine + 1)];
                    float[] verts = new float[(fine + 1) * (fine + 1) * 2];
                    for (int y = 0; y <= fine; y++)
                        for (int x = 0; x <= fine; x++) {
                            float u = x / (float) fine, v = y / (float) fine;
                            float su = u * u * (3 - 2 * u), sv = v * v * (3 - 2 * v);
                            int k = y * (fine + 1) + x;
                            px[k] = Workshop.mix(Workshop.mix(a.colour, b.colour, su), Workshop.mix(d.colour, e.colour, su), sv);
                            float qx, qy;
                            if (pass == 0) {
                                qx = (i + u) / (cols - 1);
                                qy = (j + v) / (rows - 1);
                            } else {
                                qx = (a.x * (1 - u) + b.x * u) * (1 - v) + (d.x * (1 - u) + e.x * u) * v;
                                qy = (a.y * (1 - u) + b.y * u) * (1 - v) + (d.y * (1 - u) + e.y * u) * v;
                            }
                            verts[k * 2] = box.left + qx * box.width();
                            verts[k * 2 + 1] = box.top + qy * box.height();
                        }
                    Bitmap patch = Bitmap.createBitmap(px, fine + 1, fine + 1, Bitmap.Config.ARGB_8888);
                    c.drawBitmapMesh(patch, fine, fine, verts, 0, null, 0, p);
                }
        if (follow) {
            Paint keep = new Paint();
            keep.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            c.drawBitmap(s.base, 0, 0, keep);
        }
        s.paint(out);
    }

    private void overlay(Canvas c, float k) {
        if (!showNet) return;
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f);
        line.setColor(0xCCFFFFFF);
        for (int j = 0; j < net.size(); j++)
            for (int i = 0; i < net.get(j).size(); i++) {
                Dot d = net.get(j).get(i);
                if (i + 1 < net.get(j).size()) c.drawLine(sx(d) * k, sy(d) * k, sx(net.get(j).get(i + 1)) * k, sy(net.get(j).get(i + 1)) * k, line);
                if (j + 1 < net.size()) c.drawLine(sx(d) * k, sy(d) * k, sx(net.get(j + 1).get(i)) * k, sy(net.get(j + 1).get(i)) * k, line);
            }
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int j = 0; j < net.size(); j++)
            for (int i = 0; i < net.get(j).size(); i++) {
                Dot d = net.get(j).get(i);
                float r = j == chosenRow && i == chosenCol ? 17 : 12;
                dot.setColor(0xFFFFFFFF);
                c.drawCircle(sx(d) * k, sy(d) * k, r, dot);
                dot.setColor(d.colour);
                c.drawCircle(sx(d) * k, sy(d) * k, r - 3.5f, dot);
            }
    }
}
