package com.nuvio.app.darktv.muzik

import com.nuvio.app.darktv.DarkTvMuzikAyari
import com.nuvio.app.features.addons.httpGetTextWithHeaders
import com.nuvio.app.features.collection.CollectionStorage
import com.nuvio.app.features.watchprogress.WatchProgressClock
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Müzik alanının verisi: radyo listesi, telefondaki şarkılar, favoriler ve son çalınanlar. */
internal object DarkTvMuzik {
    /** Android tarafı uygulama açılırken yerleştirir. */
    var motor: MuzikMotoru? = null

    private const val SAYFA = 500
    private const val EN_COK_SAYFA = 8
    private const val GUN_MS = 24 * 60 * 60 * 1_000L
    private const val LISTE_ANAHTARI = "darktv_radyolar"
    private const val KAYIT_ANAHTARI = "darktv_muzik"
    private val sunucular = listOf("de1", "de2", "fi1", "all")
    private val kimlik = mapOf("User-Agent" to "DarkMobil/1.0")

    @Serializable
    private data class Istasyon(
        val stationuuid: String = "",
        val name: String = "",
        val url: String = "",
        val url_resolved: String = "",
        val favicon: String = "",
        val tags: String = "",
        val state: String = "",
        val hls: Int = 0,
    )

    @Serializable
    private data class RadyoKaydi(val zaman: Long = 0, val liste: List<Parca> = emptyList())

    @Serializable
    private data class SozYaniti(val plainLyrics: String? = null, val syncedLyrics: String? = null)

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    private val _radyolar = MutableStateFlow<List<Parca>>(emptyList())
    val radyolar: StateFlow<List<Parca>> = _radyolar.asStateFlow()
    private val _radyoYukleniyor = MutableStateFlow(false)
    val radyoYukleniyor: StateFlow<Boolean> = _radyoYukleniyor.asStateFlow()
    private val _telefon = MutableStateFlow<List<Parca>?>(null)
    val telefon: StateFlow<List<Parca>?> = _telefon.asStateFlow()
    private val _kayit = MutableStateFlow(MuzikKaydi())
    val kayit: StateFlow<MuzikKaydi> = _kayit.asStateFlow()

    /** Büyük oynatıcı açık mı; ana sayfadaki küçük oynatıcı da bunu kullanır. */
    val oynaticiAcik = MutableStateFlow(false)

    private var kayitOkundu = false
    private var radyoIsi: Job? = null
    private var radyoZamani = 0L

    fun kaydiOku() {
        if (kayitOkundu) return
        kayitOkundu = true
        CollectionStorage.loadDarkTv(KAYIT_ANAHTARI)?.let { metin ->
            runCatching { json.decodeFromString<MuzikKaydi>(metin) }.getOrNull()?.let { _kayit.value = it }
        }
    }

    fun radyolariYukle() {
        val simdi = WatchProgressClock.nowEpochMs()
        if (radyoIsi?.isActive == true || (radyoZamani > 0 && simdi - radyoZamani < GUN_MS)) return
        _radyoYukleniyor.value = true
        radyoIsi = scope.launch {
            try {
                if (_radyolar.value.isEmpty()) {
                    val eski = CollectionStorage.loadDarkTv(LISTE_ANAHTARI)
                        ?.let { metin -> runCatching { json.decodeFromString<RadyoKaydi>(metin) }.getOrNull() }
                    if (eski != null && eski.liste.isNotEmpty()) {
                        _radyolar.value = eski.liste
                        radyoZamani = eski.zaman
                    }
                }
                if (_radyolar.value.isEmpty() || simdi - radyoZamani >= GUN_MS) {
                    val yeni = radyolariIndir()
                    if (yeni.isNotEmpty()) {
                        _radyolar.value = yeni
                        radyoZamani = simdi
                        CollectionStorage.saveDarkTv(LISTE_ANAHTARI, json.encodeToString(RadyoKaydi(simdi, yeni)))
                    }
                }
            } finally {
                _radyoYukleniyor.value = false
            }
        }
    }

    private suspend fun radyolariIndir(): List<Parca> {
        for (sunucu in sunucular) {
            val istasyonlar = mutableListOf<Istasyon>()
            val tamam = guvenli {
                for (sayfa in 0 until EN_COK_SAYFA) {
                    val metin = httpGetTextWithHeaders(
                        "https://$sunucu.api.radio-browser.info/json/stations/search?countrycode=TR&hidebroken=true" +
                            "&order=clickcount&reverse=true&limit=$SAYFA&offset=${sayfa * SAYFA}",
                        kimlik,
                    )
                    val gelen = json.decodeFromString<List<Istasyon>>(metin)
                    istasyonlar += gelen
                    if (gelen.size < SAYFA) break
                }
                true
            }
            if (tamam == true && istasyonlar.isNotEmpty()) return parcalaraCevir(istasyonlar)
        }
        return emptyList()
    }

    private fun parcalaraCevir(istasyonlar: List<Istasyon>): List<Parca> {
        val gorulen = mutableSetOf<String>()
        return istasyonlar.mapNotNull { i ->
            val adres = i.url_resolved.ifBlank { i.url }.trim()
            val ad = i.name.replace(Regex("\\s+"), " ").trim().take(60)
            if (ad.isEmpty() || !adres.startsWith("http")) return@mapNotNull null
            val anahtar = radyoAnahtari(i.name).ifEmpty { i.stationuuid }
            if (!gorulen.add(anahtar)) return@mapNotNull null
            val tur = radyoTuru(ad, i.tags)
            Parca(
                id = "$RADYO_ONEKI$anahtar",
                ad = ad,
                alt = listOf(tur, i.state.trim().take(24)).filter { it.isNotEmpty() }.joinToString(" · "),
                adres = adres,
                yedek = i.url.trim().takeIf { it.startsWith("http") && it != adres },
                kapak = i.favicon.trim().takeIf { it.startsWith("http") },
                canli = true,
                hls = i.hls == 1 || ".m3u8" in adres,
                tur = tur,
                listeNo = i.stationuuid,
            )
        }
    }

    /** Listeyi sağlayan açık rehber, en çok dinlenenleri bu bildirimle sıralar. */
    fun dinlemeBildir(parca: Parca) {
        if (!parca.canli || parca.listeNo.isEmpty()) return
        scope.launch {
            guvenli { httpGetTextWithHeaders("https://de1.api.radio-browser.info/json/url/${parca.listeNo}", kimlik) }
        }
    }

    fun telefonuOku() {
        val motor = motor ?: return
        if (!motor.izinVar()) return
        scope.launch { guvenli { motor.telefonSarkilari() }?.let { _telefon.value = it } }
    }

    fun favoriDegistir(parca: Parca) = kaydet { kayit ->
        val vardi = kayit.favoriler.any { it.id == parca.id }
        kayit.copy(favoriler = if (vardi) kayit.favoriler.filterNot { it.id == parca.id } else listOf(parca) + kayit.favoriler)
    }

    fun calindi(parca: Parca) = kaydet { kayit ->
        kayit.copy(son = (listOf(parca) + kayit.son.filterNot { it.id == parca.id }).take(20))
    }

    fun ekoKaydet(bantlar: List<Int>) = kaydet { it.copy(eko = bantlar) }

    private fun kaydet(degisim: (MuzikKaydi) -> MuzikKaydi) {
        kaydiOku()
        _kayit.update(degisim)
        CollectionStorage.saveDarkTv(KAYIT_ANAHTARI, json.encodeToString(_kayit.value))
    }

    /** Şarkının sözleri; radyoda yayının gönderdiği "sanatçı - şarkı" yazısından aranır. */
    suspend fun sozler(parca: Parca, yayin: String?): Sozler? {
        val (sanatci, sarki) = if (parca.canli) {
            val parcalar = yayin?.split(" - ", limit = 2)?.map { it.trim() }.orEmpty()
            if (parcalar.size < 2) return null
            parcalar[0] to parcalar[1]
        } else {
            parca.alt to parca.ad
        }
        if (sarki.isBlank()) return null
        val metin = guvenli {
            httpGetTextWithHeaders(
                "https://lrclib.net/api/search?track_name=${sarki.encodeURLParameter()}&artist_name=${sanatci.encodeURLParameter()}",
                kimlik,
            )
        } ?: return null
        val sonuclar = runCatching { json.decodeFromString<List<SozYaniti>>(metin) }.getOrNull().orEmpty()
        // Radyoda şarkının neresinde olunduğu bilinmez; zamanlı sözler yalnızca telefondaki şarkıda kullanılır
        if (!parca.canli) {
            sonuclar.firstNotNullOfOrNull { it.syncedLyrics?.let(::zamanliSozler)?.takeIf { l -> l.isNotEmpty() } }
                ?.let { return Sozler(it, zamanli = true) }
        }
        val duz = sonuclar.firstNotNullOfOrNull { it.plainLyrics?.takeIf { s -> s.isNotBlank() } } ?: return null
        return Sozler(duz.lines().map { SozSatiri(0, it.trim()) }, zamanli = false)
    }

    private suspend fun <T> guvenli(islem: suspend () -> T): T? = try {
        islem()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        null
    }
}

internal const val RADYO_ONEKI = "radyo-"

/** Panel aynı kuralla (panel.html, radyoAnahtari) gizlenecek radyoyu seçer; ikisi birlikte değişmelidir. */
internal fun radyoAnahtari(ad: String): String = buildString {
    for (harf in ad) {
        when (harf) {
            'İ', 'I', 'ı', 'î', 'Î' -> append('i')
            'ş', 'Ş' -> append('s')
            'ğ', 'Ğ' -> append('g')
            'ü', 'Ü', 'û', 'Û' -> append('u')
            'ö', 'Ö' -> append('o')
            'ç', 'Ç' -> append('c')
            'â', 'Â' -> append('a')
            in 'A'..'Z' -> append(harf + 32)
            in 'a'..'z', in '0'..'9' -> append(harf)
            else -> Unit
        }
    }
}

/** Sıra önemlidir: ilk uyan tür seçilir. Dört harf ve üstü sözlerde kelimenin başı yeter. */
private val turKurallari = listOf(
    "Haber" to listOf("haber", "news", "ntv", "cnn", "talk", "bloomberg"),
    "Spor" to listOf("spor", "sport", "futbol"),
    "Dini" to listOf("kuran", "quran", "islam", "diyanet", "ilahi", "dini", "religio", "semerkand", "erkam"),
    "Çocuk" to listOf("cocuk", "kids", "children"),
    "Türkü" to listOf("turku", "halk", "folk"),
    "Arabesk" to listOf("arabes", "damar", "fantezi"),
    "Slow" to listOf("slow", "ask", "romanti", "love", "ballad"),
    "Nostalji" to listOf("nostalji", "70s", "80s", "90s", "oldies", "retro", "90lar", "80ler"),
    "Rock" to listOf("rock", "metal", "alternati"),
    "Rap" to listOf("rap", "hiphop", "hip"),
    "Klasik ve caz" to listOf("klasik", "classic", "jazz", "caz", "sanat", "blues"),
    "Dans" to listOf("dance", "dans", "house", "techno", "electro", "elektro", "club", "deep"),
    "Yabancı" to listOf("yabanci", "foreign", "top40", "international", "metro", "power", "virgin", "joy"),
    "Pop" to listOf("pop", "hit", "hits", "turkpop"),
)
private val ayiraclar = Regex("[\\s,;/|._()&+-]+")

private fun radyoTuru(ad: String, etiketler: String): String =
    listOf(ad, etiketler).firstNotNullOfOrNull { metin ->
        val kelimeler = metin.split(ayiraclar).map(::radyoAnahtari)
        turKurallari.firstOrNull { (_, sozler) ->
            sozler.any { soz -> kelimeler.any { it == soz || (soz.length > 3 && it.startsWith(soz)) } }
        }?.first
    } ?: "Karışık"

private val sozZamani = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")

internal fun zamanliSozler(metin: String): List<SozSatiri> = metin.lines().flatMap { satir ->
    val yazi = satir.replace(sozZamani, "").trim()
    sozZamani.findAll(satir).map { z ->
        val (dakika, saniye, kesir) = z.destructured
        SozSatiri(dakika.toLong() * 60_000 + saniye.toLong() * 1_000 + (kesir.padEnd(3, '0').toLongOrNull() ?: 0), yazi)
    }.toList()
}.sortedBy { it.zamanMs }

/** Panelden kapatılan bölümleri ve gizlenen radyoları listeden çıkarır. */
internal fun List<Parca>.gorunenler(ayar: DarkTvMuzikAyari): List<Parca> {
    val gizli = ayar.gizli.toSet()
    return filter { p ->
        if (p.canli) ayar.radyo && p.id.removePrefix(RADYO_ONEKI) !in gizli else ayar.telefon
    }
}

