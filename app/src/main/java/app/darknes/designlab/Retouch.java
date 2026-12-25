package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;

/** Clone stamp, makeup and sky replacement. */
final class Retouch {
    // ---------- clone stamp ----------

    static void clone(MainActivity a, Layer l) {
        Screen s = new Screen(a, "copy", "Klon Damgası");
        Bitmap work = Fx.fitInside(l.image, 2000).copy(Bitmap.Config.ARGB_8888, true);
        int[] o = {46, 30, 100};                  // size, softness, strength
        float[] from = {-1, -1}, offset = {0, 0}, last = {0, 0};
        boolean[] pick = {true}, fresh = {true}, used = {false};
        Bitmap[] source = {null};
        java.util.ArrayDeque<Bitmap> undo = new java.util.ArrayDeque<>();
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.margin = .96f;
        v.overlay = (c, m) -> {
            if (from[0] < 0) return;
            float[] at = fresh[0] ? new float[]{from[0], from[1]} : new float[]{last[0] + offset[0], last[1] + offset[1]};
            m.mapPoints(at);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s.dp(2));
            p.setColor(0xFFE0533F);
            float r = s.dp(o[0]) / 2f;
            c.drawCircle(at[0], at[1], r, p);
            c.drawLine(at[0] - r, at[1], at[0] + r, at[1], p);
            c.drawLine(at[0], at[1] - r, at[0], at[1] + r, p);
        };
        v.touch = (action, x, y) -> {
            if (pick[0]) {
                if (action == MotionEvent.ACTION_UP) {
                    from[0] = x;
                    from[1] = y;
                    fresh[0] = true;
                    pick[0] = false;
                    a.toast("Kaynak seçildi, şimdi kopyalanacak yeri boya");
                }
                return;
            }
            if (action == MotionEvent.ACTION_DOWN) {
                source[0] = work.copy(Bitmap.Config.ARGB_8888, false);
                undo.push(source[0]);
                if (undo.size() > 8) undo.removeLast();
                if (fresh[0]) {                    // the distance to the source is fixed by the first stroke
                    offset[0] = from[0] - x;
                    offset[1] = from[1] - y;
                    fresh[0] = false;
                }
                last[0] = x;
                last[1] = y;
            }
            if (source[0] == null) return;
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
                source[0] = null;
                return;
            }
            float r = Math.max(2, s.dp(o[0]) / 2f / v.scale());
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            BitmapShader shader = new BitmapShader(source[0], Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix shift = new Matrix();
            shift.setTranslate(-offset[0], -offset[1]);
            shader.setLocalMatrix(shift);
            p.setShader(shader);
            p.setAlpha(o[2] * 255 / 100);
            if (o[1] > 0) p.setMaskFilter(new BlurMaskFilter(r * o[1] / 100f, BlurMaskFilter.Blur.NORMAL));
            Canvas c = new Canvas(work);
            float distance = (float) Math.hypot(x - last[0], y - last[1]);
            int steps = 1 + (int) (distance / Math.max(1, r / 3));
            for (int k = 1; k <= steps; k++)
                c.drawCircle(last[0] + (x - last[0]) * k / steps, last[1] + (y - last[1]) * k / steps, r * (1 - o[1] / 200f), p);
            used[0] = true;
            last[0] = x;
            last[1] = y;
        };
        s.work.addView(v);
        s.controls.addView(s.text("Önce kopyalanacak kaynağa dokun, sonra hedefi boya.", 12));
        s.chips(new String[]{"Yeni kaynak seç"}, i -> { pick[0] = true; a.toast("Kaynağa dokun"); });
        s.slider("Fırça boyutu", 8, 160, o[0], p -> { o[0] = p; v.invalidate(); });
        s.slider("Kenar yumuşaklığı", 0, 90, o[1], p -> o[1] = p);
        s.slider("Güç", 10, 100, o[2], p -> o[2] = p);
        s.headButton("undo", () -> {
            if (undo.isEmpty()) return;
            Canvas c = new Canvas(work);
            c.drawColor(0, PorterDuff.Mode.CLEAR);
            c.drawBitmap(undo.pop(), 0, 0, null);
            v.invalidate();
        });
        s.done = () -> { if (used[0]) a.replaceKeepingSize(l, work); };
        s.show();
    }

    // ---------- makeup ----------

    static void makeup(MainActivity a, Layer l) {
        Screen s = new Screen(a, "face", "Makyaj");
        Bitmap work = Fx.fitInside(l.image, 1600).copy(Bitmap.Config.ARGB_8888, true);
        int w = work.getWidth(), h = work.getHeight();
        int[] px = Fx.pixels(work);
        String[] names = {"Ruj", "Allık", "Diş beyazlatma", "Göz farı"};
        int[][] color = {{0xFFB3173A}, {0xFFE0657A}, {0xFFFFFFFF}, {0xFF7A4B8E}};
        int[] strength = {60, 35, 55, 40};
        byte[][] mask = new byte[4][w * h];
        int[] tool = {0}, size = {22};
        boolean[] wipe = {false}, before = {false}, used = {false};
        int[] out = px.clone();
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.margin = .96f;
        Runnable draw = () -> {
            System.arraycopy(px, 0, out, 0, px.length);
            if (!before[0]) for (int k = 0; k < 4; k++) blend(out, mask[k], color[k][0], strength[k] / 100f, k);
            work.setPixels(out, 0, w, 0, 0, w, h);
            v.invalidate();
        };
        v.touch = (action, x, y) -> {
            if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return;
            float r = Math.max(2, s.dp(size[0]) / 2f / v.scale());
            // blush is a soft cloud, the others keep a clearer edge
            float soft = tool[0] == 1 ? .9f : .35f;
            for (int yy = Math.max(0, (int) (y - r)); yy <= Math.min(h - 1, (int) (y + r)); yy++)
                for (int xx = Math.max(0, (int) (x - r)); xx <= Math.min(w - 1, (int) (x + r)); xx++) {
                    float d = (float) Math.hypot(xx - x, yy - y) / r;
                    if (d > 1) continue;
                    int i = yy * w + xx;
                    int value = Math.round(255 * Math.min(1, (1 - d) / soft));
                    if (wipe[0]) mask[tool[0]][i] = (byte) Math.max(0, (mask[tool[0]][i] & 255) - value);
                    else if (value > (mask[tool[0]][i] & 255)) mask[tool[0]][i] = (byte) value;
                }
            used[0] = true;
            draw.run();
        };
        s.work.addView(v);
        s.controls.addView(s.text("Ne süreceğini seç, resmi yaklaştır ve parmağınla boya.", 12));
        s.chips(names, i -> { tool[0] = i; wipe[0] = false; a.toast(names[i]); });
        s.chips(new String[]{"Sür / sil", "Önce / sonra"}, i -> {
            if (i == 0) { wipe[0] = !wipe[0]; a.toast(wipe[0] ? "Silme" : "Sürme"); }
            else { before[0] = !before[0]; draw.run(); }
        });
        s.slider("Fırça boyutu", 6, 90, size[0], p -> size[0] = p);
        s.slider("Yoğunluk", 0, 100, strength[0], p -> { strength[tool[0]] = p; draw.run(); });
        s.controls.addView(Ui.colors(a, color[0], false, c -> {
            if (tool[0] != 2) color[tool[0]][0] = c[0];
            draw.run();
        }));
        s.done = () -> {
            if (!used[0]) return;
            before[0] = false;
            draw.run();
            a.replaceKeepingSize(l, work);
        };
        s.show();
    }

    private static void blend(int[] px, byte[] mask, int color, float strength, int kind) {
        int cr = color >> 16 & 255, cg = color >> 8 & 255, cb = color & 255;
        float cl = .3f * cr + .59f * cg + .11f * cb;
        for (int i = 0; i < px.length; i++) {
            if (mask[i] == 0) continue;
            float k = (mask[i] & 255) / 255f * strength;
            int p = px[i], r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
            float l = .3f * r + .59f * g + .11f * b;
            float nr, ng, nb;
            if (kind == 2) {                        // teeth: take the yellow out, then lift
                float lift = l + (255 - l) * .35f;
                nr = lift; ng = lift; nb = lift + 4;
                k *= Math.min(1, Math.max(0, (l - 60) / 60f));       // gums and gaps stay
            } else {
                float to = l * .8f + cl * .2f, shift = to - cl;
                nr = cr + shift; ng = cg + shift; nb = cb + shift;
                if (kind == 1) { nr = (nr + r) / 2; ng = (ng + g) / 2; nb = (nb + b) / 2; }
            }
            px[i] = p & 0xFF000000 | mix(r, nr, k) << 16 | mix(g, ng, k) << 8 | mix(b, nb, k);
        }
    }

    private static int mix(int a, float b, float k) {
        return Math.max(0, Math.min(255, Math.round(a + (b - a) * k)));
    }

    // ---------- sky ----------

    static void sky(MainActivity a, Layer l) {
        Screen s = new Screen(a, "gradient", "Gökyüzü Değiştir");
        Bitmap work = Fx.fitInside(l.image, 1600).copy(Bitmap.Config.ARGB_8888, true);
        int w = work.getWidth(), h = work.getHeight();
        int[] px = Fx.pixels(work);
        float[] mask = new float[w * h];
        byte[] hand = new byte[w * h];            // 1 add, 2 take away
        int[] o = {30, 2, 40};                    // reach, edge softness, brush
        int[] tool = {0};
        Bitmap[] sky = {null};
        int[][] skies = {{0xFF2F6FD6, 0xFFBFE0FF}, {0xFF2B2A6B, 0xFFFF9A62}, {0xFFFF5E7E, 0xFFFFD27A},
                {0xFF050A1F, 0xFF25406E}, {0xFF9AA7B4, 0xFFE3E8EC}};
        int[] chosen = {0};
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.margin = .96f;
        Runnable compose = () -> {
            Bitmap under = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(under);
            if (sky[0] != null) {
                float k = Math.max(w / (float) sky[0].getWidth(), h / (float) sky[0].getHeight());
                Matrix m = new Matrix();
                m.setScale(k, k);
                m.postTranslate((w - sky[0].getWidth() * k) / 2, 0);
                c.drawBitmap(sky[0], m, new Paint(Paint.FILTER_BITMAP_FLAG));
            } else {
                Paint p = new Paint();
                p.setShader(new LinearGradient(0, 0, 0, h * .75f, skies[chosen[0]][0], skies[chosen[0]][1], Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
            }
            int[] back = Fx.pixels(under), out = px.clone();
            for (int i = 0; i < out.length; i++) {
                float k = hand[i] == 1 ? 1 : hand[i] == 2 ? 0 : mask[i];
                if (k <= 0) continue;
                int p = px[i], q = back[i];
                out[i] = p & 0xFF000000 | mix(p >> 16 & 255, q >> 16 & 255, k) << 16
                        | mix(p >> 8 & 255, q >> 8 & 255, k) << 8 | mix(p & 255, q & 255, k);
            }
            work.setPixels(out, 0, w, 0, 0, w, h);
            v.invalidate();
        };
        Runnable find = () -> {
            find(px, mask, w, h, o[0]);
            if (o[1] > 0) soften(mask, w, h, o[1]);
            compose.run();
        };
        v.touch = (action, x, y) -> {
            if (tool[0] == 0 || (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE)) return;
            float r = Math.max(2, s.dp(o[2]) / 2f / v.scale());
            for (int yy = Math.max(0, (int) (y - r)); yy <= Math.min(h - 1, (int) (y + r)); yy++)
                for (int xx = Math.max(0, (int) (x - r)); xx <= Math.min(w - 1, (int) (x + r)); xx++)
                    if ((xx - x) * (xx - x) + (yy - y) * (yy - y) <= r * r) hand[yy * w + xx] = (byte) tool[0];
            compose.run();
        };
        s.work.addView(v);
        String[] names = {"Açık mavi", "Gün batımı", "Pembe", "Gece", "Bulutlu", "Kendi resmim"};
        s.chips(names, i -> {
            if (i < skies.length) { sky[0] = null; chosen[0] = i; compose.run(); }
            else a.pickPictures(false, list -> { sky[0] = list.get(0); compose.run(); });
        });
        s.chips(new String[]{"Otomatik", "Gökyüzü ekle", "Gökyüzü çıkar"}, i -> tool[0] = i);
        s.slider("Algılama genişliği", 5, 90, o[0], p -> { o[0] = p; find.run(); });
        s.slider("Kenar yumuşatma", 0, 8, o[1], p -> { o[1] = p; find.run(); });
        s.slider("Fırça boyutu", 8, 120, o[2], p -> o[2] = p);
        s.done = () -> a.replaceKeepingSize(l, work);
        find.run();
        s.show();
    }

    /** Grows downwards from the top edge through pixels that change little and look like sky. */
    private static void find(int[] px, float[] mask, int w, int h, int reach) {
        java.util.Arrays.fill(mask, 0);
        int[] queue = new int[w * h];
        int head = 0, tail = 0;
        long sr = 0, sg = 0, sb = 0;
        for (int x = 0; x < w; x++) {
            sr += px[x] >> 16 & 255;
            sg += px[x] >> 8 & 255;
            sb += px[x] & 255;
        }
        int mr = (int) (sr / w), mg = (int) (sg / w), mb = (int) (sb / w);
        for (int x = 0; x < w; x++)
            if (gap(px[x], mr, mg, mb) < reach * 3) {
                mask[x] = 1;
                queue[tail++] = x;
            }
        int step = 3 + reach / 8;
        while (head < tail) {
            int i = queue[head++], x = i % w, p = px[i];
            int[] next = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w};
            for (int j : next) {
                if (j < 0 || j >= mask.length || mask[j] != 0) continue;
                int q = px[j];
                if (gap(q, p >> 16 & 255, p >> 8 & 255, p & 255) <= step && gap(q, mr, mg, mb) < reach * 5) {
                    mask[j] = 1;
                    queue[tail++] = j;
                }
            }
        }
    }

    private static int gap(int p, int r, int g, int b) {
        return Math.max(Math.abs((p >> 16 & 255) - r), Math.max(Math.abs((p >> 8 & 255) - g), Math.abs((p & 255) - b)));
    }

    private static void soften(float[] m, int w, int h, int r) {
        float[] t = new float[m.length];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int k = -r; k <= r; k++) sum += m[y * w + Math.max(0, Math.min(w - 1, x + k))];
                t[y * w + x] = sum / (2 * r + 1);
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int k = -r; k <= r; k++) sum += t[Math.max(0, Math.min(h - 1, y + k)) * w + x];
                m[y * w + x] = sum / (2 * r + 1);
            }
    }
}
