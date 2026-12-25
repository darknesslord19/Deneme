package app.darknes.designlab;

import android.graphics.*;
import android.view.Gravity;
import android.widget.*;
import java.util.Random;

/** Putting a new background behind the subject, and frames around a picture. */
final class Backdrop {
    static final String[] SCENES = {"Gün batımı", "Okyanus", "Gece yıldızları", "Stüdyo", "Bokeh", "Mermer", "Ahşap",
            "Kağıt", "Pastel", "Neon ızgara", "Tepeler", "Güneş ışınları"};

    static void change(MainActivity a, Layer l) {
        Bitmap b = Fx.fitInside(l.image, 1800).copy(Bitmap.Config.ARGB_8888, false);
        a.toast("Konu ayrılıyor…");
        Ai.subject(a, b, cut -> screen(a, l, b, cut), () -> {
            int w = b.getWidth(), h = b.getHeight();
            int[] px = Fx.pixels(b);
            byte[] mask = new byte[w * h];
            for (int i = 0; i < mask.length; i++) mask[i] = (byte) (px[i] >>> 24);
            Matte.fromBorder(px, mask, w, h);
            Matte.refine(px, mask, w, h);
            for (int i = 0; i < px.length; i++) px[i] = px[i] & 0xFFFFFF | (mask[i] & 255) << 24;
            a.toast("Basit ayırma kullanıldı");
            screen(a, l, b, Fx.of(px, w, h));
        });
    }

    private static void screen(MainActivity a, Layer l, Bitmap b, Bitmap cut) {
        Screen s = new Screen(a, "bg_ai", "Arka Plan Değiştir");
        int w = b.getWidth(), h = b.getHeight();
        Bitmap shown = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Bitmap back = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        int[] soft = {0};
        BoardView v = new BoardView(a, shown);
        v.zoomable = true;
        v.margin = .95f;
        Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
        Runnable compose = () -> {
            shown.eraseColor(0);
            Canvas c = new Canvas(shown);
            c.drawBitmap(soft[0] > 0 ? Fx.blur(back, soft[0]) : back, null, new Rect(0, 0, w, h), smooth);
            c.drawBitmap(cut, null, new Rect(0, 0, w, h), smooth);
            v.invalidate();
        };
        java.util.function.Consumer<Bitmap> cover = picture -> {
            back.eraseColor(0);
            float k = Math.max(w / (float) picture.getWidth(), h / (float) picture.getHeight());
            Matrix m = new Matrix();
            m.setScale(k, k);
            m.postTranslate((w - picture.getWidth() * k) / 2, (h - picture.getHeight() * k) / 2);
            new Canvas(back).drawBitmap(picture, m, smooth);
            compose.run();
        };
        s.work.addView(v);
        s.controls.addView(s.text("Hazır arka planlar", 13));
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = s.row();
        for (int i = 0; i < SCENES.length; i++) {
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView tile = new ImageView(a);
            tile.setImageBitmap(scene(i, 120, 150));
            tile.setPadding(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            tile.setBackground(s.round(Ui.CHIP, 12));
            cell.addView(tile, s.dp(64), s.dp(76));
            TextView name = s.text(SCENES[i], 10);
            name.setSingleLine();
            name.setGravity(Gravity.CENTER);
            cell.addView(name, s.dp(72), -2);
            cell.setOnClickListener(x -> { back.eraseColor(0); new Canvas(back).drawBitmap(scene(k, w, h), 0, 0, null); compose.run(); });
            row.addView(cell, s.dp(76), -2);
        }
        hs.addView(row);
        s.controls.addView(hs);
        s.chips(new String[]{"Galeriden resim", "Şeffaf", "Eski arka plan", "Eskiyi bulanık"}, i -> {
            if (i == 0) a.pickPictures(false, list -> { if (!list.isEmpty()) cover.accept(list.get(0)); });
            else if (i == 1) { back.eraseColor(0); compose.run(); }
            else {
                cover.accept(b);
                soft[0] = i == 3 ? 30 : 0;
                compose.run();
            }
        });
        s.controls.addView(Ui.colors(a, new int[]{0xFFFFFFFF}, true, c -> {
            back.eraseColor(0);
            Paint p = new Paint();
            if (c.length > 1) p.setShader(Render.shader(c, new RectF(0, 0, w, h)));
            else p.setColor(c[0]);
            new Canvas(back).drawRect(0, 0, w, h, p);
            compose.run();
        }));
        s.slider("Arka planı bulanıklaştır", 0, 80, soft[0], p -> { soft[0] = p; compose.run(); });
        s.done = () -> a.replaceKeepingSize(l, shown);
        cover.accept(b);
        s.show();
    }

    /** Backgrounds drawn by the app itself. */
    static Bitmap scene(int which, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random random = new Random(which * 31 + 5);
        float big = Math.max(w, h);
        int[][] two = {{0xFF2B1055, 0xFFFF9A62}, {0xFF0B486B, 0xFF9BE8E0}, {0xFF050A24, 0xFF2A2F66}, {0xFFF4F4F2, 0xFFB9BBB6},
                {0xFF1C1408, 0xFF5A3D1E}, {0xFFF6F4F1, 0xFFE4E0DA}, {0xFF8A5A34, 0xFF6B4226}, {0xFFF3E9D2, 0xFFE7D8B5},
                {0xFFFFD6E8, 0xFFCDE7FF}, {0xFF0A0A18, 0xFF2A0A4A}, {0xFFFFE7B8, 0xFF8FD3FF}, {0xFFFFB347, 0xFFFF7043}};
        p.setShader(new LinearGradient(0, 0, which == 8 ? w : 0, h, two[which][0], two[which][1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        if (which == 0) {
            p.setColor(0xFFFFE29A);
            c.drawCircle(w * .5f, h * .68f, big * .12f, p);
            p.setColor(0x99200A30);
            c.drawRect(0, h * .76f, w, h, p);
        } else if (which == 1 || which == 10) {
            int[] greens = which == 1 ? new int[]{0x55FFFFFF, 0x66126E82, 0xAA0B486B} : new int[]{0xFF9CCB86, 0xFF6FAE6A, 0xFF46804E};
            for (int k = 0; k < 3; k++) {
                Path wave = new Path();
                float y = h * (.62f + .12f * k);
                wave.moveTo(0, y);
                wave.cubicTo(w * .3f, y - h * .09f * (k % 2 == 0 ? 1 : -1), w * .65f, y + h * .09f * (k % 2 == 0 ? 1 : -1), w, y - h * .03f);
                wave.lineTo(w, h);
                wave.lineTo(0, h);
                p.setColor(greens[k]);
                c.drawPath(wave, p);
            }
        } else if (which == 2) {
            p.setColor(Color.WHITE);
            for (int i = 0; i < 160; i++) {
                p.setAlpha(80 + random.nextInt(175));
                c.drawCircle(random.nextFloat() * w, random.nextFloat() * h, big * (.001f + random.nextFloat() * .003f), p);
            }
        } else if (which == 3) {
            p.setShader(new RadialGradient(w / 2f, h * .4f, big * .7f, 0x99FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        } else if (which == 4) {
            int[] tones = {0xFFFFD27A, 0xFFFFAB5E, 0xFFFFF1CF, 0xFFE8C08A};
            for (int i = 0; i < 70; i++) {
                p.setColor(tones[random.nextInt(tones.length)]);
                p.setAlpha(25 + random.nextInt(90));
                c.drawCircle(random.nextFloat() * w, random.nextFloat() * h, big * (.015f + random.nextFloat() * .07f), p);
            }
        } else if (which == 5 || which == 6) {
            p.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < (which == 5 ? 14 : 90); i++) {
                Path vein = new Path();
                float x = random.nextFloat() * w, y = which == 5 ? random.nextFloat() * h : 0;
                vein.moveTo(x, y);
                for (int k = 0; k < 6; k++) {
                    float nx = x + (random.nextFloat() - .5f) * w * (which == 5 ? .45f : .03f);
                    float ny = y + (which == 5 ? (random.nextFloat() - .3f) * h * .2f : h / 6f + 1);
                    vein.quadTo(x + (random.nextFloat() - .5f) * w * .06f, (y + ny) / 2, nx, ny);
                    x = nx;
                    y = ny;
                }
                p.setStrokeWidth(big * (.001f + random.nextFloat() * .005f));
                p.setColor(which == 5 ? 0x55807A72 : random.nextBoolean() ? 0x553B2412 : 0x44B98A5C);
                c.drawPath(vein, p);
            }
            if (which == 6) {
                p.setStrokeWidth(big * .006f);
                p.setColor(0xAA2E1A0C);
                for (int i = 1; i < 4; i++) c.drawLine(w * i / 4f, 0, w * i / 4f, h, p);
            }
        } else if (which == 7) {
            for (int i = 0; i < w * h / 60; i++) {
                p.setColor(random.nextBoolean() ? 0x22806840 : 0x33FFFFFF);
                c.drawCircle(random.nextFloat() * w, random.nextFloat() * h, big * .0015f, p);
            }
        } else if (which == 8) {
            int[] tones = {0x55FFF3B0, 0x55C8F7C5, 0x55E2C9FF};
            for (int i = 0; i < 9; i++) {
                p.setColor(tones[i % 3]);
                c.drawCircle(random.nextFloat() * w, random.nextFloat() * h, big * (.08f + random.nextFloat() * .14f), p);
            }
        } else if (which == 9) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, big * .003f));
            p.setColor(0xFFE040FB);
            float horizon = h * .6f;
            for (int i = -8; i <= 8; i++) c.drawLine(w / 2f + i * w * .04f, horizon, w / 2f + i * w * .25f, h, p);
            for (float y = horizon, gap = h * .012f; y < h; y += gap, gap *= 1.35f) c.drawLine(0, y, w, y, p);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, h * .2f, 0, horizon, 0xFFFFD54F, 0xFFFF2E93, Shader.TileMode.CLAMP));
            c.drawArc(w / 2f - big * .18f, horizon - big * .18f, w / 2f + big * .18f, horizon + big * .18f, 180, 180, true, p);
        } else if (which == 11) {
            p.setColor(0x33FFFFFF);
            float r = big * 1.5f;
            for (int i = 0; i < 24; i += 2) c.drawArc(w / 2f - r, h * .55f - r, w / 2f + r, h * .55f + r, i * 15, 15, true, p);
        }
        return b;
    }

    // ---------- frames ----------

    private static final String[] FRAMES = {"Yok", "Beyaz", "Siyah", "Polaroid", "Altın", "Ahşap", "Çift çizgi",
            "Film şeridi", "Pul", "Yuvarlak köşe", "Gölgeli kart", "Gökkuşağı"};

    static void frame(MainActivity a, Layer l) {
        Screen s = new Screen(a, "canvases", "Çerçeve");
        Bitmap b = Fx.fitInside(l.image, 1800).copy(Bitmap.Config.ARGB_8888, false);
        Bitmap small = Fx.fitInside(b, 800);
        int[] o = {1, 40};
        BoardView v = new BoardView(a, framed(small, 1, 40));
        v.zoomable = true;
        v.margin = .93f;
        Runnable update = () -> {
            v.bitmap = framed(small, o[0], o[1]);
            v.invalidate();
        };
        s.work.addView(v);
        s.chips(FRAMES, i -> { o[0] = i; update.run(); });
        s.slider("Kalınlık", 5, 100, o[1], p -> { o[1] = p; update.run(); });
        s.done = () -> {
            if (o[0] == 0) return;
            Bitmap out = framed(b, o[0], o[1]);
            float grow = out.getWidth() / (float) b.getWidth(), tall = out.getHeight() / (float) b.getHeight();
            l.w *= grow;
            l.h *= tall;
            a.replaceKeepingSize(l, out);
        };
        s.show();
    }

    private static Bitmap framed(Bitmap b, int kind, int thick) {
        if (kind == 0) return b;
        int w = b.getWidth(), h = b.getHeight();
        float t = Math.max(3, Math.min(w, h) * thick / 100f * .16f);
        int bottom = (int) (kind == 3 ? t * 3.4f : t), side = (int) t;
        Bitmap out = Bitmap.createBitmap(w + side * 2, h + side + bottom, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF all = new RectF(0, 0, out.getWidth(), out.getHeight()), inner = new RectF(side, side, side + w, side + h);
        if (kind == 9 || kind == 10) {
            float r = t * 1.3f;
            if (kind == 10) p.setShadowLayer(t * .5f, 0, t * .2f, 0x80000000);
            p.setColor(Color.WHITE);
            RectF card = new RectF(inner);
            c.drawRoundRect(card, r, r, p);
            p.clearShadowLayer();
            p.setShader(new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            Matrix m = new Matrix();
            m.setTranslate(side, side);
            p.getShader().setLocalMatrix(m);
            c.drawRoundRect(card, r, r, p);
            return out;
        }
        if (kind == 1 || kind == 3 || kind == 8) p.setColor(0xFFFFFFFF);
        else if (kind == 2 || kind == 7) p.setColor(0xFF111111);
        else if (kind == 4) p.setShader(new LinearGradient(0, 0, all.right, all.bottom, new int[]{0xFF8A6D1D, 0xFFFFE9A0, 0xFFB8922E,
                0xFFFFF3C4, 0xFF8A6D1D}, null, Shader.TileMode.CLAMP));
        else if (kind == 5) p.setShader(new BitmapShader(scene(6, 400, 400), Shader.TileMode.MIRROR, Shader.TileMode.MIRROR));
        else if (kind == 6) p.setColor(0xFFF7F3E8);
        else p.setShader(new SweepGradient(all.centerX(), all.centerY(), new int[]{0xFFFF5252, 0xFFFFD740, 0xFF69F0AE, 0xFF40C4FF,
                0xFFB388FF, 0xFFFF5252}, null));
        c.drawRect(all, p);
        p.setShader(null);
        c.drawBitmap(b, null, inner, p);
        p.setStyle(Paint.Style.STROKE);
        if (kind == 4 || kind == 5) {
            p.setStrokeWidth(t * .14f);
            p.setColor(0x88000000);
            c.drawRect(inner, p);
            RectF line = new RectF(all);
            line.inset(t * .2f, t * .2f);
            c.drawRect(line, p);
        } else if (kind == 6) {
            p.setColor(0xFF1B2118);
            p.setStrokeWidth(t * .1f);
            RectF line = new RectF(inner);
            line.inset(-t * .25f, -t * .25f);
            c.drawRect(line, p);
            p.setStrokeWidth(t * .22f);
            line.inset(-t * .4f, -t * .4f);
            c.drawRect(line, p);
        }
        p.setStyle(Paint.Style.FILL);
        if (kind == 7) {
            p.setColor(0xFFEDEDED);
            float hole = t * .45f;
            for (float x = hole * .6f; x < out.getWidth() - hole; x += hole * 1.9f) {
                c.drawRoundRect(x, t * .26f, x + hole, t * .74f, hole * .15f, hole * .15f, p);
                c.drawRoundRect(x, out.getHeight() - t * .74f, x + hole, out.getHeight() - t * .26f, hole * .15f, hole * .15f, p);
            }
        } else if (kind == 8) {                         // stamp: bites out of the edge
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            float r = t * .28f;
            for (float x = r * 1.5f; x < out.getWidth(); x += r * 3) {
                c.drawCircle(x, 0, r, p);
                c.drawCircle(x, out.getHeight(), r, p);
            }
            for (float y = r * 1.5f; y < out.getHeight(); y += r * 3) {
                c.drawCircle(0, y, r, p);
                c.drawCircle(out.getWidth(), y, r, p);
            }
        }
        return out;
    }
}
