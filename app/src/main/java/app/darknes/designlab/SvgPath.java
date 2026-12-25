package app.darknes.designlab;

import android.graphics.Path;

/** Reads the small path language of the generated art: absolute M L C Q Z. */
final class SvgPath {
    static Path parse(String d) {
        Path p = new Path();
        float[] v = new float[6];
        int i = 0, n = d.length();
        while (i < n) {
            char op = d.charAt(i++);
            int want = op == 'M' || op == 'L' ? 2 : op == 'Q' ? 4 : op == 'C' ? 6 : 0;
            for (int k = 0; k < want; k++) {
                while (i < n && d.charAt(i) == ' ') i++;
                int from = i;
                while (i < n && (Character.isDigit(d.charAt(i)) || d.charAt(i) == '.' || d.charAt(i) == '-')) i++;
                v[k] = Float.parseFloat(d.substring(from, i));
            }
            while (i < n && d.charAt(i) == ' ') i++;
            if (op == 'M') p.moveTo(v[0], v[1]);
            else if (op == 'L') p.lineTo(v[0], v[1]);
            else if (op == 'Q') p.quadTo(v[0], v[1], v[2], v[3]);
            else if (op == 'C') p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]);
            else p.close();
        }
        return p;
    }
}
