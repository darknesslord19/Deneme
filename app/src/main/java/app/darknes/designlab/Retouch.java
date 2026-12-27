package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;

/** Clone stamp, makeup and sky replacement. */
final class Retouch {
    // ---------- clone stamp ----------

    /** Works on the whole canvas as it is seen; what was painted comes back as a layer of its own on top. */
    static void clone(MainActivity a) {
        Page page = a.current();
        Screen s = new Screen(a, "copy", "Klon Damgası");
        Bitmap work = Render.bitmap(page, Math.min(2000, Math.max(page.w, page.h))).copy(Bitmap.Config.ARGB_8888, true);
        Bitmap before = work.copy(Bitmap.Config.ARGB_8888, false);
        int[] o = {46, 30, 100};                  // size, softness, strength
        float w = work.getWidth(), h = work.getHeight();
        float[] from = {w * .35f, h * .5f}, to = {w * .65f, h * .5f}, offset = {0, 0}, last = {0, 0}, grab = {0, 0};
        boolean[] fresh = {true}, used = {false}, moving = {false};
        Bitmap[] source = {null};
        java.util.ArrayDeque<Bitmap> undo = new java.util.ArrayDeque<>(), redo = new java.util.ArrayDeque<>();
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.margin = .96f;
        v.brush = () -> s.dp(o[0]) / 2f;
        // the source circle can be dragged straight away, without the grip
        v.direct = (x, y) -> {
            float[] at = {from[0], from[1]};
            v.toScreen.mapPoints(at);
            return Math.hypot(x - at[0], y - at[1]) < Math.max(s.dp(o[0]) / 2f, s.dp(26));
        };
        v.overlay = (c, m) -> {
            float[] p = {from[0], from[1], to[0], to[1]};
            m.mapPoints(p);
            float r = s.dp(o[0]) / 2f;
            float[] gripped = v.brushAt();           // with the grip, the brush itself is the target circle
            if (gripped != null) {
                p[2] = gripped[0];
                p[3] = gripped[1];
            }
            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(s.dp(2));
            line.setColor(0xFFFFFFFF);
            line.setShadowLayer(s.dp(2), 0, 0, 0xAA000000);
            float dx = p[2] - p[0], dy = p[3] - p[1], far = (float) Math.hypot(dx, dy);
            if (far > r * 2) c.drawLine(p[0] + dx * r / far, p[1] + dy * r / far, p[2] - dx * r / far, p[3] - dy * r / far, line);
            c.drawCircle(p[0], p[1], r, line);
            if (gripped == null) c.drawCircle(p[2], p[3], r, line);
            Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
            mark.setColor(Ui.GREEN);
            Path arrow = new Path();                  // points at the source
            arrow.moveTo(p[0] - s.dp(8), p[1] - r - s.dp(16));
            arrow.lineTo(p[0] + s.dp(8), p[1] - r - s.dp(16));
            arrow.lineTo(p[0], p[1] - r - s.dp(4));
            arrow.close();
            c.drawPath(arrow, mark);
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                float reach = Math.max(s.dp(o[0]) / 2f, s.dp(26)) / v.scale();
                moving[0] = Math.hypot(x - from[0], y - from[1]) < reach;
                if (moving[0]) {
                    grab[0] = from[0] - x;
                    grab[1] = from[1] - y;
                    return;
                }
                source[0] = work.copy(Bitmap.Config.ARGB_8888, false);
                undo.push(source[0]);
                if (undo.size() > 8) undo.removeLast();
                redo.clear();
                if (fresh[0]) {                    // the distance to the source is fixed by the first stroke
                    offset[0] = from[0] - x;
                    offset[1] = from[1] - y;
                    fresh[0] = false;
                }
                last[0] = x;
                last[1] = y;
            }
            if (moving[0]) {
                if (action == MotionEvent.ACTION_MOVE) {
                    from[0] = x + grab[0];
                    from[1] = y + grab[1];
                    fresh[0] = true;
                } else if (action != MotionEvent.ACTION_DOWN) moving[0] = false;
                return;
            }
            if (source[0] == null) return;
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
                source[0] = null;
                return;
            }
            to[0] = x;
            to[1] = y;
            from[0] = x + offset[0];
            from[1] = y + offset[1];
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
        s.controls.addView(s.text("Oklu daire kaynaktır: sürükleyip yerine koy, sonra kopyalanacak yeri boya.", 12));
        s.slider("Fırça boyutu", 8, 160, o[0], p -> { o[0] = p; v.invalidate(); });
        s.into.addView(v.liftSlider());
        s.slider("Kenar yumuşaklığı", 0, 90, o[1], p -> o[1] = p);
        s.slider("Güç", 10, 100, o[2], p -> o[2] = p);
        java.util.function.BiConsumer<java.util.ArrayDeque<Bitmap>, java.util.ArrayDeque<Bitmap>> swap = (one, other) -> {
            if (one.isEmpty()) return;
            other.push(work.copy(Bitmap.Config.ARGB_8888, false));
            Canvas c = new Canvas(work);
            c.drawColor(0, PorterDuff.Mode.CLEAR);
            c.drawBitmap(one.pop(), 0, 0, null);
            used[0] = true;
            v.invalidate();
        };
        s.headButton("undo", () -> swap.accept(undo, redo));
        s.headButton("redo", () -> swap.accept(redo, undo));
        s.done = () -> {
            if (!used[0]) return;
            int wide = work.getWidth(), tall = work.getHeight();
            int[] now = Fx.pixels(work), old = Fx.pixels(before);
            boolean any = false;
            for (int i = 0; i < now.length; i++) {
                if (now[i] == old[i]) now[i] = 0;
                else any = true;
            }
            if (!any) return;
            Layer made = new Layer();
            made.image = Fx.of(now, wide, tall);
            made.name = T.t("Clone Stamp");
            made.w = page.w;
            made.h = page.h;
            made.cx = page.w / 2f;
            made.cy = page.h / 2f;
            a.insert(made);
        };
        s.show();
    }

    // ---------- makeup ----------

    static void makeup(MainActivity a, Layer l) {
        Screen s = new Screen(a, "face", "Makyaj");
        Bitmap work = Fx.fitInside(l.image, 1600).copy(Bitmap.Config.ARGB_8888, true);
        int w = work.getWidth(), h = work.getHeight();
        int[] px = Fx.pixels(work);
        String[] names = {"Ruj", "Allık", "Diş beyazlatma", "Göz farı"};
        String[][] shapes = {{"Doğal", "Dolgun", "Kalp", "İnce"}, {"Oval", "Yay"}, {"Gülüş"}, {"Klasik", "Kanatlı"}};
        int[][] color = {{0xFFB3173A}, {0xFFE0657A}, {0xFFFFFFFF}, {0xFF7A4B8E}};
        int[] strength = {60, 35, 55, 40};
        byte[][] mask = new byte[4][w * h];
        byte[] placed = new byte[w * h];                       // the pattern being positioned
        int[] tool = {0}, size = {22}, soft = {35}, shape = {-1};
        int[] form = {100, 100, 0};                            // width %, height %, angle
        float[] at = {w / 2f, h / 2f};
        boolean[] wipe = {false}, before = {false}, used = {false}, mirror = {false};
        boolean[] guard = {true, false, false, false};          // keep the brush on the colour it started on
        java.util.ArrayDeque<byte[][]> undo = new java.util.ArrayDeque<>();
        int[] out = px.clone();
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.margin = .96f;
        v.brush = () -> shape[0] < 0 ? s.dp(size[0]) / 2f : 0f;
        Runnable draw = () -> {
            System.arraycopy(px, 0, out, 0, px.length);
            if (!before[0]) for (int k = 0; k < 4; k++) {
                byte[] m = mask[k];
                if (k == tool[0] && shape[0] >= 0) {
                    m = m.clone();
                    for (int i = 0; i < m.length; i++) if ((placed[i] & 255) > (m[i] & 255)) m[i] = placed[i];
                }
                blend(out, m, color[k][0], strength[k] / 100f, k);
            }
            work.setPixels(out, 0, w, 0, 0, w, h);
            v.invalidate();
        };
        Runnable place = () -> {
            if (shape[0] < 0) return;
            stencil(placed, w, h, tool[0], shape[0], at[0], at[1], w * .12f * form[0] / 100f, w * .12f * form[1] / 100f,
                    form[2], mirror[0], soft[0]);
            draw.run();
        };
        Runnable keep = () -> {
            byte[][] copy = new byte[4][];
            for (int k = 0; k < 4; k++) copy[k] = mask[k].clone();
            undo.push(copy);
            if (undo.size() > 8) undo.removeLast();
        };
        v.touch = new BoardView.Touch() {
            float lx, ly, startX, startY;
            int sr, sg, sb;
            boolean painting;
            public void on(int action, float x, float y) {
                if (action == MotionEvent.ACTION_CANCEL) {        // a second finger: take the stroke back
                    if (painting && !undo.isEmpty()) {
                        byte[][] old = undo.pop();
                        for (int k = 0; k < 4; k++) mask[k] = old[k];
                        draw.run();
                    }
                    painting = false;
                    return;
                }
                if (shape[0] >= 0) {                              // drag anywhere to move the pattern
                    if (action == MotionEvent.ACTION_DOWN) { lx = x; ly = y; startX = at[0]; startY = at[1]; }
                    else if (action == MotionEvent.ACTION_MOVE) {
                        at[0] = startX + x - lx;
                        at[1] = startY + y - ly;
                        place.run();
                    }
                    return;
                }
                if (action == MotionEvent.ACTION_UP) { painting = false; return; }
                if (action == MotionEvent.ACTION_DOWN) {
                    keep.run();
                    painting = true;
                    lx = x;
                    ly = y;
                    long r = 0, g = 0, b = 0;
                    int n = 0;
                    for (int yy = (int) y - 3; yy <= (int) y + 3; yy++)
                        for (int xx = (int) x - 3; xx <= (int) x + 3; xx++) {
                            if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue;
                            int p = px[yy * w + xx];
                            r += p >> 16 & 255;
                            g += p >> 8 & 255;
                            b += p & 255;
                            n++;
                        }
                    if (n > 0) { sr = (int) (r / n); sg = (int) (g / n); sb = (int) (b / n); }
                }
                if (!painting) return;
                float r = Math.max(2, s.dp(size[0]) / 2f / v.scale());
                float edge = Math.max(.05f, soft[0] / 100f);
                int steps = 1 + (int) (Math.hypot(x - lx, y - ly) / Math.max(1, r / 4));
                byte[] m = mask[tool[0]];
                for (int k = 1; k <= steps; k++) {
                    float cx = lx + (x - lx) * k / steps, cy = ly + (y - ly) * k / steps;
                    for (int yy = Math.max(0, (int) (cy - r)); yy <= Math.min(h - 1, (int) (cy + r)); yy++)
                        for (int xx = Math.max(0, (int) (cx - r)); xx <= Math.min(w - 1, (int) (cx + r)); xx++) {
                            float d = (float) Math.hypot(xx - cx, yy - cy) / r;
                            if (d > 1) continue;
                            int i = yy * w + xx;
                            float amount = Math.min(1, (1 - d) / edge);
                            if (guard[tool[0]] && !wipe[0]) amount *= alike(px[i], sr, sg, sb);
                            int value = Math.round(255 * amount);
                            if (wipe[0]) m[i] = (byte) Math.max(0, (m[i] & 255) - value);
                            else if (value > (m[i] & 255)) m[i] = (byte) value;
                        }
                }
                lx = x;
                ly = y;
                used[0] = true;
                draw.run();
            }
        };
        s.work.addView(v);
        s.headButton("undo", () -> {
            if (undo.isEmpty()) return;
            byte[][] old = undo.pop();
            for (int k = 0; k < 4; k++) mask[k] = old[k];
            draw.run();
        });
        android.widget.LinearLayout options = s.column();
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            options.removeAllViews();
            s.into = options;
            String[] tools = names.clone();
            tools[tool[0]] = "✓ " + tools[tool[0]];
            s.chips(tools, i -> { tool[0] = i; shape[0] = -1; wipe[0] = false; fill[0].run(); });
            String[] ways = new String[shapes[tool[0]].length + 1];
            ways[0] = "Fırça";
            for (int i = 1; i < ways.length; i++) ways[i] = "Kalıp: " + shapes[tool[0]][i - 1];
            ways[shape[0] + 1] = "✓ " + ways[shape[0] + 1];
            s.chips(ways, i -> {
                if (shape[0] < 0 && i > 0) a.toast("Kalıbı sürükleyerek yerine oturt, sonra Kalıbı bas");
                shape[0] = i - 1;
                if (shape[0] >= 0) place.run();
                fill[0].run();
            });
            if (shape[0] >= 0) {
                s.chips(new String[]{"✓ Kalıbı bas", mirror[0] ? "✓ Aynala" : "Aynala"}, i -> {
                    if (i == 0) {
                        keep.run();
                        for (int k = 0; k < placed.length; k++)
                            if ((placed[k] & 255) > (mask[tool[0]][k] & 255)) mask[tool[0]][k] = placed[k];
                        used[0] = true;
                        a.toast("Eklendi. Diğer taraf için sürükle, gerekiyorsa Aynala");
                    } else {
                        mirror[0] = !mirror[0];
                        place.run();
                        fill[0].run();
                    }
                });
                s.slider("Genişlik", 20, 300, form[0], p -> { form[0] = p; place.run(); });
                s.slider("Yükseklik", 20, 300, form[1], p -> { form[1] = p; place.run(); });
                s.slider("Açı", -90, 90, form[2], p -> { form[2] = p; place.run(); });
            } else {
                s.chips(new String[]{wipe[0] ? "✓ Silgi" : "Silgi", guard[tool[0]] ? "✓ Taşma koruması" : "Taşma koruması"}, i -> {
                    if (i == 0) wipe[0] = !wipe[0];
                    else guard[tool[0]] = !guard[tool[0]];
                    fill[0].run();
                });
                s.slider("Fırça boyutu", 4, 90, size[0], p -> { size[0] = p; v.invalidate(); });
                options.addView(v.liftSlider());
            }
            s.slider("Yoğunluk", 0, 100, strength[tool[0]], p -> { strength[tool[0]] = p; draw.run(); });
            s.slider("Kenar yumuşaklığı", 0, 100, soft[0], p -> { soft[0] = p; place.run(); });
            if (tool[0] != 2) options.addView(Ui.colors(a, color[tool[0]].clone(), false, c -> {
                color[tool[0]][0] = c[0];
                draw.run();
            }));
            s.chips(new String[]{"Önce / sonra"}, i -> { before[0] = !before[0]; draw.run(); });
            v.invalidate();
        };
        s.controls.addView(options);
        fill[0].run();
        s.done = () -> {
            if (!used[0]) return;
            before[0] = false;
            shape[0] = -1;
            draw.run();
            a.replaceKeepingSize(l, work);
        };
        s.show();
    }

    /** 1 for pixels of the colour the stroke began on, fading to 0 for others (skin beside lips). */
    private static float alike(int p, int r, int g, int b) {
        int pr = p >> 16 & 255, pg = p >> 8 & 255, pb = p & 255;
        float d = Math.abs((pr - pg) - (r - g)) + Math.abs((pg - pb) - (g - b))
                + Math.abs((pr + pg + pb) - (r + g + b)) / 12f;
        return Math.max(0, Math.min(1, (46 - d) / 18));
    }

    /** Draws a ready-made make-up shape into the mask. */
    private static void stencil(byte[] out, int w, int h, int tool, int which, float x, float y, float sx, float sy,
            int angle, boolean mirror, int soft) {
        Path p = new Path();
        if (tool == 0) {
            float up = which == 1 ? 1.25f : which == 3 ? .65f : 1, low = which == 1 ? 1.3f : which == 3 ? .7f : 1;
            float bow = which == 2 ? .24f : .12f;
            p.moveTo(-1, 0);
            p.cubicTo(-.7f, -.15f * up, -.4f, -.52f * up, -.18f, -.44f * up);
            p.quadTo(0, (-.44f + bow) * up, .18f, -.44f * up);
            p.cubicTo(.4f, -.52f * up, .7f, -.15f * up, 1, 0);
            p.cubicTo(.6f, .45f * low, .28f, .56f * low, 0, .56f * low);
            p.cubicTo(-.28f, .56f * low, -.6f, .45f * low, -1, 0);
        } else if (tool == 1) {
            if (which == 0) p.addOval(-1, -.65f, 1, .65f, Path.Direction.CW);
            else {
                p.moveTo(-1, .35f);
                p.cubicTo(-.5f, -.2f, .3f, -.6f, 1, -.55f);
                p.cubicTo(.8f, .05f, -.1f, .6f, -1, .35f);
            }
        } else if (tool == 2) {
            p.moveTo(-1, -.05f);
            p.quadTo(0, -.22f, 1, -.05f);
            p.quadTo(0, .5f, -1, -.05f);
        } else {
            p.moveTo(-1, .2f);
            p.cubicTo(-.6f, -.55f, .5f, -.65f, 1, -.15f);
            if (which == 1) p.lineTo(1.4f, -.5f);
            p.quadTo(1.15f, -.1f, 1, .02f);
            p.cubicTo(.5f, -.22f, -.5f, -.14f, -1, .2f);
        }
        p.close();
        Matrix m = new Matrix();
        m.setScale(mirror ? -sx : sx, sy);
        m.postRotate(angle);
        m.postTranslate(x, y);
        p.transform(m);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        float blur = Math.min(sx, sy) * soft / 100f * (tool == 1 ? .8f : .25f);
        if (blur > .5f) paint.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        java.util.Arrays.fill(out, (byte) 0);
        RectF box = new RectF();                  // only the shape's own surroundings are drawn, so dragging stays smooth
        p.computeBounds(box, true);
        box.inset(-2 * blur - 2, -2 * blur - 2);
        if (!box.intersect(0, 0, w, h)) return;
        int left = (int) box.left, top = (int) box.top;
        int bw = Math.min(w - left, (int) Math.ceil(box.width()) + 1), bh = Math.min(h - top, (int) Math.ceil(box.height()) + 1);
        if (bw <= 0 || bh <= 0) return;
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.translate(-left, -top);
        c.drawPath(p, paint);
        int[] row = new int[bw];
        for (int yy = 0; yy < bh; yy++) {
            b.getPixels(row, 0, bw, 0, yy, bw, 1);
            for (int xx = 0; xx < bw; xx++) out[(top + yy) * w + left + xx] = (byte) (row[xx] >>> 24);
        }
        b.recycle();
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
        v.brush = () -> tool[0] == 0 ? 0f : s.dp(o[2]) / 2f;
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
        s.slider("Fırça boyutu", 8, 120, o[2], p -> { o[2] = p; v.invalidate(); });
        s.into.addView(v.liftSlider());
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
