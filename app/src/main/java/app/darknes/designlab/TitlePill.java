package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

/** The title button: every few seconds "DesignLab" and "DarknesLord" change places with each other. */
final class TitlePill extends View {
    private static final String[] NAMES = {"DesignLab", "DarknesLord"};
    private static final float[] SIZES = {16f, 14.5f};          // sp; the longer name is a little smaller
    private static final long HOLD = 5000;
    private static final float LENGTH = 1.6f;                   // seconds one change takes
    static int LIGHT = 0xFFC8F0BB, TINT = 0xFF96EB78;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG), paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable logo;
    private final Path star = new Path(), big = new Path(), small = new Path();
    private int name = 0;                 // the name shown, or the one arriving
    private long start = -1;              // when the running change began, -1 while resting
    private final Runnable change = () -> {
        name = 1 - name;
        start = SystemClock.uptimeMillis();
        setContentDescription(NAMES[name]);
        invalidate();
    };

    TitlePill(Context c) {
        super(c);
        logo = c.getDrawable(new int[]{R.drawable.ic_launcher, R.drawable.ic_logo_blue, R.drawable.ic_logo_purple,
                R.drawable.ic_logo_brick, R.drawable.ic_logo_grey}[Theme.chosen(c)]);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        for (int i = 0; i < 32; i++) {                          // a four pointed sparkle of radius 1
            double a = i * Math.PI / 16;
            float k = (float) Math.pow(Math.pow(Math.abs(Math.cos(a)), .6) + Math.pow(Math.abs(Math.sin(a)), .6), -1 / .6);
            float x = (float) (k * Math.cos(a)), y = (float) (k * Math.sin(a));
            if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
        }
        star.close();
        setContentDescription(NAMES[0]);
    }

    /** Counts down only while the button can be seen and nothing is open above it. */
    private void schedule(boolean run) {
        removeCallbacks(change);
        start = -1;
        if (run) postDelayed(change, HOLD);
        invalidate();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        schedule(visible && hasWindowFocus());
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        schedule(focus && isShown());
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(change);
        super.onDetachedFromWindow();
    }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    private static float ease(float v) { float r = 1 - clamp(v); return 1 - r * r * r; }

    private static float back(float v) { float r = clamp(v) - 1; return 1 + r * r * (2.6f * r + 1.6f); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    /** Text size that also fits the button when the phone's font is set large. */
    private float size(int n) {
        float size = SIZES[n] * getResources().getDisplayMetrics().scaledDensity;
        text.setTextSize(size);
        float room = getWidth() - dp(28 + 8 + 10), wide = text.measureText(NAMES[n]);
        return wide > room ? size * room / wide : size;
    }

    private float total(int n) {
        text.setTextSize(size(n));
        return dp(36) + text.measureText(NAMES[n]);
    }

    @Override protected void onDraw(Canvas c) {
        float t = start < 0 ? -1 : (SystemClock.uptimeMillis() - start) / 1000f;
        if (t >= LENGTH) {
            start = -1;
            t = -1;
            postDelayed(change, HOLD);
        }
        int old = 1 - name;
        float width = t < 0 ? total(name) : total(old) + (total(name) - total(old)) * ease(t / .8f);
        float left = (getWidth() - width) / 2, cx = left + dp(14), cy = getHeight() / 2f, tx = left + dp(36);

        // the badge spins and shrinks away, a sparkle turns, the logo springs back
        float scale = 1, turn = 0;
        boolean sparkle = false;
        if (t >= 0 && t < .3f) {
            scale = 1 - .75f * ease(t / .3f);
            turn = 180 * ease(t / .3f);
        } else if (t >= .3f && t < .7f) {
            float u = (t - .3f) / .4f;
            scale = .25f + .75f * back(u);
            turn = 180 + 180 * ease(u);
            sparkle = true;
        } else if (t >= .7f && t < 1) {
            scale = 1 + .12f * (float) Math.sin(Math.PI * (t - .7f) / .3f);
        }
        float half = dp(14) * scale;
        c.save();
        c.rotate(turn, cx, cy);
        paint.setStyle(Paint.Style.FILL);
        if (sparkle) {
            paint.setColor(LIGHT);
            c.drawRoundRect(cx - half * .9f, cy - half * .9f, cx + half * .9f, cy + half * .9f, half * .55f, half * .55f, paint);
            paint.setColor(Ui.GREEN);
            Matrix m = new Matrix();
            m.setScale(half * .61f, half * .61f);
            m.postTranslate(cx - half * .14f, cy + half * .09f);
            star.transform(m, big);
            c.drawPath(big, paint);
            m.setScale(half * .32f, half * .32f);
            m.postTranslate(cx + half * .42f, cy - half * .42f);
            star.transform(m, small);
            c.drawPath(small, paint);
        } else {
            paint.setColor(Color.WHITE);
            c.drawCircle(cx, cy, half, paint);
            int in = Math.round(half - dp(3) * scale);
            logo.setBounds(Math.round(cx) - in, Math.round(cy) - in, Math.round(cx) + in, Math.round(cy) + in);
            logo.draw(c);
        }
        c.restore();
        if (t >= .7f && t < 1.35f) {                            // a ring spreads out from the logo
            float u = (t - .7f) / .65f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.5f));
            paint.setColor(LIGHT);
            paint.setAlpha(Math.round(230 * (1 - u)));
            c.drawCircle(cx, cy, Math.min(dp(14 + 8 * ease(u)), cy - dp(1)), paint);
            paint.setAlpha(255);
        }

        if (t >= 0 && t < .45f)                                 // old letters leave upwards, one after another
            for (int i = 0; i < NAMES[old].length(); i++) {
                float gone = ease((t - i * .02f) / .2f);
                letter(c, old, i, tx, cy, 1 - gone, -12 * gone, ease(t / .2f));
            }
        for (int i = 0; i < NAMES[name].length(); i++) {        // new ones hop in from below
            float alpha = 1, rise = 0, tint = 0;
            if (t >= 0) {
                alpha = ease((t - .35f - i * .055f) / .25f);
                rise = 12 * (1 - back((t - .35f - i * .055f) / .38f));
                tint = 1 - ease((t - .6f - i * .055f) / .45f);
            }
            letter(c, name, i, tx, cy, alpha, rise, tint);
        }
        if (start >= 0) postInvalidateOnAnimation();
    }

    private void letter(Canvas c, int n, int i, float x, float cy, float alpha, float rise, float tint) {
        if (alpha <= 0) return;
        text.setTextSize(size(n));
        int r = Math.round(255 + (Color.red(TINT) - 255) * tint), b = Math.round(255 + (Color.blue(TINT) - 255) * tint);
        int g = Math.round(255 + (Color.green(TINT) - 255) * tint);
        text.setColor(Color.argb(Math.round(255 * alpha), r, g, b));
        String word = NAMES[n];
        c.drawText(word, i, i + 1, x + text.measureText(word, 0, i), cy - (text.ascent() + text.descent()) / 2 + dp(rise), text);
    }
}
