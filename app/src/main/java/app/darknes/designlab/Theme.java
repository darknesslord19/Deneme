package app.darknes.designlab;

import android.content.Context;

/** The app's colour, chosen in Ayarlar. */
final class Theme {
    static final String[] NAMES = {"Yeşil", "Mavi", "Mor", "Kiremit", "Gri"};
    // BG, BAR, main, LIGHT, CHIP, LINE, EDGE, INK, ACCENT, title light
    static final int[][] SETS = {
            {0xFFF8FBF3, 0xFFEDEFE6, 0xFF46693F, 0xFFDAE7D1, 0xFFE4E8DE, 0xFFC3C9BC, 0xFF747C6F, 0xFF22291F, 0xFFC9F0BC},
            {0xFFF6FAFD, 0xFFE9EEF2, 0xFF17657F, 0xFFD2E6F0, 0xFFE0E7EB, 0xFFBDC8CE, 0xFF6F797E, 0xFF191C1E, 0xFFBDE9FF},
            {0xFFFCF8FF, 0xFFF1ECF4, 0xFF6750A4, 0xFFE8DEF8, 0xFFE7E0EB, 0xFFCBC4CF, 0xFF7A757F, 0xFF1D1B20, 0xFFEADDFF},
            {0xFFFFF8F5, 0xFFF3ECE8, 0xFF9C4A32, 0xFFFFDBD0, 0xFFEDE0DB, 0xFFD3C3BD, 0xFF85736D, 0xFF231A17, 0xFFFFD0C0},
            {0xFFF9F9F9, 0xFFEEEEEE, 0xFF55585A, 0xFFE0E2E3, 0xFFE6E7E8, 0xFFC5C7C8, 0xFF75777A, 0xFF1C1D1E, 0xFFE1E3E4}};

    static int chosen(Context c) {
        return Math.max(0, Math.min(SETS.length - 1, c.getSharedPreferences("settings", 0).getInt("theme", 0)));
    }

    static void apply(Context c) {
        int[] s = SETS[chosen(c)];
        Ui.BG = MainActivity.BG = s[0];
        Ui.BAR = MainActivity.BAR = s[1];
        Ui.GREEN = MainActivity.GREEN = s[2];
        Ui.LIGHT = MainActivity.LIGHT = s[3];
        Ui.CHIP = s[4];
        Ui.LINE = s[5];
        Ui.EDGE = s[6];
        Ui.INK = MainActivity.INK = s[7];
        Ui.ACCENT = s[8];
        if (chosen(c) != 0) {
            TextUi.DEEP = s[2];
            TextUi.PICK = s[3];
            TextUi.SOFT = s[1];
            TextUi.TILE = s[1];
            TitlePill.LIGHT = s[8];
            TitlePill.TINT = s[3];
        } else {
            TextUi.DEEP = 0xFF2F5D3A;
            TextUi.PICK = 0xFFDCEBD6;
            TextUi.SOFT = 0xFFEDF1E7;
            TextUi.TILE = 0xFFF0F3EB;
            TitlePill.LIGHT = 0xFFC8F0BB;
            TitlePill.TINT = 0xFF96EB78;
        }
    }
}
