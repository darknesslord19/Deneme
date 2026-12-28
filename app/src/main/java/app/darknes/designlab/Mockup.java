package app.darknes.designlab;

import android.graphics.*;

/** Device and window frames drawn in code, with an optional screenshot inside. */
final class Mockup {
    /** name, category, kind, width, height */
    static final Object[][] DEVICES = {
            {"iPhone X", "Telefon", "notch", 390, 800},
            {"iPhone Pro", "Telefon", "island", 393, 820},
            {"iPhone Pro Max", "Telefon", "island", 430, 900},
            {"iPhone 16", "Telefon", "island", 390, 826},
            {"iPhone 14", "Telefon", "notch", 390, 812},
            {"iPhone mini", "Telefon", "notch", 360, 760},
            {"iPhone SE", "Telefon", "home", 380, 790},
            {"Galaxy Ultra", "Telefon", "square", 400, 830},
            {"Galaxy S", "Telefon", "punch", 390, 820},
            {"Galaxy S Plus", "Telefon", "punch", 410, 870},
            {"Galaxy A", "Telefon", "drop", 400, 860},
            {"Galaxy Z Flip", "Telefon", "flip", 390, 940},
            {"Katlanır", "Telefon", "punch", 700, 800},
            {"Pixel Pro", "Telefon", "punch", 400, 840},
            {"Pixel a", "Telefon", "punch", 390, 830},
            {"Xiaomi", "Telefon", "punch", 400, 860},
            {"Xiaomi Ultra", "Telefon", "punch", 410, 870},
            {"Redmi Note", "Telefon", "drop", 400, 880},
            {"POCO", "Telefon", "punch", 400, 865},
            {"OnePlus", "Telefon", "corner", 400, 865},
            {"Oppo", "Telefon", "corner", 400, 870},
            {"Vivo", "Telefon", "punch", 395, 870},
            {"Realme", "Telefon", "corner", 400, 870},
            {"Huawei Pro", "Telefon", "pill", 400, 860},
            {"Honor", "Telefon", "pill", 400, 870},
            {"Nothing Phone", "Telefon", "corner", 400, 855},
            {"Sony Xperia", "Telefon", "plainphone", 390, 900},
            {"Klasik telefon", "Telefon", "home", 370, 780},
            {"Tuşlu telefon", "Telefon", "keys", 360, 820},
            {"iPad Pro", "Tablet", "tablet", 800, 1060},
            {"iPad mini", "Tablet", "tablet", 700, 1020},
            {"iPad Yatay", "Tablet", "tablet", 1060, 800},
            {"Android Tablet", "Tablet", "tablet", 1000, 660},
            {"Galaxy Tab", "Tablet", "tablet", 1040, 680},
            {"MacBook Pro", "Bilgisayar", "laptop", 1100, 700},
            {"Laptop", "Bilgisayar", "laptop", 1100, 690},
            {"Monitör 27\"", "Bilgisayar", "monitor", 1100, 760},
            {"Geniş monitör", "Bilgisayar", "monitor", 1300, 720},
            {"iMac", "Bilgisayar", "imac", 1100, 900},
            {"TV", "Bilgisayar", "tv", 1100, 660},
            {"Web 1920", "Pencere", "plain", 1100, 640},
            {"Safari", "Pencere", "safari", 1100, 720},
            {"Chrome", "Pencere", "chrome", 1100, 720},
            {"Opera GX", "Pencere", "gx", 1100, 720},
            {"Koyu tarayıcı", "Pencere", "dark", 1100, 720},
            {"Kod penceresi", "Pencere", "code", 1100, 720},
            {"Gotik Kemer", "Çerçeve", "gothic", 700, 980},
            {"Gotik Altın", "Çerçeve", "gothicgold", 700, 980},
            {"Gotik Gül Penceresi", "Çerçeve", "goticrose", 800, 860},
            {"Gotik Demir", "Çerçeve", "goticiron", 700, 940},
            {"Gotik Oval", "Çerçeve", "goticoval", 700, 940},
            {"Gül Bahçesi", "Çerçeve", "roses", 700, 940},
            {"Sakura", "Çerçeve", "sakura", 700, 940},
            {"Papatya", "Çerçeve", "daisy", 700, 940},
            {"Ayçiçeği", "Çerçeve", "sunflower", 700, 940},
            {"Çiçek Çelengi", "Çerçeve", "wreath", 800, 800},
            {"Lavanta", "Çerçeve", "lavender", 800, 800},
            {"Yaprak Dalı", "Çerçeve", "leaves", 700, 940},
            {"Kalpli", "Çerçeve", "hearts", 800, 800},
            {"Altın Barok", "Çerçeve", "baroque", 700, 940},
            {"Art Deco", "Çerçeve", "deco", 700, 940},
            {"Neon", "Çerçeve", "neon", 700, 940},
            {"Film Şeridi", "Çerçeve", "film", 700, 940},
            {"Posta Pulu", "Çerçeve", "stamp", 700, 880},
            {"Ahşap", "Çerçeve", "wood", 700, 940},
            {"Polaroid", "Çerçeve", "polaroid", 600, 720},
            {"Poster çerçeve", "Çerçeve", "frame", 700, 940},
            {"Saat", "Diğer", "watch", 360, 520},
            {"Kare saat", "Diğer", "watchsquare", 360, 520},
            {"Oyun konsolu", "Diğer", "console", 1100, 520},
    };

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

    static Bitmap render(Object[] device, Bitmap shot, int longest, float zoom, float x, float y, float wide, float tall) {
        stretch[0] = wide;
        stretch[1] = tall;
        try {
            return render(device, shot, longest, zoom, x, y);
        } finally {
            stretch[0] = stretch[1] = 1;
        }
    }

    /** Sideways and upward stretch for the picture being drawn (only on the screen thread). */
    static final float[] stretch = {1, 1};

    /** Where the screenshot lands in a screen; also keeps the offsets (shares of the screen) in range. */
    static RectF place(RectF r, Bitmap shot, float zoom, float[] offset) {
        float k = Math.max(r.width() / shot.getWidth(), r.height() / shot.getHeight()) * zoom;
        float w = shot.getWidth() * k * stretch[0], h = shot.getHeight() * k * stretch[1];
        float mx = Math.abs(w - r.width()) / 2 / r.width(), my = Math.abs(h - r.height()) / 2 / r.height();
        mx = Math.max(.5f, mx);                  // the picture can be moved freely, also when it just fits
        my = Math.max(.5f, my);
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
        if (device[1].equals("Çerçeve") && !kind.equals("polaroid") && !kind.equals("frame")) {
            Path open = Frames.opening(kind, w, h);
            RectF r = new RectF();
            open.computeBounds(r, true);
            Frames.back(c, kind, w, h);
            screen(c, open, r, screen, at, screenOut);
            Frames.front(c, kind, w, h);
            return;
        }
        if (kind.equals("home") || kind.equals("keys")) { oldPhone(c, kind, w, h, screen, at, screenOut); return; }
        if (kind.equals("console")) { console(c, w, h, screen, at, screenOut); return; }
        boolean square = kind.equals("watchsquare");
        if (square) kind = "watch";
        boolean phone = kind.equals("notch") || kind.equals("island") || kind.equals("square") || kind.equals("punch")
                || kind.equals("drop") || kind.equals("corner") || kind.equals("pill") || kind.equals("plainphone") || kind.equals("flip");
        if (phone || kind.equals("tablet") || kind.equals("watch")) {
            float top = kind.equals("watch") ? 70 : 0;
            float corner = kind.equals("square") ? 26 : kind.equals("tablet") ? 46 : kind.equals("watch") ? (square ? 56 : 90) : kind.equals("plainphone") ? 34 : 62;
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
            else if (kind.equals("corner")) c.drawCircle(body.left + 34, body.top + 30, 11, p);
            else if (kind.equals("drop")) {
                Path drop = new Path();
                drop.moveTo(mid - 30, body.top - 4);
                drop.cubicTo(mid - 14, body.top - 2, mid - 18, body.top + 30, mid, body.top + 30);
                drop.cubicTo(mid + 18, body.top + 30, mid + 14, body.top - 2, mid + 30, body.top - 4);
                drop.close();
                c.drawPath(drop, p);
            } else if (kind.equals("pill")) c.drawRoundRect(mid - 46, body.top + 12, mid + 46, body.top + 36, 12, 12, p);
            else if (kind.equals("plainphone")) {
                p.setColor(0xFF33363C);
                c.drawRoundRect(mid - 40, 9, mid + 40, 14, 3, 3, p);
            } else if (!kind.equals("tablet") && !kind.equals("watch")) c.drawCircle(mid, body.top + 24, 10, p);
            if (kind.equals("flip")) {
                p.setColor(0x55000000);
                c.drawRect(body.left, h / 2 - 2, body.right, h / 2 + 2, p);
                p.setColor(0xFF9A9EA5);
                c.drawRect(0, h / 2 - 16, 6, h / 2 + 16, p);
                c.drawRect(w - 6, h / 2 - 16, w, h / 2 + 16, p);
            }
        } else if (kind.equals("laptop")) {
            p.setColor(0xFF1A1B1E);
            c.drawRoundRect(100, 10, w - 100, h - 60, 24, 24, p);
            screen(c, new RectF(118, 30, w - 118, h - 74), screen, at, screenOut, 4);
            p.setColor(0xFFC9CCD1);
            c.drawRoundRect(10, h - 62, w - 10, h - 30, 14, 14, p);
            p.setColor(0xFF9A9EA5);
            c.drawRoundRect(w / 2 - 90, h - 62, w / 2 + 90, h - 50, 8, 8, p);
        } else if (kind.equals("imac")) {
            p.setColor(0xFFB9BEC6);
            c.drawRect(w / 2 - 80, h - 200, w / 2 + 80, h - 24, p);
            c.drawRoundRect(w / 2 - 200, h - 36, w / 2 + 200, h - 8, 10, 10, p);
            p.setColor(0xFFD7DBE1);
            c.drawRoundRect(6, 6, w - 6, h - 150, 30, 30, p);
            screen(c, new RectF(28, 28, w - 28, h - 244), screen, at, screenOut, 4);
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
            boolean gx = kind.equals("gx"), plain = kind.equals("plain"), dark = kind.equals("dark") || kind.equals("code");
            p.setColor(dark ? 0xFF1E1F24 : gx ? 0xFF15101A : plain ? 0xFF24262B : 0xFFE6E8EC);
            c.drawRoundRect(0, 0, w, h, 18, 18, p);
            float bar = plain ? 8 : 58;
            if (!plain) {
                int[] dots = {0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840};
                for (int i = 0; i < 3; i++) {
                    p.setColor(gx ? 0xFFFA1E4E : dots[i]);
                    c.drawCircle(30 + i * 28, bar / 2, 9, p);
                }
                p.setColor(dark ? 0xFF33353D : gx ? 0xFF2A2230 : Color.WHITE);
                c.drawRoundRect(kind.equals("chrome") ? 130 : w * .28f, 13, kind.equals("chrome") ? w - 40 : w * .72f, bar - 13, 16, 16, p);
            }
            float left = gx ? 56 : plain ? 8 : kind.equals("code") ? 210 : 0;
            if (kind.equals("code")) {
                int[] tones = {0xFF7AA2F7, 0xFF9ECE6A, 0xFFBB9AF7, 0xFF565F89, 0xFFE0AF68};
                for (int i = 0; i < 14; i++) {
                    p.setColor(tones[i % 5]);
                    c.drawRoundRect(24 + (i % 3) * 16, bar + 26 + i * 42, 90 + (i * 37) % 100, bar + 38 + i * 42, 6, 6, p);
                }
            }
            if (gx) {
                p.setColor(0xFFFA1E4E);
                for (int i = 0; i < 7; i++) c.drawCircle(28, bar + 40 + i * 52, 8, p);
            }
            screen(c, new RectF(left, bar, w - (plain || gx ? 8 : 0), h - (plain || gx ? 8 : 0)), screen, at, screenOut, plain ? 4 : 0);
        }
    }

    private static void oldPhone(Canvas c, String kind, float w, float h, Bitmap screen, float[] at, RectF out) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean keys = kind.equals("keys");
        p.setColor(0xFF6E737A);
        c.drawRoundRect(4, 2, w - 4, h - 2, 56, 56, p);
        p.setColor(keys ? 0xFF2C3A55 : 0xFF17181B);
        c.drawRoundRect(8, 6, w - 8, h - 6, 52, 52, p);
        p.setColor(0xFF3A3D43);
        c.drawRoundRect(w / 2 - 36, 40, w / 2 + 36, 50, 5, 5, p);
        screen(c, keys ? new RectF(36, 80, w - 36, h * .48f) : new RectF(24, 90, w - 24, h - 100), screen, at, out, 4);
        p.setColor(0xFF45494F);
        if (!keys) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5);
            c.drawCircle(w / 2, h - 52, 28, p);
            return;
        }
        c.drawRoundRect(w / 2 - 50, h * .515f, w / 2 + 50, h * .575f, 30, 30, p);
        String[] labels = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(Color.WHITE);
        t.setTextSize(30);
        t.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 12; i++) {
            float x = w * (.22f + .28f * (i % 3)), y = h * (.625f + .09f * (i / 3));
            c.drawRoundRect(x - 40, y - 26, x + 40, y + 26, 24, 24, p);
            c.drawText(labels[i], x, y + 11, t);
        }
    }

    private static void console(Canvas c, float w, float h, Bitmap screen, float[] at, RectF out) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF23252B);
        c.drawRoundRect(0, 10, w, h - 10, 120, 120, p);
        screen(c, new RectF(230, 44, w - 230, h - 44), screen, at, out, 10);
        p.setColor(0xFF4A4E58);
        c.drawCircle(115, 160, 52, p);
        c.drawRect(95, 300, 135, 420, p);
        c.drawRect(55, 340, 175, 380, p);
        c.drawCircle(w - 115, 360, 52, p);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            c.drawCircle(w - 115 + (float) Math.cos(a) * 52, 160 + (float) Math.sin(a) * 52, 24, p);
        }
    }

    private static void screen(Canvas c, Path clip, RectF r, Bitmap shot, float[] at, RectF out) {
        if (out != null) out.set(r);
        c.save();
        c.clipPath(clip);
        picture(c, r, shot, at);
        c.restore();
    }

    /** The screenshot fills the screen (or sits inside it when made small); without one a soft placeholder. */
    private static void screen(Canvas c, RectF r, Bitmap shot, float[] at, RectF out, float corner) {
        if (out != null) out.set(r);
        Path clip = new Path();
        clip.addRoundRect(r, corner, corner, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        picture(c, r, shot, at);
        c.restore();
    }

    private static void picture(Canvas c, RectF r, Bitmap shot, float[] at) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (shot == null) {
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFFF6F8FB, 0xFFD5DBE6, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
        } else {
            p.setColor(Color.BLACK);
            c.drawRect(r, p);
            c.drawBitmap(shot, null, place(r, shot, at[0], new float[]{at[1], at[2]}), p);
        }
    }
}
