package app.darknes.designlab;

import android.content.Context;
import android.graphics.Bitmap;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Puts an Adobe preset file where the app uses that kind of thing. */
final class Adobe {
    private static String ext(String name) {
        return name == null ? "" : name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    static boolean handles(String name) {
        switch (ext(name)) {
            case "abr": case "csh": case "eps": case "pat": case "grd": case "asl": case "aco": case "ase": return true;
            default: return false;
        }
    }

    static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[65536];
        for (int n; (n = in.read(part)) > 0; ) {
            all.write(part, 0, n);
            if (all.size() > 80_000_000) throw new IOException("Dosya çok büyük");
        }
        return all.toByteArray();
    }

    private static android.content.SharedPreferences done(Context c) { return c.getSharedPreferences("adobe", Context.MODE_PRIVATE); }

    static boolean taken(Context c, String name) { return done(c).getBoolean(name, false); }

    /** Takes the file in and says what came of it. Not for the screen thread. */
    static synchronized String add(Context c, InputStream in, String name) throws IOException {
        String said;
        switch (ext(name)) {
            case "abr": said = Brushes.add(c, in, name) + " fırça eklendi (Çizim › Benim)"; break;
            case "csh": case "eps": Imports.add(c, in, name); said = "Şekiller eklendi (Şekiller › Benim)"; break;
            case "pat": {
                int i = 0;
                String base = name.substring(0, name.lastIndexOf('.')).replace('/', '_');
                if (base.length() > 60) base = base.substring(0, 60);
                for (AdobeRead.Pattern p : AdobeRead.patterns(all(in))) {
                    Bitmap b = Bitmap.createBitmap(p.argb, p.w, p.h, Bitmap.Config.ARGB_8888);
                    File to = new File(Home.textures(c), base + String.format(Locale.ROOT, " %02d.png", ++i));
                    try (FileOutputStream out = new FileOutputStream(to)) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
                }
                said = i + " desen eklendi (Doku › Dokularım)";
                break;
            }
            case "grd": {
                ArrayList<int[]> list = new ArrayList<>();
                for (AdobeRead.Gradient g : AdobeRead.gradients(all(in))) list.add(fill(g.colours, false));
                Ui.keepGradients(c, list);
                said = list.size() + " gradyan eklendi (renklerde Gradyan)";
                break;
            }
            case "asl": {
                List<Map<String, Object>> list = AdobeRead.styles(all(in));
                StyleSheet.addImported(c, list);
                said = list.size() + " stil eklendi (Stil › Stillerim)";
                break;
            }
            case "aco": case "ase": {
                byte[] data = all(in);
                List<Integer> list = ext(name).equals("aco") ? AdobeRead.aco(data) : AdobeRead.ase(data);
                if (list.isEmpty()) throw new IOException("Dosyada renk bulunamadı");
                Ui.keepAll(c, list);
                said = list.size() + " renk eklendi";
                break;
            }
            default: throw new IOException("Bu dosya türü desteklenmiyor");
        }
        done(c).edit().putBoolean(name, true).apply();
        return said;
    }

    /** A fill value: two colours left to right (or top to bottom), or many colours under kind 10 (11 downwards). */
    static int[] fill(int[] colours, boolean down) {
        if (colours.length == 2) return new int[]{colours[0], colours[1], down ? 1 : 0};
        int[] v = new int[colours.length + 1];
        v[0] = colours[0];
        v[1] = colours[1];
        v[2] = down ? 11 : 10;
        System.arraycopy(colours, 2, v, 3, colours.length - 2);
        return v;
    }
}
