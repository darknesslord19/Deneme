package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Photo mosaic and panorama. */
final class Combine {

    static void mosaic(MainActivity a) {
        new AlertDialog.Builder(a).setTitle("Mozaik")
                .setMessage("Önce ana resmi, sonra karo olacak resimleri (ne kadar çoksa o kadar iyi) seç.")
                .setPositiveButton("Başla", (d, w) -> a.pickPictures(false, main -> a.pickPictures(true, tiles -> {
                    a.toast("Mozaik hazırlanıyor…");
                    new Thread(() -> {
                        Bitmap out = build(main.get(0), tiles);
                        a.runOnUiThread(() -> a.addImage(out, Page.SIZE));
                    }).start();
                })))
                .setNegativeButton("İptal", null).show();
    }

    private static Bitmap build(Bitmap main, List<Bitmap> tiles) {
        int cells = 60, size = 32;
        float k = Math.min(cells / (float) main.getWidth(), cells / (float) main.getHeight());
        int cols = Math.max(1, Math.round(main.getWidth() * k)), rows = Math.max(1, Math.round(main.getHeight() * k));
        Bitmap small = Bitmap.createScaledBitmap(main, cols, rows, true);
        ArrayList<Bitmap> squares = new ArrayList<>();
        ArrayList<int[]> means = new ArrayList<>();
        for (Bitmap t : tiles) {
            int side = Math.min(t.getWidth(), t.getHeight());
            Bitmap sq = Bitmap.createScaledBitmap(Bitmap.createBitmap(t, (t.getWidth() - side) / 2, (t.getHeight() - side) / 2, side, side), size, size, true);
            squares.add(sq);
            int one = Bitmap.createScaledBitmap(sq, 1, 1, true).getPixel(0, 0);
            means.add(new int[]{Color.red(one), Color.green(one), Color.blue(one)});
        }
        Bitmap out = Bitmap.createBitmap(cols * size, rows * size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Random random = new Random(1);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (int y = 0; y < rows; y++)
            for (int x = 0; x < cols; x++) {
                int want = small.getPixel(x, y);
                int best = 0;
                double score = Double.MAX_VALUE;
                for (int i = 0; i < means.size(); i++) {
                    int[] m = means.get(i);
                    double d = Math.hypot(Math.hypot(m[0] - Color.red(want), m[1] - Color.green(want)), m[2] - Color.blue(want))
                            + random.nextDouble() * 30;         // so neighbours are not all the same picture
                    if (d < score) { score = d; best = i; }
                }
                RectF r = new RectF(x * size, y * size, (x + 1) * size, (y + 1) * size);
                p.setAlpha(255);
                c.drawBitmap(squares.get(best), null, r, p);
                p.setColor(want);
                p.setAlpha(120);                              // tint towards the colour wanted here
                c.drawRect(r, p);
            }
        return out;
    }

    static void panorama(MainActivity a) {
        new AlertDialog.Builder(a).setTitle("Panorama")
                .setMessage("Soldan sağa sırayla çekilmiş, birbirine biraz taşan fotoğrafları seç.")
                .setPositiveButton("Seç", (d, w) -> a.pickPictures(true, shots -> {
                    if (shots.size() < 2) { a.toast("En az iki resim gerekir"); return; }
                    a.toast("Birleştiriliyor…");
                    new Thread(() -> {
                        Bitmap out = stitch(shots);
                        a.runOnUiThread(() -> a.addImage(out, Page.SIZE));
                    }).start();
                }))
                .setNegativeButton("İptal", null).show();
    }

    private static Bitmap stitch(List<Bitmap> shots) {
        int height = 720;
        for (Bitmap b : shots) height = Math.min(height, b.getHeight());
        Bitmap all = null;
        for (Bitmap shot : shots) {
            Bitmap next = Bitmap.createScaledBitmap(shot, Math.max(1, shot.getWidth() * height / shot.getHeight()), height, true);
            if (all == null) { all = next; continue; }
            int[] left = gray(all), right = gray(next);
            int lw = all.getWidth(), rw = next.getWidth();
            int[] best = Pano.match(left, lw, right, rw, height);
            int overlap = best[0], shift = best[1];
            Bitmap out = Bitmap.createBitmap(lw + rw - overlap, height, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawBitmap(all, 0, 0, null);
            // fade the new picture in across the shared strip
            Bitmap soft = next.copy(Bitmap.Config.ARGB_8888, true);
            soft.setHasAlpha(true);
            Paint fade = new Paint();
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            fade.setShader(new LinearGradient(0, 0, overlap, 0, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
            new Canvas(soft).drawRect(0, 0, rw, height, fade);
            c.drawBitmap(soft, lw - overlap, shift, null);
            all = out;
        }
        return all;
    }

    private static int[] gray(Bitmap b) {
        int[] px = Fx.pixels(b);
        for (int i = 0; i < px.length; i++) px[i] = (((px[i] >> 16) & 255) * 3 + ((px[i] >> 8) & 255) * 6 + (px[i] & 255)) / 10;
        return px;
    }
}
