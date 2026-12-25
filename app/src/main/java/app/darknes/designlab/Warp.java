package app.darknes.designlab;

import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import java.util.ArrayList;

/** Bends lettering: the outline is sampled finely and every point is moved. */
final class Warp {
    static final String[] NAMES = {"Düz", "Yuvarlak", "Dalga", "Şişkin", "Yükselen", "Perspektif", "Bayrak", "Kemer", "Zikzak"};

    static Path apply(Path path, int kind, int bend) {
        if (kind <= 0 || bend == 0) return path;
        RectF r = new RectF();
        path.computeBounds(r, true);
        float half = Math.max(1, r.width() / 2), height = Math.max(1, r.height()), mid = r.centerX(), cy = r.centerY();
        float b = bend / 100f;
        Path out = new Path();
        out.setFillType(path.getFillType());
        PathMeasure m = new PathMeasure(path, false);
        float[] at = new float[2];
        do {
            float length = m.getLength();
            if (length <= 0) continue;
            int n = Math.max(8, Math.min(1500, (int) (length / 1.5f)));
            for (int i = 0; i < n; i++) {
                m.getPosTan(length * i / n, at, null);
                float x = at[0] - mid, y = at[1] - cy, u = x / half;
                switch (kind) {
                    case 1: {                       // round a circle; 100 closes it
                        double angle = b * Math.PI * 1.94;
                        double radius = half * 2 / angle, theta = x / radius, d = radius - y;
                        x = (float) (d * Math.sin(theta));
                        y = (float) (radius - d * Math.cos(theta));
                        break;
                    }
                    case 2: y += b * height * .45f * (float) Math.sin(u * Math.PI * 2); break;
                    case 3: y *= 1 + b * (1 - u * u); break;
                    case 4: y -= b * x * .5f; break;
                    case 5: y *= Math.max(.1f, 1 + b * u * .8f); break;
                    case 6: y += b * height * .5f * (float) Math.sin(u * Math.PI); break;
                    case 7: y -= b * height * 1.2f * (1 - u * u); break;
                    default: y += b * height * .3f * Math.abs(((u + 1) * 3 % 2) - 1) * 2;
                }
                if (i == 0) out.moveTo(x + mid, y + cy);
                else out.lineTo(x + mid, y + cy);
            }
            out.close();
        } while (m.nextContour());
        return out;
    }
}
