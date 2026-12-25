package app.darknes.designlab;

import android.graphics.*;

/** Little shapes for brushes and outlines, drawn in a -1..1 box. */
final class Figures {
    static final String[] NAMES = {"Kelebek", "Yaprak", "Yıldız", "Kalp", "Çiçek", "Kar tanesi", "Damla", "Işıltı"};
    private static final Path[] MADE = new Path[NAMES.length];

    static Path path(int i) {
        if (MADE[i] != null) return MADE[i];
        Path p = new Path();
        switch (i) {
            case 0:     // butterfly: two pairs of wings and a body
                for (int side = -1; side <= 1; side += 2) {
                    p.moveTo(side * .06f, -.15f);
                    p.cubicTo(side * .3f, -1, side * 1.15f, -1, side * .95f, -.35f);
                    p.cubicTo(side * .85f, .05f, side * .4f, .05f, side * .06f, .02f);
                    p.close();
                    p.moveTo(side * .06f, .08f);
                    p.cubicTo(side * .55f, .05f, side * .95f, .35f, side * .65f, .72f);
                    p.cubicTo(side * .4f, 1, side * .1f, .65f, side * .06f, .3f);
                    p.close();
                }
                p.addOval(-.07f, -.45f, .07f, .55f, Path.Direction.CW);
                break;
            case 1:
                p.moveTo(0, -1);
                p.cubicTo(.75f, -.55f, .75f, .35f, .02f, .72f);
                p.lineTo(.06f, 1);
                p.lineTo(-.06f, 1);
                p.lineTo(-.02f, .72f);
                p.cubicTo(-.75f, .35f, -.75f, -.55f, 0, -1);
                p.close();
                break;
            case 2: star(p, 5, .42f); break;
            case 3:
                p.moveTo(0, .9f);
                p.cubicTo(-1.5f, -.1f, -.7f, -1.2f, 0, -.45f);
                p.cubicTo(.7f, -1.2f, 1.5f, -.1f, 0, .9f);
                p.close();
                break;
            case 4:
                for (int k = 0; k < 5; k++) {
                    double t = Math.PI * 2 * k / 5 - Math.PI / 2;
                    p.addCircle((float) Math.cos(t) * .55f, (float) Math.sin(t) * .55f, .4f, Path.Direction.CW);
                }
                p.addCircle(0, 0, .22f, Path.Direction.CCW);
                break;
            case 5:
                for (int k = 0; k < 6; k++) {
                    Path arm = new Path();
                    arm.addRect(-.06f, -1, .06f, 0, Path.Direction.CW);
                    arm.moveTo(0, -.55f); arm.lineTo(.3f, -.82f); arm.lineTo(.36f, -.74f); arm.lineTo(0, -.42f);
                    arm.lineTo(-.36f, -.74f); arm.lineTo(-.3f, -.82f); arm.close();
                    Matrix m = new Matrix();
                    m.setRotate(k * 60);
                    p.addPath(arm, m);
                }
                break;
            case 6:
                p.moveTo(0, -1);
                p.cubicTo(.2f, -.55f, .72f, -.05f, .72f, .35f);
                p.cubicTo(.72f, 1.2f, -.72f, 1.2f, -.72f, .35f);
                p.cubicTo(-.72f, -.05f, -.2f, -.55f, 0, -1);
                p.close();
                break;
            default: star(p, 4, .2f);
        }
        return MADE[i] = p;
    }

    private static void star(Path p, int points, float inner) {
        for (int k = 0; k < points * 2; k++) {
            double t = Math.PI * k / points - Math.PI / 2;
            float r = k % 2 == 0 ? 1 : inner;
            if (k == 0) p.moveTo((float) Math.cos(t) * r, (float) Math.sin(t) * r);
            else p.lineTo((float) Math.cos(t) * r, (float) Math.sin(t) * r);
        }
        p.close();
    }

    static void stamp(Canvas c, int figure, float x, float y, float r, float degrees, Paint p) {
        c.save();
        c.translate(x, y);
        c.rotate(degrees);
        c.scale(r, r);
        c.drawPath(path(figure), p);
        c.restore();
    }
}
