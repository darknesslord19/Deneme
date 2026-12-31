package com.nuvio.app.darktv

import com.nuvio.app.features.watchprogress.CurrentDateProvider
import kotlinx.serialization.Serializable

/** Panelin "Görünüm" sekmesi (gorunum.json). Eksik alanlar buradaki değerlerle tamamlanır. */
@Serializable
internal data class DarkTvGorunum(
    val etiket: DarkTvEtiket = DarkTvEtiket(),
    val oynatma: DarkTvOynatma = DarkTvOynatma(),
    val drama: DarkTvDramaAyari = DarkTvDramaAyari(),
    val muzik: DarkTvMuzikAyari = DarkTvMuzikAyari(),
    val canli: DarkTvCanliAyari = DarkTvCanliAyari(),
    val ana: DarkTvAnaAyari = DarkTvAnaAyari(),
    val uygulama: DarkTvUygulamaAyari = DarkTvUygulamaAyari(),
)

@Serializable
internal data class DarkTvAnaAyari(
    /** yumusak, belirgin, kapali */
    val afisHareketi: String = "yumusak",
    /** dev, kose, altin */
    val top10: String = "dev",
)

@Serializable
internal data class DarkTvUygulamaAyari(
    /** İçerik ve keşif sayfaları (eklenti, plugin, koleksiyon, düzen) görünsün mü. */
    val icerikAyarlari: Boolean = true,
    /** Kapalıyken uygulama profil sormadan ana ekrana girer. */
    val profilAlani: Boolean = true,
    /** "Kim izliyor?" ekranında Profil ekle dairesi. */
    val profilEkle: Boolean = true,
)

@Serializable
internal data class DarkTvEtiket(
    val yazi: String = "DarknesLord",
    val renk1: String = "#f59a23",
    val renk2: String = "#b0308f",
    val yaziRengi: String = "#ffffff",
    /** solserit, sagserit, solhap, saghap, solalt, altserit, altcam, capraz */
    val yer: String = "solserit",
    /** klasik, polaroid, cam */
    val duzen: String = "klasik",
    /** hepsi, yeni, yok */
    val kapsam: String = "hepsi",
) {
    fun gorunur(yil: String?): Boolean = yazi.isNotBlank() && when (kapsam) {
        "yok" -> false
        "yeni" -> yil != null && yil >= CurrentDateProvider.todayIsoDate().take(4)
        else -> true
    }
}

@Serializable
internal data class DarkTvOynatma(
    /** Kaynağı uygulama seçsin mi. */
    val otomatik: Boolean = true,
    /** Kapalıyken uygulamada ayarı görünmez ve panelin değeri geçerlidir. */
    val ayarGoster: Boolean = false,
    val onceTurkce: Boolean = true,
)

/** Drama alanı: kendi deposu vardır, film ve dizi eklentileriyle karışmaz. */
@Serializable
internal data class DarkTvDramaAyari(
    val acik: Boolean = true,
    val depo: String = "https://raw.githubusercontent.com/banadabi/arcanadrama-addons/main/repo.json",
    val bolumSayisi: Boolean = true,
    val otomatikGecis: Boolean = true,
    /** Altyazı boyu: kucuk, orta, buyuk */
    val yaziBoyu: String = "orta",
    /** Altyazı görünümü: kutu (siyah zemin), kenar (kenarlıklı yazı) */
    val yaziStili: String = "kutu",
)

/** Canlı TV: panelden verilen M3U listesindeki ücretsiz kanallar. */
@Serializable
internal data class DarkTvCanliAyari(
    val acik: Boolean = true,
    val adres: String = "",
    /** Gizlenen grupların listedeki adı (group-title). */
    val gizliKategoriler: List<String> = emptyList(),
    /** Gizlenen kanalların anahtarları (kanalAnahtari). */
    val gizliKanallar: List<String> = emptyList(),
)

/** Müzik alanı: canlı radyolar ve telefondaki şarkılar. */
@Serializable
internal data class DarkTvMuzikAyari(
    val acik: Boolean = true,
    val radyo: Boolean = true,
    val telefon: Boolean = true,
    val sozler: Boolean = true,
    /** Gizlenen radyoların anahtarları (radyoAnahtari). */
    val gizli: List<String> = emptyList(),
)
