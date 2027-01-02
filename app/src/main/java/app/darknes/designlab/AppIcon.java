package app.darknes.designlab;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

/** The app's icon on the home screen and the one on the opening screen. */
final class AppIcon {
    static final String[] KEYS = {"petrol", "komur", "turuncu", "altin", "gumus", "mor", "bakir", "kirmizi", "mavi", "yesil", "klasik",
            "karamel", "kahve", "hardal", "patlican", "adacayi", "zeytin", "lacivert", "tarcin", "bordo", "krem", "gokkusagi", "pembe"};
    static final String[] NAMES = {"Petrol mavisi", "Kömür", "Turuncu", "Altın", "Gümüş", "Mor", "Bakır", "Kırmızı", "Mavi", "Yeşil", "Orijinal",
            "Karamel", "Kahve", "Hardal", "Patlıcan", "Adaçayı", "Zeytin", "Lacivert", "Tarçın", "Bordo", "Krem", "Gökkuşağı", "Pembe"};
    private static final int[] ART = {R.drawable.appicon_petrol, R.drawable.appicon_komur, R.drawable.appicon_turuncu,
            R.drawable.appicon_altin, R.drawable.appicon_gumus, R.drawable.appicon_mor, R.drawable.appicon_bakir,
            R.drawable.appicon_kirmizi, R.drawable.appicon_mavi, R.drawable.appicon_yesil, R.drawable.ic_launcher,
            R.drawable.appicon_karamel, R.drawable.appicon_kahve, R.drawable.appicon_hardal, R.drawable.appicon_patlican, R.drawable.appicon_adacayi, R.drawable.appicon_zeytin, R.drawable.appicon_lacivert, R.drawable.appicon_tarcin, R.drawable.appicon_bordo, R.drawable.appicon_krem, R.drawable.appicon_gokkusagi, R.drawable.appicon_pembe};

    static int chosen(Context c) { return Math.max(0, Math.min(KEYS.length - 1, Settings.box(c).getInt("appIcon", 0))); }

    /** The opening screen's own choice; -1 while it follows the app's icon. */
    static int openingChoice(Context c) { return Math.max(-1, Math.min(KEYS.length - 1, Settings.box(c).getInt("openingIcon", -1))); }

    static Drawable art(Context c, int i) { return c.getDrawable(ART[i]); }

    static Drawable opening(Context c) {
        int i = openingChoice(c);
        return art(c, i < 0 ? chosen(c) : i);
    }

    static void chooseOpening(Context c, int i) { Settings.box(c).edit().putInt("openingIcon", i).apply(); }

    /** Switches the launcher entry: the new one on first, so there is never a moment without one. */
    static void choose(Context c, int i) {
        Settings.box(c).edit().putInt("appIcon", i).apply();
        PackageManager pm = c.getPackageManager();
        set(pm, c, i, true);
        for (int k = 0; k < KEYS.length; k++)
            if (k != i) set(pm, c, k, false);
    }

    private static void set(PackageManager pm, Context c, int k, boolean on) {
        pm.setComponentEnabledSetting(new ComponentName(c.getPackageName(), "app.darknes.designlab.Icon_" + KEYS[k]),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }
}
