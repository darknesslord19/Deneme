package com.nuvio.tv

import com.nuvio.tv.domain.model.TmdbCollectionSort
import java.util.Locale
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import android.util.Log
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.tmdb.TmdbCollectionSourceResolver
import com.nuvio.tv.data.local.CollectionsDataStore
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.Collection
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.FolderViewMode
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.TmdbCollectionFilters
import com.nuvio.tv.domain.model.TmdbCollectionMediaType
import com.nuvio.tv.domain.model.TmdbCollectionSource
import com.nuvio.tv.domain.model.TmdbCollectionSourceType
import com.nuvio.tv.domain.model.catalogRowLegacyKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Ana sayfa satırlarını panelden yönetilen uzaktan/kategoriler.json dosyasından kurar. */
@Singleton
class Kategoriler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val collections: CollectionsDataStore,
    private val resolver: TmdbCollectionSourceResolver,
    private val tmdb: com.nuvio.tv.core.tmdb.TmdbMetadataService
) {
    /** Sıradaki her öğe ya bir klasör satırı (collectionId) ya da bir Top 10 rafıdır. */
    data class Satir(val collectionId: String? = null, val top10: CatalogRow? = null)

    private val prefs = context.getSharedPreferences("kategoriler", Context.MODE_PRIVATE)
    private val _satirlar = MutableStateFlow<List<Satir>>(emptyList())
    val satirlar = _satirlar.asStateFlow()

    /** Eklentilerden gelen bir katalog için panelde yapılan ayar. */
    data class KatalogAyari(val ad: String?, val gizli: Boolean, val sira: Int)

    private val _kataloglar = MutableStateFlow<Map<String, KatalogAyari>>(emptyMap())
    val kataloglar = _kataloglar.asStateFlow()

    /** Panelden açılıp kapatılır; açıkken yan menüde Ayarlar ikonu görünmez. */
    private val _ayarlarGizli = MutableStateFlow(prefs.getBoolean("ayarlar_gizli", true))
    val ayarlarGizli = _ayarlarGizli.asStateFlow()

    suspend fun yukle() = withContext(Dispatchers.IO) {
        if (BuildConfig.TMDB_API_KEY.isBlank()) return@withContext
        runCatching {
            val yeni = runCatching { indir("$LISTE?t=${System.currentTimeMillis()}").also { JSONObject(it) } }.getOrNull()
            if (yeni != null) prefs.edit().putString("liste", yeni).apply()
            val metin = yeni ?: prefs.getString("liste", null) ?: return@runCatching
            val liste = JSONObject(metin)
            val gizli = liste.optBoolean("ayarlarGizli", true)
            prefs.edit().putBoolean("ayarlar_gizli", gizli).apply()
            _ayarlarGizli.value = gizli
            _kataloglar.value = liste.optJSONArray("kataloglar")?.nesneler().orEmpty()
                .mapIndexed { sira, k ->
                    catalogRowLegacyKey(k.getString("addon"), k.getString("tur"), k.getString("id")) to
                        KatalogAyari(k.optString("ad").ifBlank { null }, k.optBoolean("gizli"), sira)
                }.toMap()
            val satirlar = liste.getJSONArray("satirlar").nesneler()

            val platformlar by lazy { platformListesi() }
            val klasorSatirlari = satirlar.filter { it.optString("tip") == "klasor" }.mapNotNull { satir ->
                val klasorler = satir.getJSONArray("klasorler").nesneler().mapNotNull { k ->
                    runCatching { klasor(satir.getString("id"), k, platformlar) }.getOrNull()
                }
                if (klasorler.isEmpty()) null else Collection(
                    id = "$ON_EK${satir.getString("id")}",
                    title = satir.getString("ad"),
                    pinToTop = true,
                    viewMode = FolderViewMode.TABBED_GRID,
                    showAllTab = false,
                    folders = klasorler + listOfNotNull(tumuKlasoru(satir, platformlar))
                )
            }
            val mevcut = collections.getCurrentCollections()
            val kapakli = kapaklariHazirla(satirlar, klasorSatirlari)
            // Raf satırlarının tam ekran listeleri; ana sayfada görünmez
            val listeKlasorleri = satirlar.filter { it.optString("tip") != "klasor" }.mapNotNull { satir ->
                val kaynak = runCatching { rafKaynagi(satir, platformlar) }.getOrNull() ?: return@mapNotNull null
                CollectionFolder(id = satir.getString("id"), title = satir.getString("ad"), sources = listOf(kaynak))
            }
            val listeler = if (listeKlasorleri.isEmpty()) emptyList() else listOf(
                Collection(id = LISTE_ID, title = "Listeler", showAllTab = false, folders = listeKlasorleri)
            )
            val sonuc = kapakli + listeler + mevcut.filterNot { it.id.startsWith(ON_EK) }
            if (sonuc != mevcut) collections.setCollections(sonuc)

            val sira = satirlar.map { satir ->
                if (satir.optString("tip") != "klasor") Satir() else Satir(collectionId = "$ON_EK${satir.getString("id")}")
            }.toMutableList()
            _satirlar.value = sira.filter { it.collectionId != null }
            satirlar.forEachIndexed { i, satir ->
                if (satir.optString("tip") == "klasor") return@forEachIndexed
                val raf = runCatching { raf(satir, platformlar) }.getOrNull() ?: return@forEachIndexed
                sira[i] = Satir(top10 = raf)
                _satirlar.value = sira.filter { it.collectionId != null || it.top10 != null }
            }
        }.onFailure { Log.w("Kategoriler", "Kategoriler yüklenemedi", it) }
        Unit
    }

    /** Hazır görseli olmayan kutulara film görselli, renkli kapak üretir. */
    private suspend fun kapaklariHazirla(
        satirlar: List<JSONObject>,
        koleksiyonlar: List<Collection>
    ): List<Collection> = coroutineScope {
        val ayarlar = satirlar.filter { it.optString("tip") == "klasor" }.flatMap { satir ->
            satir.getJSONArray("klasorler").nesneler()
                .filter { it.optString("gorsel").isBlank() && it.optString("filtre") != "platform" }
                .map { "$ON_EK${satir.getString("id")}-${it.getString("id")}" to it }
        }.toMap()
        val dizin = File(context.filesDir, "kapaklar").apply { mkdirs() }
        val sinir = Semaphore(4)
        val kullanilan = ConcurrentHashMap.newKeySet<String>()
        koleksiyonlar.map { koleksiyon ->
            val klasorler = koleksiyon.folders.map { klasor ->
                async {
                    val k = ayarlar[klasor.id] ?: return@async klasor
                    sinir.withPermit {
                        runCatching { kapakli(klasor, k, dizin, kullanilan) }.getOrDefault(klasor)
                    }
                }
            }
            koleksiyon to klasorler
        }.map { (koleksiyon, klasorler) -> koleksiyon.copy(folders = klasorler.awaitAll()) }
    }

    private suspend fun kapakli(
        klasor: CollectionFolder,
        k: JSONObject,
        dizin: File,
        kullanilan: MutableSet<String>
    ): CollectionFolder {
        val ad = k.getString("ad")
        val ton = k.optString("ton")
        val ikon = k.optString("ikon")
        val anahtar = listOf(ad, ton, ikon, k.optString("deger"), k.optString("filtre")).joinToString("|")
        val dosya = File(dizin, "${klasor.id}-${anahtar.hashCode()}.jpg")
        if (!dosya.exists()) {
            val kaynak = klasor.sources.firstOrNull() as? TmdbCollectionSource
            val sonuc = kaynak?.let { s -> resolver.resolve(s).first { it !is NetworkResult.Loading } }
            val adresler = (sonuc as? NetworkResult.Success)?.data?.items?.mapNotNull { it.background }.orEmpty()
            // Aynı film iki kutuda görünmesin
            val adres = adresler.firstOrNull { kullanilan.add(it) } ?: adresler.firstOrNull()
            val gorsel = adres?.let { a ->
                runCatching {
                    val baglanti = URL(a.replace("/w1280/", "/w780/")).openConnection()
                    baglanti.connectTimeout = 10_000
                    baglanti.readTimeout = 15_000
                    baglanti.getInputStream().use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            val kapak = KapakCizer.ciz(ad, ton, ikon, gorsel)
            val gecici = File(dizin, dosya.name + ".tmp")
            gecici.outputStream().use { kapak.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            // Görsel indirilemediyse bir sonraki açılışta yeniden denenir
            if (gorsel == null) {
                val yedek = File(dizin, "${klasor.id}-gorselsiz.jpg")
                gecici.renameTo(yedek)
                return klasor.copy(coverImageUrl = Uri.fromFile(yedek).toString(), hideTitle = true)
            }
            gecici.renameTo(dosya)
        }
        return klasor.copy(coverImageUrl = Uri.fromFile(dosya).toString(), hideTitle = true)
    }

    private fun rafKaynagi(satir: JSONObject, platformlar: List<Platform>): TmdbCollectionSource? {
        val tur = tur(satir.optString("tur"))
        val sirala = when {
            satir.optString("sirala") != "yeni" -> "popularity.desc"
            tur == TmdbCollectionMediaType.TV -> "first_air_date.desc"
            else -> "primary_release_date.desc"
        }
        return kaynak(satir.getString("ad"), tur, satir.getString("filtre"), satir.getString("deger"),
            sirala, null, platformlar)
    }

    private suspend fun raf(satir: JSONObject, platformlar: List<Platform>): CatalogRow? {
        val kaynak = rafKaynagi(satir, platformlar) ?: return null
        val sonuc = resolver.resolve(kaynak).first { it !is NetworkResult.Loading }
        val raf = (sonuc as? NetworkResult.Success)?.data ?: return null
        if (raf.items.isEmpty()) return null
        val top = satir.optString("tip") == "top10"
        val id = satir.getString("id")
        return raf.copy(
            addonId = if (top) TOP10 else RAF,
            catalogId = id,
            catalogName = satir.getString("ad"),
            items = (if (top) zenginlestir(raf.items.take(10)) else raf.items.take(20)) +
                tumuKarti(id, raf.items.first().type),
            hasMore = false,
            supportsSkip = false
        )
    }

    /** Top 10 kartında görünen tür, logo ve yazısız geniş görsel. Alınamazsa öğe olduğu gibi kalır. */
    private suspend fun zenginlestir(ogeler: List<MetaPreview>): List<MetaPreview> = coroutineScope {
        ogeler.map { oge ->
            async {
                val bilgi = runCatching {
                    tmdb.fetchEnrichment(oge.id.removePrefix("tmdb:"), oge.type, "tr")
                }.getOrNull() ?: return@async oge
                oge.copy(
                    genres = bilgi.genres,
                    logo = bilgi.logo ?: oge.logo,
                    background = bilgi.backdrop ?: oge.background
                )
            }
        }.map { it.await() }
    }

    /** Raf sonundaki kart; kumandayla tam ekran listeyi açar. */
    private fun tumuKarti(id: String, tur: ContentType) = MetaPreview(
        id = "$TUMU$id",
        type = tur,
        name = "Tümünü Aç  ➜",
        poster = null,
        posterShape = PosterShape.POSTER,
        background = null,
        logo = null,
        description = null,
        releaseInfo = null,
        imdbRating = null,
        genres = emptyList()
    )

    private fun klasor(satirId: String, k: JSONObject, platformlar: List<Platform>): CollectionFolder? {
        val filtre = k.getString("filtre")
        val deger = k.getString("deger")
        val gorsel = k.optString("gorsel")
        val ozel = k.optJSONArray("raflar")?.nesneler().orEmpty()
        val film = TmdbCollectionMediaType.MOVIE
        val dizi = TmdbCollectionMediaType.TV
        // Klasöre özel raflar (Marvel, Star Wars...) standart sekmelerin ardına eklenir
        val ozelKaynaklar = ozel.mapNotNull {
            kaynak(it.getString("ad"), tur(it.optString("tur")), it.getString("filtre"), it.getString("deger"),
                "popularity.desc", null, platformlar)
        }
        val kaynaklar = if (filtre == "platform") {
            listOfNotNull(
                kaynak("Yeni Filmler", film, filtre, deger, "primary_release_date.desc", null, platformlar),
                kaynak("Yeni Diziler", dizi, filtre, deger, "first_air_date.desc", null, platformlar),
                kaynak("Popüler Filmler", film, filtre, deger, "popularity.desc", null, platformlar),
                kaynak("Popüler Diziler", dizi, filtre, deger, "popularity.desc", null, platformlar),
                kaynak("Yüksek Puanlı Filmler", film, filtre, deger, "vote_average.desc", 100, platformlar),
                kaynak("Yüksek Puanlı Diziler", dizi, filtre, deger, "vote_average.desc", 100, platformlar)
            )
        } else {
            // Tür kimlikleri film ve dizide farklıdır; dizi karşılığı yoksa dizi rafı eklenmez
            val diziDegeri = if (filtre == "tur") k.optString("dizideger").ifBlank { null } else deger
            listOfNotNull(
                kaynak("Popüler Filmler", film, filtre, deger, "popularity.desc", null, platformlar),
                diziDegeri?.let { kaynak("Popüler Diziler", dizi, filtre, it, "popularity.desc", null, platformlar) }
            )
        }
        if (kaynaklar.isEmpty() && ozelKaynaklar.isEmpty()) return null
        val kapak = when {
            gorsel.startsWith("http") -> gorsel
            gorsel.isNotBlank() -> "file:///android_asset/platformlar/$gorsel-cover.webp"
            filtre == "platform" -> platformlar.firstOrNull { it.esit(deger) }?.logo
            else -> null
        }
        return CollectionFolder(
            id = "$ON_EK$satirId-${k.getString("id")}",
            title = k.getString("ad"),
            coverImageUrl = kapak,
            focusGifUrl = gorsel.takeIf { it.isNotBlank() && !it.startsWith("http") }
                ?.let { "file:///android_asset/platformlar/$it-focus.webp" },
            tileShape = PosterShape.LANDSCAPE,
            hideTitle = kapak != null,
            sources = kaynaklar + ozelKaynaklar
        )
    }

    /** Satırın sonundaki ok kartı: her klasörü ayrı raf olarak tam ekranda açar. */
    private fun tumuKlasoru(satir: JSONObject, platformlar: List<Platform>): CollectionFolder? {
        val kaynaklar = satir.getJSONArray("klasorler").nesneler().flatMap { k ->
            val filtre = k.optString("filtre")
            val deger = k.optString("deger")
            val diziDegeri = if (filtre == "tur") k.optString("dizideger").ifBlank { null } else deger
            listOfNotNull(
                runCatching {
                    kaynak("${k.getString("ad")} · Film", TmdbCollectionMediaType.MOVIE, filtre, deger,
                        "popularity.desc", null, platformlar)
                }.getOrNull(),
                diziDegeri?.let {
                    runCatching {
                        kaynak("${k.getString("ad")} · Dizi", TmdbCollectionMediaType.TV, filtre, it,
                            "popularity.desc", null, platformlar)
                    }.getOrNull()
                }
            )
        }
        if (kaynaklar.isEmpty()) return null
        return CollectionFolder(
            id = "$ON_EK${satir.getString("id")}-tumu",
            title = "Tümünü Aç",
            coverEmoji = "➜",
            tileShape = PosterShape.LANDSCAPE,
            sources = kaynaklar
        )
    }

    private fun tur(ad: String) =
        if (ad == "dizi") TmdbCollectionMediaType.TV else TmdbCollectionMediaType.MOVIE

    private fun kaynak(
        ad: String,
        tur: TmdbCollectionMediaType,
        filtre: String,
        deger: String,
        sirala: String,
        oy: Int?,
        platformlar: List<Platform>
    ): TmdbCollectionSource? {
        if (filtre == "ara") return akilliKaynak(ad, tur, deger, sirala, platformlar)
        val sinir = LocalDate.now().toString().takeIf { sirala.endsWith("date.desc") }
        val temel = TmdbCollectionFilters(releaseDateLte = sinir, voteCountGte = oy)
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
                    ?: (anahtarKimligi(deger) ?: return null).toString()
            )
            else -> return null
        }
        return TmdbCollectionSource(
            sourceType = TmdbCollectionSourceType.DISCOVER,
            title = ad,
            mediaType = tur,
            sortBy = sirala,
            filters = suzgec
        )
    }

    /**
     * Panelde yalnızca bir isim yazıldığında: tür adıysa o türün tamamı, film serisiyse serinin
     * bütün bölümleri, değilse TMDB konu etiketi kullanılır.
     */
    private fun akilliKaynak(
        ad: String,
        tur: TmdbCollectionMediaType,
        yazi: String,
        sirala: String,
        platformlar: List<Platform>
    ): TmdbCollectionSource? {
        val aranan = yazi.trim().lowercase(Locale("tr", "TR"))
            .substringBefore(',').trim()
            .replace(Regex("\\s+(filmleri|filmler|film|dizileri|diziler|dizi|serisi)$"), "")
        val film = tur == TmdbCollectionMediaType.MOVIE
        TURLER[aranan]?.let { (filmTuru, diziTuru) ->
            val kimlik = if (film) filmTuru else diziTuru ?: return null
            return kaynak(ad, tur, "tur", kimlik, sirala, null, platformlar)
        }
        // TMDB konu etiketleri İngilizcedir; sık yazılan Türkçe adlar çevrilir
        INGILIZCE[aranan]?.let { return kaynak(ad, tur, "anahtar", it, sirala, null, platformlar) }
        // Yalnızca sinema filmleri; TMDB'nin yetişkin (porno) kayıtları listeye girmez
        if (aranan in setOf("seksi", "erotik", "+18", "18+")) {
            val kimlikler = listOfNotNull(anahtarKimligi("erotic thriller"), anahtarKimligi("erotic movie"))
            if (kimlikler.isEmpty()) return null
            return kaynak(ad, tur, "anahtar", kimlikler.joinToString("|"), sirala, null, platformlar)
        }
        if (film) {
            seriKimligi(aranan)?.let { kimlik ->
                return TmdbCollectionSource(
                    sourceType = TmdbCollectionSourceType.COLLECTION,
                    title = ad,
                    tmdbId = kimlik,
                    mediaType = tur,
                    sortBy = TmdbCollectionSort.ORIGINAL.value
                )
            }
        }
        return kaynak(ad, tur, "anahtar", aranan, sirala, null, platformlar)
    }

    private fun seriKimligi(ad: String): Int? = prefs.getInt("seri_$ad", 0).takeIf { it > 0 }
        ?: runCatching {
            tmdb("search/collection?language=tr-TR&query=" + URLEncoder.encode(ad, "UTF-8")).nesneler()
                .firstOrNull()?.getInt("id")
                ?.also { prefs.edit().putInt("seri_$ad", it).apply() }
        }.getOrNull()

    private class Platform(val id: Int, val ad: String, val logo: String?, val bolge: String) {
        fun esit(deger: String) = id.toString() == deger || ad.equals(deger, ignoreCase = true)
    }

    private fun platformListesi(): List<Platform> = listOf("TR", "US").flatMap { bolge ->
        listOf("movie", "tv").flatMap { tur ->
            runCatching {
                tmdb("watch/providers/$tur?watch_region=$bolge").nesneler().map {
                    Platform(
                        it.getInt("provider_id"),
                        it.getString("provider_name"),
                        it.optString("logo_path").takeIf { yol -> yol.startsWith("/") }
                            ?.let { yol -> "https://image.tmdb.org/t/p/original$yol" },
                        bolge
                    )
                }
            }.getOrDefault(emptyList())
        }
    }

    private fun anahtarKimligi(ad: String): Int? = prefs.getInt("anahtar_$ad", 0).takeIf { it > 0 }
        ?: runCatching {
            val sonuclar = tmdb("search/keyword?query=" + URLEncoder.encode(ad, "UTF-8")).nesneler()
            (sonuclar.firstOrNull { it.getString("name").equals(ad, ignoreCase = true) } ?: sonuclar.firstOrNull())
                ?.getInt("id")
                ?.also { prefs.edit().putInt("anahtar_$ad", it).apply() }
        }.getOrNull()

    private fun tmdb(yol: String): JSONArray = JSONObject(
        indir("https://api.themoviedb.org/3/$yol&api_key=${BuildConfig.TMDB_API_KEY}")
    ).getJSONArray("results")

    private fun indir(adres: String): String {
        val baglanti = URL(adres).openConnection() as HttpURLConnection
        baglanti.connectTimeout = 10_000
        baglanti.readTimeout = 15_000
        return try {
            baglanti.inputStream.bufferedReader().use { it.readText() }
        } finally {
            baglanti.disconnect()
        }
    }

    private fun JSONArray.nesneler() = (0 until length()).map { getJSONObject(it) }

    companion object {
        const val ON_EK = "darknes-"
        const val TOP10 = "darknes_top10"
        const val RAF = "darknes_raf"
        const val LISTE_ID = "${ON_EK}liste"
        const val TUMU = "darknes-tumu:"

        // Ad: film tür kimliği, dizi tür kimliği
        private val INGILIZCE = mapOf(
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

        private val TURLER = mapOf(
            "aksiyon" to ("28" to "10759"), "macera" to ("12" to "10759"), "animasyon" to ("16" to "16"),
            "komedi" to ("35" to "35"), "suç" to ("80" to "80"), "belgesel" to ("99" to "99"),
            "dram" to ("18" to "18"), "aile" to ("10751" to "10751"), "fantastik" to ("14" to "10765"),
            "tarih" to ("36" to null), "korku" to ("27" to null), "gizem" to ("9648" to "9648"),
            "romantik" to ("10749" to null), "bilim kurgu" to ("878" to "10765"), "bilimkurgu" to ("878" to "10765"), "gerilim" to ("53" to null),
            "savaş" to ("10752" to "10768"), "western" to ("37" to "37"), "vahşi batı" to ("37" to "37")
        )
        private const val LISTE =
            "https://raw.githubusercontent.com/darknesslord19/Deneme/nuvio-turkce-oncelik/nuvios-tv/uzaktan/kategoriler.json"
    }
}
