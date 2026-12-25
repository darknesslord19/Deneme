package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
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
        int max = 600;
        float k = Math.min(1, max / (float) Math.max(l.image.getWidth(), l.image.getHeight()));
        Bitmap src = Bitmap.createScaledBitmap(l.image, Math.max(1, (int) (l.image.getWidth() * k)),
                Math.max(1, (int) (l.image.getHeight() * k)), true);
        int[] o = {-20, -10, 0, 35, 30};        // horizontal, vertical, roll, thickness, shading
        BoardView v = new BoardView(a, render3d(src, o));
        Runnable update = () -> { v.bitmap = render3d(src, o); v.invalidate(); };
        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
                if (action == MotionEvent.ACTION_MOVE) {
                    o[0] = Math.max(-180, Math.min(180, o[0] + (int) ((x - x0) / 4)));
                    o[1] = Math.max(-90, Math.min(90, o[1] - (int) ((y - y0) / 4)));
                    update.run();
                }
                x0 = x;
                y0 = y;
            }
        };
        s.work.addView(v);
        String[] views = {"Front", "3/4 left", "3/4 right", "Left", "Right"};
        int[] angles = {0, -35, 35, -75, 75};
        s.chips(views, i -> { o[0] = angles[i]; o[1] = 0; o[2] = 0; update.run(); });
        s.slider("Horizontal", -180, 180, o[0], p -> { o[0] = p; update.run(); });
        s.slider("Vertical", -90, 90, o[1], p -> { o[1] = p; update.run(); });
        s.slider("Roll", -180, 180, o[2], p -> { o[2] = p; update.run(); });
        s.slider("Thickness", 0, 80, o[3], p -> { o[3] = p; update.run(); });
        s.slider("Shading", 0, 100, o[4], p -> { o[4] = p; update.run(); });
        s.done = () -> {
            float unit = l.w / src.getWidth();
            Bitmap out = v.bitmap;
            a.replaceImage(l, out);
            l.w = out.getWidth() * unit;
            l.h = out.getHeight() * unit;
        };
        s.show();
    }

    /** Stacks darkened copies of the picture behind it to give it a side. */
    private static Bitmap render3d(Bitmap src, int[] o) {
        int w = src.getWidth(), h = src.getHeight();
        int side = (int) (Math.hypot(w, h) * 1.3);
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Camera cam = new Camera();
        cam.setLocation(0, 0, -side / 36f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        int steps = o[3];
        boolean fromBack = Math.cos(Math.toRadians(o[0])) * Math.cos(Math.toRadians(o[1])) < 0;
        for (int n = 0; n <= steps; n++) {
            int i = fromBack ? n : steps - n;      // farthest slice first
            cam.save();
            cam.rotateX(o[1]);
            cam.rotateY(o[0]);
            cam.rotateZ(o[2]);
            cam.translate(0, 0, i - steps / 2f);
            Matrix m = new Matrix();
            cam.getMatrix(m);
            cam.restore();
            m.preTranslate(-w / 2f, -h / 2f);
            m.postTranslate(side / 2f, side / 2f);
            float light = n == steps ? 1 - o[4] / 100f * (float) Math.abs(Math.sin(Math.toRadians(o[0]))) * .5f
                    : .45f + .35f * n / Math.max(1, steps);
            p.setColorFilter(new LightingColorFilter(Render.darker(Color.WHITE, Math.max(0, light)), 0));
            c.drawBitmap(src, m, p);
        }
        return out;
    }

    // ---------- erase, draw, filters, background ----------

    static void erase(MainActivity a, Layer l) {
        Screen s = new Screen(a, "erase", "BG R. Manual");
        Bitmap work = l.image.copy(Bitmap.Config.ARGB_8888, true);
        work.setHasAlpha(true);
        int[] size = {40};
        BoardView v = new BoardView(a, work);
        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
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
        s.slider("Brush size", 5, 150, size[0], p -> size[0] = p);
        s.done = () -> a.replaceImage(l, work);
        s.show();
    }

    static void draw(MainActivity a) {
        Screen s = new Screen(a, "draw", "Draw");
        Bitmap work = Bitmap.createBitmap(Page.SIZE, Page.SIZE, Bitmap.Config.ARGB_8888);
        int[] size = {16}, color = {0xFF000000};
        boolean[] used = {false};
        BoardView v = new BoardView(a, work);
        v.margin = .96f;
        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(color[0]);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(size[0]);
                if (action == MotionEvent.ACTION_DOWN) { x0 = x; y0 = y; }
                new Canvas(work).drawLine(x0, y0, x, y, p);
                x0 = x;
                y0 = y;
                used[0] = true;
            }
        };
        // The current design is shown faintly underneath as a guide.
        Bitmap under = Render.bitmap(a.current(), Page.SIZE);
        v.overlay = (c, m) -> {
            Paint p = new Paint();
            p.setAlpha(70);
            c.drawBitmap(under, m, p);
        };
        s.work.addView(v);
        String[] names = {"Black", "White", "Red", "Blue", "Green", "Orange"};
        int[] colors = {0xFF000000, 0xFFFFFFFF, 0xFFE60000, 0xFF2255DD, MainActivity.GREEN, 0xFFF49343};
        s.chips(names, i -> color[0] = colors[i]);
        s.slider("Brush size", 2, 90, size[0], p -> size[0] = p);
        s.done = () -> { if (used[0]) a.addImage(work, Page.SIZE); };
        s.show();
    }

    static void filters(MainActivity a, Layer l) {
        Screen s = new Screen(a, "opacity", "Filters");
        int[] o = {0, 100, 100};                 // brightness, contrast, saturation
        BoardView v = new BoardView(a, l.image);
        Runnable update = () -> {
            v.bitmap = filtered(l.image, o);
            v.invalidate();
        };
        s.work.addView(v);
        s.chips(new String[]{"Original", "Black & white", "Vivid", "Soft"}, i -> {
            int[][] looks = {{0, 100, 100}, {0, 110, 0}, {0, 115, 150}, {20, 85, 90}};
            System.arraycopy(looks[i], 0, o, 0, 3);
            update.run();
        });
        s.slider("Brightness", -100, 100, o[0], p -> { o[0] = p; update.run(); });
        s.slider("Contrast", 0, 200, o[1], p -> { o[1] = p; update.run(); });
        s.slider("Saturation", 0, 200, o[2], p -> { o[2] = p; update.run(); });
        s.done = () -> a.replaceImage(l, v.bitmap);
        s.show();
    }

    private static Bitmap filtered(Bitmap src, int[] o) {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(o[2] / 100f);
        float c = o[1] / 100f, t = 128 * (1 - c) + o[0];
        m.postConcat(new ColorMatrix(new float[]{c, 0, 0, 0, t, 0, c, 0, 0, t, 0, 0, c, 0, t, 0, 0, 0, 1, 0}));
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setColorFilter(new ColorMatrixColorFilter(m));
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
