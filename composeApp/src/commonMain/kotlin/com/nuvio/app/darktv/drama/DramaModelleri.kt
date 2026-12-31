package com.nuvio.app.darktv.drama

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.serialization.Serializable

/** Drama alanının bir kaynağı (bir eklenti). */
internal data class DramaKaynak(val id: String, val ad: String, val girisVar: Boolean)

@Serializable
internal data class DramaDizi(
    val kaynakId: String,
    val url: String,
    val ad: String,
    val afis: String? = null,
    val afisBasliklari: Map<String, String> = emptyMap(),
    val dublaj: Boolean = false,
    val bolumSayisi: Int? = null,
) {
    val anahtar: String get() = "$kaynakId|$url"
}

internal data class DramaBolum(val no: Int, val veri: String)

internal data class DramaDetay(val dizi: DramaDizi, val bolumler: List<DramaBolum>)

internal data class DramaSayfa(val diziler: List<DramaDizi>, val devam: Boolean)

@Serializable
internal data class DramaIzleme(
    val dizi: DramaDizi,
    val bolum: Int,
    val konumMs: Long = 0,
    val toplamBolum: Int = 0,
)

internal sealed interface DramaOynatma {
    data object Hazirlaniyor : DramaOynatma
    data class Oynuyor(val konumMs: Long, val sureMs: Long) : DramaOynatma
    data object Bitti : DramaOynatma
    data class Hata(val mesaj: String) : DramaOynatma
}

/** Eklentileri çalıştıran ve bölümü oynatan taraf; yalnızca Android'de vardır. */
internal interface DramaMotoru {
    suspend fun hazirla(depo: String, ilerleme: (hazir: Int, toplam: Int) -> Unit): List<DramaKaynak>
    suspend fun kesfet(kaynakId: String, sayfa: Int): DramaSayfa
    suspend fun ara(kaynakId: String, sorgu: String): List<DramaDizi>
    suspend fun detay(dizi: DramaDizi): DramaDetay
    fun onHazirla(dizi: DramaDizi, bolum: DramaBolum)

    /** Kaynağın kendi giriş/ayar penceresini açar. */
    @Composable
    fun girisAcici(): (kaynakId: String) -> Unit

    @Composable
    fun Oynatici(
        dizi: DramaDizi,
        bolum: DramaBolum,
        baslangicMs: Long,
        duraklat: Boolean,
        kontrolAcik: Boolean,
        modifier: Modifier,
        onDurum: (DramaOynatma) -> Unit,
    )
}
