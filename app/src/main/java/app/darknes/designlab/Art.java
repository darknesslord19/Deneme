package app.darknes.designlab;

import android.graphics.*;

/** The pictures behind the tour, drawn in a 390×520 box. */
final class Art {
    private Art() {}

    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private static Paint fill(int color) {
        P.reset();
        P.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        P.setColor(color);
        return P;
    }

    private static Canvas board(Bitmap b, int from, int to) {
        Canvas c = new Canvas(b);
        c.scale(2, 2);
        Paint p = fill(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, 390, 520, from, to, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 390, 520, p);
        for (float[] g : new float[][]{{300, 90, 190, .5f}, {40, 330, 160, .25f}}) {
            p = fill(0xFFFFFFFF);
            p.setShader(new RadialGradient(g[0], g[1], g[2], Color.argb(Math.round(255 * g[3]), 255, 255, 255), 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(g[0], g[1], g[2], p);
        }
        return c;
    }

    private static void box(Canvas c, float x, float y, float w, float h, float r, int color) {
        c.drawRoundRect(x, y, x + w, y + h, r, r, fill(color));
    }

    /** A box with a soft shadow under it. */
    private static void lifted(Canvas c, float x, float y, float w, float h, float r, int color) {
        Paint p = fill(color);
        p.setShadowLayer(16, 0, 12, 0x59000000);
        c.drawRoundRect(x, y, x + w, y + h, r, r, p);
    }

    private static void circle(Canvas c, float x, float y, float r, int color) { c.drawCircle(x, y, r, fill(color)); }

    private static void word(Canvas c, String s, float x, float y, float size, int color, boolean centre) {
        Paint p = fill(color);
        p.setTextSize(size);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        if (centre) p.setTextAlign(Paint.Align.CENTER);
        c.drawText(T.t(s), x, y, p);
    }

    private static void path(Canvas c, int color, float... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        c.drawPath(path, fill(color));
    }

    private static void poster(Canvas c, float w, float h) {
        lifted(c, 0, 0, w, h, 16, 0xFFF6EAD6);
        Paint sun = fill(0xFFFFFFFF);
        sun.setShader(new LinearGradient(0, h * .05f, 0, h * .5f, 0xFFFFD27A, 0xFFEF7B45, Shader.TileMode.CLAMP));
        c.drawCircle(w * .68f, h * .27f, w * .22f, sun);
        Path clip = new Path();
        clip.addRoundRect(0, 0, w, h, 16, 16, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        Path back = new Path(), front = new Path();
        back.moveTo(0, h * .68f);
        back.cubicTo(w * .25f, h * .52f, w * .4f, h * .56f, w * .55f, h * .66f);
        back.cubicTo(w * .7f, h * .76f, w * .85f, h * .7f, w, h * .62f);
        back.lineTo(w, h);
        back.lineTo(0, h);
        c.drawPath(back, fill(0xFF2F6B57));
        front.moveTo(0, h * .8f);
        front.quadTo(w * .4f, h * .66f, w, h * .82f);
        front.lineTo(w, h);
        front.lineTo(0, h);
        c.drawPath(front, fill(0xFF1F4A3F));
        c.restore();
        word(c, "YAZ", w * .09f, h * .44f, w * .2f, 0xFF23302B, false);
        word(c, "İNDİRİMİ", w * .09f, h * .55f, w * .13f, 0xFF23302B, false);
    }

    private static void card(Canvas c) {
        lifted(c, 0, 0, 150, 92, 10, 0xFF1F2937);
        circle(c, 30, 30, 15, 0xFFF29B55);
        word(c, "DesignLab", 54, 28, 13, Color.WHITE, false);
        word(c, "Darknes Lord", 54, 43, 9.5f, 0xFF9CA3AF, false);
        box(c, 16, 60, 80, 4, 2, 0xFF6B7280);
        box(c, 16, 72, 60, 4, 2, 0xFF6B7280);
    }

    private static void at(Canvas c, float x, float y, float turn, Runnable draw) {
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        draw.run();
        c.restore();
    }

    private static void spark(Canvas c, float x, float y, float k) {
        path(c, Color.WHITE, x, y - 18 * k, x + 5 * k, y - 5 * k, x + 18 * k, y, x + 5 * k, y + 5 * k,
                x, y + 18 * k, x - 5 * k, y + 5 * k, x - 18 * k, y, x - 5 * k, y - 5 * k);
    }

    private static void soft(Canvas c, float w, float h, int color) {
        Paint p = fill(color);
        p.setMaskFilter(new BlurMaskFilter(14, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(0, 0, w, h, 16, 16, p);
    }

    static Bitmap page(int which) {
        Bitmap b = Bitmap.createBitmap(780, 1040, Bitmap.Config.ARGB_8888);
        int[][] sky = {{0xFF2C6B63, 0xFF14302F}, {0xFF4A5AA8, 0xFF1B2147}, {0xFF7A4B8F, 0xFF241734}, {0xFFB5673F, 0xFF3A1F1A}, {0xFF35606E, 0xFF16232C}};
        Canvas c = board(b, sky[which][0], sky[which][1]);
        if (which == 0) {
            at(c, -26, 120, -14, () -> {
                soft(c, 140, 230, 0xC06D5BD0);
                circle(c, 70, 86, 42, 0x90FFD1E3);
            });
            at(c, 268, 86, 12, () -> {
                soft(c, 150, 150, 0xD0E2586A);
                word(c, "%50", 22, 70, 44, 0xB0FFFFFF, false);
            });
            at(c, 100, 78, -4, () -> poster(c, 200, 268));
            at(c, 214, 292, 9, () -> card(c));
        } else if (which == 1) {
            int[] colors = {0xFF2F6B57, 0xFFF29B55, 0xFFF6EAD6};
            for (int i = 0; i < 3; i++) {
                float y = 300 - i * 68;
                Paint p = fill(colors[i]);
                p.setShadowLayer(16, 0, 14, 0x59000000);
                Path plane = new Path();
                plane.moveTo(195, y - 66);
                plane.lineTo(335, y);
                plane.lineTo(195, y + 66);
                plane.lineTo(55, y);
                plane.close();
                c.drawPath(plane, p);
                if (i == 0) path(c, 0xFF9FD3B6, 115, y + 18, 175, y - 16, 213, y + 6, 239, y - 4, 277, y + 18);
                if (i == 1) {
                    circle(c, 195, y, 24, 0xE6FFFFFF);
                    box(c, 228, y - 13, 40, 26, 6, 0xD83B4A8C);
                }
                if (i == 2) word(c, "Aa", 195, y + 14, 46, 0xFF23302B, true);
            }
            String[] tags = {"Yazı", "Şekil", "Resim"};
            float[][] where = {{22, 108}, {292, 208}, {24, 352}};
            for (int i = 0; i < 3; i++) {
                box(c, where[i][0], where[i][1], 78, 30, 15, 0x30FFFFFF);
                circle(c, where[i][0] + 17, where[i][1] + 15, 6, Color.WHITE);
                word(c, tags[i], where[i][0] + 30, where[i][1] + 20, 13, Color.WHITE, false);
            }
        } else if (which == 2) {
            at(c, 62, 74, 0, () -> {
                lifted(c, 0, 0, 266, 330, 24, 0xFF7FC3D8);
                Path clip = new Path();
                clip.addRoundRect(0, 0, 266, 330, 24, 24, Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                circle(c, 56, 70, 30, 0xFFF29B55);
                path(c, 0xFF3F7D62, 0, 230, 70, 160, 130, 230, 180, 180, 266, 260, 266, 330, 0, 330);
                box(c, 133, 0, 133, 330, 0, 0xFFE8E8EC);
                for (int i = 0; i < 13; i++)
                    for (int j = 0; j < 30; j++)
                        if ((i + j) % 2 == 0) box(c, 133 + i * 11, j * 11, 11, 11, 0, 0xFFC9C9D1);
                circle(c, 133, 152, 62, 0xFF3A2A33);
                circle(c, 133, 164, 52, 0xFFD9906F);
                box(c, 113, 200, 40, 44, 12, 0xFFD9906F);
                Path body = new Path();
                body.moveTo(35, 330);
                body.cubicTo(40, 260, 80, 232, 133, 234);
                body.cubicTo(186, 232, 226, 260, 231, 330);
                body.close();
                c.drawPath(body, fill(0xFF46408F));
                c.restore();
                box(c, 131.5f, -10, 3, 350, 1, Color.WHITE);
                circle(c, 133, 165, 17, Color.WHITE);
                word(c, "‹›", 133, 171, 16, 0xFF333333, true);
            });
            spark(c, 58, 86, 1.3f);
            spark(c, 336, 330, .9f);
            spark(c, 322, 70, .6f);
        } else if (which == 3) {
            at(c, 92, 66, -6, () -> {
                lifted(c, 0, 0, 200, 272, 6, Color.WHITE);
                Paint dash = fill(0xFFAAAAAA);
                dash.setStyle(Paint.Style.STROKE);
                dash.setPathEffect(new DashPathEffect(new float[]{6, 5}, 0));
                c.drawRect(14, 14, 186, 258, dash);
                word(c, "DAVETİYE", 100, 76, 22, 0xFF8A5A3B, true);
                box(c, 60, 91, 80, 3, 1, 0xFFC99A6B);
                word(c, "DesignLab", 100, 126, 24, 0xFF3A2A22, true);
                word(c, "Darknes Lord", 100, 148, 13, 0xFF8A5A3B, true);
                box(c, 50, 168, 100, 5, 2, 0xFFBBBBBB);
                box(c, 64, 184, 72, 5, 2, 0xFFBBBBBB);
                circle(c, 100, 224, 24, 0xFFC99A6B);
                circle(c, 100, 224, 20, Color.WHITE);
            });
            int[] inks = {0xFF00AEEF, 0xFFEC008C, 0xFFFFF200, 0xFF222222};
            for (int i = 0; i < 4; i++) circle(c, 318, 120 + i * 28, 10, inks[i]);
            for (int i = 0; i < 3; i++) at(c, 34 + i * 10, 318 - i * 12, -12 + i * 6, () -> card(c));
        } else {
            int[] colors = {0xFFE2586A, 0xFFEF9B45, 0xFFF2CF55, 0xFF4F9D69, 0xFF3F86B5, 0xFF6D5BD0};
            for (int i = 0; i < colors.length; i++) {
                int color = colors[i];
                at(c, 195, 372, -62 + i * 25, () -> {
                    lifted(c, -34, -270, 68, 286, 14, color);
                    box(c, -24, -260, 48, 56, 8, 0x59FFFFFF);
                });
            }
            circle(c, 195, 372, 46, Color.WHITE);
            word(c, "D", 195, 390, 52, 0xFF2C6B63, true);
        }
        return b;
    }

    /** The unfinished design, sharp in front of a blurred and dimmed copy of itself. */
    static Bitmap draft(Bitmap design) {
        Bitmap b = Bitmap.createBitmap(780, 1040, Bitmap.Config.ARGB_8888);
        Canvas c = board(b, 0xFF2A3040, 0xFF171A24);
        Bitmap small = Bitmap.createScaledBitmap(design, 24, Math.max(1, 24 * design.getHeight() / design.getWidth()), true);
        Paint dim = fill(0xFFFFFFFF);
        dim.setAlpha(110);
        float k = Math.max(390f / small.getWidth(), 520f / small.getHeight());
        float w = small.getWidth() * k, h = small.getHeight() * k;
        c.drawBitmap(small, null, new RectF(195 - w / 2, 260 - h / 2, 195 + w / 2, 260 + h / 2), dim);
        float fit = Math.min(270f / design.getWidth(), 280f / design.getHeight());
        float fw = design.getWidth() * fit, fh = design.getHeight() * fit;
        RectF to = new RectF(195 - fw / 2, 192 - fh / 2, 195 + fw / 2, 192 + fh / 2);
        lifted(c, to.left, to.top, to.width(), to.height(), 12, Color.WHITE);
        Path clip = new Path();
        clip.addRoundRect(to, 12, 12, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        c.drawBitmap(design, null, to, fill(0xFFFFFFFF));
        c.restore();
        return b;
    }
}
