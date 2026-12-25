package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Two-tone line icons drawn on a 24 x 24 grid. */
final class Icon extends View {
    private final String name;
    int tint = 0xFF33402F;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Icon(Context c, String name) { super(c); this.name = name; }

    @Override protected void onDraw(Canvas c) {
        float k = Math.min(getWidth(), getHeight()) / 24f;
        c.translate((getWidth() - 24 * k) / 2, (getHeight() - 24 * k) / 2);
        c.scale(k, k);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        int soft = (tint & 0x00FFFFFF) | 0x77000000;
        switch (name) {
            case "add": box(c, soft); stroke(tint); c.drawLine(12, 8, 12, 16, p); c.drawLine(8, 12, 16, 12, p); break;
            case "save": fill(soft); c.drawRoundRect(4, 9, 20, 21, 4, 4, p); stroke(tint);
                c.drawLine(12, 3, 12, 14, p); c.drawLine(8, 10, 12, 14, p); c.drawLine(16, 10, 12, 14, p); break;
            case "menu": box(c, soft); stroke(tint); for (int y = 8; y <= 16; y += 4) c.drawLine(8, y, 16, y, p); break;
            case "undo": case "redo":
                if (name.equals("redo")) { c.scale(-1, 1); c.translate(-24, 0); }
                box(c, soft); stroke(tint); c.drawArc(9, 3, 21, 15, 190, 150, false, p); break;
            case "zoom": fill(soft); c.drawCircle(11, 11, 8, p); stroke(tint);
                c.drawLine(11, 8, 11, 14, p); c.drawLine(8, 11, 14, 11, p); c.drawPoint(19, 19, p); break;
            case "grid": box(c, soft); stroke(tint); c.drawLine(9, 4, 9, 20, p); c.drawLine(15, 4, 15, 20, p);
                c.drawLine(4, 9, 20, 9, p); c.drawLine(4, 15, 20, 15, p); break;
            case "canvases": fill(soft); c.drawRoundRect(8, 3, 21, 16, 3, 3, p); stroke(tint);
                c.drawRoundRect(3, 8, 16, 21, 3, 3, p); break;
            case "layers": poly(c, tint, 12, 3, 22, 8, 12, 13, 2, 8); stroke(soft | 0xBB000000);
                c.drawLine(3, 13, 12, 18, p); c.drawLine(21, 13, 12, 18, p); break;
            case "shapes": poly(c, tint, 10, 3, 17, 15, 3, 15); fill(soft); c.drawCircle(16, 16, 6, p); break;
            case "image": box(c, soft); poly(c, tint, 5, 19, 10, 12, 13, 16, 15, 14, 19, 19); fill(tint); c.drawCircle(15, 8, 2, p); break;
            case "palette": fill(tint); c.drawRoundRect(3, 3, 10, 21, 2, 2, p);
                poly(c, soft, 11, 8, 16, 4, 20, 9, 11, 18); c.drawRect(11, 15, 21, 21, p); break;
            case "text": box(c, soft); stroke(tint); c.drawLine(8, 8, 16, 8, p); c.drawLine(12, 8, 12, 17, p); break;
            case "star": poly(c, tint, 12, 2, 15, 8, 22, 9, 17, 14, 19, 21, 12, 17, 5, 21, 7, 14, 2, 9, 9, 8); break;
            case "trash": stroke(tint); c.drawLine(4, 7, 20, 7, p); c.drawLine(9, 4, 15, 4, p);
                fill(soft); c.drawRoundRect(6, 8, 18, 21, 3, 3, p); break;
            case "copy": fill(soft); c.drawRoundRect(3, 3, 16, 16, 3, 3, p); fill(tint); c.drawRoundRect(8, 8, 21, 21, 3, 3, p); break;
            case "edit": poly(c, tint, 5, 15, 15, 5, 19, 9, 9, 19, 4, 20); break;
            case "shadow": fill(soft); c.drawCircle(14, 14, 8, p); fill(tint); c.drawCircle(10, 10, 7, p); break;
            default: box(c, soft);
        }
    }

    private void fill(int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); }
    private void stroke(int color) { p.setStyle(Paint.Style.STROKE); p.setColor(color); }
    private void box(Canvas c, int color) { fill(color); c.drawRoundRect(3, 3, 21, 21, 5, 5, p); }
    private void poly(Canvas c, int color, float... v) {
        Path path = new Path();
        path.moveTo(v[0], v[1]);
        for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
        path.close();
        fill(color);
        c.drawPath(path, p);
    }
}
