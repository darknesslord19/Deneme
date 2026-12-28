package app.darknes.designlab;

import android.graphics.*;
import java.util.ArrayList;

/**
 * Raised and cut-in icons. Every part is a mask that either stands on the surface (drop shadow, lit edge) or is
 * sunk into it (inner shadow, bright lip). All sizes are in a 720 px design; {@code sc} scales the whole.
 */
final class IconRender {
    static final int N = 720, SIDE = 428, OFF = 146;
    static final float U = SIDE / 100f;

    interface Draw { void on(Canvas c, Paint p); }

    static final class State {
        int[] bg, b, s, a, m;
        int mode = 1, depth = 55, shadow = 65, gloss = 55, light = 0, round = 54, size = 100;
        float x, y, rot;
        boolean plate = true, see;

        State copy() {
            State o = new State();
            o.bg = bg.clone(); o.b = b.clone(); o.s = s.clone(); o.a = a.clone(); o.m = m.clone();
            o.mode = mode; o.depth = depth; o.shadow = shadow; o.gloss = gloss; o.light = light; o.round = round;
            o.size = size; o.x = x; o.y = y; o.rot = rot; o.plate = plate; o.see = see;
            return o;
        }
    }

    // ---------- shapes on a 100 x 100 grid ----------

    static final class Part {
        final char type;          // u raised, d sunk, f flat
        final char role;          // b body, s symbol, a accent, m mark, f floor of the seat
        final Draw draw;
        float h = 1, al = 1, blur;
        float[] g;
        boolean low, flip, fix, thin, across, still, clipBody, edge;

        Part(char type, Draw draw, char role) { this.type = type; this.draw = draw; this.role = role; }
        Part h(float v) { h = v; return this; }
        Part al(float v) { al = v; return this; }
        Part blur(float v) { blur = v; return this; }
        Part g(float a, float b) { g = new float[]{a, b}; return this; }
        Part low() { low = true; return this; }
        Part flip() { flip = true; return this; }
        Part fix() { fix = true; return this; }
        Part thin() { thin = true; return this; }
        Part across() { across = true; return this; }
        Part still() { still = true; return this; }
        Part clipBody() { clipBody = true; return this; }
        Part edge() { edge = true; return this; }
        Part with(Draw d) {
            Part o = new Part(type, d, role);
            o.h = h; o.al = al; o.blur = blur; o.g = g; o.low = low; o.flip = flip; o.fix = fix; o.thin = thin;
            o.across = across; o.still = still; o.clipBody = clipBody; o.edge = edge;
            return o;
        }
    }

    static Part up(Draw d, char c) { return new Part('u', d, c); }
    static Part down(Draw d, char c) { return new Part('d', d, c); }
    static Part flat(Draw d, char c) { return new Part('f', d, c); }

    static Draw rr(float x, float y, float w, float h, float... r) {
        return (c, p) -> {
            float[] radii = new float[8];
            for (int i = 0; i < 4; i++) radii[i * 2] = radii[i * 2 + 1] = r.length == 1 ? r[0] : r[i];
            Path path = new Path();
            path.addRoundRect(x, y, x + w, y + h, radii, Path.Direction.CW);
            c.drawPath(path, p);
        };
    }

    static Draw dot(float x, float y, float r) { return (c, p) -> c.drawCircle(x, y, r, p); }

    static Draw ring(float x, float y, float r, float w) {
        return (c, p) -> {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w);
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.FILL);
        };
    }

    static Draw poly(float round, float... v) {
        return (c, p) -> {
            Path path = new Path();
            path.moveTo(v[0], v[1]);
            for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
            path.close();
            if (round > 0) {
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                p.setStrokeWidth(round);
            }
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        };
    }

    static Draw line(float w, float... v) {
        return (c, p) -> {
            Path path = new Path();
            path.moveTo(v[0], v[1]);
            for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        };
    }

    static Draw path(String data) { return (c, p) -> c.drawPath(Icons.path(data), p); }

    static Draw all(Draw... d) { return (c, p) -> { for (Draw one : d) one.on(c, p); }; }

    private static Draw shrink(Draw d, float k) {
        return (c, p) -> {
            c.save();
            c.scale(k, k, 50, 50);
            d.on(c, p);
            c.restore();
        };
    }

    private static final String HAND = "M34 31c2-3 6-3 8-1l5 7c1 2 1 4-1 5l-3 3c3 7 8 12 15 15l3-3c1-2 3-2 5-1l7 5c2 2 2 5 0 8l-3 3c-3 3-7 3-11 2C45 69 33 57 29 43c-1-4 0-7 2-9z";
    private static final String HEART = "M50 72C27 57 22 43 30 34c7-7 17-5 20 3c3-8 13-10 20-3c8 9 3 23-20 38z";

    /** The round seat most symbols sit in: a groove, then the floor. */
    private static Part[] seated(Part... symbols) {
        Part[] out = new Part[3 + symbols.length];
        out[0] = down(dot(50, 50, 32), 'b');
        out[1] = up(ring(50, 50, 29.5f, 3.4f), 'b').low();
        out[2] = down(dot(50, 50, 25.5f), 'f');
        for (int i = 0; i < symbols.length; i++) out[3 + i] = symbols[i].with(shrink(symbols[i].draw, .74f));
        return out;
    }

    private static Part sym(Draw d) { return up(d, 's').flip(); }

    static final String[] NAMES = {"Kamera", "Oynat", "Telefon", "Mesaj", "Zarf", "Cüzdan", "Halka", "Müzik", "Ev", "Galeri", "Ayar", "Kalp", "Yıldız"};
    private static Part[][] ready;

    private static Draw gear() {
        return (c, p) -> {
            for (int i = 0; i < 8; i++) {
                c.save();
                c.rotate(i * 45, 50, 50);
                c.drawRoundRect(46, 29, 54, 40, 2.5f, 2.5f, p);
                c.restore();
            }
            c.drawCircle(50, 50, 15, p);
        };
    }

    static synchronized Part[] icon(int i) {
        if (ready == null) {
            float[] star = new float[20];
            for (int k = 0; k < 10; k++) {
                double at = k * Math.PI / 5 - Math.PI / 2;
                float r = k % 2 == 1 ? 11 : 24;
                star[k * 2] = 50 + (float) Math.cos(at) * r;
                star[k * 2 + 1] = 52 + (float) Math.sin(at) * r;
            }
            ready = new Part[][]{
                    {flat(rr(0, 0, 100, 49.6f, 27, 27, 0, 0), 'b').g(.1f, -.02f).still(), down(rr(0, 49.4f, 100, .9f, 0), 'b').thin().still(),
                            up(dot(50, 50, 32), 'b').h(1.5f), up(dot(50, 50, 27), 'b').low().g(-.16f, .06f), down(dot(50, 50, 23), 'b').g(-.55f, -.35f),
                            up(dot(50, 50, 19), 's').low().g(.04f, -.3f), down(dot(50, 50, 14.5f), 's').g(-.5f, -.2f), up(dot(50, 50, 10), 'b').low().g(-.05f, -.35f),
                            down(dot(50, 50, 6.5f), 'b').g(-.6f, -.4f), up(dot(50, 50, 3.8f), 's').low().g(.25f, -.1f), flat(dot(48.6f, 48.6f, 1.1f), 'a'),
                            flat(path("M30.5 57C27 45 33 33 44 29c-4 8-4 17 1 24c-5 1-10 2-14.5 4z"), 'a').al(.2f),
                            flat(path("M62 28.5C70 33 74 41 73 51c-1 11-9 20-20 22z"), 'a').al(.16f),
                            up(dot(82, 17.5f, 3.4f), 'b').g(.25f, 0), down(dot(82, 17.5f, 2.1f), 'b').g(-.6f, -.4f), flat(dot(81.3f, 16.8f, .8f), 'a')},
                    {down(dot(50, 50, 34), 'b'), up(dot(50, 50, 29), 'b').h(.7f), down(poly(4, 41, 34, 68, 50, 41, 66), 's').flip()},
                    seated(sym(path(HAND)).fix()),
                    seated(sym(all(rr(33, 37, 34, 23, 9), poly(1.5f, 39, 56, 36, 68, 50, 58))),
                            down(all(dot(42, 48.5f, 2.4f), dot(50, 48.5f, 2.4f), dot(58, 48.5f, 2.4f)), 's')),
                    {down(rr(11, 14, 78, 60, 15, 15, 0, 0), 'b').g(-.4f, -.2f), up(rr(11.5f, 14.5f, 77, 75, 13), 'a').g(.18f, -.12f),
                            flat(rr(27, 34, 46, 2.8f, 1.4f), 'm').edge(), flat(rr(27, 45, 46, 2.8f, 1.4f), 'm').edge(),
                            up(path("M0 25L50 53L100 25V100H0z"), 'b').h(.8f).clipBody(),
                            up(path("M100 79L50 53L100 25z"), 'b').low().clipBody().g(.06f, -.1f)},
                    {down(rr(24, 14.6f, 62, 30, 9, 9, 0, 0), 'b').g(-.45f, -.25f), up(rr(24, 15.2f, 61, 22, 0, 8, 0, 0), 'a').across(),
                            up(path("M0 0H13.5L36.5 25.6H100V100H0z"), 'b').h(.9f).clipBody().g(.05f, -.1f),
                            flat(rr(15, 31, 70, 54, 9), 'b').al(.55f).g(.07f, .02f).blur(10)},
                    {down(dot(50, 50, 38), 'b'), up(ring(50, 50, 31, 7), 'b').h(.8f), down(dot(50, 50, 22), 'b'), up(dot(50, 50, 16), 's').flip().low(),
                            down(dot(50, 50, 8), 'b')},
                    seated(sym(all(dot(42, 62, 6), dot(60, 58, 6), line(3.4f, 46.5f, 61, 46.5f, 38, 64.5f, 34, 64.5f, 57)))),
                    seated(sym(poly(3, 50, 32, 68, 47, 63, 47, 63, 66, 37, 66, 37, 47, 32, 47)), down(rr(45, 53, 10, 13, 3, 3, 0, 0), 's')),
                    {down(rr(14, 22, 72, 56, 14), 'b'), up(rr(18, 26, 64, 48, 11), 'b').low(), down(rr(22, 30, 56, 40, 8), 'f'),
                            sym(dot(36, 42, 5)), sym(poly(1.5f, 26, 66, 43, 50, 53, 59, 61, 51, 74, 66)).low()},
                    seated(sym(gear()), down(dot(50, 50, 7), 's')),
                    seated(sym(path(HEART))),
                    seated(sym(poly(2.5f, star)))};
        }
        return ready[i];
    }

    // ---------- drawing ----------

    private static final float[][] LIGHT = {{-.55f, -.83f}, {0, -1}, {.55f, -.83f}};
    private final float sc;
    private final int n;
    private final Bitmap tmp, tmp2;
    private final Canvas t, t2;
    private final PorterDuffXfermode in = new PorterDuffXfermode(PorterDuff.Mode.SRC_IN),
            out = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT), atop = new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP);
    private float lx, ly, d, sh, gl;
    private Canvas face;

    IconRender(int pixels) {
        n = pixels;
        sc = pixels / (float) N;
        tmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        tmp2 = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        t = new Canvas(tmp);
        t2 = new Canvas(tmp2);
    }

    static int tone(int c, float k, float alpha) {
        int[] v = {Color.red(c), Color.green(c), Color.blue(c)};
        for (int i = 0; i < 3; i++) v[i] = Math.max(0, Math.min(255, Math.round(k > 0 ? v[i] + (255 - v[i]) * k : v[i] * (1 + k))));
        return Color.argb(Math.round(255 * Math.max(0, Math.min(1, alpha))), v[0], v[1], v[2]);
    }

    private static int white(float a) { return Color.argb(Math.round(255 * Math.min(1, a)), 255, 255, 255); }
    private static int black(float a) { return Color.argb(Math.round(255 * Math.min(1, a)), 0, 0, 0); }

    /** A gradient running from the lit side to the dark side. */
    private Shader fall(int a, int b, float reach) {
        float c = n / 2f, r = reach * sc;
        return new LinearGradient(c + lx * r, c + ly * r, c - lx * r, c - ly * r, a, b, Shader.TileMode.CLAMP);
    }

    /** A mask of a shape; with {@code move} the user's size, turn and position apply to it. */
    private Bitmap mask(Draw draw, State move) {
        Bitmap m = Bitmap.createBitmap(n, n, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(m);
        c.translate(n / 2f, n / 2f);
        c.scale(U * sc, U * sc);
        if (move != null) {
            c.translate(move.x, move.y);
            c.rotate(move.rot);
            c.scale(move.size / 100f, move.size / 100f);
        }
        c.translate(-50, -50);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        draw.on(c, p);
        return m;
    }

    /*
     * An ALPHA_8 bitmap is drawn as coverage, so pixels it does not cover are left alone: DST_IN with it keeps
     * everything. Keeping the inside of a shape is therefore done by taking away what is outside it.
     */
    private Bitmap outside(Bitmap m) {
        Bitmap inverse = Bitmap.createBitmap(n, n, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(inverse);
        c.drawColor(0xFF000000);
        Paint away = new Paint();
        away.setXfermode(out);
        c.drawBitmap(m, 0, 0, away);
        return inverse;
    }

    private void cut(Bitmap m, Bitmap to) {
        Bitmap rest = outside(to);
        Paint p = new Paint();
        p.setXfermode(out);
        new Canvas(m).drawBitmap(rest, 0, 0, p);
        rest.recycle();
    }

    /** The mask's blurred shadow, moved by (dx, dy), onto a canvas. */
    private void cast(Canvas c, Bitmap m, float dx, float dy, float blur, int color) {
        Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
        soft.setMaskFilter(new BlurMaskFilter(Math.max(.6f, blur * .866f * sc), BlurMaskFilter.Blur.NORMAL));
        int[] at = new int[2];
        Bitmap b = m.extractAlpha(soft, at);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(color);
        c.drawBitmap(b, at[0] + dx * sc, at[1] + dy * sc, p);
        b.recycle();
    }

    /** The sliver of a mask left after taking away itself moved by (dx, dy), painted onto the picture. */
    private void sliver(Bitmap m, float dx, float dy, Shader shader, int color, float soft) {
        tmp.eraseColor(0);
        t.drawBitmap(m, 0, 0, null);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setXfermode(out);
        if (soft > 0) {
            Paint blur = new Paint();
            blur.setMaskFilter(new BlurMaskFilter(Math.max(.6f, soft * .866f * sc), BlurMaskFilter.Blur.NORMAL));
            int[] at = new int[2];
            Bitmap b = m.extractAlpha(blur, at);
            t.drawBitmap(b, at[0] + dx * sc, at[1] + dy * sc, p);
            b.recycle();
        } else t.drawBitmap(m, dx * sc, dy * sc, p);
        Paint fill = new Paint();
        fill.setColor(shader == null ? color : 0xFF000000);
        fill.setShader(shader);
        fill.setXfermode(in);
        t.drawPaint(fill);
        face.drawBitmap(tmp, 0, 0, null);
    }

    /** Colour (or one of the catalogue's gradients) with the light falling across it, inside what is already there. */
    private void skin(Canvas c, int[] v, float span, float a, float b, boolean onMask) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (onMask) p.setXfermode(in);
        if (v.length < 2) {
            p.setShader(fall(tone(v[0], a, 1), tone(v[0], b, 1), SIDE * .62f));
            c.drawPaint(p);
            return;
        }
        float half = span * sc / 2;
        p.setColor(v[0]);
        p.setShader(Render.shader(v, new RectF(n / 2f - half, n / 2f - half, n / 2f + half, n / 2f + half)));
        c.drawPaint(p);
        Paint light = new Paint();
        light.setShader(fall(a > 0 ? white(a) : black(-a), b > 0 ? white(b) : black(-b), span / 2));
        light.setXfermode(atop);
        c.drawPaint(light);
    }

    private void fill(Bitmap m, int[] v, float span, float a, float b, float alpha) {
        tmp.eraseColor(0);
        t.drawBitmap(m, 0, 0, null);
        skin(t, v, span, a, b, true);
        Paint p = new Paint();
        p.setAlpha(Math.round(255 * alpha));
        face.drawBitmap(tmp, 0, 0, p);
    }

    private void raised(Bitmap m, int[] color, float depth, float[] g, boolean across, float span) {
        float k = d * depth;
        if (g == null) g = new float[]{.08f, -.13f};
        cast(face, m, -lx * k * 1.7f, -ly * k * 1.7f, k * 3.2f, black(.62f * sh));
        cast(face, m, -lx * k * .3f, -ly * k * .3f, k * .55f, black(.65f * sh));
        if (across && color.length < 2) {
            tmp.eraseColor(0);
            t.drawBitmap(m, 0, 0, null);
            Paint p = new Paint();
            p.setShader(new LinearGradient(n * .35f, 0, n * .68f, 0, new int[]{tone(color[0], .4f, 1), color[0] | 0xFF000000, tone(color[0], -.38f, 1)}, null, Shader.TileMode.CLAMP));
            p.setXfermode(in);
            t.drawPaint(p);
            face.drawBitmap(tmp, 0, 0, null);
        } else fill(m, color, span, g[0], g[1], 1);
        sliver(m, lx * 2.2f, ly * 2.2f, fall(black(.05f), black(.55f), SIDE * .62f), 0, 0);
        sliver(m, -lx * 5, -ly * 5, null, white(.09f * gl), 5);
        sliver(m, -lx * 1.7f, -ly * 1.7f, fall(white(.78f * gl), white(.06f * gl), SIDE * .62f), 0, 0);
    }

    private void sunk(Bitmap m, int[] color, boolean thin, float[] g, float span) {
        float k = thin ? 2 : d;
        if (g == null) g = new float[]{-.14f, .03f};
        Bitmap inverse = outside(m);
        tmp2.eraseColor(0);
        skin(t2, color, span, g[0], g[1], false);
        cast(t2, inverse, -lx * k * 1.1f, -ly * k * 1.1f, k * 1.8f, black(.9f * sh));
        Paint only = new Paint();
        only.setXfermode(out);
        t2.drawBitmap(inverse, 0, 0, only);
        inverse.recycle();
        face.drawBitmap(tmp2, 0, 0, null);
        sliver(m, -lx * 2.6f, -ly * 2.6f, null, black(.78f), 0);
        sliver(m, lx * 1.8f, ly * 1.8f, fall(white(.04f * gl), white(.72f * gl), SIDE * .62f), 0, 0);
    }

    /**
     * The icon as a new bitmap: one of the ready ones ({@code ready >= 0}), or the given symbol (32 units wide,
     * centred) in the round seat.
     */
    Bitmap render(State st, int ready, Draw symbol) {
        Bitmap result = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        face = new Canvas(result);
        lx = LIGHT[st.light][0];
        ly = LIGHT[st.light][1];
        d = 3 + st.depth * .17f;
        sh = st.shadow / 100f;
        gl = st.gloss / 100f;
        if (st.plate) {
            tmp.eraseColor(0);
            if (st.bg.length < 2) {
                Paint p = new Paint();
                p.setShader(fall(tone(st.bg[0], .07f, 1), tone(st.bg[0], -.1f, 1), N * .7f));
                t.drawPaint(p);
            } else skin(t, st.bg, N, .07f, -.1f, false);
            face.drawBitmap(tmp, 0, 0, null);
        }
        Bitmap body = mask(rr(0, 0, 100, 100, st.round / 2f), null);
        raised(body, st.b, 1.5f, new float[]{.09f, -.14f}, false, SIDE);

        Part[] list = ready >= 0 ? icon(ready) : seated();
        boolean isSeat = list.length > 2 && list[2].role == 'f';
        for (int i = 0; i < list.length; i++) {
            Part p = list[i];
            boolean moves = isSeat ? i > 2 : !p.clipBody && !p.still;
            Bitmap m = mask(p.draw, moves ? st : null);
            if (p.clipBody || p.type == 'f') cut(m, body);
            int[] color;
            if (p.role == 'f') {
                if (st.see) color = st.bg;
                else {
                    color = st.b.clone();
                    color[0] = tone(color[0], -.12f, 1);
                    if (color.length > 1) color[1] = tone(color[1], -.12f, 1);
                }
            } else color = p.role == 'b' ? st.b : p.role == 's' ? st.s : p.role == 'a' ? st.a : st.m;
            float span = isSeat && i > 2 ? 170 * st.size / 100f : p.role == 'f' ? 230 : SIDE;
            if (p.type == 'f') {
                float[] g = p.g == null ? new float[]{0, 0} : p.g;
                if (p.edge) cast(face, m, 0, 0, 2, black(.9f));
                if (p.blur > 0) cast(face, m, 0, 0, p.blur * 2, tone(color[0], g[0], p.al));
                else fill(m, color, span, g[0], g[1], p.al);
            } else {
                boolean sink = p.type == 'd';
                if (p.flip && !p.fix && st.mode < 0) sink = !sink;
                if (sink) sunk(m, color, p.thin, p.g, span);
                else raised(m, color, p.low ? .45f : p.h, p.g, p.across, span);
            }
            m.recycle();
        }
        if (ready < 0 && symbol != null) {
            Bitmap m = mask(symbol, st);
            cut(m, body);
            if (st.mode > 0) raised(m, st.s, 1, null, false, 170);
            else sunk(m, st.s, false, null, 170);
            m.recycle();
        }
        body.recycle();
        return result;
    }
}
