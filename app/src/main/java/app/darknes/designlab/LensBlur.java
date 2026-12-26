package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;

/** Keeps an elliptical or straight band sharp and blurs the rest with a lens whose opening has a shape. */
final class LensBlur {
    // the values that undo takes back: place (0..1 of the picture), radii (share of the long side), turn, the three strengths, kind, shape
    private static final int CX = 0, CY = 1, RX = 2, RY = 3, TURN = 4, BLUR = 5, FADE = 6, DARK = 7, KIND = 8, SHAPE = 9;
    private static final String[] PARAMS = {"Bulanıklık Gücü", "Geçiş", "Köşe Karartma"};
    private static final int SHAPES = 11;

    static void open(MainActivity a, Layer layer) {
        Screen s = new Screen(a, "depth", "Lens Bulanıklığı");
        Bitmap small = Fx.fitInside(layer.image, 800).copy(Bitmap.Config.ARGB_8888, true);
        new Editor(a, s, layer, small).show();
    }

    private static final class Editor {
        final MainActivity a;
        final Screen s;
        final Layer layer;
        final Bitmap small, shown;
        final float[] v = {.5f, .42f, .3f, .26f, 0, 30, 70, 20, 0, 0};
        final java.util.ArrayDeque<float[]> undo = new java.util.ArrayDeque<>(), redo = new java.util.ArrayDeque<>();
        int param = 0;
        boolean compare, busy, again, closed;
        private int[][] levels;                  // sharp and three strengths of blur, for the preview
        private String made = "";
        Stage stage;
        Ruler ruler;
        LinearLayout shapes, kinds;

        Editor(MainActivity a, Screen s, Layer layer, Bitmap small) {
            this.a = a;
            this.s = s;
            this.layer = layer;
            this.small = small;
            shown = small.copy(Bitmap.Config.ARGB_8888, true);
        }

        void show() {
            stage = new Stage(a);
            s.work.addView(stage);
            ruler = new Ruler(a);
            s.controls.addView(ruler, -1, s.dp(52));
            HorizontalScrollView hs = new HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            shapes = s.row();
            hs.addView(shapes);
            s.controls.addView(hs);
            kinds = s.row();
            s.controls.addView(kinds);
            buttons();
            s.headButton("undo", () -> step(undo, redo));
            s.headButton("redo", () -> step(redo, undo));
            s.headButton("eye", () -> { compare = !compare; stage.invalidate(); a.toast(compare ? "Önceki hâl" : "Yeni hâl"); });
            s.done = this::apply;
            s.dialog.setOnDismissListener(d -> closed = true);
            s.show();
            render();
        }

        private void buttons() {
            shapes.removeAllViews();
            for (int i = 0; i < SHAPES; i++) {
                int k = i;
                View icon = new View(a) {
                    @Override protected void onDraw(Canvas c) {
                        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                        p.setColor(k == (int) v[SHAPE] ? Ui.GREEN : Ui.EDGE);
                        c.translate(getWidth() / 2f, getHeight() / 2f);
                        c.scale(getWidth() * .3f, getWidth() * .3f);
                        c.drawPath(aperture(k), p);
                    }
                };
                if (k == (int) v[SHAPE]) icon.setBackground(Ui.round(a, Ui.LIGHT, 14));
                icon.setOnClickListener(x -> { keep(); v[SHAPE] = k; buttons(); render(); });
                shapes.addView(icon, s.dp(46), s.dp(46));
            }
            kinds.removeAllViews();
            String[] names = {"Eliptik", "Doğrusal"};
            for (int i = 0; i < 2; i++) {
                int k = i;
                TextView t = s.button(names[i], k == (int) v[KIND], () -> { keep(); v[KIND] = k; buttons(); render(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
                p.setMargins(s.dp(4), s.dp(6), s.dp(4), 0);
                kinds.addView(t, p);
            }
        }

        void keep() {
            undo.push(v.clone());
            if (undo.size() > 30) undo.removeLast();
            redo.clear();
        }

        private void step(java.util.ArrayDeque<float[]> from, java.util.ArrayDeque<float[]> to) {
            if (from.isEmpty()) return;
            to.push(v.clone());
            System.arraycopy(from.pop(), 0, v, 0, v.length);
            buttons();
            render();
        }

        /** Redraws the preview off the main thread; asks made while one is running are folded into one more. */
        void render() {
            stage.invalidate();
            ruler.invalidate();
            if (busy) { again = true; return; }
            busy = true;
            float[] now = v.clone();
            new Thread(() -> {
                try {
                    String want = (int) now[BLUR] + ":" + (int) now[SHAPE];
                    if (!want.equals(made)) {
                        levels = levels(small, now, 500);
                        made = want;
                    }
                    int w = small.getWidth(), h = small.getHeight();
                    int[] out = compose(levels, w, h, now);
                    a.runOnUiThread(() -> {
                        busy = false;
                        if (closed) return;
                        shown.setPixels(out, 0, w, 0, 0, w, h);
                        stage.invalidate();
                        if (again) { again = false; render(); }
                    });
                } catch (OutOfMemoryError e) {
                    a.runOnUiThread(() -> { busy = false; a.toast("Bellek yetmedi"); });
                }
            }).start();
        }

        private void apply() {
            float[] now = v.clone();
            a.toast("Bulanıklık uygulanıyor…");
            new Thread(() -> {
                try {
                    Bitmap full = Fx.fitInside(layer.image, 2000).copy(Bitmap.Config.ARGB_8888, true);
                    int w = full.getWidth(), h = full.getHeight();
                    int[] out = compose(levels(full, now, 800), w, h, now);
                    full.setPixels(out, 0, w, 0, 0, w, h);
                    a.runOnUiThread(() -> { if (!a.isDestroyed()) a.replaceKeepingSize(layer, full); });
                } catch (OutOfMemoryError e) {
                    a.runOnUiThread(() -> a.toast("Bellek yetmedi"));
                }
            }).start();
        }

        /** The picture with the lens area drawn over it; fingers move, size and tune it. */
        private final class Stage extends View {
            private final RectF box = new RectF();
            private int mode;                    // 0 nothing yet, 1 moving, 2 choosing a value, 3 changing it, 4 two fingers
            private float downX, downY, startValue, startRx, startRy, startTurn, startSpan, startAngle;
            private int startParam;

            Stage(Context c) { super(c); }

            @Override protected void onDraw(Canvas c) {
                float k = Math.min(getWidth() / (float) small.getWidth(), getHeight() / (float) small.getHeight()) * .96f;
                float w = small.getWidth() * k, h = small.getHeight() * k;
                box.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
                c.drawBitmap(compare ? small : shown, null, box, p);
                if (compare) return;
                float cx = box.left + v[CX] * w, cy = box.top + v[CY] * h, longest = Math.max(w, h);
                float rx = v[RX] * longest, ry = v[RY] * longest, fade = .05f + v[FADE] / 100f * 1.5f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s.dp(1) * 1.4f);
                p.setColor(0xE6FFFFFF);
                p.setShadowLayer(s.dp(2), 0, 0, 0x99000000);
                c.save();
                c.clipRect(box);
                c.rotate(v[TURN], cx, cy);
                if (v[KIND] == 0) {
                    c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, p);
                    c.drawOval(cx - rx * (1 + fade), cy - ry * (1 + fade), cx + rx * (1 + fade), cy + ry * (1 + fade), p);
                } else {
                    float wide = fade * longest * .3f, far = longest * 2;
                    for (float y : new float[]{-ry - wide, -ry, ry, ry + wide}) c.drawLine(cx - far, cy + y, cx + far, cy + y, p);
                }
                c.restore();
                p.setStrokeWidth(s.dp(3));
                c.drawCircle(cx, cy, s.dp(10), p);
                p.clearShadowLayer();
                if (mode == 2) {
                    p.setStyle(Paint.Style.FILL);
                    float line = s.dp(30), top = getHeight() / 2f - line * 1.5f;
                    p.setColor(0x99000000);
                    c.drawRect(0, top - s.dp(8), getWidth(), top + line * 3 + s.dp(8), p);
                    p.setTextSize(s.dp(14));
                    for (int i = 0; i < 3; i++) {
                        if (i == param) {
                            p.setColor(Ui.GREEN);
                            c.drawRect(0, top + i * line, getWidth(), top + (i + 1) * line, p);
                        }
                        p.setColor(Color.WHITE);
                        p.setTextAlign(Paint.Align.LEFT);
                        c.drawText(T.t(PARAMS[i]), s.dp(16), top + i * line + s.dp(20), p);
                        p.setTextAlign(Paint.Align.RIGHT);
                        c.drawText("+" + (int) v[BLUR + i], getWidth() - s.dp(16), top + i * line + s.dp(20), p);
                    }
                }
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                if (box.isEmpty()) return true;
                int what = e.getActionMasked();
                float x = e.getX(), y = e.getY(), longest = Math.max(box.width(), box.height());
                if (e.getPointerCount() >= 2) {
                    float dx = e.getX(1) - e.getX(0), dy = e.getY(1) - e.getY(0);
                    float span = (float) Math.hypot(dx, dy), angle = (float) Math.toDegrees(Math.atan2(dy, dx));
                    if (mode != 4) {
                        if (mode == 0) keep();
                        mode = 4;
                        startSpan = Math.max(1, span);
                        startAngle = angle;
                        startRx = v[RX];
                        startRy = v[RY];
                        startTurn = v[TURN];
                    } else if (what == MotionEvent.ACTION_MOVE) {
                        v[RX] = Math.max(.04f, Math.min(1.2f, startRx * span / startSpan));
                        v[RY] = Math.max(.03f, Math.min(1.2f, startRy * span / startSpan));
                        v[TURN] = startTurn + angle - startAngle;
                        render();
                    }
                    return true;
                }
                if (what == MotionEvent.ACTION_DOWN) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    downX = x;
                    downY = y;
                    float cx = box.left + v[CX] * box.width(), cy = box.top + v[CY] * box.height();
                    mode = 0;
                    if (Math.hypot(x - cx, y - cy) < s.dp(40)) {
                        keep();
                        mode = 1;
                    }
                } else if (what == MotionEvent.ACTION_MOVE && mode != 4) {
                    float dx = x - downX, dy = y - downY;
                    if (mode == 0 && Math.hypot(dx, dy) > s.dp(12)) {
                        keep();
                        if (Math.abs(dy) > Math.abs(dx)) {
                            mode = 2;
                            startParam = param;
                        } else {
                            mode = 3;
                            startValue = v[BLUR + param];
                        }
                        downX = x;
                        downY = y;
                    } else if (mode == 1) {
                        v[CX] = Math.max(0, Math.min(1, (x - box.left) / box.width()));
                        v[CY] = Math.max(0, Math.min(1, (y - box.top) / box.height()));
                        render();
                    } else if (mode == 2) {
                        param = Math.max(0, Math.min(2, startParam + Math.round(dy / s.dp(34))));
                        invalidate();
                        ruler.invalidate();
                    } else if (mode == 3) {
                        v[BLUR + param] = Math.max(0, Math.min(100, Math.round(startValue + dx / getWidth() * 120)));
                        render();
                    }
                } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) {
                    mode = 0;
                    invalidate();
                }
                return true;
            }
        }

        /** Name, value and a tick rule for the chosen setting; tap the name for the next setting. */
        private final class Ruler extends View {
            private boolean naming;

            Ruler(Context c) { super(c); }

            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setTextSize(s.dp(13));
                p.setColor(Ui.INK);
                c.drawText("⇅  " + T.t(PARAMS[param]), 0, s.dp(17), p);
                p.setTextAlign(Paint.Align.RIGHT);
                c.drawText("+" + (int) v[BLUR + param], getWidth(), s.dp(17), p);
                float at = getWidth() * v[BLUR + param] / 100f, top = s.dp(29), bottom = s.dp(42);
                p.setStrokeWidth(s.dp(2));
                for (float x = s.dp(1); x < getWidth(); x += s.dp(6)) {
                    p.setColor(x <= at ? Ui.GREEN : Ui.LINE);
                    c.drawLine(x, top, x, bottom, p);
                }
                p.setColor(Ui.GREEN);
                c.drawCircle(Math.max(s.dp(6), Math.min(getWidth() - s.dp(6), at)), top - s.dp(3), s.dp(5), p);
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                int what = e.getActionMasked();
                getParent().requestDisallowInterceptTouchEvent(true);
                if (what == MotionEvent.ACTION_DOWN) {
                    naming = e.getY() < s.dp(23);
                    if (naming) {
                        param = (param + 1) % 3;
                        invalidate();
                        return true;
                    }
                    keep();
                }
                if (!naming && (what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_MOVE)) {
                    v[BLUR + param] = Math.max(0, Math.min(100, Math.round(e.getX() * 100 / getWidth())));
                    render();
                }
                return true;
            }
        }
    }

    /** Opening number i in a -1..1 box: circle, five to nine sides, five to eight points, heart. */
    private static Path aperture(int i) {
        Path p = new Path();
        if (i == 0) p.addCircle(0, 0, 1, Path.Direction.CW);
        else if (i == 10) return Figures.path(3);
        else {
            int points = i <= 5 ? i + 4 : (i - 1) * 2;
            float inner = i <= 5 ? 1 : .5f;
            for (int k = 0; k < points; k++) {
                double t = Math.PI * 2 * k / points - Math.PI / 2;
                float r = k % 2 == 1 ? inner : 1;
                float x = (float) Math.cos(t) * r, y = (float) Math.sin(t) * r;
                if (k == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.close();
        }
        return p;
    }

    /** About a hundred points filling the opening; the blur gathers the picture through them. */
    private static float[][] points(int shape) {
        int side = 48;
        Bitmap mask = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(mask);
        c.translate(side / 2f, side / 2f);
        c.scale(side / 2f - 1, side / 2f - 1);
        c.drawPath(aperture(shape), new Paint());
        java.util.ArrayList<float[]> out = new java.util.ArrayList<>();
        for (float step = 3.4f; out.size() < 70 && step > 1.5f; step -= .3f) {
            out.clear();
            for (float y = step / 2; y < side; y += step)
                for (float x = step / 2; x < side; x += step)
                    if (Color.alpha(mask.getPixel((int) x, (int) y)) > 127) out.add(new float[]{x / side * 2 - 1, y / side * 2 - 1});
        }
        return out.toArray(new float[0][]);
    }

    /** The picture itself and three blurred copies of it, all at the picture's size. */
    private static int[][] levels(Bitmap picture, float[] v, int work) {
        int w = picture.getWidth(), h = picture.getHeight();
        int[][] out = new int[4][w * h];
        picture.getPixels(out[0], 0, w, 0, 0, w, h);
        float k = Math.min(1, work / (float) Math.max(w, h));
        int sw = Math.max(1, Math.round(w * k)), sh = Math.max(1, Math.round(h * k));
        Bitmap low = Bitmap.createScaledBitmap(picture, sw, sh, true);
        int[] src = new int[sw * sh];
        low.getPixels(src, 0, sw, 0, 0, sw, sh);
        float[][] pts = points((int) v[SHAPE]);
        float most = v[BLUR] / 100f * .045f * Math.max(sw, sh);
        for (int level = 1; level < 4; level++) {
            int[] blurred = gather(src, sw, sh, pts, most * level / 3f);
            Bitmap soft = Bitmap.createBitmap(blurred, sw, sh, Bitmap.Config.ARGB_8888);
            Bitmap big = Bitmap.createScaledBitmap(soft, w, h, true);
            big.getPixels(out[level], 0, w, 0, 0, w, h);
        }
        return out;
    }

    private static int[] gather(int[] src, int w, int h, float[][] pts, float radius) {
        if (radius < .6f) return src.clone();
        int n = pts.length;
        int[] dx = new int[n], dy = new int[n];
        for (int i = 0; i < n; i++) {
            dx[i] = Math.round(pts[i][0] * radius);
            dy[i] = Math.round(pts[i][1] * radius);
        }
        float[] weight = new float[256];                 // bright spots count for more, so they open into the shape
        for (int i = 0; i < 256; i++) weight[i] = 1 + 5 * (float) Math.pow(i / 255f, 6);
        int[] out = new int[w * h];
        int cores = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors()));
        Thread[] team = new Thread[cores];
        for (int t = 0; t < cores; t++) {
            int from = h * t / cores, to = h * (t + 1) / cores;
            team[t] = new Thread(() -> {
                for (int y = from; y < to; y++)
                    for (int x = 0; x < w; x++) {
                        float r = 0, g = 0, b = 0, a = 0, sum = 0, count = 0;
                        for (int i = 0; i < n; i++) {
                            int px = x + dx[i], py = y + dy[i];
                            px = px < 0 ? 0 : px >= w ? w - 1 : px;
                            py = py < 0 ? 0 : py >= h ? h - 1 : py;
                            int c = src[py * w + px], alpha = c >>> 24;
                            count++;
                            a += alpha;
                            if (alpha == 0) continue;
                            int cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255;
                            float m = weight[(cr * 3 + cg * 6 + cb) / 10] * alpha / 255f;
                            r += cr * m;
                            g += cg * m;
                            b += cb * m;
                            sum += m;
                        }
                        if (sum > 0) out[y * w + x] = Math.round(a / count) << 24
                                | Math.round(r / sum) << 16 | Math.round(g / sum) << 8 | Math.round(b / sum);
                    }
            });
            team[t].start();
        }
        for (Thread t : team)
            try { t.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return out;
    }

    /** Sharp inside the lens area, fading into the strongest blur outside, darkened towards the outside. */
    private static int[] compose(int[][] levels, int w, int h, float[] v) {
        int[] out = new int[w * h];
        float longest = Math.max(w, h), cx = v[CX] * w, cy = v[CY] * h, rx = v[RX] * longest, ry = v[RY] * longest;
        float fade = .05f + v[FADE] / 100f * 1.5f, dark = v[DARK] / 100f * .85f;
        double turn = Math.toRadians(v[TURN]);
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
        boolean oval = v[KIND] == 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float ux = (x - cx) * cos + (y - cy) * sin, uy = -(x - cx) * sin + (y - cy) * cos;
                float t = oval ? ((float) Math.sqrt(ux * ux / (rx * rx) + uy * uy / (ry * ry)) - 1) / fade
                        : (Math.abs(uy) - ry) / (fade * longest * .3f);
                t = t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t);
                int i = y * w + x;
                float at = t * 3;
                int low = Math.min(2, (int) at);
                float part = at - low, shade = 1 - dark * t;
                int c = levels[low][i], d = levels[low + 1][i];
                int a = Math.round((c >>> 24) * (1 - part) + (d >>> 24) * part);
                int r = Math.round(((c >> 16 & 255) * (1 - part) + (d >> 16 & 255) * part) * shade);
                int g = Math.round(((c >> 8 & 255) * (1 - part) + (d >> 8 & 255) * part) * shade);
                int b = Math.round(((c & 255) * (1 - part) + (d & 255) * part) * shade);
                out[i] = a << 24 | r << 16 | g << 8 | b;
            }
        return out;
    }
}
