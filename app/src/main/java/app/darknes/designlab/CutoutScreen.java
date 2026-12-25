package app.darknes.designlab;

import android.graphics.*;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayDeque;

/** Background removal: model cut-out, edge refinement, brushes, magic wand and piece by piece eraser. */
final class CutoutScreen {
    static final int AUTO = 0, ERASE = 1, RESTORE = 2, MAGIC = 3, PIECE = 4, COLOR = 5;
    private static final int[] ORDER = {AUTO, COLOR, ERASE, RESTORE, MAGIC, PIECE};
    private static final String[] NAMES = {"Otomatik", "Fırça sil", "Geri getir", "Sihirli değnek", "Tek tek sil", "Renk sil"};
    private static final String[] ICONS = {"bg_ai", "erase", "draw", "enhance", "select", "drop"};
    private static final int[] BACKS = {0, 0xFF000000, 0xFFFFFFFF, 0xFF00B140};

    private final MainActivity a;
    private final Layer layer;
    private final Screen s;
    private final int w, h;
    private final int[] src;
    private int[] color;                 // src with cleaned edges
    private final byte[] original;       // alpha the picture came with
    private byte[] mask, shown;
    private final Bitmap picture, preview;
    private final BoardView view;
    private final ArrayDeque<byte[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private int mode, size = 40, hardness = 70, tolerance = 45, shift = 0, feather = 0, back = 0;
    private boolean busy;
    private int target, colorTolerance = 22;            // colour being erased
    private boolean picked;
    private boolean sameColor, above = true;
    private byte[] before;
    private float lx, ly, fx = -1, fy, downX, downY;
    private LinearLayout options;

    static void open(MainActivity a, Layer l, int mode) { new CutoutScreen(a, l, mode); }

    private CutoutScreen(MainActivity a, Layer l, int start) {
        this.a = a;
        layer = l;
        s = new Screen(a, "bg_ai", "Arka Plan Silici");
        picture = Fx.fitInside(l.image, 1800).copy(Bitmap.Config.ARGB_8888, false);
        w = picture.getWidth();
        h = picture.getHeight();
        src = Fx.pixels(picture);
        color = src.clone();
        original = new byte[w * h];
        for (int i = 0; i < src.length; i++) original[i] = (byte) (src[i] >>> 24);
        mask = original.clone();
        shown = mask;
        preview = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        paint(0, 0, w, h);
        view = new BoardView(a, preview);
        view.zoomable = true;
        view.margin = .94f;
        view.touch = this::touch;
        view.overlay = this::overlay;
        s.work.addView(view);

        LinearLayout bar = s.row();
        bar.addView(Ui.round(a, "undo", 38, Ui.CHIP, v -> history(undo, redo)));
        bar.addView(Ui.round(a, "redo", 38, Ui.CHIP, v -> history(redo, undo)));
        TextView hint = Ui.text(a, "İki parmakla yakınlaştır", 11);
        hint.setGravity(Gravity.CENTER);
        bar.addView(hint, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(Ui.round(a, "opacity", 38, Ui.CHIP, v -> {
            back = (back + 1) % BACKS.length;
            view.fill = BACKS[back];
            view.invalidate();
        }));
        bar.addView(Ui.round(a, "reset", 38, Ui.CHIP, v -> {
            remember();
            mask = original.clone();
            color = src.clone();
            refresh();
        }));
        s.controls.addView(bar);
        options = s.column();
        mode = start;
        s.controls.addView(tiles());
        s.controls.addView(options);
        fill();

        s.done = () -> {
            if (busy) return;
            a.replaceKeepingSize(layer, preview);
        };
        s.show();
        if (start == AUTO) auto();
    }

    private View tiles() {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = s.row();
        ImageView[] icons = new ImageView[NAMES.length];
        Runnable mark = () -> {
            for (int i = 0; i < icons.length; i++) {
                icons[i].setBackground(Ui.round(a, mode == i ? Ui.GREEN : Ui.CHIP, 16));
                if (mode == i) icons[i].setColorFilter(Color.WHITE);
                else icons[i].clearColorFilter();
            }
        };
        for (int i : ORDER) {
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            icons[i] = Ui.icon(a, ICONS[i]);
            icons[i].setPadding(s.dp(11), s.dp(11), s.dp(11), s.dp(11));
            cell.addView(icons[i], s.dp(44), s.dp(44));
            TextView t = Ui.text(a, NAMES[i], 11);
            t.setGravity(Gravity.CENTER);
            cell.addView(t);
            cell.setOnClickListener(v -> {
                mode = k;
                mark.run();
                fill();
                if (k == AUTO) auto();
            });
            r.addView(cell, s.dp(74), -2);
        }
        mark.run();
        hs.addView(r);
        hs.setPadding(0, s.dp(8), 0, s.dp(4));
        return hs;
    }

    private void fill() {
        options.removeAllViews();
        s.into = options;
        if (mode == ERASE || mode == RESTORE) {
            s.slider("Fırça boyutu", 4, 150, size, v -> size = v);
            s.slider("Sertlik", 0, 100, hardness, v -> hardness = v);
        } else if (mode == COLOR) {
            options.addView(s.text("Dairenin ortasını silmek istediğin renge koy ve gezdir. Yalnız o renk silinir.", 12));
            s.slider("Daire boyutu", 4, 150, size, v -> size = v);
            s.slider("Renk hassasiyeti", 2, 90, colorTolerance, v -> colorTolerance = v);
            s.chips(new String[]{sameColor ? "✓ Aynı rengi sil" : "Aynı rengi sil", above ? "✓ Daire parmağın üstünde" : "Daire parmağın üstünde"}, i -> {
                if (i == 0) sameColor = !sameColor;
                else above = !above;
                fill();
            });
        } else if (mode == MAGIC) {
            options.addView(s.text("Silmek istediğin renge dokun; bağlı alan silinir.", 12));
            s.slider("Tolerans", 5, 200, tolerance, v -> tolerance = v);
        } else if (mode == PIECE) {
            options.addView(s.text("Silmek istediğin parçaya dokun. Her dokunuş bir parçayı siler.", 12));
            s.chips(new String[]{"Kırıntıları temizle"}, i -> {
                remember();
                run(() -> Matte.despeckle(mask, w, h, .02f), this::refresh);
            });
        } else options.addView(s.text("Konu otomatik bulunur. Sonucu diğer araçlarla düzeltebilirsin.", 12));
        s.slider("Kenar daralt / genişlet", -8, 8, shift, v -> { shift = v; refresh(); });
        s.slider("Kenar yumuşatma", 0, 12, feather, v -> { feather = v; refresh(); });
    }

    /** Heavy work off the main thread; touches are ignored until it ends. */
    private void run(Runnable work, Runnable then) {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            work.run();
            a.runOnUiThread(() -> {
                busy = false;
                then.run();
            });
        }).start();
    }

    private void auto() {
        if (busy) return;
        Ai.mask(a, picture, confidence -> {
            remember();
            run(() -> {
                byte[] m = new byte[w * h];
                for (int i = 0; i < m.length; i++)
                    m[i] = (byte) Math.round(Math.max(0, Math.min(1, confidence[i])) * Matte.a(original[i]));
                Matte.refine(src, m, w, h);
                Matte.despeckle(m, w, h, .01f);
                color = Matte.decontaminate(src, m, w, h);
                mask = m;
            }, () -> { refresh(); a.toast("Arka plan silindi"); });
        }, reason -> {
            a.toast(reason + " Basit yöntem uygulandı.");
            remember();
            run(() -> {
                byte[] m = original.clone();
                Matte.fromBorder(src, m, w, h);
                Matte.refine(src, m, w, h);
                color = Matte.decontaminate(src, m, w, h);
                mask = m;
            }, this::refresh);
        });
    }

    private void remember() {
        undo.push(mask.clone());
        if (undo.size() > 12) undo.removeLast();
        redo.clear();
    }

    private void history(ArrayDeque<byte[]> from, ArrayDeque<byte[]> to) {
        if (from.isEmpty() || busy) return;
        to.push(mask.clone());
        revert(from.pop());
        refresh();
    }

    /** Goes back to an earlier mask; pixels that come back get their own colour again. */
    private void revert(byte[] to) {
        for (int i = 0; i < to.length; i++) if (Matte.a(to[i]) > Matte.a(mask[i])) color[i] = src[i];
        mask = to;
    }

    /** Takes the colour under the centre of the circle. */
    private void pickColor(float x, float y) {
        int px = (int) x, py = (int) y;
        if (px < 0 || py < 0 || px >= w || py >= h || Matte.a(original[py * w + px]) == 0) return;
        target = src[py * w + px] | 0xFF000000;
        picked = true;
    }

    private void wipe(float x, float y) {
        if (!picked) return;
        float r = radius();
        Matte.eraseColor(src, color, mask, w, h, x, y, r, target, colorTolerance);
        shown = mask;
        paint(Math.max(0, (int) (x - r)), Math.max(0, (int) (y - r)), Math.min(w, (int) (x + r) + 1), Math.min(h, (int) (y + r) + 1));
    }

    /** Rebuilds the preview with the edge settings applied. */
    private void refresh() {
        if (busy) return;
        if (shift == 0 && feather == 0) {
            shown = mask;
            paint(0, 0, w, h);
            view.invalidate();
            return;
        }
        int sh = shift, fe = feather;
        byte[] from = mask;
        byte[][] out = new byte[1][];
        run(() -> out[0] = Matte.edges(from, w, h, sh, fe), () -> {
            shown = out[0];
            paint(0, 0, w, h);
            view.invalidate();
            if (sh != shift || fe != feather) refresh();
        });
    }

    private void paint(int x0, int y0, int x1, int y1) {
        int bw = x1 - x0, bh = y1 - y0;
        if (bw <= 0 || bh <= 0) return;
        int[] px = new int[bw * bh];
        for (int y = 0; y < bh; y++)
            for (int x = 0; x < bw; x++) {
                int i = (y + y0) * w + x + x0;
                px[y * bw + x] = (color[i] & 0xFFFFFF) | (Matte.a(shown[i]) << 24);
            }
        preview.setPixels(px, 0, bw, x0, y0, bw, bh);
    }

    /** Brush radius in picture pixels: the same size on screen at any zoom. */
    private float radius() { return Math.max(1, Ui.dp(a, size) / 2f / view.scale()); }

    private void dab(float cx, float cy) {
        float r = radius(), hard = hardness / 100f * .95f;
        int x0 = Math.max(0, (int) (cx - r)), y0 = Math.max(0, (int) (cy - r));
        int x1 = Math.min(w, (int) (cx + r) + 1), y1 = Math.min(h, (int) (cy + r) + 1);
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                float d = (float) Math.hypot(x - cx, y - cy) / r;
                if (d > 1) continue;
                float k = d <= hard ? 1 : (1 - d) / (1 - hard);
                int i = y * w + x, v = Matte.a(mask[i]);
                if (mode == ERASE) mask[i] = (byte) Math.min(v, Math.round(255 * (1 - k)));
                else {
                    mask[i] = (byte) Math.max(v, Math.round(Matte.a(original[i]) * k));
                    color[i] = src[i];
                }
            }
        shown = mask;
        paint(x0, y0, x1, y1);
    }

    private void touch(int action, float x, float y) {
        if (busy) return;
        if (mode == COLOR && above) y -= s.dp(64) / view.scale();
        fx = x;
        fy = y;
        boolean brush = mode == ERASE || mode == RESTORE || mode == COLOR;
        if (action == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            lx = x;
            ly = y;
            before = brush ? mask.clone() : null;
            if (mode == COLOR) {
                if (!sameColor || !picked) pickColor(x, y);
                wipe(x, y);
            } else if (brush) dab(x, y);
        } else if (action == MotionEvent.ACTION_MOVE && brush) {
            float length = (float) Math.hypot(x - lx, y - ly), step = Math.max(1, radius() / 4);
            if (length < step) return;
            for (float t = step; t <= length; t += step) {
                float px = lx + (x - lx) * t / length, py = ly + (y - ly) * t / length;
                if (mode == COLOR) wipe(px, py);
                else dab(px, py);
            }
            lx = x;
            ly = y;
        } else if (action == MotionEvent.ACTION_UP) {
            fx = -1;
            if (brush && before != null) {
                undo.push(before);
                if (undo.size() > 12) undo.removeLast();
                redo.clear();
                refresh();
            } else if ((mode == MAGIC || mode == PIECE) && Math.hypot(x - downX, y - downY) * view.scale() < Ui.dp(a, 14)) {
                int px = (int) x, py = (int) y, m = mode, tol = tolerance;
                remember();
                run(() -> {
                    if (m == MAGIC) Matte.magic(src, mask, w, h, px, py, tol);
                    else Matte.erasePiece(mask, w, h, px, py);
                }, this::refresh);
            }
            before = null;
        } else if (action == MotionEvent.ACTION_CANCEL) {      // a second finger: take the dab back
            fx = -1;
            if (before != null) {
                revert(before);
                before = null;
                refresh();
            }
        }
    }

    /** Brush outline and a magnifier so the finger does not hide the edge. */
    private void overlay(Canvas c, Matrix m) {
        if (fx < 0 || mode != ERASE && mode != RESTORE && mode != COLOR) return;
        float[] at = {fx, fy};
        m.mapPoints(at);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s.dp(2));
        p.setColor(mode == RESTORE ? Ui.GREEN : 0xFFE0533F);
        float r = radius() * view.scale();
        c.drawCircle(at[0], at[1], r, p);
        if (mode == COLOR) {                              // centre mark and the colour being erased
            c.drawLine(at[0] - s.dp(5), at[1], at[0] + s.dp(5), at[1], p);
            c.drawLine(at[0], at[1] - s.dp(5), at[0], at[1] + s.dp(5), p);
            if (picked) {
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(target);
                c.drawCircle(at[0], at[1] - r - s.dp(16), s.dp(10), dot);
                p.setColor(Color.WHITE);
                c.drawCircle(at[0], at[1] - r - s.dp(16), s.dp(10), p);
                p.setColor(0xFFE0533F);
            }
        }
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
        c.drawCircle(cx, cy, r * 2, p);
        p.setColor(Color.WHITE);
        c.drawCircle(cx, cy, big, p);
    }
}
