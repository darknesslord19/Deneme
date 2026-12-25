package app.darknes.designlab;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Draws the app's QR shapes with java.awt, for checking them outside the phone. */
public class QrTool {
    public static final String[] DOTS = QrShapes.DOTS, FRAMES = QrShapes.FRAMES, BALLS = QrShapes.BALLS;

    public static BufferedImage draw(boolean[][] m, int dots, int frame, int ball, int u) {
        int n = m.length, size = (n + 4) * u;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, size, size);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(2 * u, 2 * u);
        Path2D.Float path = new Path2D.Float(Path2D.WIND_NON_ZERO);
        QrShapes.Pen pen = xy -> {
            path.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
            path.closePath();
        };
        QrShapes.body(pen, m, dots, u, 0);
        QrShapes.eyes(pen, n, frame, ball, u);
        g.setColor(Color.BLACK);
        g.fill(path);
        return img;
    }
}
