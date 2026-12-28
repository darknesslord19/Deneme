package app.darknes.designlab;

import android.content.Context;

/** The app's colour, chosen in Ayarlar. */
final class Theme {
    static final String[] NAMES = {"Yeşil", "Mavi", "Mor", "Kiremit", "Gri",
            "Kömür", "Çağla", "Amber", "Adaçayı", "Zeytin", "Zümrüt", "Turkuaz", "Petrol", "Okyanus", "Gece", "İndigo", "Lavanta", "Mürdüm", "Fuşya", "Gül", "Nar", "Mercan", "Turuncu", "Kahve", "Çelik",
            "Gece Mavisi", "Lacivert", "Antrasit", "Füme", "Mürekkep", "Derin Orman", "Yosun", "Zeytin Gecesi", "Petrol Gecesi", "Okyanus Dibi",
            "Kakao", "Espresso", "Bordo", "Şarap", "Patlıcan", "Mor Gece", "Gül Kurusu", "Bakır", "Çöl Gecesi", "Buzul",
            "Defne Yaprağı", "Askeri Yeşil", "Haki Komando", "Zeytin Yaprağı", "Çam Reçinesi", "Altın Gece", "Antik Altın", "Pirinç", "Bronz", "Obsidyen & Krem", "Safran Koyu", "Tarçın", "Kahve Krema", "Kiraz Kabuğu", "Erik", "Tavus", "Duman Mavisi", "Taş Adası", "Kum Fırtınası", "Grafit Oyma",
            "Altın Yaldız", "Defne Parlak", "Fıstık", "Komando", "Kobalt", "Elektrik Moru", "Kiraz Kırmızısı", "Hardal Güneşi", "Lagün", "Krem & Altın"};
    /** Where the medium dark themes begin. */
    static final int DIM = 25;
    /** hue, saturation, how light the ground is */
    private static final float[][] DIMS = {{215, .34f, .17f}, {232, .42f, .19f}, {210, .07f, .16f}, {0, .0f, .21f}, {245, .28f, .15f},
            {145, .30f, .15f}, {95, .24f, .18f}, {66, .26f, .17f}, {186, .42f, .16f}, {198, .50f, .18f},
            {24, .30f, .18f}, {18, .26f, .14f}, {350, .42f, .18f}, {335, .34f, .17f}, {292, .30f, .18f},
            {265, .34f, .21f}, {345, .18f, .23f}, {20, .40f, .21f}, {36, .24f, .22f}, {200, .18f, .24f}};
    /** Themes with colours of their own, after the others. First the medium dark ones: hue, saturation, ground, accent. */
    private static final float[][] EARTH = {
            {98f, .22f, .19f},
            {78f, .30f, .17f},
            {56f, .26f, .18f},
            {68f, .20f, .22f},
            {158f, .28f, .13f},
            {40f, .10f, .11f},
            {44f, .34f, .16f},
            {50f, .28f, .20f},
            {28f, .30f, .17f},
            {30f, .04f, .12f},
            {34f, .46f, .15f},
            {16f, .38f, .19f},
            {24f, .22f, .15f},
            {352f, .40f, .14f},
            {312f, .28f, .16f},
            {184f, .55f, .13f},
            {208f, .18f, .20f},
            {138f, .08f, .19f},
            {38f, .18f, .22f},
            {240f, .01f, .14f}};
    private static final int[] EARTH_MAIN = {0xFFA9C27A, 0xFFA8AD5C, 0xFFC2B36A, 0xFFBFC98A, 0xFFD79A45, 0xFFE3B750, 0xFFD8B45C, 0xFFCDB15F, 0xFFC9905A, 0xFFEAD9B4, 0xFFF0A52E, 0xFFE09A6C, 0xFFE6CBA6, 0xFFE58A8F, 0xFFD59AC4, 0xFF4FD0C0, 0xFF9FC3DD, 0xFFA8C3AE, 0xFFDCC49A, 0xFFC9C9D1};
    /** The vivid ones, where the whole ground carries the colour: ground, bar, card, accent, writing. */
    private static final int[][] VIVID = {
            {0xFFC49A2C, 0xFFD4AB3C, 0xFFE0BC55, 0xFF33260A, 0xFF241A05},
            {0xFF547A45, 0xFF628A51, 0xFF73995F, 0xFFE6F5C8, 0xFFF6FBEE},
            {0xFF9DBB3F, 0xFFAECB52, 0xFFBDD768, 0xFF26320A, 0xFF1C2506},
            {0xFF5D6532, 0xFF6B743C, 0xFF7B8449, 0xFFF1E3A0, 0xFFF8F6E6},
            {0xFF1D4FC4, 0xFF2A5ED3, 0xFF3C6FE0, 0xFFFFD766, 0xFFF4F7FF},
            {0xFF6A2FD0, 0xFF7A41DC, 0xFF8B55E6, 0xFFC8FF6A, 0xFFF8F4FF},
            {0xFFB01F3C, 0xFFC12C49, 0xFFD0405C, 0xFFFFE2B0, 0xFFFFF5F6},
            {0xFFE2A515, 0xFFECB52C, 0xFFF4C449, 0xFF3A2400, 0xFF2B1B00},
            {0xFF0C8F95, 0xFF15A1A7, 0xFF2AB3B8, 0xFFFFF0C2, 0xFFF0FFFF},
            {0xFFF3E9D2, 0xFFFBF4E2, 0xFFFFFAEE, 0xFFA9791F, 0xFF2C2414}};
    /** Where they begin, and where the vivid ones do. */
    static final int FIXED = DIM + 20, VIVIDS = FIXED + 20;

    static boolean fixed(int k) { return k >= FIXED; }

    /** Ground, bar, card, selected, accent and writing of a fixed theme. */
    private static int[] parts(int k) {
        if (k >= VIVIDS) {
            int[] v = VIVID[k - VIVIDS];
            return new int[]{v[0], v[1], v[2], blend(v[2], v[4], .16f), v[3], v[4]};
        }
        float[] d = EARTH[k - FIXED];
        return new int[]{ColorUtils.color(255, d[0], d[1], d[2]), ColorUtils.color(255, d[0], d[1], d[2] + .04f),
                ColorUtils.color(255, d[0], d[1] * .9f, d[2] + .075f), ColorUtils.color(255, d[0], d[1] * .8f, d[2] + .14f),
                EARTH_MAIN[k - FIXED], ColorUtils.color(255, d[0], d[1] * .25f, .92f)};
    }

    /** BG, BAR, main, LIGHT, CHIP, LINE, EDGE, INK, ACCENT of a fixed theme. */
    private static int[] nine(int k) {
        int[] p = parts(k);
        return new int[]{p[0], p[1], p[4], p[3], p[2], blend(p[0], p[5], .16f), blend(p[0], p[5], .5f), p[5], p[3]};
    }

    private static int blend(int from, int to, float part) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = from >> shift & 255, y = to >> shift & 255;
            out |= Math.round(x + (y - x) * part) << shift;
        }
        return out;
    }

    private static boolean pale(int color) {
        return (color >> 16 & 255) * .3f + (color >> 8 & 255) * .59f + (color & 255) * .11f > 150;
    }

    /** A fixed theme is dark when its writing is pale. */
    private static boolean darkOne(int k) { return pale(parts(k)[5]); }

    // BG, BAR, main, LIGHT, CHIP, LINE, EDGE, INK, ACCENT, title light
    static final int[][] SETS = withDim(new int[][]{
            {0xFFF8FBF3, 0xFFEDEFE6, 0xFF46693F, 0xFFDAE7D1, 0xFFE4E8DE, 0xFFC3C9BC, 0xFF747C6F, 0xFF22291F, 0xFFC9F0BC},
            {0xFFF6FAFD, 0xFFE9EEF2, 0xFF17657F, 0xFFD2E6F0, 0xFFE0E7EB, 0xFFBDC8CE, 0xFF6F797E, 0xFF191C1E, 0xFFBDE9FF},
            {0xFFFCF8FF, 0xFFF1ECF4, 0xFF6750A4, 0xFFE8DEF8, 0xFFE7E0EB, 0xFFCBC4CF, 0xFF7A757F, 0xFF1D1B20, 0xFFEADDFF},
            {0xFFFFF8F5, 0xFFF3ECE8, 0xFF9C4A32, 0xFFFFDBD0, 0xFFEDE0DB, 0xFFD3C3BD, 0xFF85736D, 0xFF231A17, 0xFFFFD0C0},
            {0xFFF9F9F9, 0xFFEEEEEE, 0xFF55585A, 0xFFE0E2E3, 0xFFE6E7E8, 0xFFC5C7C8, 0xFF75777A, 0xFF1C1D1E, 0xFFE1E3E4},
            {0xFFF8F9F9, 0xFFEBECED, 0xFF2B2F33, 0xFFD9DBDE, 0xFFE2E3E4, 0xFFC3C4C5, 0xFF777879, 0xFF1C1C1C, 0xFFD3D6D9},
            {0xFFF9FCF6, 0xFFEDF1E7, 0xFF567A1A, 0xFFE0EDCA, 0xFFE5EBDB, 0xFFC6CDBC, 0xFF797E72, 0xFF1D1F19, 0xFFDCEEBE},
            {0xFFFDFAF4, 0xFFF4EFE4, 0xFF8F6000, 0xFFF6E4C1, 0xFFEFE7D7, 0xFFD1C9B7, 0xFF817B6E, 0xFF211E17, 0xFFFBE3B1},
            {0xFFF8F9F8, 0xFFEBEDEB, 0xFF587561, 0xFFD8DFDA, 0xFFE1E5E2, 0xFFC3C6C4, 0xFF767977, 0xFF1B1D1C, 0xFFD1DBD4},
            {0xFFFBFBF6, 0xFFF1F1E7, 0xFF66661A, 0xFFEBEBCB, 0xFFEAEADC, 0xFFCCCCBD, 0xFF7E7E72, 0xFF1F1F19, 0xFFECECC0},
            {0xFFF4FDFA, 0xFFE4F4EF, 0xFF00714E, 0xFFC1F6E5, 0xFFD7EFE7, 0xFFB7D1C9, 0xFF6E817B, 0xFF17211E, 0xFFB1FBE4},
            {0xFFF4FCFD, 0xFFE4F3F4, 0xFF00707A, 0xFFC1F2F6, 0xFFD7EDEF, 0xFFB7CFD1, 0xFF6E8081, 0xFF172021, 0xFFB1F5FB},
            {0xFFF5FBFC, 0xFFE6F0F2, 0xFF0F5563, 0xFFC8E8EF, 0xFFDAE9EC, 0xFFBBCBCE, 0xFF717D7F, 0xFF181F20, 0xFFBBE8F1},
            {0xFFF5F9FD, 0xFFE5ECF3, 0xFF0B5CAD, 0xFFC4DBF3, 0xFFD9E3ED, 0xFFB9C4D0, 0xFF6F7880, 0xFF181C20, 0xFFB6D6F7},
            {0xFFF6F7FB, 0xFFE8EAF0, 0xFF273A7A, 0xFFCDD4E9, 0xFFDDE0E9, 0xFFBEC1CB, 0xFF73757D, 0xFF191B1F, 0xFFC3CCE9},
            {0xFFF7F7FB, 0xFFE8E9EF, 0xFF4650B8, 0xFFCFD1E7, 0xFFDEDFE8, 0xFFBFC0CA, 0xFF74747C, 0xFF1A1A1E, 0xFFC6C9E7},
            {0xFFF8F7FA, 0xFFEBEAEE, 0xFF7A5FA8, 0xFFD9D3E3, 0xFFE2DFE6, 0xFFC3C1C8, 0xFF77757B, 0xFF1C1B1E, 0xFFD3CBE1},
            {0xFFFBF7FA, 0xFFEFE8EE, 0xFF6E2C63, 0xFFE7D0E3, 0xFFE8DEE6, 0xFFCABFC8, 0xFF7C747B, 0xFF1E1A1D, 0xFFE6C6E1},
            {0xFFFBF6F9, 0xFFF1E7EC, 0xFFA8276E, 0xFFECCBDD, 0xFFEADCE4, 0xFFCCBCC5, 0xFF7E7278, 0xFF1F191C, 0xFFEDBFD9},
            {0xFFFBF6F8, 0xFFF0E8EA, 0xFFB23A5C, 0xFFE9CED5, 0xFFE9DDE0, 0xFFCBBEC2, 0xFF7D7376, 0xFF1F191B, 0xFFE9C4CE},
            {0xFFFCF5F6, 0xFFF2E6E8, 0xFFA3172F, 0xFFEFC7CE, 0xFFECDADD, 0xFFCEBBBE, 0xFF7F7173, 0xFF20181A, 0xFFF2BBC4},
            {0xFFFBF7F6, 0xFFF1E9E7, 0xFFB5472F, 0xFFEBD1CC, 0xFFEADFDC, 0xFFCCBFBD, 0xFF7D7472, 0xFF1F1A19, 0xFFECC8C1},
            {0xFFFDF8F4, 0xFFF4EBE4, 0xFFA85000, 0xFFF6DAC1, 0xFFEFE2D7, 0xFFD1C4B7, 0xFF81776E, 0xFF211C17, 0xFFFBD4B1},
            {0xFFFAF8F7, 0xFFEFEBE9, 0xFF6F4A32, 0xFFE5D9D1, 0xFFE7E2DE, 0xFFC9C3BF, 0xFF7B7774, 0xFF1E1C1A, 0xFFE4D3C8},
            {0xFFF8F9FA, 0xFFEAECEE, 0xFF4A6272, 0xFFD6DCE1, 0xFFE0E3E5, 0xFFC2C5C7, 0xFF76787A, 0xFF1B1C1D, 0xFFCED8DE}});

    /** Each dark theme also has a light side, used where a light colour of it is needed. */
    private static int[][] withDim(int[][] light) {
        int[][] all = java.util.Arrays.copyOf(light, DIM + DIMS.length + 30);
        float[][] tones = {{.9f, .975f}, {.7f, .93f}, {1, .34f}, {1, .86f}, {.5f, .89f}, {.25f, .77f}, {.15f, .47f}, {.2f, .12f}, {1, .85f}};
        for (int k = 0; k < DIMS.length; k++) {
            float[] d = DIMS[k];
            int[] set = new int[9];
            for (int i = 0; i < 9; i++) set[i] = ColorUtils.color(255, d[0], Math.min(1, d[1] * 1.3f) * tones[i][0], tones[i][1]);
            all[DIM + k] = set;
        }
        for (int k = DIM + DIMS.length; k < all.length; k++) all[k] = nine(k);
        return all;
    }

    static boolean dim(Context c) { return chosen(c) >= DIM && chosen(c) < FIXED && !dynamic(c); }

    private static boolean own(Context c) { return fixed(chosen(c)) && !dynamic(c); }

    /** The interface colours of dark theme k. */
    private static int[] dimmed(Context c, int k) {
        float[] d = DIMS[k - DIM];
        int p = palette(c);
        float strength = STRENGTH[p];
        float hue = d[0], sat = Math.min(1, d[1] * strength * SURFACE[p]), main = d[1] == 0 ? 0 : Math.min(1, (.25f + d[1]) * strength), g = d[2];
        // BG, BAR, main, LIGHT, CHIP, LINE, EDGE, INK, ACCENT, CARD
        float[][] t = {{sat, g}, {sat, g + .04f}, {main, .56f}, {sat, g + .17f}, {sat * .8f, g + .11f},
                {sat * .6f, g + .2f}, {sat * .4f, .55f}, {sat * .25f, .92f}, {main * .8f, g + .22f}, {sat * .9f, g + .075f}};
        int[] out = new int[10];
        for (int i = 0; i < 10; i++) out[i] = ColorUtils.color(255, chief(i) ? (hue + TURN[p] + 360) % 360 : hue, t[i][0], t[i][1]);
        return out;
    }

    /** The light theme nearest in colour to theme k. */
    static int nearest(int k) {
        if (k < DIM) return k;
        float[] want = new float[3], got = new float[3];
        if (fixed(k)) ColorUtils.hsl(k >= VIVIDS && !darkOne(k) ? parts(k)[0] : parts(k)[4], want);
        else want = DIMS[k - DIM];
        int best = 0;
        float off = 999;
        for (int i = 0; i < DIM; i++) {
            ColorUtils.hsl(SETS[i][2], got);
            float turn = Math.abs(want[0] - got[0]);
            float d = Math.min(turn, 360 - turn) + Math.abs(want[1] - got[1]) * 60;
            if (d < off) { off = d; best = i; }
        }
        return best;
    }

    static int logo(Context c) { return LOGOS[nearest(chosen(c))]; }

    static final int[] STYLES = {R.style.Green, R.style.Blue, R.style.Purple, R.style.Brick, R.style.Grey, R.style.T5, R.style.T6, R.style.T7, R.style.T8, R.style.T9, R.style.T10, R.style.T11, R.style.T12, R.style.T13, R.style.T14, R.style.T15, R.style.T16, R.style.T17, R.style.T18, R.style.T19, R.style.T20, R.style.T21, R.style.T22, R.style.T23, R.style.T24};
    static final int[] LOGOS = {R.drawable.ic_launcher, R.drawable.ic_logo_blue, R.drawable.ic_logo_purple, R.drawable.ic_logo_brick, R.drawable.ic_logo_grey, R.drawable.ic_logo_t5, R.drawable.ic_logo_t6, R.drawable.ic_logo_t7, R.drawable.ic_logo_t8, R.drawable.ic_logo_t9, R.drawable.ic_logo_t10, R.drawable.ic_logo_t11, R.drawable.ic_logo_t12, R.drawable.ic_logo_t13, R.drawable.ic_logo_t14, R.drawable.ic_logo_t15, R.drawable.ic_logo_t16, R.drawable.ic_logo_t17, R.drawable.ic_logo_t18, R.drawable.ic_logo_t19, R.drawable.ic_logo_t20, R.drawable.ic_logo_t21, R.drawable.ic_logo_t22, R.drawable.ic_logo_t23, R.drawable.ic_logo_t24};

    private static int now;
    static boolean night;
    private static float ground = .09f, nightHue, nightSat;
    private static int paperNow;

    static final String[] PALETTES = {"Ton vurgusu", "Canlı", "Sakin", "Tek renk", "Dışavurumcu", "Gökkuşağı", "Meyve salatası", "Sadık", "İçerik"};
    private static final float[] STRENGTH = {1, 1.6f, .55f, 0, 1.1f, 1.2f, 1.25f, 1.25f, 1.1f};
    /** how much colour the surfaces keep, and how far the main colour turns */
    private static final float[] SURFACE = {1, 1.2f, .6f, 0, 1, .12f, 1, 1.8f, 1.3f};
    private static final float[] TURN = {0, 0, 0, 0, 120, 0, -55, 0, 24};

    private static int palette(Context c) {
        return Math.max(0, Math.min(PALETTES.length - 1, c.getSharedPreferences("settings", 0).getInt("palette", 0)));
    }

    private static boolean chief(int i) { return i == 2 || i == 3 || i == 8; }

    /** Four dots that show what a style does to the theme in use: main, second, third, ground. */
    static int[] dots(Context c, int p) {
        int k = chosen(c);
        if (fixed(k)) {
            int[] own = parts(k);
            return new int[]{own[4], own[3], own[2], own[0]};
        }
        float[] h = new float[3];
        ColorUtils.hsl(SETS[nearest(k)][2], h);
        if (k >= DIM) { h[0] = DIMS[k - DIM][0]; h[1] = Math.min(1, .25f + DIMS[k - DIM][1]); }
        float main = Math.min(1, h[1] * STRENGTH[p]), soft = Math.min(1, main * SURFACE[p] * .45f), hue = (h[0] + TURN[p] + 360) % 360;
        return new int[]{ColorUtils.color(255, hue, main, .38f), ColorUtils.color(255, h[0], soft, .4f),
                ColorUtils.color(255, (hue + 60) % 360, main * .6f, .34f), ColorUtils.color(255, h[0], Math.min(1, main * SURFACE[p]), .88f)};
    }
    private static int[] current = SETS[0];

    /** 0 follows the phone, 1 light, 2 dark, 3 black. */
    static int mode(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("settings", 0);
        int mode = p.getInt("mode", p.getBoolean("night", false) ? 2 : 1);
        if (own(c)) return darkOne(chosen(c)) ? 2 : 1;
        return mode < 2 && dim(c) ? 2 : mode;
    }

    static boolean night(Context c) {
        int mode = mode(c);
        return mode >= 2 || mode == 0 && (c.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private static boolean dynamic(Context c) {
        return android.os.Build.VERSION.SDK_INT >= 31 && c.getSharedPreferences("settings", 0).getBoolean("dynamic", false);
    }

    /** The colours of theme k in the chosen palette style; with a negative k, of what is in use. */
    private static int[] set(Context c, int k) {
        int[] base = SETS[k < 0 ? chosen(c) : k];
        if (k < 0 && dynamic(c)) {
            float[] h = new float[3];
            ColorUtils.hsl(c.getColor(android.R.color.system_accent1_600), h);
            float[][] tones = {{.9f, .975f}, {.7f, .93f}, {1, .34f}, {1, .86f}, {.5f, .89f}, {.25f, .77f}, {.15f, .47f}, {.2f, .12f}, {1, .85f}};
            base = new int[9];
            for (int i = 0; i < 9; i++) base[i] = ColorUtils.color(255, h[0], Math.min(1, h[1] * tones[i][0]), tones[i][1]);
        }
        int p = palette(c);
        if (p == 0 || fixed(k < 0 ? chosen(c) : k) && !(k < 0 && dynamic(c))) return base;
        int[] out = base.clone();
        for (int i = 0; i < 9; i++) {
            float[] h = new float[3];
            ColorUtils.hsl(base[i], h);
            out[i] = ColorUtils.color(255, chief(i) ? (h[0] + TURN[p] + 360) % 360 : h[0], Math.min(1, h[1] * STRENGTH[p] * (chief(i) ? 1 : SURFACE[p])), h[2]);
        }
        return out;
    }

    /** For the little previews: ground, main, light, card, ink, line. */
    static int[] look(Context c, int k) {
        boolean black = mode(c) == 3;
        int use = k < 0 ? chosen(c) : k;
        if (fixed(use) && !(k < 0 && dynamic(c))) {
            int[] p = parts(use);
            return new int[]{p[0], p[4], p[3], p[2], p[5], blend(p[0], p[5], .16f)};
        }
        if (k >= DIM || k < 0 && dim(c)) {
            int[] d = dimmed(c, k < 0 ? chosen(c) : k);
            return new int[]{d[0], d[2], d[3], d[9], ColorUtils.color(255, DIMS[(k < 0 ? chosen(c) : k) - DIM][0], .12f, .72f), d[5]};
        }
        int[] s = set(c, k);
        if (!night) return new int[]{s[0], s[2], s[3], s[1], ColorUtils.mix(s[2]), s[5]};
        float[] h = new float[3];
        ColorUtils.hsl(s[2], h);
        return new int[]{black ? 0xFF000000 : ColorUtils.color(255, h[0], h[1] * .12f, .12f), ColorUtils.color(255, h[0], h[1] * .75f, .6f),
                ColorUtils.color(255, h[0], h[1] * .4f, .26f), ColorUtils.color(255, h[0], h[1] * .15f, black ? .07f : .17f),
                ColorUtils.color(255, h[0], h[1] * .2f, .72f), ColorUtils.color(255, h[0], h[1] * .14f, .32f)};
    }

    /** The dialog style closest to the colour in use. */
    static int style(Context c) {
        if (!dynamic(c)) return STYLES[nearest(chosen(c))];
        float[] want = new float[3], got = new float[3];
        ColorUtils.hsl(current[2], want);
        int best = 0;
        float off = 999;
        for (int i = 0; i < SETS.length; i++) {
            ColorUtils.hsl(SETS[i][2], got);
            float d = Math.abs(want[0] - got[0]) + Math.abs(want[1] - got[1]) * 100;
            if (d < off) { off = d; best = i; }
        }
        return STYLES[nearest(best)];
    }

    /** For the dark theme: pale surfaces turn deep and dark ink turns pale; middle colours stay. */
    static int shade(int color) {
        if (!night) return color;
        float[] h = new float[3];
        ColorUtils.hsl(color, h);
        float turn = Math.abs(h[0] - nightHue);
        if ((h[2] > .7f || h[2] < .42f) && (Math.min(turn, 360 - turn) < 40 || h[1] < .35f)) {
            boolean pale = h[2] > .7f;
            return ColorUtils.color(color >>> 24, nightHue, pale ? nightSat : nightSat * .4f,
                    pale ? ground + (1 - h[2]) * .8f : .93f - h[2] * .55f);
        }
        if (h[2] > .7f) return ColorUtils.color(color >>> 24, h[0], h[1] * .3f, ground + (1 - h[2]) * .8f);
        if (h[2] < .42f) return ColorUtils.color(color >>> 24, h[0], h[1] * .45f, .93f - h[2] * .55f);
        return color;
    }

    /** A panel that stays deep in both themes, for white writing on it. */
    static int deep(int color) {
        boolean was = night;
        night = false;
        int c = tint(color);
        night = was;
        return c;
    }

    /** A leaf-green interface colour, moved to the chosen colour. Lightness stays, so contrast stays. */
    static int tint(int color) {
        if (current == SETS[0]) return shade(color);
        float[] from = new float[3], main = new float[3], leaf = new float[3];
        ColorUtils.hsl(color, from);
        if (from[0] < 55 || from[0] > 170) return shade(color);
        ColorUtils.hsl(current[2], main);
        ColorUtils.hsl(SETS[0][2], leaf);
        return shade(ColorUtils.color(color >>> 24, main[0], Math.min(1, from[1] * main[1] / leaf[1]), from[2]));
    }

    /** The background of a new canvas. */
    static int paper() { return paperNow != 0 ? paperNow : paper(now); }

    private static int paper(int k) { return SETS[k][1]; }          // the same colour as the panels and the layer drawer

    /** A canvas nobody has coloured moves with the theme; a picked colour stays. */
    static void repaper(java.util.List<Page> pages) {
        int[] green = {0xFFEBF0E5, 0xFFEDEFE6, 0xFFF8FBF3, 0xFFF1F3EE};          // the papers of earlier versions
        for (Page p : pages) {
            if (!p.layers.isEmpty() || p.bg == null || p.bg.length != 1) continue;     // a designed canvas keeps its colour
            boolean plain = false;
            for (int c : green) plain |= near(p.bg[0], c, 6);
            for (int k = 1; k < SETS.length; k++) plain |= near(p.bg[0], paper(k), 2);
            for (float[] d : DIMS)
                for (int s = 0; s < STRENGTH.length; s++)
                    plain |= near(p.bg[0], ColorUtils.color(255, d[0], Math.min(1, d[1] * STRENGTH[s] * SURFACE[s]), d[2] + .04f), 2);
            plain |= near(p.bg[0], paper(0), 2);
            if (plain) p.bg = new int[]{paper()};
        }
    }

    private static boolean near(int a, int b, int most) {
        if (a >>> 24 != b >>> 24) return false;
        for (int shift = 0; shift < 24; shift += 8)
            if (Math.abs((a >> shift & 255) - (b >> shift & 255)) > most) return false;
        return true;
    }

    static int chosen(Context c) {
        return Math.max(0, Math.min(SETS.length - 1, c.getSharedPreferences("settings", 0).getInt("theme", 0)));
    }

    static void apply(Context c) {
        now = chosen(c);
        night = night(c);
        current = set(c, -1);
        int[] s = current.clone();
        paperNow = dim(c) ? dimmed(c, chosen(c))[1] : 0;
        Ui.CARD = 0xFFFFFFFF;
        Ui.ON = 0xFFFFFFFF;
        ground = dim(c) && mode(c) != 3 ? DIMS[chosen(c) - DIM][2] : .09f;
        if (own(c)) {
            int[] p = parts(now);
            float[] base = new float[3];
            ColorUtils.hsl(p[0], base);
            nightHue = base[0];
            nightSat = base[1] * .8f;
            ground = base[2];
            Ui.CARD = p[2];
            Ui.ON = pale(p[4]) ? 0xFF17140A : 0xFFFFFFFF;
        } else if (night && dim(c)) {
            int[] d = dimmed(c, chosen(c));
            float[] base = DIMS[chosen(c) - DIM];
            nightHue = base[0];
            nightSat = Math.min(1, base[1] * STRENGTH[palette(c)] * SURFACE[palette(c)] * .8f);
            System.arraycopy(d, 0, s, 0, 9);
            Ui.CARD = d[9];
            if (mode(c) == 3) {
                s[0] = s[1] = 0xFF000000;
                Ui.CARD = 0xFF0E0E0E;
            }
        } else if (night) {
            float[] h = new float[3];
            ColorUtils.hsl(s[2], h);
            int p = palette(c);
            float hue = (h[0] - TURN[p] + 360) % 360, sat = h[1];
            nightHue = hue;
            nightSat = Math.min(1, sat * .18f * SURFACE[p]);
            // BG, BAR, main, LIGHT, CHIP, LINE, EDGE, INK, ACCENT
            float[][] set = {{.12f, .07f}, {.15f, .11f}, {.75f, .46f}, {.4f, .25f}, {.18f, .21f}, {.14f, .32f}, {.1f, .52f}, {.1f, .91f}, {.5f, .3f}};
            for (int i = 0; i < set.length; i++) s[i] = ColorUtils.color(255, chief(i) ? h[0] : hue, Math.min(1, sat * set[i][0] * (chief(i) ? 1 : SURFACE[p])), set[i][1]);
            Ui.CARD = ColorUtils.color(255, hue, Math.min(1, sat * .12f * SURFACE[p]), .17f);
            if (mode(c) == 3) {
                s[0] = s[1] = 0xFF000000;
                Ui.CARD = 0xFF0E0E0E;
            }
        }
        Ui.BG = MainActivity.BG = s[0];
        Ui.BAR = MainActivity.BAR = s[1];
        Ui.GREEN = MainActivity.GREEN = s[2];
        Ui.LIGHT = MainActivity.LIGHT = s[3];
        Ui.CHIP = s[4];
        Ui.LINE = s[5];
        Ui.EDGE = s[6];
        Ui.INK = MainActivity.INK = s[7];
        Ui.ACCENT = s[8];
        TextUi.DEEP = night ? Ui.GREEN : tint(0xFF2F5D3A);
        TextUi.INK = tint(0xFF18241B);
        TextUi.GREY = tint(0xFF56645A);
        TextUi.PAPER = tint(0xFFFBFCF8);
        TextUi.SOFT = tint(0xFFEDF1E7);
        TextUi.TILE = tint(0xFFF0F3EB);
        TextUi.PICK = tint(0xFFDCEBD6);
        TextUi.EDGE = tint(0xFFD5DCD0);
        TextUi.GROUND = tint(0xFFE9EDE4);
        TitlePill.LIGHT = tint(0xFFC8F0BB);
        TitlePill.TINT = tint(0xFF96EB78);
        if (own(c)) {                       // every surface comes from the theme's own colours
            int[] p = parts(now);
            TextUi.DEEP = p[4];
            TextUi.INK = p[5];
            TextUi.GREY = blend(p[5], p[0], .3f);
            TextUi.PAPER = p[0];
            TextUi.SOFT = p[1];
            TextUi.TILE = p[2];
            TextUi.PICK = p[3];
            TextUi.EDGE = blend(p[0], p[5], .16f);
            TextUi.GROUND = p[0];
            TitlePill.LIGHT = blend(p[4], 0xFFFFFFFF, .5f);
            TitlePill.TINT = Ui.ON;
        }
    }
}
