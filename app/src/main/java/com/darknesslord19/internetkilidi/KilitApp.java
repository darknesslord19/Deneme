package com.darknesslord19.internetkilidi;

import android.app.Application;

public class KilitApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            Diag.crash(this, error);
            if (system != null) system.uncaughtException(thread, error);
        });
        Diag.note(this, "uygulama süreci başladı");
    }
}
