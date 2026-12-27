package app.darknes.designlab;

import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import java.util.ArrayList;

/** Bends lettering: the outline is sampled finely and every point is moved. */
final class Warp {
    static final String[] NAMES = {"Düz", "Yuvarlak", "Dalga", "Şişkin", "Yükselen", "Perspektif", "Bayrak", "Kemer", "Zikzak",
            "S eğrisi", "Tepe", "Alt yay", "Üst yay", "Köprü", "Gülümseme", "Daire içine", "Kalp", "Papyon", "Büyüt", "Küçült", "Sarmal", "Elips"};

    static Path apply(Path path, int kind, int bend) { return apply(path, kind, bend, null); }

    static Path apply(Path path, int kind, int bend, RectF over) {
        if (kind <= 0 || bend == 0) return path;
        RectF r = new RectF();
        if (over != null) r.set(over);
        else path.computeBounds(r, true);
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
                    case 8: y += b * height * .3f * Math.abs(((u + 1) * 3 % 2) - 1) * 2; break;
                    case 9: y += b * height * .4f * (float) Math.sin(u * Math.PI); x += b * height * .15f * (float) Math.sin(y / height * Math.PI); break;
                    case 10: y -= b * height * .9f * (1 - Math.abs(u)); break;
                    case 11: if (y > 0) y += b * height * .9f * (1 - u * u); break;            // lower edge only
                    case 12: if (y < 0) y -= b * height * .9f * (1 - u * u); break;            // upper edge only
                    case 13: if (y > 0) y -= b * height * .55f * (1 - u * u); break;
                    case 14: y += b * height * .9f * (.5f - u * u); break;
                    case 15: y *= 1 + b * (float) (Math.sqrt(Math.max(0, 1.3f - u * u)) * 1.4 - 1); break;
                    case 16: {
                        float top = (float) (Math.abs(Math.sin(u * Math.PI)) * .45 - (1 - Math.abs(u)) * .1);
                        float low = (1 - Math.abs(u)) * 1.1f - .35f;
                        y += b * height * (y < 0 ? -top : low) * (Math.abs(y) / height * 2);
                        break;
                    }
                    case 17: y *= 1 + b * (Math.abs(u) * 1.2f - .6f); break;
                    case 18: { float k = 1 + b * (1 - Math.min(1, u * u)) * .8f; x *= 1 + b * .1f; y *= k; break; }
                    case 19: { float k = 1 - b * (1 - Math.min(1, u * u)) * .6f; y *= k; break; }
                    case 20: {                      // a spiral winding inwards
                        double t = (u + 1) / 2, angle = t * Math.PI * (2 + 2 * Math.abs(b)) - Math.PI;
                        double radius = half * (.75 - .5 * t) - y * (1 - .4 * t);
                        x = (float) (radius * Math.cos(angle));
                        y = (float) (radius * Math.sin(angle));
                        break;
                    }
                    case 21: {
                        double angle = u * Math.PI * Math.abs(b) - Math.PI / 2;
                        double rx = half * .75 - y, ry = half * .45 - y;
                        x = (float) (rx * Math.cos(angle));
                        y = (float) (ry * Math.sin(angle));
                        break;
                    }
                    default: break;
                }
                if (i == 0) out.moveTo(x + mid, y + cy);
                else out.lineTo(x + mid, y + cy);
            }
            out.close();
        } while (m.nextContour());
        return out;
    }
}
