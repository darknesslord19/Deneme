package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.widget.LinearLayout;

/** Brushing a picture see-through, like tulle: what lies under it shows where the finger has been. */
final class TulScreen {
    private static final String[] PATTERNS = {"Düz", "Tül", "Dantel", "Çizgili"};
    private static final int[] brush = {90, 55, 65, 45, 1, 0};       // size, softness, see-through, weave, pattern, restore

    static void open(MainActivity a, Layer l) {
        Page page = a.current();
        if (l == null || l.image == null) { a.toast("Önce üstteki resmi seç"); return; }
        if (l.locked) { a.toast("Katman kilitli"); return; }
        int index = page.layers.indexOf(l);
        if (index < 0) return;
        float k = Math.min(1, 1200f / Math.max(page.w, page.h));
        int wide = Math.max(1, Math.round(page.w * k)), tall = Math.max(1, Math.round(page.h * k));
        Bitmap under = sheet(wide, tall), over = sheet(wide, tall), above = sheet(wide, tall), shown = sheet(wide, tall);
        Canvas cu = new Canvas(under);
        cu.scale(k, k);
        Render.background(cu, page.bg, page.w, page.h);
        Render.layers(cu, page.layers.subList(0, index), k);
        Canvas co = new Canvas(over);
        co.scale(k, k);
        Render.layer(co, l, k);
        Canvas ca = new Canvas(above);
        ca.scale(k, k);
        Render.layers(ca, page.layers.subList(index + 1, page.layers.size()), k);

        Bitmap mask = Bitmap.createBitmap(wide, tall, Bitmap.Config.ALPHA_8), before = Bitmap.createBitmap(wide, tall, Bitmap.Config.ALPHA_8),
                line = Bitmap.createBitmap(wide, tall, Bitmap.Config.ALPHA_8), hole = Bitmap.createBitmap(wide, tall, Bitmap.Config.ALPHA_8),
                top = sheet(wide, tall);
        java.util.ArrayDeque<Bitmap> undo = new java.util.ArrayDeque<>(), redo = new java.util.ArrayDeque<>();
        boolean[] used = {false}, peek = {false};
        Path stroke = new Path();

        Screen s = new Screen(a, "tul", "Tül fırçası");
        BoardView v = new BoardView(a, shown);
        v.zoomable = true;
        v.margin = .96f;
        v.brush = () -> s.dp(brush[0]) / 2f;

        Runnable compose = () -> {
            shown.eraseColor(0);
            Canvas c = new Canvas(shown);
            if (peek[0]) c.drawBitmap(over, 0, 0, null);
            else {
                hole.eraseColor(0);
                Canvas h = new Canvas(hole);
                h.drawBitmap(mask, 0, 0, null);
                if (brush[4] > 0) {
                    Paint weave = new Paint(Paint.FILTER_BITMAP_FLAG);
                    BitmapShader tile = new BitmapShader(tile(brush[4], brush[3]), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                    Matrix size = new Matrix();
                    float unit = Math.max(.5f, Math.max(wide, tall) / 1000f);
                    size.setScale(unit, unit);
                    tile.setLocalMatrix(size);
                    weave.setShader(tile);
                    weave.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
                    h.drawRect(0, 0, wide, tall, weave);
                }
                top.eraseColor(0);
                Canvas t = new Canvas(top);
                t.drawBitmap(over, 0, 0, null);
                Paint out = new Paint();
                out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
                t.drawBitmap(hole, 0, 0, out);
                c.drawBitmap(under, 0, 0, null);
                c.drawBitmap(top, 0, 0, null);
            }
            c.drawBitmap(above, 0, 0, null);
            v.invalidate();
        };

        float[] last = {0, 0};
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) { stroke.reset(); return; }
            if (action == MotionEvent.ACTION_DOWN) {
                before.eraseColor(0);
                new Canvas(before).drawBitmap(mask, 0, 0, null);
                undo.push(before.copy(Bitmap.Config.ALPHA_8, true));
                if (undo.size() > 8) undo.removeLast();
                redo.clear();
                stroke.reset();
                stroke.moveTo(x, y);
                stroke.lineTo(x + .1f, y);
            } else if (stroke.isEmpty()) return;
            else stroke.quadTo(last[0], last[1], (x + last[0]) / 2, (y + last[1]) / 2);
            last[0] = x;
            last[1] = y;
            float size = Math.max(2, s.dp(brush[0]) / v.scale()), soft = brush[1] / 100f;
            line.eraseColor(0);
            Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeJoin(Paint.Join.ROUND);
            pen.setStrokeWidth(size * (1 - soft * .45f));
            if (soft > 0) pen.setMaskFilter(new BlurMaskFilter(Math.max(1, size * soft * .22f), BlurMaskFilter.Blur.NORMAL));
            new Canvas(line).drawPath(stroke, pen);
            mask.eraseColor(0);
            Canvas m = new Canvas(mask);
            m.drawBitmap(before, 0, 0, null);
            Paint mix = new Paint();
            mix.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            m.drawBitmap(line, 0, 0, mix);
            if (brush[5] == 0) {
                mix.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
                mix.setAlpha(brush[2] * 255 / 100);
                m.drawBitmap(line, 0, 0, mix);
            }
            used[0] = true;
            compose.run();
        };
        s.work.addView(v);

        LinearLayout body = s.column();
        Runnable[] tab = {null};
        int[] at = {0};
        tab[0] = () -> {
            body.removeAllViews();
            s.into = body;
            if (at[0] == 0) {
                body.addView(Ui.segmented(a, new String[]{"Altını göster", "Geri getir"}, null, brush[5], i -> brush[5] = i));
                s.slider("Şeffaflık %", 5, 100, brush[2], p -> brush[2] = p);
                s.slider("Fırça boyutu", 10, 220, brush[0], p -> { brush[0] = p; v.invalidate(); });
                s.slider("Kenar yumuşaklığı", 0, 100, brush[1], p -> brush[1] = p);
                body.addView(v.liftSlider());
                body.addView(Ui.segmented(a, new String[]{"Sonuç", "Önceki hali"}, null, peek[0] ? 1 : 0, i -> { peek[0] = i == 1; compose.run(); }));
            } else if (at[0] == 1) {
                body.addView(Ui.segmented(a, PATTERNS, null, brush[4], i -> { brush[4] = i; compose.run(); tab[0].run(); }));
                if (brush[4] > 0) s.slider("Doku belirginliği %", 5, 100, brush[3], p -> { brush[3] = p; compose.run(); });
                else body.addView(s.text("Düz: dokusuz, cam gibi şeffaflık", 12));
            } else {
                body.addView(s.button("Alt resim seç", true, () -> a.pickPictures(false, got -> {
                    if (got.isEmpty()) return;
                    s.dialog.dismiss();
                    Layer n = cover(got.get(0), page);
                    page.snapshot();
                    page.layers.add(Math.max(0, page.layers.indexOf(l)), n);
                    a.redraw();
                    open(a, l);
                })));
                body.addView(s.button("Üst resim seç", false, () -> a.pickPictures(false, got -> {
                    if (got.isEmpty()) return;
                    s.dialog.dismiss();
                    page.snapshot();
                    Bitmap b = got.get(0);
                    l.image = b;
                    l.h = l.w * b.getHeight() / Math.max(1, b.getWidth());
                    a.redraw();
                    open(a, l);
                })));
                if (index > 0 && page.layers.get(index - 1).image != null)
                    body.addView(s.button("Üst ile alttakini değiştir", false, () -> {
                        s.dialog.dismiss();
                        page.snapshot();
                        Layer below = page.layers.get(index - 1);
                        java.util.Collections.swap(page.layers, index - 1, index);
                        a.redraw();
                        open(a, below);
                    }));
            }
            s.into = s.controls;
        };
        s.controls.addView(Ui.segmented(a, new String[]{"Fırça", "Doku", "Resimler"}, null, 0, i -> { at[0] = i; tab[0].run(); }));
        s.controls.addView(body);
        tab[0].run();

        java.util.function.BiConsumer<java.util.ArrayDeque<Bitmap>, java.util.ArrayDeque<Bitmap>> step = (one, other) -> {
            if (one.isEmpty()) return;
            other.push(mask.copy(Bitmap.Config.ALPHA_8, true));
            mask.eraseColor(0);
            new Canvas(mask).drawBitmap(one.pop(), 0, 0, null);
            used[0] = true;
            compose.run();
        };
        s.headButton("undo", () -> step.accept(undo, redo));
        s.headButton("redo", () -> step.accept(redo, undo));
        s.done = () -> {
            if (!used[0]) return;
            peek[0] = false;
            compose.run();                                        // leaves the holes as they will be kept
            Bitmap result = l.image.copy(Bitmap.Config.ARGB_8888, true);
            Matrix toPage = new Matrix();                         // picture pixels to where they sit on the canvas
            toPage.setScale(l.w / result.getWidth(), l.h / result.getHeight());
            toPage.postTranslate(-l.w / 2, -l.h / 2);
            toPage.postRotate(l.angle);
            toPage.postTranslate(l.cx, l.cy);
            toPage.postScale(k, k);
            Matrix back = new Matrix();
            if (!toPage.invert(back)) return;
            Canvas c = new Canvas(result);
            c.concat(back);
            Paint out = new Paint(Paint.FILTER_BITMAP_FLAG);
            out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            c.drawBitmap(hole, 0, 0, out);
            page.snapshot();
            l.image = result;
            a.redraw();
        };
        compose.run();
        s.show();
    }

    private static Bitmap sheet(int w, int h) { return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); }

    /** A picture laid over the whole canvas. */
    private static Layer cover(Bitmap b, Page page) {
        Layer n = new Layer();
        n.image = b;
        float k = Math.max(page.w / (float) b.getWidth(), page.h / (float) b.getHeight());
        n.w = b.getWidth() * k;
        n.h = b.getHeight() * k;
        n.cx = page.w / 2f;
        n.cy = page.h / 2f;
        return n;
    }

    /** 12×12 weave: full where the gaps are, fainter on the threads. */
    private static Bitmap tile(int kind, int strength) {
        Bitmap b = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 12; y++)
            for (int x = 0; x < 12; x++) {
                boolean thread;
                if (kind == 1) thread = x % 6 < 2 || y % 6 < 2;
                else if (kind == 2) {
                    double d = Math.hypot(x - 5.5, y - 5.5);
                    thread = d > 2.5 && d < 5.5 || x < 3 && y < 3 || x >= 9 && y >= 9;
                } else thread = y % 6 < 3;
                b.setPixel(x, y, thread ? Math.round(255 * (100 - strength) / 100f) << 24 : 0xFF000000);
            }
        return b;
    }
}
