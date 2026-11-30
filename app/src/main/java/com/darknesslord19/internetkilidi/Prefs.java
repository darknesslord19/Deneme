package com.darknesslord19.internetkilidi;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

final class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("kilit", Context.MODE_PRIVATE);
    }
    static Set<String> blocked(Context c) {
        return new HashSet<>(sp(c).getStringSet("blocked", new HashSet<>()));
    }
    static void setBlocked(Context c, Set<String> s) {
        sp(c).edit().putStringSet("blocked", new HashSet<>(s)).apply();
    }
    static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }
}
