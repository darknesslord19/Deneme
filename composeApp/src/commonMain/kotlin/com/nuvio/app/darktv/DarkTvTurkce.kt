package com.nuvio.app.darktv

import com.nuvio.app.features.streams.StreamItem

/** Kaynağın adından Türkçe dublaj ya da altyazı olup olmadığını tahmin eder (TV sürümündeki TurkishStreamRanker). */
internal object DarkTvTurkce {
    const val DUBLAJ = 2
    private const val ALTYAZI = 1
    private const val DIGER = 0

    private const val TURKCE = "(?:turkce|turkish|tur|tr)"
    private const val DIGER_DILLER = "(?:english|eng|en|german|ger|french|fre|spanish|spa|multi)"
    private val altyazi = Regex(
        "\\b$TURKCE[ ._-]*(?:alt ?yazi(?:li)?|sub(?:s|bed|titles?)?)\\b" +
            "|\\bsub(?:s|titles?)?[ ._:-]*(?:$DIGER_DILLER[ ,/|+._-]+)*$TURKCE\\b" +
            "|\\balt ?yazi(?:li)?\\b",
    )
    private val dublaj = Regex(
        "\\b(?:turkce|turkish|tur)\\b|\\bdublaj(?:li)?\\b|\\btr[ ._-]*(?:dub(?:bed)?|audio|ses)\\b|\\bses ?: ?tr\\b|🇹🇷",
    )

    // Türkçe film sitelerinin bağlantılarında dil çoğu zaman yazmaz; en az altyazılı sayılır
    private val turkceSite = Regex(
        "dizi|hdfilm|filmizle|filmmodu|filmmakinesi|filmizyon|jetfilm|kultfilm|sinema|sinewix|sinefy|" +
            "selcukflix|webteizle|rectv|inatbox|animecix|cizgimax|izlelan",
    )

    fun puan(kaynak: StreamItem): Int = maxOf(
        metinPuani(
            listOfNotNull(kaynak.name, kaynak.title, kaynak.description, kaynak.behaviorHints.filename)
                .joinToString(" \n "),
        ),
        if (turkceSite.containsMatchIn("${kaynak.addonName} ${kaynak.name.orEmpty()}".lowercase())) ALTYAZI else DIGER,
    )

    fun metinPuani(metin: String): Int {
        val sade = metin.replace('İ', 'i').lowercase().replace('ü', 'u').replace('ç', 'c').replace('ı', 'i')
        // "Türkçe altyazılı" dublaj sanılmasın diye önce altyazı sözleri çıkarılır
        val altyazisiz = altyazi.replace(sade, " ")
        return when {
            dublaj.containsMatchIn(altyazisiz) -> DUBLAJ
            altyazisiz != sade -> ALTYAZI
            else -> DIGER
        }
    }
}
