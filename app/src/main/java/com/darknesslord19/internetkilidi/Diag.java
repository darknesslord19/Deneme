package com.darknesslord19.internetkilidi;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Tanı kayıtları yalnızca telefonda tutulur; kullanıcı isterse kopyalar. */
final class Diag {
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("tani", Context.MODE_PRIVATE);
    }

    private static String time(long t) {
        return new SimpleDateFormat("dd.MM HH:mm:ss", Locale.ROOT).format(new Date(t));
    }

    /** Servis yaşam döngüsü: son 25 satır. */
    static synchronized void note(Context c, String text) {
        String[] old = sp(c).getString("gunluk", "").split("\n");
        StringBuilder s = new StringBuilder();
        for (int i = Math.max(0, old.length - 24); i < old.length; i++) {
            if (!old[i].isEmpty()) s.append(old[i]).append('\n');
        }
        s.append(time(System.currentTimeMillis())).append(' ').append(text).append('\n');
        sp(c).edit().putString("gunluk", s.toString()).commit();
    }

    static void crash(Context c, Throwable error) {
        String trace = Log.getStackTraceString(error);
        sp(c).edit().putString("cokme", time(System.currentTimeMillis()) + "\n"
                + trace.substring(0, Math.min(trace.length(), 3000))).commit();
    }

    static String report(Context c) {
        StringBuilder s = new StringBuilder();
        try {
            s.append("Sürüm: ").append(c.getPackageManager()
                    .getPackageInfo(c.getPackageName(), 0).versionName);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            s.append("Sürüm: ?");
        }
        s.append("\nTelefon: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" / Android ").append(Build.VERSION.RELEASE)
                .append("\nAyarda hizmet açık: ").append(Lock.serviceOn(c) ? "evet" : "hayır")
                .append("\nServis bağlı: ").append(RedirectService.connected() ? "evet" : "hayır")
                .append("\nSon olay: ").append(Lock.lastEvent(c))
                .append("\n\nSERVİS GÜNLÜĞÜ\n").append(sp(c).getString("gunluk", "kayıt yok"))
                .append("\nUYGULAMA KAPANMA NEDENLERİ\n");
        if (Build.VERSION.SDK_INT >= 30) {
            for (ApplicationExitInfo x : c.getSystemService(ActivityManager.class)
                    .getHistoricalProcessExitReasons(c.getPackageName(), 0, 6)) {
                s.append(time(x.getTimestamp())).append(" neden=").append(x.getReason())
                        .append(" durum=").append(x.getStatus())
                        .append(' ').append(x.getDescription()).append('\n');
            }
        } else {
            s.append("Android 11 altında okunamıyor\n");
        }
        s.append("\nSON ÇÖKME\n").append(sp(c).getString("cokme", "kayıt yok"));
        return s.toString();
    }
}
