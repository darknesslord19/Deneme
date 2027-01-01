package com.nuvio.tv.core.plugin

import android.content.Context
import com.nuvio.tv.core.player.TurkishStreamRanker
import com.nuvio.tv.domain.model.LocalScraperResult
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

/**
 * Her plugin kaynağının geçmişi: ne sıklıkla Türkçe dublaj/altyazı getirdi, ne kadar sürdü.
 * Yeni aramada sık dublaj getiren ve hızlı olanlar önce aranır; hiçbir kaynak atlanmaz.
 */
object DarkTvKaynakPuani {
    private data class Kayit(
        val dublaj: Double,
        val altyazi: Double,
        /** Üst üste boş ya da hatalı dönüş. */
        val bos: Int,
        val ms: Long,
        val sonMs: Long,
    )

    private val TURKCE = setOf("tr", "tur", "turkish", "türkçe", "turkce")
    private val kayitlar = ConcurrentHashMap<String, Kayit>()

    @Volatile
    private var depo: android.content.SharedPreferences? = null

    fun bagla(context: Context) {
        if (depo != null) return
        val tercih = context.applicationContext.getSharedPreferences("darktv_kaynak_puani", Context.MODE_PRIVATE) ?: return
        runCatching {
            tercih.all.forEach { (kaynak, deger) ->
                val j = JSONObject(deger as String)
                kayitlar.putIfAbsent(
                    kaynak,
                    Kayit(j.getDouble("d"), j.getDouble("a"), j.getInt("b"), j.getLong("m"), j.getLong("s")),
                )
            }
        }
        depo = tercih
    }

    @Synchronized
    fun ekle(kaynak: String, sonuclar: List<LocalScraperResult>, ms: Long) {
        val puanlar = sonuclar.map { s ->
            val puan = TurkishStreamRanker.rankText(listOfNotNull(s.name, s.title, s.language).joinToString(" \n "))
            if (puan == 0 && s.subtitles.any { it.lang.lowercase() in TURKCE }) 1 else puan
        }
        val dublaj = if (2 in puanlar) 1.0 else 0.0
        val altyazi = if (1 in puanlar) 1.0 else 0.0
        val eski = kayitlar[kaynak]
        val yeni = Kayit(
            dublaj = eski?.let { it.dublaj * 0.7 + dublaj * 0.3 } ?: dublaj,
            altyazi = eski?.let { it.altyazi * 0.7 + altyazi * 0.3 } ?: altyazi,
            bos = if (sonuclar.isEmpty()) (eski?.bos ?: 0) + 1 else 0,
            ms = eski?.let { (it.ms * 7 + ms * 3) / 10 } ?: ms,
            sonMs = ms,
        )
        kayitlar[kaynak] = yeni
        val tercih = depo ?: return
        runCatching {
            val j = JSONObject().put("d", yeni.dublaj).put("a", yeni.altyazi).put("b", yeni.bos).put("m", yeni.ms).put("s", yeni.sonMs)
            tercih.edit().putString(kaynak, j.toString()).apply()
        }
    }

    /** Küçük değer önce aranır: dublaj, altyazı, henüz bilinmeyen, diğerleri, sürekli boş dönenler. */
    fun sira(kaynak: String): Long {
        val k = kayitlar[kaynak]
        val kademe = when {
            k == null -> 2L
            k.bos >= 5 -> 4L
            k.dublaj >= 0.2 -> 0L
            k.altyazi >= 0.2 -> 1L
            else -> 3L
        }
        return kademe * 1_000_000L + (k?.ms ?: 0L).coerceAtMost(999_999L)
    }

    /** Son aramada kaç saniyede döndüğü, "3,2 sn" biçiminde. */
    fun sonSure(kaynak: String): String? = kayitlar[kaynak]?.let { "${it.sonMs / 1000},${it.sonMs % 1000 / 100} sn" }
}
