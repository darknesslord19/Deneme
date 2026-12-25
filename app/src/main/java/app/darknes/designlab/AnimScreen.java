package app.darknes.designlab;

import android.content.ContentValues;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.view.View;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;

/** "Animasyonlu çıkartma ve video": live preview and export of the moving page. */
final class AnimScreen {
    private static final String[] TYPES = {"Çıkartma", "WebP", "MP4", "GIF"};
    private static final int[] RATES = {10, 15, 20, 24, 30, 60};
    private static int type = 0, seconds = 3, fps = 20;
    private static boolean clear = true;

    private final MainActivity a;
    private final Screen s;
    private final Page page;
    private final ImageView view;
    private final LinearLayout options;
    private final TextView info;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long started = System.currentTimeMillis();
    private boolean busy = false, closed = false;

    static void open(MainActivity a) { new AnimScreen(a); }

    private AnimScreen(MainActivity a) {
        this.a = a;
        page = Anim.copy(a.current());
        s = new Screen(a, "play", "Animasyonlu çıkartma ve video");
        view = new ImageView(a);
        view.setBackgroundColor(0xFFE4E8EC);
        s.work.addView(view);
        options = s.column();
        s.controls.addView(options);
        info = s.text("", 13);
        info.setPadding(0, s.dp(6), 0, s.dp(6));
        s.controls.addView(info);
        options();
        s.chips(new String[]{"Görseli dışa aktar", "GIF stüdyosunda aç"}, i -> {
            if (i == 0) export();
            else studio();
        });
        s.dialog.setOnDismissListener(d -> { closed = true; handler.removeCallbacksAndMessages(null); });
        s.show();
        tick();
    }

    private void options() {
        options.removeAllViews();
        s.into = options;
        s.chips(mark(TYPES, type), i -> { type = i; options(); });
        String about = type == 0 ? "WhatsApp ve Telegram için 512×512 animasyonlu WebP, 500 KB altında."
                : type == 1 ? "Animasyonlu WebP: saydamlık korunur."
                : type == 2 ? "MP4 video: saydam yerler beyaz olur." : "GIF: 256 renk, her yerde açılır.";
        options.addView(s.text(about, 12));
        s.slider("Uzunluk (saniye)", 1, 10, seconds, v -> { seconds = v; describe(); });
        String[] rates = new String[RATES.length];
        int now = 0;
        for (int i = 0; i < RATES.length; i++) { rates[i] = RATES[i] + " FPS"; if (RATES[i] == fps) now = i; }
        s.chips(mark(rates, now), i -> { fps = RATES[i]; options(); });
        if (type != 2) s.chips(new String[]{clear ? "✓ Saydam arka plan" : "Saydam arka plan"}, i -> { clear = !clear; options(); });
        s.into = s.controls;
        describe();
    }

    private static String[] mark(String[] names, int chosen) {
        String[] out = names.clone();
        out[chosen] = "✓ " + out[chosen];
        return out;
    }

    private void describe() {
        String note = Anim.any(page) ? "" : "\nHenüz hareketli katman yok: bir katman seçip \"Canlandır\"a dokun.";
        info.setText(seconds * fps + " kare · " + seconds + " sn" + note);
    }

    private boolean clear() { return clear && type != 2; }

    private int[] size() {
        if (type == 0) return new int[]{512, 512};
        int edge = type == 2 ? 1080 : type == 1 ? 720 : 480;
        float k = edge / (float) Math.max(page.w, page.h);
        return new int[]{Math.max(16, Math.round(page.w * k) / 16 * 16), Math.max(16, Math.round(page.h * k) / 16 * 16)};
    }

    private void tick() {
        if (closed) return;
        if (!busy) {
            float t = (System.currentTimeMillis() - started) % (seconds * 1000L) / (seconds * 1000f);
            int[] wh = size();
            float k = Math.min(1, 540f / Math.max(wh[0], wh[1]));
            view.setImageBitmap(Anim.frame(page, t, seconds, Math.round(wh[0] * k), Math.round(wh[1] * k), clear()));
        }
        handler.postDelayed(this::tick, 50);
    }

    private void studio() {
        int count = Math.min(60, seconds * fps);
        int[] wh = size();
        ArrayList<Bitmap> frames = new ArrayList<>(Anim.frames(page, count, seconds, wh[0], wh[1], false));
        s.dialog.dismiss();
        MotionScreen.open(a, frames, Math.round(seconds * 1000f / count));
    }

    private void export() {
        if (busy) return;
        busy = true;
        int kind = type, length = seconds, rate = fps;
        boolean see = clear();
        int[] wh = size();
        info.setText("Hazırlanıyor… ekranı kapatma.");
        new Thread(() -> {
            Uri uri = null;
            String message;
            try {
                String ext = kind == 2 ? ".mp4" : kind == 3 ? ".gif" : ".webp";
                String mime = kind == 2 ? "video/mp4" : kind == 3 ? "image/gif" : "image/webp";
                byte[] sticker = kind == 0 ? sticker(length, rate, see) : null;
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, "DesignLab_" + System.currentTimeMillis() + ext);
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, (kind == 2 ? "Movies" : "Pictures") + "/DesignLab");
                uri = a.getContentResolver().insert(kind == 2 ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                int count = length * rate, w = wh[0], h = wh[1];
                if (kind == 2) {
                    try (ParcelFileDescriptor fd = a.getContentResolver().openFileDescriptor(uri, "rw")) {
                        Video.write(fd.getFileDescriptor(), Anim.frames(page, count, length, w, h, false), Anim.times(count, rate), w, h);
                    }
                } else try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                    if (kind == 0) out.write(sticker);
                    else if (kind == 1) out.write(webp(length, rate, w, h, see, 85));
                    else {
                        GifEncoder gif = new GifEncoder(out, w, h);
                        int[] px = new int[w * h];
                        ArrayList<Integer> times = Anim.times(count, rate);
                        for (int i = 0; i < count; i++) {
                            Bitmap b = Anim.frame(page, i / (float) count, length, w, h, see);
                            b.getPixels(px, 0, w, 0, 0, w, h);
                            b.recycle();
                            gif.frame(px, times.get(i), see);
                        }
                        gif.finish();
                    }
                }
                message = "Galeriye kaydedildi" + (sticker == null ? "" : " · " + sticker.length / 1024 + " KB"
                        + (sticker.length > 500 * 1024 ? " (500 KB üstünde: süreyi kısalt)" : ""));
            } catch (Exception | OutOfMemoryError e) {
                if (uri != null) a.getContentResolver().delete(uri, null, null);
                message = "Kaydedilemedi: " + e.getMessage();
            }
            String m = message;
            a.runOnUiThread(() -> { busy = false; a.toast(m); if (!closed) info.setText(m); });
        }).start();
    }

    /** Lowers quality, then the frame rate, until the sticker fits in 500 KB. */
    private byte[] sticker(int length, int rate, boolean see) throws Exception {
        int[][] tries = {{rate, 80}, {rate, 55}, {Math.min(rate, 15), 45}, {10, 40}, {10, 20}, {8, 10}};
        byte[] out = null;
        for (int[] t : tries) {
            out = webp(length, t[0], 512, 512, see, t[1]);
            if (out.length <= 500 * 1024) break;
        }
        return out;
    }

    private byte[] webp(int length, int rate, int w, int h, boolean see, int quality) throws Exception {
        int count = length * rate;
        ArrayList<byte[]> stills = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Bitmap b = Anim.frame(page, i / (float) count, length, w, h, see);
            ByteArrayOutputStream one = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, one);
            b.recycle();
            stills.add(one.toByteArray());
        }
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        WebpMux.write(all, w, h, stills, Anim.times(count, rate));
        return all.toByteArray();
    }
}
