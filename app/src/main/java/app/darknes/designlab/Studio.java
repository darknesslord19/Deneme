package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.MotionEvent;
import android.widget.EditText;

/** Photo tools: sharpen and enlarge, skin retouch, object removal, cast shadow, text behind the subject. */
final class Studio {
    // ---------- sharpen and enlarge ----------

    static void sharpen(MainActivity a, Layer l) {
        Screen s = new Screen(a, "enhance", "Netleştir");
        Bitmap src = l.image;
        int iw = src.getWidth(), ih = src.getHeight();
        int[] o = {60, 20, 1};                  // sharpness, noise cleaning, enlargement index
        // the preview is a full-resolution piece from the middle, so what is seen is what comes out
        int cw = Math.min(iw, 420), ch = Math.min(ih, 420);
        int[] at = {(iw - cw) / 2, (ih - ch) / 2};
        Bitmap shown = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        BoardView v = new BoardView(a, shown);
        v.zoomable = true;
        v.margin = .98f;
        boolean[] before = {false};
        Runnable draw = () -> {
            int[] px = new int[cw * ch];
            src.getPixels(px, 0, cw, at[0], at[1], cw, ch);
            if (!before[0]) px = Enhance.sharpen(px, cw, ch, o[0], o[1], 1.2f);
            shown.setPixels(px, 0, cw, 0, 0, cw, ch);
            v.invalidate();
        };
        v.touch = new BoardView.Touch() {
            float x0, y0;
            public void on(int action, float x, float y) {
                if (action == MotionEvent.ACTION_DOWN) { x0 = x; y0 = y; }
                else if (action == MotionEvent.ACTION_UP) {
                    int nx = Math.max(0, Math.min(iw - cw, at[0] - Math.round(x - x0)));
                    int ny = Math.max(0, Math.min(ih - ch, at[1] - Math.round(y - y0)));
                    at[0] = nx;
                    at[1] = ny;
                    draw.run();
                }
            }
        };
        s.work.addView(v);
        s.controls.addView(s.text("Başka bir yere bakmak için resmi sürükleyip bırak.", 12));
        s.chips(new String[]{"Önce / sonra"}, i -> { before[0] = !before[0]; draw.run(); a.toast(before[0] ? "Önce" : "Sonra"); });
        s.slider("Netlik", 0, 100, o[0], p -> { o[0] = p; draw.run(); });
        s.slider("Gren temizleme", 0, 100, o[1], p -> { o[1] = p; draw.run(); });
        String[] sizes = {"Aynı boyut", "2 kat piksel", "4 kat piksel"};
        android.widget.TextView note = s.text("", 12);
        Runnable say = () -> {
            int[] n = enlarged(iw, ih, o[2]);
            note.setText(sizes[o[2]] + ": " + iw + "×" + ih + " → " + n[0] + "×" + n[1]);
        };
        s.chips(sizes, i -> { o[2] = i; say.run(); });
        s.controls.addView(note);
        say.run();
        draw.run();
        s.done = () -> {
            a.toast("Netleştiriliyor…");
            int[] n = enlarged(iw, ih, o[2]);
            new Thread(() -> {
                try {
                    int[] px = Fx.pixels(src);
                    int w = iw, h = ih;
                    if (o[1] > 0) px = Enhance.sharpen(px, w, h, 0, o[1], 1);          // clean before enlarging
                    if (n[0] != w || n[1] != h) {
                        px = Enhance.resize(px, w, h, n[0], n[1]);
                        w = n[0];
                        h = n[1];
                    }
                    px = Enhance.sharpen(px, w, h, o[0], 0, 1.2f * Math.max(1, w / (float) iw * .7f));
                    Bitmap out = Fx.of(px, w, h);
                    a.runOnUiThread(() -> { a.replaceKeepingSize(l, out); a.toast("Hazır"); });
                } catch (OutOfMemoryError e) {
                    a.runOnUiThread(() -> a.toast("Resim bu boyut için çok büyük"));
                }
            }).start();
        };
        s.show();
    }

    private static int[] enlarged(int w, int h, int choice) {
        float k = choice == 0 ? 1 : choice == 1 ? 2 : 4;
        k = Math.max(1, Math.min(k, 4096f / Math.max(w, h)));
        return new int[]{Math.round(w * k), Math.round(h * k)};
    }

    // ---------- skin ----------

    static void skin(MainActivity a, Layer l) {
        Screen s = new Screen(a, "face", "Cilt Güzelleştir");
        Bitmap small = Fx.fitInside(l.image, 900).copy(Bitmap.Config.ARGB_8888, false);
        int w = small.getWidth(), h = small.getHeight();
        int[] px = Fx.pixels(small);
        byte[] mask = Skin.find(px, w, h);
        int[] o = {65, 50, 20, 40};             // smoothing, spots, brightness, evenness
        int[] tool = {0}, size = {36};
        Bitmap shown = small.copy(Bitmap.Config.ARGB_8888, true);
        BoardView v = new BoardView(a, shown);
        v.zoomable = true;
        v.margin = .96f;
        v.brush = () -> tool[0] == 0 ? 0f : s.dp(size[0]) / 2f;
        boolean[] before = {false}, showArea = {false};
        Runnable draw = () -> {
            int[] out = before[0] ? px : Skin.apply(px, mask, w, h, o[0], o[1], o[2], o[3]);
            if (showArea[0]) {
                out = out.clone();
                for (int i = 0; i < out.length; i++)
                    if ((mask[i] & 255) > 127) out[i] = out[i] & 0xFF000000 | ((out[i] >> 1) & 0x7F007F) | 0x00B000;
            }
            shown.setPixels(out, 0, w, 0, 0, w, h);
            v.invalidate();
        };
        v.touch = (action, x, y) -> {
            if (tool[0] == 0) return;
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                showArea[0] = true;
                dab(mask, w, h, x, y, Math.max(2, s.dp(size[0]) / 2f / v.scale()), (byte) (tool[0] == 1 ? 255 : 0));
                int[] out = px.clone();
                for (int i = 0; i < out.length; i++)
                    if ((mask[i] & 255) > 127) out[i] = out[i] & 0xFF000000 | ((out[i] >> 1) & 0x7F007F) | 0x00B000;
                shown.setPixels(out, 0, w, 0, 0, w, h);
            } else if (action == MotionEvent.ACTION_UP) {
                showArea[0] = false;
                draw.run();
            }
        };
        s.work.addView(v);
        s.chips(new String[]{"Ayar", "Cilt ekle", "Cilt çıkar"}, i -> {
            tool[0] = i;
            showArea[0] = false;
            draw.run();
            if (i > 0) a.toast("Parmağınla boya");
        });
        s.chips(new String[]{"Önce / sonra", "Cilt alanını göster"}, i -> {
            if (i == 0) before[0] = !before[0];
            else showArea[0] = !showArea[0];
            draw.run();
        });
        s.slider("Pürüzsüzlük", 0, 100, o[0], p -> { o[0] = p; draw.run(); });
        s.slider("Leke ve sivilce azaltma", 0, 100, o[1], p -> { o[1] = p; draw.run(); });
        s.slider("Aydınlatma", 0, 100, o[2], p -> { o[2] = p; draw.run(); });
        s.slider("Ton eşitleme", 0, 100, o[3], p -> { o[3] = p; draw.run(); });
        s.slider("Fırça boyutu", 8, 120, size[0], p -> { size[0] = p; v.invalidate(); });
        v.invalidate();
        s.into.addView(v.liftSlider());
        s.done = () -> {
            Bitmap big = Fx.fitInside(l.image, 2000).copy(Bitmap.Config.ARGB_8888, false);
            int bw = big.getWidth(), bh = big.getHeight();
            int[] grey = new int[w * h];
            for (int i = 0; i < grey.length; i++) grey[i] = (mask[i] & 255) << 24;
            int[] scaled = Fx.pixels(Bitmap.createScaledBitmap(Fx.of(grey, w, h), bw, bh, true));
            byte[] area = new byte[bw * bh];
            for (int i = 0; i < area.length; i++) area[i] = (byte) (scaled[i] >>> 24);
            a.replaceKeepingSize(l, Fx.of(Skin.apply(Fx.pixels(big), area, bw, bh, o[0], o[1], o[2], o[3]), bw, bh));
        };
        draw.run();
        s.show();
        // where the model finds a person, the background is taken out of the skin area
        Ai.mask(a, small, sure -> {
            for (int i = 0; i < mask.length; i++) if (sure[i] < .5f) mask[i] = 0;
            draw.run();
        }, reason -> {});
    }

    private static void dab(byte[] mask, int w, int h, float cx, float cy, float r, byte value) {
        for (int y = Math.max(0, (int) (cy - r)); y <= Math.min(h - 1, (int) (cy + r)); y++)
            for (int x = Math.max(0, (int) (cx - r)); x <= Math.min(w - 1, (int) (cx + r)); x++)
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r) mask[y * w + x] = value;
    }

    // ---------- eye colour ----------

    static void eyes(MainActivity a, Layer l) {
        Screen s = new Screen(a, "eye", "Göz Rengi");
        Bitmap work = Fx.fitInside(l.image, 2000).copy(Bitmap.Config.ARGB_8888, true);
        int w = work.getWidth(), h = work.getHeight();
        int[] px = Fx.pixels(work);
        byte[] erased = new byte[w * h];
        java.util.ArrayList<float[]> eyes = new java.util.ArrayList<>();      // x, y, radius, colour
        int[] color = {0xFF3D7FC4};
        int[] o = {65, 20};                     // strength, brightening
        int[] tool = {0}, held = {-1};
        boolean[] before = {false};
        BoardView v = new BoardView(a, work);
        v.zoomable = true;
        v.margin = .98f;
        int[] out = px.clone();
        Runnable draw = () -> {
            System.arraycopy(px, 0, out, 0, px.length);
            if (!before[0])
                for (float[] e : eyes)
                    Iris.tint(px, out, erased, w, h, e[0], e[1], e[2], (int) e[3], o[0] / 100f, o[1] / 100f);
            work.setPixels(out, 0, w, 0, 0, w, h);
            v.invalidate();
        };
        v.overlay = (c, m) -> {
            if (before[0]) return;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s.dp(1));
            p.setColor(Color.WHITE);
            for (int i = 0; i < eyes.size(); i++) {
                float[] at = {eyes.get(i)[0], eyes.get(i)[1]};
                m.mapPoints(at);
                if (i == held[0]) c.drawCircle(at[0], at[1], m.mapRadius(eyes.get(i)[2]), p);
                else c.drawCircle(at[0], at[1], s.dp(2), p);
            }
        };
        float[] radius = {Math.max(w, h) / 45f};
        v.touch = (action, x, y) -> {
            if (tool[0] == 1) {                 // wipe colour that spilled onto the lid
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    dab(erased, w, h, x, y, Math.max(1.5f, s.dp(7) / v.scale()), (byte) 1);
                    draw.run();
                }
                return;
            }
            if (action == MotionEvent.ACTION_DOWN) {
                held[0] = -1;
                for (int i = 0; i < eyes.size(); i++)
                    if (Math.hypot(x - eyes.get(i)[0], y - eyes.get(i)[1]) < eyes.get(i)[2] * 1.5f) held[0] = i;
                if (held[0] < 0) {
                    eyes.add(new float[]{x, y, radius[0], color[0]});
                    held[0] = eyes.size() - 1;
                }
                draw.run();
            } else if (action == MotionEvent.ACTION_MOVE && held[0] >= 0) {
                eyes.get(held[0])[0] = x;
                eyes.get(held[0])[1] = y;
                draw.run();
            } else if (action == MotionEvent.ACTION_CANCEL) {
                if (held[0] >= 0 && held[0] < eyes.size()) eyes.remove(held[0]);
                held[0] = -1;
                draw.run();
            }
        };
        s.work.addView(v);
        s.controls.addView(s.text("Resmi iki parmakla yaklaştır, sonra göz bebeğinin ortasına dokun. Halkayı sürükleyebilirsin.", 12));
        s.chips(new String[]{"Göz seç", "Taşanı sil"}, i -> { tool[0] = i; held[0] = -1; v.invalidate(); });
        s.chips(new String[]{"Önce / sonra", "Son gözü kaldır", "İki gözü de boya"}, i -> {
            if (i == 0) before[0] = !before[0];
            if (i == 1 && !eyes.isEmpty()) eyes.remove(eyes.size() - 1);
            if (i == 2) for (float[] e : eyes) e[3] = color[0];
            held[0] = -1;
            draw.run();
        });
        String[] names = {"Mavi", "Yeşil", "Ela", "Bal", "Gri", "Kahve", "Mor", "Turkuaz"};
        int[] tones = {0xFF3D7FC4, 0xFF4E9A62, 0xFF8A7B3A, 0xFFC98B2E, 0xFF8796A5, 0xFF6E4326, 0xFF7A5AB5, 0xFF1FA6A8};
        s.chips(names, i -> {
            color[0] = tones[i];
            for (float[] e : eyes) e[3] = color[0];
            draw.run();
        });
        s.slider("Göz bebeği dairesi", 4, Math.max(40, Math.max(w, h) / 10), Math.round(radius[0]), p -> {
            radius[0] = p;
            for (float[] e : eyes) e[2] = p;
            held[0] = eyes.size() - 1;
            draw.run();
        });
        s.slider("Renk gücü", 0, 100, o[0], p -> { o[0] = p; draw.run(); });
        s.slider("Parlaklaştır", 0, 100, o[1], p -> { o[1] = p; draw.run(); });
        s.controls.addView(Ui.colors(a, color, false, c -> {
            color[0] = c[0];
            for (float[] e : eyes) e[3] = color[0];
            draw.run();
        }));
        s.done = () -> {
            if (eyes.isEmpty()) return;
            before[0] = false;
            draw.run();
            a.replaceKeepingSize(l, work);
        };
        s.show();
    }

    // ---------- remove an object or repair a crack ----------

    static void remove(MainActivity a, Layer l) { remove(a, l.image, made -> a.replaceKeepingSize(l, made)); }

    static void remove(MainActivity a, Bitmap from, java.util.function.Consumer<Bitmap> keep) {
        Screen s = new Screen(a, "heal", "Nesne Sil / Onar");
        Bitmap[] work = {Fx.fitInside(from, 1400).copy(Bitmap.Config.ARGB_8888, true)};
        int w = work[0].getWidth(), h = work[0].getHeight();
        byte[] mask = new byte[w * h];
        int[] size = {30};
        boolean[] busy = {false}, changed = {false};
        java.util.ArrayDeque<Bitmap> undo = new java.util.ArrayDeque<>();
        Bitmap paint = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        BoardView v = new BoardView(a, work[0]);
        v.zoomable = true;
        v.margin = .96f;
        v.overlay = (c, m) -> c.drawBitmap(paint, m, null);
        v.brush = () -> s.dp(size[0]) / 2f;
        v.touch = new BoardView.Touch() {
            float lx, ly;
            byte[] held;                 // what was painted before this touch
            Bitmap heldPaint;
            public void on(int action, float x, float y) {
                if (busy[0]) return;
                if (action == MotionEvent.ACTION_CANCEL) {          // a second finger: take only this stroke back
                    if (held == null) return;
                    System.arraycopy(held, 0, mask, 0, mask.length);
                    paint.eraseColor(0);
                    new Canvas(paint).drawBitmap(heldPaint, 0, 0, null);
                    held = null;
                    return;
                }
                if (action == MotionEvent.ACTION_UP) return;
                if (action == MotionEvent.ACTION_DOWN) {
                    lx = x;
                    ly = y;
                    held = mask.clone();
                    heldPaint = paint.copy(Bitmap.Config.ARGB_8888, false);
                }
                float r = Math.max(2, s.dp(size[0]) / 2f / v.scale());
                int steps = 1 + (int) (Math.hypot(x - lx, y - ly) / Math.max(1, r / 3));
                Canvas c = new Canvas(paint);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0x99E0336F);
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
                for (int k = 0; k <= steps; k++) {
                    float cx = lx + (x - lx) * k / steps, cy = ly + (y - ly) * k / steps;
                    dab(mask, w, h, cx, cy, r, (byte) 1);
                    c.drawCircle(cx, cy, r, p);
                }
                lx = x;
                ly = y;
            }
        };
        s.work.addView(v);
        s.controls.addView(s.text("Silmek istediğin şeyin (çatlak, yazı, kişi) üstünü boya, sonra Sil'e bas. Çevresindeki dokuyla doldurulur.", 12));
        s.slider("Fırça boyutu", 6, 100, size[0], p -> { size[0] = p; v.invalidate(); });
        s.into.addView(v.liftSlider());
        s.chips(new String[]{"✨  Sil", "Boyamayı temizle"}, i -> {
            if (busy[0]) return;
            if (i == 1) {
                java.util.Arrays.fill(mask, (byte) 0);
                paint.eraseColor(0);
                v.invalidate();
                return;
            }
            boolean[] marked = new boolean[w * h];
            Rect box = new Rect(w, h, 0, 0);
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++)
                    if (mask[y * w + x] != 0) {
                        marked[y * w + x] = true;
                        box.left = Math.min(box.left, x); box.top = Math.min(box.top, y);
                        box.right = Math.max(box.right, x + 1); box.bottom = Math.max(box.bottom, y + 1);
                    }
            if (box.right <= box.left) { a.toast("Önce silinecek yeri boya"); return; }
            busy[0] = true;
            a.toast("Siliniyor…");
            undo.push(work[0].copy(Bitmap.Config.ARGB_8888, true));
            if (undo.size() > 6) undo.removeLast();
            // only the surroundings are searched: faster, and the fill comes from nearby
            int pad = Math.max(48, Math.max(box.width(), box.height()) * 2 / 3);
            int x0 = Math.max(0, box.left - pad), y0 = Math.max(0, box.top - pad);
            int cw = Math.min(w, box.right + pad) - x0, ch = Math.min(h, box.bottom + pad) - y0;
            int[] part = new int[cw * ch];
            work[0].getPixels(part, 0, cw, x0, y0, cw, ch);
            boolean[] hole = new boolean[cw * ch];
            for (int y = 0; y < ch; y++) System.arraycopy(marked, (y + y0) * w + x0, hole, y * cw, cw);
            Models.Model lama = Models.tool("lama");
            boolean smart = Models.has(a, lama) && AiRun.roomFor(a, 1_000_000_000L);
            new Thread(() -> {
                int[] made = null;
                if (smart)
                    try { made = AiRun.inpaint(a, part, hole, cw, ch); }
                    catch (Exception | OutOfMemoryError e) { android.util.Log.e("DesignLab", "lama", e); }
                boolean fell = made == null;
                int[] out = fell ? Inpaint.fill(part, hole, cw, ch) : made;
                a.runOnUiThread(() -> {
                    if (smart && fell) a.toast("LaMa çalışmadı, basit yöntem kullanıldı");
                    work[0].setPixels(out, 0, cw, x0, y0, cw, ch);
                    java.util.Arrays.fill(mask, (byte) 0);
                    paint.eraseColor(0);
                    changed[0] = true;
                    busy[0] = false;
                    v.invalidate();
                });
            }).start();
        });
        if (!Models.has(a, Models.tool("lama")))
            s.chips(new String[]{"Daha temiz silme: AI modelini indir"}, i -> AiTools.ready(a, "lama", 1_000_000_000L));
        s.headButton("undo", () -> {
            if (busy[0] || undo.isEmpty()) return;
            work[0] = undo.pop();
            v.bitmap = work[0];
            v.invalidate();
        });
        s.done = () -> { if (changed[0] && !busy[0]) keep.accept(work[0]); };
        s.show();
    }

    // ---------- cast shadow ----------

    static void shadow(MainActivity a, Layer l) {
        Bitmap object = Fx.fitInside(l.image, 800).copy(Bitmap.Config.ARGB_8888, false);
        int w = object.getWidth(), h = object.getHeight();
        int[] px = Fx.pixels(object);
        int left = w, top = h, right = 0, bottom = 0, clear = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if ((px[y * w + x] >>> 24) < 60) { clear++; continue; }
                left = Math.min(left, x); right = Math.max(right, x + 1);
                top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
            }
        if (right <= left || clear < px.length / 50) {
            a.toast("Önce arka planı sil: gölge nesnenin şeklinden çıkar");
            return;
        }
        Screen s = new Screen(a, "shadow", "Nesne Gölgesi");
        int ow = right - left, oh = bottom - top;
        Bitmap solid = Bitmap.createBitmap(object, left, top, ow, oh).extractAlpha();
        // the board has room around the picture for the shadow to fall into
        int mx = Math.max(w, h) / 2, my = Math.max(w, h) / 4;
        int bw = w + mx * 2, bh = h + my * 2;
        Bitmap shade = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Bitmap shown = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        float x0 = mx + left, y0 = my + top, x1 = mx + right, y1 = my + bottom;
        float lean = oh * .35f;
        float[] quad = {x0 + lean, y0 + oh * .12f, x1 + lean, y0 + oh * .12f, x1, y1, x0, y1};     // TL TR BR BL
        int[] o = {45, 8, 60};                  // darkness, softness, fading with distance
        BoardView v = new BoardView(a, shown);
        v.margin = .98f;
        Runnable draw = () -> {
            shade.eraseColor(0);
            Canvas c = new Canvas(shade);
            Matrix m = new Matrix();
            m.setPolyToPoly(new float[]{0, 0, ow, 0, ow, oh, 0, oh}, 0, quad, 0, 4);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setColor(0xFF000000);
            if (o[1] > 0) p.setMaskFilter(new BlurMaskFilter(o[1] * Math.max(w, h) / 800f, BlurMaskFilter.Blur.NORMAL));
            c.drawBitmap(solid, m, p);
            // darkest where it touches the object
            float farX = (quad[0] + quad[2]) / 2, farY = (quad[1] + quad[3]) / 2;
            float nearX = (quad[4] + quad[6]) / 2, nearY = (quad[5] + quad[7]) / 2;
            Paint fade = new Paint();
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            fade.setShader(new LinearGradient(nearX, nearY, farX, farY,
                    0xFF000000, (255 - o[2] * 255 / 100) << 24, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, bw, bh, fade);
            Canvas out = new Canvas(shown);
            out.drawColor(Theme.tint(0xFFF1F3EE));
            Paint dark = new Paint(Paint.FILTER_BITMAP_FLAG);
            dark.setAlpha(o[0] * 255 / 100);
            out.drawBitmap(shade, 0, 0, dark);
            out.drawBitmap(object, mx, my, null);
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 4; i++) {
                dot.setColor(Color.WHITE);
                out.drawCircle(quad[i * 2], quad[i * 2 + 1], bw / 60f, dot);
                dot.setColor(Ui.GREEN);
                out.drawCircle(quad[i * 2], quad[i * 2 + 1], bw / 90f, dot);
            }
            v.invalidate();
        };
        int[] held = {-1};
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_DOWN) {
                held[0] = -1;
                float best = bw / 8f;
                for (int i = 0; i < 4; i++) {
                    float d = (float) Math.hypot(x - quad[i * 2], y - quad[i * 2 + 1]);
                    if (d < best) { best = d; held[0] = i; }
                }
            } else if (action == MotionEvent.ACTION_MOVE && held[0] >= 0) {
                quad[held[0] * 2] = x;
                quad[held[0] * 2 + 1] = y;
                draw.run();
            }
        };
        s.work.addView(v);
        s.controls.addView(s.text("Dört köşeyi sürükleyerek gölgeyi yatır.", 12));
        s.slider("Koyuluk", 5, 100, o[0], p -> { o[0] = p; draw.run(); });
        s.slider("Yumuşaklık", 0, 40, o[1], p -> { o[1] = p; draw.run(); });
        s.slider("Uzakta solma", 0, 100, o[2], p -> { o[2] = p; draw.run(); });
        s.done = () -> {
            int[] sp = Fx.pixels(shade);
            int sl = bw, st = bh, sr = 0, sb = 0;
            for (int y = 0; y < bh; y++)
                for (int x = 0; x < bw; x++)
                    if ((sp[y * bw + x] >>> 24) > 2) {
                        sl = Math.min(sl, x); sr = Math.max(sr, x + 1);
                        st = Math.min(st, y); sb = Math.max(sb, y + 1);
                    }
            if (sr <= sl) return;
            Layer cast = l.copy();
            cast.image = Bitmap.createBitmap(shade, sl, st, sr - sl, sb - st);
            cast.opacity = o[0];
            cast.shadow = false;
            cast.reflection = false;
            cast.strokeWidth = 0;
            float ux = l.w / w, uy = l.h / h;
            cast.w = (sr - sl) * ux;
            cast.h = (sb - st) * uy;
            float dx = ((sl + sr) / 2f - bw / 2f) * ux, dy = ((st + sb) / 2f - bh / 2f) * uy;
            double turn = Math.toRadians(l.angle);
            cast.cx = l.cx + (float) (dx * Math.cos(turn) - dy * Math.sin(turn));
            cast.cy = l.cy + (float) (dx * Math.sin(turn) + dy * Math.cos(turn));
            a.putUnder(l, cast);
        };
        draw.run();
        s.show();
    }

    // ---------- text behind the subject ----------

    static void textBehind(MainActivity a, Layer photo) {
        EditText input = new EditText(a);
        input.setHint("Yazı");
        new Ask(a).setTitle("Kişinin arkasına yazılacak yazı").setView(Ui.form(input))
                .setNegativeButton("İptal", null)
                .setPositiveButton("Tamam", (d, i) -> {
                    String text = input.getText().toString().trim();
                    if (text.isEmpty()) return;
                    Ai.subject(a, photo.image, cut -> a.stackText(photo, cut, text),
                            () -> a.toast("Resimde öne alınacak bir konu bulunamadı"));
                }).show();
    }
}
