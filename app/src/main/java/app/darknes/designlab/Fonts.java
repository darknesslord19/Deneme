package app.darknes.designlab;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The user's own .ttf/.otf files: imported one by one or read from a chosen folder, kept inside the app. */
final class Fonts {
    static final String PREFIX = "file:";
    /** Only the lately used faces are held, so a folder of thousands does not fill the memory. */
    private static final Map<String, Typeface> loaded = Collections.synchronizedMap(new LinkedHashMap<String, Typeface>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Typeface> eldest) { return size() > 120; }
    });
    static File dir;
    static final String ASSET = "asset:";
    private static android.content.res.AssetManager assets;

    static void init(Context c) {
        assets = c.getAssets();
        dir = new File(c.getFilesDir(), "fontfiles");
        dir.mkdirs();
    }

    static List<String> names() {
        ArrayList<String> out = new ArrayList<>();
        String[] all = dir.list();
        if (all != null) for (String s : all) if (isFont(s)) out.add(s);
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    /** Fonts that come with the app, by file name. */
    static List<String> builtIn() {
        ArrayList<String> out = new ArrayList<>();
        try {
            for (String s : assets.list("fonts")) if (isFont(s)) out.add(s);
        } catch (java.io.IOException ignored) {}
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    /** The file name a font out of a project is kept under: the same bytes always give the same name. */
    static String kept(String name, byte[] bytes) {
        String end = bytes.length > 4 && bytes[0] == 'O' && bytes[1] == 'T' ? ".otf" : ".ttf";
        return name.replace('/', '_') + " " + Integer.toHexString(java.util.Arrays.hashCode(bytes)) + end;
    }

    /** Keeps a font that came inside a project; false when it is not a readable font. */
    static boolean keep(String name, byte[] bytes) {
        if (bytes.length > 40_000_000) return false;
        File to = new File(dir, kept(name, bytes));
        if (to.exists()) return true;
        File part = new File(to.getPath() + ".part");
        try (OutputStream out = new FileOutputStream(part)) {
            out.write(bytes);
        } catch (Exception e) {
            part.delete();
            return false;
        }
        if (!readable(part) || !part.renameTo(to)) { part.delete(); return false; }
        return true;
    }

    static String key(String file) { return PREFIX + file; }

    static String label(String file) { return file.substring(0, file.lastIndexOf('.')); }

    static Typeface face(String font, boolean bold) {
        int style = bold ? Typeface.BOLD : Typeface.NORMAL;
        if (font.startsWith(ASSET)) {
            Typeface a = loaded.get(font);
            if (a == null) {
                try {                                   // variable files start thin unless told the weight
                    a = new Typeface.Builder(assets, "fonts/" + font.substring(ASSET.length())).setFontVariationSettings("'wght' 400").build();
                } catch (RuntimeException e) { a = null; }
                if (a == null) a = Typeface.DEFAULT;
                loaded.put(font, a);
            }
            return Typeface.create(a, style);
        }
        if (!font.startsWith(PREFIX)) return Typeface.create(font, style);
        Typeface t = loaded.get(font);
        if (t == null) {
            try { t = Typeface.createFromFile(new File(dir, font.substring(PREFIX.length()))); }
            catch (RuntimeException e) { t = Typeface.DEFAULT; }
            loaded.put(font, t);
        }
        return Typeface.create(t, style);
    }

    static boolean isFont(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return n.endsWith(".ttf") || n.endsWith(".otf");
    }

    /** Copies one file in; false when it is not a readable font. */
    static boolean add(Context c, Uri uri, String name) {
        if (name == null) {
            try (Cursor q = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (q != null && q.moveToFirst()) name = q.getString(0);
            } catch (Exception ignored) {}
        }
        if (!isFont(name)) return false;
        name = name.replace('/', '_');
        File to = new File(dir, name + ".part");     // listed only once it is whole and readable
        try (InputStream in = c.getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[16384];
            long all = 0;
            for (int n; (n = in.read(buf)) > 0; ) {
                all += n;
                if (all > 40_000_000) throw new Exception("too large");
                out.write(buf, 0, n);
            }
        } catch (Exception e) {
            to.delete();
            return false;
        }
        if (!readable(to) || !to.renameTo(new File(dir, name))) { to.delete(); return false; }
        loaded.remove(key(name));
        return true;
    }

    /** A real TrueType or OpenType file that the phone can open; anything else must not reach the lists. */
    private static boolean readable(File f) {
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(f))) {
            int sign = in.readInt();
            if (sign != 0x00010000 && sign != 0x4F54544F && sign != 0x74727565 && sign != 0x74746366) return false;
            Typeface t = new Typeface.Builder(f).build();
            return t != null;
        } catch (Exception | OutOfMemoryError e) {
            return false;
        }
    }

    static Uri folder(Context c) {
        String s = c.getSharedPreferences("fontfolder", Context.MODE_PRIVATE).getString("uri", null);
        return s == null ? null : Uri.parse(s);
    }

    static void setFolder(Context c, Uri tree) {
        c.getSharedPreferences("fontfolder", Context.MODE_PRIVATE).edit().putString("uri", tree.toString()).apply();
    }

    /** Takes in the fonts of the chosen folder that are not here yet. Returns how many were new. */
    static synchronized int scan(Context c) {
        Uri tree = folder(c);
        if (tree == null) return 0;
        int added = 0;
        try {
            Uri list = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
            try (Cursor q = c.getContentResolver().query(list, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                while (q != null && q.moveToNext()) {
                    String name = q.getString(1);
                    if (isFont(name) && !new File(dir, name.replace('/', '_')).exists()
                            && add(c, DocumentsContract.buildDocumentUriUsingTree(tree, q.getString(0)), name)) added++;
                }
            }
        } catch (Exception ignored) {}                 // folder gone or access withdrawn
        return added;
    }
}
