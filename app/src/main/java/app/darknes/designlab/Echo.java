package app.darknes.designlab;

import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/**
 * "Blend": the lettering or shape repeated towards a second point, giving it depth. It is kept on the layer as one
 * short line of numbers, so it stays editable and the words can still be changed.
 */
final class Echo {
    private Echo() {}

    static final class Set {
        int style = 2, steps = 8, c0 = 0xFF101416, c1 = 0xFF4DFFE0, top, power = 100, space = 30, view = 1, size = 100, turn, dx = -12, dy = 40;

        static Set of(String s) {
            Set v = new Set();
            String[] p = s.split(",");
            if (p.length != 12) return v;
            int[] n = new int[12];
            try {
                for (int i = 0; i < 12; i++) n[i] = (int) Long.parseLong(p[i]);
            } catch (NumberFormatException e) {
                return v;
            }
            v.style = n[0]; v.steps = n[1]; v.c0 = n[2]; v.c1 = n[3]; v.top = n[4]; v.power = n[5];
            v.space = n[6]; v.view = Math.max(0, Math.min(4, n[7])); v.size = n[8]; v.turn = n[9]; v.dx = n[10]; v.dy = n[11];
            return v;
        }

        String save() {
            return String.format(Locale.ROOT, "%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d", style, steps, c0, c1, top, power, space, view, size, turn, dx, dy);
        }

        float endX(Layer l) { return dx / 100f * l.w; }
        float endY(Layer l) { return dy / 100f * l.h * 3; }
    }

    private static final String[] TABS = {"Stil", "Adım", "Renkler", "Güç", "Aralık", "Görünüm", "Boyut", "Döndürme", "Konum"};
    private static final String[] STYLES = {"İz", "Sıkıştır", "Kağıt yığını", "3D blok", "Spiral"};
    private static final String[] VIEWS = {"Düz", "Yatık sağ", "Yatık aşağı", "Sol duvar", "Sağ duvar"};
    private static final float[][] LOOK = {{1, 0, 0, 1}, {.9f, -.44f, .55f, .62f}, {.9f, .44f, -.55f, .62f}, {.86f, .42f, 0, 1}, {.86f, -.42f, 0, 1}};

    private static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) * (1 - t) + Color.red(b) * t),
                Math.round(Color.green(a) * (1 - t) + Color.green(b) * t),
                Math.round(Color.blue(a) * (1 - t) + Color.blue(b) * t));
    }

    static void draw(Canvas c, Layer l, float scale) {
        Set v = Set.of(l.echo);
        Layer front = l.copy();
        front.echo = "";
        front.cx = 0;
        front.cy = 0;
        front.fill = new int[]{v.c1};
        Path path = Render.outlineOf(front);
        Matrix look = new Matrix();
        float[] m = LOOK[v.view];
        look.setValues(new float[]{m[0], m[2], 0, m[1], m[3], 0, 0, 0, 1});
        int n = v.style == 3 ? Math.max(v.steps * 6, 60) : Math.max(1, v.steps);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int k = 0; k <= n; k++) {
            int i = v.top == 1 ? k : n - k;                      // farthest first, unless the first is to stay on top
            float t = i / (float) n, bunch = v.space / 100f;
            t = bunch >= 0 ? t * (1 - bunch) + t * t * bunch : t * (1 + bunch) - (1 - (1 - t) * (1 - t)) * bunch;
            float size = 1 + (v.size / 100f - 1) * t, turn = v.turn * t + (v.style == 4 ? 200 * t : 0);
            c.save();
            c.translate(l.cx + v.endX(l) * t, l.cy + v.endY(l) * t);
            c.concat(look);
            c.rotate(turn);
            c.scale(size * (v.style == 1 ? 1 - .8f * t : 1), size * (v.style == 4 ? 1 - .6f * t : 1));
            if (i == 0) Render.layer(c, front, scale);
            else {
                c.rotate(l.angle);
                p.setColor(mix(v.c1, v.c0, v.style == 3 ? .25f + t * .75f : t));
                float a = v.power / 100f * (v.style == 0 ? 1 - t * .8f : 1);
                p.setAlpha(Math.round(a * l.opacity * 2.55f));
                if (v.style == 2) p.setShadowLayer(8 * scale, 0, 4 * scale, Math.round(a * 128) << 24);
                else p.clearShadowLayer();
                c.drawPath(path, p);
            }
            c.restore();
        }
    }

    // ---------- the panel ----------

    static void panel(MainActivity a, Layer l) {
        LinearLayout body = a.open("Blend");
        if (l.echo.isEmpty()) {
            Set first = new Set();
            first.c1 = l.fill[0] | 0xFF000000;
            first.c0 = mix(first.c1, Color.BLACK, .85f);
            l.echo = first.save();
        }
        int[] tab = {0}, which = {1};
        Runnable[] fill = new Runnable[1];
        HorizontalScrollView bar = new HorizontalScrollView(a);
        bar.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(a);
        bar.addView(chips);
        LinearLayout content = Ui.column(a);
        body.addView(bar);
        body.addView(content);
        fill[0] = () -> {
            Set v = Set.of(l.echo);
            chips.removeAllViews();
            for (int i = 0; i < TABS.length; i++) {
                int at = i;
                chips.addView(chip(a, TABS[i], tab[0] == i, x -> { tab[0] = at; fill[0].run(); }), gap(a));
            }
            chips.addView(chip(a, "Kaldır", false, x -> {
                l.echo = "";
                a.editor.echoOf = null;
                a.redraw();
                a.closeStage();
            }), gap(a));
            content.removeAllViews();
            switch (tab[0]) {
                case 0:
                case 5: {
                    HorizontalScrollView hs = new HorizontalScrollView(a);
                    hs.setHorizontalScrollBarEnabled(false);
                    LinearLayout row = Ui.row(a);
                    hs.addView(row);
                    String[] names = tab[0] == 0 ? STYLES : VIEWS;
                    for (int i = 0; i < names.length; i++) {
                        int at = i;
                        row.addView(tile(a, names[i], tab[0] == 0, i, (tab[0] == 0 ? v.style : v.view) == i, x -> {
                            change(a, l, s -> { if (tab[0] == 0) s.style = at; else s.view = at; });
                            fill[0].run();
                        }), gap(a));
                    }
                    content.addView(hs);
                    break;
                }
                case 1: slider(a, l, content, "Adım", 1, 40, v.steps, (s, n) -> s.steps = n); break;
                case 2: {
                    LinearLayout row = Ui.row(a);
                    row.addView(chip(a, "● Başlangıç", which[0] == 0, x -> { which[0] = 0; fill[0].run(); }), gap(a));
                    row.addView(chip(a, "● Bitiş", which[0] == 1, x -> { which[0] = 1; fill[0].run(); }), gap(a));
                    row.addView(chip(a, "⇆ İlk üstte", v.top == 1, x -> { change(a, l, s -> s.top = 1 - s.top); fill[0].run(); }), gap(a));
                    ((TextView) row.getChildAt(0)).setTextColor(v.c0);
                    ((TextView) row.getChildAt(1)).setTextColor(v.c1);
                    content.addView(row);
                    content.addView(Ui.colors(a, new int[]{which[0] == 0 ? v.c0 : v.c1}, false,
                            colour -> change(a, l, s -> { if (which[0] == 0) s.c0 = colour[0]; else s.c1 = colour[0]; })));
                    break;
                }
                case 3: slider(a, l, content, "Güç %", 10, 100, v.power, (s, n) -> s.power = n); break;
                case 4: slider(a, l, content, "Aralık (− sonda sık, + başta sık)", -100, 100, v.space, (s, n) -> s.space = n); break;
                case 6: slider(a, l, content, "Sondaki boyut %", 20, 200, v.size, (s, n) -> s.size = n); break;
                case 7: slider(a, l, content, "Döndürme °", -180, 180, v.turn, (s, n) -> s.turn = n); break;
                default:
                    slider(a, l, content, "Yana %", -150, 150, v.dx, (s, n) -> s.dx = n);
                    slider(a, l, content, "Yukarı / aşağı %", -150, 150, v.dy, (s, n) -> s.dy = n);
            }
        };
        a.editor.echoOf = l;
        a.editor.echoMoved = () -> { if (tab[0] == 8) fill[0].run(); };
        fill[0].run();
        a.redraw();
    }

    private interface Edit { void on(Set s); }
    private interface Num { void set(Set s, int n); }

    private static void change(MainActivity a, Layer l, Edit e) {
        Set s = Set.of(l.echo);
        e.on(s);
        l.echo = s.save();
        a.editor.invalidate();
    }

    private static void slider(MainActivity a, Layer l, LinearLayout into, String label, int min, int max, int now, Num set) {
        into.addView(Ui.slider(a, label, min, max, now, n -> change(a, l, s -> set.set(s, n))));
    }

    private static LinearLayout.LayoutParams gap(MainActivity a) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(0, Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
        return p;
    }

    private static TextView chip(MainActivity a, String s, boolean on, View.OnClickListener click) {
        TextView t = Ui.text(a, s, 13);
        t.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
        t.setBackground(Ui.round(a, on ? Ui.LIGHT : Ui.CHIP, 14));
        t.setOnClickListener(click);
        return t;
    }

    /** A choice shown by what it does: two letters drawn with that style or view. */
    private static View tile(MainActivity a, String name, boolean style, int k, boolean on, View.OnClickListener click) {
        LinearLayout v = Ui.column(a);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        Layer l = new Layer();
        l.shape = "text";
        l.text = "Aa";
        l.fill = new int[]{Ui.INK};
        Render.fit(l, 44);
        l.cx = 60;
        l.cy = 40;
        Set s = new Set();
        s.c1 = Ui.INK;
        s.c0 = mix(Ui.CHIP, Ui.INK, .25f);
        s.steps = style && k == 2 ? 3 : 6;
        s.space = 0;
        s.view = style ? 0 : k;
        s.style = style ? k : 3;
        s.dx = style ? 30 : 12;
        s.dy = style ? 12 : 8;
        l.echo = s.save();
        Bitmap b = Bitmap.createBitmap(144, 100, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), l, 1);
        ImageView i = new ImageView(a);
        i.setImageBitmap(b);
        i.setBackground(Ui.round(a, on ? Ui.LIGHT : Ui.CHIP, 14));
        v.addView(i, Ui.dp(a, 72), Ui.dp(a, 50));
        TextView t = Ui.text(a, name, 11);
        t.setGravity(Gravity.CENTER);
        v.addView(t);
        v.setOnClickListener(click);
        return v;
    }
}
