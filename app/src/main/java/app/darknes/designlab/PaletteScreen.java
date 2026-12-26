package app.darknes.designlab;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import java.util.ArrayList;

final class PaletteScreen {

    static void open(MainActivity a, Bitmap source) {
        Screen s = new Screen(a, "palette", "Palette");
        s.work.addView(new BoardView(a, source));
        ArrayList<float[]> found = extract(source, 8);   // {r, g, b, share}
        StringBuilder codes = new StringBuilder();
        if (found.isEmpty()) {
            s.controls.addView(s.text("No colours here.", 14));
            s.show();
            return;
        }
        View bar = new View(a) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint();
                float x = 0;
                for (float[] f : found) {
                    p.setColor(color(f));
                    c.drawRect(x, 0, x + f[3] * getWidth() + 1, getHeight(), p);
                    x += f[3] * getWidth();
                }
            }
        };
        s.controls.addView(bar, -1, s.dp(36));
        LinearLayout row = null;
        for (int i = 0; i < found.size(); i++) {
            float[] f = found.get(i);
            String hex = String.format("#%06X", color(f) & 0xFFFFFF);
            codes.append(hex).append(' ');
            if (i % 4 == 0) { row = s.row(); s.controls.addView(row); }
            LinearLayout cell = s.column();
            cell.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            View dot = new View(a);
            dot.setBackground(s.round(color(f), 30));
            cell.addView(dot, s.dp(46), s.dp(46));
            cell.addView(s.text(hex, 11));
            cell.addView(s.text(Math.round(f[3] * 100) + "%", 11));
            cell.setOnClickListener(v -> copy(a, hex));
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        s.chips(new String[]{"Copy codes", "Add as a layer"}, i -> {
            if (i == 0) copy(a, codes.toString().trim());
            else {
                Bitmap strip = Bitmap.createBitmap(800, 140, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(strip);
                Paint p = new Paint();
                float w = 800f / found.size();
                for (int k = 0; k < found.size(); k++) {
                    p.setColor(color(found.get(k)));
                    c.drawRect(k * w, 0, (k + 1) * w, 140, p);
                }
                a.addImage(strip, 800);
                s.dialog.dismiss();
            }
        });
        float[] hsv = new float[3];
        Color.colorToHSV(color(found.get(0)), hsv);
        String[] names = {"Opposite", "Neighbours", "Split opposite", "Three", "Four"};
        float[][] turns = {{0, 180}, {-30, 0, 30}, {0, 150, 210}, {0, 120, 240}, {0, 90, 180, 270}};
        s.controls.addView(s.text("Goes with the main colour", 14));
        for (int i = 0; i < names.length; i++) {
            LinearLayout line = s.row();
            line.addView(s.text(names[i], 13), s.dp(110), -2);
            for (float t : turns[i]) {
                int c = Color.HSVToColor(new float[]{(hsv[0] + t + 360) % 360, hsv[1], hsv[2]});
                View dot = new View(a);
                dot.setBackground(s.round(c, 30));
                dot.setOnClickListener(v -> copy(a, String.format("#%06X", c & 0xFFFFFF)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s.dp(30), s.dp(30));
                lp.setMargins(s.dp(3), s.dp(4), s.dp(3), s.dp(4));
                line.addView(dot, lp);
            }
            s.controls.addView(line);
        }
        // More room for the colours than the other tools need.
        ((ScrollView) s.controls.getParent()).getLayoutParams().height = s.dp(420);
        s.show();
    }

    private static int color(float[] f) { return Color.rgb((int) f[0], (int) f[1], (int) f[2]); }

    private static void copy(Context c, String text) {
        ((ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText("colours", text));
        Toast.makeText(c, T.t("Kopyalandı: " + text), Toast.LENGTH_SHORT).show();
    }

    /** k-means over a small copy of the picture, largest share first. */
    private static ArrayList<float[]> extract(Bitmap b, int k) {
        Bitmap small = Bitmap.createScaledBitmap(b, 80, 80, true);
        ArrayList<int[]> px = new ArrayList<>();
        for (int y = 0; y < 80; y++)
            for (int x = 0; x < 80; x++) {
                int c = small.getPixel(x, y);
                if (Color.alpha(c) > 128) px.add(new int[]{Color.red(c), Color.green(c), Color.blue(c)});
            }
        ArrayList<float[]> out = new ArrayList<>();
        if (px.isEmpty()) return out;
        float[][] mean = new float[k][3];
        for (int i = 0; i < k; i++) {
            int[] p = px.get(i * (px.size() - 1) / Math.max(1, k - 1));
            for (int j = 0; j < 3; j++) mean[i][j] = p[j];
        }
        int[] count = new int[k];
        for (int round = 0; round < 8; round++) {
            float[][] sum = new float[k][3];
            count = new int[k];
            for (int[] p : px) {
                int best = 0;
                float bd = Float.MAX_VALUE;
                for (int i = 0; i < k; i++) {
                    float r = p[0] - mean[i][0], g = p[1] - mean[i][1], bl = p[2] - mean[i][2];
                    float d = r * r + g * g + bl * bl;
                    if (d < bd) { bd = d; best = i; }
                }
                count[best]++;
                for (int j = 0; j < 3; j++) sum[best][j] += p[j];
            }
            for (int i = 0; i < k; i++)
                if (count[i] > 0) for (int j = 0; j < 3; j++) mean[i][j] = sum[i][j] / count[i];
        }
        for (int i = 0; i < k; i++)
            if (count[i] > 0) out.add(new float[]{mean[i][0], mean[i][1], mean[i][2], count[i] / (float) px.size()});
        out.sort((x, y) -> Float.compare(y[3], x[3]));
        return out;
    }
}
