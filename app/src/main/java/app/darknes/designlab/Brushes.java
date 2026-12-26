package app.darknes.designlab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The user's brush tips, from .abr files or pictures, kept inside the app as their coverage. */
final class Brushes {
    private static final int SIDE = 1200;                 // longest side a tip is kept at
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(24 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "brushes");
        d.mkdirs();
        return d;
    }

    static List<String> names(Context c) {
        ArrayList<String> out = new ArrayList<>();
        String[] all = dir(c).list();
        if (all != null) for (String s : all) if (s.endsWith(".png")) out.add(s);
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    static String label(String name) { return name.substring(0, name.length() - 4); }

    private static String base(String file) {
        String n = file.replaceAll("[\\\\/:*?\"<>|]", " ");
        int dot = n.lastIndexOf('.');
        n = (dot > 0 ? n.substring(0, dot) : n).trim();
        return n.length() > 60 ? n.substring(0, 60) : n;
    }

    /** True when tips of this file are already here. */
    static boolean has(Context c, String file) {
        return new File(dir(c), base(file) + " 01.png").exists() || new File(dir(c), base(file) + ".png").exists();
    }

    static boolean isBrush(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return n.endsWith(".abr") || n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp");
    }

    /** Takes the tips of an .abr file, or one picture, as brushes. Returns how many. */
    static int add(Context c, InputStream in, String file) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[65536];
        for (int n; (n = in.read(part)) > 0; ) {
            all.write(part, 0, n);
            if (all.size() > 80_000_000) throw new IOException("Fırça dosyası çok büyük");
        }
        byte[] data = all.toByteArray();
        if (file.toLowerCase(Locale.ROOT).endsWith(".abr")) {
            int i = 0;
            for (Abr.Tip t : Abr.read(data)) {
                int[] px = new int[t.w * t.h];
                for (int k = 0; k < px.length; k++) px[k] = (t.a[k] & 255) << 24;
                Bitmap b = Bitmap.createBitmap(px, t.w, t.h, Bitmap.Config.ARGB_8888);
                save(c, b, base(file) + String.format(Locale.ROOT, " %02d", ++i));
            }
            return i;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        o.inJustDecodeBounds = false;
        o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / SIDE);
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) throw new IOException("Resim okunamadı");
        // a picture without transparency works like a Photoshop one: dark paints, white does not
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        boolean clear = false;
        for (int v : px) if ((v >>> 24) < 250) { clear = true; break; }
        for (int i = 0; i < px.length; i++) {
            int v = px[i];
            int a = clear ? v >>> 24 : 255 - (Color.red(v) * 3 + Color.green(v) * 6 + Color.blue(v)) / 10;
            px[i] = a << 24;
        }
        save(c, Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), base(file));
        return 1;
    }

    private static void save(Context c, Bitmap b, String name) throws IOException {
        float k = Math.min(1, SIDE / (float) Math.max(b.getWidth(), b.getHeight()));
        if (k < 1) b = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        try (FileOutputStream out = new FileOutputStream(new File(dir(c), name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        CACHE.remove(name + ".png");
    }

    static void remove(Context c, String name) {
        new File(dir(c), name).delete();
        CACHE.remove(name);
    }

    /** The coverage alone, so it takes the paint colour when drawn. */
    static Bitmap tip(Context c, String name) {
        Bitmap hit = CACHE.get(name);
        if (hit != null) return hit;
        Bitmap b = BitmapFactory.decodeFile(new File(dir(c), name).getPath());
        if (b == null) return null;
        Bitmap a = b.extractAlpha();
        CACHE.put(name, a);
        return a;
    }
}
