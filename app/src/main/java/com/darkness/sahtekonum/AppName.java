package com.darkness.sahtekonum;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** Ana ekrandaki adi, onceden tanimli activity-alias'lar arasinda degistirir. */
final class AppName {
    static final String[] NAMES = {"Sahte Konum", "GeoPilot", "Dark Konum", "Konum Pro"};

    static int index(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE).getInt("name", 0);
    }

    static String current(Context c) { return NAMES[index(c)]; }

    static void set(Context c, int chosen) {
        // Once yenisi acilir; boylece uygulama hicbir an simgesiz kalmaz
        toggle(c, chosen, PackageManager.COMPONENT_ENABLED_STATE_ENABLED);
        for (int i = 0; i < NAMES.length; i++) {
            if (i != chosen) toggle(c, i, PackageManager.COMPONENT_ENABLED_STATE_DISABLED);
        }
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putInt("name", chosen).apply();
    }

    private static void toggle(Context c, int i, int state) {
        c.getPackageManager().setComponentEnabledSetting(
                new ComponentName(c, c.getPackageName() + ".Name" + i), state, PackageManager.DONT_KILL_APP);
    }
}
