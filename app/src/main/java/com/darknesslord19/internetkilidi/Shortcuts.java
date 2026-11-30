package com.darknesslord19.internetkilidi;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import java.util.Map;
import java.util.TreeMap;

/** Oluşturulan kısayolların kaydı: görünen uygulama -> açılan uygulama. */
final class Shortcuts {
    private static final String PREFIX = "kisayol_";

    static String id(String look) { return PREFIX + look; }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("kisayollar", Context.MODE_PRIVATE);
    }

    static void save(Context c, String look, String target) { sp(c).edit().putString(look, target).apply(); }
    static void forget(Context c, String look) { sp(c).edit().remove(look).apply(); }

    /** Kayıtlılar ve önceki sürümlerde oluşturulup ana ekranda duranlar. */
    static Map<String, String> all(Context c, Map<String, ShortcutInfo> pinned) {
        Map<String, String> result = new TreeMap<>();
        for (Map.Entry<String, ?> e : sp(c).getAll().entrySet()) {
            result.put(e.getKey(), String.valueOf(e.getValue()));
        }
        for (Map.Entry<String, ShortcutInfo> e : pinned.entrySet()) {
            Intent i = e.getValue().getIntent();
            String target = i == null ? null : i.getStringExtra(ShortcutActivity.EXTRA_TARGET);
            if (!result.containsKey(e.getKey()) && target != null) {
                save(c, e.getKey(), target);
                result.put(e.getKey(), target);
            }
        }
        return result;
    }

    /** Ana ekranın bildirdiği, etkin kısayollar. */
    static Map<String, ShortcutInfo> pinned(Context c) {
        Map<String, ShortcutInfo> result = new TreeMap<>();
        ShortcutManager m = c.getSystemService(ShortcutManager.class);
        if (m == null) return result;
        for (ShortcutInfo s : m.getPinnedShortcuts()) {
            if (s.isEnabled() && s.getId().startsWith(PREFIX)) {
                result.put(s.getId().substring(PREFIX.length()), s);
            }
        }
        return result;
    }
}
