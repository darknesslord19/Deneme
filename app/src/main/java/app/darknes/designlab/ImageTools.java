package app.darknes.designlab;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import android.os.Looper;
import android.os.Handler;
import android.view.View;
import android.graphics.drawable.GradientDrawable;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import java.util.ArrayList;

/** Full-screen tools that work on one picture. */
final class ImageTools {

    static void crop(MainActivity a, Layer l) {
        Screen s = new Screen(a, "crop", "Crop");
        Bitmap b = l.image;
        RectF r = new RectF(0, 0, b.getWidth(), b.getHeight());
        BoardView v = new BoardView(a, b);
        int[] corner = {-1};
        float[] last = new float[2], ratio = {0};
        v.overlay = (c, m) -> {
            RectF q = new RectF(r);
            m.mapRect(q);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s.dp(2));
            p.setColor(MainActivity.GREEN);
            c.drawRect(q, p);
            p.setStrokeWidth(1);
            for (int i = 1; i < 3; i++) {
                c.drawLine(q.left + q.width() * i / 3, q.top, q.left + q.width() * i / 3, q.bottom, p);
                c.drawLine(q.left, q.top + q.height() * i / 3, q.right, q.top + q.height() * i / 3, p);
            }
            p.setStyle(Paint.Style.FILL);
            for (float x : new float[]{q.left, q.right})
                for (float y : new float[]{q.top, q.bottom}) c.drawCircle(x, y, s.dp(7), p);
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                float reach = b.getWidth() * .15f;
                corner[0] = -1;
                for (int i = 0; i < 4; i++)
                    if (Math.hypot(x - ((i & 1) == 0 ? r.left : r.right), y - (i < 2 ? r.top : r.bottom)) < reach) corner[0] = i;
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (corner[0] < 0) {
                    r.offset(Math.max(-r.left, Math.min(x - last[0], b.getWidth() - r.right)),
                            Math.max(-r.top, Math.min(y - last[1], b.getHeight() - r.bottom)));
                } else {
                    boolean west = (corner[0] & 1) == 0, north = corner[0] < 2;
                    float ox = west ? r.right : r.left, oy = north ? r.bottom : r.top;
                    float w = Math.max(16, west ? ox - Math.max(0, x) : Math.min(b.getWidth(), x) - ox);
                    float h = Math.max(16, north ? oy - Math.max(0, y) : Math.min(b.getHeight(), y) - oy);
                    if (ratio[0] > 0) {
                        if (w / h > ratio[0]) w = h * ratio[0];
                        else h = w / ratio[0];
                    }
                    r.set(west ? ox - w : ox, north ? oy - h : oy, west ? ox : ox + w, north ? oy : oy + h);
                }
            }
            last[0] = x;
            last[1] = y;
        };
        s.work.addView(v);
        float[] ratios = {0, 1, 16f / 9, 4f / 3, 3f / 2, 9f / 16, 3f / 4};
        s.chips(new String[]{"Free", "1:1", "16:9", "4:3", "3:2", "9:16", "3:4"}, i -> {
            ratio[0] = ratios[i];
            float w = b.getWidth(), h = b.getHeight();
            if (ratios[i] > 0) {
                if (w / h > ratios[i]) w = h * ratios[i];
                else h = w / ratios[i];
            }
            r.set((b.getWidth() - w) / 2, (b.getHeight() - h) / 2, (b.getWidth() + w) / 2, (b.getHeight() + h) / 2);
            v.invalidate();
        });
        s.done = () -> {
            int x = Math.max(0, (int) r.left), y = Math.max(0, (int) r.top);
            a.replaceImage(l, Bitmap.createBitmap(b, x, y,
                    Math.max(1, Math.min((int) r.width(), b.getWidth() - x)),
                    Math.max(1, Math.min((int) r.height(), b.getHeight() - y))));
        };
        s.show();
    }

    // ---------- warp ----------

    private static final int GRID = 24;

    static void warp(MainActivity a, Layer l) {
        Screen s = new Screen(a, "warp", "Warp");
        Bitmap b = l.image;
        int bw = b.getWidth(), bh = b.getHeight();
        int[] mode = {0}, held = {-1};           // 0 distort, 1 mesh 3x3, 2 mesh 4x4, 3 puppet
        int[] keep = {50};
        boolean[] lines = {true};
        ArrayList<float[]> points = new ArrayList<>(); // {sourceX, sourceY, x, y}
        float[] mesh = new float[(GRID + 1) * (GRID + 1) * 2];
        Runnable build = () -> {
            int n = mode[0] == 0 ? 1 : mode[0] == 1 ? 2 : 3;
            Matrix m = new Matrix();
            if (mode[0] == 0) {
                float[] src = new float[8], dst = new float[8];
                for (int i = 0; i < 4; i++) {
                    float[] p = points.get(i);
                    src[i * 2] = p[0]; src[i * 2 + 1] = p[1]; dst[i * 2] = p[2]; dst[i * 2 + 1] = p[3];
                }
                m.setPolyToPoly(src, 0, dst, 0, 4);
            }
            float[] out = new float[2];
            for (int j = 0, k = 0; j <= GRID; j++)
                for (int i = 0; i <= GRID; i++, k += 2) {
                    out[0] = bw * i / (float) GRID;
                    out[1] = bh * j / (float) GRID;
                    if (mode[0] == 0) m.mapPoints(out);
                    else if (mode[0] == 3) puppet(points, out, keep[0] / 100f);
                    else spline(points, n, i / (float) GRID, j / (float) GRID, out);
                    mesh[k] = out[0];
                    mesh[k + 1] = out[1];
                }
        };
        BoardView v = new BoardView(a, b) {
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(MainActivity.GREEN);
                float[] on = mesh.clone();
                toScreen.mapPoints(on);
                if (lines[0]) {
                    p.setAlpha(110);
                    for (int j = 0; j <= GRID; j++)
                        for (int i = 0; i <= GRID; i++) {
                            int k = (j * (GRID + 1) + i) * 2;
                            if (i < GRID) c.drawLine(on[k], on[k + 1], on[k + 2], on[k + 3], p);
                            if (j < GRID) c.drawLine(on[k], on[k + 1], on[k + (GRID + 1) * 2], on[k + (GRID + 1) * 2 + 1], p);
                        }
                }
                for (float[] q : points) {
                    float[] at = {q[2], q[3]};
                    toScreen.mapPoints(at);
                    p.setColor(MainActivity.GREEN);
                    c.drawCircle(at[0], at[1], s.dp(10), p);
                    p.setColor(Color.WHITE);
                    c.drawCircle(at[0], at[1], s.dp(7), p);
                }
            }
        };
        // The warped picture replaces the flat one, so it is drawn by the overlay.
        v.bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        v.margin = .7f;
        v.overlay = (c, m) -> {
            c.save();
            c.concat(m);
            c.drawBitmapMesh(b, GRID, GRID, mesh, 0, null, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
            c.restore();
        };
        Runnable reset = () -> {
            points.clear();
            int n = mode[0] == 0 ? 1 : mode[0] == 1 ? 2 : mode[0] == 2 ? 3 : 0;
            for (int j = 0; n > 0 && j <= n; j++)
                for (int i = 0; i <= n; i++) {
                    float x = bw * i / (float) n, y = bh * j / (float) n;
                    points.add(new float[]{x, y, x, y});
                }
            build.run();
            v.invalidate();
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                held[0] = -1;
                float best = Math.max(bw, bh) * .09f;
                for (int i = 0; i < points.size(); i++) {
                    float dist = (float) Math.hypot(x - points.get(i)[2], y - points.get(i)[3]);
                    if (dist < best) { best = dist; held[0] = i; }
                }
                if (held[0] < 0 && mode[0] == 3) {
                    points.add(new float[]{x, y, x, y});
                    held[0] = points.size() - 1;
                    build.run();
                }
            } else if (action == MotionEvent.ACTION_MOVE && held[0] >= 0) {
                points.get(held[0])[2] = x;
                points.get(held[0])[3] = y;
                build.run();
            }
        };
        s.work.addView(v);
        s.chips(new String[]{"Distort", "Mesh 3x3", "Mesh 4x4", "Puppet"}, i -> { mode[0] = i; reset.run(); });
        s.chips(new String[]{"Grid", "Remove pin", "Reset"}, i -> {
            if (i == 0) lines[0] = !lines[0];
            else if (i == 1 && mode[0] == 3 && !points.isEmpty()) { points.remove(points.size() - 1); build.run(); }
            else if (i == 2) reset.run();
            v.invalidate();
        });
        s.slider("Keep shape", 0, 100, keep[0], p -> { keep[0] = p; build.run(); v.invalidate(); });
        s.controls.addView(s.text("Puppet: tap to put pins, then drag one. The other pins hold their place.", 12));
        s.done = () -> {
            RectF box = new RectF(mesh[0], mesh[1], mesh[0], mesh[1]);
            for (int i = 0; i < mesh.length; i += 2) box.union(mesh[i], mesh[i + 1]);
            float k = Math.min(1, 2048 / Math.max(box.width(), box.height()));
            Bitmap out = Bitmap.createBitmap(Math.max(1, (int) (box.width() * k)), Math.max(1, (int) (box.height() * k)),
                    Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.scale(k, k);
            c.translate(-box.left, -box.top);
            c.drawBitmapMesh(b, GRID, GRID, mesh, 0, null, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
            float unit = l.w / bw;
            a.replaceImage(l, out);
            l.w = box.width() * unit;
            l.h = box.height() * unit;
        };
        reset.run();
        s.show();
    }

    /** Catmull-Rom surface through an (n+1) x (n+1) grid of control points. */
    private static void spline(ArrayList<float[]> pts, int n, float u, float v, float[] out) {
        float x = u * n, y = v * n;
        int i = Math.min(n - 1, (int) x), j = Math.min(n - 1, (int) y);
        float[] wu = weights(x - i), wv = weights(y - j);
        float sx = 0, sy = 0;
        for (int b = -1; b <= 2; b++)
            for (int a = -1; a <= 2; a++) {
                float w = wu[a + 1] * wv[b + 1];
                sx += w * control(pts, n, i + a, j + b, 2);
                sy += w * control(pts, n, i + a, j + b, 3);
            }
        out[0] = sx;
        out[1] = sy;
    }

    private static float control(ArrayList<float[]> p, int n, int i, int j, int axis) {
        if (i < 0) return 2 * control(p, n, 0, j, axis) - control(p, n, 1, j, axis);
        if (i > n) return 2 * control(p, n, n, j, axis) - control(p, n, n - 1, j, axis);
        if (j < 0) return 2 * control(p, n, i, 0, axis) - control(p, n, i, 1, axis);
        if (j > n) return 2 * control(p, n, i, n, axis) - control(p, n, i, n - 1, axis);
        return p.get(j * (n + 1) + i)[axis];
    }

    private static float[] weights(float t) {
        float t2 = t * t, t3 = t2 * t;
        return new float[]{(-t3 + 2 * t2 - t) / 2, (3 * t3 - 5 * t2 + 2) / 2, (-3 * t3 + 4 * t2 + t) / 2, (t3 - t2) / 2};
    }

    /** Moving least squares: a blend of the similarity and the rigid solutions. */
    private static void puppet(ArrayList<float[]> pins, float[] v, float keep) {
        int n = pins.size();
        if (n == 0) return;
        double[] w = new double[n];
        double sum = 0, px = 0, py = 0, qx = 0, qy = 0;
        for (int i = 0; i < n; i++) {
            float[] p = pins.get(i);
            double d = (p[0] - v[0]) * (p[0] - v[0]) + (p[1] - v[1]) * (p[1] - v[1]);
            if (d < 1e-3) { v[0] = p[2]; v[1] = p[3]; return; }
            w[i] = 1 / d;
            sum += w[i]; px += w[i] * p[0]; py += w[i] * p[1]; qx += w[i] * p[2]; qy += w[i] * p[3];
        }
        px /= sum; py /= sum; qx /= sum; qy /= sum;
        double a = 0, b = 0, mu = 0;
        for (int i = 0; i < n; i++) {
            float[] p = pins.get(i);
            double x = p[0] - px, y = p[1] - py, X = p[2] - qx, Y = p[3] - qy;
            a += w[i] * (x * X + y * Y);
            b += w[i] * (x * Y - y * X);
            mu += w[i] * (x * x + y * y);
        }
        double x = v[0] - px, y = v[1] - py, len = Math.hypot(a, b);
        if (mu < 1e-9 || len < 1e-9) { v[0] = (float) (x + qx); v[1] = (float) (y + qy); return; }
        double k = (1 - keep) / mu + keep / len;
        v[0] = (float) (k * (a * x - b * y) + qx);
        v[1] = (float) (k * (b * x + a * y) + qy);
    }

    // ---------- 3D ----------

    static void object3d(MainActivity a, Layer l) {
        Screen s = new Screen(a, "cube", "3D Object");
        Bitmap source = Fx.fitInside(l.image, 720);
        Solid solid = new Solid(Fx.pixels(source), source.getWidth(), source.getHeight());
        int[] o = Solid.defaults();
        BoardView v = new BoardView(a, picture3d(solid, o, .5f));
        v.margin = .96f;

        // drawing happens off the UI thread: rough while the finger moves, sharp once it rests
        ExecutorService worker = Executors.newSingleThreadExecutor();
        AtomicInteger asked = new AtomicInteger();
        Handler ui = new Handler(Looper.getMainLooper());
        Runnable sharp = () -> {
            int turn = asked.get();
            int[] now = o.clone();
            worker.execute(() -> {
                if (turn != asked.get()) return;
                Bitmap made = picture3d(solid, now, 1.3f);
                ui.post(() -> { if (turn == asked.get()) { v.bitmap = made; v.invalidate(); } });
            });
        };
        boolean[] busy = {false}, stale = {false};
        Runnable[] rough = new Runnable[1];
        rough[0] = () -> {
            if (busy[0]) { stale[0] = true; return; }
            busy[0] = true;
            int[] now = o.clone();
            worker.execute(() -> {
                Bitmap made = picture3d(solid, now, .5f);
                ui.post(() -> {
                    busy[0] = false;
                    v.bitmap = made;
                    v.invalidate();
                    if (stale[0]) { stale[0] = false; rough[0].run(); }
                });
            });
        };
        Runnable update = () -> {
            asked.incrementAndGet();
            rough[0].run();
            ui.removeCallbacks(sharp);
            ui.postDelayed(sharp, 250);
        };
        s.dialog.setOnDismissListener(x -> { ui.removeCallbacks(sharp); asked.incrementAndGet(); worker.shutdown(); });

        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
                // in screen pixels, so that the turning speed does not depend on the preview's size
                float sx = x * v.scale(), sy = y * v.scale();
                if (action == MotionEvent.ACTION_MOVE) {
                    o[Solid.YAW] = Math.max(-180, Math.min(180, o[Solid.YAW] + Math.round((sx - x0) / 4)));
                    o[Solid.PITCH] = Math.max(-90, Math.min(90, o[Solid.PITCH] - Math.round((sy - y0) / 4)));
                    update.run();
                }
                x0 = sx;
                y0 = sy;
            }
        };
        s.work.addView(v);

        LinearLayout tabs = s.column(), page = s.column();
        s.controls.addView(tabs);
        s.controls.addView(page);
        String[] names = {"Döndür", "Biçim", "Işık", "Malzeme"};
        String[] materials = {"Kendi rengi", "Altın", "Krom", "Parlak plastik", "Kil"};
        String[] profiles = {"Yuvarlak", "Pahlı", "Düz blok"};
        int[] tab = {0};
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            tabs.removeAllViews();
            page.removeAllViews();
            s.into = tabs;
            s.chips(ticked(names, tab[0]), i -> { tab[0] = i; fill[0].run(); });
            s.into = page;
            if (tab[0] == 0) {
                String[] views = {"Ön", "3/4 sol", "3/4 sağ", "Sol", "Sağ", "Üstten"};
                int[][] angles = {{0, 0}, {-35, -10}, {35, -10}, {-75, 0}, {75, 0}, {0, -50}};
                s.chips(views, i -> { o[Solid.YAW] = angles[i][0]; o[Solid.PITCH] = angles[i][1]; o[Solid.ROLL] = 0; update.run(); fill[0].run(); });
                slider3d(s, "Horizontal", -180, 180, o, Solid.YAW, update);
                slider3d(s, "Vertical", -90, 90, o, Solid.PITCH, update);
                slider3d(s, "Roll", -180, 180, o, Solid.ROLL, update);
                slider3d(s, "Perspektif", 0, 100, o, Solid.LENS, update);
            } else if (tab[0] == 1) {
                s.chips(ticked(profiles, o[Solid.PROFILE]), i -> { o[Solid.PROFILE] = i; update.run(); fill[0].run(); });
                slider3d(s, "Thickness", 0, 100, o, Solid.THICK, update);
                if (o[Solid.PROFILE] != 2) slider3d(s, "Roundness", 0, 100, o, Solid.ROUND, update);
                s.chips(ticked(new String[]{"Back: mirrored", "Back: plain"}, o[Solid.BACK]), i -> { o[Solid.BACK] = i; update.run(); fill[0].run(); });
            } else if (tab[0] == 2) {
                slider3d(s, "Işık yönü", -90, 90, o, Solid.LIGHT, update);
                slider3d(s, "Shading", 0, 100, o, Solid.SHADE, update);
                slider3d(s, "Parlaklık yansıması", 0, 100, o, Solid.GLOSS, update);
                s.chips(ticked(new String[]{"Gölgesiz", "Yer gölgesi"}, o[Solid.SHADOW]), i -> { o[Solid.SHADOW] = i; update.run(); fill[0].run(); });
            } else {
                s.chips(ticked(materials, o[Solid.MATERIAL]), i -> { o[Solid.MATERIAL] = i; update.run(); fill[0].run(); });
                page.addView(s.text("Altın ve krom yazılarda ve logolarda en iyi sonucu verir.", 12));
            }
        };
        fill[0].run();
        sharp.run();

        float sourceWidth = source.getWidth();
        s.done = () -> {
            float unit = l.w / sourceWidth;                  // page units per pixel of the 3D picture at scale 1
            Bitmap out = picture3d(solid, o, 1.3f);
            Rect used = opaque(out);
            if (used == null) return;
            Bitmap trimmed = Bitmap.createBitmap(out, used.left, used.top, used.width(), used.height());
            double turn = Math.toRadians(l.angle);
            float dx = (used.exactCenterX() - out.getWidth() / 2f) * unit, dy = (used.exactCenterY() - out.getHeight() / 2f) * unit;
            a.replaceImage(l, trimmed);
            l.w = trimmed.getWidth() * unit;
            l.h = trimmed.getHeight() * unit;
            l.cx += (float) (dx * Math.cos(turn) - dy * Math.sin(turn));
            l.cy += (float) (dx * Math.sin(turn) + dy * Math.cos(turn));
            a.refreshCanvas();
            a.toast("3D view applied");
        };
        s.show();
    }

    private static String[] ticked(String[] names, int on) {
        String[] out = new String[names.length];
        for (int i = 0; i < names.length; i++) out[i] = (i == on ? "✓ " : "") + T.t(names[i]);
        return out;
    }

    private static void slider3d(Screen s, String label, int min, int max, int[] o, int key, Runnable update) {
        s.slider(label, min, max, o[key], p -> { o[key] = p; update.run(); });
    }

    /** scale 1 = the solid's natural size; above 1 it is drawn larger and shrunk for smooth edges. */
    private static Bitmap picture3d(Solid solid, int[] o, float scale) {
        int side = Math.max(8, Math.round(solid.side() * scale));
        Bitmap b = Bitmap.createBitmap(solid.render(o, scale), side, side, Bitmap.Config.ARGB_8888);
        return scale > 1 ? Bitmap.createScaledBitmap(b, solid.side(), solid.side(), true) : b;
    }

    private static Rect opaque(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = Fx.pixels(b);
        Rect r = new Rect(w, h, 0, 0);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((px[y * w + x] >>> 24) > 4) {
                    r.left = Math.min(r.left, x); r.top = Math.min(r.top, y);
                    r.right = Math.max(r.right, x + 1); r.bottom = Math.max(r.bottom, y + 1);
                }
        return r.right > r.left ? r : null;
    }

    // ---------- erase, draw, filters, background ----------

    static void erase(MainActivity a, Layer l) {
        Screen s = new Screen(a, "erase", "BG R. Manual");
        Bitmap work = l.image.copy(Bitmap.Config.ARGB_8888, true);
        work.setHasAlpha(true);
        int[] size = {40};
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.brush = () -> size[0] * work.getWidth() / 1200f * v.scale();
        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
                if (action == MotionEvent.ACTION_CANCEL) return;
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(size[0] * work.getWidth() / 600f);
                if (action == MotionEvent.ACTION_DOWN) { x0 = x; y0 = y; }
                new Canvas(work).drawLine(x0, y0, x, y, p);
                x0 = x;
                y0 = y;
            }
        };
        s.work.addView(v);
        s.slider("Brush size", 5, 150, size[0], p -> { size[0] = p; v.invalidate(); });
        s.into.addView(v.liftSlider());
        s.done = () -> a.replaceImage(l, work);
        s.show();
    }

    static void filters(MainActivity a, Layer l) {
        Screen s = new Screen(a, "opacity", "Filters");
        int[] o = {0, 100, 100, 0};              // brightness, contrast, saturation, hue
        BoardView v = new BoardView(a, l.image);
        // the preview is only a paint filter, so it follows the finger; the pixels are made once, on Apply
        Runnable update = () -> {
            v.filter = new ColorMatrixColorFilter(matrix(o));
            v.invalidate();
        };
        s.work.addView(v);
        LinearLayout sliders = s.column();
        Runnable fill = () -> {
            sliders.removeAllViews();
            s.into = sliders;
            hueSlider(s, "Color tone", o[3], p -> { o[3] = p; update.run(); });
            s.slider("Brightness", -100, 100, o[0], p -> { o[0] = p; update.run(); });
            s.slider("Contrast", 0, 200, o[1], p -> { o[1] = p; update.run(); });
            s.slider("Saturation", 0, 200, o[2], p -> { o[2] = p; update.run(); });
        };
        ValueAnimator[] fade = new ValueAnimator[1];
        s.chips(new String[]{"Original", "Black & white", "Vivid", "Soft"}, i -> {
            int[][] looks = {{0, 100, 100, 0}, {0, 110, 0, 0}, {0, 115, 150, 0}, {20, 85, 90, 0}};
            if (fade[0] != null) fade[0].cancel();
            int[] from = o.clone();
            fade[0] = ValueAnimator.ofFloat(0, 1).setDuration(350);
            fade[0].addUpdateListener(x -> {
                float t = (float) x.getAnimatedValue();
                for (int k = 0; k < o.length; k++) o[k] = Math.round(from[k] + (looks[i][k] - from[k]) * t);
                update.run();
                if (t == 1) fill.run();          // sliders show where the look ended up
            });
            fade[0].start();
        });
        s.controls.addView(sliders);
        fill.run();
        s.done = () -> {
            if (fade[0] != null && fade[0].isRunning()) fade[0].end();
            a.replaceImage(l, filtered(l.image, o));
        };
        s.show();
    }

    /** A hue slider whose strip shows the colours it goes through. */
    static void hueSlider(Screen s, String label, int value, java.util.function.IntConsumer set) {
        s.slider(label, -180, 180, value, set);
        int[] wheel = new int[7];
        for (int i = 0; i < 7; i++) wheel[i] = Color.HSVToColor(new float[]{(180 + i * 60) % 360, .75f, .95f});
        GradientDrawable strip = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, wheel);
        strip.setCornerRadius(s.dp(4));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, s.dp(8));
        p.setMargins(s.dp(37), 0, s.dp(37), s.dp(4));   // lines up with the track between − and +
        View bar = new View(s.a);
        bar.setBackground(strip);
        s.into.addView(bar, p);
    }

    private static ColorMatrix matrix(int[] o) {
        // turns the colour wheel while greys and lightness stay as they are
        float cos = (float) Math.cos(Math.toRadians(o[3])), sin = (float) Math.sin(Math.toRadians(o[3]));
        ColorMatrix m = new ColorMatrix(new float[]{
                .213f + cos * .787f - sin * .213f, .715f - cos * .715f - sin * .715f, .072f - cos * .072f + sin * .928f, 0, 0,
                .213f - cos * .213f + sin * .143f, .715f + cos * .285f + sin * .140f, .072f - cos * .072f - sin * .283f, 0, 0,
                .213f - cos * .213f - sin * .787f, .715f - cos * .715f + sin * .715f, .072f + cos * .928f + sin * .072f, 0, 0,
                0, 0, 0, 1, 0});
        ColorMatrix sat = new ColorMatrix();
        sat.setSaturation(o[2] / 100f);
        m.postConcat(sat);
        float c = o[1] / 100f, t = 128 * (1 - c) + o[0];
        m.postConcat(new ColorMatrix(new float[]{c, 0, 0, 0, t, 0, c, 0, 0, t, 0, 0, c, 0, t, 0, 0, 0, 1, 0}));
        return m;
    }

    private static Bitmap filtered(Bitmap src, int[] o) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setColorFilter(new ColorMatrixColorFilter(matrix(o)));
        new Canvas(out).drawBitmap(src, 0, 0, p);
        return out;
    }

    /** Clears the plain background that is connected to the edges. No AI model. */
    static Bitmap removeBackground(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int ref = px[0];
        boolean[] seen = new boolean[w * h];
        int[] stack = new int[w * h];
        int n = 0;
        for (int x = 0; x < w; x++) { seen[x] = seen[(h - 1) * w + x] = true; stack[n++] = x; if (h > 1) stack[n++] = (h - 1) * w + x; }
        for (int y = 1; y < h - 1; y++) { seen[y * w] = seen[y * w + w - 1] = true; stack[n++] = y * w; if (w > 1) stack[n++] = y * w + w - 1; }
        while (n > 0) {
            int i = stack[--n], c = px[i];
            int diff = Math.abs(Color.red(c) - Color.red(ref)) + Math.abs(Color.green(c) - Color.green(ref))
                    + Math.abs(Color.blue(c) - Color.blue(ref));
            if (diff > 60 && Color.alpha(c) > 20) continue;
            px[i] = 0;
            int x = i % w;
            int[] next = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w};
            for (int j : next)
                if (j >= 0 && j < w * h && !seen[j]) { seen[j] = true; stack[n++] = j; }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }
}
