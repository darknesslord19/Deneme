package app.darknes.designlab;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ContentValues;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.View;
import java.io.OutputStream;
import java.util.ArrayList;

/** The AI tools on a picture layer. */
final class AiTools {
    private AiTools() {}

    interface Work { Bitmap make(Progress p) throws Exception; }

    static final class Progress implements AiRun.Stop {
        private final MainActivity a;
        private final ProgressDialog box;
        volatile boolean stopped;
        Progress(MainActivity a, ProgressDialog box) { this.a = a; this.box = box; }
        public boolean now() { return stopped; }
        void percent(int v) { a.runOnUiThread(() -> box.setMessage("Çalışıyor… %" + v)); }
    }

    /** True when the model is on the phone and there is memory for it; otherwise says what to do. */
    static boolean ready(MainActivity a, String id, long memory) {
        Models.Model m = Models.tool(id);
        if (!Models.has(a, m)) {
            new AlertDialog.Builder(a).setTitle(m.name)
                    .setMessage("Bu araç için " + Math.round(m.size / 1e6) + " MB'lık modeli bir kez indirmen gerekiyor (" + m.license + ").")
                    .setPositiveButton("İndir", (d, w) -> { Models.download(a, m); Settings.models(a); })
                    .setNegativeButton("Vazgeç", null).show();
            return false;
        }
        if (!AiRun.roomFor(a, memory)) {
            a.toast(m.name + " için boş bellek yetmiyor. Diğer uygulamaları kapat.");
            return false;
        }
        return true;
    }

    private static void work(MainActivity a, String title, Work work, java.util.function.Consumer<Bitmap> done, String nothing) {
        ProgressDialog box = new ProgressDialog(a);
        box.setTitle(title);
        box.setMessage("Çalışıyor…");
        box.setCancelable(false);
        Progress p = new Progress(a, box);
        box.setButton(AlertDialog.BUTTON_NEGATIVE, "İptal", (d, w) -> p.stopped = true);
        box.show();
        long begun = SystemClock.elapsedRealtime();
        new Thread(() -> {
            Bitmap made = null;
            String problem = nothing;
            try {
                made = work.make(p);
            } catch (Exception | OutOfMemoryError | UnsatisfiedLinkError e) {
                android.util.Log.e("DesignLab", title, e);
                problem = e instanceof OutOfMemoryError ? "Bellek yetmedi." : title + " çalışmadı.";
            }
            Bitmap result = made;
            String said = problem;
            a.runOnUiThread(() -> {
                if (a.isDestroyed()) return;
                box.dismiss();
                if (p.stopped) return;
                if (result == null) { a.toast(said); return; }
                done.accept(result);
                a.toast(title + ": " + Math.max(1, (SystemClock.elapsedRealtime() - begun) / 1000) + " sn");
            });
        }).start();
    }

    private static void put(MainActivity a, Layer l, Bitmap b) { a.replaceKeepingSize(l, b); }

    static void upscale(MainActivity a, Layer l) {
        if (!ready(a, "esrgan", 400_000_000L)) return;
        Bitmap src = l.image;
        String[] names = {"2 kat büyüt", "4 kat büyüt (yavaş)"};
        new AlertDialog.Builder(a).setTitle("AI Büyüt").setItems(names, (d, k) -> {
            int times = k == 0 ? 2 : 4, limit = times == 4 ? 1024 : 1600;
            if (Math.max(src.getWidth(), src.getHeight()) > limit) a.toast("Büyük fotoğraf önce " + limit + " piksele indiriliyor");
            work(a, "AI Büyüt", p -> AiRun.upscale(a, src, times, p::percent, p), made -> {
                put(a, l, made);
                a.toast(made.getWidth() + " × " + made.getHeight() + " px");
            }, "İptal edildi");
        }).show();
    }

    static void colorize(MainActivity a, Layer l) {
        if (!ready(a, "ddcolor", 700_000_000L)) return;
        Bitmap src = l.image;
        work(a, "Renklendirme", p -> AiRun.colorize(a, src, 1), made -> put(a, l, made), "Renklendirilemedi.");
    }

    private static void faces(MainActivity a, Layer l) {
        if (!ready(a, "gfpgan", 1_000_000_000L)) return;
        Bitmap src = l.image;
        work(a, "Yüz onarma", p -> AiRun.faces(a, src, .9f), made -> put(a, l, made), "Fotoğrafta yüz bulunamadı.");
    }

    static void restore(MainActivity a, Layer l) {
        String[] names = {"Yüzleri onar", "Çizik ve yırtıkları boyayıp sil", "Netleştir ve büyüt", "Renklendir"};
        new AlertDialog.Builder(a).setTitle("Fotoğraf Onar").setItems(names, (d, k) -> {
            if (k == 0) faces(a, l);
            else if (k == 1) Studio.remove(a, l);
            else if (k == 2) upscale(a, l);
            else colorize(a, l);
        }).show();
    }

    static void cartoon(MainActivity a, Layer l) {
        Bitmap src = l.image;
        String[] names = {"Karikatür", "Mürekkep çizgi", "Karakalem"};
        new AlertDialog.Builder(a).setTitle("Çizim efekti").setItems(names, (d, k) ->
                work(a, names[k], p -> Cartoon.make(src, k, 30), made -> put(a, l, made), "Uygulanamadı.")).show();
    }

    // ---------- 3D photo ----------

    static void depth(MainActivity a, Layer l) {
        if (!ready(a, "depth", 500_000_000L)) return;
        Bitmap src = Fx.fitInside(l.image, 1400).copy(Bitmap.Config.ARGB_8888, false);
        float[][] found = new float[1][];
        work(a, "Derinlik çıkarma", p -> { found[0] = AiRun.depth(a, src); return src; }, b -> studio(a, l, src, found[0]), "Derinlik bulunamadı.");
    }

    private static final int COLS = 90, ROWS = 90;

    /** The picture on a mesh whose near points move more than the far ones. */
    private static void frame(Canvas c, Bitmap b, float[] depth, float w, float h, double turn, float power, Paint paint) {
        int n = AiRun.DEPTH;
        float[] mesh = new float[(COLS + 1) * (ROWS + 1) * 2];
        float swing = power / 100f * .045f * Math.max(w, h), zoom = 1 + power / 100f * .11f;
        float dx = (float) Math.sin(turn) * swing, dy = (float) Math.cos(turn) * swing * .4f;
        for (int j = 0, k = 0; j <= ROWS; j++)
            for (int i = 0; i <= COLS; i++) {
                float near = depth[Math.min(n - 1, j * n / ROWS) * n + Math.min(n - 1, i * n / COLS)] - .5f;
                mesh[k++] = w / 2 + (i * w / COLS - w / 2) * zoom + near * dx;
                mesh[k++] = h / 2 + (j * h / ROWS - h / 2) * zoom + near * dy;
            }
        c.drawBitmapMesh(b, COLS, ROWS, mesh, 0, null, 0, paint);
    }

    private static Bitmap background(Bitmap src, float[] depth, int strength) {
        int w = src.getWidth(), h = src.getHeight(), n = AiRun.DEPTH;
        Bitmap soft = Fx.blur(src, strength).copy(Bitmap.Config.ARGB_8888, false);
        if (soft.getWidth() != w || soft.getHeight() != h) soft = Bitmap.createScaledBitmap(soft, w, h, true);
        int[] sharp = new int[w * h], blurred = new int[w * h];
        src.getPixels(sharp, 0, w, 0, 0, w, h);
        soft.getPixels(blurred, 0, w, 0, 0, w, h);
        float focus = 0;                                    // the near part of the middle is kept sharp
        int count = 0;
        for (int y = n / 4; y < n * 3 / 4; y++)
            for (int x = n / 4; x < n * 3 / 4; x++)
                if (depth[y * n + x] > .5f) { focus += depth[y * n + x]; count++; }
        focus = count == 0 ? .8f : focus / count;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                float far = focus - depth[y * n / h * n + x * n / w];
                float k = Math.max(0, Math.min(1, (far - .08f) / .3f));
                if (k <= 0) continue;
                int i = y * w + x, p = sharp[i], q = blurred[i];
                sharp[i] = (p & 0xFF000000)
                        | Math.round((p >> 16 & 255) * (1 - k) + (q >> 16 & 255) * k) << 16
                        | Math.round((p >> 8 & 255) * (1 - k) + (q >> 8 & 255) * k) << 8
                        | Math.round((p & 255) * (1 - k) + (q & 255) * k);
            }
        Bitmap made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        made.setPixels(sharp, 0, w, 0, 0, w, h);
        return made;
    }

    private static void studio(MainActivity a, Layer l, Bitmap src, float[] depth) {
        Screen s = new Screen(a, "glow", "3D Fotoğraf");
        int[] power = {60}, blur = {40};
        View view = new View(a) {
            final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float k = Math.min(getWidth() / (float) src.getWidth(), getHeight() / (float) src.getHeight()) * .95f;
                float w = src.getWidth() * k, h = src.getHeight() * k;
                c.translate((getWidth() - w) / 2, (getHeight() - h) / 2);
                c.clipRect(0, 0, w, h);
                frame(c, src, depth, w, h, SystemClock.uptimeMillis() % 3000 / 3000.0 * 2 * Math.PI, power[0], paint);
                postInvalidateOnAnimation();
            }
        };
        s.work.addView(view);
        s.noDone();
        s.slider("Hareket gücü", 0, 100, power[0], v -> power[0] = v);
        s.chips(new String[]{"GIF kaydet", "Video kaydet"}, k -> save(a, src, depth, power[0], k == 1));
        s.slider("Arka plan bulanıklığı", 5, 100, blur[0], v -> blur[0] = v);
        s.chips(new String[]{"Arka planı bulanıklaştır ve katmana uygula"}, k -> {
            s.dialog.dismiss();
            work(a, "Derinlik bulanıklığı", p -> background(src, depth, blur[0]), made -> put(a, l, made), "Uygulanamadı.");
        });
        s.show();
    }

    private static void save(MainActivity a, Bitmap src, float[] depth, int power, boolean video) {
        a.toast("Hazırlanıyor…");
        new Thread(() -> {
            Uri uri = null;
            String message;
            try {
                Bitmap base = Fx.fitInside(src, video ? 1080 : 640);
                int w = base.getWidth() & ~1, h = base.getHeight() & ~1, count = video ? 90 : 36, time = video ? 33 : 80;
                ArrayList<Bitmap> pictures = new ArrayList<>();
                ArrayList<Integer> times = new ArrayList<>();
                Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
                for (int i = 0; i < count; i++) {
                    Bitmap one = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    frame(new Canvas(one), base, depth, w, h, i * 2 * Math.PI / count, power, paint);
                    pictures.add(one);
                    times.add(time);
                }
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, "DesignLab_3D_" + System.currentTimeMillis() + (video ? ".mp4" : ".gif"));
                v.put(MediaStore.MediaColumns.MIME_TYPE, video ? "video/mp4" : "image/gif");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, (video ? "Movies" : "Pictures") + "/DesignLab");
                uri = a.getContentResolver().insert(video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (video) {
                    try (ParcelFileDescriptor fd = a.getContentResolver().openFileDescriptor(uri, "rw")) {
                        Video.write(fd.getFileDescriptor(), pictures, times, w, h);
                    }
                } else try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                    GifEncoder gif = new GifEncoder(out, w, h);
                    int[] px = new int[w * h];
                    for (Bitmap one : pictures) {
                        one.getPixels(px, 0, w, 0, 0, w, h);
                        gif.frame(px, time);
                    }
                    gif.finish();
                }
                message = "Galeriye kaydedildi";
            } catch (Exception | OutOfMemoryError e) {
                if (uri != null) a.getContentResolver().delete(uri, null, null);
                message = "Kaydedilemedi";
            }
            String said = message;
            a.runOnUiThread(() -> a.toast(said));
        }).start();
    }
}
