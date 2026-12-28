package com.nuvio.tv

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import java.util.Locale

/** Kategori kutusunun kapağını çizer: renklendirilmiş film görseli, simge ve kategori adı. */
object KapakCizer {
    private val TONLAR = linkedMapOf(
        "Sinema" to (0xFFE8393B.toInt() to 0xFF5C0D18.toInt()),
        "Neon" to (0xFFF72F9E.toInt() to 0xFF4A14A8.toInt()),
        "Altın" to (0xFFF5C14E.toInt() to 0xFF6E4A0C.toInt()),
        "Aurora" to (0xFF2FD9B0.toInt() to 0xFF6A47EE.toInt()),
        "Gece" to (0xFF3A62E8.toInt() to 0xFF111C40.toInt()),
        "Lav" to (0xFFFA7218.toInt() to 0xFF8F1A0A.toInt()),
        "Okyanus" to (0xFF0CC0F0.toInt() to 0xFF07405C.toInt()),
        "Mor sis" to (0xFFA462F0.toInt() to 0xFF33174F.toInt()),
        "Retro" to (0xFFFFB04A.toInt() to 0xFF7A2360.toInt()),
        "Noir" to (0xFFD8D8D8.toInt() to 0xFF222222.toInt()),
    )

    // Panelde seçim yapılmadıysa ada göre renk ve simge
    private val VARSAYILAN = listOf(
        Triple("korku", "Sinema", "ghost"), Triple("cad", "Mor sis", "wand-sparkles"),
        Triple("vamp", "Sinema", "skull"), Triple("bilim", "Okyanus", "rocket"),
        Triple("orman", "Aurora", "mountain-snow"), Triple("din", "Lav", "cat"),
        Triple("anim", "Gece", "sparkles"), Triple("aksiyon", "Lav", "zap"),
        Triple("macera", "Aurora", "compass"), Triple("komedi", "Altın", "laugh"),
        Triple("roman", "Neon", "heart"), Triple("sava", "Noir", "swords"),
        Triple("kahraman", "Mor sis", "shield"), Triple("dram", "Gece", "drama"),
        Triple("suç", "Sinema", "search"), Triple("gerilim", "Okyanus", "heart-pulse"),
        Triple("tarih", "Altın", "landmark"), Triple("gizem", "Mor sis", "hourglass"),
        Triple("aile", "Retro", "baby"), Triple("belgesel", "Okyanus", "globe"),
        Triple("vahşi", "Retro", "flame"), Triple("fantastik", "Neon", "castle"),
        Triple("anime", "Neon", "cat"), Triple("zaman", "Gece", "hourglass"),
        Triple("evren", "Aurora", "orbit"), Triple("salgın", "Lav", "siren"),
        Triple("mafya", "Noir", "crown"), Triple("casus", "Noir", "search")
    )

    private val SIMGELER = mapOf(
        "clapperboard" to "M 20.2 6 3 11 l -.9 -2.4 c -.3 -1.1 .3 -2.2 1.3 -2.5 l 13.5 -4 c 1.1 -.3 2.2 .3 2.5 1.3 Z M 6.2 5.3 l 3.1 3.9 M 12.4 3.4 l 3.1 4 M 3 11 h 18 v 8 a 2 2 0 0 1 -2 2 H 5 a 2 2 0 0 1 -2 -2 Z",
        "tv" to "M 4.0 7.0 h 16.0 a 2.0 2.0 0 0 1 2.0 2.0 v 11.0 a 2.0 2.0 0 0 1 -2.0 2.0 h -16.0 a 2.0 2.0 0 0 1 -2.0 -2.0 v -11.0 a 2.0 2.0 0 0 1 2.0 -2.0 z M 17 2 12 7 7 2",
        "sparkles" to "M 9.937 15.5 A 2 2 0 0 0 8.5 14.063 l -6.135 -1.582 a .5 .5 0 0 1 0 -.962 L 8.5 9.936 A 2 2 0 0 0 9.937 8.5 l 1.582 -6.135 a .5 .5 0 0 1 .963 0 L 14.063 8.5 A 2 2 0 0 0 15.5 9.937 l 6.135 1.581 a .5 .5 0 0 1 0 .964 L 15.5 14.063 a 2 2 0 0 0 -1.437 1.437 l -1.582 6.135 a .5 .5 0 0 1 -.963 0 z M 20 3 v 4 M 22 5 h -4 M 4 17 v 2 M 5 18 H 3",
        "flame" to "M 8.5 14.5 A 2.5 2.5 0 0 0 11 12 c 0 -1.38 -.5 -2 -1 -3 -1.072 -2.143 -.224 -4.054 2 -6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5 a 7 7 0 1 1 -14 0 c 0 -1.153 .433 -2.294 1 -3 a 2.5 2.5 0 0 0 2.5 2.5 z",
        "popcorn" to "M 18 8 a 2 2 0 0 0 0 -4 2 2 0 0 0 -4 0 2 2 0 0 0 -4 0 2 2 0 0 0 -4 0 2 2 0 0 0 0 4 M 10 22 9 8 M 14 22 l 1 -14 M 20 8 c .5 0 .9 .4 .8 1 l -2.6 12 c -.1 .5 -.7 1 -1.2 1 H 7 c -.6 0 -1.1 -.4 -1.2 -1 L 3.2 9 c -.1 -.6 .3 -1 .8 -1 Z",
        "zap" to "M 4 14 a 1 1 0 0 1 -.78 -1.63 l 9.9 -10.2 a .5 .5 0 0 1 .86 .46 l -1.92 6.02 A 1 1 0 0 0 13 10 h 7 a 1 1 0 0 1 .78 1.63 l -9.9 10.2 a .5 .5 0 0 1 -.86 -.46 l 1.92 -6.02 A 1 1 0 0 0 11 14 z",
        "swords" to "M 14.5 17.5 3 6 3 3 6 3 17.5 14.5 M 13.0 19.0 L 19.0 13.0 M 16.0 16.0 L 20.0 20.0 M 19.0 21.0 L 21.0 19.0 M 14.5 6.5 18 3 21 3 21 6 17.5 9.5 M 5.0 14.0 L 9.0 18.0 M 7.0 17.0 L 4.0 20.0 M 3.0 19.0 L 5.0 21.0",
        "compass" to "M 16.24 7.76 l -1.804 5.411 a 2 2 0 0 1 -1.265 1.265 L 7.76 16.24 l 1.804 -5.411 a 2 2 0 0 1 1.265 -1.265 z M 2.0 12.0 a 10.0 10.0 0 1 0 20.0 0 a 10.0 10.0 0 1 0 -20.0 0",
        "wand-sparkles" to "M 21.64 3.64 l -1.28 -1.28 a 1.21 1.21 0 0 0 -1.72 0 L 2.36 18.64 a 1.21 1.21 0 0 0 0 1.72 l 1.28 1.28 a 1.2 1.2 0 0 0 1.72 0 L 21.64 5.36 a 1.2 1.2 0 0 0 0 -1.72 M 14 7 l 3 3 M 5 6 v 4 M 19 14 v 4 M 10 2 v 2 M 7 8 H 3 M 21 16 h -4 M 11 3 H 9",
        "rocket" to "M 4.5 16.5 c -1.5 1.26 -2 5 -2 5 s 3.74 -.5 5 -2 c .71 -.84 .7 -2.13 -.09 -2.91 a 2.18 2.18 0 0 0 -2.91 -.09 z M 12 15 l -3 -3 a 22 22 0 0 1 2 -3.95 A 12.88 12.88 0 0 1 22 2 c 0 2.72 -.78 7.5 -6 11 a 22.35 22.35 0 0 1 -4 2 z M 9 12 H 4 s .55 -3.03 2 -4 c 1.62 -1.08 5 0 5 0 M 12 15 v 5 s 3.03 -.55 4 -2 c 1.08 -1.62 0 -5 0 -5",
        "orbit" to "M 9.0 12.0 a 3.0 3.0 0 1 0 6.0 0 a 3.0 3.0 0 1 0 -6.0 0 M 17.0 5.0 a 2.0 2.0 0 1 0 4.0 0 a 2.0 2.0 0 1 0 -4.0 0 M 3.0 19.0 a 2.0 2.0 0 1 0 4.0 0 a 2.0 2.0 0 1 0 -4.0 0 M 10.4 21.9 a 10 10 0 0 0 9.941 -15.416 M 13.5 2.1 a 10 10 0 0 0 -9.841 15.416",
        "shield" to "M 20 13 c 0 5 -3.5 7.5 -7.66 8.95 a 1 1 0 0 1 -.67 -.01 C 7.5 20.5 4 18 4 13 V 6 a 1 1 0 0 1 1 -1 c 2 0 4.5 -1.2 6.24 -2.72 a 1.17 1.17 0 0 1 1.52 0 C 14.51 3.81 17 5 19 5 a 1 1 0 0 1 1 1 z",
        "laugh" to "M 2.0 12.0 a 10.0 10.0 0 1 0 20.0 0 a 10.0 10.0 0 1 0 -20.0 0 M 18 13 a 6 6 0 0 1 -6 5 6 6 0 0 1 -6 -5 h 12 Z M 9.0 9.0 L 9.01 9.0 M 15.0 9.0 L 15.01 9.0",
        "mic-vocal" to "M 11 7.601 l -5.994 8.19 a 1 1 0 0 0 .1 1.298 l .817 .818 a 1 1 0 0 0 1.314 .087 L 15.09 12 M 16.5 21.174 C 15.5 20.5 14.372 20 13 20 c -2.058 0 -3.928 2.356 -6 2 -2.072 -.356 -2.775 -3.369 -1.5 -4.5 M 11.0 7.0 a 5.0 5.0 0 1 0 10.0 0 a 5.0 5.0 0 1 0 -10.0 0",
        "ghost" to "M 9 10 h .01 M 15 10 h .01 M 12 2 a 8 8 0 0 0 -8 8 v 12 l 3 -3 2.5 2.5 L 12 19 l 2.5 2.5 L 17 19 l 3 3 V 10 a 8 8 0 0 0 -8 -8 z",
        "skull" to "M 12.5 17 l -.5 -1 -.5 1 h 1 z M 15 22 a 1 1 0 0 0 1 -1 v -1 a 2 2 0 0 0 1.56 -3.25 8 8 0 1 0 -11.12 0 A 2 2 0 0 0 8 20 v 1 a 1 1 0 0 0 1 1 z M 14.0 12.0 a 1.0 1.0 0 1 0 2.0 0 a 1.0 1.0 0 1 0 -2.0 0 M 8.0 12.0 a 1.0 1.0 0 1 0 2.0 0 a 1.0 1.0 0 1 0 -2.0 0",
        "heart-pulse" to "M 19 14 c 1.49 -1.46 3 -3.21 3 -5.5 A 5.5 5.5 0 0 0 16.5 3 c -1.76 0 -3 .5 -4.5 2 -1.5 -1.5 -2.74 -2 -4.5 -2 A 5.5 5.5 0 0 0 2 8.5 c 0 2.3 1.5 4.05 3 5.5 l 7 7 Z M 3.22 12 H 9.5 l .5 -1 2 4.5 2 -7 1.5 3.5 h 5.27",
        "hourglass" to "M 5 22 h 14 M 5 2 h 14 M 17 22 v -4.172 a 2 2 0 0 0 -.586 -1.414 L 12 12 l -4.414 4.414 A 2 2 0 0 0 7 17.828 V 22 M 7 2 v 4.172 a 2 2 0 0 0 .586 1.414 L 12 12 l 4.414 -4.414 A 2 2 0 0 0 17 6.172 V 2",
        "drama" to "M 10 11 h .01 M 14 6 h .01 M 18 6 h .01 M 6.5 13.1 h .01 M 22 5 c 0 9 -4 12 -6 12 s -6 -3 -6 -12 c 0 -2 2 -3 6 -3 s 6 1 6 3 M 17.4 9.9 c -.8 .8 -2 .8 -2.8 0 M 10.1 7.1 C 9 7.2 7.7 7.7 6 8.6 c -3.5 2 -4.7 3.9 -3.7 5.6 4.5 7.8 9.5 8.4 11.2 7.4 .9 -.5 1.9 -2.1 1.9 -4.7 M 9.1 16.5 c .3 -1.1 1.4 -1.7 2.4 -1.4",
        "search" to "M 3.0 11.0 a 8.0 8.0 0 1 0 16.0 0 a 8.0 8.0 0 1 0 -16.0 0 M 21 21 l -4.3 -4.3",
        "siren" to "M 7 18 v -6 a 5 5 0 1 1 10 0 v 6 M 5 21 a 1 1 0 0 0 1 1 h 12 a 1 1 0 0 0 1 -1 v -1 a 2 2 0 0 0 -2 -2 H 7 a 2 2 0 0 0 -2 2 z M 21 12 h 1 M 18.5 4.5 18 5 M 2 12 h 1 M 12 2 v 1 M 4.929 4.929 l .707 .707 M 12 12 v 6",
        "heart" to "M 19 14 c 1.49 -1.46 3 -3.21 3 -5.5 A 5.5 5.5 0 0 0 16.5 3 c -1.76 0 -3 .5 -4.5 2 -1.5 -1.5 -2.74 -2 -4.5 -2 A 5.5 5.5 0 0 0 2 8.5 c 0 2.3 1.5 4.05 3 5.5 l 7 7 Z",
        "globe" to "M 2.0 12.0 a 10.0 10.0 0 1 0 20.0 0 a 10.0 10.0 0 1 0 -20.0 0 M 12 2 a 14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0 -20 M 2 12 h 20",
        "landmark" to "M 3.0 22.0 L 21.0 22.0 M 6.0 18.0 L 6.0 11.0 M 10.0 18.0 L 10.0 11.0 M 14.0 18.0 L 14.0 11.0 M 18.0 18.0 L 18.0 11.0 M 12 2 20 7 4 7 z",
        "moon-star" to "M 12 3 a 6 6 0 0 0 9 9 9 9 0 1 1 -9 -9 M 20 3 v 4 M 22 5 h -4",
        "baby" to "M 9 12 h .01 M 15 12 h .01 M 10 16 c .5 .3 1.2 .5 2 .5 s 1.5 -.2 2 -.5 M 19 6.3 a 9 9 0 0 1 1.8 3.9 2 2 0 0 1 0 3.6 9 9 0 0 1 -17.6 0 2 2 0 0 1 0 -3.6 A 9 9 0 0 1 12 3 c 2 0 3.5 1.1 3.5 2.5 s -.9 2.5 -2 2.5 c -.8 0 -1.5 -.4 -1.5 -1",
        "cat" to "M 12 5 c .67 0 1.35 .09 2 .26 1.78 -2 5.03 -2.84 6.42 -2.26 1.4 .58 -.42 7 -.42 7 .57 1.07 1 2.24 1 3.44 C 21 17.9 16.97 21 12 21 s -9 -3 -9 -7.56 c 0 -1.25 .5 -2.4 1 -3.44 0 0 -1.89 -6.42 -.5 -7 1.39 -.58 4.72 .23 6.5 2.23 A 9.04 9.04 0 0 1 12 5 Z M 8 14 v .5 M 16 14 v .5 M 11.25 16.25 h 1.5 L 12 17 l -.75 -.75 Z",
        "volleyball" to "M 11.1 7.1 a 16.55 16.55 0 0 1 10.9 4 M 12 12 a 12.6 12.6 0 0 1 -8.7 5 M 16.8 13.6 a 16.55 16.55 0 0 1 -9 7.5 M 20.7 17 a 12.8 12.8 0 0 0 -8.7 -5 13.3 13.3 0 0 1 0 -10 M 6.3 3.8 a 16.55 16.55 0 0 0 1.9 11.5 M 2.0 12.0 a 10.0 10.0 0 1 0 20.0 0 a 10.0 10.0 0 1 0 -20.0 0",
        "dumbbell" to "M 14.4 14.4 9.6 9.6 M 18.657 21.485 a 2 2 0 1 1 -2.829 -2.828 l -1.767 1.768 a 2 2 0 1 1 -2.829 -2.829 l 6.364 -6.364 a 2 2 0 1 1 2.829 2.829 l -1.768 1.767 a 2 2 0 1 1 2.828 2.829 z M 21.5 21.5 l -1.4 -1.4 M 3.9 3.9 2.5 2.5 M 6.404 12.768 a 2 2 0 1 1 -2.829 -2.829 l 1.768 -1.767 a 2 2 0 1 1 -2.828 -2.829 l 2.828 -2.828 a 2 2 0 1 1 2.829 2.828 l 1.767 -1.768 a 2 2 0 1 1 2.829 2.829 z",
        "flower-2" to "M 12 5 a 3 3 0 1 1 3 3 m -3 -3 a 3 3 0 1 0 -3 3 m 3 -3 v 1 M 9 8 a 3 3 0 1 0 3 3 M 9 8 h 1 m 5 0 a 3 3 0 1 1 -3 3 m 3 -3 h -1 m -2 3 v -1 M 10.0 8.0 a 2.0 2.0 0 1 0 4.0 0 a 2.0 2.0 0 1 0 -4.0 0 M 12 10 v 12 M 12 22 c 4.2 0 7 -1.667 7 -5 -4.2 0 -7 1.667 -7 5 Z M 12 22 c -4.2 0 -7 -1.667 -7 -5 4.2 0 7 1.667 7 5 Z",
        "music" to "M 9 18 V 5 l 12 -2 v 13 M 3.0 18.0 a 3.0 3.0 0 1 0 6.0 0 a 3.0 3.0 0 1 0 -6.0 0 M 15.0 16.0 a 3.0 3.0 0 1 0 6.0 0 a 3.0 3.0 0 1 0 -6.0 0",
        "mountain-snow" to "M 8 3 l 4 8 5 -5 5 15 H 2 L 8 3 z M 4.14 15.08 c 2.62 -1.57 5.24 -1.43 7.86 .42 2.74 1.94 5.49 2 8.23 .19",
        "trophy" to "M 6 9 H 4.5 a 2.5 2.5 0 0 1 0 -5 H 6 M 18 9 h 1.5 a 2.5 2.5 0 0 0 0 -5 H 18 M 4 22 h 16 M 10 14.66 V 17 c 0 .55 -.47 .98 -.97 1.21 C 7.85 18.75 7 20.24 7 22 M 14 14.66 V 17 c 0 .55 .47 .98 .97 1.21 C 16.15 18.75 17 20.24 17 22 M 18 2 H 6 v 7 a 6 6 0 0 0 12 0 V 2 Z",
        "crown" to "M 11.562 3.266 a .5 .5 0 0 1 .876 0 L 15.39 8.87 a 1 1 0 0 0 1.516 .294 L 21.183 5.5 a .5 .5 0 0 1 .798 .519 l -2.834 10.246 a 1 1 0 0 1 -.956 .734 H 5.81 a 1 1 0 0 1 -.957 -.734 L 2.02 6.02 a .5 .5 0 0 1 .798 -.519 l 4.276 3.664 a 1 1 0 0 0 1.516 -.294 z M 5 21 h 14",
        "castle" to "M 22 20 v -9 H 2 v 9 a 2 2 0 0 0 2 2 h 16 a 2 2 0 0 0 2 -2 Z M 18 11 V 4 H 6 v 7 M 15 22 v -4 a 3 3 0 0 0 -3 -3 a 3 3 0 0 0 -3 3 v 4 M 22 11 V 9 M 2 11 V 9 M 6 4 V 2 M 18 4 V 2 M 10 4 V 2 M 14 4 V 2",
    )

    fun ciz(ad: String, ton: String, ikon: String, gorsel: Bitmap?): Bitmap {
        val aranan = ad.lowercase(Locale("tr", "TR"))
        val oneri = VARSAYILAN.firstOrNull { aranan.contains(it.first) }
        val sira = (ad.hashCode() and 0x7fffffff) % TONLAR.size
        val (r1, r2) = TONLAR[ton] ?: TONLAR[oneri?.second] ?: TONLAR.values.elementAt(sira)
        val yol = SIMGELER[ikon] ?: SIMGELER[oneri?.third] ?: SIMGELER.getValue("clapperboard")

        val w = 640f
        val h = 360f
        val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        val tuval = Canvas(bitmap)
        tuval.drawColor(0xFF1B1D26.toInt())

        if (gorsel != null) {
            val gri = Paint(Paint.FILTER_BITMAP_FLAG)
            gri.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            val olcek = maxOf(w / gorsel.width, h / gorsel.height)
            val kw = (w / olcek).toInt()
            val kh = (h / olcek).toInt()
            val sol = (gorsel.width - kw) / 2
            val ust = (gorsel.height - kh) / 3
            tuval.drawBitmap(gorsel, Rect(sol, ust, sol + kw, ust + kh), RectF(0f, 0f, w, h), gri)
        }

        val renk = Paint()
        renk.shader = LinearGradient(0f, 0f, w, h, r1, r2, Shader.TileMode.CLAMP)
        if (gorsel != null) {
            if (Build.VERSION.SDK_INT >= 29) renk.blendMode = BlendMode.COLOR
            else renk.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
        tuval.drawRect(0f, 0f, w, h, renk)

        val kose = Paint()
        kose.shader = LinearGradient(w, h * 0.1f, w * 0.35f, h, r2 and 0x00FFFFFF or (0xB0 shl 24), 0, Shader.TileMode.CLAMP)
        tuval.drawRect(0f, 0f, w, h, kose)
        val golge = Paint()
        golge.shader = LinearGradient(0f, h, w * 0.3f, h * 0.2f, 0xD9000000.toInt(), 0, Shader.TileMode.CLAMP)
        tuval.drawRect(0f, 0f, w, h, golge)

        val daire = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        tuval.drawCircle(92f, 86f, 52f, daire)
        daire.style = Paint.Style.STROKE
        daire.strokeWidth = 2f
        daire.color = 0x55FFFFFF
        tuval.drawCircle(92f, 86f, 52f, daire)

        val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = -1
            strokeWidth = 1.9f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        tuval.save()
        tuval.translate(92f - 30f, 86f - 30f)
        tuval.scale(2.5f, 2.5f)
        tuval.drawPath(PathParser().parsePathString(yol).toPath().asAndroidPath(), cizgi)
        tuval.restore()

        val yazi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 28f
            letterSpacing = 0.22f
            setShadowLayer(8f, 0f, 2f, 0xCC000000.toInt())
        }
        tuval.drawText("KATEGORİ", 44f, 264f, yazi)
        yazi.color = -1
        yazi.letterSpacing = 0f
        yazi.textSize = 66f
        yazi.typeface = Typeface.DEFAULT_BOLD
        val buyuk = ad.uppercase(Locale("tr", "TR"))
        val genislik = yazi.measureText(buyuk)
        if (genislik > 556f) yazi.textSize = 66f * 556f / genislik
        tuval.drawText(buyuk, 42f, 326f, yazi)
        return bitmap
    }
}
