package app.darknes.designlab;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.OutputStream;
import java.util.ArrayList;

/** Saving and sharing in every format. */
final class Export {
    static final String[] NAMES = {"PNG", "JPG", "WebP", "GIF", "SVG", "PDF", "PSD", "Proje"};
    private static final String[] ABOUT = {"Şeffaf", "Fotoğraf", "Küçük boyut", "Hareketli", "Vektör", "Baskı", "Katmanlı", ".design"};
    private static final String[] MARKS = {"image-outline", "camera-outline", "web", "animation-play-outline", "vector-curve",
            "file-pdf-box", "layers", "folder-zip"};
    private static final String[] EXT = {".png", ".jpg", ".webp", ".gif", ".svg", ".pdf", ".psd", ".design"};
    private static final String[] MIME = {"image/png", "image/jpeg", "image/webp", "image/gif", "image/svg+xml", "application/pdf",
            "image/vnd.adobe.photoshop", "application/octet-stream"};
    private static final int PNG = 0, JPG = 1, WEBP = 2, GIF = 3, SVG = 4, PDF = 5, PSD = 6;
    private static final String[] MOTION = {"Tek kare", "Katmanlar sırayla", "Tuvaller kare kare"};

    interface Writer { void write(OutputStream out) throws Exception; }

    static void open(MainActivity a) {
        Screen s = new Screen(a, "export", "Kaydet ve Paylaş");
        s.noDone();
        s.fullList();
        Page page = a.current();
        int[] o = {Settings.format(a), 1, 92, 0, 0};            // format, size, quality, transparent, gif motion
        int[] sizes = {Math.max(page.w, page.h), 2160, 4096};
        String[] sizeNames = {"Tuval", "Büyük", "En büyük"};

        LinearLayout all = s.column();
        ScrollView sv = new ScrollView(a);
        LinearLayout in = s.column();
        in.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(12));
        sv.addView(in);
        ImageView preview = new ImageView(a);
        preview.setBackground(s.round(android.graphics.Color.WHITE, 22));
        preview.setPadding(s.dp(12), s.dp(12), s.dp(12), s.dp(12));
        in.addView(preview, -1, s.dp(190));
        in.addView(label(s, "Biçim"));
        LinearLayout[] tiles = new LinearLayout[NAMES.length];
        TextView[] size = new TextView[3];
        TextView note = s.text("", 12);
        LinearLayout motion = s.column();
        Switch clear = new Switch(a);
        clear.setText("Şeffaf arka plan");
        clear.setPadding(s.dp(14), s.dp(12), s.dp(14), s.dp(12));
        clear.setBackground(Ui.border(a, android.graphics.Color.WHITE, 16));
        View quality = Ui.slider(a, "Kalite", 40, 100, o[2], p -> o[2] = p);
        Runnable say = () -> {
            for (int i = 0; i < tiles.length; i++) tiles[i].setBackground(back(a, i == o[0]));
            for (int i = 0; i < 3; i++) size[i].setBackground(back(a, i == o[1]));
            boolean see = o[0] == PNG || o[0] == WEBP || o[0] == PSD || o[0] == SVG;
            clear.setEnabled(see);
            clear.setAlpha(see ? 1 : .4f);
            quality.setVisibility(o[0] == JPG || o[0] == WEBP ? View.VISIBLE : View.GONE);
            motion.setVisibility(o[0] == GIF ? View.VISIBLE : View.GONE);
            int big = o[0] == GIF ? Math.min(720, sizes[o[1]]) : sizes[o[1]], m = Math.max(page.w, page.h);
            note.setText(o[0] == 7 ? "Katmanlarıyla saklanır; sonra açıp devam edersin."
                    : page.w * big / m + " × " + page.h * big / m
                    + (o[0] == GIF ? " · 256 renk, en çok 720 px" : o[0] == SVG ? " · fotoğraflar ve efektli katmanlar resim olarak gömülür"
                    : o[0] == PSD ? " · katmanlar ayrı kalır" : ""));
            preview.setImageBitmap(picture(page, 600, o[3] == 1 && see));
        };
        for (int row = 0; row < 2; row++) {
            LinearLayout r = s.row();
            for (int c = 0; c < 4; c++) {
                int i = row * 4 + c;
                LinearLayout t = s.column();
                t.setGravity(Gravity.CENTER_HORIZONTAL);
                t.setPadding(0, s.dp(10), 0, s.dp(6));
                t.addView(Icons.view(a, MARKS[i], Ui.INK), s.dp(26), s.dp(26));
                TextView name = s.text(NAMES[i], 13);
                name.setGravity(Gravity.CENTER);
                t.addView(name, -1, -2);
                TextView about = s.text(ABOUT[i], 10);
                about.setGravity(Gravity.CENTER);
                about.setAlpha(.6f);
                t.addView(about, -1, -2);
                t.setOnClickListener(v -> { o[0] = i; say.run(); });
                tiles[i] = t;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
                p.setMargins(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
                r.addView(t, p);
            }
            in.addView(r);
        }
        in.addView(label(s, "Boyut"));
        LinearLayout r = s.row();
        for (int i = 0; i < 3; i++) {
            final int k = i;
            size[i] = s.text(sizeNames[i] + "\n" + sizes[i] + " px", 12);
            size[i].setGravity(Gravity.CENTER);
            size[i].setOnClickListener(v -> { o[1] = k; say.run(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, s.dp(50), 1);
            p.setMargins(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            r.addView(size[i], p);
        }
        in.addView(r);
        for (int i = 0; i < MOTION.length; i++) {
            final int k = i;
            RadioButton b = new RadioButton(a);
            b.setText(MOTION[i]);
            b.setId(View.generateViewId());
            b.setChecked(i == 0);
            b.setOnClickListener(v -> {
                o[4] = k;
                for (int j = 0; j < motion.getChildCount(); j++) ((RadioButton) motion.getChildAt(j)).setChecked(j == k);
            });
            motion.addView(b);
        }
        in.addView(motion);
        clear.setOnCheckedChangeListener((v, c) -> { o[3] = c ? 1 : 0; say.run(); });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(s.dp(3), s.dp(8), s.dp(3), s.dp(8));
        in.addView(clear, cp);
        in.addView(quality);
        in.addView(note);
        all.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout foot = s.row();
        foot.setBackground(Ui.sheet(a, false));
        foot.setPadding(s.dp(14), s.dp(12), s.dp(14), s.dp(12));
        for (int i = 0; i < 2; i++) {
            boolean share = i == 0;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(i == 0 ? 0 : s.dp(8), 0, 0, 0);
            foot.addView(s.button(share ? "Paylaş" : "Kaydet", !share,
                    () -> save(a, page, o[0], sizes[o[1]], o[2], o[3] == 1, o[4], share)), p);
        }
        all.addView(foot);
        s.work.addView(all);
        say.run();
        s.show();
    }

    private static TextView label(Screen s, String text) {
        TextView t = s.text(text, 13);
        t.setPadding(s.dp(3), s.dp(10), 0, s.dp(4));
        return t;
    }

    private static android.graphics.drawable.Drawable back(MainActivity a, boolean on) {
        android.graphics.drawable.GradientDrawable g = Ui.round(a, on ? Ui.LIGHT : android.graphics.Color.WHITE, 16);
        g.setStroke(Ui.dp(a, on ? 2 : 1), on ? Ui.GREEN : Ui.LINE);
        return g;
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

    private static void save(MainActivity a, Page page, int format, int size, int quality, boolean clear, int motion, boolean share) {
        Uri uri = put(a, "DesignLab_" + System.currentTimeMillis() + EXT[format], MIME[format],
                out -> write(a, page, format, size, quality, clear, motion, out), !share);
        if (uri != null && share) {
            Intent send = new Intent(Intent.ACTION_SEND).setType(MIME[format]).putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(send, "Paylaş"));
        }
    }

    static Uri put(MainActivity a, String name, String mime, Writer writer) { return put(a, name, mime, writer, true); }

    /** Pictures go to Pictures/DesignLab, everything else to Download/DesignLab. */
    private static Uri put(MainActivity a, String name, String mime, Writer writer, boolean tell) {
        boolean image = mime.equals("image/png") || mime.equals("image/jpeg") || mime.equals("image/webp") || mime.equals("image/gif");
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, (image ? "Pictures" : "Download") + "/DesignLab");
        String where = image ? Home.PICTURES : Home.PROJECTS;
        boolean home = image || name.endsWith(".design") || name.endsWith(".psd");
        Uri uri = home ? Home.create(a, where, name, mime) : null;
        boolean own = uri != null;                       // inside the DesignLab folder
        try {
            if (!own) uri = a.getContentResolver().insert(image ? MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    : MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
                writer.write(out);
            }
        } catch (Exception | OutOfMemoryError e) {
            if (uri != null) try {
                if (own) android.provider.DocumentsContract.deleteDocument(a.getContentResolver(), uri);
                else a.getContentResolver().delete(uri, null, null);
            } catch (Exception ignored) {}
            a.toast("Kaydedilemedi: daha küçük bir boyut dene");
            return null;
        }
        if (tell) a.toast((own ? "DesignLab/" + where : (image ? "Pictures" : "Download") + "/DesignLab") + " klasörüne kaydedildi");
        return uri;
    }

    private static void write(MainActivity a, Page page, int format, int size, int quality, boolean clear, int motion, OutputStream out) throws Exception {
        switch (format) {
            case PNG: picture(page, size, clear).compress(Bitmap.CompressFormat.PNG, 100, out); break;
            case JPG: onWhite(picture(page, size, false)).compress(Bitmap.CompressFormat.JPEG, quality, out); break;
            case WEBP: picture(page, size, clear).compress(quality == 100 ? Bitmap.CompressFormat.WEBP_LOSSLESS
                    : Bitmap.CompressFormat.WEBP_LOSSY, quality, out); break;
            case GIF: gif(a, page, Math.min(720, size), motion, out); break;
            case SVG: out.write(Svg.of(page, size, clear).getBytes("UTF-8")); break;
            case PDF: {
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
            case PSD: psd(page, size, clear, out); break;
            default: {
                ArrayList<Page> one = new ArrayList<>();
                one.add(page);
                Design.pack(a, one, out);
            }
        }
    }

    private static Bitmap onWhite(Bitmap flat) {
        Bitmap white = Bitmap.createBitmap(flat.getWidth(), flat.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(white);
        c.drawColor(Color.WHITE);
        c.drawBitmap(flat, 0, 0, null);
        return white;
    }

    /** One still, the layers appearing one after another, or one frame per canvas. */
    private static void gif(MainActivity a, Page page, int size, int motion, OutputStream out) throws Exception {
        Bitmap first = onWhite(picture(page, size, false));
        int w = first.getWidth(), h = first.getHeight();
        GifEncoder gif = new GifEncoder(out, w, h);
        int[] px = new int[w * h];
        if (motion == 1 && !page.layers.isEmpty()) {
            Page step = new Page();
            step.w = page.w;
            step.h = page.h;
            step.bg = page.bg;
            int count = Math.min(page.layers.size(), 60);
            for (int i = 0; i <= count; i++) {
                if (i > 0) step.layers.add(page.layers.get(i - 1));
                if (i == count) for (int j = count; j < page.layers.size(); j++) step.layers.add(page.layers.get(j));
                onWhite(Render.bitmap(step, size)).getPixels(px, 0, w, 0, 0, w, h);
                gif.frame(px, i == count ? 1600 : 450);
            }
        } else if (motion == 2) {
            for (Page other : a.allPages()) {
                Bitmap one = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(one);
                c.drawColor(Color.WHITE);
                Bitmap drawn = Render.bitmap(other, size);
                float k = Math.min(w / (float) drawn.getWidth(), h / (float) drawn.getHeight());
                float dw = drawn.getWidth() * k, dh = drawn.getHeight() * k;
                c.drawBitmap(drawn, null, new RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
                one.getPixels(px, 0, w, 0, 0, w, h);
                gif.frame(px, 800);
            }
        } else {
            first.getPixels(px, 0, w, 0, 0, w, h);
            gif.frame(px, 1000);
        }
        gif.finish();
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
