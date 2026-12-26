package app.darknes.designlab;

import android.graphics.*;
import android.widget.EditText;
import android.widget.ImageView;
import java.util.ArrayList;

/** Words or little figures that follow the outline of a shape or of the thing in a picture. */
final class Outline {
    static void open(MainActivity a, Layer l) {
        if (l.image != null && opaque(l.image)) {
            a.toast("Konu aranıyor…");
            Ai.subject(a, l.image, cut -> {
                Layer only = l.copy();
                only.image = cut;
                show(a, l, only);
            }, () -> show(a, l, l));
        } else show(a, l, l);
    }

    private static boolean opaque(Bitmap b) {
        Bitmap small = Fx.fitInside(b, 100);
        int clear = 0;
        for (int p : Fx.pixels(small)) if ((p >>> 24) < 128) clear++;
        return clear < 20;
    }

    private static void show(MainActivity a, Layer l, Layer shape) {
        Path line = shape.image != null ? Stroke.contour(shape) : Render.outlineOf(shape);
        // only the big outlines: specks would scatter letters
        ArrayList<Path> loops = new ArrayList<>();
        PathMeasure m = new PathMeasure(line, false);
        float longest = 0;
        ArrayList<Float> lengths = new ArrayList<>();
        do {
            Path one = new Path();
            m.getSegment(0, m.getLength(), one, true);
            loops.add(one);
            lengths.add(m.getLength());
            longest = Math.max(longest, m.getLength());
        } while (m.nextContour());
        for (int i = loops.size() - 1; i >= 0; i--)
            if (lengths.get(i) < longest * .25f) { loops.remove(i); lengths.remove(i); }
        if (longest <= 0) { a.toast("Dış hat bulunamadı"); return; }

        Screen s = new Screen(a, "bezier", "Dış Hattı Takip Et");
        String[] words = {"DesignLab • "};
        int[] o = {40, 24, 0, 1, 0, 0};          // size, distance, start, repeat, what (-1 none), inward
        int[] color = {0xFF000000};
        int[] figure = {-1};
        ImageView view = new ImageView(a);
        s.work.addView(view);
        int pad = 260;
        int w = Math.round(l.w) + pad * 2, h = Math.round(l.h) + pad * 2;
        Runnable draw = () -> {
            Bitmap preview = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(preview);
            c.drawColor(Theme.tint(0xFFF1F3EE));
            c.save();
            c.translate(w / 2f, h / 2f);
            Layer flat = l.copy();
            flat.cx = 0; flat.cy = 0; flat.angle = 0; flat.shadow = false; flat.reflection = false;
            Render.layer(c, flat, 1);
            follow(c, loops, lengths, words[0], figure[0], o, color[0]);
            c.restore();
            view.setImageBitmap(preview);
        };
        s.chips(new String[]{"Yazıyı değiştir"}, i -> Library.ask(a, "Dış hatta yazılacak yazı", words[0].trim(), t -> {
            words[0] = t + " • ";
            figure[0] = -1;
            draw.run();
        }));
        String[] kinds = new String[Figures.NAMES.length + 1];
        kinds[0] = "Yazı";
        System.arraycopy(Figures.NAMES, 0, kinds, 1, Figures.NAMES.length);
        s.chips(kinds, i -> { figure[0] = i - 1; draw.run(); });
        s.chips(new String[]{"Tekrar et / bir kez", "Dışta / içte"}, i -> { o[i == 0 ? 3 : 5] ^= 1; draw.run(); });
        s.slider("Boyut", 12, 140, o[0], p -> { o[0] = p; draw.run(); });
        s.slider("Hattan uzaklık", 0, 120, o[1], p -> { o[1] = p; draw.run(); });
        s.slider("Başlangıç yeri", 0, 100, o[2], p -> { o[2] = p; draw.run(); });
        s.controls.addView(Ui.colors(a, color, false, c -> { color[0] = c[0]; draw.run(); }));
        s.done = () -> {
            Bitmap out = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.scale(2, 2);
            c.translate(w / 2f, h / 2f);
            follow(c, loops, lengths, words[0], figure[0], o, color[0]);
            Layer n = new Layer();
            n.image = out;
            n.w = w;
            n.h = h;
            n.cx = l.cx;
            n.cy = l.cy;
            n.angle = l.angle;
            a.addLayers(java.util.Collections.singletonList(n));
        };
        draw.run();
        s.show();
    }

    private static void follow(Canvas c, ArrayList<Path> loops, ArrayList<Float> lengths, String words, int figure, int[] o, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTextSize(o[0]);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        PathMeasure m = new PathMeasure();
        float[] at = new float[2], tan = new float[2];
        float side = o[5] == 0 ? 1 : -1;
        for (int k = 0; k < loops.size(); k++) {
            m.setPath(loops.get(k), false);
            float length = lengths.get(k), start = length * o[2] / 100f, d = 0;
            int i = 0;
            while (d < length) {
                String ch = null;
                float step;
                if (figure < 0) {
                    if (words.isEmpty() || (o[3] == 0 && i >= words.length())) break;
                    int code = words.codePointAt(i % words.length());
                    ch = new String(Character.toChars(code));
                    step = Math.max(2, p.measureText(ch));
                    i += ch.length();
                } else {
                    step = o[0] * 1.25f;
                    i++;
                }
                if (d + step > length + 1) break;
                m.getPosTan((start + d + step / 2) % length, at, tan);
                float degrees = (float) Math.toDegrees(Math.atan2(tan[1], tan[0]));
                // outward is to the left of the walking direction on a clockwise outline
                float out = o[1] + (side > 0 ? 0 : o[0]);
                c.save();
                c.translate(at[0] + side * tan[1] * out, at[1] - side * tan[0] * out);
                c.rotate(degrees);
                if (ch != null) c.drawText(ch, -step / 2, 0, p);
                else Figures.stamp(c, figure, 0, -o[0] / 2f, o[0] / 2f, 0, p);
                c.restore();
                d += step;
                if (o[3] == 0 && figure >= 0 && i >= 12) break;
            }
        }
    }
}
