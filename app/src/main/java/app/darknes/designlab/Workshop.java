package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;
import java.util.Random;
import java.util.function.IntConsumer;

/** Full-screen workshops for one layer: a preview on a chequered ground, controls below, "Bitti" keeps
    the result as a picture in the layer's place (undo brings the letters back). */
final class Workshop {
    private final MainActivity a;
    private final Layer layer;
    private final Dialog d;
    final Bitmap base;          // the layer alone, upright, with room around it
    final float scale;          // bitmap pixels per page unit
    private Bitmap shown;
    View preview;
    final LinearLayout controls;
    private LinearLayout heading;
    private ScrollView lower;
    private boolean plain;                 // a quiet card behind the picture instead of chequers
    private final RectF at = new RectF();
    Touch touch;
    Over over;

    interface Touch { void on(int action, float x, float y); }
    interface Over { void draw(Canvas c, float k); }

    Workshop(MainActivity a, Layer l, String title) {
        this.a = a;
        this.layer = l;
        Layer flat = l.copy();
        flat.angle = 0;
        flat.visible = true;
        flat.cx = 0;
        flat.cy = 0;
        scale = Math.min(3, 760f / Math.max(1, Math.max(l.w, l.h)));
        int w = Math.max(64, Math.round(l.w * scale * 1.3f)), h = Math.max(64, Math.round(Math.max(l.h * 2.4f, l.w * .7f) * scale));
        base = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(base);
        c.translate(w / 2f, h / 2f);
        c.scale(scale, scale);
        Render.layer(c, flat, scale);
        shown = base;

        d = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout head = Ui.row(a);
        heading = head;
        head.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
        TextView t = Ui.text(a, title, 19);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.round(a, "close", 38, Ui.CHIP, v -> d.dismiss()));
        TextView done = Ui.text(a, "Bitti", 15);
        done.setPadding(Ui.dp(a, 22), Ui.dp(a, 10), Ui.dp(a, 22), Ui.dp(a, 10));
        done.setBackground(Ui.round(a, Ui.ACCENT, 22));
        done.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-2, -2);
        dp.leftMargin = Ui.dp(a, 10);
        head.addView(done, dp);
        root.addView(head);
        preview = new View(a) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint();
                int s = Ui.dp(a, 10);
                if (plain) {
                    p.setColor(Ui.BAR);
                    c.drawRect(0, 0, getWidth(), getHeight(), p);
                } else for (int y = 0; y * s < getHeight(); y++)
                    for (int x = 0; x * s < getWidth(); x++) {
                        p.setColor((x + y) % 2 == 0 ? 0xFFFFFFFF : 0xFFE4E4E4);
                        c.drawRect(x * s, y * s, x * s + s, y * s + s, p);
                    }
                float k = Math.min(getWidth() / (float) shown.getWidth(), getHeight() / (float) shown.getHeight());
                float ow = shown.getWidth() * k, oh = shown.getHeight() * k;
                at.set((getWidth() - ow) / 2, (getHeight() - oh) / 2, (getWidth() + ow) / 2, (getHeight() + oh) / 2);
                p.setFilterBitmap(true);
                p.setColor(0xFF000000);
                c.drawBitmap(shown, null, at, p);
                if (over != null) {
                    c.save();
                    c.translate(at.left, at.top);
                    over.draw(c, k);
                    c.restore();
                }
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                if (touch == null || at.width() <= 0) return false;
                float k = shown.getWidth() / at.width();
                touch.on(e.getActionMasked(), (e.getX() - at.left) * k, (e.getY() - at.top) * k);
                invalidate();
                return true;
            }
        };
        root.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));
        ScrollView sv = new ScrollView(a);
        lower = sv;
        controls = Ui.column(a);
        controls.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 14));
        sv.addView(controls);
        root.addView(sv, -1, (int) (a.getResources().getDisplayMetrics().heightPixels * .34f));
        d.setContentView(root);
        Press.watch(d.getWindow());
    }

    /** Dresses the screen with a picture beside its title, a plain ground and more room below. */
    void plainLook(String mark) {
        plain = true;
        android.widget.FrameLayout round = new android.widget.FrameLayout(a);
        round.setBackground(Ui.round(a, Ui.CHIP, 20));
        round.addView(PathUi.icon(a, mark), new android.widget.FrameLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24), Gravity.CENTER));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40));
        p.rightMargin = Ui.dp(a, 10);
        heading.addView(round, 0, p);
        lower.getLayoutParams().height = (int) (a.getResources().getDisplayMetrics().heightPixels * .42f);
    }

    void show() {
        Press.show(d);
        Window w = d.getWindow();
        w.setStatusBarColor(Ui.BG);
        w.setLayout(-1, -1);
    }

    void paint(Bitmap b) {
        shown = b;
        preview.invalidate();
    }

    /** Puts the picture, cut to what is drawn in it, where the layer was. */
    private void finish() {
        int w = shown.getWidth(), h = shown.getHeight();
        int[] px = pixels(shown);
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((px[y * w + x] >>> 24) > 8) {
                    x0 = Math.min(x0, x); x1 = Math.max(x1, x);
                    y0 = Math.min(y0, y); y1 = Math.max(y1, y);
                }
        if (x1 >= x0 && y1 >= y0) {
            Layer n = new Layer();
            n.image = Bitmap.createBitmap(shown, x0, y0, x1 - x0 + 1, y1 - y0 + 1);
            n.w = n.image.getWidth() / scale;
            n.h = n.image.getHeight() / scale;
            float ox = ((x0 + x1 + 1) / 2f - w / 2f) / scale, oy = ((y0 + y1 + 1) / 2f - h / 2f) / scale;
            double r = Math.toRadians(layer.angle);
            n.cx = layer.cx + (float) (ox * Math.cos(r) - oy * Math.sin(r));
            n.cy = layer.cy + (float) (ox * Math.sin(r) + oy * Math.cos(r));
            n.angle = layer.angle;
            a.swapLayer(layer, n);
        }
        d.dismiss();
    }

    // ---------- small controls ----------

    void chips(String[] names, int selected, IntConsumer pick) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(a);
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            all[i] = Ui.text(a, names[i], 13);
            all[i].setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
            all[i].setBackground(i == selected ? Ui.round(a, Ui.LIGHT, 14) : Ui.border(a, Ui.BG, 14));
            all[i].setOnClickListener(v -> {
                if (selected >= 0)
                    for (int j = 0; j < all.length; j++) all[j].setBackground(j == k ? Ui.round(a, Ui.LIGHT, 14) : Ui.border(a, Ui.BG, 14));
                pick.accept(k);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4));
            row.addView(all[i], p);
        }
        hs.addView(row);
        controls.addView(hs);
    }

    void slider(String label, int min, int max, int value, IntConsumer set) {
        controls.addView(Ui.slider(a, label, min, max, value, set::accept));
    }

    void note(String s) {
        TextView t = Ui.text(a, s, 12);
        t.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
        controls.addView(t);
    }

    void colours(String label, int now, IntConsumer set) {
        controls.addView(Ui.text(a, label, 13));
        controls.addView(Ui.colors(a, new int[]{now}, false, c -> set.accept(c[0])));
    }

    // ---------- pixels ----------

    static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    static Bitmap bitmap(int[] px, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    /** The colour between four pixels, weighted by how solid they are. */
    static int sample(int[] s, int w, int h, float x, float y) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0, al = 0, r = 0, g = 0, bl = 0;
        for (int i = 0; i < 4; i++) {
            int px = x0 + (i & 1), py = y0 + (i >> 1);
            if (px < 0 || py < 0 || px >= w || py >= h) continue;
            float k = ((i & 1) == 0 ? 1 - fx : fx) * ((i >> 1) == 0 ? 1 - fy : fy);
            int c = s[py * w + px];
            float ca = (c >>> 24) * k;
            al += ca;
            r += (c >> 16 & 255) * ca;
            g += (c >> 8 & 255) * ca;
            bl += (c & 255) * ca;
        }
        if (al < 1) return 0;
        return Math.min(255, (int) (al + .5f)) << 24 | (int) (r / al) << 16 | (int) (g / al) << 8 | (int) (bl / al);
    }

    static int inkOf(Bitmap b) {
        for (int c : pixels(b)) if ((c >>> 24) > 200) return c | 0xFF000000;
        return 0xFF222222;
    }

    static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s <= 24; s += 8) out |= (int) ((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t + .5f) << s;
        return out;
    }

    /** The base painted in one colour. */
    Bitmap tinted(int colour) {
        Bitmap b = Bitmap.createBitmap(base.getWidth(), base.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawBitmap(base, 0, 0, null);
        c.drawColor(colour, PorterDuff.Mode.SRC_IN);
        return b;
    }

    // ---------- Bükme fırçası ----------

    static void brush(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Bükme fırçası");
        int w = s.base.getWidth(), h = s.base.getHeight();
        int[] src = pixels(s.base), out = src.clone();
        float[][] field = {new float[w * h], new float[w * h]};
        ArrayList<float[][]> undo = new ArrayList<>();
        Bitmap view = s.base.copy(Bitmap.Config.ARGB_8888, true);
        int[] mode = {0}, size = {24}, power = {70};
        float[] last = {0, 0, -1};
        s.paint(view);
        s.over = (c, k) -> {
            if (last[2] < 0) return;
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Ui.dp(a, 1.5f));
            ring.setColor(Ui.GREEN);
            c.drawCircle(last[0] * k, last[1] * k, size[0] / 100f * w / 2 * k, ring);
        };
        s.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) { last[2] = -1; return; }
            if (action == MotionEvent.ACTION_DOWN) {
                undo.add(new float[][]{field[0].clone(), field[1].clone()});
                if (undo.size() > 8) undo.remove(0);
                last[0] = x; last[1] = y;
            }
            float mx = x - last[0], my = y - last[1], rad = Math.max(8, size[0] / 100f * w / 2), k = power[0] / 100f;
            last[0] = x; last[1] = y; last[2] = 1;
            int x0 = Math.max(0, (int) (x - rad)), x1 = Math.min(w - 1, (int) (x + rad)), y0 = Math.max(0, (int) (y - rad)), y1 = Math.min(h - 1, (int) (y + rad));
            if (x1 < x0 || y1 < y0) return;
            int bw = x1 - x0 + 1;
            float[] nx = new float[bw * (y1 - y0 + 1)], ny = new float[nx.length];
            for (int py = y0; py <= y1; py++)
                for (int px = x0; px <= x1; px++) {
                    float dx = px - x, dy = py - y, dist = (float) Math.hypot(dx, dy), f = 0;
                    if (dist < rad) f = (1 - dist * dist / (rad * rad)) * (1 - dist * dist / (rad * rad));
                    float ox = 0, oy = 0;
                    switch (mode[0]) {
                        case 0: ox = -mx * f * k; oy = -my * f * k; break;
                        case 1: case 2: {
                            double t = (mode[0] == 1 ? -1 : 1) * .12 * k * f;
                            ox = (float) (dx * Math.cos(t) - dy * Math.sin(t)) - dx;
                            oy = (float) (dx * Math.sin(t) + dy * Math.cos(t)) - dy;
                            break;
                        }
                        case 3: ox = dx * .07f * k * f; oy = dy * .07f * k * f; break;
                        case 4: ox = -dx * .07f * k * f; oy = -dy * .07f * k * f; break;
                        case 5: { float v = (float) Math.sin(Math.atan2(dy, dx) * 14) * .09f * k * f; ox = dx * v; oy = dy * v; break; }
                        default: ox = (float) Math.sin(py * .23 + px * .11) * 3 * k * f; oy = (float) Math.cos(px * .27 - py * .09) * 3 * k * f;
                    }
                    int i = (py - y0) * bw + px - x0;
                    float sx = Math.max(0, Math.min(w - 2, px + ox)), sy = Math.max(0, Math.min(h - 2, py + oy));
                    int j = (int) sy * w + (int) sx;
                    nx[i] = field[0][j] + ox;
                    ny[i] = field[1][j] + oy;
                }
            for (int py = y0; py <= y1; py++)
                for (int px = x0; px <= x1; px++) {
                    int i = (py - y0) * bw + px - x0, j = py * w + px;
                    field[0][j] = nx[i];
                    field[1][j] = ny[i];
                    out[j] = sample(src, w, h, px + nx[i], py + ny[i]);
                }
            view.setPixels(out, y0 * w + x0, w, x0, y0, bw, y1 - y0 + 1);
        };
        s.chips(new String[]{"Çarpıt", "Girdap", "Sola girdap", "Büzme", "Şişir", "Dikenler", "Buruşturma"}, 0, i -> mode[0] = i);
        s.note("Harfleri çekmek için üzerlerinden sürükle.");
        s.slider("Fırça boyutu %", 6, 100, size[0], v -> size[0] = v);
        s.slider("Güç %", 5, 100, power[0], v -> power[0] = v);
        s.chips(new String[]{"Geri al"}, -1, i -> {
            if (undo.isEmpty()) return;
            float[][] f = undo.remove(undo.size() - 1);
            field[0] = f[0];
            field[1] = f[1];
            for (int j = 0; j < w * h; j++) out[j] = sample(src, w, h, j % w + field[0][j], j / w + field[1][j]);
            view.setPixels(out, 0, w, 0, 0, w, h);
            s.preview.invalidate();
        });
        s.show();
    }

    // ---------- Kukla ----------

    static void puppet(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Kukla");
        int w = s.base.getWidth(), h = s.base.getHeight(), cols = 40, rows = 24;
        ArrayList<float[]> pins = new ArrayList<>();           // rest x, y, now x, y
        ArrayList<float[]> history = new ArrayList<>();
        float[] verts = new float[(cols + 1) * (rows + 1) * 2];
        Bitmap view = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Runnable bend = () -> {
            for (int j = 0; j <= rows; j++)
                for (int i = 0; i <= cols; i++) {
                    float x = w * i / (float) cols, y = h * j / (float) rows;
                    double sum = 0, dx = 0, dy = 0;
                    for (float[] p : pins) {
                        double d2 = (x - p[0]) * (x - p[0]) + (y - p[1]) * (y - p[1]) + 40;
                        double k = 1 / (d2 * d2);
                        sum += k;
                        dx += (p[2] - p[0]) * k;
                        dy += (p[3] - p[1]) * k;
                    }
                    int v = (j * (cols + 1) + i) * 2;
                    verts[v] = (float) (x + (sum > 0 ? dx / sum : 0));
                    verts[v + 1] = (float) (y + (sum > 0 ? dy / sum : 0));
                }
            view.eraseColor(0);
            new Canvas(view).drawBitmapMesh(s.base, cols, rows, verts, 0, null, 0, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            s.preview.invalidate();
        };
        bend.run();
        s.paint(view);
        boolean[] net = {true};
        float[][] held = {null};
        s.over = (c, k) -> {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (net[0]) {
                p.setColor(0x553A8FB0);
                p.setStrokeWidth(1);
                for (int j = 0; j <= rows; j += 2)
                    for (int i = 0; i < cols; i++) {
                        int v = (j * (cols + 1) + i) * 2;
                        c.drawLine(verts[v] * k, verts[v + 1] * k, verts[v + 2] * k, verts[v + 3] * k, p);
                    }
                for (int i = 0; i <= cols; i += 2)
                    for (int j = 0; j < rows; j++) {
                        int v = (j * (cols + 1) + i) * 2, n = v + (cols + 1) * 2;
                        c.drawLine(verts[v] * k, verts[v + 1] * k, verts[n] * k, verts[n + 1] * k, p);
                    }
            }
            p.setColor(Ui.GREEN);
            for (float[] pin : pins) c.drawCircle(pin[2] * k, pin[3] * k, Ui.dp(a, 7), p);
        };
        s.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                held[0] = null;
                for (float[] p : pins) if (Math.hypot(p[2] - x, p[3] - y) < w * .05f) held[0] = p;
                if (held[0] == null) {
                    held[0] = new float[]{x, y, x, y};
                    pins.add(held[0]);
                    history.add(held[0]);
                }
            } else if (action == MotionEvent.ACTION_MOVE && held[0] != null) {
                held[0][2] = x;
                held[0][3] = y;
                bend.run();
            }
        };
        s.note("Raptiye koymak için dokunun, sonra birini sürükleyin. Diğerleri yerinde kalır.");
        s.chips(new String[]{"Ağ", "Geri al", "Raptiyeyi kaldır"}, -1, i -> {
            if (i == 0) net[0] = !net[0];
            else if (!pins.isEmpty()) {
                if (i == 1) { float[] p = pins.get(pins.size() - 1); p[2] = p[0]; p[3] = p[1]; }
                pins.remove(held[0] != null && i == 2 && pins.contains(held[0]) ? pins.indexOf(held[0]) : pins.size() - 1);
                bend.run();
            }
            s.preview.invalidate();
        });
        s.show();
    }

    // ---------- Sıvı birleştirme ----------

    private static void box(int[] src, int[] dst, int w, int h, int r, boolean across) {
        int lines = across ? h : w, len = across ? w : h, step = across ? 1 : w;
        for (int n = 0; n < lines; n++) {
            int start = across ? n * w : n, sum = 0;
            for (int i = -r; i <= r; i++) sum += src[start + Math.max(0, Math.min(len - 1, i)) * step];
            for (int i = 0; i < len; i++) {
                dst[start + i * step] = sum / (2 * r + 1);
                sum += src[start + Math.min(len - 1, i + r + 1) * step] - src[start + Math.max(0, i - r) * step];
            }
        }
    }

    static void liquid(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Sıvı birleştirme");
        int w = s.base.getWidth(), h = s.base.getHeight();
        int[] src = pixels(s.base), alpha = new int[w * h];
        for (int i = 0; i < alpha.length; i++) alpha[i] = src[i] >>> 24;
        boolean[] outside = new boolean[w * h];                // clear pixels reached from the edge
        int[] queue = new int[w * h];
        int tail = 0;
        for (int x = 0; x < w; x++) for (int i : new int[]{x, (h - 1) * w + x}) if (alpha[i] < 128 && !outside[i]) { outside[i] = true; queue[tail++] = i; }
        for (int y = 0; y < h; y++) for (int i : new int[]{y * w, y * w + w - 1}) if (alpha[i] < 128 && !outside[i]) { outside[i] = true; queue[tail++] = i; }
        for (int head = 0; head < tail; head++) {
            int i = queue[head];
            for (int n : new int[]{i % w > 0 ? i - 1 : -1, i % w < w - 1 ? i + 1 : -1, i - w, i + w})
                if (n >= 0 && n < w * h && !outside[n] && alpha[n] < 128) { outside[n] = true; queue[tail++] = n; }
        }
        int[] flow = {35}, colour = {inkOf(s.base)};
        boolean[] holes = {true};
        Runnable run = () -> {
            int r = Math.max(1, flow[0] * w / 2400);
            int[] one = alpha.clone(), two = new int[w * h];
            for (int i = 0; i < 2; i++) { box(one, two, w, h, r, true); box(two, one, w, h, r, false); }
            int[] px = new int[w * h];
            for (int i = 0; i < px.length; i++) {
                int v = Math.max(0, Math.min(255, (one[i] - 80) * 8));
                if (holes[0] && !outside[i] && alpha[i] < 128) v = 0;
                px[i] = v << 24 | colour[0] & 0xFFFFFF;
            }
            s.paint(bitmap(px, w, h));
        };
        s.note("Akış arttıkça yakın parçalar birbirine köprü kurar.");
        s.slider("Akış %", 1, 100, flow[0], v -> { flow[0] = v; run.run(); });
        s.chips(new String[]{"Delikleri koru", "Delikleri doldur"}, 0, i -> { holes[0] = i == 0; run.run(); });
        s.colours("Renk", colour[0], c -> { colour[0] = c; run.run(); });
        run.run();
        s.show();
    }

    // ---------- Karıştırma ----------

    static void steps(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Karıştırma");
        Bitmap alpha = s.base.extractAlpha();
        int ink = inkOf(s.base);
        // steps, side %, up %, first %, last %, end width %, turn
        int[] v = {12, 45, 35, 100, 100, 100, 0};
        int[] from = {ink}, to = {0xFF40E0E0};
        boolean[] firstOnTop = {true};
        int[][] looks = {{12, 60, 0, 90, 10, 100, 0}, {40, 25, 20, 100, 100, 100, 0}, {6, 45, 45, 100, 100, 100, 0}, {40, 30, 45, 100, 100, 100, 0}, {30, 0, 0, 100, 40, 30, 180}};
        Runnable run = () -> {
            int w = s.base.getWidth(), h = s.base.getHeight();
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            int n = Math.max(2, v[0]);
            float dx = v[1] / 100f * w * .3f, dy = -v[2] / 100f * h * .3f;
            for (int k = 0; k < n; k++) {
                int i = firstOnTop[0] ? n - 1 - k : k;
                float t = i / (float) (n - 1), size = 1 + (v[5] / 100f - 1) * t;
                p.setColor(mix(from[0], to[0], t));
                p.setAlpha(Math.round(2.55f * (v[3] + (v[4] - v[3]) * t)));
                c.save();
                c.translate(dx * (t - .5f), dy * (t - .5f));
                c.scale(size, size, w / 2f, h / 2f);
                c.rotate(v[6] * t, w / 2f, h / 2f);
                c.drawBitmap(alpha, 0, 0, p);
                c.restore();
            }
            s.paint(b);
        };
        Runnable[] panel = new Runnable[1];
        int[] look = {2};
        panel[0] = () -> {
            s.controls.removeAllViews();
            s.chips(new String[]{"İz", "Sık", "Kâğıt yığını", "3D block", "Sarmal"}, look[0], i -> {
                look[0] = i;
                System.arraycopy(looks[i], 0, v, 0, v.length);
                panel[0].run();
                run.run();
            });
            s.slider("Adımlar", 2, 80, v[0], x -> { v[0] = x; run.run(); });
            s.colours("Kaynak rengi", from[0], x -> { from[0] = x; run.run(); });
            s.colours("Hedef rengi", to[0], x -> { to[0] = x; run.run(); });
            s.chips(new String[]{"İlki üstte", "Sonu üstte"}, firstOnTop[0] ? 0 : 1, i -> { firstOnTop[0] = i == 0; run.run(); });
            s.slider("Baştaki güç %", 0, 100, v[3], x -> { v[3] = x; run.run(); });
            s.slider("Sondaki güç %", 0, 100, v[4], x -> { v[4] = x; run.run(); });
            s.slider("Yana %", -100, 100, v[1], x -> { v[1] = x; run.run(); });
            s.slider("Yukarı / aşağı %", -100, 100, v[2], x -> { v[2] = x; run.run(); });
            s.slider("Sondaki genişlik %", 10, 200, v[5], x -> { v[5] = x; run.run(); });
        };
        panel[0].run();
        run.run();
        s.show();
    }

    // ---------- Kes ve katla ----------

    static void cutFold(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Kes ve katla");
        int[] v = {85, 50, 45, 40, 35};                          // length, curl, lift, side view, wall
        int[] colour = {0xFFC4C4CC, 0xFF33333D, 0x66000000};     // hole, edge, shadow
        int w = s.base.getWidth(), h = s.base.getHeight();
        int[] px = pixels(s.base);
        int bottom = 0;
        for (int i = 0; i < px.length; i++) if ((px[i] >>> 24) > 128) bottom = Math.max(bottom, i / w);
        final int feet = bottom;
        Runnable run = () -> {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            float len = v[0] / 100f, side = (v[3] - 50) / 100f;
            Matrix down = new Matrix();                          // the cut lies on the ground, hinged at the feet
            down.setValues(new float[]{1, side, -side * feet, 0, -len, (1 + len) * feet, 0, 0, 1});
            c.save();
            c.concat(down);
            c.drawBitmap(s.tinted(colour[0]), 0, 0, p);
            c.restore();
            c.save();
            c.concat(down);
            c.translate(0, -v[1] / 8f);
            c.drawBitmap(s.tinted(colour[2]), 0, 0, p);
            c.restore();
            float lift = v[2] / 100f * h * .08f;
            Bitmap edge = s.tinted(colour[1]);
            for (int i = Math.round(v[4] / 100f * 24); i > 0; i--) c.drawBitmap(edge, i * .5f, i * .5f - lift, p);
            c.drawBitmap(s.base, 0, -lift, p);
            s.paint(b);
        };
        s.note("En iyisi düz büyük harfler: ayaklarından tutunurlar.");
        s.slider("Uzunluk %", 10, 120, v[0], x -> { v[0] = x; run.run(); });
        s.slider("Kıvrım %", 0, 100, v[1], x -> { v[1] = x; run.run(); });
        s.slider("Dışarı çıkar %", 0, 100, v[2], x -> { v[2] = x; run.run(); });
        s.slider("Yandan görünüş %", 0, 100, v[3], x -> { v[3] = x; run.run(); });
        s.slider("Duvar kalınlığı %", 0, 100, v[4], x -> { v[4] = x; run.run(); });
        s.colours("Delik", colour[0], x -> { colour[0] = x; run.run(); });
        s.colours("Kenar", colour[1], x -> { colour[1] = x; run.run(); });
        run.run();
        s.show();
    }

    // ---------- Maket ----------

    static void mockup(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Maket");
        String[] names = {"Yok", "Baskı", "Altın folyo", "Gümüş varak", "Rose gold", "Bakır", "Kabartma", "Gömme kabartma", "Lokal lak"};
        int[][] metal = {null, {0xFF111114, 0xFF26262B}, {0xFF8A6A1F, 0xFFF7E39A}, {0xFF8E9296, 0xFFF4F6F8}, {0xFF9A5B55, 0xFFF6CFC4}, {0xFF7C3F1D, 0xFFE9A578},
                {0xFFEDEAE3, 0xFFF4F1EA}, {0xFFE4E1DA, 0xFFEDEAE3}, {0xFF2A2A2E, 0xFF55555C}};
        int[] pick = {2}, tilt = {0}, v = {50, 60, 35};          // depth, shine, paper
        int w = s.base.getWidth(), h = s.base.getHeight();
        Runnable run = () -> {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            boolean light = pick[0] >= 5;
            c.drawColor(light ? 0xFFEFECE5 : 0xFF2A292E);
            Random r = new Random(7);
            Paint grain = new Paint();
            for (int i = 0; i < w * h / 90; i++) {
                grain.setColor(r.nextBoolean() ? 0xFFFFFF : 0x000000);
                grain.setAlpha(v[2] / 3);
                c.drawPoint(r.nextInt(w), r.nextInt(h), grain);
            }
            c.save();
            Camera cam = new Camera();
            if (tilt[0] == 1) cam.rotateY(-28);
            else if (tilt[0] == 2) cam.rotateY(28);
            else if (tilt[0] == 3) cam.rotateX(35);
            cam.setLocation(0, 0, -24);
            Matrix m = new Matrix();
            cam.getMatrix(m);
            m.preTranslate(-w / 2f, -h / 2f);
            m.postTranslate(w / 2f, h / 2f);
            c.concat(m);
            if (metal[pick[0]] == null) c.drawBitmap(s.base, 0, 0, null);
            else {
                float deep = v[0] / 12f * (pick[0] == 7 ? -1 : 1);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                c.drawBitmap(s.tinted(0x99000000), deep, deep, p);
                c.drawBitmap(s.tinted(mix(0x00FFFFFF, 0xFFFFFFFF, v[1] / 100f)), -deep * .5f, -deep * .5f, p);
                Bitmap face = s.base.copy(Bitmap.Config.ARGB_8888, true);
                Paint gold = new Paint();
                int lo = metal[pick[0]][0], hi = metal[pick[0]][1];
                gold.setShader(new LinearGradient(0, h * .35f, w * .35f, h * .65f, new int[]{lo, hi, lo, hi, lo}, null, Shader.TileMode.MIRROR));
                gold.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
                new Canvas(face).drawRect(0, 0, w, h, gold);
                c.drawBitmap(face, 0, 0, p);
            }
            c.restore();
            s.paint(b);
        };
        s.chips(names, pick[0], i -> { pick[0] = i; run.run(); });
        s.chips(new String[]{"Düz", "Sola dön", "Sağa dön", "Geriye yatık"}, 0, i -> { tilt[0] = i; run.run(); });
        s.slider("Derinlik", 0, 100, v[0], x -> { v[0] = x; run.run(); });
        s.slider("Parlaklık", 0, 100, v[1], x -> { v[1] = x; run.run(); });
        s.slider("Kâğıt dokusu", 0, 100, v[2], x -> { v[2] = x; run.run(); });
        run.run();
        s.show();
    }

    // ---------- 3D Tüy ----------

    static void fur(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "3D Tüy");
        String[] kinds = {"Kürk", "Kadife", "Saten", "Plastik", "Cam", "Metal", "Parıltı"};
        String[][] names = {{"Ayıcık", "Pelüş", "Kar", "Çimen", "Tiftik"}, {"Kadife", "Kırmızı kadife", "Kraliyet"}, {"Şampanya", "Gece", "Gül"},
                {"Plastik", "Oyuncak", "Şeker", "Jöle"}, {"Buz", "Yeşil cam", "Duman"}, {"Altın", "Gümüş", "Bakır"}, {"Pembe parıltı", "Camgöbeği", "Ateş"}};
        int[][] colours = {{0xFFB86F38, 0xFFC4587C, 0xFFD9DDE0, 0xFF3F8F2E, 0xFFD9833A}, {0xFF8A5A3A, 0xFF8E1028, 0xFF3A1C8C}, {0xFFD8C29A, 0xFF26305E, 0xFFD77C93},
                {0xFFD6203C, 0xFF1565C0, 0xFFE57BA5, 0xFF27A75B}, {0xFF9AD7F0, 0xFF5CC9A0, 0xFF8C8C96}, {0xFFCE9E2E, 0xFFB9BFC6, 0xFFB0673A}, {0xFFE0408F, 0xFF18B7C4, 0xFFF07A18}};
        int[] kind = {0}, v = {14, 70, 30}, colour = {colours[0][0]};      // length, density, thickness
        int w = s.base.getWidth(), h = s.base.getHeight();
        int[] px = pixels(s.base);
        ArrayList<Integer> inside = new ArrayList<>();
        for (int i = 0; i < px.length; i++) if ((px[i] >>> 24) > 160) inside.add(i);
        Runnable run = () -> {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            if (inside.isEmpty()) { s.paint(b); return; }
            int col = colour[0], dark = mix(col, 0xFF000000, .45f), light = mix(col, 0xFFFFFFFF, .55f);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            Random r = new Random(11);
            if (kind[0] <= 1 || kind[0] == 6) {
                c.drawBitmap(s.tinted(dark), 0, 0, p);
                float len = kind[0] == 1 ? Math.max(2, v[0] * .25f) : kind[0] == 6 ? 0 : v[0];
                int count = (int) (inside.size() * (v[1] / 100f) / (kind[0] == 1 ? 6 : kind[0] == 6 ? 14 : 10));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(.8f + v[2] / 25f);
                for (int n = 0; n < Math.min(count, 26000); n++) {
                    int at = inside.get(r.nextInt(inside.size()));
                    float x = at % w, y = at / w, tone = r.nextFloat();
                    p.setColor(tone < .5f ? mix(dark, col, tone * 2) : mix(col, light, (tone - .5f) * 2));
                    if (kind[0] == 6) {
                        c.drawCircle(x, y, 1 + r.nextFloat() * (1 + v[2] / 18f), p);
                        continue;
                    }
                    double turn = Math.PI / 2 + (r.nextFloat() - .5f) * 3.4;
                    float reach = len * (.4f + r.nextFloat() * .8f);
                    c.drawLine(x, y, x + (float) Math.cos(turn) * reach, y + (float) Math.sin(turn) * reach, p);
                }
            } else {
                int glass = kind[0] == 4 ? 0x99FFFFFF : 0xFFFFFFFF;
                c.drawBitmap(s.tinted(dark & glass), 3, 4, p);
                Bitmap face = s.tinted(col);
                Paint shade = new Paint();
                int[] bands = kind[0] == 5 ? new int[]{light, dark, light, col, dark} : kind[0] == 2 ? new int[]{col, light, col, dark, col} : new int[]{light, col, col, dark};
                if (kind[0] == 4) for (int i = 0; i < bands.length; i++) bands[i] &= glass;
                shade.setShader(new LinearGradient(0, h * .35f, kind[0] == 2 ? w * .2f : 0, h * .66f, bands, null, Shader.TileMode.MIRROR));
                shade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
                new Canvas(face).drawRect(0, 0, w, h, shade);
                c.drawBitmap(face, 0, 0, p);
                Bitmap gloss = s.tinted(0x99FFFFFF);                  // a lit upper edge
                Paint cut = new Paint();
                cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
                new Canvas(gloss).drawBitmap(s.base, 2.5f, 3.5f, cut);
                c.drawBitmap(gloss, 0, 0, p);
            }
            s.paint(b);
        };
        Runnable[] panel = new Runnable[1];
        int[] shade = {0};
        panel[0] = () -> {
            s.controls.removeAllViews();
            s.chips(kinds, kind[0], i -> { kind[0] = i; shade[0] = 0; colour[0] = colours[i][0]; panel[0].run(); run.run(); });
            s.chips(names[kind[0]], shade[0], i -> { shade[0] = i; colour[0] = colours[kind[0]][i]; run.run(); });
            s.slider("Tüy uzunluğu", 2, 50, v[0], x -> { v[0] = x; run.run(); });
            s.slider("Yoğunluk", 5, 100, v[1], x -> { v[1] = x; run.run(); });
            s.slider("Tüy kalınlığı", 0, 100, v[2], x -> { v[2] = x; run.run(); });
            s.colours("Renk", colour[0], x -> { colour[0] = x; run.run(); });
        };
        panel[0].run();
        run.run();
        s.show();
    }

    // ---------- Bulanıklık ----------

    static void blur(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Bulanıklık");
        int w = s.base.getWidth(), h = s.base.getHeight();
        int[] kind = {0}, amount = {25};
        Runnable run = () -> {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            float k = amount[0] / 100f;
            if (kind[0] == 3) {                              // pixels
                int n = Math.max(1, Math.round(1 + k * w / 30f));
                Bitmap small = Bitmap.createScaledBitmap(s.base, Math.max(1, w / n), Math.max(1, h / n), true);
                c.drawBitmap(small, null, new Rect(0, 0, w, h), new Paint());
            } else if (kind[0] == 4) {                       // glow behind sharp letters
                Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
                soft.setMaskFilter(new BlurMaskFilter(1 + k * 40, BlurMaskFilter.Blur.NORMAL));
                int[] off = new int[2];
                Bitmap halo = s.base.extractAlpha(soft, off);
                soft = new Paint(Paint.ANTI_ALIAS_FLAG);
                soft.setColor(inkOf(s.base));
                for (int i = 0; i < 2; i++) c.drawBitmap(halo, off[0], off[1], soft);
                c.drawBitmap(s.base, 0, 0, p);
            } else {
                int n = 24;                                  // many faint copies, moved, grown or turned
                for (int i = 0; i < n; i++) {
                    float t = i / (n - 1f) - .5f;
                    p.setAlpha(Math.round(255f / (i + 1)));
                    c.save();
                    if (kind[0] == 0) c.translate(t * k * w * .2f, 0);
                    else if (kind[0] == 1) c.scale(1 + t * k * .5f, 1 + t * k * .5f, w / 2f, h / 2f);
                    else c.rotate(t * k * 40, w / 2f, h / 2f);
                    c.drawBitmap(s.base, 0, 0, p);
                    c.restore();
                }
            }
            s.paint(b);
        };
        s.chips(new String[]{"Hareket", "Yakınlaş", "Dön", "Pikselleştir", "Parıltı"}, 0, i -> { kind[0] = i; run.run(); });
        s.slider("Miktar", 0, 100, amount[0], v -> { amount[0] = v; run.run(); });
        run.run();
        s.show();
    }

    // ---------- Kes ve doldur (Şekil oluşturucu) ----------

    static void builder(MainActivity a, Layer l) {
        Workshop s = new Workshop(a, l, "Şekil oluşturucu");
        Bitmap work = s.base.copy(Bitmap.Config.ARGB_8888, true);
        Canvas c = new Canvas(work);
        int w = work.getWidth(), h = work.getHeight();
        ArrayList<Bitmap> undo = new ArrayList<>();
        int[] mode = {0}, colour = {0xFF116682}, ink = {inkOf(s.base)};
        float[] last = {0, 0};
        s.paint(work);
        Runnable keep = () -> {
            undo.add(work.copy(Bitmap.Config.ARGB_8888, true));
            if (undo.size() > 10) undo.remove(0);
        };
        s.touch = (action, x, y) -> {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            if (action == MotionEvent.ACTION_DOWN) {
                keep.run();
                last[0] = x; last[1] = y;
                if (mode[0] == 1 || mode[0] == 2) {                  // the piece under the finger
                    int ix = (int) x, iy = (int) y;
                    if (ix < 0 || iy < 0 || ix >= w || iy >= h) return;
                    int[] px = pixels(work);
                    int start = iy * w + ix;
                    if ((px[start] >>> 24) < 40) return;
                    boolean[] seen = new boolean[w * h];
                    int[] queue = new int[w * h];
                    int tail = 0;
                    queue[tail++] = start;
                    seen[start] = true;
                    for (int head = 0; head < tail; head++) {
                        int i = queue[head];
                        for (int n : new int[]{i % w > 0 ? i - 1 : -1, i % w < w - 1 ? i + 1 : -1, i - w, i + w})
                            if (n >= 0 && n < w * h && !seen[n] && (px[n] >>> 24) > 0) { seen[n] = true; queue[tail++] = n; }
                    }
                    for (int k = 0; k < tail; k++) {
                        int i = queue[k];
                        px[i] = mode[0] == 1 ? 0 : px[i] & 0xFF000000 | colour[0] & 0xFFFFFF;
                    }
                    work.setPixels(px, 0, w, 0, 0, w, h);
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (mode[0] == 0) {                                  // bridges pieces together
                    p.setColor(ink[0]);
                    p.setStrokeWidth(w * .018f);
                    c.drawLine(last[0], last[1], x, y, p);
                } else if (mode[0] == 3) {
                    p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                    p.setStrokeWidth(Math.max(3, w * .006f));
                    c.drawLine(last[0], last[1], x, y, p);
                }
                last[0] = x; last[1] = y;
            }
        };
        s.chips(new String[]{"Birleştir", "Kaldır", "Dolgu", "Bıçak"}, 0, i -> mode[0] = i);
        s.note("Birleştir: parçaların arasından sürükle. Kaldır ve Dolgu: parçaya dokun. Bıçak: kesmek için çiz.");
        s.colours("Dolgu rengi", colour[0], x -> colour[0] = x);
        s.chips(new String[]{"Geri al"}, -1, i -> {
            if (undo.isEmpty()) return;
            work.eraseColor(0);
            c.drawBitmap(undo.remove(undo.size() - 1), 0, 0, null);
            s.preview.invalidate();
        });
        s.show();
    }
}
