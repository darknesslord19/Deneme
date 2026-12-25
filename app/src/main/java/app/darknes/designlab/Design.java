package app.darknes.designlab;

import android.content.Context;
import java.io.*;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** The .design project file (a zip of the saved canvases) and the backup of everything. */
final class Design {
    private static final String[] ROOTS = {"project/", "projects/", "looks/"};

    static void pack(Context c, ArrayList<Page> pages, OutputStream out) throws IOException {
        File dir = new File(c.getCacheDir(), "pack");
        delete(dir);
        Store.saveTo(dir, pages);
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            File[] files = dir.listFiles();
            if (files == null) throw new IOException("boş");
            for (File f : files) entry(zip, f, f.getName());
        } finally {
            delete(dir);
        }
    }

    static ArrayList<Page> unpack(Context c, InputStream in) throws IOException {
        File dir = new File(c.getCacheDir(), "unpack");
        delete(dir);
        dir.mkdirs();
        extract(in, dir, false);
        ArrayList<Page> pages = Store.loadFrom(dir);
        delete(dir);
        if (pages.isEmpty()) throw new IOException("Proje dosyası değil");
        return pages;
    }

    static void backup(Context c, OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String root : ROOTS) add(zip, new File(c.getFilesDir(), root), root);
        }
    }

    /** Projects and saved looks come back; the open canvases of the backup arrive as a project of their own. */
    static int restore(Context c, InputStream in) throws IOException {
        File dir = new File(c.getCacheDir(), "restore");
        delete(dir);
        dir.mkdirs();
        extract(in, dir, true);
        int found = 0;
        File[] projects = new File(dir, "projects").listFiles();
        if (projects != null) for (File p : projects) found += move(p, new File(c.getFilesDir(), "projects/" + p.getName()));
        File[] looks = new File(dir, "looks").listFiles();
        if (looks != null) for (File p : looks) found += move(p, new File(c.getFilesDir(), "looks/" + p.getName()));
        found += move(new File(dir, "project"), new File(c.getFilesDir(), "projects/Yedekteki çalışma"));
        delete(dir);
        return found;
    }

    private static int move(File from, File to) {
        if (!new File(from, "project.json").exists()) return 0;
        String name = to.getName();
        for (int i = 2; to.exists(); i++) to = new File(to.getParentFile(), name + " " + i);
        to.getParentFile().mkdirs();
        return from.renameTo(to) ? 1 : 0;
    }

    private static void extract(InputStream in, File dir, boolean folders) throws IOException {
        String base = dir.getCanonicalPath() + File.separator;
        long total = 0;
        byte[] buffer = new byte[65536];
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry e;
            int count = 0;
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName();
                if (e.isDirectory()) continue;
                File f = new File(dir, name);
                // a file made elsewhere must not write outside its folder
                if (!f.getCanonicalPath().startsWith(base) || (!folders && name.contains("/")) || ++count > 5000)
                    throw new IOException("Dosya güvenli değil");
                f.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(f)) {
                    for (int n; (n = zip.read(buffer)) > 0; ) {
                        total += n;
                        if (total > 1_500_000_000L) throw new IOException("Dosya çok büyük");
                        out.write(buffer, 0, n);
                    }
                }
            }
        }
    }

    private static void add(ZipOutputStream zip, File f, String path) throws IOException {
        File[] files = f.listFiles();
        if (files == null) return;
        for (File x : files)
            if (x.isDirectory()) add(zip, x, path + x.getName() + "/");
            else entry(zip, x, path + x.getName());
    }

    private static void entry(ZipOutputStream zip, File f, String name) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        byte[] buffer = new byte[65536];
        try (InputStream in = new FileInputStream(f)) {
            for (int n; (n = in.read(buffer)) > 0; ) zip.write(buffer, 0, n);
        }
        zip.closeEntry();
    }

    static void delete(File f) {
        File[] files = f.listFiles();
        if (files != null) for (File x : files) delete(x);
        f.delete();
    }
}
