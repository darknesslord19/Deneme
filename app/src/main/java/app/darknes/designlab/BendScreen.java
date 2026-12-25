package app.darknes.designlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** "Zarf" and "Ağ": drag the control points and the lettering follows. */
final class BendScreen {
    static void open(MainActivity a, Layer l, int cols, int rows, String title) {
        Screen s = new Screen(a, cols == 4 && rows == 2 ? "envelope" : "mesh", title);
        String start = l.mesh.startsWith(cols + " " + rows + " ") ? l.mesh : Fx2.identity(cols, rows);
        float[][] p = {Fx2.points(start)};
        Layer flat = l.copy();
        flat.mesh = "";
        Path base = Render.textPath(flat);
        RectF box = new RectF();
        base.computeBounds(box, true);
        View view = new View(a) {
            private float k, ox, oy;
            private int held = -1;
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override protected void onDraw(Canvas c) {
                k = Math.min(getWidth() * .72f / Math.max(1, box.width()), getHeight() * .55f / Math.max(1, box.height()));
                ox = getWidth() / 2f - box.centerX() * k;
                oy = getHeight() / 2f - box.centerY() * k;
                Path shown = Fx2.mesh(base, Fx2.pack(cols, rows, p[0]));
                Matrix m = new Matrix();
                m.setScale(k, k);
                m.postTranslate(ox, oy);
                Path on = new Path();
                shown.transform(m, on);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(null);
                paint.setColor((l.fill[0] >>> 24) == 0 || Color.luminance(l.fill[0]) > .85f ? 0xFF334155 : l.fill[0]);
                c.drawPath(on, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s.dp(1));
                paint.setColor(0x883B82F6);
                for (int j = 0; j < rows; j++)
                    for (int i = 0; i < cols; i++) {
                        if (i + 1 < cols) c.drawLine(x(j * cols + i), y(j * cols + i), x(j * cols + i + 1), y(j * cols + i + 1), paint);
                        if (j + 1 < rows) c.drawLine(x(j * cols + i), y(j * cols + i), x((j + 1) * cols + i), y((j + 1) * cols + i), paint);
                    }
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < cols * rows; i++) {
                    paint.setColor(0xFF3B82F6);
                    c.drawCircle(x(i), y(i), s.dp(8), paint);
                    paint.setColor(Color.WHITE);
                    c.drawCircle(x(i), y(i), s.dp(5), paint);
                }
            }

            private float x(int i) { return ox + (box.left + p[0][i * 2] * box.width()) * k; }
            private float y(int i) { return oy + (box.top + p[0][i * 2 + 1] * box.height()) * k; }

            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    held = -1;
                    float best = s.dp(32);
                    for (int i = 0; i < cols * rows; i++) {
                        float far = (float) Math.hypot(e.getX() - x(i), e.getY() - y(i));
                        if (far < best) { best = far; held = i; }
                    }
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && held >= 0) {
                    p[0][held * 2] = ((e.getX() - ox) / k - box.left) / Math.max(1, box.width());
                    p[0][held * 2 + 1] = ((e.getY() - oy) / k - box.top) / Math.max(1, box.height());
                    invalidate();
                }
                return true;
            }
        };
        s.work.addView(view);
        s.controls.addView(s.text("Mavi noktaları sürükle; yazı noktaları takip eder.", 13));
        s.chips(new String[]{"Sıfırla"}, i -> { p[0] = Fx2.points(Fx2.identity(cols, rows)); view.invalidate(); });
        s.done = () -> {
            String made = Fx2.pack(cols, rows, p[0]);
            a.bend(l, made.equals(Fx2.identity(cols, rows)) ? "" : made);
        };
        s.show();
    }
}
