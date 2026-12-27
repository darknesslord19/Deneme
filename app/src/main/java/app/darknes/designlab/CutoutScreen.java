package app.darknes.designlab;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayDeque;

/** Background removal: model cut-out, edge refinement, brushes, magic wand and piece by piece eraser. */
final class CutoutScreen {
    static final int AUTO = 0, ERASE = 1, RESTORE = 2, MAGIC = 3, PIECE = 4, COLOR = 5;
    private static final int[] ORDER = {AUTO, COLOR, ERASE, RESTORE, MAGIC, PIECE};
    private static final String[] NAMES = {"Otomatik", "Fırça sil", "Geri getir", "Sihirli değnek", "Tek tek sil", "Renk sil"};
    private static final String[] ICONS = {"bg_ai", "erase", "draw", "wand", "select", "drop"};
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
    private boolean sameColor;
    private byte[] before;
    private float lx, ly, fx = -1, fy, downX, downY;
    private LinearLayout options;
    private TextView edgeButton;
    private LinearLayout grounds;
    private boolean edgeOpen;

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
        view.margin = .9f;
        view.touch = this::touch;
        view.overlay = this::overlay;
        view.brush = () -> mode == ERASE || mode == RESTORE || mode == COLOR ? Ui.dp(a, size) / 2f : 0f;
        s.work.addView(view);
        floating();
        mode = start;

        LinearLayout sheet = s.column();
        GradientDrawable ground = Ui.round(a, TextUi.PAPER, 0);
        float r = s.dp(24);
        ground.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(ground);
        sheet.setPadding(s.dp(12), s.dp(10), s.dp(12), s.dp(10));
        sheet.addView(tiles(), -1, s.dp(72));
        options = s.column();
        options.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(10));
        ScrollView card = new ScrollView(a);
        card.setBackground(Ui.round(a, TextUi.TILE, 18));
        card.setClipToOutline(true);
        card.addView(options);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
        cp.setMargins(0, s.dp(10), 0, s.dp(10));
        sheet.addView(card, cp);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, s.dp(40));     // under the tools, never over the picture
        gp.bottomMargin = s.dp(8);
        sheet.addView(grounds, gp);
        LinearLayout foot = s.row();
        edgeButton = wide("Kenar ayarları  ›", () -> {
            edgeOpen = !edgeOpen;
            fill();
        });
        foot.addView(edgeButton, new LinearLayout.LayoutParams(0, s.dp(46), 1));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, s.dp(46));
        rp.leftMargin = s.dp(8);
        foot.addView(wide("Sıfırla", () -> {
            if (busy) return;
            remember();
            mask = original.clone();
            color = src.clone();
            refresh();
        }), rp);
        sheet.addView(foot);
        fill();
        s.studio("Arka plan silici", w + " × " + h, () -> history(undo, redo), () -> history(redo, undo), sheet, 354);

        s.done = () -> {
            if (busy) return;
            a.replaceKeepingSize(layer, preview);
        };
        s.show();
        s.dialog.getWindow().setStatusBarColor(TextUi.GROUND);
        if (start == AUTO) auto();
    }

    private TextView wide(String label, Runnable run) {
        TextView t = Ui.text(a, label, 13);
        t.setTextColor(TextUi.INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(s.dp(14), 0, s.dp(14), 0);
        t.setBackground(Ui.round(a, TextUi.TILE, 16));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    /** Over the canvas: how far it is zoomed, what lies behind the picture, and the untouched original. */
    private void floating() {
        TextView zoom = Ui.text(a, "%100", 12);
        zoom.setTextColor(Color.WHITE);
        zoom.setGravity(Gravity.CENTER);
        zoom.setPadding(s.dp(10), 0, s.dp(10), 0);
        zoom.setBackground(Ui.round(a, 0xD018241B, 15));
        view.zoomed = () -> zoom.setText("%" + view.percent());
        FrameLayout.LayoutParams zp = new FrameLayout.LayoutParams(-2, s.dp(30), Gravity.TOP | Gravity.START);
        zp.setMargins(s.dp(10), s.dp(15), 0, 0);
        s.work.addView(zoom, zp);

        grounds = s.row();
        grounds.setBackground(Ui.round(a, TextUi.TILE, 16));
        View[] dots = new View[BACKS.length];
        Runnable mark = () -> {
            for (int i = 0; i < dots.length; i++) {
                GradientDrawable g = Ui.round(a, i == 0 ? 0xFFDDDDDD : BACKS[i], 12);
                g.setStroke(s.dp(i == back ? 3 : 1), i == back ? TextUi.DEEP : Theme.tint(0xFFC3C9BC));
                dots[i].setBackground(g);
            }
        };
        for (int i = 0; i < BACKS.length; i++) {
            final int k = i;
            FrameLayout cell = new FrameLayout(a);
            dots[i] = new View(a);
            cell.addView(dots[i], new FrameLayout.LayoutParams(s.dp(24), s.dp(24), Gravity.CENTER));
            cell.setOnClickListener(v -> {
                back = k;
                mark.run();
                view.fill = BACKS[k];
                view.invalidate();
            });
            grounds.addView(cell, new LinearLayout.LayoutParams(0, -1, 1));
        }
        mark.run();
        TextView first = wide("Orijinal", () -> {});
        first.setBackground(Ui.round(a, TextUi.PAPER, 14));
        first.setElevation(s.dp(3));
        first.setOnTouchListener((v, e) -> {        // shown while held
            int what = e.getActionMasked();
            if (what == MotionEvent.ACTION_DOWN) view.bitmap = picture;
            else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) view.bitmap = preview;
            view.invalidate();
            return true;
        });
        FrameLayout.LayoutParams op = new FrameLayout.LayoutParams(-2, s.dp(40), Gravity.TOP | Gravity.END);
        op.setMargins(0, s.dp(10), s.dp(10), 0);
        s.work.addView(first, op);
    }

    /** The six tools side by side, all in sight. */
    private View tiles() {
        LinearLayout r = s.row();
        LinearLayout[] cells = new LinearLayout[NAMES.length];
        ImageView[] icons = new ImageView[NAMES.length];
        TextView[] names = new TextView[NAMES.length];
        Runnable mark = () -> {
            for (int i = 0; i < cells.length; i++) {
                cells[i].setBackground(Ui.round(a, mode == i ? TextUi.DEEP : TextUi.TILE, 16));
                icons[i].setColorFilter(mode == i ? Color.WHITE : TextUi.INK);
                names[i].setTextColor(mode == i ? Color.WHITE : TextUi.INK);
            }
        };
        for (int i : ORDER) {
            final int k = i;
            cells[i] = s.column();
            cells[i].setGravity(Gravity.CENTER);
            icons[i] = Ui.icon(a, ICONS[i]);
            cells[i].addView(icons[i], s.dp(24), s.dp(24));
            names[i] = Ui.text(a, NAMES[i], 10);
            names[i].setTypeface(Typeface.DEFAULT_BOLD);
            names[i].setGravity(Gravity.CENTER);
            names[i].setMaxLines(2);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
            np.topMargin = s.dp(4);
            cells[i].addView(names[i], np);
            cells[i].setOnClickListener(v -> {
                mode = k;
                edgeOpen = false;
                mark.run();
                fill();
                if (k == AUTO) auto();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            if (r.getChildCount() > 0) lp.leftMargin = s.dp(4);
            r.addView(cells[i], lp);
        }
        mark.run();
        return r;
    }

    private void fill() {
        options.removeAllViews();
        s.into = options;
        view.ring = mode == RESTORE ? Ui.GREEN : 0xFFE0533F;
        edgeButton.setText(edgeOpen ? "Kenar ayarlarını kapat" : "Kenar ayarları  ›");
        if (edgeOpen) {
            s.slider("Kenar daralt / genişlet", -8, 8, shift, v -> { shift = v; refresh(); });
            s.slider("Kenar yumuşatma", 0, 12, feather, v -> { feather = v; refresh(); });
            view.invalidate();
            return;
        }
        if (mode == ERASE || mode == RESTORE || mode == COLOR) options.addView(view.liftSlider());
        view.invalidate();
        if (mode == ERASE || mode == RESTORE) {
            s.slider("Fırça boyutu", 4, 150, size, v -> { size = v; view.invalidate(); });
            s.slider("Sertlik", 0, 100, hardness, v -> hardness = v);
        } else if (mode == COLOR) {
            options.addView(s.text("Dairenin ortasını silmek istediğin renge koy ve gezdir. Yalnız o renk silinir.", 12));
            s.slider("Daire boyutu", 4, 150, size, v -> { size = v; view.invalidate(); });
            s.slider("Renk hassasiyeti", 2, 90, colorTolerance, v -> colorTolerance = v);
            s.chips(new String[]{sameColor ? "✓ Aynı rengi sil" : "Aynı rengi sil"}, i -> {
                sameColor = !sameColor;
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
        } else {
            options.addView(s.text("Konu otomatik bulunur. Kalan yerleri diğer araçlarla düzelt.", 12));
            TextView again = wide("Arka planı yeniden bul", this::auto);
            again.setBackground(Ui.round(a, TextUi.DEEP, 14));
            again.setTextColor(Color.WHITE);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, s.dp(44));
            ap.topMargin = s.dp(10);
            options.addView(again, ap);
        }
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
        Ai.mask(a, picture, rough -> closer(rough, confidence -> {
            busy = false;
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
        })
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

    /**
     * The second pass. The model sees only the part with the subject, so its edges get more of the model's
     * pixels; for people the portrait matting model, when downloaded, then redraws the hair line.
     */
    private void closer(float[] rough, java.util.function.Consumer<float[]> done) {
        int left = w, top = h, right = -1, bottom = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (rough[y * w + x] > .3f) {
                    left = Math.min(left, x); right = Math.max(right, x);
                    top = Math.min(top, y); bottom = Math.max(bottom, y);
                }
        if (right < 0) { done.accept(rough); return; }
        int pad = Math.max(w, h) / 14;
        int x0 = Math.max(0, left - pad), y0 = Math.max(0, top - pad);
        int cw = Math.min(w, right + pad + 1) - x0, ch = Math.min(h, bottom + pad + 1) - y0;
        Bitmap part = Bitmap.createBitmap(picture, x0, y0, cw, ch);
        busy = true;                                    // no second start while the models work
        java.util.function.Consumer<float[]> matting = first -> {
            Models.Model people = null;
            for (Models.Model m : Models.ALL) if (m.id.equals("modnet") && Models.has(a, m)) people = m;
            if (people == null || people == Models.active(a)) { done.accept(first); return; }
            Models.run(a, people, part, fine -> {
                // trusted only when it sees the same subject, and then only around the edge
                if (agree(first, fine, x0, y0, cw, ch) > .85f) {
                    int n = w * h, r = Math.max(4, Math.max(w, h) / 90);
                    float[] near = new float[n], tmp = new float[n];
                    Matte.box(first, near, tmp, w, h, r);
                    for (int y = 0; y < ch; y++)
                        for (int x = 0; x < cw; x++) {
                            int i = (y + y0) * w + x + x0;
                            if (near[i] > .03f && near[i] < .97f) first[i] = fine[y * cw + x];
                        }
                }
                done.accept(first);
            }, why -> done.accept(first));
        };
        if (cw * ch > w * h * .8f) { matting.accept(rough); return; }       // the subject already fills the picture
        a.toast("İnce kenar geçişi…");
        Ai.mask(a, part, fine -> {
            if (agree(rough, fine, x0, y0, cw, ch) > .6f)
                for (int y = 0; y < ch; y++) System.arraycopy(fine, y * cw, rough, (y + y0) * w + x0, cw);
            matting.accept(rough);
        }, why -> matting.accept(rough));
    }

    /** How much two readings of the same part overlap, 0..1. */
    private float agree(float[] whole, float[] part, int x0, int y0, int cw, int ch) {
        int both = 0, either = 0;
        for (int y = 0; y < ch; y++)
            for (int x = 0; x < cw; x++) {
                boolean p = whole[(y + y0) * w + x + x0] > .5f, q = part[y * cw + x] > .5f;
                if (p && q) both++;
                if (p || q) either++;
            }
        return either == 0 ? 0 : both / (float) either;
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
    private void overlay(Canvas c, Matrix m) {          // the colour being erased, above the brush
        if (fx < 0 || mode != COLOR || !picked) return;
        float[] at = {fx, fy};
        m.mapPoints(at);
        float y = at[1] - radius() * view.scale() - s.dp(16);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        c.drawCircle(at[0], y, s.dp(12), p);
        p.setColor(target);
        c.drawCircle(at[0], y, s.dp(10), p);
    }
}
