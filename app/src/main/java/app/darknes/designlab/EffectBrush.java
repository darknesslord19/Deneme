package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.Random;

/** Sprinkles sparkles, hearts, bubbles and the like along the finger; they become their own layer. */
final class EffectBrush {
    private static final String[] NAMES = {"Yıldız", "Işık tozu", "Neon kalp", "Mor kalp", "Baloncuk", "Çiçek",
            "Kelebek", "Bokeh", "Altın pul", "Yaprak", "Kar", "Konfeti"};

    static void open(MainActivity a) {
        Screen s = new Screen(a, "magic", "Efekt Fırçası");
        Page page = a.current();
        Bitmap back = Render.bitmap(page, Math.min(2000, Math.max(page.w, page.h)));
        Bitmap paint = Bitmap.createBitmap(back.getWidth(), back.getHeight(), Bitmap.Config.ARGB_8888);
        float unit = Math.max(back.getWidth(), back.getHeight()) / 1080f;
        int[] o = {60, 5, 0, 0};                 // size, density, pack, eraser
        float[] last = {0, 0};
        boolean[] used = {false};
        Random random = new Random();
        java.util.ArrayDeque<Bitmap> undo = new java.util.ArrayDeque<>(), redo = new java.util.ArrayDeque<>();
        BoardView v = new BoardView(a, paint);
        v.back = back;
        v.zoomable = true;
        v.margin = .96f;
        v.brush = () -> s.dp(o[0]) / 3f;
        v.touch = (action, x, y) -> {
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) return;
            float size = o[0] * unit;
            Canvas c = new Canvas(paint);
            if (action == MotionEvent.ACTION_DOWN) {
                undo.push(paint.copy(Bitmap.Config.ARGB_8888, false));
                if (undo.size() > 6) undo.removeLast();
                redo.clear();
                last[0] = x;
                last[1] = y;
                if (o[3] == 0) scatter(c, o[2], x, y, size, random);
                used[0] = true;
            }
            if (o[3] == 1) {
                Paint rub = new Paint(Paint.ANTI_ALIAS_FLAG);
                rub.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
                rub.setStyle(Paint.Style.STROKE);
                rub.setStrokeCap(Paint.Cap.ROUND);
                rub.setStrokeWidth(size * 1.6f);
                rub.setMaskFilter(new BlurMaskFilter(size * .25f, BlurMaskFilter.Blur.NORMAL));
                c.drawLine(last[0], last[1], x + .1f, y, rub);
                last[0] = x;
                last[1] = y;
                return;
            }
            float step = size * (1.9f - o[1] * .16f);
            float far = (float) Math.hypot(x - last[0], y - last[1]);
            if (far < step) return;
            int count = (int) (far / step);
            for (int i = 1; i <= count; i++)
                scatter(c, o[2], last[0] + (x - last[0]) * i * step / far, last[1] + (y - last[1]) * i * step / far, size, random);
            last[0] += (x - last[0]) * count * step / far;
            last[1] += (y - last[1]) * count * step / far;
        };
        s.work.addView(v);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout packs = s.row();
        hs.addView(packs);
        s.controls.addView(hs);
        TextView name = s.text(NAMES[0], 13);
        Runnable[] fill = {null};
        fill[0] = () -> {
            packs.removeAllViews();
            for (int i = 0; i < NAMES.length; i++) {
                int k = i;
                View tile = new View(a) {
                    @Override protected void onDraw(Canvas c) {
                        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                        p.setColor(0xFF15131C);
                        RectF box = new RectF(s.dp(2), s.dp(2), getWidth() - s.dp(2), getHeight() - s.dp(2));
                        c.drawRoundRect(box, s.dp(10), s.dp(10), p);
                        c.save();
                        c.clipRect(box);
                        Random same = new Random(k + 3);
                        stamp(c, k, getWidth() * .42f, getHeight() * .55f, getWidth() * .5f, same);
                        stamp(c, k, getWidth() * .72f, getHeight() * .28f, getWidth() * .3f, same);
                        c.restore();
                        if (k == o[2] && o[3] == 0) {
                            p.setStyle(Paint.Style.STROKE);
                            p.setStrokeWidth(s.dp(3));
                            p.setColor(Ui.GREEN);
                            c.drawRoundRect(box, s.dp(10), s.dp(10), p);
                        }
                    }
                };
                tile.setOnClickListener(x -> { o[2] = k; o[3] = 0; name.setText(T.t(NAMES[k])); fill[0].run(); });
                packs.addView(tile, s.dp(60), s.dp(60));
            }
        };
        fill[0].run();
        s.controls.addView(name);
        s.chips(new String[]{"Fırça", "Silgi"}, i -> {
            o[3] = i;
            name.setText(T.t(i == 1 ? "Silgi" : NAMES[o[2]]));
            fill[0].run();
        });
        s.slider("Boyut", 16, 200, o[0], p -> { o[0] = p; v.invalidate(); });
        s.slider("Yoğunluk", 1, 10, o[1], p -> o[1] = p);
        s.into.addView(v.liftSlider());
        s.headButton("undo", () -> swap(undo, redo, paint, v));
        s.headButton("redo", () -> swap(redo, undo, paint, v));
        s.done = () -> { if (used[0]) a.addPicture(paint, 1); };
        s.show();
    }

    private static void swap(java.util.ArrayDeque<Bitmap> from, java.util.ArrayDeque<Bitmap> to, Bitmap paint, View v) {
        if (from.isEmpty()) return;
        to.push(paint.copy(Bitmap.Config.ARGB_8888, false));
        Canvas c = new Canvas(paint);
        c.drawColor(0, PorterDuff.Mode.CLEAR);
        c.drawBitmap(from.pop(), 0, 0, null);
        v.invalidate();
    }

    private static void scatter(Canvas c, int pack, float x, float y, float size, Random r) {
        float jx = (r.nextFloat() - .5f) * size * 2.2f, jy = (r.nextFloat() - .5f) * size * 2.2f;
        stamp(c, pack, x + jx, y + jy, size * (.3f + .7f * r.nextFloat() * r.nextFloat() + .15f), r);
        for (int i = 0; i < 2; i++)                  // a few specks around each piece
            if (r.nextFloat() < .6f) dot(c, x + (r.nextFloat() - .5f) * size * 3, y + (r.nextFloat() - .5f) * size * 3,
                    size * (.04f + .06f * r.nextFloat()), pack == 2 ? 0xFFFF8FC7 : pack == 3 ? 0xFFC89BFF : pack == 8 ? 0xFFFFD873 : Color.WHITE);
    }

    private static void dot(Canvas c, float x, float y, float r, int colour) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(x, y, r * 2.6f, new int[]{colour, colour & 0x00FFFFFF | 0x55000000, colour & 0x00FFFFFF},
                new float[]{.2f, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r * 2.6f, p);
        p.setShader(null);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, r * .5f, p);
    }

    /** One piece of the chosen pack, about size across. */
    private static void stamp(Canvas c, int pack, float x, float y, float size, Random r) {
        float h = size / 2;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float turn = r.nextFloat() * 50 - 25;
        switch (pack) {
            case 0: {                                    // four-pointed sparkle
                dot(c, x, y, h * .22f, Color.WHITE);
                p.setColor(Color.WHITE);
                Path s = new Path();
                s.moveTo(x, y - h);
                s.quadTo(x + h * .08f, y - h * .08f, x + h, y);
                s.quadTo(x + h * .08f, y + h * .08f, x, y + h);
                s.quadTo(x - h * .08f, y + h * .08f, x - h, y);
                s.quadTo(x - h * .08f, y - h * .08f, x, y - h);
                c.drawPath(s, p);
                break;
            }
            case 1:
                for (int i = 0; i < 5; i++)
                    dot(c, x + (r.nextFloat() - .5f) * size, y + (r.nextFloat() - .5f) * size, size * (.03f + .08f * r.nextFloat()),
                            i % 2 == 0 ? 0xFFFFE9B0 : 0xFFBFE6FF);
                break;
            case 2:
            case 3: {                                    // glowing heart outline
                int colour = pack == 2 ? 0xFFFF4FA3 : 0xFFA45CFF;
                c.save();
                c.translate(x, y);
                c.rotate(turn);
                c.scale(h * .75f, h * .75f);
                Path heart = Figures.path(3);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(colour);
                p.setStrokeWidth(.34f);
                p.setAlpha(70);
                c.drawPath(heart, p);
                p.setAlpha(255);
                p.setStrokeWidth(.17f);
                c.drawPath(heart, p);
                p.setColor(0xFFFFE3F2);
                p.setStrokeWidth(.06f);
                c.drawPath(heart, p);
                c.restore();
                break;
            }
            case 4: {                                    // soap bubble
                p.setShader(new RadialGradient(x, y, h, new int[]{0x00FFFFFF, 0x1AFFFFFF, 0x99A8E8FF, 0xCCFFC4F0},
                        new float[]{0, .65f, .9f, 1}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, h, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1, size * .015f));
                p.setColor(0xCCFFFFFF);
                c.drawCircle(x, y, h, p);
                p.setStrokeWidth(Math.max(1, size * .06f));
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawArc(x - h * .68f, y - h * .68f, x + h * .68f, y + h * .68f, 195, 55, false, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x + h * .42f, y + h * .46f, size * .035f, p);
                break;
            }
            case 5: {                                    // blossom
                int[] soft = {0xFFFFB7C9, 0xFFFFFFFF, 0xFFFFD0A8, 0xFFD9C2FF};
                c.save();
                c.translate(x, y);
                c.rotate(r.nextFloat() * 360);
                p.setColor(soft[r.nextInt(soft.length)]);
                for (int i = 0; i < 5; i++) {
                    c.drawOval(-h * .3f, -h, h * .3f, -h * .08f, p);
                    c.rotate(72);
                }
                p.setColor(0xFFFFC93C);
                c.drawCircle(0, 0, h * .22f, p);
                c.restore();
                break;
            }
            case 6: {                                    // butterfly
                c.save();
                c.translate(x, y);
                c.rotate(turn * 1.6f);
                c.scale(h, h);
                Path wings = Figures.path(0);
                p.setShader(new RadialGradient(0, 0, 1, 0xFF7FF4FF, 0xFF0A8FD8, Shader.TileMode.CLAMP));
                c.drawPath(wings, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(.07f);
                p.setColor(0xFF062B4A);
                c.drawPath(wings, p);
                c.restore();
                break;
            }
            case 7: {                                    // out of focus light
                int[] warm = {0x66FFD27A, 0x55FF9E7A, 0x55FFF3C4, 0x4D9FD4FF};
                p.setColor(warm[r.nextInt(warm.length)]);
                c.drawCircle(x, y, h, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1, size * .03f));
                c.drawCircle(x, y, h, p);
                break;
            }
            case 8: {                                    // gold flakes
                int[] gold = {0xFFFFE08A, 0xFFE0A92E, 0xFFFFF4C8, 0xFFB98316};
                for (int i = 0; i < 4; i++) {
                    float cx = x + (r.nextFloat() - .5f) * size, cy = y + (r.nextFloat() - .5f) * size, s = size * (.08f + .12f * r.nextFloat());
                    Path flake = new Path();
                    float a0 = r.nextFloat() * 6.3f;
                    for (int k = 0; k < 4; k++) {
                        float a = a0 + k * 1.571f, d = s * (.5f + r.nextFloat() * .6f);
                        float px = cx + (float) Math.cos(a) * d, py = cy + (float) Math.sin(a) * d;
                        if (k == 0) flake.moveTo(px, py); else flake.lineTo(px, py);
                    }
                    p.setColor(gold[r.nextInt(gold.length)]);
                    c.drawPath(flake, p);
                }
                break;
            }
            case 9:
            case 10: {                                   // autumn leaf, snowflake
                int[] autumn = {0xFFE8722C, 0xFFC93A2B, 0xFFF0B02F, 0xFF9C4A1E};
                p.setColor(pack == 9 ? autumn[r.nextInt(autumn.length)] : 0xF2FFFFFF);
                Figures.stamp(c, pack == 9 ? 1 : 5, x, y, h, r.nextFloat() * 360, p);
                break;
            }
            default: {                                   // confetti
                int[] party = {0xFFFF4D6D, 0xFFFFC93C, 0xFF3DDC97, 0xFF4CC9F0, 0xFFB388FF};
                for (int i = 0; i < 4; i++) {
                    c.save();
                    c.translate(x + (r.nextFloat() - .5f) * size, y + (r.nextFloat() - .5f) * size);
                    c.rotate(r.nextFloat() * 360);
                    p.setColor(party[r.nextInt(party.length)]);
                    c.drawRoundRect(-size * .12f, -size * .05f, size * .12f, size * .05f, size * .02f, size * .02f, p);
                    c.restore();
                }
            }
        }
    }
}
