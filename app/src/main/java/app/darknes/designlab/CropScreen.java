package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Crop and perspective: opens when a picture is chosen, and from the Crop tool. */
final class CropScreen {
    private final MainActivity a;
    private final Consumer<Bitmap> done;
    private Bitmap bitmap;
    private final Bitmap first;
    private final Dialog dialog;
    private final BoardView view;
    private final LinearLayout panel;
    private final ImageView result;
    private final LinearLayout resultCard;
    private boolean perspective, locked, pale, resultShown = true;
    private int scrolled;                   // where the row of shapes was left
    private final RectF crop = new RectF();
    private float ratio;
    private final PointF[] corner = new PointF[4];
    @SuppressWarnings("unchecked")
    private final ArrayList<PointF>[] extra = new ArrayList[]{new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()};
    private final ArrayList<Integer> added = new ArrayList<>();
    private int shape, look;
    private int heldX, heldY;                 // which sides of the crop box move
    private PointF held;
    private boolean moving;
    private float lastX, lastY;
    private TextView points;

    private static final float[] RATIOS = {1, 16f / 9, 4f / 3, 3f / 2, 9f / 16, 3f / 4, 2f / 3, 4f / 6, 6f / 8};
    private static final String[] RATIO_NAMES = {"1:1", "16:9", "4:3", "3:2", "9:16", "3:4", "2:3", "4:6", "6:8"};
    private static final String[] SHAPES = {"Otomatik", "A4", "Mektup", "Kare", "4:3", "16:9", "Kimlik kartı"};
    private static final float[] SIDES = {0, 1.4142f, 1.2941f, 1, 4f / 3, 16f / 9, 1.586f};   // long side / short side
    private static final String[] LOOKS = {"Orijinal", "Temiz kağıt", "Gri", "Siyah beyaz"};

    static void open(MainActivity a, Bitmap b, Consumer<Bitmap> done) { new CropScreen(a, b, done); }

    private int dp(float v) { return Ui.dp(a, v); }

    private CropScreen(MainActivity a, Bitmap b, Consumer<Bitmap> done) {
        this.a = a;
        this.done = done;
        bitmap = b.getConfig() == Bitmap.Config.ARGB_8888 ? b : b.copy(Bitmap.Config.ARGB_8888, false);
        first = bitmap;
        dialog = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(TextUi.GROUND);

        LinearLayout head = Ui.row(a);
        head.setPadding(dp(12), dp(8), dp(12), dp(8));
        ImageView mark = square("crop", () -> {});
        mark.setBackground(Ui.round(a, TextUi.PICK, 20));
        head.addView(mark, dp(40), dp(40));
        TextView title = label("Kırp", 22, TextUi.INK, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.leftMargin = dp(12);
        head.addView(title, tp);
        ImageView closer = square("zoom", () -> {});
        closer.setBackground(Ui.round(a, TextUi.TILE, 20));
        head.addView(closer, dp(40), dp(40));
        root.addView(head);

        FrameLayout stage = new FrameLayout(a);
        view = new BoardView(a, bitmap);
        view.zoomable = true;
        view.margin = .9f;
        view.fill = TextUi.GROUND;
        view.overlay = this::overlay;
        view.touch = this::touch;
        closer.setOnClickListener(v -> view.zoomStep());
        stage.addView(view);
        resultCard = Ui.column(a);
        resultCard.setBackground(Ui.round(a, TextUi.PAPER, 14));
        resultCard.setElevation(dp(5));
        resultCard.setPadding(dp(6), dp(2), dp(6), dp(6));
        TextView close = label("Sonuç   ✕", 12, TextUi.DEEP, true);
        close.setPadding(dp(4), dp(8), dp(4), dp(8));
        close.setOnClickListener(v -> { resultShown = false; showResult(); });
        resultCard.addView(close);
        result = new ImageView(a);
        result.setAdjustViewBounds(true);
        result.setMaxWidth(dp(96));
        result.setMaxHeight(dp(150));
        resultCard.addView(result);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        rp.setMargins(dp(10), dp(6), 0, 0);
        stage.addView(resultCard, rp);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout sheet = Ui.column(a);
        GradientDrawable ground = Ui.round(a, TextUi.PAPER, 0);
        float r = dp(24);
        ground.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(ground);
        sheet.setPadding(0, dp(10), 0, dp(10));
        LinearLayout tabs = Ui.row(a);
        tabs.setBackground(Ui.border(a, TextUi.PAPER, 20));
        tabs.setClipToOutline(true);
        LinearLayout[] tab = new LinearLayout[2];
        for (int i = 0; i < 2; i++) {
            final int k = i;
            tab[i] = Ui.row(a);
            tab[i].setGravity(Gravity.CENTER);
            ImageView sign = Ui.icon(a, i == 0 ? "crop" : "perspective");
            sign.setColorFilter(TextUi.INK);
            tab[i].addView(sign, dp(18), dp(18));
            TextView t = label(i == 0 ? "Kırp" : "Perspektif", 14, TextUi.INK, true);
            t.setPadding(dp(10), 0, 0, 0);
            tab[i].addView(t);
            tab[i].setOnClickListener(v -> {
                perspective = k == 1;
                for (int j = 0; j < 2; j++) tab[j].setBackgroundColor(j == k ? TextUi.PICK : 0);
                fill();
            });
            tabs.addView(tab[i], new LinearLayout.LayoutParams(0, -1, 1));
        }
        tab[0].setBackgroundColor(TextUi.PICK);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, dp(40));
        tl.setMargins(dp(16), 0, dp(16), 0);
        sheet.addView(tabs, tl);
        panel = Ui.column(a);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(panel);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, dp(perspectiveHeight())));

        LinearLayout foot = Ui.row(a);
        foot.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView cancel = label("İptal", 14, TextUi.DEEP, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(v -> dialog.dismiss());
        foot.addView(cancel, dp(80), dp(40));
        TextView ok = label("Bitti", 14, Color.WHITE, true);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Ui.round(a, TextUi.DEEP, 20));
        ok.setOnClickListener(v -> finish());
        foot.addView(ok, dp(76), dp(40));
        foot.setPadding(0, 0, dp(12), 0);
        sheet.addView(foot);
        root.addView(sheet);

        whole();
        fill();
        dialog.setContentView(root);
        Press.watch(dialog.getWindow());
        Press.show(dialog);
        Window w = dialog.getWindow();
        w.setStatusBarColor(TextUi.GROUND);
        w.setLayout(-1, -1);
    }

    private int perspectiveHeight() { return 176; }

    private TextView label(String s, float size, int colour, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colour);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private ImageView square(String icon, Runnable run) {
        ImageView i = Ui.icon(a, icon);
        i.setColorFilter(TextUi.INK);
        i.setPadding(dp(11), dp(11), dp(11), dp(11));
        i.setBackground(Ui.round(a, TextUi.PAPER, 14));
        i.setOnClickListener(v -> run.run());
        return i;
    }

    /** The box and the four corners back to the whole picture. */
    private void whole() {
        float w = bitmap.getWidth(), h = bitmap.getHeight();
        crop.set(0, 0, w, h);
        float[] q = {0, 0, w, 0, w, h, 0, h};
        for (int i = 0; i < 4; i++) {
            corner[i] = new PointF(q[2 * i], q[2 * i + 1]);
            extra[i].clear();
        }
        added.clear();
        view.invalidate();
    }

    // ---------- the two panels ----------

    private void fill() {
        panel.removeAllViews();
        LinearLayout buttons = Ui.row(a);
        if (!perspective) {
            HorizontalScrollView hs = new HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setClipToPadding(false);
            hs.setPadding(dp(8), 0, dp(8), 0);
            LinearLayout r = Ui.row(a);
            for (int i = 0; i < RATIOS.length; i++) {
                final int k = i;
                LinearLayout cell = Ui.column(a);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                boolean on = locked && Math.abs(ratio - RATIOS[i]) < .001f;
                cell.setBackground(Ui.round(a, on ? TextUi.PICK : TextUi.SOFT, 12));
                FrameLayout frame = new FrameLayout(a);
                View drawing = new View(a);
                GradientDrawable box = Ui.round(a, 0, 1);
                box.setStroke(dp(1.5f), Theme.tint(0xFF3B423D));
                drawing.setBackground(box);
                float of = RATIOS[i];
                frame.addView(drawing, new FrameLayout.LayoutParams(dp(of >= 1 ? 27 : 27 * of), dp(of >= 1 ? 27 / of : 27), Gravity.CENTER));
                cell.addView(frame, new LinearLayout.LayoutParams(-1, dp(36)));
                TextView t = label(RATIO_NAMES[i], 11, TextUi.INK, true);
                t.setGravity(Gravity.CENTER);
                cell.addView(t);
                cell.setOnClickListener(v -> {
                    boolean again = locked && Math.abs(ratio - RATIOS[k]) < .001f;     // a second tap frees the shape
                    ratio = again ? 0 : RATIOS[k];
                    locked = !again;
                    if (locked) fit(ratio);
                    scrolled = hs.getScrollX();
                    fill();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(56), dp(56));
                lp.rightMargin = dp(6);
                r.addView(cell, lp);
            }
            hs.addView(r);
            hs.post(() -> hs.scrollTo(scrolled, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(14);
            panel.addView(hs, lp);
            icon(buttons, "turn_left", false, () -> turn(-90, 1));
            icon(buttons, "turn_right", false, () -> turn(90, 1));
            icon(buttons, "expand", false, this::whole);
            icon(buttons, "keep", locked, () -> {
                locked = !locked;
                ratio = locked ? crop.width() / crop.height() : 0;
                scrolled = hs.getScrollX();
                fill();
            });
            icon(buttons, "contrast", pale, () -> {      // dark or white frame, whichever shows on this picture
                pale = !pale;
                fill();
            });
            icon(buttons, "mirror_h", false, () -> turn(0, -1));
            icon(buttons, "mirror_v", false, () -> turn(180, -1));
        } else {
            TextView hint = label("4 köşeyi kâğıdın köşelerine sürükle. Bükük kenar için kenara veya +'ya dokun, noktayı sürükle.", 12, TextUi.GREY, false);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.topMargin = dp(8);
            hp.leftMargin = hp.rightMargin = dp(16);
            panel.addView(hint, hp);
            chips("Şekil", SHAPES, shape, i -> { shape = i; fill(); });
            chips("Görünüm", LOOKS, look, i -> { look = i; fill(); });
            icon(buttons, "wand", false, this::detect);
            icon(buttons, "minus", false, this::removePoint);
            points = label((4 + added.size()) + " nokta", 13, TextUi.INK, true);
            points.setGravity(Gravity.CENTER);
            points.setBackground(Ui.round(a, TextUi.PICK, 14));
            buttons.addView(points, new LinearLayout.LayoutParams(dp(84), dp(44)));
            icon(buttons, "plus", false, this::addPoint);
            icon(buttons, "expand", false, this::whole);
            icon(buttons, "reset", false, () -> { shape = 0; look = 0; resultShown = true; whole(); fill(); });
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(8);
        bp.leftMargin = bp.rightMargin = dp(perspective ? 12 : 14);
        panel.addView(buttons, bp);
        showResult();
        view.invalidate();
    }

    private void chips(String name, String[] names, int now, java.util.function.IntConsumer pick) {
        LinearLayout line = Ui.row(a);
        TextView head = label(name, 12, TextUi.DEEP, true);
        line.addView(head, dp(66), -2);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = Ui.row(a);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = label(names[i], 12, TextUi.INK, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(14), 0, dp(14), 0);
            t.setBackground(i == now ? Ui.round(a, TextUi.PICK, 12) : Ui.border(a, TextUi.PAPER, 12));
            t.setOnClickListener(v -> pick.accept(k));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(34));
            lp.rightMargin = dp(6);
            r.addView(t, lp);
        }
        hs.addView(r);
        line.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        lp.leftMargin = dp(16);
        panel.addView(line, lp);
    }

    private void slot(LinearLayout row, View v) {
        FrameLayout cell = new FrameLayout(a);
        cell.addView(v, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER));
        row.addView(cell, new LinearLayout.LayoutParams(0, dp(42), 1));
    }

    private void icon(LinearLayout row, String name, boolean on, Runnable run) {
        ImageView i = square(name, run);
        i.setPadding(dp(10), dp(10), dp(10), dp(10));
        i.setBackground(Ui.round(a, on ? TextUi.PICK : TextUi.SOFT, 20));
        slot(row, i);
    }

    /** Turns the picture by a quarter or half turn; mirror -1 flips it left to right first. */
    private void turn(int degrees, int mirror) {
        Matrix m = new Matrix();
        m.postScale(mirror, 1);
        m.postRotate(degrees);
        bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
        view.bitmap = bitmap;
        whole();
        if (locked && ratio > 0) fit(ratio);
    }

    /** The largest box of this shape, in the middle. */
    private void fit(float shape) {
        float w = bitmap.getWidth(), h = bitmap.getHeight(), bw = w, bh = h;
        if (w / h > shape) bw = h * shape;
        else bh = w / shape;
        crop.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
        view.invalidate();
    }

    // ---------- drawing and fingers ----------

    private ArrayList<PointF> outline() {
        ArrayList<PointF> all = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            all.add(corner[i]);
            all.addAll(extra[i]);
        }
        return all;
    }

    private void overlay(Canvas c, Matrix m) {
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(dp(2.5f));
        line.setColor(pale ? Color.WHITE : TextUi.DEEP);
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(TextUi.DEEP);
        Paint rim = new Paint(line);
        rim.setColor(Color.WHITE);
        rim.setStrokeWidth(dp(2));
        Paint shade = new Paint();
        shade.setColor(0x80000000);
        RectF all = new RectF(0, 0, bitmap.getWidth(), bitmap.getHeight());
        m.mapRect(all);
        Path inside = new Path();
        ArrayList<float[]> dots = new ArrayList<>();
        if (!perspective) {
            RectF q = new RectF(crop);
            m.mapRect(q);
            inside.addRect(q, Path.Direction.CW);
            Paint thin = new Paint(line);
            thin.setStrokeWidth(dp(1));
            for (int i = 1; i < 3; i++) {
                c.drawLine(q.left + q.width() * i / 3, q.top, q.left + q.width() * i / 3, q.bottom, thin);
                c.drawLine(q.left, q.top + q.height() * i / 3, q.right, q.top + q.height() * i / 3, thin);
            }
            for (float x : new float[]{q.left, q.centerX(), q.right})
                for (float y : new float[]{q.top, q.centerY(), q.bottom})
                    if (x != q.centerX() || y != q.centerY()) dots.add(new float[]{x, y, x != q.centerX() && y != q.centerY() ? 10 : 7});
        } else {
            boolean started = false;
            for (PointF p : outline()) {
                float[] at = {p.x, p.y};
                m.mapPoints(at);
                if (started) inside.lineTo(at[0], at[1]);
                else inside.moveTo(at[0], at[1]);
                started = true;
                boolean isCorner = p == corner[0] || p == corner[1] || p == corner[2] || p == corner[3];
                dots.add(new float[]{at[0], at[1], isCorner ? 14 : 9});
            }
            inside.close();
        }
        c.save();
        c.clipOutPath(inside);
        c.drawRect(all, shade);
        c.restore();
        c.drawPath(inside, line);
        for (float[] d : dots) {
            c.drawCircle(d[0], d[1], dp(d[2]), dot);
            c.drawCircle(d[0], d[1], dp(d[2]), rim);
        }
    }

    private static float clamp(float v, float low, float high) { return Math.max(low, Math.min(high, v)); }

    private void touch(int action, float x, float y) {
        float w = bitmap.getWidth(), h = bitmap.getHeight(), reach = dp(28) / view.scale();
        if (action == MotionEvent.ACTION_DOWN) {
            lastX = x;
            lastY = y;
            held = null;
            moving = false;
            heldX = heldY = 0;
            if (!perspective) {
                heldX = Math.abs(x - crop.left) < reach ? -1 : Math.abs(x - crop.right) < reach ? 1 : 0;
                heldY = Math.abs(y - crop.top) < reach ? -1 : Math.abs(y - crop.bottom) < reach ? 1 : 0;
                if (heldX != 0 && heldY == 0 && (y < crop.top - reach || y > crop.bottom + reach)) heldX = 0;
                if (heldY != 0 && heldX == 0 && (x < crop.left - reach || x > crop.right + reach)) heldY = 0;
                moving = heldX == 0 && heldY == 0 && crop.contains(x, y);
            } else {
                float best = reach;
                for (PointF p : outline()) {
                    float d = (float) Math.hypot(x - p.x, y - p.y);
                    if (d < best) { best = d; held = p; }
                }
                if (held == null) {                       // a tap on an edge puts a new point there
                    int edge = -1;
                    float near = reach * .7f;
                    for (int i = 0; i < 4; i++) {
                        float d = distance(x, y, corner[i], corner[(i + 1) % 4]);
                        if (d < near) { near = d; edge = i; }
                    }
                    if (edge >= 0) held = insert(edge, new PointF(x, y));
                }
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            float dx = x - lastX, dy = y - lastY;
            if (held != null) held.set(clamp(held.x + dx, 0, w), clamp(held.y + dy, 0, h));      // moves with the finger, not under it
            else if (moving) crop.offset(clamp(dx, -crop.left, w - crop.right), clamp(dy, -crop.top, h - crop.bottom));
            else if (heldX != 0 || heldY != 0) resize(x, y);
            lastX = x;
            lastY = y;
        } else if (action == MotionEvent.ACTION_UP) showResult();
        view.invalidate();
    }

    private void resize(float x, float y) {
        float w = bitmap.getWidth(), h = bitmap.getHeight(), least = Math.min(32, Math.min(w, h));
        RectF r = new RectF(crop);
        if (heldX < 0) r.left = clamp(x, 0, r.right - least);
        if (heldX > 0) r.right = clamp(x, r.left + least, w);
        if (heldY < 0) r.top = clamp(y, 0, r.bottom - least);
        if (heldY > 0) r.bottom = clamp(y, r.top + least, h);
        if (locked && ratio > 0) {
            float ax = heldX < 0 ? crop.right : heldX > 0 ? crop.left : crop.centerX();
            float ay = heldY < 0 ? crop.bottom : heldY > 0 ? crop.top : crop.centerY();
            float bw = heldX == 0 ? r.height() * ratio : r.width();
            float bh = bw / ratio;
            float wide = heldX < 0 ? ax : heldX > 0 ? w - ax : 2 * Math.min(ax, w - ax);
            float tall = heldY < 0 ? ay : heldY > 0 ? h - ay : 2 * Math.min(ay, h - ay);
            float k = Math.min(1, Math.min(wide / bw, tall / bh));
            bw *= k;
            bh *= k;
            float left = heldX < 0 ? ax - bw : heldX > 0 ? ax : ax - bw / 2;
            float top = heldY < 0 ? ay - bh : heldY > 0 ? ay : ay - bh / 2;
            r.set(left, top, left + bw, top + bh);
        }
        crop.set(r);
    }

    // ---------- the bent edges ----------

    private static float along(PointF p, PointF from, PointF to) {
        float dx = to.x - from.x, dy = to.y - from.y, len = dx * dx + dy * dy;
        return len == 0 ? 0 : ((p.x - from.x) * dx + (p.y - from.y) * dy) / len;
    }

    private static float distance(float x, float y, PointF from, PointF to) {
        float t = clamp(along(new PointF(x, y), from, to), 0, 1);
        return (float) Math.hypot(x - from.x - (to.x - from.x) * t, y - from.y - (to.y - from.y) * t);
    }

    private PointF insert(int edge, PointF p) {
        PointF from = corner[edge], to = corner[(edge + 1) % 4];
        int at = 0;
        while (at < extra[edge].size() && along(extra[edge].get(at), from, to) < along(p, from, to)) at++;
        extra[edge].add(at, p);
        added.add(edge);
        if (points != null) points.setText((4 + added.size()) + " nokta");
        return p;
    }

    private void addPoint() {
        if (added.size() >= 12) return;
        int edge = 0;
        float most = 0;
        for (int i = 0; i < 4; i++) {
            float len = (float) Math.hypot(corner[(i + 1) % 4].x - corner[i].x, corner[(i + 1) % 4].y - corner[i].y) / (extra[i].size() + 1);
            if (len > most) { most = len; edge = i; }
        }
        PointF from = corner[edge], to = corner[(edge + 1) % 4];
        float t = extra[edge].isEmpty() ? .5f : (1 + clamp(along(extra[edge].get(extra[edge].size() - 1), from, to), 0, 1)) / 2;
        insert(edge, new PointF(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t));
        view.invalidate();
        showResult();
    }

    private void removePoint() {
        if (added.isEmpty()) return;
        int edge = added.remove(added.size() - 1);
        extra[edge].remove(extra[edge].size() - 1);
        points.setText((4 + added.size()) + " nokta");
        view.invalidate();
        showResult();
    }

    /** How far one edge leaves the straight line at parameter t. */
    private void bend(int edge, float t, float[] out) {
        PointF from = corner[edge], to = corner[(edge + 1) % 4];
        float t0 = 0, x0 = 0, y0 = 0;
        for (int i = 0; i <= extra[edge].size(); i++) {
            float t1 = 1, x1 = 0, y1 = 0;
            if (i < extra[edge].size()) {
                PointF p = extra[edge].get(i);
                t1 = clamp(along(p, from, to), .02f, .98f);
                x1 = p.x - (from.x + (to.x - from.x) * t1);
                y1 = p.y - (from.y + (to.y - from.y) * t1);
            }
            if (t <= t1 || i == extra[edge].size()) {
                float k = t1 > t0 ? clamp((t - t0) / (t1 - t0), 0, 1) : 0;
                out[0] = x0 + (x1 - x0) * k;
                out[1] = y0 + (y1 - y0) * k;
                return;
            }
            t0 = t1;
            x0 = x1;
            y0 = y1;
        }
    }

    /** Four corners from what differs from the colour around the border. */
    private void detect() {
        float k = Math.min(1, 320f / Math.max(bitmap.getWidth(), bitmap.getHeight()));
        Bitmap small = Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(bitmap.getWidth() * k)), Math.max(1, Math.round(bitmap.getHeight() * k)), true);
        int w = small.getWidth(), h = small.getHeight();
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        long r = 0, g = 0, b = 0, n = 0;
        for (int i = 0; i < px.length; i++) {
            int x = i % w, y = i / w;
            if (x > 1 && x < w - 2 && y > 1 && y < h - 2) continue;
            r += Color.red(px[i]);
            g += Color.green(px[i]);
            b += Color.blue(px[i]);
            n++;
        }
        r /= n;
        g /= n;
        b /= n;
        float[] best = {Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE};
        PointF[] found = new PointF[4];
        int count = 0;
        for (int i = 0; i < px.length; i++) {
            if (Math.abs(Color.red(px[i]) - r) + Math.abs(Color.green(px[i]) - g) + Math.abs(Color.blue(px[i]) - b) < 70) continue;
            int x = i % w, y = i / w;
            count++;
            if (x + y < best[0]) { best[0] = x + y; found[0] = new PointF(x, y); }
            if (x - y > best[1]) { best[1] = x - y; found[1] = new PointF(x, y); }
            if (x + y > best[2]) { best[2] = x + y; found[2] = new PointF(x, y); }
            if (x - y < best[3]) { best[3] = x - y; found[3] = new PointF(x, y); }
        }
        if (count < w * h / 12) { a.toast("Kenarlar ayırt edilemedi, köşeleri elle sürükle"); return; }
        whole();
        for (int i = 0; i < 4; i++) corner[i].set(found[i].x / k, found[i].y / k);
        points.setText("4 nokta");
        view.invalidate();
        showResult();
    }

    // ---------- the result ----------

    private Bitmap flatten(int longest) {
        float top = length(0), right = length(1), bottom = length(2), left = length(3);
        float w = Math.max(16, Math.max(top, bottom)), h = Math.max(16, Math.max(left, right));
        if (shape > 0) {
            float side = SIDES[shape];
            if (w >= h) h = w / side;
            else w = h / side;
        }
        float k = Math.min(1, longest / Math.max(w, h));
        int ow = Math.max(16, Math.round(w * k)), oh = Math.max(16, Math.round(h * k));
        Matrix m = new Matrix();
        float[] unit = {0, 0, 1, 0, 1, 1, 0, 1}, quad = new float[8];
        for (int i = 0; i < 4; i++) { quad[2 * i] = corner[i].x; quad[2 * i + 1] = corner[i].y; }
        if (!m.setPolyToPoly(unit, 0, quad, 0, 4)) return null;
        int n = 48;
        float[] verts = new float[(n + 1) * (n + 1) * 2], texs = new float[verts.length];
        float[] p = new float[2], t = new float[2], rr = new float[2], bb = new float[2], l = new float[2];
        for (int j = 0, at = 0; j <= n; j++)
            for (int i = 0; i <= n; i++, at += 2) {
                float u = i / (float) n, v = j / (float) n;
                p[0] = u;
                p[1] = v;
                m.mapPoints(p);
                bend(0, u, t);
                bend(1, v, rr);
                bend(2, 1 - u, bb);
                bend(3, 1 - v, l);
                texs[at] = p[0] + (1 - v) * t[0] + v * bb[0] + (1 - u) * l[0] + u * rr[0];
                texs[at + 1] = p[1] + (1 - v) * t[1] + v * bb[1] + (1 - u) * l[1] + u * rr[1];
                verts[at] = u * ow;
                verts[at + 1] = v * oh;
            }
        short[] order = new short[n * n * 6];
        for (int j = 0, at = 0; j < n; j++)
            for (int i = 0; i < n; i++) {
                short q = (short) (j * (n + 1) + i);
                for (int step : new int[]{0, 1, n + 1, 1, n + 2, n + 1}) order[at++] = (short) (q + step);
            }
        Bitmap out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        paint.setShader(new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(out).drawVertices(Canvas.VertexMode.TRIANGLES, verts.length, verts, 0, texs, 0, null, 0, order, 0, order.length, paint);
        look(out);
        return out;
    }

    private float length(int edge) {
        float sum = 0;
        PointF from = corner[edge];
        for (PointF p : extra[edge]) {
            sum += Math.hypot(p.x - from.x, p.y - from.y);
            from = p;
        }
        PointF to = corner[(edge + 1) % 4];
        return sum + (float) Math.hypot(to.x - from.x, to.y - from.y);
    }

    /** Clean paper evens out the light, grey drops colour, black and white keeps only ink. */
    private void look(Bitmap out) {
        if (look == 0) return;
        int w = out.getWidth(), h = out.getHeight();
        int[] px = new int[w * h];
        out.getPixels(px, 0, w, 0, 0, w, h);
        long[] sum = new long[(w + 1) * (h + 1)];
        for (int y = 0; y < h; y++) {
            long line = 0;
            for (int x = 0; x < w; x++) {
                int c = px[y * w + x];
                line += (Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10;
                sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + line;
            }
        }
        int reach = Math.max(8, Math.max(w, h) / 24);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int i = y * w + x, c = px[i];
                int grey = (Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10;
                if (look == 2) { px[i] = Color.argb(Color.alpha(c), grey, grey, grey); continue; }
                int x0 = Math.max(0, x - reach), x1 = Math.min(w, x + reach + 1), y0 = Math.max(0, y - reach), y1 = Math.min(h, y + reach + 1);
                float around = (sum[y1 * (w + 1) + x1] - sum[y0 * (w + 1) + x1] - sum[y1 * (w + 1) + x0] + sum[y0 * (w + 1) + x0])
                        / (float) ((x1 - x0) * (y1 - y0));
                if (look == 3) {
                    int v = grey < around * .88f ? 0 : 255;
                    px[i] = Color.argb(Color.alpha(c), v, v, v);
                } else {
                    float k = 245 / Math.max(60, around);
                    px[i] = Color.argb(Color.alpha(c), Math.min(255, (int) (Color.red(c) * k)), Math.min(255, (int) (Color.green(c) * k)),
                            Math.min(255, (int) (Color.blue(c) * k)));
                }
            }
        out.setPixels(px, 0, w, 0, 0, w, h);
    }

    private void showResult() {
        Bitmap small = perspective && resultShown ? flatten(320) : null;
        resultCard.setVisibility(small == null ? View.GONE : View.VISIBLE);
        if (small != null) result.setImageBitmap(small);
    }

    private void finish() {
        Bitmap out;
        if (perspective) {
            out = flatten(2048);
            if (out == null) { a.toast("Köşeler geçerli bir alan oluşturmuyor"); return; }
        } else {
            int x = Math.max(0, Math.round(crop.left)), y = Math.max(0, Math.round(crop.top));
            out = Bitmap.createBitmap(bitmap, x, y,
                    Math.max(1, Math.min(Math.round(crop.width()), bitmap.getWidth() - x)),
                    Math.max(1, Math.min(Math.round(crop.height()), bitmap.getHeight() - y)));
        }
        dialog.dismiss();
        done.accept(out);
    }
}
