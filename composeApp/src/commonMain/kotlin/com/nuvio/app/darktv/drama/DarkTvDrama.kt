package com.nuvio.app.darktv.drama

import androidx.compose.runtime.mutableStateMapOf
import com.nuvio.app.darktv.DarkTvPanel
import com.nuvio.app.darktv.kucukTr
import com.nuvio.app.features.collection.CollectionStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal data class DramaDurumu(
    val kaynaklar: List<DramaKaynak> = emptyList(),
    val diziler: List<DramaDizi> = emptyList(),
    val hazir: Int = 0,
    val toplam: Int = 0,
    val yukleniyor: Boolean = false,
    val devam: Boolean = false,
    val hata: String? = null,
    val sorgu: String = "",
    val sonuclar: List<DramaDizi> = emptyList(),
    val araniyor: Boolean = false,
)

@Serializable
internal data class DramaKaydi(
    val favoriler: List<DramaDizi> = emptyList(),
    val izlenenler: List<DramaIzleme> = emptyList(),
)

/** Drama alanının listesi: film ve dizi eklentilerinden ayrı, yalnızca kendi deposunu kullanır. */
internal object DarkTvDrama {
    /** Android tarafı uygulama açılırken yerleştirir. */
    var motor: DramaMotoru? = null

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val _durum = MutableStateFlow(DramaDurumu())
    val durum: StateFlow<DramaDurumu> = _durum.asStateFlow()
    private val _kayit = MutableStateFlow(DramaKaydi())
    val kayit: StateFlow<DramaKaydi> = _kayit.asStateFlow()

    /** Listede yazmayan bölüm sayıları, afiş ekrana gelince bulunur. */
    val bolumSayilari = mutableStateMapOf<String, Int>()
    private val sayisiSorulan = mutableSetOf<String>()
    private val saySiniri = Semaphore(3)

    private val gorulen = mutableSetOf<String>()
    private val devamEden = mutableSetOf<String>()
    private var sayfa = 1
    private var isim: Job? = null
    private var aramaIsi: Job? = null
    private var kayitOkundu = false

    fun baslat() {
        if (!kayitOkundu) {
            kayitOkundu = true
            CollectionStorage.loadDrama()?.let { metin ->
                runCatching { json.decodeFromString<DramaKaydi>(metin) }.getOrNull()?.let { _kayit.value = it }
            }
        }
        if (isim?.isActive == true || _durum.value.diziler.isNotEmpty()) return
        val motor = motor ?: return
        isim = scope.launch {
            _durum.update { it.copy(yukleniyor = true, hata = null) }
            try {
                val kaynaklar = motor.hazirla(DarkTvPanel.gorunum.value.drama.depo) { hazir, toplam ->
                    _durum.update { it.copy(hazir = hazir, toplam = toplam) }
                }
                _durum.update { it.copy(kaynaklar = kaynaklar) }
                sayfa = 1
                sayfayiTopla(motor, kaynaklar.map { it.id })
                if (_durum.value.diziler.isEmpty()) {
                    _durum.update { it.copy(hata = "Drama kaynakları şu an yanıt vermedi.") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _durum.update { it.copy(hata = "Drama kaynakları alınamadı. İnterneti kontrol et.") }
            } finally {
                _durum.update { it.copy(yukleniyor = false) }
            }
        }
    }

    fun devaminiYukle() {
        val motor = motor ?: return
        if (isim?.isActive == true || devamEden.isEmpty()) return
        isim = scope.launch {
            _durum.update { it.copy(yukleniyor = true) }
            try {
                sayfa += 1
                sayfayiTopla(motor, devamEden.toList())
            } finally {
                _durum.update { it.copy(yukleniyor = false) }
            }
        }
    }

    private suspend fun sayfayiTopla(motor: DramaMotoru, kaynaklar: List<String>) {
        val sinir = Semaphore(6)
        val istenen = sayfa
        // Tek kaynak bütün ekranı doldurmasın: ilk dördü hemen, kalanı sonda karışık eklenir
        val kalanlar = coroutineScope {
            kaynaklar.map { id ->
                async {
                    val sonuc = sinir.withPermit { guvenli { motor.kesfet(id, istenen) } }
                    if (sonuc != null && sonuc.devam) devamEden += id else devamEden -= id
                    val yeni = sonuc?.diziler.orEmpty().filter { gorulen.add(it.ad.kucukTr().trim() + it.dublaj) }
                    ekle(yeni.take(4))
                    yeni.drop(4)
                }
            }.awaitAll()
        }
        val enUzun = kalanlar.maxOfOrNull { it.size } ?: 0
        ekle((0 until enUzun).flatMap { sira -> kalanlar.mapNotNull { it.getOrNull(sira) } })
        _durum.update { it.copy(devam = devamEden.isNotEmpty()) }
    }

    private fun ekle(yeni: List<DramaDizi>) {
        if (yeni.isNotEmpty()) _durum.update { it.copy(diziler = it.diziler + yeni) }
    }

    fun ara(sorgu: String) {
        aramaIsi?.cancel()
        val temiz = sorgu.trim()
        _durum.update { it.copy(sorgu = temiz, sonuclar = emptyList(), araniyor = temiz.length > 1) }
        val motor = motor ?: return
        if (temiz.length < 2) return
        aramaIsi = scope.launch {
            val sinir = Semaphore(6)
            val bulunanlar = mutableSetOf<String>()
            coroutineScope {
                _durum.value.kaynaklar.map { kaynak ->
                    async {
                        val bulunan = sinir.withPermit { guvenli { motor.ara(kaynak.id, temiz) } }.orEmpty()
                            .filter { bulunanlar.add(it.ad.kucukTr().trim() + it.dublaj) }
                        _durum.update { if (it.sorgu == temiz) it.copy(sonuclar = it.sonuclar + bulunan) else it }
                    }
                }.awaitAll()
            }
            _durum.update { if (it.sorgu == temiz) it.copy(araniyor = false) else it }
        }
    }

    fun bolumSayisiniBul(dizi: DramaDizi) {
        if (dizi.bolumSayisi != null) return
        val motor = motor ?: return
        scope.launch {
            if (!sayisiSorulan.add(dizi.anahtar)) return@launch
            val sayi = saySiniri.withPermit { guvenli { motor.detay(dizi).bolumler.size } }
            if (sayi != null && sayi > 0) bolumSayilari[dizi.anahtar] = sayi
        }
    }

    fun favoriDegistir(dizi: DramaDizi) = kaydet { kayit ->
        val vardi = kayit.favoriler.any { it.anahtar == dizi.anahtar }
        kayit.copy(
            favoriler = if (vardi) kayit.favoriler.filterNot { it.anahtar == dizi.anahtar } else listOf(dizi) + kayit.favoriler,
        )
    }

    fun izlendi(dizi: DramaDizi, bolum: Int, konumMs: Long, toplam: Int) = kaydet { kayit ->
        val yeni = DramaIzleme(dizi, bolum, konumMs, toplam)
        kayit.copy(izlenenler = (listOf(yeni) + kayit.izlenenler.filterNot { it.dizi.anahtar == dizi.anahtar }).take(60))
    }

    fun izleme(dizi: DramaDizi): DramaIzleme? = _kayit.value.izlenenler.firstOrNull { it.dizi.anahtar == dizi.anahtar }

    private fun kaydet(degisim: (DramaKaydi) -> DramaKaydi) {
        _kayit.update(degisim)
        CollectionStorage.saveDrama(json.encodeToString(_kayit.value))
    }

    private suspend fun <T> guvenli(islem: suspend () -> T): T? = try {
        islem()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        null
    }
}
