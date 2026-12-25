package app.darknes.designlab;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.OutputStream;
import java.util.ArrayList;

/** Saving and sharing in every format. */
final class Export {
    private static final String[] NAMES = {"PNG", "JPG", "WebP", "PDF", "PSD", "Proje (.design)"};
    private static final String[] EXT = {".png", ".jpg", ".webp", ".pdf", ".psd", ".design"};
    private static final String[] MIME = {"image/png", "image/jpeg", "image/webp", "application/pdf",
            "image/vnd.adobe.photoshop", "application/octet-stream"};

    static void open(MainActivity a) {
        Screen s = new Screen(a, "export", "Kaydet ve Paylaş");
        s.noDone();
        Page page = a.current();
        int[] o = {0, 1, 92, 0};                 // format, size, quality, transparent
        android.widget.ImageView preview = new android.widget.ImageView(a);
        preview.setPadding(s.dp(16), s.dp(16), s.dp(16), s.dp(16));
        s.work.addView(preview);
        android.widget.TextView note = s.text("", 13);
        android.widget.TextView[] pick = new android.widget.TextView[2];
        int[] sizes = {Math.max(page.w, page.h), 2160, 4096};
        String[] sizeNames = {"Tuval boyutu", "Büyük", "En büyük"};
        Runnable say = () -> {
            int big = sizes[o[1]], m = Math.max(page.w, page.h);
            note.setText(NAMES[o[0]] + (o[0] == 5 ? " · katmanlarıyla saklanır, sonra açıp devam edersin"
                    : " · " + page.w * big / m + "×" + page.h * big / m
                    + (o[0] == 4 ? " · katmanlar ayrı kalır" : "")));
            preview.setImageBitmap(picture(page, 600, o[3] == 1 && o[0] != 1 && o[0] != 3));
        };
        s.chips(NAMES, i -> { o[0] = i; say.run(); });
        s.chips(sizeNames, i -> { o[1] = i; say.run(); });
        s.chips(new String[]{"Arka planlı", "Şeffaf arka plan (PNG, WebP, PSD)"}, i -> { o[3] = i; say.run(); });
        s.slider("Kalite (JPG, WebP)", 40, 100, o[2], p -> o[2] = p);
        s.into.addView(note);
        for (int k = 0; k < 2; k++) {
            boolean share = k == 1;
            android.widget.TextView b = s.button(share ? "Paylaş" : "Kaydet", !share, () -> save(a, page, o[0], sizes[o[1]], o[2], o[3] == 1, share));
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, s.dp(6), 0, 0);
            s.controls.addView(b, lp);
        }
        say.run();
        s.show();
    }

    private static Bitmap picture(Page page, int size, boolean clear) {
        int[] bg = page.bg;
        if (clear) page.bg = null;
        try {
            return Render.bitmap(page, size);
        } finally {
            page.bg = bg;
        }
    }

    private static void save(MainActivity a, Page page, int format, int size, int quality, boolean clear, boolean share) {
        String name = "DesignLab_" + System.currentTimeMillis() + EXT[format];
        boolean image = format < 3;
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, MIME[format]);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, (image ? "Pictures" : "Download") + "/DesignLab");
        Uri uri = null;
        try {
            uri = a.getContentResolver().insert(image ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    : MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                write(a, page, format, size, quality, clear, out);
            }
        } catch (Exception | OutOfMemoryError e) {
            if (uri != null) a.getContentResolver().delete(uri, null, null);
            a.toast("Kaydedilemedi: daha küçük bir boyut dene");
            return;
        }
        if (share) {
            Intent send = new Intent(Intent.ACTION_SEND).setType(MIME[format]).putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(send, "Paylaş"));
        } else a.toast((image ? "Pictures" : "Download") + "/DesignLab klasörüne kaydedildi");
    }

    private static void write(MainActivity a, Page page, int format, int size, int quality, boolean clear, OutputStream out) throws Exception {
        switch (format) {
            case 0: picture(page, size, clear).compress(Bitmap.CompressFormat.PNG, 100, out); break;
            case 1: {
                Bitmap flat = picture(page, size, false);
                Bitmap white = Bitmap.createBitmap(flat.getWidth(), flat.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(white);
                c.drawColor(Color.WHITE);
                c.drawBitmap(flat, 0, 0, null);
                white.compress(Bitmap.CompressFormat.JPEG, quality, out);
                break;
            }
            case 2: picture(page, size, clear).compress(quality == 100 ? Bitmap.CompressFormat.WEBP_LOSSLESS
                    : Bitmap.CompressFormat.WEBP_LOSSY, quality, out); break;
            case 3: {
                Bitmap flat = picture(page, size, false);
                PdfDocument pdf = new PdfDocument();
                // A4 width in points; the height follows the canvas
                int w = 595, h = Math.round(595f * flat.getHeight() / flat.getWidth());
                PdfDocument.Page sheet = pdf.startPage(new PdfDocument.PageInfo.Builder(w, h, 1).create());
                sheet.getCanvas().drawColor(Color.WHITE);
                sheet.getCanvas().drawBitmap(flat, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
                pdf.finishPage(sheet);
                pdf.writeTo(out);
                pdf.close();
                break;
            }
            case 4: psd(page, size, clear, out); break;
            default: {
                ArrayList<Page> one = new ArrayList<>();
                one.add(page);
                Design.pack(a, one, out);
            }
        }
    }

    private static void psd(Page page, int size, boolean clear, OutputStream out) throws Exception {
        float k = size / (float) Math.max(page.w, page.h);
        Psd.File f = new Psd.File();
        f.w = Math.round(page.w * k);
        f.h = Math.round(page.h * k);
        Bitmap one = Bitmap.createBitmap(f.w, f.h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(one);
        if (page.bg != null && !clear) {
            c.save();
            c.scale(k, k);
            Render.background(c, page.bg, page.w, page.h);
            c.restore();
            Psd.Part p = new Psd.Part();
            p.name = "Arka plan";
            p.w = f.w;
            p.h = f.h;
            p.argb = Fx.pixels(one);
            f.parts.add(p);
        }
        long total = 0;
        int number = 1;
        for (Layer layer : page.layers) {
            one.eraseColor(0);
            Layer plain = layer.copy();                  // blend, opacity and hiding go to the layer's settings
            plain.blend = "Normal";
            plain.opacity = 100;
            plain.visible = true;
            c.save();
            c.scale(k, k);
            Render.layer(c, plain, k);
            c.restore();
            int[] px = Fx.pixels(one);
            int left = f.w, top = f.h, right = 0, bottom = 0;
            for (int y = 0; y < f.h; y++)
                for (int x = 0; x < f.w; x++)
                    if ((px[y * f.w + x] >>> 24) != 0) {
                        left = Math.min(left, x); right = Math.max(right, x + 1);
                        top = Math.min(top, y); bottom = Math.max(bottom, y + 1);
                    }
            if (right <= left) continue;
            Psd.Part p = new Psd.Part();
            p.name = (layer.image != null ? "Resim " : layer.shape.equals("text") ? layer.text.replace('\n', ' ') + " " : "Şekil ") + number++;
            p.left = left;
            p.top = top;
            p.w = right - left;
            p.h = bottom - top;
            p.opacity = Math.round(layer.opacity * 2.55f);
            p.visible = layer.visible;
            p.blend = layer.blend;
            p.argb = new int[p.w * p.h];
            for (int y = 0; y < p.h; y++) System.arraycopy(px, (y + top) * f.w + left, p.argb, y * p.w, p.w);
            total += p.argb.length;
            if (total > 40_000_000L) throw new OutOfMemoryError();
            f.parts.add(p);
        }
        Psd.write(out, f, Fx.pixels(picture(page, size, clear)));
    }
}
