package app.darknes.designlab;

import android.graphics.*;
import java.util.Random;

/** Decorative picture frames (gothic, floral and more), drawn in code. */
final class Frames {
    /** Where the picture shows. */
    static Path opening(String kind, float w, float h) {
        Path p = new Path();
        switch (kind) {
            case "gothic": case "gothicgold": arch(p, w * .16f, h * .09f, w * .84f, h * .9f); break;
            case "goticrose": p.addCircle(w / 2, h / 2, w * .34f, Path.Direction.CW); break;
            case "goticoval": p.addOval(w * .17f, h * .13f, w * .83f, h * .87f, Path.Direction.CW); break;
            case "wreath": case "lavender": p.addCircle(w / 2, h / 2, w * .34f, Path.Direction.CW); break;
            case "hearts": heart(p, w / 2, h * .5f, w * .41f); break;
            case "film": p.addRect(w * .15f, h * .04f, w * .85f, h * .96f, Path.Direction.CW); break;
            case "stamp": p.addRect(w * .11f, h * .09f, w * .89f, h * .91f, Path.Direction.CW); break;
            case "neon": p.addRoundRect(w * .11f, h * .085f, w * .89f, h * .915f, 30, 30, Path.Direction.CW); break;
            case "deco": octagon(p, w * .13f, h * .1f, w * .87f, h * .9f, w * .1f); break;
            default: p.addRect(w * .12f, h * .09f, w * .88f, h * .91f, Path.Direction.CW);
        }
        return p;
    }

    /** What lies behind the picture. */
    static void back(Canvas c, String kind, float w, float h) {
        Paint p = paint();
        switch (kind) {
            case "gothic": fill(c, p, w, h, 0xFF3A3940, 0xFF16151A, 18); break;
            case "gothicgold": fill(c, p, w, h, 0xFF17121F, 0xFF050407, 10); break;
            case "goticrose": fill(c, p, w, h, 0xFF2A2433, 0xFF0E0B13, 14); break;
            case "goticiron": fill(c, p, w, h, 0xFF2B1420, 0xFF0C070A, 8); break;
            case "goticoval": fill(c, p, w, h, 0xFF23252B, 0xFF0B0C0F, 8); break;
            case "roses": fill(c, p, w, h, 0xFFFFF8F0, 0xFFF4E6DA, 6); break;
            case "sakura": fill(c, p, w, h, 0xFFFFF1F4, 0xFFF9DCE5, 6); break;
            case "daisy": fill(c, p, w, h, 0xFFBFE3F5, 0xFF8CC9E8, 6); break;
            case "sunflower": fill(c, p, w, h, 0xFFFFF3C4, 0xFFF6DC8A, 6); break;
            case "leaves": fill(c, p, w, h, 0xFFF3F1E7, 0xFFE4E2D0, 6); break;
            case "hearts": fill(c, p, w, h, 0xFFFFE3E8, 0xFFFFC2CF, 24); break;
            case "baroque": fill(c, p, w, h, 0xFFE8C770, 0xFF8A6418, 8); break;
            case "deco": fill(c, p, w, h, 0xFF10252B, 0xFF07131A, 4); break;
            case "neon": fill(c, p, w, h, 0xFF120A22, 0xFF05030B, 26); break;
            case "film": fill(c, p, w, h, 0xFF17171A, 0xFF17171A, 4); break;
            case "stamp": fill(c, p, w, h, 0xFFFDFBF4, 0xFFF3EFE2, 0); break;
            case "wood": fill(c, p, w, h, 0xFF9C6B3F, 0xFF6E4524, 8); break;
            default: break;                              // wreaths stand on a clear ground
        }
    }

    /** The ornaments, over the picture's edge. */
    static void front(Canvas c, String kind, float w, float h) {
        Paint p = paint();
        Path open = opening(kind, w, h);
        Random r = new Random(7);
        switch (kind) {
            case "gothic": gothic(c, p, w, h, 0xFFB9B4C2, 0xFF6F6A7A, 0xFF8D8798); break;
            case "gothicgold": gothic(c, p, w, h, 0xFFE9C46A, 0xFF9A7424, 0xFFC79A3B); break;
            case "goticrose": {
                line(c, p, open, 16, 0xFFC9A55A);
                line(c, p, circle(w / 2, h / 2, w * .38f), 5, 0xFF8C6D2E);
                int[] glass = {0xFF7B1E3A, 0xFF1F3A7A, 0xFF5B2A7A, 0xFF1E6A55};
                for (int i = 0; i < 16; i++) {
                    c.save();
                    c.rotate(i * 22.5f, w / 2, h / 2);
                    Path petal = new Path();
                    float top = h / 2 - w * .48f, low = h / 2 - w * .385f;
                    petal.moveTo(w / 2, top);
                    petal.quadTo(w / 2 + w * .055f, top + w * .03f, w / 2 + w * .033f, low);
                    petal.lineTo(w / 2 - w * .033f, low);
                    petal.quadTo(w / 2 - w * .055f, top + w * .03f, w / 2, top);
                    dot(c, p, petal, glass[i % 4]);
                    line(c, p, petal, 5, 0xFFC9A55A);
                    c.restore();
                }
                for (float x : new float[]{w * .13f, w * .87f})
                    for (float y : new float[]{h * .09f, h * .91f}) quatrefoil(c, p, x, y, w * .045f, 0xFFC9A55A);
                border(c, p, w, h, 20, 5, 0xFFC9A55A);
                break;
            }
            case "goticiron": {
                int iron = 0xFFB7B9C2;
                border(c, p, w, h, 18, 7, 0xFF6E7079);
                line(c, p, open, 10, iron);
                for (int cx = 0; cx < 2; cx++)
                    for (int cy = 0; cy < 2; cy++) {
                        c.save();
                        c.translate(cx * w, cy * h);
                        c.scale(cx == 0 ? 1 : -1, cy == 0 ? 1 : -1);
                        spiral(c, p, w * .085f, w * .085f, w * .065f, 0, 1, 6, iron);
                        spiral(c, p, w * .2f, w * .058f, w * .04f, 2.4f, -1, 5, iron);
                        spiral(c, p, w * .058f, w * .2f, w * .04f, -1f, 1, 5, iron);
                        lily(c, p, w * .06f, w * .06f, w * .045f, -45, 0xFFD9DAE0);
                        c.restore();
                    }
                for (float x = w * .34f; x <= w * .67f; x += w * .08f) {
                    lily(c, p, x, h * .06f, w * .032f, 0, iron);
                    lily(c, p, x, h * .94f, w * .032f, 180, iron);
                }
                break;
            }
            case "goticoval": {
                for (int i = 0; i < 64; i++) {
                    double a = i * Math.PI * 2 / 64;
                    p.setColor(i % 2 == 0 ? 0xFFD7D9E0 : 0xFF8E919C);
                    c.drawCircle(w / 2 + (float) Math.cos(a) * w * .365f, h / 2 + (float) Math.sin(a) * h * .395f, i % 2 == 0 ? 11 : 7, p);
                }
                line(c, p, open, 14, 0xFFC6C9D1);
                line(c, p, oval(w * .1f, h * .075f, w * .9f, h * .925f), 4, 0xFF8E919C);
                lily(c, p, w / 2, h * .07f, w * .08f, 0, 0xFFD7D9E0);
                lily(c, p, w / 2, h * .93f, w * .08f, 180, 0xFFD7D9E0);
                lily(c, p, w * .08f, h / 2, w * .06f, -90, 0xFFD7D9E0);
                lily(c, p, w * .92f, h / 2, w * .06f, 90, 0xFFD7D9E0);
                for (float x : new float[]{w * .12f, w * .88f})
                    for (float y : new float[]{h * .09f, h * .91f}) quatrefoil(c, p, x, y, w * .05f, 0xFF9A9DA8);
                break;
            }
            case "roses": {
                line(c, p, open, 6, 0xFFCBAA7A);
                border(c, p, w, h, 26, 3, 0xFFCBAA7A);
                for (int k = 0; k < 2; k++) {
                    c.save();
                    if (k == 1) c.rotate(180, w / 2, h / 2);
                    for (int i = 0; i < 22; i++) {
                        boolean along = i % 2 == 0;
                        float t = r.nextFloat() * .55f;
                        leaf(c, p, along ? w * t : w * (.03f + r.nextFloat() * .1f), along ? h * (.025f + r.nextFloat() * .07f) : h * t * .8f,
                                w * (.07f + r.nextFloat() * .05f), r.nextFloat() * 360, i % 3 == 0 ? 0xFF7E9A6A : 0xFF4F7048);
                    }
                    rose(c, p, w * .13f, h * .095f, w * .12f, 0xFFC93756);
                    rose(c, p, w * .33f, h * .055f, w * .075f, 0xFFE7788C);
                    rose(c, p, w * .065f, h * .235f, w * .07f, 0xFFF0A1AE);
                    rose(c, p, w * .47f, h * .04f, w * .045f, 0xFFC93756);
                    rose(c, p, w * .05f, h * .34f, w * .04f, 0xFFE7788C);
                    c.restore();
                }
                break;
            }
            case "sakura": {
                line(c, p, open, 5, 0xFFD58CA2);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0xFF6B4A45);
                for (int k = 0; k < 2; k++) {
                    c.save();
                    if (k == 1) c.rotate(180, w / 2, h / 2);
                    p.setStrokeWidth(16);
                    Path b = new Path();
                    b.moveTo(-10, h * .2f);
                    b.cubicTo(w * .14f, h * .12f, w * .26f, h * .02f, w * .72f, h * .06f);
                    c.drawPath(b, p);
                    p.setStrokeWidth(8);
                    Path twig = new Path();
                    twig.moveTo(w * .09f, h * .13f);
                    twig.quadTo(w * .04f, h * .26f, w * .09f, h * .36f);
                    twig.moveTo(w * .3f, h * .055f);
                    twig.quadTo(w * .36f, h * .11f, w * .45f, h * .12f);
                    c.drawPath(twig, p);
                    c.restore();
                }
                p.setStyle(Paint.Style.FILL);
                float[][] at = {{.07f, .16f, 1}, {.2f, .085f, .85f}, {.33f, .05f, 1}, {.5f, .04f, .7f}, {.65f, .065f, .9f}, {.72f, .055f, .55f},
                        {.06f, .27f, .65f}, {.095f, .36f, .8f}, {.45f, .12f, .75f}, {.13f, .12f, .6f}};
                for (int k = 0; k < 2; k++) {
                    c.save();
                    if (k == 1) c.rotate(180, w / 2, h / 2);
                    for (float[] f : at) blossom(c, p, w * f[0], h * f[1], w * .06f * f[2], 0xFFF59BB8, r.nextFloat() * 72);
                    for (int i = 0; i < 9; i++) leaf(c, p, w * r.nextFloat(), h * (.1f + r.nextFloat() * .8f) , w * .03f, r.nextFloat() * 360, 0x99F59BB8);
                    c.restore();
                }
                break;
            }
            case "daisy": case "sunflower": {
                boolean sun = kind.equals("sunflower");
                line(c, p, open, 10, sun ? 0xFF8A5A14 : Color.WHITE);
                float step = w * .125f;
                java.util.ArrayList<float[]> at = new java.util.ArrayList<>();
                for (float x = step * .4f; x < w; x += step) { at.add(new float[]{x, h * .045f}); at.add(new float[]{x, h * .955f}); }
                for (float y = step * 1.2f; y < h - step; y += step) { at.add(new float[]{w * .055f, y}); at.add(new float[]{w * .945f, y}); }
                for (float[] a : at) leaf(c, p, a[0], a[1], w * .09f, r.nextFloat() * 360, 0xFF4E8A45);
                for (float[] a : at) {
                    float size = w * (.052f + r.nextFloat() * .025f);
                    flower(c, p, a[0], a[1], size, sun ? 18 : 13, sun ? 0xFFF7B500 : Color.WHITE, sun ? 0xFF5B3716 : 0xFFF5B301, sun ? .4f : .27f, r.nextFloat() * 30);
                }
                break;
            }
            case "wreath": case "lavender": {
                boolean lav = kind.equals("lavender");
                line(c, p, open, 4, lav ? 0xFF8E78C8 : 0xFF7C9A68);
                float rad = w * .385f;
                for (int i = 0; i < 90; i++) {
                    float deg = i * 4 + r.nextFloat() * 3;
                    double a = Math.toRadians(deg);
                    float d = rad + (r.nextFloat() - .5f) * w * .07f, x = w / 2 + (float) Math.cos(a) * d, y = h / 2 + (float) Math.sin(a) * d;
                    leaf(c, p, x, y, w * (.06f + r.nextFloat() * .035f), deg + 90 + (i % 2 == 0 ? 35 : -35), i % 3 == 0 ? 0xFF93AE7A : 0xFF567A4A);
                }
                if (lav)
                    for (int i = 0; i < 30; i++) {
                        float deg = i * 12;
                        c.save();
                        c.rotate(deg, w / 2, h / 2);
                        for (int k = 0; k < 7; k++) {
                            float x = w / 2 + rad + (k % 2 == 0 ? 9 : -9), y = h / 2 + k * 14;
                            p.setColor(k % 3 == 0 ? 0xFFB7A1E6 : 0xFF7E63C4);
                            c.drawOval(x - 8, y - 11, x + 8, y + 11, p);
                        }
                        c.restore();
                    }
                else {
                    int[] deg = {95, 122, 148, 72, 275, 300, 205};
                    float[] size = {.085f, .062f, .045f, .05f, .075f, .048f, .05f};
                    int[] tone = {0xFFE4657E, 0xFFF4A261, 0xFFF7D9DF, 0xFFF7D9DF, 0xFFD94F70, 0xFFF4A261, 0xFFE4657E};
                    for (int i = 0; i < deg.length; i++) {
                        double a = Math.toRadians(deg[i]);
                        flower(c, p, w / 2 + (float) Math.cos(a) * rad, h / 2 + (float) Math.sin(a) * rad, w * size[i], 8, tone[i], 0xFFFFD166, .3f, deg[i]);
                    }
                }
                break;
            }
            case "leaves": {
                line(c, p, open, 4, 0xFF8A9A6B);
                for (int k = 0; k < 2; k++) {
                    c.save();
                    if (k == 1) c.rotate(180, w / 2, h / 2);
                    for (int side = 0; side < 2; side++) {
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(5);
                        p.setColor(0xFF5F7346);
                        if (side == 0) c.drawLine(w * .05f, h * .045f, w * .75f, h * .045f, p);
                        else c.drawLine(w * .055f, h * .04f, w * .055f, h * .7f, p);
                        p.setStyle(Paint.Style.FILL);
                        for (int i = 0; i < 13; i++) {
                            float t = i / 13f, x = side == 0 ? w * (.07f + t * .68f) : w * .055f, y = side == 0 ? h * .045f : h * (.06f + t * .64f);
                            float len = w * .085f * (1 - t * .5f), turn = side == 0 ? 0 : 90;
                            leaf(c, p, x, y, len, turn + 40, i % 2 == 0 ? 0xFF6E8B52 : 0xFF98AD73);
                            leaf(c, p, x, y, len, turn - 40, i % 2 == 0 ? 0xFF98AD73 : 0xFF6E8B52);
                        }
                    }
                    c.restore();
                }
                break;
            }
            case "hearts": {
                line(c, p, open, 14, 0xFFE0345F);
                for (int i = 0; i < 46; i++) {
                    float x = r.nextFloat() * w, y = i % 2 == 0 ? r.nextFloat() * h * .14f : h * (.86f + r.nextFloat() * .14f);
                    if (i % 5 == 0) { x = i % 10 == 0 ? w * .05f : w * .95f; y = h * (.15f + r.nextFloat() * .7f); }
                    Path one = new Path();
                    heart(one, x, y, w * (.018f + r.nextFloat() * .03f));
                    dot(c, p, one, i % 3 == 0 ? 0xFFE0345F : i % 3 == 1 ? 0xFFFF7A9A : 0xFFFFFFFF);
                }
                break;
            }
            case "baroque": {
                line(c, p, open, 22, 0xFF5E420C);
                line(c, p, open, 9, 0xFFFFE9A8);
                border(c, p, w, h, 10, 8, 0xFF5E420C);
                border(c, p, w, h, 26, 4, 0xFFFFE9A8);
                for (float x = w * .14f; x <= w * .87f; x += w * .052f)
                    for (float y : new float[]{h * .047f, h * .953f}) pearl(c, p, x, y, 9);
                for (float y = h * .12f; y <= h * .89f; y += w * .052f)
                    for (float x : new float[]{w * .062f, w * .938f}) pearl(c, p, x, y, 9);
                for (int cx = 0; cx < 2; cx++)
                    for (int cy = 0; cy < 2; cy++) {
                        c.save();
                        c.translate(cx * w, cy * h);
                        c.scale(cx == 0 ? 1 : -1, cy == 0 ? 1 : -1);
                        spiral(c, p, w * .13f, w * .07f, w * .05f, 3.1f, 1, 8, 0xFFFFE9A8);
                        spiral(c, p, w * .07f, w * .13f, w * .05f, -1.6f, -1, 8, 0xFFFFE9A8);
                        flower(c, p, w * .07f, w * .07f, w * .055f, 10, 0xFFF4D47A, 0xFF8A6418, .35f, 0);
                        c.restore();
                    }
                break;
            }
            case "deco": {
                int gold = 0xFFD9B66F;
                line(c, p, open, 8, gold);
                line(c, p, octagonPath(w * .1f, h * .077f, w * .9f, h * .923f, w * .11f), 3, gold);
                border(c, p, w, h, 18, 4, gold);
                for (int k = 0; k < 2; k++) {
                    c.save();
                    if (k == 1) c.rotate(180, w / 2, h / 2);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(4);
                    p.setColor(gold);
                    for (int i = -6; i <= 6; i++) {
                        double a = Math.toRadians(-90 + i * 12);
                        c.drawLine(w / 2 + (float) Math.cos(a) * 24, h * .085f + (float) Math.sin(a) * 24,
                                w / 2 + (float) Math.cos(a) * w * .1f, h * .085f + (float) Math.sin(a) * h * .06f, p);
                    }
                    for (int i = 1; i <= 3; i++) {
                        c.drawLine(30, h * .1f + i * 16, w * .13f - 24, h * .1f + i * 16, p);
                        c.drawLine(w - w * .13f + 24, h * .1f + i * 16, w - 30, h * .1f + i * 16, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    c.restore();
                }
                break;
            }
            case "neon": {
                glow(c, p, open, 0xFFFF2BD6);
                Path out = new Path();
                out.addRoundRect(w * .055f, h * .042f, w * .945f, h * .958f, 46, 46, Path.Direction.CW);
                glow(c, p, out, 0xFF22E4FF);
                break;
            }
            case "film": {
                line(c, p, open, 3, 0xFF3A3A40);
                p.setColor(0xFFF2F2F2);
                for (float y = 18; y < h - 40; y += 62)
                    for (float x : new float[]{w * .04f, w * .9f}) c.drawRoundRect(x, y, x + w * .06f, y + 36, 8, 8, p);
                p.setColor(0xFFE8A13A);
                p.setTextSize(w * .03f);
                c.save();
                c.rotate(-90, w * .135f, h * .5f);
                c.drawText("DESIGNLAB 400  ▸ 24A", w * .135f - w * .17f, h * .5f, p);
                c.restore();
                break;
            }
            case "stamp": {
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                for (float x = 0; x <= w + 1; x += w / 18f) { c.drawCircle(x, 0, w * .02f, p); c.drawCircle(x, h, w * .02f, p); }
                float n = Math.round(h / (w / 18f));
                for (int i = 0; i <= n; i++) { c.drawCircle(0, i * h / n, w * .02f, p); c.drawCircle(w, i * h / n, w * .02f, p); }
                p.setXfermode(null);
                line(c, p, open, 4, 0xFF2F4A63);
                p.setColor(0xFF2F4A63);
                p.setTextSize(w * .045f);
                p.setFakeBoldText(true);
                c.drawText("DESIGNLAB", w * .11f, h * .065f, p);
                c.drawText("2026", w * .77f, h * .958f, p);
                break;
            }
            case "wood": {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2);
                for (int i = 0; i < 46; i++) {
                    float y = r.nextFloat() * h, x = r.nextFloat() * w;
                    p.setColor(i % 2 == 0 ? 0x55402410 : 0x44D9A870);
                    Path grain = new Path();
                    if (i % 4 < 2) { float gy = i % 4 == 0 ? r.nextFloat() * h * .08f : h - r.nextFloat() * h * .08f; grain.moveTo(x - 150, gy); grain.quadTo(x, gy + 9, x + 150, gy); }
                    else { float gx = i % 4 == 2 ? r.nextFloat() * w * .1f : w - r.nextFloat() * w * .1f; grain.moveTo(gx, y - 160); grain.quadTo(gx + 9, y, gx, y + 160); }
                    c.drawPath(grain, p);
                }
                p.setStrokeWidth(4);
                p.setColor(0x88301A0A);
                c.drawLine(0, 0, w * .12f, h * .09f, p);
                c.drawLine(w, 0, w * .88f, h * .09f, p);
                c.drawLine(0, h, w * .12f, h * .91f, p);
                c.drawLine(w, h, w * .88f, h * .91f, p);
                p.setStyle(Paint.Style.FILL);
                line(c, p, open, 14, 0xFF4A2C14);
                line(c, p, open, 4, 0xFFD9A870);
                break;
            }
            default: break;
        }
    }

    // ---------- pieces ----------

    private static Paint paint() { return new Paint(Paint.ANTI_ALIAS_FLAG); }

    private static void fill(Canvas c, Paint p, float w, float h, int top, int low, float corner) {
        p.setShader(new LinearGradient(0, 0, w, h, top, low, Shader.TileMode.CLAMP));
        c.drawRoundRect(0, 0, w, h, corner, corner, p);
        p.setShader(null);
    }

    private static void dot(Canvas c, Paint p, Path path, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(path, p);
    }

    private static void line(Canvas c, Paint p, Path path, float width, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static void border(Canvas c, Paint p, float w, float h, float in, float width, int color) {
        Path path = new Path();
        path.addRect(in, in, w - in, h - in, Path.Direction.CW);
        line(c, p, path, width, color);
    }

    private static Path circle(float x, float y, float r) {
        Path p = new Path();
        p.addCircle(x, y, r, Path.Direction.CW);
        return p;
    }

    private static Path oval(float l, float t, float r, float b) {
        Path p = new Path();
        p.addOval(l, t, r, b, Path.Direction.CW);
        return p;
    }

    /** A pointed gothic arch standing on straight sides. */
    private static void arch(Path p, float l, float t, float r, float b) {
        float mid = (l + r) / 2, wide = r - l, spring = t + wide * .72f;
        p.moveTo(l, b);
        p.lineTo(l, spring);
        p.cubicTo(l, t + wide * .34f, mid - wide * .2f, t + wide * .12f, mid, t);
        p.cubicTo(mid + wide * .2f, t + wide * .12f, r, t + wide * .34f, r, spring);
        p.lineTo(r, b);
        p.close();
    }

    private static void gothic(Canvas c, Paint p, float w, float h, int light, int dark, int mid) {
        Path inner = new Path(), middle = new Path(), outer = new Path();
        arch(inner, w * .16f, h * .09f, w * .84f, h * .9f);
        arch(middle, w * .125f, h * .063f, w * .875f, h * .918f);
        arch(outer, w * .09f, h * .032f, w * .91f, h * .935f);
        line(c, p, outer, 6, dark);
        line(c, p, middle, 14, mid);
        line(c, p, inner, 10, light);
        // small round windows in the two upper corners
        for (float x : new float[]{w * .17f, w * .83f}) {
            line(c, p, circle(x, h * .11f, w * .085f), 7, mid);
            quatrefoil(c, p, x, h * .11f, w * .055f, light);
        }
        // slender side columns with their caps and pinnacles
        for (float x : new float[]{w * .055f, w * .945f}) {
            p.setColor(dark);
            c.drawRect(x - w * .022f, h * .24f, x + w * .022f, h * .93f, p);
            p.setColor(light);
            c.drawRect(x - w * .006f, h * .25f, x + w * .006f, h * .92f, p);
            for (float y : new float[]{h * .235f, h * .6f, h * .925f}) c.drawRoundRect(x - w * .035f, y - 9, x + w * .035f, y + 9, 5, 5, p);
            Path spike = new Path();
            spike.moveTo(x - w * .026f, h * .226f);
            spike.lineTo(x, h * .15f);
            spike.lineTo(x + w * .026f, h * .226f);
            spike.close();
            dot(c, p, spike, mid);
            p.setColor(light);
            c.drawCircle(x, h * .146f, 8, p);
        }
        lily(c, p, w / 2, h * .052f, w * .05f, 0, light);
        // the sill with little arches
        p.setColor(dark);
        c.drawRect(w * .03f, h * .935f, w * .97f, h * .985f, p);
        p.setColor(light);
        c.drawRect(w * .03f, h * .935f, w * .97f, h * .943f, p);
        float n = 11, step = w * .9f / n;
        for (int i = 0; i < n; i++) {
            Path a = new Path();
            arch(a, w * .05f + i * step + step * .18f, h * .95f, w * .05f + i * step + step * .82f, h * .978f);
            line(c, p, a, 3, light);
        }
    }

    private static void quatrefoil(Canvas c, Paint p, float x, float y, float r, int color) {
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            line(c, p, circle(x + (float) Math.cos(a) * r * .52f, y + (float) Math.sin(a) * r * .52f, r * .46f), 4, color);
        }
        p.setColor(color);
        c.drawCircle(x, y, r * .2f, p);
    }

    /** A stylised lily head pointing up, turned by the given degrees. */
    private static void lily(Canvas c, Paint p, float x, float y, float r, float turn, int color) {
        c.save();
        c.rotate(turn, x, y);
        Path a = new Path();
        a.moveTo(x, y - r);
        a.quadTo(x + r * .45f, y - r * .35f, x, y + r * .45f);
        a.quadTo(x - r * .45f, y - r * .35f, x, y - r);
        for (int s = -1; s <= 1; s += 2) {
            a.moveTo(x + s * r * .12f, y + r * .3f);
            a.cubicTo(x + s * r * .25f, y - r * .5f, x + s * r * 1.1f, y - r * .45f, x + s * r * .8f, y + r * .2f);
            a.cubicTo(x + s * r * .72f, y - r * .15f, x + s * r * .4f, y - r * .12f, x + s * r * .12f, y + r * .3f);
        }
        dot(c, p, a, color);
        p.setColor(color);
        c.drawRect(x - r * .4f, y + r * .42f, x + r * .4f, y + r * .58f, p);
        c.restore();
    }

    private static void spiral(Canvas c, Paint p, float x, float y, float r, float from, int way, float width, int color) {
        Path s = new Path();
        for (int i = 0; i <= 60; i++) {
            double a = from + way * i * Math.PI * 3 / 60;
            float d = r * (1 - i / 75f);
            float px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
            if (i == 0) s.moveTo(px, py);
            else s.lineTo(px, py);
        }
        p.setStrokeCap(Paint.Cap.ROUND);
        line(c, p, s, width, color);
    }

    private static void pearl(Canvas c, Paint p, float x, float y, float r) {
        p.setColor(0xFF6E4F10);
        c.drawCircle(x, y + 2, r, p);
        p.setColor(0xFFF4D47A);
        c.drawCircle(x, y, r, p);
        p.setColor(0xFFFFF6D8);
        c.drawCircle(x - r * .3f, y - r * .3f, r * .35f, p);
    }

    private static void leaf(Canvas c, Paint p, float x, float y, float len, float turn, int color) {
        c.save();
        c.rotate(turn, x, y);
        Path a = new Path();
        a.moveTo(x, y);
        a.quadTo(x + len * .5f, y - len * .38f, x + len, y);
        a.quadTo(x + len * .5f, y + len * .38f, x, y);
        dot(c, p, a, color);
        c.restore();
    }

    private static void flower(Canvas c, Paint p, float x, float y, float r, int petals, int petal, int heart, float core, float turn) {
        for (int i = 0; i < petals; i++) {
            c.save();
            c.rotate(turn + i * 360f / petals, x, y);
            float wide = r * (float) Math.min(.42, 2.6 / petals);
            p.setColor(0x22000000);
            c.drawOval(x + r * .1f, y - wide + 3, x + r * 1.06f, y + wide + 3, p);
            p.setColor(petal);
            c.drawOval(x + r * .08f, y - wide, x + r, y + wide, p);
            c.restore();
        }
        p.setColor(heart);
        c.drawCircle(x, y, r * core, p);
        p.setColor(0x44FFFFFF);
        c.drawCircle(x - r * core * .25f, y - r * core * .25f, r * core * .45f, p);
    }

    private static void blossom(Canvas c, Paint p, float x, float y, float r, int color, float turn) {
        for (int i = 0; i < 5; i++) {
            c.save();
            c.rotate(turn + i * 72, x, y);
            Path a = new Path();
            a.moveTo(x, y);
            a.cubicTo(x + r * .2f, y - r * .75f, x + r, y - r * .6f, x + r * .9f, y - r * .14f);
            a.lineTo(x + r * .72f, y);
            a.lineTo(x + r * .9f, y + r * .14f);
            a.cubicTo(x + r, y + r * .6f, x + r * .2f, y + r * .75f, x, y);
            dot(c, p, a, color);
            c.restore();
        }
        p.setColor(0xFFFFF4C9);
        c.drawCircle(x, y, r * .2f, p);
        p.setColor(0xFFC2416B);
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(turn + i * 72 + 36);
            c.drawCircle(x + (float) Math.cos(a) * r * .3f, y + (float) Math.sin(a) * r * .3f, r * .06f, p);
        }
    }

    /** A rose seen from above: rings of rounded petals, darker towards the middle. */
    private static void rose(Canvas c, Paint p, float x, float y, float r, int color) {
        int ring = 0;
        for (float d = r; d > r * .2f; d *= .74f, ring++) {
            for (int i = 0; i < 5; i++) {
                double a = Math.toRadians(ring * 36 + i * 72);
                float px = x + (float) Math.cos(a) * d * .42f, py = y + (float) Math.sin(a) * d * .42f;
                p.setColor(shade(color, .72f + ring * .02f));
                c.drawCircle(px, py, d * .6f, p);
                p.setColor(shade(color, 1.12f - ring * .09f));
                c.drawCircle(px - d * .03f, py - d * .03f, d * .54f, p);
            }
        }
        p.setColor(shade(color, .65f));
        c.drawCircle(x, y, r * .14f, p);
    }

    private static int shade(int c, float k) {
        return Color.rgb(Math.min(255, Math.round(Color.red(c) * k)), Math.min(255, Math.round(Color.green(c) * k)), Math.min(255, Math.round(Color.blue(c) * k)));
    }

    static void heart(Path p, float x, float y, float r) {
        p.moveTo(x, y + r);
        p.cubicTo(x - r * 1.75f, y - r * .15f, x - r * .8f, y - r * 1.45f, x, y - r * .5f);
        p.cubicTo(x + r * .8f, y - r * 1.45f, x + r * 1.75f, y - r * .15f, x, y + r);
        p.close();
    }

    private static void octagon(Path p, float l, float t, float r, float b, float cut) {
        p.moveTo(l + cut, t);
        p.lineTo(r - cut, t);
        p.lineTo(r, t + cut);
        p.lineTo(r, b - cut);
        p.lineTo(r - cut, b);
        p.lineTo(l + cut, b);
        p.lineTo(l, b - cut);
        p.lineTo(l, t + cut);
        p.close();
    }

    private static Path octagonPath(float l, float t, float r, float b, float cut) {
        Path p = new Path();
        octagon(p, l, t, r, b, cut);
        return p;
    }

    private static void glow(Canvas c, Paint p, Path path, int color) {
        int rgb = color & 0x00FFFFFF;
        line(c, p, path, 40, 0x18000000 | rgb);
        line(c, p, path, 26, 0x30000000 | rgb);
        line(c, p, path, 15, 0x70000000 | rgb);
        line(c, p, path, 8, color);
        line(c, p, path, 3, Color.WHITE);
    }
}
