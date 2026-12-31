package com.nuvio.app.darktv.muzik

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Çalınabilir tek öge: canlı radyo ya da telefondaki bir şarkı. */
@Serializable
internal data class Parca(
    val id: String,
    val ad: String,
    val alt: String = "",
    val adres: String,
    /** Asıl adres açılmazsa denenecek adres. */
    val yedek: String? = null,
    val kapak: String? = null,
    val canli: Boolean = false,
    val hls: Boolean = false,
    val sureMs: Long = 0,
    val tur: String = "",
    val listeNo: String = "",
)

internal enum class MuzikTekrari { KAPALI, LISTE, TEK }

internal data class MuzikDurumu(
    val sira: List<Parca> = emptyList(),
    val su: Int = -1,
    val caliyor: Boolean = false,
    val bekliyor: Boolean = false,
    val konumMs: Long = 0,
    val sureMs: Long = 0,
    val hata: String? = null,
    /** Radyonun yayınla birlikte gönderdiği "sanatçı - şarkı" yazısı. */
    val yayin: String? = null,
    val karisik: Boolean = false,
    val tekrar: MuzikTekrari = MuzikTekrari.KAPALI,
    val uykuBitis: Long = 0,
    /** Beş bant, desibel. */
    val eko: List<Int> = List(5) { 0 },
    val ekoVar: Boolean = true,
) {
    val parca: Parca? get() = sira.getOrNull(su)
}

@Serializable
internal data class MuzikKaydi(
    val favoriler: List<Parca> = emptyList(),
    val son: List<Parca> = emptyList(),
    val eko: List<Int> = List(5) { 0 },
)

internal data class SozSatiri(val zamanMs: Long, val metin: String)

internal data class Sozler(val satirlar: List<SozSatiri>, val zamanli: Boolean)

/** Sesi çalan taraf; yalnızca Android'de vardır. */
internal interface MuzikMotoru {
    val durum: StateFlow<MuzikDurumu>

    fun cal(liste: List<Parca>, sira: Int)
    fun durDevam()
    fun ileri()
    fun geri()
    fun siradanCal(sira: Int)
    fun siradanCikar(sira: Int)
    fun konum(ms: Long)
    fun karisik()
    fun tekrar()
    fun uyku(dakika: Int)
    fun eko(bantlar: List<Int>)
    fun kapat()

    fun izinVar(): Boolean
    suspend fun telefonSarkilari(): List<Parca>

    /** Telefondaki şarkıları okuma iznini soran işlem. */
    @Composable
    fun izinIsteyici(onSonuc: (Boolean) -> Unit): () -> Unit
}
