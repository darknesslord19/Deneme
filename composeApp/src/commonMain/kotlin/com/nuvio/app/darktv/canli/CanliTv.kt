package com.nuvio.app.darktv.canli

import com.nuvio.app.features.addons.httpGetTextWithHeaders
import com.nuvio.app.features.collection.CollectionStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val CANLI_ONEKI = "darktv-canli:"

internal data class Kanal(
    val anahtar: String,
    val ad: String,
    val grup: String,
    val logo: String,
    val adres: String,
    val basliklar: Map<String, String>,
)

/** Ücretli (şifreli) kanallar listede olsa da gösterilmez. Paneldeki kural ile aynıdır. */
private val UCRETLI = Regex(
    "\\b(be ?in|s ?sport|ssport|tivibu|d ?smart|smart ?spor|exxen|sinema ?tv|movie ?smart|euro ?sport|nba ?tv|disney|" +
        "nickelodeon|nick ?jr|nick ?toons|cartoon ?network|boomerang|baby ?tv|cbeebies|da ?vinci|discovery|national ?geo|" +
        "nat ?geo|box ?office|blu ?tv|netflix|history|idman|salon ?[0-9])|\\b(fx|gain)\\b",
)

private fun sade(metin: String): String = buildString {
    for (c in metin) {
        append(
            when (c) {
                'İ', 'I', 'ı' -> 'i'
                'Ğ', 'ğ' -> 'g'
                'Ü', 'ü' -> 'u'
                'Ş', 'ş' -> 's'
                'Ö', 'ö' -> 'o'
                'Ç', 'ç' -> 'c'
                else -> c.lowercaseChar()
            }.let { if (it in 'a'..'z' || it in '0'..'9') it else ' ' },
        )
    }
}

internal fun kanalAnahtari(ad: String): String = sade(ad).replace(" ", "")

internal fun ucretliMi(ad: String, grup: String): Boolean = UCRETLI.containsMatchIn(sade("$ad | $grup"))

/** "TR-DİĞER" gibi grup adını "Diğer" yapar. */
internal fun grupAdi(ham: String): String {
    val ad = ham.removePrefix("TR-").removePrefix("TR:").trim()
    if (ad.isEmpty()) return "Diğer"
    val kucuk = ad.replace("I", "ı").replace("İ", "i").lowercase()
    val bas = if (kucuk.first() == 'i') "İ" else kucuk.first().uppercase()
    return bas + kucuk.drop(1)
}

private val OZELLIK = Regex("([A-Za-z0-9-]+)=\"([^\"]*)\"")

internal fun m3uOku(metin: String): List<Kanal> {
    val sonuc = mutableListOf<Kanal>()
    val gorulen = mutableSetOf<String>()
    var bilgi: String? = null
    var basliklar = mutableMapOf<String, String>()
    for (ham in metin.lineSequence()) {
        val satir = ham.trim()
        when {
            satir.startsWith("#EXTINF") -> {
                bilgi = satir
                basliklar = mutableMapOf()
            }
            satir.startsWith("#EXTVLCOPT:http-user-agent=") -> basliklar["User-Agent"] = satir.substringAfter('=')
            satir.startsWith("#EXTVLCOPT:http-referrer=") -> basliklar["Referer"] = satir.substringAfter('=')
            satir.isEmpty() || satir.startsWith("#") -> Unit
            else -> {
                val tanim = bilgi ?: continue
                bilgi = null
                val adres = satir.substringBefore('|').trim()
                if (!adres.startsWith("http")) continue
                satir.substringAfter('|', "").split('&').forEach { ek ->
                    val deger = ek.substringAfter('=', "")
                    when (ek.substringBefore('=').lowercase()) {
                        "user-agent" -> basliklar["User-Agent"] = deger
                        "referer" -> basliklar["Referer"] = deger
                    }
                }
                val ozellikler = OZELLIK.findAll(tanim).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                val ad = tanim.replace(OZELLIK, "").substringAfter(',', "").trim().take(60)
                val grup = ozellikler["group-title"].orEmpty().trim()
                val anahtar = kanalAnahtari(ad)
                if (anahtar.isEmpty() || ucretliMi(ad, grup) || !gorulen.add(anahtar)) continue
                sonuc += Kanal(anahtar, ad, grup, ozellikler["tvg-logo"].orEmpty(), adres, basliklar.toMap())
            }
        }
    }
    return sonuc
}

internal object DarkTvCanli {
    private const val ADRES_ANAHTARI = "darktv_canli_adres"
    private const val LISTE_ANAHTARI = "darktv_canli_liste"

    private val _kanallar = MutableStateFlow<List<Kanal>>(emptyList())
    val kanallar: StateFlow<List<Kanal>> = _kanallar.asStateFlow()
    private val _yukleniyor = MutableStateFlow(false)
    val yukleniyor: StateFlow<Boolean> = _yukleniyor.asStateFlow()
    private var okunanAdres = ""

    /** Önce telefondaki kopyayı gösterir, sonra listeyi yeniden indirir. */
    suspend fun yukle(adres: String) {
        if (adres != okunanAdres) {
            okunanAdres = adres
            val eski = if (CollectionStorage.loadDarkTv(ADRES_ANAHTARI) == adres) {
                CollectionStorage.loadDarkTv(LISTE_ANAHTARI).orEmpty()
            } else {
                ""
            }
            _kanallar.value = m3uOku(eski)
        }
        if (!adres.startsWith("http")) return
        _yukleniyor.value = true
        try {
            val metin = httpGetTextWithHeaders(adres, mapOf("User-Agent" to "DarkMobil/1.0"))
            val yeni = m3uOku(metin)
            if (yeni.isNotEmpty()) {
                _kanallar.value = yeni
                CollectionStorage.saveDarkTv(LISTE_ANAHTARI, metin)
                CollectionStorage.saveDarkTv(ADRES_ANAHTARI, adres)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // İnternet yoksa telefondaki kopya kalır
        } finally {
            _yukleniyor.value = false
        }
    }
}
