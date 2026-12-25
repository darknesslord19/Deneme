package app.darknes.designlab;

import android.graphics.*;
import android.widget.*;
import java.util.Random;

final class SilkScreen {
    static void open(MainActivity a) {
        Screen s = new Screen(a, "gradient", "İpek Zemin");
        int[] paper = {0xFF7A1A5C}, light = {0xFFFFF1D6}, second = {0xFFFFFFFF};
        int[] look = {1}, grad = {1}, seed = {3}, folds = {30}, busy = {0};
        BoardView view = new BoardView(a, Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888));
        view.margin = .95f;
        Runnable[] update = new Runnable[1];
        boolean[] again = {false};
        update[0] = () -> {
            if (busy[0] == 1) { again[0] = true; return; }
            busy[0] = 1;
            new Thread(() -> {
                int[] px = Silk.render(360, look[0], paper[0], light[0], second[0], Silk.GRADIENTS[grad[0]], seed[0], folds[0] / 10f);
                a.runOnUiThread(() -> {
                    view.bitmap = Fx.of(px, 360, 360);
                    view.invalidate();
                    busy[0] = 0;
                    if (again[0]) { again[0] = false; update[0].run(); }
                });
            }).start();
        };
        s.work.addView(view);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        LinearLayout r = s.row();
        for (Object[] p : Silk.PRESETS) {
            r.addView(tile(s, Silk.render(64, (int) p[4], (int) p[1], (int) p[2], (int) p[3], Silk.GRADIENTS[(int) p[5]], 3, 2.5f),
                    (String) p[0], () -> {
                        paper[0] = (int) p[1]; light[0] = (int) p[2]; second[0] = (int) p[3];
                        look[0] = (int) p[4]; grad[0] = (int) p[5];
                        update[0].run();
                    }));
        }
        hs.addView(r);
        s.controls.addView(hs);
        s.chips(Silk.LOOKS, i -> { look[0] = i; update[0].run(); });
        s.chips(new String[]{"Yeni kıvrımlar", "Şaşırt beni"}, i -> {
            Random rnd = new Random();
            seed[0] = rnd.nextInt(10000);
            if (i == 1) {
                look[0] = rnd.nextInt(3);
                grad[0] = rnd.nextInt(Silk.GRADIENTS.length);
                float hue = rnd.nextInt(360);
                paper[0] = Color.HSVToColor(new float[]{hue, .8f, .45f});
                light[0] = Color.HSVToColor(new float[]{(hue + 30) % 360, .3f, 1});
                second[0] = Color.HSVToColor(new float[]{(hue + 180) % 360, .6f, .9f});
            }
            update[0].run();
        });
        s.controls.addView(s.text("Gradyan", 13));
        HorizontalScrollView gs = new HorizontalScrollView(a);
        LinearLayout g = s.row();
        for (int i = 0; i < Silk.GRADIENT_NAMES.length; i++) {
            final int k = i;
            g.addView(tile(s, Silk.render(64, 1, paper[0], light[0], second[0], Silk.GRADIENTS[i], 8, 1.6f),
                    Silk.GRADIENT_NAMES[i], () -> { grad[0] = k; update[0].run(); }));
        }
        gs.addView(g);
        s.controls.addView(gs);
        LinearLayout colors = s.row();
        int[][] targets = {paper, light, second};
        String[] names = {"Zemin", "Işık", "İkinci ışık"};
        for (int i = 0; i < 3; i++) {
            final int[] target = targets[i];
            TextView t = s.button(names[i], false, () -> {});
            t.setOnClickListener(v -> Ui.picker(a, target[0], c -> { target[0] = c; grad[0] = 0; update[0].run(); }));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, s.dp(5), s.dp(8), s.dp(5));
            colors.addView(t, p);
        }
        s.controls.addView(colors);
        s.slider("Kıvrım sıklığı", 10, 80, folds[0], v -> { folds[0] = v; update[0].run(); });
        // Done puts the silk behind everything on the canvas.
        s.done = () -> {
            int[] px = Silk.render(1080, look[0], paper[0], light[0], second[0], Silk.GRADIENTS[grad[0]], seed[0], folds[0] / 10f);
            a.addBackdrop(Fx.of(px, 1080, 1080));
        };
        update[0].run();
        s.show();
    }

    static LinearLayout tile(Screen s, int[] px, String name, Runnable pick) {
        LinearLayout cell = s.column();
        cell.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        ImageView i = new ImageView(s.a);
        i.setImageBitmap(Fx.of(px, 64, 64));
        cell.addView(i, s.dp(52), s.dp(52));
        TextView t = s.text(name, 10);
        t.setSingleLine();
        t.setGravity(android.view.Gravity.CENTER);
        cell.addView(t);
        cell.setOnClickListener(v -> pick.run());
        cell.setPadding(0, 0, s.dp(8), s.dp(4));
        return cell;
    }
}
