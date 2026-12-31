package com.nuvio.app.darktv.drama

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvSeriesSearchResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Interceptor

private const val ETIKET = "DarkTvDrama"
private val dublajEki = Regex("[(\\[]\\s*(?:türkçe |tr )?dublaj(?:lı)?\\s*[)\\]]", RegexOption.IGNORE_CASE)
private val bosluklar = Regex("\\s+")

private fun dublajMi(metin: String): Boolean = metin.contains("dublaj", ignoreCase = true)

internal class DramaBaglantilari(
    val linkler: List<ExtractorLink>,
    val altyazilar: List<SubtitleFile>,
    val araci: (ExtractorLink) -> Interceptor?,
)

internal class DramaMotoruAndroid(context: Context) : DramaMotoru {
    private val eklentiler = DramaEklentileri(context)
    private val yuklu = ConcurrentHashMap<String, YukluEklenti>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val detaylar = ConcurrentHashMap<String, DramaDetay>()

    private class Cozum(val zaman: Long, val sonuc: Deferred<DramaBaglantilari>)
    private val cozumler = ConcurrentHashMap<String, Cozum>()

    override suspend fun hazirla(depo: String, ilerleme: (Int, Int) -> Unit): List<DramaKaynak> {
        if (yuklu.isEmpty()) eklentiler.yukle(depo, ilerleme).forEach { yuklu[it.id] = it }
        return yuklu.values.sortedBy { it.ad.lowercase() }.map { DramaKaynak(it.id, it.ad, it.eklenti.openSettings != null) }
    }

    override suspend fun kesfet(kaynakId: String, sayfa: Int): DramaSayfa = withContext(Dispatchers.IO) {
        val api = yuklu[kaynakId]?.api
        if (api == null || !api.hasMainPage) return@withContext DramaSayfa(emptyList(), false)
        // Genel listenin yanında, varsa kaynağın dublajlı listesi de okunur
        val listeler = api.mainPage
        val dublajli = listeler.firstOrNull { dublajMi(it.name) }
        val genel = listeler.firstOrNull { it !== dublajli }
        val sonuclar = coroutineScope {
            listOfNotNull(dublajli, genel).map { liste ->
                async {
                    val yanit = dene("$kaynakId liste", 25_000) {
                        api.getMainPage(sayfa, MainPageRequest(liste.name, liste.data, liste.horizontalImages))
                    }
                    Triple(liste === dublajli, yanit?.items.orEmpty().flatMap { it.list }, yanit?.hasNext == true)
                }
            }.awaitAll()
        }
        DramaSayfa(
            diziler = sonuclar.flatMap { (dublaj, ogeler, _) -> ogeler.map { it.dizi(kaynakId, dublaj) } }.distinctBy { it.url },
            devam = sonuclar.any { it.third && it.second.isNotEmpty() },
        )
    }

    override suspend fun ara(kaynakId: String, sorgu: String): List<DramaDizi> = withContext(Dispatchers.IO) {
        val api = yuklu[kaynakId]?.api ?: return@withContext emptyList()
        dene("$kaynakId arama", 20_000) { api.search(sorgu, 1)?.items }.orEmpty().map { it.dizi(kaynakId, false) }
    }

    override suspend fun detay(dizi: DramaDizi): DramaDetay {
        detaylar[dizi.anahtar]?.let { return it }
        return withContext(Dispatchers.IO) {
            val api = kaynagiBekle(dizi.kaynakId)
            val yanit = withTimeoutOrNull(30_000) { sar { api.load(dizi.url) } }
                ?: throw IllegalStateException("Kaynak yanıt vermedi.")
            val sonuc = DramaDetay(dizi.copy(dublaj = dizi.dublaj || dublajMi(yanit.name)), yanit.bolumler())
            if (sonuc.bolumler.isNotEmpty()) detaylar[dizi.anahtar] = sonuc
            sonuc
        }
    }

    /** Favoriden ya da "devam et"ten açılan dizinin kaynağı henüz yüklenmemiş olabilir. */
    private suspend fun kaynagiBekle(id: String): MainAPI = withTimeoutOrNull(30_000) {
        while (yuklu[id] == null) delay(300)
        yuklu.getValue(id).api
    } ?: throw IllegalStateException("Bu dizinin kaynağı şu an yok.")

    private fun LoadResponse.bolumler(): List<DramaBolum> {
        val hepsi: List<Episode> = when (this) {
            is TvSeriesLoadResponse -> episodes
            is AnimeLoadResponse -> episodes.values.maxByOrNull { it.size }.orEmpty()
            is MovieLoadResponse -> return listOf(DramaBolum(1, dataUrl))
            else -> emptyList()
        }
        return hepsi.sortedWith(compareBy({ it.season ?: 1 }, { it.episode ?: Int.MAX_VALUE }))
            .mapIndexed { sira, bolum -> DramaBolum(bolum.episode ?: (sira + 1), bolum.data) }
    }

    override fun onHazirla(dizi: DramaDizi, bolum: DramaBolum) {
        cozum(dizi, bolum, false)
    }

    /** Bölümün adresleri kısa ömürlüdür; en fazla iki dakika saklanır. */
    private fun cozum(dizi: DramaDizi, bolum: DramaBolum, yenile: Boolean): Deferred<DramaBaglantilari> {
        val anahtar = "${dizi.kaynakId}|${bolum.veri}"
        val simdi = System.currentTimeMillis()
        val eski = cozumler[anahtar]
        if (!yenile && eski != null && simdi - eski.zaman < 120_000 && !eski.sonuc.isCancelled) return eski.sonuc
        val sonuc = scope.async {
            val api = kaynagiBekle(dizi.kaynakId)
            val linkler = Collections.synchronizedList(mutableListOf<ExtractorLink>())
            val altyazilar = Collections.synchronizedList(mutableListOf<SubtitleFile>())
            var hata: String? = null
            try {
                withTimeoutOrNull(45_000) {
                    sar { api.loadLinks(bolum.veri, false, { altyazilar.add(it) }, { linkler.add(it) }) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                hata = e.message
            }
            val gecerli = linkler.toList().filter { it.url.startsWith("http") }
            if (gecerli.isEmpty()) {
                throw IllegalStateException(hata?.takeIf { it.isNotBlank() } ?: "Bu bölüm kaynakta açılmadı.")
            }
            DramaBaglantilari(gecerli, altyazilar.toList()) { link ->
                runCatching { api.getVideoInterceptor(link) }.getOrNull()
            }
        }
        cozumler[anahtar] = Cozum(simdi, sonuc)
        return sonuc
    }

    suspend fun baglantilar(dizi: DramaDizi, bolum: DramaBolum): DramaBaglantilari = try {
        cozum(dizi, bolum, false).await()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        // İlk istek boşa çıktıysa bir kez daha denenir
        cozum(dizi, bolum, true).await()
    }

    @Composable
    override fun girisAcici(): (String) -> Unit {
        val ekran = LocalContext.current
        return remember(ekran) {
            { id: String ->
                runCatching { yuklu[id]?.eklenti?.openSettings?.invoke(ekran) }
                    .onFailure { Log.w(ETIKET, "$id ayarı açılamadı: $it") }
                // Giriş yapılınca eski adresler geçersiz kalır
                cozumler.clear()
                detaylar.clear()
            }
        }
    }

    @Composable
    override fun Oynatici(
        dizi: DramaDizi,
        bolum: DramaBolum,
        baslangicMs: Long,
        duraklat: Boolean,
        kontrolAcik: Boolean,
        modifier: Modifier,
        onDurum: (DramaOynatma) -> Unit,
    ) {
        DramaOynaticisi(this, dizi, bolum, baslangicMs, duraklat, kontrolAcik, modifier, onDurum)
    }

    private fun SearchResponse.dizi(kaynakId: String, dublajListesi: Boolean) = DramaDizi(
        kaynakId = kaynakId,
        url = url,
        ad = name.replace(dublajEki, " ").replace(bosluklar, " ").trim().ifBlank { name },
        afis = posterUrl,
        afisBasliklari = posterHeaders.orEmpty(),
        dublaj = dublajListesi || dublajMi(name),
        bolumSayisi = (this as? TvSeriesSearchResponse)?.episodes?.takeIf { it > 0 },
    )

    private suspend fun <T> dene(ad: String, sure: Long, islem: suspend () -> T): T? = try {
        withTimeoutOrNull(sure) { sar(islem) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Log.w(ETIKET, "$ad: $e")
        null
    }

    /** Eklentideki eksik sınıf gibi hatalar uygulamayı kapatmasın. */
    private suspend fun <T> sar(islem: suspend () -> T): T = try {
        islem()
    } catch (e: LinkageError) {
        Log.w(ETIKET, "Eklenti uyumsuz: $e")
        throw IllegalStateException("Bu kaynak uygulamayla uyumlu değil.")
    } catch (e: NotImplementedError) {
        throw IllegalStateException("Kaynak bunu desteklemiyor.")
    }
}
