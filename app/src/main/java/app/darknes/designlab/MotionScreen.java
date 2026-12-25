package app.darknes.designlab;

import android.content.ContentValues;
import android.graphics.*;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** GIF and motion studio: a strip of frames, playback and export. */
final class MotionScreen {
    private static final int LIMIT = 60, EDGE = 720;
    private static final class Frame {
        Bitmap b;
        int time;
        Frame(Bitmap b, int time) { this.b = b; this.time = time; }
    }
    /** Kept while the app runs, so closing the studio loses nothing. */
    private static final ArrayList<Frame> frames = new ArrayList<>();

    private final MainActivity a;
    private final Screen s;
    private final ImageView view;
    private final LinearLayout strip;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int current = 0, time = 200;
    private boolean playing = false, busy = false;

    static void open(MainActivity a) { new MotionScreen(a); }

    /** Opens with these frames in place of the old ones. */
    static void open(MainActivity a, List<Bitmap> pictures, int each) {
        frames.clear();
        for (Bitmap b : pictures) if (frames.size() < LIMIT) frames.add(new Frame(b, each));
        new MotionScreen(a);
    }

    private MotionScreen(MainActivity a) {
        this.a = a;
        s = new Screen(a, "play", "GIF Stüdyosu");
        view = new ImageView(a);
        view.setPadding(s.dp(10), s.dp(10), s.dp(10), s.dp(10));
        s.work.addView(view);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        strip = s.row();
        hs.addView(strip);
        s.controls.addView(hs);
        s.chips(new String[]{"+ Tuvalden", "+ Galeriden", "Hareket ekle"}, i -> {
            if (i == 0) add(Collections.singletonList(a.canvasPicture(EDGE)));
            else if (i == 1) a.pickPictures(true, this::add);
            else motion();
        });
        s.chips(new String[]{"Oynat / Durdur", "Sola al", "Sağa al", "Çoğalt", "Sil", "Ters çevir", "Git-gel", "Süreyi hepsine"}, this::act);
        s.slider("Kare süresi (ms)", 40, 1500, time, v -> {
            time = v;
            if (current < frames.size()) frames.get(current).time = v;
        });
        s.chips(new String[]{"GIF kaydet", "WebP kaydet", "Video (MP4) kaydet"}, this::save);
        s.dialog.setOnDismissListener(d -> { playing = false; handler.removeCallbacksAndMessages(null); });
        if (frames.isEmpty()) frames.add(new Frame(sized(a.canvasPicture(EDGE)), time));
        refresh();
        s.show();
    }

    /** Every frame has the size of the first one; other shapes are centred on white. */
    private Bitmap sized(Bitmap b) {
        int w, h;
        if (frames.isEmpty()) {
            float k = Math.min(1, EDGE / (float) Math.max(b.getWidth(), b.getHeight()));
            w = Math.max(16, (int) (b.getWidth() * k) / 16 * 16);
            h = Math.max(16, (int) (b.getHeight() * k) / 16 * 16);
        } else {
            w = frames.get(0).b.getWidth();
            h = frames.get(0).b.getHeight();
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.WHITE);
        float k = Math.min(w / (float) b.getWidth(), h / (float) b.getHeight());
        float bw = b.getWidth() * k, bh = b.getHeight() * k;
        c.drawBitmap(b, null, new RectF((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    private void add(List<Bitmap> pictures) {
        for (Bitmap b : pictures) {
            if (frames.size() >= LIMIT) { a.toast("En fazla 60 kare"); break; }
            frames.add(new Frame(sized(b), time));
        }
        current = frames.size() - 1;
        refresh();
    }

    private void motion() {
        String[] kinds = {"Yakınlaş", "Uzaklaş", "Sağa kaydır", "Yukarı kaydır", "Dön", "Belir", "Nabız"};
        new android.app.AlertDialog.Builder(a).setTitle("Tuvaldeki tasarıma hareket").setItems(kinds, (d, kind) -> {
            Bitmap source = a.canvasPicture(EDGE);
            frames.clear();
            int n = 20;
            for (int i = 0; i < n; i++) {
                float t = i / (float) (n - 1), e = t * t * (3 - 2 * t);
                Bitmap out = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(out);
                c.drawColor(Color.WHITE);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                float scale = 640f / Math.max(source.getWidth(), source.getHeight());
                c.translate(320, 320);
                if (kind == 0) c.scale(1 + .35f * e, 1 + .35f * e);
                else if (kind == 1) c.scale(1.35f - .35f * e, 1.35f - .35f * e);
                else if (kind == 2) c.translate((e - 1) * 640, 0);
                else if (kind == 3) c.translate(0, (1 - e) * 640);
                else if (kind == 4) c.rotate(360 * i / (float) n);
                else if (kind == 5) p.setAlpha((int) (255 * e));
                else {
                    float k = 1 + .08f * (float) Math.sin(2 * Math.PI * i / n);
                    c.scale(k, k);
                }
                c.scale(scale, scale);
                c.drawBitmap(source, -source.getWidth() / 2f, -source.getHeight() / 2f, p);
                frames.add(new Frame(out, i == n - 1 && kind != 4 && kind != 6 ? 900 : 60));
            }
            current = 0;
            refresh();
        }).show();
    }

    private void act(int i) {
        if (i == 0) {
            playing = !playing;
            handler.removeCallbacksAndMessages(null);
            if (playing) step();
            return;
        }
        if (frames.isEmpty()) return;
        Frame f = frames.get(current);
        if (i == 1 && current > 0) Collections.swap(frames, current, --current);
        else if (i == 2 && current < frames.size() - 1) Collections.swap(frames, current, ++current);
        else if (i == 3 && frames.size() < LIMIT) frames.add(++current, new Frame(f.b, f.time));
        else if (i == 4) frames.remove(current);
        else if (i == 5) { Collections.reverse(frames); current = frames.size() - 1 - current; }
        else if (i == 6) {
            for (int k = frames.size() - 2; k > 0 && frames.size() < LIMIT; k--) frames.add(new Frame(frames.get(k).b, frames.get(k).time));
        } else if (i == 7) for (Frame x : frames) x.time = time;
        current = Math.max(0, Math.min(current, frames.size() - 1));
        refresh();
    }

    private void step() {
        if (!playing || frames.isEmpty()) return;
        current = (current + 1) % frames.size();
        view.setImageBitmap(frames.get(current).b);
        handler.postDelayed(this::step, frames.get(current).time);
    }

    private void refresh() {
        view.setImageBitmap(frames.isEmpty() ? null : frames.get(current).b);
        strip.removeAllViews();
        for (int i = 0; i < frames.size(); i++) {
            final int k = i;
            LinearLayout cell = s.column();
            cell.setPadding(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            cell.setBackground(Ui.round(a, i == current ? Ui.GREEN : Color.TRANSPARENT, 10));
            ImageView v = new ImageView(a);
            v.setImageBitmap(frames.get(i).b);
            cell.addView(v, s.dp(52), s.dp(52));
            TextView n = s.text(String.valueOf(i + 1), 10);
            n.setGravity(Gravity.CENTER);
            if (i == current) n.setTextColor(Color.WHITE);
            cell.addView(n, s.dp(52), -2);
            cell.setOnClickListener(x -> { current = k; playing = false; refresh(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, s.dp(2), s.dp(6), s.dp(2));
            strip.addView(cell, p);
        }
    }

    private void save(int kind) {
        if (busy || frames.isEmpty()) return;
        busy = true;
        a.toast("Hazırlanıyor…");
        ArrayList<Bitmap> pictures = new ArrayList<>();
        ArrayList<Integer> times = new ArrayList<>();
        for (Frame f : frames) { pictures.add(f.b); times.add(f.time); }
        String[] mime = {"image/gif", "image/webp", "video/mp4"}, ext = {".gif", ".webp", ".mp4"};
        new Thread(() -> {
            Uri uri = null;
            String message;
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, "DesignLab_" + System.currentTimeMillis() + ext[kind]);
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime[kind]);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, (kind == 2 ? "Movies" : "Pictures") + "/DesignLab");
                uri = a.getContentResolver().insert(kind == 2 ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                int w = pictures.get(0).getWidth(), h = pictures.get(0).getHeight();
                if (kind == 2) {
                    try (ParcelFileDescriptor fd = a.getContentResolver().openFileDescriptor(uri, "rw")) {
                        Video.write(fd.getFileDescriptor(), pictures, times, w, h);
                    }
                } else try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                    if (kind == 0) {
                        GifEncoder gif = new GifEncoder(out, w, h);
                        int[] px = new int[w * h];
                        for (int i = 0; i < pictures.size(); i++) {
                            pictures.get(i).getPixels(px, 0, w, 0, 0, w, h);
                            gif.frame(px, times.get(i));
                        }
                        gif.finish();
                    } else {
                        ArrayList<byte[]> stills = new ArrayList<>();
                        for (Bitmap b : pictures) {
                            ByteArrayOutputStream one = new ByteArrayOutputStream();
                            b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, one);
                            stills.add(one.toByteArray());
                        }
                        WebpMux.write(out, w, h, stills, times);
                    }
                }
                message = "Galeriye kaydedildi";
            } catch (Exception e) {
                if (uri != null) a.getContentResolver().delete(uri, null, null);
                message = "Kaydedilemedi: " + e.getMessage();
            }
            String m = message;
            a.runOnUiThread(() -> { busy = false; a.toast(m); });
        }).start();
    }
}
