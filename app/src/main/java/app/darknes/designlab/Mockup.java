package app.darknes.designlab;

import android.graphics.*;

/** Device and window frames drawn in code, with an optional screenshot inside. */
final class Mockup {
    /** name, category, kind, width, height */
    static final Object[][] DEVICES = {
            {"iPhone X", "Telefon", "notch", 390, 800}, {"iPhone Pro", "Telefon", "island", 393, 820},
            {"Galaxy Ultra", "Telefon", "square", 400, 830}, {"Galaxy S", "Telefon", "punch", 390, 820},
            {"Pixel Pro", "Telefon", "punch", 400, 840}, {"Katlanır", "Telefon", "punch", 700, 800},
            {"iPad Pro", "Tablet", "tablet", 800, 1060}, {"Android Tablet", "Tablet", "tablet", 1000, 660},
            {"MacBook Pro", "Bilgisayar", "laptop", 1100, 700}, {"Monitör 27\"", "Bilgisayar", "monitor", 1100, 760},
            {"TV", "Bilgisayar", "tv", 1100, 660}, {"Web 1920", "Pencere", "plain", 1100, 640},
            {"Safari", "Pencere", "safari", 1100, 720}, {"Chrome", "Pencere", "chrome", 1100, 720},
            {"Opera GX", "Pencere", "gx", 1100, 720}, {"Saat", "Diğer", "watch", 360, 520},
            {"Polaroid", "Diğer", "polaroid", 600, 720}, {"Poster çerçeve", "Diğer", "frame", 700, 940}};

    static Object[] find(String name) {
        for (Object[] d : DEVICES) if (d[0].equals(name)) return d;
        return DEVICES[0];
    }

    static Bitmap render(Object[] device, Bitmap screen, int longest) {
        return render(device, screen, longest, 1, 0, 0);
    }

    static Bitmap render(Object[] device, Bitmap shot, int longest, float zoom, float x, float y) {
        float w = (int) device[3], h = (int) device[4], k = longest / Math.max(w, h);
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(k, k);
        draw(c, device, shot, zoom, x, y, null);
        return b;
    }

    /** Where the screenshot lands in a screen; also keeps the offsets (shares of the screen) in range. */
    static RectF place(RectF r, Bitmap shot, float zoom, float[] offset) {
        float k = Math.max(r.width() / shot.getWidth(), r.height() / shot.getHeight()) * zoom;
        float w = shot.getWidth() * k, h = shot.getHeight() * k;
        float mx = Math.abs(w - r.width()) / 2 / r.width(), my = Math.abs(h - r.height()) / 2 / r.height();
        offset[0] = Math.max(-mx, Math.min(mx, offset[0]));
        offset[1] = Math.max(-my, Math.min(my, offset[1]));
        float cx = r.centerX() + offset[0] * r.width(), cy = r.centerY() + offset[1] * r.height();
        return new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
    }

    /** Draws in the device's own units; screenOut, if given, receives the screen rectangle. */
    static void draw(Canvas c, Object[] device, Bitmap screen, float zoom, float ox, float oy, RectF screenOut) {
        String kind = (String) device[2];
        float w = (int) device[3], h = (int) device[4];
        float[] at = {zoom, ox, oy};
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        boolean phone = kind.equals("notch") || kind.equals("island") || kind.equals("square") || kind.equals("punch");
        if (phone || kind.equals("tablet") || kind.equals("watch")) {
            float top = kind.equals("watch") ? 70 : 0;
            float corner = kind.equals("square") ? 26 : kind.equals("tablet") ? 46 : kind.equals("watch") ? 90 : 62;
            if (kind.equals("watch")) {
                p.setColor(0xFF2B2E33);
                c.drawRoundRect(w * .2f, 0, w * .8f, h, 30, 30, p);
            }
            RectF body = new RectF(4, top + 2, w - 4, h - top - 2);
            p.setColor(0xFF6E737A);
            c.drawRoundRect(body, corner, corner, p);
            p.setColor(0xFF121316);
            body.inset(4, 4);
            c.drawRoundRect(body, corner - 4, corner - 4, p);
            float rim = kind.equals("tablet") ? 28 : kind.equals("watch") ? 22 : 10;
            body.inset(rim, rim);
            screen(c, body, screen, at, screenOut, Math.max(8, corner - 4 - rim));
            p.setColor(0xFF08090A);
            float mid = w / 2;
            if (kind.equals("notch")) c.drawRoundRect(mid - 82, body.top - 4, mid + 82, body.top + 26, 16, 16, p);
            else if (kind.equals("island")) c.drawRoundRect(mid - 58, body.top + 12, mid + 58, body.top + 44, 17, 17, p);
            else if (!kind.equals("tablet") && !kind.equals("watch")) c.drawCircle(mid, body.top + 24, 10, p);
        } else if (kind.equals("laptop")) {
            p.setColor(0xFF1A1B1E);
            c.drawRoundRect(100, 10, w - 100, h - 60, 24, 24, p);
            screen(c, new RectF(118, 30, w - 118, h - 74), screen, at, screenOut, 4);
            p.setColor(0xFFC9CCD1);
            c.drawRoundRect(10, h - 62, w - 10, h - 30, 14, 14, p);
            p.setColor(0xFF9A9EA5);
            c.drawRoundRect(w / 2 - 90, h - 62, w / 2 + 90, h - 50, 8, 8, p);
        } else if (kind.equals("monitor") || kind.equals("tv")) {
            float foot = kind.equals("tv") ? 40 : 130;
            p.setColor(0xFF9CA0A6);
            if (kind.equals("tv")) {
                c.drawRect(160, h - foot, 190, h - 6, p);
                c.drawRect(w - 190, h - foot, w - 160, h - 6, p);
            } else {
                c.drawRect(w / 2 - 70, h - foot, w / 2 + 70, h - 20, p);
                c.drawRoundRect(w / 2 - 190, h - 30, w / 2 + 190, h - 8, 10, 10, p);
            }
            p.setColor(0xFF15161A);
            c.drawRoundRect(6, 6, w - 6, h - foot, 16, 16, p);
            screen(c, new RectF(22, 22, w - 22, h - foot - 18), screen, at, screenOut, 4);
        } else if (kind.equals("polaroid") || kind.equals("frame")) {
            boolean photo = kind.equals("polaroid");
            p.setColor(photo ? 0xFFFDFDFB : 0xFF2A211B);
            c.drawRoundRect(0, 0, w, h, 10, 10, p);
            if (!photo) {
                p.setColor(0xFFF7F5F0);
                c.drawRect(34, 34, w - 34, h - 34, p);
            }
            screen(c, photo ? new RectF(34, 34, w - 34, h - 150) : new RectF(78, 78, w - 78, h - 78), screen, at, screenOut, 0);
        } else {
            boolean gx = kind.equals("gx"), plain = kind.equals("plain");
            p.setColor(gx ? 0xFF15101A : plain ? 0xFF24262B : 0xFFE6E8EC);
            c.drawRoundRect(0, 0, w, h, 18, 18, p);
            float bar = plain ? 8 : 58;
            if (!plain) {
                int[] dots = {0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840};
                for (int i = 0; i < 3; i++) {
                    p.setColor(gx ? 0xFFFA1E4E : dots[i]);
                    c.drawCircle(30 + i * 28, bar / 2, 9, p);
                }
                p.setColor(gx ? 0xFF2A2230 : Color.WHITE);
                c.drawRoundRect(kind.equals("chrome") ? 130 : w * .28f, 13, kind.equals("chrome") ? w - 40 : w * .72f, bar - 13, 16, 16, p);
            }
            float left = gx ? 56 : plain ? 8 : 0;
            if (gx) {
                p.setColor(0xFFFA1E4E);
                for (int i = 0; i < 7; i++) c.drawCircle(28, bar + 40 + i * 52, 8, p);
            }
            screen(c, new RectF(left, bar, w - (plain || gx ? 8 : 0), h - (plain || gx ? 8 : 0)), screen, at, screenOut, plain ? 4 : 0);
        }
    }

    /** The screenshot fills the screen (or sits inside it when made small); without one a soft placeholder. */
    private static void screen(Canvas c, RectF r, Bitmap shot, float[] at, RectF out, float corner) {
        if (out != null) out.set(r);
        Path clip = new Path();
        clip.addRoundRect(r, corner, corner, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (shot == null) {
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFF6F8FB, 0xFFD5DBE6, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
        } else {
            p.setColor(Color.BLACK);
            c.drawRect(r, p);
            c.drawBitmap(shot, null, place(r, shot, at[0], new float[]{at[1], at[2]}), p);
        }
        c.restore();
    }
}
