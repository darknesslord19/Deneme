package com.darknesslord19.internetkilidi;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Base64;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Uygulama kilidi ayarları: korunan paket -> yerine açılacak paket, PIN ve geçici açma. */
final class Lock {
    static final long UNLOCK_MS = 60_000;
    /** "Yerine açılacak" seçeneği; gerçek bir paket adı olamaz. */
    static final String FAKE_CRASH = "@cokme";
    private static volatile long unlockUntil;
    /** İnternet Kilidi ekranına girmek için PIN doğrulandı mı. */
    static volatile boolean appAuthed;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("uygulama_kilidi", Context.MODE_PRIVATE);
    }
    private static SharedPreferences targets(Context c) {
        return c.getSharedPreferences("yonlendirme", Context.MODE_PRIVATE);
    }

    static Map<String, String> all(Context c) {
        Map<String, String> m = new HashMap<>();
        for (Map.Entry<String, ?> e : targets(c).getAll().entrySet()) {
            m.put(e.getKey(), String.valueOf(e.getValue()));
        }
        return m;
    }
    static String target(Context c, String pkg) { return targets(c).getString(pkg, null); }
    static void put(Context c, String pkg, String decoy) { targets(c).edit().putString(pkg, decoy).apply(); }
    static void remove(Context c, String pkg) { targets(c).edit().remove(pkg).apply(); }
    static void clear(Context c) { targets(c).edit().clear().apply(); }

    static boolean enabled(Context c) { return sp(c).getBoolean("enabled", false); }
    static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    static void unlockTemporarily() { unlockUntil = SystemClock.elapsedRealtime() + UNLOCK_MS; }
    static boolean temporarilyUnlocked() { return SystemClock.elapsedRealtime() < unlockUntil; }
    static void relock() { unlockUntil = 0; }

    static final String DEFAULT_TITLE = "{uygulama} sürekli duruyor";
    static final String DEFAULT_BUTTON = "Uygulamayı kapat";

    static String crashTitle(Context c) { return sp(c).getString("cokme_baslik", DEFAULT_TITLE); }
    static String crashMessage(Context c) { return sp(c).getString("cokme_mesaj", ""); }
    static String crashButton(Context c) { return sp(c).getString("cokme_dugme", DEFAULT_BUTTON); }
    static int holdSeconds(Context c) { return sp(c).getInt("basili_sn", 3); }

    static void setCrashScreen(Context c, String title, String message, String button, int seconds) {
        sp(c).edit()
                .putString("cokme_baslik", title.trim().isEmpty() ? DEFAULT_TITLE : title.trim())
                .putString("cokme_mesaj", message.trim())
                .putString("cokme_dugme", button.trim().isEmpty() ? DEFAULT_BUTTON : button.trim())
                .putInt("basili_sn", Math.max(1, Math.min(seconds, 10)))
                .apply();
    }

    static String lastEvent(Context c) { return sp(c).getString("olay", null); }
    /** Sorun bulmak için son olay; yalnızca telefonda saklanır. */
    static void log(Context c, String text) {
        String time = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT)
                .format(new java.util.Date());
        sp(c).edit().putString("olay", time + " " + text).apply();
    }

    static boolean serviceOn(Context c) {
        String list = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (list == null) return false;
        ComponentName me = new ComponentName(c, RedirectService.class);
        for (String s : list.split(":")) {
            if (me.equals(ComponentName.unflattenFromString(s))) return true;
        }
        return false;
    }

    /** Açılışta şifre: PIN varsa varsayılan açık, kullanıcı kapatabilir. */
    static boolean gate(Context c) { return hasPin(c) && sp(c).getBoolean("acilis", true); }
    static void setGate(Context c, boolean v) { sp(c).edit().putBoolean("acilis", v).apply(); }

    static boolean hasPin(Context c) { return sp(c).contains("hash"); }

    static void setPin(Context c, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        sp(c).edit()
                .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("hash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
                .putInt("fails", 0).putLong("wait", 0).apply();
    }

    /** Kalan bekleme süresi (ms). Cihaz saati geri alınsa da en çok 30 sn bekletir. */
    static long waitMs(Context c) {
        long left = sp(c).getLong("wait", 0) - System.currentTimeMillis();
        return Math.max(0, Math.min(left, 30_000));
    }

    static boolean checkPin(Context c, String pin) {
        if (waitMs(c) > 0) return false;
        byte[] salt = Base64.decode(sp(c).getString("salt", ""), Base64.NO_WRAP);
        byte[] expected = Base64.decode(sp(c).getString("hash", ""), Base64.NO_WRAP);
        if (MessageDigest.isEqual(expected, hash(pin, salt))) {
            sp(c).edit().putInt("fails", 0).apply();
            return true;
        }
        int fails = sp(c).getInt("fails", 0) + 1;
        SharedPreferences.Editor e = sp(c).edit();
        if (fails >= 5) e.putInt("fails", 0).putLong("wait", System.currentTimeMillis() + 30_000);
        else e.putInt("fails", fails);
        e.apply();
        return false;
    }

    private static byte[] hash(String pin, byte[] salt) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
