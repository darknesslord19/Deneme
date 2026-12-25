package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;

/** Selecting part of a picture, and straightening a slanted one. */
final class Select {
    private static final String[] TOOLS = {"Nesne", "Sihirli değnek", "Dikdörtgen", "Daire", "Fırça ekle", "Fırça çıkar"};

    private final MainActivity a;
    private final Layer layer;
    private final Screen s;
    private final Bitmap small;
    private final int[] px;
    private final int w, h;
    private byte[] mask;
    private final Bitmap tint;
    private final BoardView view;
    private final ArrayDeque<byte[]> undo = new ArrayDeque<>();
    private int tool = 1, tolerance = 40, size = 30, step = 4;
    private int[] colour = {0xFF46693F};           // one colour, or two and a gradient kind
    private float x0, y0, lx, ly;
    private byte[] held, subject;

    static void open(MainActivity a, Layer l) { new Select(a, l); }

    private Select(MainActivity a, Layer l) {
        this.a = a;
        layer = l;
        s = new Screen(a, "wand", "Sihirli Seçim");
        small = Fx.fitInside(l.image, 1200).copy(Bitmap.Config.ARGB_8888, false);
        w = small.getWidth();
        h = small.getHeight();
        px = Fx.pixels(small);
        mask = new byte[w * h];
        tint = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        view = new BoardView(a, small);
        view.zoomable = true;
        view.margin = .95f;
        view.overlay = (c, m) -> c.drawBitmap(tint, m, null);
        view.touch = this::touch;
        view.brush = () -> tool >= 4 ? s.dp(size) / 2f : 0f;
        s.work.addView(view);
        s.headButton("undo", () -> {
            if (undo.isEmpty()) return;
            mask = undo.pop();
            paint();
        });
        fill();
        s.done = () -> {};
        s.noDone();
        s.show();
    }

    private void fill() {
        s.controls.removeAllViews();
        s.into = s.controls;
        String[] tools = TOOLS.clone();
        tools[tool] = "✓ " + tools[tool];
        s.chips(tools, i -> { tool = i; fill(); });
        if (tool == 0) s.controls.addView(s.text("Seçmek istediğin nesneye dokun.", 12));
        else if (tool == 1) s.slider("Tolerans", 5, 200, tolerance, v -> tolerance = v);
        else if (tool >= 4) {
            s.slider("Fırça boyutu", 4, 120, size, v -> { size = v; view.invalidate(); });
            s.controls.addView(view.liftSlider());
        }
        s.controls.addView(s.text("Seçimle yap", 13));
        s.chips(new String[]{"Seçimi sil", "Kes, ayrı katman yap", "Yeni katmana kopyala", "Yalnız seçim kalsın"},
                i -> act(new int[]{2, 1, 0, 3}[i]));
        s.controls.addView(s.text("Renk", 13));
        s.chips(new String[]{"Renkle doldur", "Renklendir (doku kalsın)"}, i -> act(4 + i));
        s.controls.addView(Ui.colors(a, colour, true, c -> colour = c.clone()));
        s.controls.addView(s.text("Seçimi düzenle", 13));
        s.chips(new String[]{"Ters çevir", "Genişlet", "Daralt", "Kenarı yumuşat", "Tümünü seç", "Seçimi kaldır"}, this::change);
        s.slider("Genişletme / yumuşatma miktarı", 1, 30, step, v -> step = v);
        view.invalidate();
    }

    private void keep() {
        undo.push(mask.clone());
        if (undo.size() > 10) undo.removeLast();
    }

    private void change(int what) {
        keep();
        int r = Math.max(1, Math.round(step * Math.max(w, h) / 900f));
        if (what == 0) for (int i = 0; i < mask.length; i++) mask[i] = (byte) (255 - (mask[i] & 255));
        else if (what == 1) spread(true, r);
        else if (what == 2) spread(false, r);
        else if (what == 3) soften(r);
        else java.util.Arrays.fill(mask, (byte) (what == 4 ? 255 : 0));
        paint();
    }

    /** Grows or shrinks by a square of the given reach, one direction at a time. */
    private void spread(boolean grow, int r) {
        byte[] mid = new byte[mask.length];
        for (int pass = 0; pass < 2; pass++) {
            byte[] from = pass == 0 ? mask : mid, to = pass == 0 ? mid : mask;
            int lines = pass == 0 ? h : w, long_ = pass == 0 ? w : h, stride = pass == 0 ? 1 : w;
            int[] line = new int[long_];
            for (int n = 0; n < lines; n++) {
                int start = pass == 0 ? n * w : n;
                for (int i = 0; i < long_; i++) line[i] = from[start + i * stride] & 255;
                for (int i = 0; i < long_; i++) {
                    int v = line[i];
                    for (int k = Math.max(0, i - r); k <= Math.min(long_ - 1, i + r); k++) v = grow ? Math.max(v, line[k]) : Math.min(v, line[k]);
                    to[start + i * stride] = (byte) v;
                }
            }
        }
    }

    private void soften(int r) {
        int[] grey = new int[mask.length];
        for (int i = 0; i < grey.length; i++) grey[i] = 0xFF000000 | (mask[i] & 255);
        grey = Tone.blur(grey, w, h, r);
        for (int i = 0; i < grey.length; i++) mask[i] = (byte) grey[i];
    }

    private void paint() {
        int[] out = new int[w * h];
        for (int i = 0; i < out.length; i++) out[i] = ((mask[i] & 255) * 110 / 255) << 24 | 0x2196F3;
        for (int y = 1; y < h - 1; y++)                       // a dashed border, as in desktop editors
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                if ((mask[i] & 255) < 128) continue;
                if ((mask[i - 1] & 255) < 128 || (mask[i + 1] & 255) < 128 || (mask[i - w] & 255) < 128 || (mask[i + w] & 255) < 128) {
                    int dash = ((x + y) / 7 & 1) == 0 ? 0xFF000000 : 0xFFFFFFFF;
                    out[i] = out[i + 1] = out[i + w] = dash;
                }
            }
        tint.setPixels(out, 0, w, 0, 0, w, h);
        view.invalidate();
    }

    private void touch(int action, float x, float y) {
        if (action == MotionEvent.ACTION_CANCEL) {
            if (held != null) { mask = held; held = null; paint(); }
            return;
        }
        boolean down = action == MotionEvent.ACTION_DOWN, up = action == MotionEvent.ACTION_UP;
        if (down) {
            held = mask.clone();
            x0 = lx = x;
            y0 = ly = y;
        }
        if (held == null) return;
        if (tool >= 4) {
            float r = Math.max(2, s.dp(size) / 2f / view.scale());
            int steps = 1 + (int) (Math.hypot(x - lx, y - ly) / Math.max(1, r / 3));
            for (int k = 0; k <= steps; k++) dab(lx + (x - lx) * k / steps, ly + (y - ly) * k / steps, r, tool == 4 ? 255 : 0);
            lx = x;
            ly = y;
            paint();
        } else if (tool == 2 || tool == 3) {                     // drag a box; it adds to the selection
            System.arraycopy(held, 0, mask, 0, mask.length);
            float left = Math.min(x0, x), top = Math.min(y0, y), right = Math.max(x0, x), bottom = Math.max(y0, y);
            float cx = (left + right) / 2, cy = (top + bottom) / 2, rx = (right - left) / 2, ry = (bottom - top) / 2;
            for (int yy = Math.max(0, (int) top); yy < Math.min(h, (int) bottom); yy++)
                for (int xx = Math.max(0, (int) left); xx < Math.min(w, (int) right); xx++)
                    if (tool == 2 || (xx - cx) * (xx - cx) / (rx * rx) + (yy - cy) * (yy - cy) / (ry * ry) <= 1) mask[yy * w + xx] = (byte) 255;
            paint();
        } else if (up && x >= 0 && y >= 0 && x < w && y < h && Math.hypot(x - x0, y - y0) * view.scale() < s.dp(14)) {
            if (tool == 1) wand((int) x, (int) y);
            else object((int) x, (int) y);
        }
        if (up) {
            boolean changed = !java.util.Arrays.equals(held, mask);
            if (changed) {
                undo.push(held);
                if (undo.size() > 10) undo.removeLast();
            }
            held = null;
        }
    }

    private void dab(float cx, float cy, float r, int value) {
        for (int y = Math.max(0, (int) (cy - r)); y <= Math.min(h - 1, (int) (cy + r)); y++)
            for (int x = Math.max(0, (int) (cx - r)); x <= Math.min(w - 1, (int) (cx + r)); x++)
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r) mask[y * w + x] = (byte) value;
    }

    private void wand(int x, int y) {
        boolean[] in = Fx.region(px, w, h, x, y, tolerance, true);
        for (int i = 0; i < in.length; i++) if (in[i]) mask[i] = (byte) 255;
        paint();
    }

    /** The subject model finds what stands out; the tap picks the connected piece of it. */
    private void object(int x, int y) {
        if (subject != null) {
            piece(x, y);
            return;
        }
        a.toast("Nesne aranıyor…");
        Ai.mask(a, small, sure -> {
            subject = new byte[w * h];
            for (int i = 0; i < subject.length; i++) subject[i] = (byte) Math.round(Math.max(0, Math.min(1, sure[i])) * 255);
            piece(x, y);
        }, why -> {
            a.toast("Nesne modeli yok; dokunduğun renk alanı seçildi");
            wand(x, y);
        });
    }

    private void piece(int x, int y) {
        if ((subject[y * w + x] & 255) < 128) {
            a.toast("Burada ayrı bir nesne bulunamadı; renk alanı seçildi");
            wand(x, y);
            return;
        }
        keep();
        int[] queue = new int[w * h];
        boolean[] seen = new boolean[w * h];
        int head = 0, tail = 0;
        queue[tail++] = y * w + x;
        seen[y * w + x] = true;
        while (head < tail) {
            int i = queue[head++];
            mask[i] = (byte) Math.max(mask[i] & 255, subject[i] & 255);
            int[] next = {i % w > 0 ? i - 1 : -1, i % w < w - 1 ? i + 1 : -1, i - w, i + w};
            for (int j : next)
                if (j >= 0 && j < seen.length && !seen[j] && (subject[j] & 255) >= 128) {
                    seen[j] = true;
                    queue[tail++] = j;
                }
        }
        paint();
    }

    private void act(int what) {
        int left = w, top = h, right = 0, bottom = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((mask[y * w + x] & 255) > 8) {
                    left = Math.min(left, x); right = Math.max(right, x + 1);
                    top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
                }
        if (right <= left) {
            a.toast("Önce bir alan seç");
            return;
        }
        Bitmap full = Fx.fitInside(layer.image, 2400).copy(Bitmap.Config.ARGB_8888, true);
        int fw = full.getWidth(), fh = full.getHeight();
        int[] alpha = new int[w * h];
        for (int i = 0; i < alpha.length; i++) alpha[i] = (mask[i] & 255) << 24;
        Bitmap stencil = Fx.of(alpha, w, h);
        float cx = layer.cx, cy = layer.cy, lw = layer.w, lh = layer.h, angle = layer.angle;
        Layer made = null;
        if (what == 0 || what == 1) {
            Bitmap cut = full.copy(Bitmap.Config.ARGB_8888, true);
            cut.setHasAlpha(true);
            apply(cut, stencil, PorterDuff.Mode.DST_IN);
            int bx = left * fw / w, by = top * fh / h, bw = Math.max(1, (right - left) * fw / w), bh = Math.max(1, (bottom - top) * fh / h);
            made = layer.copy();
            made.image = Bitmap.createBitmap(cut, bx, by, Math.min(bw, fw - bx), Math.min(bh, fh - by));
            made.w = lw * bw / fw;
            made.h = lh * bh / fh;
            double turn = Math.toRadians(angle);
            float dx = ((bx + bw / 2f) / fw - .5f) * lw, dy = ((by + bh / 2f) / fh - .5f) * lh;
            made.cx = cx + (float) (dx * Math.cos(turn) - dy * Math.sin(turn)) + (what == 0 ? 30 : 0);
            made.cy = cy + (float) (dx * Math.sin(turn) + dy * Math.cos(turn)) + (what == 0 ? 30 : 0);
            made.group = 0;
        }
        s.dialog.dismiss();
        if (what >= 4) {
            colourIn(full, what == 5);
            a.replaceKeepingSize(layer, full);
            return;
        }
        if (what != 0) {
            full.setHasAlpha(true);
            apply(full, stencil, what == 3 ? PorterDuff.Mode.DST_IN : PorterDuff.Mode.DST_OUT);
            a.replaceKeepingSize(layer, full);
        }
        if (made != null) a.addLayers(new ArrayList<>(java.util.Collections.singletonList(made)));
    }

    /** Paints the selection flat, or recolours it while folds and shadows stay. */
    private void colourIn(Bitmap full, boolean keepShade) {
        int fw = full.getWidth(), fh = full.getHeight();
        int[] pixels = Fx.pixels(full);
        double sum = 0, weight = 0;
        for (int y = 0; y < fh; y++)
            for (int x = 0; x < fw; x++) {
                int m = mask[y * h / fh * w + x * w / fw] & 255, c = pixels[y * fw + x];
                if (m == 0 || c >>> 24 == 0) continue;
                sum += m * (.299 * (c >> 16 & 255) + .587 * (c >> 8 & 255) + .114 * (c & 255));
                weight += m;
            }
        float mean = (float) Math.max(1, sum / Math.max(1, weight));
        // a gradient runs across the selected area, not across the whole picture
        int left = w, top0 = h, right = -1, bottom = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (mask[y * w + x] != 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top0 = Math.min(top0, y);
                    bottom = Math.max(bottom, y);
                }
        Bitmap inks = null;
        int bx = 0, by = 0, bw = 1, bh = 1;
        int[] line = null;
        if (colour.length > 1 && right >= 0) {
            bx = left * fw / w;
            by = top0 * fh / h;
            bw = Math.max(1, Math.min(fw, (right + 1) * fw / w) - bx);
            bh = Math.max(1, Math.min(fh, (bottom + 1) * fh / h) - by);
            inks = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setShader(Render.shader(colour, new android.graphics.RectF(0, 0, bw, bh)));
            new android.graphics.Canvas(inks).drawRect(0, 0, bw, bh, paint);
            line = new int[bw];
        }
        for (int y = 0; y < fh; y++) {
            float my = Math.max(0, Math.min(h - 1, (y + .5f) * h / fh - .5f));
            int y0 = (int) my, y1 = Math.min(h - 1, y0 + 1);
            if (inks != null) inks.getPixels(line, 0, bw, 0, Math.max(0, Math.min(bh - 1, y - by)), bw, 1);
            for (int x = 0; x < fw; x++) {
                float mx = Math.max(0, Math.min(w - 1, (x + .5f) * w / fw - .5f));
                int x0 = (int) mx, x1 = Math.min(w - 1, x0 + 1);
                float top = (mask[y0 * w + x0] & 255) * (1 - (mx - x0)) + (mask[y0 * w + x1] & 255) * (mx - x0);
                float low = (mask[y1 * w + x0] & 255) * (1 - (mx - x0)) + (mask[y1 * w + x1] & 255) * (mx - x0);
                float m = (top * (1 - (my - y0)) + low * (my - y0)) / 255f;
                if (m <= 0) continue;
                int i = y * fw + x, c = pixels[i], a = c >>> 24;
                float light = keepShade ? (.299f * (c >> 16 & 255) + .587f * (c >> 8 & 255) + .114f * (c & 255)) / mean : 1;
                int out = 0;
                for (int shift = 16; shift >= 0; shift -= 8) {
                    int old = c >> shift & 255;
                    int ink = (inks == null ? colour[0] : line[Math.max(0, Math.min(bw - 1, x - bx))]) >> shift & 255;
                    float v = light <= 1 ? ink * light : ink + (255 - ink) * Math.min(1, (light - 1) * .8f);
                    out |= Math.round(old + (v - old) * m) << shift;
                }
                int alpha = keepShade ? a : Math.round(a + (255 - a) * m);      // filling also covers erased places
                pixels[i] = alpha << 24 | out;
            }
        }
        full.setHasAlpha(true);
        full.setPixels(pixels, 0, fw, 0, 0, fw, fh);
    }

    private static void apply(Bitmap to, Bitmap stencil, PorterDuff.Mode mode) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setXfermode(new PorterDuffXfermode(mode));
        new Canvas(to).drawBitmap(stencil, null, new Rect(0, 0, to.getWidth(), to.getHeight()), p);
    }

    // ---------- perspective ----------

    /** Drag the four corners onto a slanted page or screen; it comes out straight. */
    static void straighten(MainActivity a, Layer l) {
        Screen s = new Screen(a, "crop", "Perspektif Düzelt");
        Bitmap b = Fx.fitInside(l.image, 2000).copy(Bitmap.Config.ARGB_8888, false);
        float w = b.getWidth(), h = b.getHeight();
        float[] q = {w * .1f, h * .1f, w * .9f, h * .1f, w * .9f, h * .9f, w * .1f, h * .9f};
        int[] held = {-1};
        float[] from = new float[4];
        BoardView v = new BoardView(a, b);
        v.margin = .86f;
        v.overlay = (c, m) -> {
            float[] at = q.clone();
            m.mapPoints(at);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s.dp(2));
            p.setColor(Ui.GREEN);
            for (int i = 0; i < 4; i++) c.drawLine(at[2 * i], at[2 * i + 1], at[(2 * i + 2) % 8], at[(2 * i + 3) % 8], p);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 4; i++) c.drawCircle(at[2 * i], at[2 * i + 1], s.dp(10), p);
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                held[0] = 0;
                for (int i = 1; i < 4; i++)
                    if (Math.hypot(x - q[2 * i], y - q[2 * i + 1]) < Math.hypot(x - q[2 * held[0]], y - q[2 * held[0] + 1])) held[0] = i;
                from[0] = x; from[1] = y; from[2] = q[2 * held[0]]; from[3] = q[2 * held[0] + 1];
            } else if (action == MotionEvent.ACTION_MOVE && held[0] >= 0) {      // moves with the finger, not under it
                q[2 * held[0]] = Math.max(0, Math.min(w, from[2] + x - from[0]));
                q[2 * held[0] + 1] = Math.max(0, Math.min(h, from[3] + y - from[1]));
            }
        };
        s.work.addView(v);
        s.controls.addView(s.text("Köşeleri düzelmesini istediğin alanın köşelerine götür, sonra Uygula.", 13));
        s.done = () -> {
            int out = (int) Math.max(16, Math.max(Math.hypot(q[2] - q[0], q[3] - q[1]), Math.hypot(q[4] - q[6], q[5] - q[7])));
            int tall = (int) Math.max(16, Math.max(Math.hypot(q[6] - q[0], q[7] - q[1]), Math.hypot(q[4] - q[2], q[5] - q[3])));
            Matrix m = new Matrix();
            if (!m.setPolyToPoly(q, 0, new float[]{0, 0, out, 0, out, tall, 0, tall}, 0, 4)) {
                a.toast("Köşeler geçerli bir alan oluşturmuyor");
                return;
            }
            Bitmap flat = Bitmap.createBitmap(out, tall, Bitmap.Config.ARGB_8888);
            new Canvas(flat).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            float k = l.w / b.getWidth();
            a.replaceSized(l, flat, out * k, tall * k);
        };
        s.show();
    }
}
