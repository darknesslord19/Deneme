package com.darknesslord19.internetkilidi;

import android.app.Application;

public class KilitApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                Diag.crash(this, error);
                String trace = android.util.Log.getStackTraceString(error);
                Diag.error(this, "İnternet Kilidi çöktü", trace.substring(0, Math.min(trace.length(), 1200)));
            } catch (RuntimeException secondary) {
                android.util.Log.e("InternetKilidi", "Çökme kaydedilemedi", secondary);
            }
            if (system != null) system.uncaughtException(thread, error);
        });
        Diag.note(this, "uygulama süreci başladı");
    }
}
