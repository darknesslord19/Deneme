package com.nuvio.app.darktv

import androidx.compose.runtime.mutableStateMapOf
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.streams.StreamAutoPlayMode
import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.collection.CollectionSource
import com.nuvio.app.features.collection.CollectionStorage
import com.nuvio.app.features.collection.TmdbCollectionFilters
import com.nuvio.app.features.collection.TmdbCollectionSourceResolver
import com.nuvio.app.features.collection.catalogRouteKey
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.plugins.AddPluginRepositoryResult
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import com.nuvio.app.features.watchprogress.WatchProgressClock
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Ana sayfadaki bir panel satırı: kutulu satır ya da afiş rafı. */
internal data class DarkTvSatir(
    val id: String,
    val kutular: Collection? = null,
    val raf: HomeCatalogSection? = null,
    val top10: Boolean = false,
    /** "Ekstra" satırındaki kutuların paneldeki sırası; yalnız o satırda dolu olur. */
    val ekstraSira: List<String>? = null,
)

/** Panelden, eklentilerin kendi kataloğu için yapılan ayar. */
internal data class DarkTvKatalogAyari(val ad: String?, val gizli: Boolean, val sira: Int)

internal data class DarkTvPanelDurumu(
    val satirlar: List<DarkTvSatir> = emptyList(),
    val kataloglar: Map<String, DarkTvKatalogAyari> = emptyMap(),
    val ekstraGizli: Boolean = false,
) {
    fun katalog(tur: String, id: String): DarkTvKatalogAyari? = kataloglar["$tur|$id"]
}

/**
 * Dark Mobil yönetim panelinin dosyalarını (eklentiler.json, kategoriler.json) uygulamaya uygular.
 * TV sürümündeki RemoteSources ve Kategoriler ile aynı kuralları izler.
 */
internal object DarkTvPanel {
    const val ON_EK = "darknes-"
    private const val LISTE_ID = "${ON_EK}liste"
    private const val KOK =
        "https://raw.githubusercontent.com/darknesslord19/DarkTV-Mobil-W/main/uzaktan"
    private const val YENILEME_ARASI_MS = 10 * 60 * 1000L

    @Serializable
    private data class Kayit(
        val eklentiler: Map<String, String> = emptyMap(),
        val pluginler: Map<String, String> = emptyMap(),
        val kategoriler: String? = null,
        val kimlikler: Map<String, Int> = emptyMap(),
        val gorseller: Map<String, String> = emptyMap(),
        val gorunum: String? = null,
        /** Uygulamaya en son işlenen otomatik kaynak seçimi. */
        val islenenOtomatik: Boolean? = null,
    )

    private class Platform(val id: Int, val ad: String, val logo: String?, val bolge: String) {
        fun esit(deger: String) = id.toString() == deger || ad.equals(deger, ignoreCase = true)
    }

    private val log = Logger.withTag("DarkTvPanel")
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val _durum = MutableStateFlow(DarkTvPanelDurumu())
    val durum: StateFlow<DarkTvPanelDurumu> = _durum.asStateFlow()

    private val _gorunum = MutableStateFlow(DarkTvGorunum())
    val gorunum: StateFlow<DarkTvGorunum> = _gorunum.asStateFlow()

    // Kutu kimliğine göre yüzler; ekrandaki kutular değişince kendiliğinden yenilenir
    val kapaklar = mutableStateMapOf<String, DarkTvKapak>()
    val platformlar = mutableStateMapOf<String, DarkTvPlatform>()
    private var kayit = Kayit()
    private var isim: Job? = null
    private var sonYenileme = 0L

    /** Uygulama açılınca ve ana sayfaya dönülünce çağrılır; en fazla on dakikada bir yeniler. */
    /** Açılışta, daha ağ yanıtı gelmeden son kayıtlı görünümü yükler. */
    fun kayitliGorunumuYukle() {
        runCatching {
            CollectionStorage.loadPanel()
                ?.let { json.decodeFromString<Kayit>(it).gorunum }
                ?.let { _gorunum.value = json.decodeFromString<DarkTvGorunum>(it) }
        }
    }

    fun baslat() {
        val simdi = WatchProgressClock.nowEpochMs()
        if (isim?.isActive == true || (sonYenileme > 0 && simdi - sonYenileme < YENILEME_ARASI_MS)) return
        isim = scope.launch {
            kayit = CollectionStorage.loadPanel()
                ?.let { metin -> runCatching { json.decodeFromString<Kayit>(metin) }.getOrNull() } ?: Kayit()
            guvenli("kayıtlı görünüm") { kayit.gorunum?.let(::gorunumuUygula) }
            val gorunumIsi = launch {
                guvenli("görünüm") {
                    val yeni = indir("$KOK/gorunum.json")
                    gorunumuUygula(yeni)
                    kaydet { it.copy(gorunum = yeni) }
                }
            }
            val eklentiIsi = launch { guvenli("eklentiler") { eklentileriUygula() } }
            guvenli("kategoriler") {
                val onceki = kayit.kategoriler
                if (onceki != null && _durum.value.satirlar.isEmpty()) kategorileriUygula(onceki)
                val yeni = indir("$KOK/kategoriler.json")
                if (yeni != onceki) {
                    kategorileriUygula(yeni)
                    kaydet { it.copy(kategoriler = yeni) }
                }
                sonYenileme = WatchProgressClock.nowEpochMs()
            }
            eklentiIsi.join()
            gorunumIsi.join()
        }
    }

    private suspend fun guvenli(ad: String, is_: suspend () -> Unit) {
        try {
            is_()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log.w(e) { "Panel: $ad uygulanamadı" }
        }
    }

    private fun kaydet(degisim: (Kayit) -> Kayit) {
        kayit = degisim(kayit)
        CollectionStorage.savePanel(json.encodeToString(kayit))
    }

    private suspend fun indir(adres: String): String {
        var hata: Throwable? = null
        repeat(3) { deneme ->
            try {
                return httpGetText("$adres?t=${WatchProgressClock.nowEpochMs()}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                hata = e
                delay(1_000L * (deneme + 1))
            }
        }
        throw hata ?: IllegalStateException("Liste alınamadı")
    }

    // --- Görünüm ve oynatma

    private fun gorunumuUygula(metin: String) {
        val yeni = json.decodeFromString<DarkTvGorunum>(metin)
        _gorunum.value = yeni
        // Ayar uygulamada görünüyorsa kullanıcının seçimi, panelde değişene kadar korunur
        val otomatik = yeni.oynatma.otomatik
        if (!yeni.oynatma.ayarGoster || kayit.islenenOtomatik != otomatik) {
            PlayerSettingsRepository.setStreamAutoPlayMode(
                if (otomatik) StreamAutoPlayMode.FIRST_STREAM else StreamAutoPlayMode.MANUAL,
            )
            if (otomatik) {
                PlayerSettingsRepository.setAutoSwitchPlaybackEngineOnError(false)
                PlayerSettingsRepository.setStreamAutoPlayFallbackMaxSources(6)
                PlayerSettingsRepository.setStreamAutoPlayTimeoutSeconds(6)
            }
            PlayerSettingsRepository.setStreamAutoPlayFallbackOnFailure(otomatik)
            if (kayit.islenenOtomatik != otomatik) kaydet { it.copy(islenenOtomatik = otomatik) }
        }
    }

    // --- Eklentiler: listeden eklenenler listeden çıkınca silinir, elle eklenenlere dokunulmaz

    private suspend fun eklentileriUygula() {
        val liste = json.parseToJsonElement(indir("$KOK/eklentiler.json")) as JsonObject
        val eklentiler = liste.adresler("addons") ?: return
        val pluginler = liste.adresler("plugins")?.mapNotNull(::mobilAdresi)?.toSet() ?: return

        AddonRepository.initialize()
        val kalanEklentiler = kayit.eklentiler.toMutableMap()
        (kayit.eklentiler - eklentiler).forEach { (istenen, kurulu) ->
            AddonRepository.removeAddon(kurulu)
            kalanEklentiler.remove(istenen)
        }
        eklentiler.forEach { adres ->
            val kurulu = AddonRepository.uiState.value.addons.map { it.manifestUrl }
            if (kalanEklentiler[adres] in kurulu || adres in kurulu) return@forEach
            when (val sonuc = AddonRepository.addAddon(adres)) {
                is AddAddonResult.Success -> kalanEklentiler[adres] = sonuc.manifest.transportUrl
                else -> log.w { "Eklenti eklenemedi: $adres" }
            }
        }
        kaydet { it.copy(eklentiler = kalanEklentiler) }

        PluginRepository.initialize()
        val kalanPluginler = kayit.pluginler.toMutableMap()
        (kayit.pluginler - pluginler).forEach { (istenen, kurulu) ->
            PluginRepository.removeRepository(kurulu)
            kalanPluginler.remove(istenen)
        }
        pluginler.forEach { adres ->
            val kurulu = PluginRepository.uiState.value.repositories.map { it.manifestUrl }
            if (kalanPluginler[adres] in kurulu || adres in kurulu) return@forEach
            when (val sonuc = PluginRepository.addRepository(adres)) {
                is AddPluginRepositoryResult.Success -> kalanPluginler[adres] = sonuc.repository.manifestUrl
                else -> log.w { "Plugin deposu eklenemedi: $adres" }
            }
        }
        kaydet { it.copy(pluginler = kalanPluginler) }
    }

    /** Mobil sürüm CloudStream depolarını çalıştırmaz; Nuvio karşılığı bilinen depo onunla değiştirilir. */
    private fun mobilAdresi(adres: String): String? = when {
        adres.contains("repo.bigbullapp.com") -> "https://repo.bigbullapp.com/nuvio/manifest.json"
        adres.substringBefore('?').endsWith("manifest.json") -> adres
        else -> null
    }

    // --- Kategoriler

    private suspend fun kategorileriUygula(metin: String) {
        val liste = json.parseToJsonElement(metin) as JsonObject
        val satirlar = liste.nesneler("satirlar")
        val kataloglar = liste.nesneler("kataloglar").mapIndexed { sira, k ->
            "${k.yazi("tur")}|${k.yazi("id")}" to
                DarkTvKatalogAyari(k.yazi("ad").ifBlank { null }, k.mantik("gizli"), sira)
        }.toMap()
        val tmdbPlatformlari = platformListesi()
        val ekstraGizli = liste.nesneler("gizliSatirlar")
            .any { (it["satir"] as? JsonObject)?.yazi("id") == "ekstra" }

        val yeniKapaklar = mutableMapOf<String, DarkTvKapak>()
        val yeniPlatformlar = mutableMapOf<String, DarkTvPlatform>()
        val kutulu = satirlar.filter { it.yazi("tip") == "klasor" }.mapNotNull { satir ->
            val kutular = satir.nesneler("klasorler").mapNotNull { k ->
                val kutu = klasor(satir.yazi("id"), k, tmdbPlatformlari) ?: return@mapNotNull null
                val platform = DarkTvPlatformlar.bul(k.yazi("gorsel"), KOK)
                if (platform != null) {
                    yeniPlatformlar[kutu.id] = platform
                } else if (kutu.coverImageUrl == null) {
                    yeniKapaklar[kutu.id] = DarkTvKapaklar.bul(k.yazi("ad"), k.yazi("ton"), k.yazi("ikon"))
                        .copy(gorsel = kayit.gorseller[gorselAnahtari(kutu)])
                }
                kutu
            }
            if (kutular.isEmpty()) null else Collection(
                id = "$ON_EK${satir.yazi("id")}",
                title = satir.yazi("ad"),
                showAllTab = false,
                folders = kutular,
            )
        }.associateBy { it.id }
        val rafKaynaklari = satirlar.filter { it.yazi("tip") != "klasor" }.mapNotNull { satir ->
            rafKaynagi(satir, tmdbPlatformlari)?.let { satir.yazi("id") to it }
        }.toMap()
        // Raflardaki "Tümü" sayfası bu gizli koleksiyondan açılır
        val listeler = Collection(
            id = LISTE_ID,
            title = "Listeler",
            showAllTab = false,
            folders = satirlar.mapNotNull { satir ->
                rafKaynaklari[satir.yazi("id")]?.let { kaynak ->
                    CollectionFolder(id = satir.yazi("id"), title = satir.yazi("ad"), sources = listOf(kaynak))
                }
            },
        )
        kapaklar.keys.filterNot { it in yeniKapaklar }.forEach { kapaklar.remove(it) }
        kapaklar.putAll(yeniKapaklar)
        platformlar.keys.filterNot { it in yeniPlatformlar }.forEach { platformlar.remove(it) }
        platformlar.putAll(yeniPlatformlar)
        CollectionRepository.initialize()
        val mevcut = CollectionRepository.collections.value
        val sonuc = kutulu.values + listeler + mevcut.filterNot { it.id.startsWith(ON_EK) }
        if (sonuc != mevcut) CollectionRepository.setCollections(sonuc)

        val eskiRaflar = _durum.value.satirlar.associateBy { it.id }
        val raflar = eskiRaflar.mapNotNull { (id, satir) -> satir.raf?.let { id to it } }.toMap().toMutableMap()
        fun yayinla() {
            _durum.value = DarkTvPanelDurumu(
                satirlar = satirlar.mapNotNull { satir ->
                    val id = satir.yazi("id")
                    val koleksiyon = kutulu["$ON_EK$id"]
                    when {
                        id == "ekstra" -> DarkTvSatir(id, ekstraSira = satir.yazilar("sira"))
                        koleksiyon != null -> DarkTvSatir(id, kutular = koleksiyon)
                        id in rafKaynaklari -> raflar[id]?.let { DarkTvSatir(id, raf = it.copy(title = satir.yazi("ad")), top10 = satir.yazi("tip") == "top10") }
                        else -> null
                    }
                },
                kataloglar = kataloglar,
                ekstraGizli = ekstraGizli,
            )
        }
        yayinla()

        val sinir = Semaphore(4)
        coroutineScope {
            launch { guvenli("kategori görselleri") { gorselleriBul(kutulu.values.flatMap { it.folders }) } }
            satirlar.filter { it.yazi("id") in rafKaynaklari }.chunked(4).forEach { grup ->
                grup.map { satir ->
                    async {
                        val id = satir.yazi("id")
                        val kaynak = rafKaynaklari.getValue(id)
                        sinir.withPermit {
                            id to runCatching { raf(satir, kaynak) }.getOrNull()
                        }
                    }
                }.awaitAll().forEach { (id, raf) -> if (raf != null) raflar[id] = raf }
                yayinla()
            }
        }
    }

    private fun gorselAnahtari(kutu: CollectionFolder): String =
        "${kutu.id}|${kutu.sources.firstOrNull()?.catalogRouteKey()}"

    /** Kategori kutularına kendi listelerinden birer film görseli seçer; aynı film iki kutuda görünmez. */
    private suspend fun gorselleriBul(kutular: List<CollectionFolder>) {
        val eksik = kutular.filter { kapaklar[it.id]?.gorsel == null && it.id in kapaklar }
        if (eksik.isEmpty()) return
        val kullanilan = kapaklar.values.mapNotNull { it.gorsel }.toMutableSet()
        val bulunan = mutableMapOf<String, String>()
        eksik.chunked(4).forEach { grup ->
            coroutineScope {
                grup.map { kutu ->
                    async {
                        kutu to runCatching {
                            kutu.sources.firstOrNull()?.let { TmdbCollectionSourceResolver.resolve(it) }?.items.orEmpty()
                                .mapNotNull { it.banner?.replace("/w1280/", "/w780/") }
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll()
            }.forEach { (kutu, adresler) ->
                val adres = adresler.firstOrNull(kullanilan::add) ?: adresler.firstOrNull() ?: return@forEach
                bulunan[gorselAnahtari(kutu)] = adres
                kapaklar[kutu.id]?.let { kapaklar[kutu.id] = it.copy(gorsel = adres) }
            }
        }
        val gecerli = kutular.map(::gorselAnahtari).toSet()
        kaydet { it.copy(gorseller = it.gorseller.filterKeys { k -> k in gecerli } + bulunan) }
    }

    private suspend fun raf(satir: JsonObject, kaynak: CollectionSource): HomeCatalogSection? {
        val sayfa = TmdbCollectionSourceResolver.resolve(kaynak)
        val ogeler = if (satir.yazi("tip") == "top10") sayfa.items.take(10) else sayfa.items
        if (ogeler.isEmpty()) return null
        return HomeCatalogSection(
            key = "darktv_${satir.yazi("id")}",
            title = satir.yazi("ad"),
            subtitle = "",
            addonName = "",
            target = CatalogTarget.CollectionSource(
                collectionId = LISTE_ID,
                folderId = satir.yazi("id"),
                sourceKey = kaynak.catalogRouteKey(),
                contentType = if (satir.yazi("tur") == "dizi") "series" else "movie",
                supportsPagination = true,
            ),
            items = ogeler,
            hasMore = true,
        )
    }

    private suspend fun rafKaynagi(satir: JsonObject, platformlar: List<Platform>): CollectionSource? {
        val dizi = satir.yazi("tur") == "dizi"
        val sirala = when {
            satir.yazi("sirala") != "yeni" -> POPULER
            dizi -> "first_air_date.desc"
            else -> "primary_release_date.desc"
        }
        return kaynak(satir.yazi("ad"), dizi, satir.yazi("filtre"), satir.yazi("deger"), sirala, null, platformlar)
    }

    private suspend fun klasor(satirId: String, k: JsonObject, platformlar: List<Platform>): CollectionFolder? {
        val filtre = k.yazi("filtre")
        val deger = k.yazi("deger")
        val gorsel = k.yazi("gorsel")
        val kaynaklar = if (filtre == "platform") {
            listOfNotNull(
                kaynak("Yeni Filmler", false, filtre, deger, "primary_release_date.desc", null, platformlar),
                kaynak("Yeni Diziler", true, filtre, deger, "first_air_date.desc", null, platformlar),
                kaynak("Popüler Filmler", false, filtre, deger, POPULER, null, platformlar),
                kaynak("Popüler Diziler", true, filtre, deger, POPULER, null, platformlar),
                kaynak("Yüksek Puanlı Filmler", false, filtre, deger, "vote_average.desc", 100, platformlar),
                kaynak("Yüksek Puanlı Diziler", true, filtre, deger, "vote_average.desc", 100, platformlar),
            )
        } else {
            // Tür kimlikleri film ve dizide farklıdır; dizi karşılığı yoksa dizi rafı eklenmez
            val diziDegeri = if (filtre == "tur") k.yazi("dizideger").ifBlank { null } else deger
            listOfNotNull(
                kaynak("Popüler Filmler", false, filtre, deger, POPULER, null, platformlar),
                diziDegeri?.let { kaynak("Popüler Diziler", true, filtre, it, POPULER, null, platformlar) },
            )
        } + k.nesneler("raflar").mapNotNull {
            kaynak(it.yazi("ad"), it.yazi("tur") == "dizi", it.yazi("filtre"), it.yazi("deger"), POPULER, null, platformlar)
        }
        if (kaynaklar.isEmpty()) return null
        val kapak = when {
            gorsel.startsWith("http") -> gorsel
            // Bu ikisinin görsel dosyası bozuk
            gorsel == "gain" || gorsel == "puhu" -> null
            gorsel.isNotBlank() -> "$KOK/platformlar/$gorsel-cover.webp"
            filtre == "platform" -> platformlar.firstOrNull { it.esit(deger) }?.logo
            else -> null
        }
        return CollectionFolder(
            id = "$ON_EK$satirId-${k.yazi("id")}",
            title = k.yazi("ad"),
            coverImageUrl = kapak,
            tileShape = "landscape",
            hideTitle = true,
            sources = kaynaklar,
        )
    }

    private suspend fun kaynak(
        ad: String,
        dizi: Boolean,
        filtre: String,
        deger: String,
        sirala: String,
        oy: Int?,
        platformlar: List<Platform>,
    ): CollectionSource? {
        if (filtre == "ara") return akilliKaynak(ad, dizi, deger, sirala, platformlar)
        val temel = TmdbCollectionFilters(
            releaseDateLte = CurrentDateProvider.todayIsoDate().takeIf { sirala.endsWith("date.desc") },
            voteCountGte = oy,
        )
        val suzgec = when (filtre) {
            "platform" -> {
                val p = platformlar.firstOrNull { it.esit(deger) }
                val id = p?.id ?: deger.toIntOrNull() ?: return null
                // Türkiye'de olmayan platformlar için ABD kataloğu kullanılır
                temel.copy(withWatchProviders = id.toString(), watchRegion = p?.bolge ?: "US")
            }
            "tur" -> temel.copy(withGenres = deger)
            "dil" -> temel.copy(withOriginalLanguage = deger)
            "sirket" -> temel.copy(withCompanies = deger)
            "anahtar" -> temel.copy(
                withKeywords = deger.takeIf { it.all { c -> c.isDigit() || c == '|' } }
                    ?: (anahtarKimligi(deger) ?: return null).toString(),
            )
            else -> return null
        }
        return CollectionSource(
            provider = "tmdb",
            tmdbSourceType = "DISCOVER",
            title = ad,
            mediaType = if (dizi) "TV" else "MOVIE",
            sortBy = sirala,
            filters = suzgec,
        )
    }

    /** Panelde yalnızca bir isim yazıldığında: tür, film serisi ya da TMDB konu etiketi olarak aranır. */
    private suspend fun akilliKaynak(
        ad: String,
        dizi: Boolean,
        yazi: String,
        sirala: String,
        platformlar: List<Platform>,
    ): CollectionSource? {
        val aranan = yazi.trim().kucukTr().substringBefore(',').trim()
            .replace(Regex("\\s+(filmleri|filmler|film|dizileri|diziler|dizi|serisi)$"), "")
        turler[aranan]?.let { (filmTuru, diziTuru) ->
            val kimlik = if (dizi) diziTuru ?: return null else filmTuru
            return kaynak(ad, dizi, "tur", kimlik, sirala, null, platformlar)
        }
        ingilizce[aranan]?.let { return kaynak(ad, dizi, "anahtar", it, sirala, null, platformlar) }
        if (!dizi) {
            kimlik("seri", aranan) { "search/collection?language=tr-TR&query=$it" }?.let { seri ->
                return CollectionSource(
                    provider = "tmdb",
                    tmdbSourceType = "COLLECTION",
                    title = ad,
                    tmdbId = seri,
                    mediaType = "MOVIE",
                    sortBy = "original",
                )
            }
        }
        return kaynak(ad, dizi, "anahtar", aranan, sirala, null, platformlar)
    }

    private suspend fun anahtarKimligi(ad: String): Int? = kimlik("anahtar", ad) { "search/keyword?query=$it" }

    private suspend fun kimlik(tur: String, ad: String, yol: (String) -> String): Int? {
        kayit.kimlikler["$tur|$ad"]?.let { return it }
        val sonuclar = tmdb(yol(ad.encodeURLParameter())) ?: return null
        val secilen = (sonuclar.firstOrNull { it.yazi("name").equals(ad, ignoreCase = true) } ?: sonuclar.firstOrNull())
            ?.yazi("id")?.toIntOrNull() ?: return null
        kaydet { it.copy(kimlikler = it.kimlikler + ("$tur|$ad" to secilen)) }
        return secilen
    }

    private suspend fun platformListesi(): List<Platform> = listOf("TR", "US").flatMap { bolge ->
        listOf("movie", "tv").flatMap { tur ->
            tmdb("watch/providers/$tur?watch_region=$bolge").orEmpty().mapNotNull {
                Platform(
                    id = it.yazi("provider_id").toIntOrNull() ?: return@mapNotNull null,
                    ad = it.yazi("provider_name"),
                    logo = it.yazi("logo_path").takeIf { yol -> yol.startsWith("/") }
                        ?.let { yol -> "https://image.tmdb.org/t/p/original$yol" },
                    bolge = bolge,
                )
            }
        }
    }

    private suspend fun tmdb(yol: String): List<JsonObject>? {
        val anahtar = TmdbSettingsRepository.effectiveApiKey().ifBlank { return null }
        return try {
            (json.parseToJsonElement(httpGetText("https://api.themoviedb.org/3/$yol&api_key=$anahtar")) as JsonObject)
                .nesneler("results")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log.w { "TMDB isteği başarısız: ${yol.substringBefore('?')}" }
            null
        }
    }

    private fun JsonObject.yazilar(ad: String): List<String> =
        (this[ad] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

    private fun JsonObject.yazi(ad: String): String = (this[ad] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.mantik(ad: String): Boolean = (this[ad] as? JsonPrimitive)?.booleanOrNull == true
    private fun JsonObject.nesneler(ad: String): List<JsonObject> =
        (this[ad] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
    private fun JsonObject.adresler(ad: String): Set<String>? = (this[ad] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }?.toSet()

    private const val POPULER = "popularity.desc"

    // Ad: film tür kimliği, dizi tür kimliği
    private val turler = mapOf(
        "aksiyon" to ("28" to "10759"),
        "macera" to ("12" to "10759"),
        "animasyon" to ("16" to "16"),
        "komedi" to ("35" to "35"),
        "suç" to ("80" to "80"),
        "belgesel" to ("99" to "99"),
        "dram" to ("18" to "18"),
        "aile" to ("10751" to "10751"),
        "fantastik" to ("14" to "10765"),
        "tarih" to ("36" to null),
        "korku" to ("27" to null),
        "gizem" to ("9648" to "9648"),
        "romantik" to ("10749" to null),
        "bilim kurgu" to ("878" to "10765"),
        "bilimkurgu" to ("878" to "10765"),
        "gerilim" to ("53" to null),
        "savaş" to ("10752" to "10768"),
        "western" to ("37" to "37"),
        "vahşi batı" to ("37" to "37"),
    )

    // TMDB konu etiketleri İngilizcedir; sık yazılan Türkçe adlar çevrilir
    private val ingilizce = mapOf(
        "cadı" to "witch",
        "cadılı" to "witch",
        "cadılar" to "witch",
        "vampir" to "vampire",
        "vampirli" to "vampire",
        "vampirler" to "vampire",
        "orman" to "forest",
        "ormanlı" to "forest",
        "dinozor" to "dinosaur",
        "dinozorlu" to "dinosaur",
        "dinazor" to "dinosaur",
        "dinazorlu" to "dinosaur",
        "zombi" to "zombie",
        "zombili" to "zombie",
        "uzaylı" to "alien",
        "uzaylılar" to "alien",
        "uzay" to "space",
        "büyü" to "magic",
        "büyücü" to "wizard",
        "ejderha" to "dragon",
        "ejderhalı" to "dragon",
        "köpek balığı" to "shark",
        "köpek" to "dog",
        "kedi" to "cat",
        "korsan" to "pirate",
        "robot" to "robot",
        "hayalet" to "ghost",
        "hayaletli" to "ghost",
        "şeytan" to "demon",
        "ada" to "island",
        "deniz" to "sea",
        "okul" to "high school",
        "yarış" to "car race",
        "süper kahraman" to "superhero",
        "canavar" to "monster",
        "zaman yolculuğu" to "time travel",
        "soygun" to "heist",
        "mafya" to "mafia",
        "casus" to "spy",
    )
}
