package app.darknes.designlab;

import android.graphics.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.widget.*;
import java.util.*;

/** Picture in a shape, colours from a picture, double exposure and the blur brush. */
final class PhotoTools {
    private static final String[] SHAPES = {"Yazı", "Daire", "Kalp", "Yıldız"};

    private static Bitmap sheet(int w, int h) { return Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888); }

    private static Bitmap limited(Bitmap b, int longest) {
        float k = Math.min(1, longest / (float) Math.max(b.getWidth(), b.getHeight()));
        Bitmap out = k < 1 ? Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true) : b;
        return out.copy(Bitmap.Config.ARGB_8888, true);
    }

    private static boolean ready(MainActivity a, Layer l) {
        if (l == null || l.image == null) { a.toast("Önce bir resim seç"); return false; }
        if (l.locked) { a.toast("Katman kilitli"); return false; }
        return true;
    }

    // ---------- picture inside a word or a shape ----------

    static void crop(MainActivity a, Layer l) {
        if (!ready(a, l)) return;
        final int board = 1000;
        Bitmap[] picture = {limited(l.image, 2000)};
        Bitmap shown = sheet(board, board);
        int[] shape = {0}, zoom = {100};
        float[] move = {0, 0}, last = {0, 0};
        String[] word = {"DARK"};

        Screen s = new Screen(a, "mask", "Kırpma maskesi");
        BoardView v = new BoardView(a, shown);
        v.margin = .96f;

        Runnable compose = () -> {
            shown.eraseColor(0);
            drawCrop(new Canvas(shown), picture[0], outline(shape[0], word[0]), zoom[0], move);
            v.invalidate();
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_MOVE) {
                move[0] += x - last[0];
                move[1] += y - last[1];
                compose.run();
            }
            last[0] = x;
            last[1] = y;
        };
        s.work.addView(v);
        s.controls.addView(Ui.segmented(a, SHAPES, null, 0, i -> { shape[0] = i; compose.run(); }));
        EditText text = new EditText(a);
        text.setSingleLine();
        text.setText(word[0]);
        text.setHint("Yazı");
        text.setTextColor(MainActivity.INK);
        text.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
            public void onTextChanged(CharSequence c, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { word[0] = e.toString(); shape[0] = 0; compose.run(); }
        });
        s.controls.addView(text);
        s.slider("Resmi büyüt %", 100, 300, 100, p -> { zoom[0] = p; compose.run(); });
        s.controls.addView(s.text("Resmi parmağınla sürükleyerek yerleştir", 12));
        s.controls.addView(s.button("Başka resim seç", false, () -> a.pickPictures(false, got -> {
            picture[0] = limited(got.get(0), 2000);
            move[0] = move[1] = 0;
            compose.run();
        })));
        s.done = () -> {
            Path path = outline(shape[0], word[0]);
            RectF box = new RectF();
            path.computeBounds(box, true);
            if (box.width() < 1 || box.height() < 1) return;
            float k = 1800 / Math.max(box.width(), box.height());
            Bitmap out = sheet(Math.round(box.width() * k), Math.round(box.height() * k));
            Canvas c = new Canvas(out);
            c.scale(k, k);
            c.translate(-box.left, -box.top);
            drawCrop(c, picture[0], path, zoom[0], move);
            float longest = Math.max(l.w, l.h), fit = longest / Math.max(out.getWidth(), out.getHeight());
            a.replaceSized(l, out, out.getWidth() * fit, out.getHeight() * fit);
        };
        compose.run();
        s.show();
    }

    private static void drawCrop(Canvas c, Bitmap picture, Path path, int zoom, float[] move) {
        float k = Math.max(1000f / picture.getWidth(), 1000f / picture.getHeight()) * zoom / 100f;
        float w = picture.getWidth() * k, h = picture.getHeight() * k;
        move[0] = Math.max(-(w - 100) / 2, Math.min((w - 100) / 2, move[0]));
        move[1] = Math.max(-(h - 100) / 2, Math.min((h - 100) / 2, move[1]));
        float x = 500 - w / 2 + move[0], y = 500 - h / 2 + move[1];
        BitmapShader paint = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate(x, y);
        paint.setLocalMatrix(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setShader(paint);
        c.drawPath(path, p);
    }

    /** The shape on a 1000 × 1000 board. */
    private static Path outline(int shape, String word) {
        Path path = new Path();
        if (shape == 0) {
            String t = (word.trim().isEmpty() ? "A" : word.trim()).toUpperCase(new Locale("tr"));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
            p.setTextSize(400);
            p.getTextPath(t, 0, t.length(), 0, 0, path);
            RectF r = new RectF();
            path.computeBounds(r, true);
            float wide = 960 / Math.max(1, r.width()), tall = Math.min(820 / Math.max(1, r.height()), wide * 2.2f);
            Matrix m = new Matrix();
            m.setTranslate(-r.centerX(), -r.centerY());
            m.postScale(wide, tall);
            m.postTranslate(500, 500);
            path.transform(m);
        } else if (shape == 1) path.addCircle(500, 500, 470, Path.Direction.CW);
        else if (shape == 2) Frames.heart(path, 500, 500, 440);
        else {
            for (int i = 0; i < 10; i++) {
                double angle = i * Math.PI / 5 - Math.PI / 2;
                float r = i % 2 == 0 ? 500 : 215;
                float x = 500 + (float) Math.cos(angle) * r, y = 540 + (float) Math.sin(angle) * r;
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
        }
        return path;
    }

    // ---------- colours taken from a picture ----------

    static int[] colours(Bitmap picture) {
        Bitmap small = limited(picture, 120);
        HashMap<Integer, long[]> found = new HashMap<>();
        for (int y = 0; y < small.getHeight(); y++)
            for (int x = 0; x < small.getWidth(); x++) {
                int c = small.getPixel(x, y);
                if (Color.alpha(c) < 200) continue;
                long[] e = found.computeIfAbsent((c >> 20 & 15) << 8 | (c >> 12 & 15) << 4 | (c >> 4 & 15), k -> new long[4]);
                e[0] += Color.red(c);
                e[1] += Color.green(c);
                e[2] += Color.blue(c);
                e[3]++;
            }
        ArrayList<long[]> list = new ArrayList<>(found.values());
        Collections.sort(list, (x, y) -> Long.compare(y[3], x[3]));
        ArrayList<Integer> out = new ArrayList<>();
        for (int apart : new int[]{90, 55, 25, 0})
            for (long[] e : list) {
                if (out.size() >= 6) break;
                int c = Color.rgb((int) (e[0] / e[3]), (int) (e[1] / e[3]), (int) (e[2] / e[3]));
                boolean near = false;
                for (int o : out)
                    near |= Math.hypot(Math.hypot(Color.red(o) - Color.red(c), Color.green(o) - Color.green(c)), Color.blue(o) - Color.blue(c)) <= apart;
                if (!near) out.add(c);
            }
        while (out.size() < 6) out.add(out.isEmpty() ? Color.BLACK : out.get(out.size() - 1));
        int[] result = new int[6];
        for (int i = 0; i < 6; i++) result[i] = out.get(i);
        return result;
    }

    static void palette(MainActivity a, Layer l) {
        if (!ready(a, l)) return;
        Page page = a.current();
        Page trial = new Page();
        trial.w = page.w;
        trial.h = page.h;
        trial.bg = page.bg == null ? null : page.bg.clone();
        for (Layer x : page.layers) trial.layers.add(x.copy());
        int[][] found = {colours(l.image)};
        int[] pick = {0}, target = {0};
        boolean[] used = {false};
        Bitmap[] shown = {Render.bitmap(trial, 900)};

        Screen s = new Screen(a, "palette", "Renk paleti");
        ImageView v = new ImageView(a);
        v.setImageBitmap(shown[0]);
        v.setPadding(s.dp(8), s.dp(8), s.dp(8), s.dp(8));
        s.work.addView(v);
        LinearLayout row = s.row();

        Runnable apply = () -> {
            int colour = found[0][pick[0]];
            int words = 0;
            for (Layer x : trial.layers) {
                if (!x.shape.equals("text") || x.image != null) continue;
                words++;
                if (target[0] == 0) {
                    x.fill = new int[]{colour};
                    x.spans = "";
                } else if (target[0] == 1) x.back = colour;
            }
            if (target[0] == 2) trial.bg = new int[]{colour};
            else if (words == 0) a.toast("Tuvalde yazı yok: önce yazı ekle ya da Arka plan'ı seç");
            used[0] = true;
            v.setImageBitmap(Render.bitmap(trial, 900));
        };
        Runnable[] fill = {null};
        fill[0] = () -> {
            row.removeAllViews();
            for (int i = 0; i < 6; i++) {
                final int k = i;
                TextView t = s.text(String.format("#%06X", found[0][i] & 0xFFFFFF), 9);
                t.setTextColor(Color.luminance(found[0][i]) > .4f ? Color.BLACK : Color.WHITE);
                t.setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.BOTTOM);
                t.setPadding(0, 0, 0, s.dp(4));
                android.graphics.drawable.GradientDrawable g = s.round(found[0][i], 12);
                g.setStroke(s.dp(2), pick[0] == i ? Color.WHITE : 0x33000000);
                t.setBackground(g);
                t.setOnClickListener(x -> { pick[0] = k; fill[0].run(); apply.run(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, s.dp(52), 1);
                p.setMargins(s.dp(2), 0, s.dp(2), 0);
                row.addView(t, p);
            }
        };
        fill[0].run();
        s.controls.addView(s.text("Resimden çıkan renkler, birine dokun", 12));
        s.controls.addView(row);
        s.controls.addView(Ui.segmented(a, new String[]{"Yazıya", "Yazı bandına", "Arka plana"}, null, 0, i -> target[0] = i));
        s.controls.addView(s.button("Başka resimden renk al", false, () -> a.pickPictures(false, got -> {
            found[0] = colours(got.get(0));
            pick[0] = 0;
            fill[0].run();
        })));
        s.done = () -> {
            if (!used[0]) return;
            page.snapshot();
            page.bg = trial.bg;
            for (int i = 0; i < page.layers.size() && i < trial.layers.size(); i++) {
                Layer x = page.layers.get(i), y = trial.layers.get(i);
                x.fill = y.fill;
                x.spans = y.spans;
                x.back = y.back;
            }
            a.redraw();
        };
        s.show();
    }

    // ---------- double exposure ----------

    static void exposure(MainActivity a, Layer l) {
        if (!ready(a, l)) return;
        a.toast("Portrenin içinde görünecek manzarayı seç");
        a.pickPictures(false, got -> exposure(a, l, got.get(0)));
    }

    private static void exposure(MainActivity a, Layer l, Bitmap view) {
        Bitmap who = limited(l.image, 1600);
        Bitmap[] scene = {limited(view, 2000)};
        Bitmap shown = sheet(who.getWidth(), who.getHeight());
        int[] mode = {0}, power = {85}, zoom = {100}, grey = {1};
        float[] move = {0, 0}, last = {0, 0};
        BlendMode[] modes = {BlendMode.SCREEN, BlendMode.MULTIPLY, BlendMode.OVERLAY};

        Screen s = new Screen(a, "blend", "Çift pozlama");
        BoardView v = new BoardView(a, shown);
        v.margin = .96f;

        Runnable compose = () -> {
            shown.eraseColor(0);
            Canvas c = new Canvas(shown);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            if (grey[0] == 1) {
                ColorMatrix m = new ColorMatrix();
                m.setSaturation(0);
                m.postConcat(new ColorMatrix(new float[]{1.25f, 0, 0, 0, -32, 0, 1.25f, 0, 0, -32, 0, 0, 1.25f, 0, -32, 0, 0, 0, 1, 0}));
                p.setColorFilter(new ColorMatrixColorFilter(m));
            }
            c.drawBitmap(who, 0, 0, p);
            Bitmap land = sheet(who.getWidth(), who.getHeight());
            Canvas g = new Canvas(land);
            float k = Math.max(who.getWidth() / (float) scene[0].getWidth(), who.getHeight() / (float) scene[0].getHeight()) * zoom[0] / 100f;
            float w = scene[0].getWidth() * k, h = scene[0].getHeight() * k;
            float x = (who.getWidth() - w) / 2 + move[0], y = (who.getHeight() - h) / 2 + move[1];
            g.drawBitmap(scene[0], null, new RectF(x, y, x + w, y + h), new Paint(Paint.FILTER_BITMAP_FLAG));
            Paint cut = new Paint();
            cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            g.drawBitmap(who, 0, 0, cut);
            Paint mix = new Paint();
            mix.setBlendMode(modes[mode[0]]);
            mix.setAlpha(power[0] * 255 / 100);
            c.drawBitmap(land, 0, 0, mix);
            v.invalidate();
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_MOVE) {
                move[0] += x - last[0];
                move[1] += y - last[1];
                compose.run();
            }
            last[0] = x;
            last[1] = y;
        };
        s.work.addView(v);
        s.controls.addView(Ui.segmented(a, new String[]{"Açık", "Koyu", "Kontrast"}, null, 0, i -> { mode[0] = i; compose.run(); }));
        s.slider("Manzara gücü %", 0, 100, power[0], p -> { power[0] = p; compose.run(); });
        s.slider("Manzarayı büyüt %", 100, 300, 100, p -> { zoom[0] = p; compose.run(); });
        s.controls.addView(Ui.segmented(a, new String[]{"Portre renkli", "Portre gri"}, null, 1, i -> { grey[0] = i; compose.run(); }));
        s.controls.addView(s.text("Manzarayı parmağınla kaydır. En güzeli arka planı silinmiş portreyle olur", 12));
        s.controls.addView(s.button("Manzara değiştir", false, () -> a.pickPictures(false, got -> {
            scene[0] = limited(got.get(0), 2000);
            move[0] = move[1] = 0;
            compose.run();
        })));
        s.done = () -> a.replaceKeepingSize(l, shown);
        compose.run();
        s.show();
    }

    // ---------- blur brush ----------

    static void blur(MainActivity a, Layer l) {
        if (!ready(a, l)) return;
        Bitmap base = limited(l.image, 2000);
        int wide = base.getWidth(), tall = base.getHeight();
        Bitmap shown = sheet(wide, tall), mask = Bitmap.createBitmap(wide, tall, Bitmap.Config.ALPHA_8);
        Bitmap[] soft = {null};
        int[] style = {0}, power = {55}, size = {70};
        ArrayDeque<Bitmap> undo = new ArrayDeque<>();
        boolean[] used = {false};
        float[] last = {0, 0};

        Screen s = new Screen(a, "blur", "Bulanık fırça");
        BoardView v = new BoardView(a, shown);
        v.zoomable = true;
        v.margin = .96f;
        v.brush = () -> s.dp(size[0]) / 2f;

        Runnable compose = () -> {
            shown.eraseColor(0);
            Canvas c = new Canvas(shown);
            c.drawBitmap(base, 0, 0, null);
            Bitmap part = sheet(wide, tall);
            Canvas g = new Canvas(part);
            g.drawBitmap(soft[0], 0, 0, null);
            Paint cut = new Paint();
            cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            g.drawBitmap(mask, 0, 0, cut);
            c.drawBitmap(part, 0, 0, null);
            v.invalidate();
        };
        Runnable effect = () -> {
            int longest = Math.max(wide, tall);
            // Flu shrinks and grows smoothly, mosaic keeps the hard squares
            float cell = Math.max(2, longest * (style[0] == 0 ? .004f + power[0] * .0004f : .006f + power[0] * .0005f));
            Bitmap small = Bitmap.createScaledBitmap(base, Math.max(1, Math.round(wide / cell)), Math.max(1, Math.round(tall / cell)), true);
            if (style[0] == 0) {
                Bitmap half = Bitmap.createScaledBitmap(small, Math.max(1, small.getWidth() / 2), Math.max(1, small.getHeight() / 2), true);
                small = Bitmap.createScaledBitmap(half, small.getWidth(), small.getHeight(), true);
            }
            soft[0] = sheet(wide, tall);
            Paint p = new Paint();
            p.setFilterBitmap(style[0] == 0);
            new Canvas(soft[0]).drawBitmap(small, null, new Rect(0, 0, wide, tall), p);
            compose.run();
        };
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_CANCEL) return;
            if (action == MotionEvent.ACTION_DOWN) {
                undo.push(mask.copy(Bitmap.Config.ALPHA_8, true));
                if (undo.size() > 8) undo.removeLast();
                last[0] = x;
                last[1] = y;
            }
            if (action == MotionEvent.ACTION_UP) return;
            Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
            pen.setStrokeCap(Paint.Cap.ROUND);
            float thick = Math.max(2, s.dp(size[0]) / v.scale());
            pen.setStrokeWidth(thick * .8f);
            pen.setMaskFilter(new BlurMaskFilter(Math.max(1, thick * .12f), BlurMaskFilter.Blur.NORMAL));
            new Canvas(mask).drawLine(last[0], last[1], x + .1f, y, pen);
            last[0] = x;
            last[1] = y;
            used[0] = true;
            compose.run();
        };
        s.work.addView(v);
        s.controls.addView(Ui.segmented(a, new String[]{"Flu", "Mozaik"}, null, 0, i -> { style[0] = i; effect.run(); }));
        s.slider("Güç", 5, 100, power[0], p -> { power[0] = p; effect.run(); });
        s.slider("Fırça boyutu", 10, 220, size[0], p -> { size[0] = p; v.invalidate(); });
        s.controls.addView(v.liftSlider());
        s.controls.addView(s.button("Temizle", false, () -> {
            undo.push(mask.copy(Bitmap.Config.ALPHA_8, true));
            mask.eraseColor(0);
            compose.run();
        }));
        s.headButton("undo", () -> {
            if (undo.isEmpty()) return;
            mask.eraseColor(0);
            new Canvas(mask).drawBitmap(undo.pop(), 0, 0, null);
            compose.run();
        });
        s.done = () -> { if (used[0]) a.replaceKeepingSize(l, shown); };
        effect.run();
        s.show();
    }
}
