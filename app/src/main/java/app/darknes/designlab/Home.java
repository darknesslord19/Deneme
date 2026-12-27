package app.darknes.designlab;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The app's own "DesignLab" folder on the phone, chosen once by the user: fonts, brushes and textures dropped
 * there are taken in, edited pictures and projects are written there.
 */
final class Home {
    static final String FONTS = "Fontlar", BRUSHES = "Fırçalar", TEXTURES = "Dokular", SHAPES = "Şekiller", ADOBE = "Adobe", PICTURES = "Resimler", PROJECTS = "Projeler", CHARACTERS = "Karakterler";

    private static SharedPreferences box(Context c) { return c.getSharedPreferences("home", Context.MODE_PRIVATE); }

    static boolean ready(Context c) { return box(c).getString("tree", null) != null; }

    /** Remembers the chosen folder and makes DesignLab and its five folders in it. */
    static boolean set(Context c, Uri tree) {
        try {
            ContentResolver r = c.getContentResolver();
            r.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            String id = DocumentsContract.getTreeDocumentId(tree);
            Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, id);
            if (!id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1).equalsIgnoreCase("DesignLab"))
                root = folder(r, root, "DesignLab");
            for (String name : new String[]{FONTS, BRUSHES, TEXTURES, SHAPES, ADOBE, PICTURES, PROJECTS, CHARACTERS}) folder(r, root, name);
            box(c).edit().putString("tree", tree.toString()).putString("root", DocumentsContract.getDocumentId(root)).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** name → document id of what a folder holds. */
    private static Map<String, String> list(ContentResolver r, Uri parent) {
        Map<String, String> out = new LinkedHashMap<>();
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(parent, DocumentsContract.getDocumentId(parent));
        try (Cursor q = r.query(children, new String[]{Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            while (q != null && q.moveToNext()) out.put(q.getString(1), q.getString(0));
        }
        return out;
    }

    private static Uri folder(ContentResolver r, Uri parent, String name) throws Exception {
        String id = list(r, parent).get(name);
        if (id != null) return DocumentsContract.buildDocumentUriUsingTree(parent, id);
        Uri made = DocumentsContract.createDocument(r, parent, Document.MIME_TYPE_DIR, name);
        if (made == null) throw new Exception(name);
        return made;
    }

    private static Uri sub(Context c, String name) throws Exception {
        Uri tree = Uri.parse(box(c).getString("tree", ""));
        Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, box(c).getString("root", ""));
        return folder(c.getContentResolver(), root, name);
    }

    /** A new file in one of the folders, or null when the folder is gone. */
    static Uri create(Context c, String where, String name, String mime) {
        if (!ready(c)) return null;
        try {
            return DocumentsContract.createDocument(c.getContentResolver(), sub(c, where), mime, name);
        } catch (Exception e) {
            return null;
        }
    }

    /** Writes a project as Projeler/name.design, replacing the one of the same name. */
    static void keepProject(Context c, String name, java.util.ArrayList<Page> pages) {
        if (!ready(c)) return;
        try {
            ContentResolver r = c.getContentResolver();
            Uri dir = sub(c, PROJECTS);
            String id = list(r, dir).get(name + ".design");
            Uri file = id != null ? DocumentsContract.buildDocumentUriUsingTree(dir, id)
                    : DocumentsContract.createDocument(r, dir, "application/octet-stream", name + ".design");
            try (OutputStream out = r.openOutputStream(file, "wt")) {
                Design.pack(c, pages, out);
            }
        } catch (Exception ignored) {}               // the copy inside the app is kept either way
    }

    private static SharedPreferences seen(Context c) { return c.getSharedPreferences("home_characters", Context.MODE_PRIVATE); }

    /** A copy of a character brought in from the gallery, into Karakterler/category. */
    static void keepCharacter(Context c, File picture) {
        if (!ready(c)) return;
        try {
            ContentResolver r = c.getContentResolver();
            String category = picture.getParentFile().getName(), name = picture.getName();
            Uri dir = folder(r, sub(c, CHARACTERS), category);
            if (list(r, dir).containsKey(name)) return;
            seen(c).edit().putBoolean(category + "/" + name, true).apply();      // ours: not to be taken in again
            String type = name.endsWith(".png") ? "image/png" : name.endsWith(".webp") ? "image/webp" : "image/jpeg";
            Uri file = DocumentsContract.createDocument(r, dir, type, name);
            try (InputStream in = new java.io.FileInputStream(picture); OutputStream out = r.openOutputStream(file)) {
                byte[] part = new byte[65536];
                for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
            }
        } catch (Exception ignored) {}                    // the copy inside the app is kept either way
    }

    /** Pictures dropped into Karakterler (general) or into one of its sub-folders (that category). Each is taken once. */
    private static synchronized int characters(Context c, ContentResolver r, Uri dir, String category) {
        int added = 0;
        for (Map.Entry<String, String> e : list(r, dir).entrySet()) {
            String name = e.getKey();
            Uri item = DocumentsContract.buildDocumentUriUsingTree(dir, e.getValue());
            if (Characters.isPicture(name)) {
                String key = (category == null ? "" : category) + "/" + name;
                if (seen(c).getBoolean(key, false)) continue;
                try (InputStream in = r.openInputStream(item)) {
                    String to = category == null ? "Genel" : category;
                    if (Characters.take(c, to, name, in) != null) {
                        Characters.addCategory(c, to);
                        seen(c).edit().putBoolean(key, true).apply();
                        added++;
                    }
                } catch (Exception | OutOfMemoryError bad) { /* that file is skipped */ }
            } else if (category == null && Document.MIME_TYPE_DIR.equals(r.getType(item))) {
                String folder = Characters.safe(name);
                if (!folder.isEmpty()) added += characters(c, r, item, folder);
            }
        }
        return added;
    }

    static File textures(Context c) {
        File d = new File(c.getFilesDir(), "textures");
        d.mkdirs();
        return d;
    }

    /** Takes in what is new in the fonts, brushes and textures folders. Returns how many. Not for the screen thread. */
    static synchronized int sync(Context c) {
        if (!ready(c)) return 0;
        int added = 0;
        ContentResolver r = c.getContentResolver();
        for (String where : new String[]{FONTS, BRUSHES, TEXTURES, SHAPES, ADOBE}) {
            try {
                Uri dir = sub(c, where);
                for (Map.Entry<String, String> e : list(r, dir).entrySet()) {
                    String name = e.getKey().replace('/', '_');
                    Uri file = DocumentsContract.buildDocumentUriUsingTree(dir, e.getValue());
                    try {
                        // presets the app reads, whichever of these folders they were put in
                        if (!where.equals(FONTS) && Adobe.handles(name) && !name.toLowerCase(java.util.Locale.ROOT).endsWith(".abr")
                                && !Imports.is(name)) {
                            if (!Adobe.taken(c, name))
                                try (InputStream in = r.openInputStream(file)) { Adobe.add(c, in, name); added++; }
                            continue;
                        }
                        if (where.equals(ADOBE)) {
                            if (Imports.is(name) && !Imports.has(c, name))
                                try (InputStream in = r.openInputStream(file)) { Imports.add(c, in, name); added++; }
                            else if (Adobe.handles(name) && !Imports.is(name) && !Brushes.has(c, name))
                                try (InputStream in = r.openInputStream(file)) { added += Brushes.add(c, in, name); }
                        } else if (where.equals(FONTS)) {
                            if (Fonts.isFont(name) && !new File(Fonts.dir, name).exists() && Fonts.add(c, file, name)) added++;
                        } else if (where.equals(BRUSHES)) {
                            if (Brushes.isBrush(name) && !Brushes.has(c, name))
                                try (InputStream in = r.openInputStream(file)) { added += Brushes.add(c, in, name); }
                        } else if (where.equals(SHAPES)) {
                            if (Imports.is(name) && !Imports.has(c, name))
                                try (InputStream in = r.openInputStream(file)) { Imports.add(c, in, name); added++; }
                        } else {
                            File to = new File(textures(c), name);
                            if (name.matches("(?i).+\\.(png|jpe?g|webp)") && !to.exists()) {
                                try (InputStream in = r.openInputStream(file); OutputStream out = new FileOutputStream(to)) {
                                    byte[] part = new byte[65536];
                                    for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
                                }
                                added++;
                            }
                        }
                    } catch (Exception | OutOfMemoryError bad) { /* that file is skipped */ }
                }
            } catch (Exception ignored) {}
        }
        try {
            added += characters(c, r, sub(c, CHARACTERS), null);
        } catch (Exception ignored) {}
        return added;
    }
}
