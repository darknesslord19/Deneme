package com.nuvio.app.darktv

import com.nuvio.app.darktv.drama.DarkTvDrama
import com.nuvio.app.darktv.muzik.DarkTvMuzik
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder

/** Ana sayfadaki "Ekstra" satırı: panelden açık olan ek alanların kutuları. */
internal object DarkTvEkstra {
    const val KOLEKSIYON = "${DarkTvPanel.ON_EK}ekstra"
    const val DRAMA = "${DarkTvPanel.ON_EK}ekstra-drama"
    const val MUZIK = "${DarkTvPanel.ON_EK}ekstra-muzik"
    const val CANLI = "${DarkTvPanel.ON_EK}ekstra-canli"

    const val YOUTUBE = "${DarkTvPanel.ON_EK}ekstra-youtube"
    const val YOUTUBE_MUZIK = "${DarkTvPanel.ON_EK}ekstra-youtube-muzik"

    private val yuzler = mapOf(
        DRAMA to DarkTvPlatform(renk = 0xFFE0408FL, logo = null, yazi = "DRAMA"),
        MUZIK to DarkTvPlatform(renk = 0xFF9B4DFFL, logo = null, yazi = "RADYO"),
        CANLI to DarkTvPlatform(renk = 0xFF1FA8A0L, logo = null, yazi = "CANLI TV"),
        YOUTUBE to DarkTvPlatform(renk = 0xFFE52D27L, logo = null, yazi = "YOUTUBE"),
        YOUTUBE_MUZIK to DarkTvPlatform(renk = 0xFFB3123CL, logo = null, yazi = "YT MÜZİK"),
    )

    fun yuz(kutu: String): DarkTvPlatform? = yuzler[kutu]

    fun satir(dramaAcik: Boolean, muzikAcik: Boolean, canliAcik: Boolean, sira: List<String> = emptyList()): Collection? {
        val kutular = buildList {
            if (canliAcik) add(kutu(CANLI, "Canlı TV"))
            if (muzikAcik && DarkTvMuzik.motor != null) add(kutu(MUZIK, "Radyo"))
            if (dramaAcik && DarkTvDrama.motor != null) add(kutu(DRAMA, "Drama Dizileri"))
        }
        val hepsi = listOf(kutu(YOUTUBE, "YouTube"), kutu(YOUTUBE_MUZIK, "YouTube Müzik")) + kutular
        val sirali = hepsi.sortedBy { k ->
            val ad = when (k.id) {
                MUZIK -> "muzik"
                CANLI -> "canli"
                YOUTUBE, YOUTUBE_MUZIK -> "youtube"
                else -> "drama"
            }
            sira.indexOf(ad).let { if (it < 0) sira.size else it }
        }
        return Collection(id = KOLEKSIYON, title = "Ekstra", showAllTab = false, folders = sirali)
    }

    private fun kutu(id: String, ad: String) = CollectionFolder(id = id, title = ad, tileShape = "landscape", hideTitle = true)
}
