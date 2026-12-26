package app.darknes.designlab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Keeps the reason of a crash on the phone and offers it for copying at the next start. Nothing is sent anywhere. */
final class Crash {
    private static boolean watching;

    static void watch(Context c) {
        if (watching) return;
        watching = true;
        File to = new File(c.getFilesDir(), "crash.txt");
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try (PrintWriter out = new PrintWriter(to, "UTF-8")) {
                error.printStackTrace(out);
            } catch (Throwable ignored) {}
            if (before != null) before.uncaughtException(thread, error);
        });
    }

    static void report(Activity a) {
        File file = new File(a.getFilesDir(), "crash.txt");
        if (!file.exists()) return;
        String all;
        try {
            all = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return;
        }
        file.delete();
        if (all.contains("too large") || all.contains("hwui") || all.contains("HardwareRenderer") || all.contains("RenderNode"))
            Settings.box(a).edit().putBoolean("fell", true).apply();
        String text = all.length() > 4000 ? all.substring(0, 4000) : all;
        new AlertDialog.Builder(a).setTitle("Uygulama beklenmedik şekilde kapandı")
                .setMessage(text)
                .setPositiveButton("Kopyala", (d, i) -> ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE))
                        .setPrimaryClip(ClipData.newPlainText("DesignLab hata", text)))
                .setNegativeButton("Kapat", null).show();
    }
}
