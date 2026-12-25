package app.darknes.designlab;

import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Dresses a part of a photo in a pattern that follows the folds of the cloth. */
final class PatternScreen {
    private static final int TAP = 0, PAINT = 1, WIPE = 2, COLOR_ADD = 3, COLOR_WIPE = 4;
    private static final String[] TABS = {"Alan", "Desen", "Kumaş"};

    private final MainActivity a;
    private final Layer layer;
    private final Screen s;
    private final Bitmap picture, preview, dressed;
    private final Fabric fabric;
    private final byte[] mask;
    private final int w, h;
    private final int[] o = Fabric.defaults();
    private final BoardView view;
    private final LinearLayout options;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ArrayDeque<byte[]> undo = new ArrayDeque<>();
    private int[] pattern = Fabric.pattern(0);
    private int pw = Fabric.TILE, ph = Fabric.TILE, chosen = 0;
    private int tab, tool = TAP, tolerance = 28, size = 40;
    private boolean busy, stale, moved;
    private float lx, ly, downX, downY;
    private byte[] before;
    private int[] moveFrom;
    private final int[] photo;
    private int sense = 22, target;
    private boolean above = true;
    private float fx = -1, fy;

    /** area: what to dress, as alpha in any size, or null to choose it here. */
    static void open(MainActivity a, Layer l, Bitmap area) { new PatternScreen(a, l, area); }

    private PatternScreen(MainActivity a, Layer l, Bitmap area) {
        this.a = a;
        layer = l;
        s = new Screen(a, "fabric", "Desen Giydir");
        picture = Fx.fitInside(l.image, 900).copy(Bitmap.Config.ARGB_8888, false);
        w = picture.getWidth();
        h = picture.getHeight();
        photo = Fx.pixels(picture);
        fabric = new Fabric(photo, w, h);
        mask = new byte[w * h];
        if (area != null) {
            int[] px = Fx.pixels(Bitmap.createScaledBitmap(area, w, h, true));
            for (int i = 0; i < mask.length; i++) mask[i] = (byte) (px[i] >>> 24);
            tab = 1;
        }
        preview = picture.copy(Bitmap.Config.ARGB_8888, true);
        dressed = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        view = new BoardView(a, preview);
        view.zoomable = true;
        view.margin = .94f;
        view.touch = this::touch;
        view.overlay = this::overlay;
        s.work.addView(view);
        s.headButton("undo", this::stepBack);
        options = s.column();
        s.controls.addView(options);
        s.done = this::keep;
        s.dialog.setOnDismissListener(x -> worker.shutdown());
        fill();
        s.show();
        draw();
    }

    private void fill() {
        options.removeAllViews();
        s.into = options;
        String[] tabs = TABS.clone();
        tabs[tab] = "✓ " + tabs[tab];
        s.chips(tabs, i -> { tab = i; fill(); });
        if (tab == 0) {
            String[] tools = {"Dokunarak seç", "Fırçayla ekle", "Fırçayla sil", "Hassas giydir", "Hassas sil"};
            tools[tool] = "✓ " + tools[tool];
            s.chips(tools, i -> { tool = i; fill(); });
            options.addView(s.text(tool == TAP ? "Kumaşa dokun. Eksik kalan kıvrımlara bir daha dokun."
                    : tool >= COLOR_ADD ? "Dairenin ortasını istediğin renge koy ve gezdir: daire içinde yalnız o renk " + (tool == COLOR_ADD ? "giydirilir." : "silinir.")
                    : "Parmağınla boya. İki parmakla yakınlaştır.", 12));
            if (tool == TAP) s.slider("Tolerans", 5, 70, tolerance, v -> tolerance = v);
            else {
                s.slider(tool >= COLOR_ADD ? "Daire boyutu" : "Fırça boyutu", 4, 120, size, v -> size = v);
                if (tool >= COLOR_ADD) s.slider("Renk hassasiyeti", 2, 80, sense, v -> sense = v);
                s.chips(new String[]{above ? "✓ Daire parmağın üstünde" : "Daire parmağın üstünde"}, i -> { above = !above; fill(); });
            }
            s.chips(new String[]{"Seçimi temizle"}, i -> {
                remember(mask.clone());
                java.util.Arrays.fill(mask, (byte) 0);
                draw();
            });
        } else if (tab == 1) {
            options.addView(patterns());
            options.addView(s.text("Deseni kaydırmak için resmin üzerinde sürükle.", 12));
            s.slider("Desen boyutu", 8, 150, o[Fabric.SIZE], v -> { o[Fabric.SIZE] = v; draw(); });
            s.slider("Desen açısı", -180, 180, o[Fabric.ANGLE], v -> { o[Fabric.ANGLE] = v; draw(); });
        } else {
            s.slider("Kıvrımlara uyum", 0, 100, o[Fabric.WRAP], v -> { o[Fabric.WRAP] = v; draw(); });
            s.slider("Gölge", 0, 100, o[Fabric.SHADE], v -> { o[Fabric.SHADE] = v; draw(); });
            s.slider("Parlak yerleri koru", 0, 100, o[Fabric.GLINT], v -> { o[Fabric.GLINT] = v; draw(); });
            s.slider("Desen opaklığı", 10, 100, o[Fabric.OPACITY], v -> { o[Fabric.OPACITY] = v; draw(); });
        }
    }

    private HorizontalScrollView patterns() {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = s.row();
        for (int i = 0; i <= Fabric.PATTERNS.length; i++) {
            final int k = i;
            ImageView tile = new ImageView(a);
            boolean gallery = i == Fabric.PATTERNS.length;
            if (gallery) {
                tile.setImageResource(R.drawable.ic_image);
                tile.setPadding(s.dp(14), s.dp(14), s.dp(14), s.dp(14));
            } else {
                tile.setImageBitmap(Fx.of(Fabric.pattern(i), Fabric.TILE, Fabric.TILE));
                tile.setPadding(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            }
            tile.setBackground(Ui.round(a, chosen == i ? Ui.GREEN : Ui.CHIP, 12));
            tile.setContentDescription(gallery ? "Galeriden desen" : Fabric.PATTERNS[i]);
            tile.setOnClickListener(v -> {
                if (k < Fabric.PATTERNS.length) use(Fabric.pattern(k), Fabric.TILE, Fabric.TILE, k);
                else a.pickPictures(false, list -> {
                    if (list.isEmpty()) return;
                    Bitmap b = Fx.fitInside(list.get(0), 900);
                    Bitmap solid = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(solid);
                    c.drawColor(Color.WHITE);
                    c.drawBitmap(b, 0, 0, null);
                    use(Fx.pixels(solid), solid.getWidth(), solid.getHeight(), k);
                });
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s.dp(56), s.dp(56));
            p.setMargins(0, s.dp(4), s.dp(8), s.dp(4));
            row.addView(tile, p);
        }
        hs.addView(row);
        return hs;
    }

    private void use(int[] px, int width, int height, int which) {
        pattern = px;
        pw = width;
        ph = height;
        chosen = which;
        fill();
        draw();
    }

    /** Redraws off the UI thread; while one drawing runs, later changes are folded into the next one. */
    private void draw() {
        if (busy) { stale = true; return; }
        if (worker.isShutdown()) return;
        busy = true;
        byte[] area = mask.clone();
        int[] now = o.clone(), from = pattern;
        int width = pw, height = ph;
        worker.execute(() -> {
            int[] out = new int[w * h];
            fabric.render(area, from, width, height, now, out);
            ui.post(() -> {
                busy = false;
                dressed.setPixels(out, 0, w, 0, 0, w, h);
                Canvas c = new Canvas(preview);
                c.drawColor(0, PorterDuff.Mode.CLEAR);
                c.drawBitmap(picture, 0, 0, null);
                c.drawBitmap(dressed, 0, 0, null);
                view.invalidate();
                if (stale) { stale = false; draw(); }
            });
        });
    }

    private void remember(byte[] old) {
        undo.push(old);
        if (undo.size() > 12) undo.removeLast();
    }

    private void stepBack() {
        if (undo.isEmpty()) return;
        System.arraycopy(undo.pop(), 0, mask, 0, mask.length);
        draw();
    }

    private boolean brushing() { return tab == 0 && tool != TAP; }

    private void touch(int action, float x, float y) {
        if (brushing()) {
            if (above) y -= s.dp(56) / view.scale();
            fx = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL ? -1 : x;
            fy = y;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            downX = lx = x;
            downY = ly = y;
            moved = false;
            before = tab == 0 && tool != TAP ? mask.clone() : null;
            moveFrom = tab == 1 ? o.clone() : null;
            if (tool >= COLOR_ADD) target = photo[Math.max(0, Math.min(h - 1, (int) y)) * w + Math.max(0, Math.min(w - 1, (int) x))];
            if (before != null) brush(x, y, x, y);
            return;
        }
        if (action == MotionEvent.ACTION_CANCEL) {              // a second finger: take this touch back
            if (before != null) { System.arraycopy(before, 0, mask, 0, mask.length); draw(); }
            if (moveFrom != null) { System.arraycopy(moveFrom, 0, o, 0, o.length); draw(); }
            before = null;
            moveFrom = null;
            return;
        }
        if (Math.hypot(x - downX, y - downY) * view.scale() > s.dp(8)) moved = true;
        if (action == MotionEvent.ACTION_MOVE) {
            if (before != null) brush(lx, ly, x, y);
            else if (moveFrom != null) {
                o[Fabric.MOVE_X] = moveFrom[Fabric.MOVE_X] + Math.round(x - downX);
                o[Fabric.MOVE_Y] = moveFrom[Fabric.MOVE_Y] + Math.round(y - downY);
                draw();
            }
            lx = x;
            ly = y;
        } else if (action == MotionEvent.ACTION_UP) {
            if (before != null) remember(before);
            else if (tab == 0 && tool == TAP && !moved && x >= 0 && y >= 0 && x < w && y < h) {
                remember(mask.clone());
                fabric.select(mask, (int) x, (int) y, tolerance);
                draw();
            }
            before = null;
            moveFrom = null;
        }
    }

    private void brush(float x0, float y0, float x1, float y1) {
        float r = Math.max(1, s.dp(size) / 2f / view.scale());
        float length = (float) Math.hypot(x1 - x0, y1 - y0);
        int steps = 1 + (int) (length / Math.max(1, r / 3));
        boolean add = tool == PAINT || tool == COLOR_ADD;
        byte value = (byte) (add ? 255 : 0);
        for (int k = 0; k <= steps; k++) {
            float cx = x0 + (x1 - x0) * k / steps, cy = y0 + (y1 - y0) * k / steps;
            for (int y = Math.max(0, (int) (cy - r)); y <= Math.min(h - 1, (int) (cy + r)); y++)
                for (int x = Math.max(0, (int) (cx - r)); x <= Math.min(w - 1, (int) (cx + r)); x++)
                    if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r
                            && (tool < COLOR_ADD || Matte.distance(photo[y * w + x], target) <= sense)) mask[y * w + x] = value;
        }
        draw();
    }

    /** The brush circle and a magnifier, so the finger does not hide the edge. */
    private void overlay(Canvas c, Matrix m) {
        if (fx < 0 || !brushing()) return;
        float[] at = {fx, fy};
        m.mapPoints(at);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s.dp(2));
        p.setColor(tool == PAINT || tool == COLOR_ADD ? Ui.GREEN : 0xFFE0533F);
        int ring = p.getColor();
        float r = s.dp(size) / 2f;
        c.drawCircle(at[0], at[1], r, p);
        c.drawLine(at[0] - s.dp(5), at[1], at[0] + s.dp(5), at[1], p);
        c.drawLine(at[0], at[1] - s.dp(5), at[0], at[1] + s.dp(5), p);
        float big = s.dp(56), cx = at[0] < view.getWidth() / 2f ? view.getWidth() - big - s.dp(10) : big + s.dp(10), cy = big + s.dp(10);
        Path lens = new Path();
        lens.addCircle(cx, cy, big, Path.Direction.CW);
        c.save();
        c.clipPath(lens);
        c.drawColor(0xFFCCCCCC);
        float k = view.scale() * 2;
        c.translate(cx - fx * k, cy - fy * k);
        c.scale(k, k);
        c.drawBitmap(preview, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        c.restore();
        p.setColor(ring);
        c.drawCircle(cx, cy, r * 2, p);
        p.setColor(Color.WHITE);
        c.drawCircle(cx, cy, big, p);
    }

    /** The dressed cloth becomes its own layer on top; the photo underneath stays as it was. */
    private void keep() {
        Bitmap big = Fx.fitInside(layer.image, 1600).copy(Bitmap.Config.ARGB_8888, false);
        int bw = big.getWidth(), bh = big.getHeight();
        float k = bw / (float) w;
        // carry the chosen area over to the larger size
        int[] small = new int[w * h];
        for (int i = 0; i < small.length; i++) small[i] = (mask[i] & 255) << 24;
        int[] scaled = Fx.pixels(Bitmap.createScaledBitmap(Fx.of(small, w, h), bw, bh, true));
        byte[] area = new byte[bw * bh];
        int left = bw, top = bh, right = 0, bottom = 0;
        for (int y = 0; y < bh; y++)
            for (int x = 0; x < bw; x++) {
                int i = y * bw + x;
                area[i] = (byte) (scaled[i] >>> 24);
                if ((scaled[i] >>> 24) == 0) continue;
                left = Math.min(left, x); right = Math.max(right, x + 1);
                top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
            }
        if (right <= left) return;
        int[] now = o.clone();
        now[Fabric.MOVE_X] = Math.round(o[Fabric.MOVE_X] * k);
        now[Fabric.MOVE_Y] = Math.round(o[Fabric.MOVE_Y] * k);
        int[] out = new int[bw * bh];
        new Fabric(Fx.pixels(big), bw, bh).render(area, pattern, pw, ph, now, out);

        Layer piece = layer.copy();
        piece.image = Bitmap.createBitmap(Fx.of(out, bw, bh), left, top, right - left, bottom - top);
        piece.shadow = false;
        piece.reflection = false;
        piece.strokeWidth = 0;
        float ux = layer.w / bw, uy = layer.h / bh;
        piece.w = (right - left) * ux;
        piece.h = (bottom - top) * uy;
        float dx = ((left + right) / 2f - bw / 2f) * ux, dy = ((top + bottom) / 2f - bh / 2f) * uy;
        double turn = Math.toRadians(layer.angle);
        piece.cx = layer.cx + (float) (dx * Math.cos(turn) - dy * Math.sin(turn));
        piece.cy = layer.cy + (float) (dx * Math.sin(turn) + dy * Math.cos(turn));
        a.useSelection(layer, piece, null, null);
    }
}
