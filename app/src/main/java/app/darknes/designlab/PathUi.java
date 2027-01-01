package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

/** The controls of the path-effect screen: picture tiles, thick sliders, switches and gradient boxes. */
final class PathUi {

    /** A small drawing on a 32 x 32 field, in the theme's ink. */
    static View icon(Context c, String name) {
        return new View(c) {
            @Override protected void onDraw(Canvas canvas) {
                float k = Math.min(getWidth(), getHeight()) / 32f;
                canvas.translate((getWidth() - 32 * k) / 2, (getHeight() - 32 * k) / 2);
                canvas.scale(k, k);
                picture(canvas, name);
            }
        };
    }

    private static Paint fill(boolean dim) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Ui.INK);
        if (dim) p.setAlpha(110);
        return p;
    }

    private static Paint line() {
        Paint p = fill(false);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        return p;
    }

    private static void star(Canvas c, float x, float y, int n, float outer, float inner, Paint p) {
        Path s = new Path();
        for (int i = 0; i < n * 2; i++) {
            double a = i * Math.PI / n - Math.PI / 2;
            float r = i % 2 == 0 ? outer : inner;
            float px = x + r * (float) Math.cos(a), py = y + r * (float) Math.sin(a);
            if (i == 0) s.moveTo(px, py); else s.lineTo(px, py);
        }
        s.close();
        c.drawPath(s, p);
    }

    private static void ring(Canvas c, int n, float radius, float dot, boolean square) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            float x = 16 + radius * (float) Math.cos(a), y = 16 + radius * (float) Math.sin(a);
            Paint p = fill(i % 2 == 1);
            if (square) c.drawRect(x - dot, y - dot, x + dot, y + dot, p); else c.drawCircle(x, y, dot, p);
        }
    }

    private static void half(Canvas c, float start, Paint p) { c.drawArc(5, 5, 27, 27, start, 180, true, p); }

    static void picture(Canvas c, String name) {
        Paint on = fill(false), off = fill(true), pen = line();
        switch (name) {
            case "rough": star(c, 16, 16, 11, 13, 9.5f, on); break;
            case "twist": {
                Path t = new Path();
                t.moveTo(7, 8); t.quadTo(15, 13, 25, 7); t.quadTo(20, 16, 26, 25); t.quadTo(16, 20, 7, 26); t.quadTo(12, 16, 7, 8);
                c.drawPath(t, on);
                break;
            }
            case "radial": ring(c, 8, 10, 3, false); break;
            case "offset": c.drawCircle(16, 16, 12, pen); c.drawCircle(16, 16, 7, on); break;
            case "grid":
                for (int i = 0; i < 3; i++)
                    for (int j = 0; j < 3; j++) c.drawRect(5 + i * 8, 5 + j * 8, 11 + i * 8, 11 + j * 8, on);
                break;
            case "dots": c.drawCircle(16, 16, 7, off); ring(c, 8, 12, 1.7f, false); break;
            case "mirror": half(c, 90, on); half(c, 270, off); pen.setPathEffect(new DashPathEffect(new float[]{3, 3}, 0)); c.drawLine(16, 3, 16, 29, pen); break;
            case "block": c.drawRect(12, 12, 27, 27, off); c.drawRect(6, 6, 20, 20, on); break;
            case "fill":
                c.drawCircle(16, 16, 13, off);
                c.drawCircle(12, 12, 3, on); c.drawCircle(21, 12, 2, on); c.drawCircle(19, 21, 3.6f, on); c.drawCircle(10, 20, 2, on);
                break;
            case "hatch": c.drawCircle(16, 16, 13, off); c.drawLine(8, 11, 24, 11, pen); c.drawLine(5, 16, 27, 16, pen); c.drawLine(8, 21, 24, 21, pen); break;
            case "puff":
                c.drawCircle(16, 16, 3, on);
                for (int x = -1; x <= 1; x += 2)
                    for (int y = -1; y <= 1; y += 2) {
                        c.drawLine(16 + x * 11, 16 + y * 11, 16 + x * 5, 16 + y * 5, pen);
                        c.drawLine(16 + x * 5, 16 + y * 5, 16 + x * 9, 16 + y * 5, pen);
                        c.drawLine(16 + x * 5, 16 + y * 5, 16 + x * 5, 16 + y * 9, pen);
                    }
                break;
            case "k0": ring(c, 8, 10, 2.5f, false); break;
            case "k1": ring(c, 8, 10, 2.4f, true); break;
            case "k2": star(c, 10, 11, 3, 7, 3.5f, on); star(c, 22, 22, 3, 7, 3.5f, on); star(c, 23, 9, 3, 5, 2.5f, off); star(c, 9, 23, 3, 5, 2.5f, off); break;
            case "k3": star(c, 16, 16, 5, 13, 6, on); break;
            case "k4": {
                for (int i = 0; i < 4; i++) {
                    Path h = Render.path("heart", 10, 10, 0);
                    h.offset(i % 2 == 0 ? 10 : 22, i < 2 ? 10 : 22);
                    c.drawPath(h, i == 0 || i == 3 ? on : off);
                }
                break;
            }
            case "k5":
                for (int x = 8; x <= 24; x += 8)
                    for (int y = -1; y <= 1; y += 2) {
                        c.save(); c.translate(x, 16 + y * 6); c.rotate(y * 40); c.drawOval(-2, -6, 2, 6, on); c.restore();
                    }
                break;
            case "k6": star(c, 16, 16, 5, 14, 7, off); star(c, 16, 16, 5, 7, 3, on); break;
            case "w0": { Path s = new Path(); s.moveTo(5, 20); s.cubicTo(11, 6, 15, 12, 17, 17); s.cubicTo(20, 24, 24, 20, 27, 11); pen.setStrokeWidth(4); c.drawPath(s, pen); break; }
            case "w1": c.drawLine(8, 4, 8, 28, pen); c.drawCircle(19, 8, 2, on); c.drawCircle(19, 15, 3.4f, on); c.drawCircle(19, 24, 5, on); break;
            case "w2": c.drawLine(8, 4, 8, 28, pen); c.drawCircle(19, 8, 5, on); c.drawCircle(19, 17, 3.4f, on); c.drawCircle(19, 25, 2, on); break;
            case "w3": c.drawLine(4, 26, 28, 26, pen); c.drawCircle(7, 14, 2, on); c.drawCircle(14, 14, 3.2f, on); c.drawCircle(23, 14, 5, on); break;
            case "w4": c.drawLine(4, 26, 28, 26, pen); c.drawCircle(9, 14, 5, on); c.drawCircle(18, 14, 3.2f, on); c.drawCircle(25, 14, 2, on); break;
            case "w5": c.drawLine(4, 26, 28, 26, pen); c.drawCircle(7, 14, 4, on); c.drawCircle(16, 14, 2, on); c.drawCircle(25, 14, 4, on); break;
            case "d0": half(c, 90, on); half(c, 270, off); break;
            case "d1": half(c, 90, off); half(c, 270, on); break;
            case "d2": half(c, 180, on); half(c, 0, off); break;
            case "d3": half(c, 180, off); half(c, 0, on); break;
            case "d4": for (int i = 0; i < 4; i++) c.drawArc(i == 1 || i == 2 ? 4 : 6, i >= 2 ? 4 : 6, i == 1 || i == 2 ? 26 : 28, i >= 2 ? 26 : 28, i * 90, 90, true, i == 2 ? on : off); break;
            case "m0": c.drawCircle(16, 16, 12, pen); c.drawCircle(16, 16, 7, on); break;
            case "m1": {
                c.saveLayer(0, 0, 32, 32, null);
                c.drawRect(7, 7, 25, 25, on);
                Paint bite = fill(false);
                bite.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                for (int i = 7; i <= 25; i += 6) { c.drawCircle(i, 7, 2, bite); c.drawCircle(i, 25, 2, bite); c.drawCircle(7, i, 2, bite); c.drawCircle(25, i, 2, bite); }
                c.restore();
                break;
            }
            case "m2": c.drawCircle(12, 16, 8, on); c.drawCircle(21, 16, 8, on); break;
            case "dash": pen.setPathEffect(new DashPathEffect(new float[]{6, 4}, 0)); c.drawCircle(16, 16, 11, pen); c.drawCircle(16, 16, 6, off); break;
            case "c0": case "c1": case "c2": {
                c.drawRect(7, 7, 25, 25, pen);
                float[][] at = name.equals("c0") ? new float[][]{{7, 7}, {25, 7}, {7, 25}, {25, 25}}
                        : name.equals("c1") ? new float[][]{{16, 7}, {25, 16}, {16, 25}, {7, 16}}
                        : new float[][]{{11, 7}, {21, 7}, {25, 18}, {18, 25}, {7, 16}, {8, 24}};
                for (float[] q : at) c.drawCircle(q[0], q[1], 3, on);
                break;
            }
            case "smooth": { Path s = new Path(); s.moveTo(4, 22); s.cubicTo(9, 6, 13, 8, 16, 16); s.cubicTo(19, 24, 24, 26, 28, 10); c.drawPath(s, pen); break; }
            case "mix": ring(c, 6, 9, 2, false); c.drawCircle(16, 16, 2, on); break;
            case "keep": c.drawRoundRect(6, 6, 26, 26, 3, 3, pen); c.drawCircle(12, 12, 2, on); c.drawCircle(20, 20, 3, on); break;
            case "turn": c.drawArc(7, 7, 25, 25, 200, 130, false, pen); c.drawArc(7, 7, 25, 25, 20, 130, false, pen); c.drawLine(23, 4, 23, 11, pen); c.drawLine(9, 28, 9, 21, pen); break;
            case "spin": ring(c, 8, 9, 1.8f, false); c.drawLine(16, 5, 16, 27, pen); c.drawLine(5, 16, 27, 16, pen); break;
            case "round": c.drawRoundRect(7, 7, 25, 25, 6, 6, on); break;
            case "size": c.drawRoundRect(5, 11, 21, 27, 4, 4, off); c.drawRoundRect(15, 5, 27, 17, 3, 3, on); break;
            case "more": c.drawCircle(14, 14, 9, pen); c.drawLine(14, 10, 14, 18, pen); c.drawLine(10, 14, 18, 14, pen); c.drawLine(22, 22, 27, 27, pen); break;
            case "angle": c.drawLine(6, 25, 26, 25, pen); c.drawLine(6, 25, 22, 8, pen); c.drawArc(0, 19, 12, 31, -46, 46, false, pen); break;
            case "copies": c.drawCircle(6, 16, 3, off); c.drawCircle(13, 16, 4, off); c.drawCircle(23, 16, 6, on); break;
            case "radius": c.drawRoundRect(5, 5, 27, 27, 9, 9, off); c.drawCircle(12, 12, 3, on); break;
            case "rows": c.drawRect(5, 5, 27, 11, on); c.drawRect(5, 13, 27, 19, off); c.drawRect(5, 21, 27, 27, on); break;
            case "cols": c.drawRect(5, 5, 11, 27, on); c.drawRect(13, 5, 19, 27, off); c.drawRect(21, 5, 27, 27, on); break;
            case "gap": c.drawRect(3, 6, 8, 26, off); c.drawRect(24, 6, 29, 26, off); c.drawLine(11, 16, 21, 16, pen); break;
            case "ruler": c.drawRoundRect(4, 10, 28, 22, 3, 3, off); c.drawLine(10, 11, 10, 16, pen); c.drawLine(16, 11, 16, 16, pen); c.drawLine(22, 11, 22, 16, pen); break;
            case "count": c.drawLine(10, 5, 8, 27, pen); c.drawLine(23, 5, 21, 27, pen); c.drawLine(5, 12, 27, 12, pen); c.drawLine(4, 21, 26, 21, pen); break;
            default: c.drawCircle(16, 16, 8, on);
        }
    }

    /** A row of square picture buttons with their names below; scrolls sideways. */
    static HorizontalScrollView tiles(Context c, String[] names, String[] icons, int selected, IntConsumer pick) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(c);
        row.setGravity(android.view.Gravity.TOP);
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            LinearLayout cell = Ui.column(c);
            cell.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            FrameLayout box = new FrameLayout(c);
            box.setBackground(i == selected ? Ui.round(c, Ui.LIGHT, 16) : Ui.border(c, Ui.BAR, 16));
            box.addView(icon(c, icons[i]), new FrameLayout.LayoutParams(Ui.dp(c, 30), Ui.dp(c, 30), android.view.Gravity.CENTER));
            cell.addView(box, Ui.dp(c, 66), Ui.dp(c, 50));
            TextView t = Ui.text(c, names[i], 11);
            t.setGravity(android.view.Gravity.CENTER);
            if (i == selected) t.setTypeface(null, Typeface.BOLD);
            cell.addView(t, Ui.dp(c, 72), -2);
            cell.setOnClickListener(v -> pick.accept(k));
            row.addView(cell, Ui.dp(c, 74), -2);
        }
        hs.addView(row);
        hs.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        return hs;
    }

    /** A button that stays lit while it is on. */
    static View button(Context c, String name, String mark, boolean lit, Runnable run) {
        LinearLayout b = Ui.row(c);
        b.setPadding(Ui.dp(c, 14), Ui.dp(c, 9), Ui.dp(c, 16), Ui.dp(c, 9));
        b.setBackground(lit ? Ui.round(c, Ui.LIGHT, 14) : Ui.border(c, Ui.BG, 14));
        b.addView(icon(c, mark), Ui.dp(c, 20), Ui.dp(c, 20));
        TextView t = Ui.text(c, name, 13);
        t.setPadding(Ui.dp(c, 8), 0, 0, 0);
        b.addView(t);
        b.setOnClickListener(v -> run.run());
        return b;
    }

    /** Label with its picture and value, over a thick track with a bar to hold. */
    static View slider(Context c, String label, String mark, int min, int max, int value, String unit, IntConsumer set) {
        LinearLayout box = Ui.column(c);
        LinearLayout head = Ui.row(c);
        head.addView(icon(c, mark), Ui.dp(c, 20), Ui.dp(c, 20));
        TextView name = Ui.text(c, label, 13);
        name.setPadding(Ui.dp(c, 8), 0, 0, 0);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chip = Ui.text(c, value + unit, 12);
        chip.setBackground(Ui.round(c, Ui.CHIP, 12));
        chip.setPadding(Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 2));
        head.addView(chip);
        box.addView(head);
        int[] v = {Math.max(min, Math.min(max, value))};
        View track = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float w = getWidth(), mid = getHeight() / 2f, half = Ui.dp(c, 8), pad = Ui.dp(c, 4), space = Ui.dp(c, 7);
                float x = pad + (w - 2 * pad) * (v[0] - min) / Math.max(1, max - min);
                p.setColor(Ui.GREEN);
                if (x - space > 0) canvas.drawRoundRect(0, mid - half, x - space, mid + half, half / 2, half / 2, p);
                p.setColor(Ui.LINE);
                if (x + space < w) {
                    canvas.drawRoundRect(x + space, mid - half, w, mid + half, half / 2, half / 2, p);
                    p.setColor(Ui.GREEN);
                    canvas.drawCircle(w - half, mid, Ui.dp(c, 2), p);
                }
                p.setColor(Ui.GREEN);
                canvas.drawRoundRect(x - Ui.dp(c, 2), mid - Ui.dp(c, 16), x + Ui.dp(c, 2), mid + Ui.dp(c, 16), Ui.dp(c, 2), Ui.dp(c, 2), p);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                float pad = Ui.dp(c, 4);
                int n = min + Math.round((max - min) * Math.max(0, Math.min(1, (e.getX() - pad) / (getWidth() - 2 * pad))));
                if (n != v[0] && e.getActionMasked() != MotionEvent.ACTION_CANCEL) {
                    v[0] = n;
                    chip.setText(n + unit);
                    set.accept(n);
                    invalidate();
                }
                return true;
            }
        };
        box.addView(track, -1, Ui.dp(c, 36));
        box.setPadding(0, Ui.dp(c, 6), 0, 0);
        return box;
    }
}
