package app.darknes.designlab;

import android.graphics.*;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayDeque;
import java.util.ArrayList;

/** Selection like a magnetic lasso: the line sticks to edges, then the inside can be cut, copied or deleted. */
final class LassoScreen {
    private static final int MAGNET = 0, FREE = 1, STRAIGHT = 2, DELETE = 3, RECT = 4, ELLIPSE = 5;
    private static final int CUT = 0, COPY = 1, ERASE = 2, KEEP = 3;

    private final MainActivity a;
    private final Layer layer;
    private final Screen s;
    private final Bitmap work;
    private final LiveWire wire;
    private final BoardView view;
    private final LinearLayout options;
    private final ArrayList<int[]> done = new ArrayList<>();            // fixed pieces of the outline
    private final ArrayDeque<Step> marks = new ArrayDeque<>();          // the outline before each change
    private static final class Step {
        final ArrayList<int[]> pieces;
        final int anchor, first;
        final boolean closed;
        Step(LassoScreen s) { pieces = new ArrayList<>(s.done); anchor = s.anchor; first = s.first; closed = s.closed; }
    }
    private int[] live;
    private int first = -1, anchor = -1, mode = MAGNET, grip = 14, feather = 1;
    private boolean closed, above = true, moved;
    private Step atDown;
    private int stepsAtDown;
    private float fx = -1, fy, downX, downY;
    private float[] frame;              // a rectangle or ellipse: centre, size, turn, corner rounding
    private boolean round;
    private float startX, startY;

    static void open(MainActivity a, Layer l) { new LassoScreen(a, l); }

    private LassoScreen(MainActivity a, Layer l) {
        this.a = a;
        layer = l;
        s = new Screen(a, "lasso", "Mıknatıslı Kesim");
        work = Fx.fitInside(l.image, 1200);
        wire = new LiveWire(Fx.pixels(work), work.getWidth(), work.getHeight());
        view = new BoardView(a, work);
        view.zoomable = true;
        view.margin = .92f;
        view.touch = this::touch;
        view.overlay = this::overlay;
        s.work.addView(view);
        s.noDone();
        s.headButton("undo", this::stepBack);
        s.headButton("reset", this::clear);
        options = s.column();
        s.controls.addView(options);
        fill();
        s.show();
    }

    private void fill() {
        options.removeAllViews();
        s.into = options;
        if (!closed) {
            String[] names = {"Mıknatıs", "Serbest", "Düz çizgi", "Çizgi sil", "Dikdörtgen", "Yuvarlak"};
            for (int i = 0; i < names.length; i++) if (i == mode) names[i] = "✓ " + names[i];
            s.chips(names, i -> { if (i >= RECT && first >= 0) clear(); mode = i; fill(); });
            options.addView(s.text(mode == MAGNET ? "Parmağını kenar boyunca gezdir, çizgi kenara yapışır. Başlangıç noktasına gelince seçim kapanır."
                    : mode == FREE ? "Kesmek istediğin yerin çevresini serbestçe çiz."
                    : mode == DELETE ? "Yanlış giden çizgiye dokun: ondan önceki odak noktasına kadar silinir. Sonra başka bir modla devam et."
                    : mode >= RECT ? "Parmağını sürükleyerek çiz. Sonra sürgülerle boyutunu ayarla, içinden tutup taşı."
                    : "Köşelere dokun. Başlangıç noktasına dokununca seçim kapanır.", 12));
            if (mode == MAGNET) s.slider("Yapışma genişliği", 2, 40, grip, v -> grip = v);
            s.chips(new String[]{"⌫  Son noktayı sil"}, i -> dropLast());
            s.chips(new String[]{"Seçimi kapat", above ? "✓ İmleç parmağın üstünde" : "İmleç parmağın üstünde"}, i -> {
                if (i == 0) close();
                else { above = !above; fill(); }
            });
        } else {
            options.addView(s.text("Seçim hazır.", 13));
            if (frame != null) {
                int big = Math.max(wire.w, wire.h);
                s.slider("Genişlik", 8, big, Math.round(frame[2]), v -> { frame[2] = v; outline(); });
                s.slider("Yükseklik", 8, big, Math.round(frame[3]), v -> { frame[3] = v; outline(); });
                s.slider("Döndürme", -180, 180, Math.round(frame[4]), v -> { frame[4] = v; outline(); });
                if (!round) s.slider("Köşe yuvarlaklığı", 0, 100, Math.round(frame[5]), v -> { frame[5] = v; outline(); });
            }
            action("✂  Kes (yeni katmana al)", true, () -> apply(CUT));
            action("Kopyala (yeni katman)", false, () -> apply(COPY));
            action("Bu alana desen giydir", false, this::dress);
            if (frame == null) action("Çizgiyi düzelt", false, () -> { mode = DELETE; remember(); closed = false; fill(); view.invalidate(); });
            action("Seçilen yeri sil", false, () -> apply(ERASE));
            action("Yalnız seçilen kalsın", false, () -> apply(KEEP));
            s.slider("Kenar yumuşatma", 0, 20, feather, v -> feather = v);
        }
    }

    private void action(String label, boolean main, Runnable run) {
        TextView t = s.button(label, main, run);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, s.dp(3), 0, s.dp(3));
        options.addView(t, p);
    }

    // ---------- the outline ----------

    private void remember() { marks.push(new Step(this)); }

    private void restore(Step m) {
        done.clear();
        done.addAll(m.pieces);
        anchor = m.anchor;
        first = m.first;
        closed = m.closed;
        live = null;
    }

    /** Keeps the outline up to the anchor before the tapped spot; a tap on an anchor keeps up to that anchor. */
    private void cutBack(float x, float y) {
        if (first < 0) return;
        float reach = s.dp(28) / view.scale();
        int keep = -1;
        double best = reach;
        for (int k = 0; k < done.size(); k++) {          // anchors first: they are what one aims at
            int i = done.get(k)[done.get(k).length - 1];
            double d = Math.hypot(x - i % wire.w, y - i / wire.w);
            if (d < best * .7) { best = d; keep = k + 1 == done.size() && closed ? k : k + 1; }
        }
        double atStart = Math.hypot(x - first % wire.w, y - first / wire.w);
        if (atStart < best * .7) { best = atStart; keep = 0; }
        if (keep < 0) {
            best = reach;
            for (int k = 0; k < done.size(); k++)
                for (int i : done.get(k)) {
                    double d = Math.hypot(x - i % wire.w, y - i / wire.w);
                    if (d < best) { best = d; keep = k; }
                }
        }
        if (keep < 0) { a.toast("Silmek için çizginin üstüne dokun"); return; }
        if (keep >= done.size() && !closed) return;      // the last anchor: nothing after it
        remember();
        while (done.size() > keep) done.remove(done.size() - 1);
        anchor = done.isEmpty() ? first : done.get(done.size() - 1)[done.get(done.size() - 1).length - 1];
        closed = false;
        fill();
        view.invalidate();
    }

    private void dropLast() {
        if (done.isEmpty()) { clear(); return; }
        remember();
        done.remove(done.size() - 1);
        anchor = done.isEmpty() ? first : done.get(done.size() - 1)[done.get(done.size() - 1).length - 1];
        closed = false;
        fill();
        view.invalidate();
    }

    private void stepBack() {
        if (marks.isEmpty()) return;
        restore(marks.pop());
        fill();
        view.invalidate();
    }

    private void clear() {
        done.clear();
        marks.clear();
        first = anchor = -1;
        live = null;
        frame = null;
        closed = false;
        fill();
        view.invalidate();
    }

    private int pixel(float x, float y) {
        int px = Math.max(0, Math.min(wire.w - 1, (int) x)), py = Math.max(0, Math.min(wire.h - 1, (int) y));
        return py * wire.w + px;
    }

    private int aim(float x, float y) {
        if (mode != MAGNET) return pixel(x, y);
        // the grip is the same size on screen at any zoom
        int r = Math.max(2, Math.round(s.dp(grip) / view.scale()));
        return wire.snap((int) x, (int) y, Math.min(60, r));
    }

    private int[] line(int to) {
        return mode == MAGNET ? wire.path(anchor, to) : anchor == to ? new int[]{to} : new int[]{anchor, to};
    }

    private void commit(int[] piece) {
        if (piece == null || piece.length < 2) return;
        done.add(piece);
        anchor = piece[piece.length - 1];
    }

    private boolean nearFirst(float x, float y) {
        if (first < 0 || done.isEmpty()) return false;
        return Math.hypot(x - first % wire.w, y - first / wire.w) * view.scale() < s.dp(20);
    }

    private void close() {
        if (closed) return;
        int count = 0;
        for (int[] piece : done) count += piece.length;
        if (first < 0 || anchor == first || count < 3) { a.toast("Önce çevresini çiz"); return; }
        remember();
        commit(line(first));
        live = null;
        closed = true;
        fx = -1;
        fill();
        view.invalidate();
    }

    /** Turns the rectangle or ellipse into the outline the other tools use. */
    private void outline() {
        Path p = new Path();
        float x = frame[2] / 2, y = frame[3] / 2;
        if (round) p.addOval(-x, -y, x, y, Path.Direction.CW);
        else {
            float r = Math.min(x, y) * frame[5] / 100f;
            p.addRoundRect(-x, -y, x, y, r, r, Path.Direction.CW);
        }
        Matrix m = new Matrix();
        m.setRotate(frame[4]);
        m.postTranslate(frame[0], frame[1]);
        p.transform(m);
        PathMeasure measure = new PathMeasure(p, false);
        int n = Math.max(12, (int) (measure.getLength() / 2));
        int[] piece = new int[n];
        float[] at = new float[2];
        for (int i = 0; i < n; i++) {
            measure.getPosTan(measure.getLength() * i / n, at, null);
            piece[i] = pixel(at[0], at[1]);
        }
        done.clear();
        done.add(piece);
        first = anchor = piece[0];
        view.invalidate();
    }

    private void shapeTouch(int action, float x, float y) {
        if (action == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            if (closed) { startX = frame[0]; startY = frame[1]; }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (closed) {                               // drag to move
                frame[0] = startX + x - downX;
                frame[1] = startY + y - downY;
                outline();
            } else if (Math.abs(x - downX) > 4 && Math.abs(y - downY) > 4) {
                round = mode == ELLIPSE;
                frame = new float[]{(x + downX) / 2, (y + downY) / 2, Math.abs(x - downX), Math.abs(y - downY), 0, 0};
                outline();
            }
        } else if (action == MotionEvent.ACTION_UP && !closed && frame != null) {
            closed = true;
            fill();
        }
    }

    private void touch(int action, float x, float y) {
        if (mode >= RECT) { shapeTouch(action, x, y); return; }
        if (closed) return;
        if (mode == DELETE) {                       // taps land where the finger is
            if (action == MotionEvent.ACTION_DOWN) { downX = x; downY = y; }
            else if (action == MotionEvent.ACTION_UP && Math.hypot(x - downX, y - downY) * view.scale() < s.dp(12)) cutBack(x, y);
            return;
        }
        if (above) y -= s.dp(56) / view.scale();
        if (action == MotionEvent.ACTION_DOWN) {
            moved = false;
            downX = x;
            downY = y;
            atDown = new Step(this);
            stepsAtDown = marks.size();
            if (first < 0) {
                remember();
                first = anchor = aim(x, y);
            } else if (mode != STRAIGHT) remember();
        }
        if (action == MotionEvent.ACTION_CANCEL) {                  // a second finger: forget this touch
            if (atDown != null) {
                restore(atDown);
                while (marks.size() > stepsAtDown) marks.pop();
                atDown = null;
            }
            fx = -1;
            return;
        }
        if (atDown == null) return;
        fx = x;
        fy = y;
        if (Math.hypot(x - downX, y - downY) * view.scale() > s.dp(8)) moved = true;
        int to = aim(x, y);
        live = line(to);
        if (mode == MAGNET && action == MotionEvent.ACTION_MOVE) {
            // once the line is long enough, its older part is fixed with a new anchor
            float spacing = Math.max(12, s.dp(64) / view.scale());
            if (live.length > spacing) {
                int keep = live.length - Math.round(spacing * .4f);
                int[] head = new int[keep + 1];
                System.arraycopy(live, 0, head, 0, head.length);
                remember();
                commit(head);
                live = line(to);
            }
        } else if (mode == FREE && action == MotionEvent.ACTION_MOVE && Math.hypot(to % wire.w - anchor % wire.w, to / wire.w - anchor / wire.w) >= 2) {
            commit(live);
            live = null;
        }
        if (action == MotionEvent.ACTION_UP) {
            fx = -1;
            atDown = null;
            boolean atStart = nearFirst(x, y) && (moved ? mode != STRAIGHT || done.size() > 1 : done.size() > 1);
            if (atStart) {
                live = null;
                close();
                return;
            }
            if (mode == STRAIGHT) remember();
            commit(live);
            live = null;
        }
    }

    private void overlay(Canvas c, Matrix m) {
        if (first < 0) return;
        Path path = new Path();
        path.moveTo(first % wire.w + .5f, first / wire.w + .5f);
        for (int[] piece : done) for (int i : piece) path.lineTo(i % wire.w + .5f, i / wire.w + .5f);
        if (live != null) for (int i : live) path.lineTo(i % wire.w + .5f, i / wire.w + .5f);
        if (closed) path.close();
        path.transform(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (closed) {                                     // dim what is outside
            Path out = new Path(path);
            out.setFillType(Path.FillType.INVERSE_WINDING);
            p.setColor(0x66000000);
            c.drawPath(out, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(s.dp(3));
        p.setColor(Color.WHITE);
        c.drawPath(path, p);
        p.setStrokeWidth(s.dp(2));
        p.setColor(Ui.GREEN);
        p.setPathEffect(new DashPathEffect(new float[]{s.dp(6), s.dp(4)}, 0));
        c.drawPath(path, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        for (int[] piece : done) dot(c, m, p, piece[piece.length - 1], s.dp(mode == DELETE ? 6 : 3));
        dot(c, m, p, first, s.dp(7));
        if (fx < 0 || mode >= RECT) return;
        float[] at = {fx, fy};
        m.mapPoints(at);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s.dp(2));
        p.setColor(0xFFE0533F);
        float r = s.dp(mode == MAGNET ? grip : 6);
        c.drawCircle(at[0], at[1], r, p);
        // magnifier in the upper corner away from the finger
        float big = s.dp(56), cx = at[0] < view.getWidth() / 2f ? view.getWidth() - big - s.dp(10) : big + s.dp(10), cy = big + s.dp(10);
        Path lens = new Path();
        lens.addCircle(cx, cy, big, Path.Direction.CW);
        c.save();
        c.clipPath(lens);
        c.drawColor(0xFFCCCCCC);
        float k = view.scale() * 2.5f;
        Matrix zoomed = new Matrix();
        zoomed.setScale(k, k);
        zoomed.postTranslate(cx - fx * k, cy - fy * k);
        c.drawBitmap(work, zoomed, new Paint(Paint.FILTER_BITMAP_FLAG));
        Matrix back = new Matrix();
        m.invert(back);
        back.postConcat(zoomed);
        Path near = new Path();
        path.transform(back, near);
        p.setColor(Ui.GREEN);
        c.drawPath(near, p);
        c.restore();
        p.setColor(0xFFE0533F);
        c.drawLine(cx - s.dp(7), cy, cx + s.dp(7), cy, p);
        c.drawLine(cx, cy - s.dp(7), cx, cy + s.dp(7), p);
        p.setColor(Color.WHITE);
        c.drawCircle(cx, cy, big, p);
    }

    private void dot(Canvas c, Matrix m, Paint p, int i, float r) {
        float[] at = {i % wire.w + .5f, i / wire.w + .5f};
        m.mapPoints(at);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        c.drawCircle(at[0], at[1], r, p);
        p.setColor(Ui.GREEN);
        c.drawCircle(at[0], at[1], r * .6f, p);
    }

    // ---------- using the selection ----------

    private void apply(int what) {
        Bitmap full = layer.image;
        int w = full.getWidth(), h = full.getHeight();
        float kx = w / (float) wire.w, ky = h / (float) wire.h;
        Path path = new Path();
        path.moveTo((first % wire.w + .5f) * kx, (first / wire.w + .5f) * ky);
        for (int[] piece : done) for (int i : piece) path.lineTo((i % wire.w + .5f) * kx, (i / wire.w + .5f) * ky);
        path.close();
        float soft = feather * Math.max(w, h) / 1200f;

        Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (soft > .3f) p.setMaskFilter(new BlurMaskFilter(soft, BlurMaskFilter.Blur.NORMAL));
        new Canvas(mask).drawPath(path, p);

        RectF box = new RectF();
        path.computeBounds(box, true);
        box.inset(-soft * 2 - 1, -soft * 2 - 1);
        Rect crop = new Rect();
        box.roundOut(crop);
        if (!crop.intersect(0, 0, w, h) || crop.width() < 2 || crop.height() < 2) { a.toast("Seçim çok küçük"); return; }

        Bitmap inside = null, outside = null;
        if (what != ERASE) {
            Bitmap all = masked(full, mask, PorterDuff.Mode.DST_IN);
            inside = Bitmap.createBitmap(all, crop.left, crop.top, crop.width(), crop.height());
        }
        if (what == CUT || what == ERASE) outside = masked(full, mask, PorterDuff.Mode.DST_OUT);

        Layer piece = null;
        if (inside != null) {
            piece = layer.copy();
            piece.image = inside;
            float ux = layer.w / w, uy = layer.h / h;
            piece.w = crop.width() * ux;
            piece.h = crop.height() * uy;
            float dx = (crop.exactCenterX() - w / 2f) * ux, dy = (crop.exactCenterY() - h / 2f) * uy;
            double turn = Math.toRadians(layer.angle);
            piece.cx = layer.cx + (float) (dx * Math.cos(turn) - dy * Math.sin(turn));
            piece.cy = layer.cy + (float) (dx * Math.sin(turn) + dy * Math.cos(turn));
            if (what == COPY) { piece.cx += 30; piece.cy += 30; }
        }
        a.useSelection(layer, what == KEEP ? null : piece, outside, what == KEEP ? piece : null);
        s.dialog.dismiss();
    }

    private void dress() {
        Bitmap b = Bitmap.createBitmap(wire.w, wire.h, Bitmap.Config.ARGB_8888);
        Path path = new Path();
        path.moveTo(first % wire.w + .5f, first / wire.w + .5f);
        for (int[] piece : done) for (int i : piece) path.lineTo(i % wire.w + .5f, i / wire.w + .5f);
        path.close();
        new Canvas(b).drawPath(path, new Paint(Paint.ANTI_ALIAS_FLAG));
        s.dialog.dismiss();
        PatternScreen.open(a, layer, b);
    }

    private static Bitmap masked(Bitmap picture, Bitmap mask, PorterDuff.Mode mode) {
        Bitmap out = Bitmap.createBitmap(picture.getWidth(), picture.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(picture, 0, 0, null);
        Paint p = new Paint();
        p.setXfermode(new PorterDuffXfermode(mode));
        c.drawBitmap(mask, 0, 0, p);
        return out;
    }
}
