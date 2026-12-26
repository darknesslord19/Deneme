package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** The opening: the logo springs in, the tools line up, a wave settles into a line. Colours follow the theme. */
final class Splash extends View {
    /** When the editor should be built underneath, and the splash fade away. */
    static final long LENGTH = 1950, FADE = 260;

    private static final String[] ICONS = {"format-text-variant", "shape", "layers-triple", "brush", "creation"};
    private static final String[] LABELS = {"Metin", "Şekiller", "Katmanlar", "Çiz", "AI"};
    private static final String[] CHIP_ICONS = {"information", "shield-check", "cellphone"};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave = new Path(), leaf = new Path(), letter = new Path();
    private final String[] chips;
    private final float d;
    private Typeface display = Typeface.DEFAULT_BOLD;
    private long start;

    Splash(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        try { display = Typeface.createFromAsset(c.getAssets(), "fonts/Poppins Kalın.ttf"); }
        catch (RuntimeException ignored) { }
        String version = "";
        try { version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        chips = new String[]{"v" + version, T.t("Ücretsiz"), "Android"};
        setBackgroundColor(Ui.BG);
        // the D and its leaf, in the 48 x 48 box of the app's icon
        letter.moveTo(14, 13); letter.rLineTo(9, 0); letter.rCubicTo(15, 0, 15, 22, 0, 22); letter.rLineTo(-9, 0); letter.close();
        letter.moveTo(20, 18); letter.rLineTo(0, 12); letter.rLineTo(3, 0); letter.rCubicTo(7, 0, 7, -12, 0, -12); letter.close();
        leaf.moveTo(32, 15); leaf.rCubicTo(0, -6, 4, -8, 8, -8); leaf.rCubicTo(0, 5, -3, 8, -8, 8); leaf.close();
    }

    /** Touches stay here until the editor is ready. */
    @Override public boolean onTouchEvent(MotionEvent e) { return true; }

    private static float seg(float t, float from, float length) { return Math.max(0, Math.min(1, (t - from) / length)); }

    private static float out(float x) { return 1 - (1 - x) * (1 - x) * (1 - x); }

    /** Past the end and back. */
    private static float back(float x) {
        float y = x - 1;
        return 1 + 2.9f * y * y * y + 1.9f * y * y;
    }

    private static int fade(int color, float alpha) {
        return (color & 0xFFFFFF) | Math.round(Math.max(0, Math.min(1, alpha)) * (color >>> 24)) << 24;
    }

    /** A little of the colour on white. */
    private static int white(int color, float part) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) out |= Math.round(255 + ((color >> shift & 255) - 255) * part) << shift;
        return out;
    }

    private void write(Canvas c, String s, float x, float y, float size, Typeface face, int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(face);
        p.setTextSize(size * d);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    private void icon(Canvas c, String name, float x, float y, float size, int color) {
        String data = Icons.all(getContext()).get(name);
        if (data == null) return;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.save();
        c.translate(x - size / 2, y - size / 2);
        c.scale(size / 24, size / 24);
        c.drawPath(Icons.path(data), p);
        c.restore();
    }

    @Override protected void onDraw(Canvas c) {
        if (start == 0) start = SystemClock.uptimeMillis();
        float t = (SystemClock.uptimeMillis() - start) / 1000f;
        float w = getWidth(), h = getHeight(), x = w / 2;
        // on short or narrow screens everything shrinks together
        float fit = Math.min(1, Math.min(h / (640 * d), w / (370 * d)));
        float top = h / 2 - 260 * d * fit;
        float[] hsl = new float[3];
        ColorUtils.hsl(Ui.GREEN, hsl);
        int second = ColorUtils.color(255, (hsl[0] + 45) % 360, hsl[1] * .85f, Math.max(.2f, hsl[2] * .85f));

        c.save();
        c.scale(fit, fit, x, h / 2);
        // the soft light behind the logo
        float glow = seg(t, .05f, .5f);
        float gx = x, gy = top + 70 * d, gr = 260 * d * (1 + .05f * (float) Math.sin(t * 3));
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(gx, gy, gr, new int[]{fade(Ui.LIGHT, .85f * glow), fade(Ui.LIGHT, .35f * glow), fade(Ui.LIGHT, 0)},
                new float[]{0, .5f, 1}, Shader.TileMode.CLAMP));
        p.setColor(0xFF000000);
        c.drawCircle(gx, gy, gr, p);

        float a = seg(t, .05f, .34f);
        if (a > 0) {
            float side = 118 * d * (.25f + .75f * back(a)), alpha = Math.min(1, a * 2);
            float cy = top + 70 * d;
            RectF box = new RectF(x - side / 2, cy - side / 2, x + side / 2, cy + side / 2);
            p.setShader(new LinearGradient(box.left, box.top, box.right, box.bottom, Ui.GREEN, second, Shader.TileMode.CLAMP));
            p.setColor(fade(0xFF000000, alpha));
            p.setShadowLayer(18 * d, 0, 10 * d, fade(Ui.GREEN, .3f * alpha));
            c.drawRoundRect(box, side * .27f, side * .27f, p);
            p.clearShadowLayer();
            p.setShader(null);
            float u = side / 48;
            c.save();
            c.translate(box.left, box.top);
            c.scale(u, u);
            float k = seg(t, .22f, .2f);
            if (k > 0) {
                c.save();
                c.scale(.35f + .65f * back(k), .35f + .65f * back(k), 24, 24);
                p.setColor(fade(0xFFFFFFFF, k));
                letter.setFillType(Path.FillType.EVEN_ODD);
                c.drawPath(letter, p);
                c.restore();
            }
            float l = seg(t, .44f, .22f);
            if (l > 0) {
                c.save();
                c.scale(back(l), back(l), 32, 15);
                c.rotate(-40 * (1 - l), 32, 15);
                p.setColor(fade(white(Ui.GREEN, .16f), Math.min(1, l * 2)));
                c.drawPath(leaf, p);
                c.restore();
            }
            c.restore();
        }

        float k = seg(t, .42f, .3f);
        write(c, "DesignLab", x, top + 190 * d + (1 - out(k)) * 10 * d, 38, display, fade(Ui.INK, k));
        k = seg(t, .47f, .3f);
        float lift = (1 - out(k)) * 10 * d;
        write(c, T.t("Fotoğraf üzerine metin. Şekiller,"), x, top + 225 * d + lift, 14, Typeface.DEFAULT, fade(Ui.INK, k * .8f));
        write(c, T.t("katmanlar, PSD ve AI araçları."), x, top + 247 * d + lift, 14, Typeface.DEFAULT, fade(Ui.INK, k * .8f));

        for (int i = 0; i < ICONS.length; i++) {
            float q = seg(t, .52f + i * .09f, .26f);
            if (q <= 0) continue;
            float cx = x + (i - 2) * 68 * d, cy = top + 296 * d, s = .4f + .6f * back(q), alpha = Math.min(1, q * 1.6f);
            c.save();
            c.scale(s, s, cx, cy + 10 * d);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(fade(Ui.LIGHT, alpha));
            c.drawRoundRect(cx - 23 * d, cy - 23 * d, cx + 23 * d, cy + 23 * d, 16 * d, 16 * d, p);
            icon(c, ICONS[i], cx, cy, 25 * d, fade(Ui.INK, alpha));
            write(c, T.t(LABELS[i]), cx, cy + 40 * d, 11, Typeface.DEFAULT_BOLD, fade(Ui.INK, alpha));
            c.restore();
        }

        // what is happening, the first line giving way to the second
        float in = seg(t, .42f, .3f), swap = seg(t, .7f, .18f), sy = top + 385 * d;
        write(c, T.t("Tema hazırlanıyor…"), x, sy - swap * 7 * d, 13, Typeface.DEFAULT, fade(Ui.INK, in * (1 - swap) * .8f));
        write(c, T.t("Düzenleyici açılıyor…"), x, sy + (1 - swap) * 7 * d, 13, Typeface.DEFAULT, fade(Ui.INK, swap));

        // the wave: drawn from the left, then it lies down flat
        float draw = out(seg(t, .42f, .45f)), amp = 4 * d * (1 - out(seg(t, 1f, .32f)));
        if (draw > 0) {
            float left = x - 135 * d, y = top + 406 * d, end = 270 * d * draw;
            wave.rewind();
            for (float s = 0; s <= end; s += 1.5f * d) {
                float wy = y + (float) Math.sin(s / (6.8f * d) - t * 11) * amp;
                if (s == 0) wave.moveTo(left, wy); else wave.lineTo(left + s, wy);
            }
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.2f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Ui.GREEN);
            c.drawPath(wave, p);
            p.setStyle(Paint.Style.FILL);
            if (draw < 1) c.drawCircle(left + 270 * d, y, 1.8f * d, p);
        }
        c.restore();

        // the three notes at the foot
        k = seg(t, .52f, .3f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(12 * d * fit);
        float[] wide = new float[3];
        float all = 0;
        for (int i = 0; i < 3; i++) all += wide[i] = p.measureText(chips[i]) + 46 * d * fit;
        float left = x - (all + 16 * d * fit) / 2, cy = h - 40 * d + (1 - out(k)) * 10 * d;
        for (int i = 0; i < 3; i++) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(fade(Ui.BAR, k));
            c.drawRoundRect(left, cy - 16 * d * fit, left + wide[i], cy + 16 * d * fit, 18 * d, 18 * d, p);
            icon(c, CHIP_ICONS[i], left + 20 * d * fit, cy, 14 * d * fit, fade(Ui.INK, k * .55f));
            write(c, chips[i], left + 30 * d * fit + (wide[i] - 46 * d * fit) / 2, cy + 4 * d * fit, 12 * fit, Typeface.DEFAULT_BOLD, fade(Ui.INK, k));
            left += wide[i] + 8 * d * fit;
        }

        if (isShown() && t * 1000 < LENGTH + FADE + 100) postInvalidateOnAnimation();
    }
}
