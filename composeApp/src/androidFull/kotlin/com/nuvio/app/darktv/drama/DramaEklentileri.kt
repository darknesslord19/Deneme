package com.nuvio.app.darktv.drama

import android.content.Context
import android.util.Log
import com.lagradost.api.setContext
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.Plugin
import dalvik.system.DexClassLoader
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

private const val ETIKET = "DarkTvDrama"

internal class YukluEklenti(val id: String, val ad: String, val eklenti: Plugin, val api: MainAPI)

/** Drama deposundaki CloudStream eklentilerini indirir, doğrular ve yükler. */
internal class DramaEklentileri(private val context: Context) {
    // Ücretli bölümlerin kilidini aşan ya da başkasının hesabını içinde taşıyan eklentiler yüklenmez
    private val yuklenmeyenler = setOf(
        "ArcanaDramaBox",
        "ArcanaNetShort",
        "ArcanaHiDrama",
        "ArcanaTryDrama",
        "ArcanaMinuteDrama",
    )

    private class Kayit(val id: String, val ad: String, val url: String, val ozet: String, val surum: Int)

    private val istemci = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val klasor get() = File(context.filesDir, "drama_eklentileri").apply { mkdirs() }

    suspend fun yukle(depo: String, ilerleme: (Int, Int) -> Unit): List<YukluEklenti> = withContext(Dispatchers.IO) {
        setContext(WeakReference(context))
        val kayitlar = listeyiAl(depo).filterNot { it.id in yuklenmeyenler }
        val biten = AtomicInteger()
        ilerleme(0, kayitlar.size)
        val sinir = Semaphore(5)
        coroutineScope {
            kayitlar.map { kayit ->
                async {
                    val sonuc = sinir.withPermit {
                        try {
                            ac(kayit, dosyayiAl(kayit))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            Log.w(ETIKET, "${kayit.id} yüklenemedi: $e")
                            null
                        }
                    }
                    ilerleme(biten.incrementAndGet(), kayitlar.size)
                    sonuc
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun indir(url: String): ByteArray =
        istemci.newCall(Request.Builder().url(url).build()).execute().use { yanit ->
            if (!yanit.isSuccessful) throw IOException("HTTP ${yanit.code}")
            yanit.body?.bytes() ?: throw IOException("Boş yanıt")
        }

    /** İnternet yoksa ya da depo yanıt vermezse son bilinen liste kullanılır. */
    private fun listeyiAl(depo: String): List<Kayit> {
        val yedek = File(klasor, "liste.json")
        val metin = try {
            val listeler = JSONObject(String(indir(depo))).getJSONArray("pluginLists")
            val tumu = JSONArray()
            for (i in 0 until listeler.length()) {
                val liste = JSONArray(String(indir(listeler.getString(i))))
                for (j in 0 until liste.length()) tumu.put(liste.getJSONObject(j))
            }
            tumu.toString().also { yedek.writeText(it) }
        } catch (e: Exception) {
            if (!yedek.exists()) throw e
            yedek.readText()
        }
        val dizi = JSONArray(metin)
        return (0 until dizi.length()).map { dizi.getJSONObject(it) }
            .filter { it.optInt("status", 1) != 0 }
            .map {
                Kayit(
                    id = it.getString("internalName"),
                    ad = it.optString("name").replace("(Arcana Drama)", "").trim(),
                    url = it.getString("url"),
                    ozet = it.optString("fileHash").removePrefix("sha256-").lowercase(),
                    surum = it.optInt("version"),
                )
            }
            .filter { kayit -> kayit.id.isNotEmpty() && kayit.id.all { it.isLetterOrDigit() || it == '_' } }
    }

    private fun dosyayiAl(kayit: Kayit): File {
        val dosya = File(klasor, "${kayit.id}-${kayit.surum}-${kayit.ozet.take(12)}.cs3")
        if (dosya.exists()) return dosya
        val veri = indir(kayit.url)
        if (kayit.ozet.isNotEmpty() && ozet(veri) != kayit.ozet) throw IOException("Dosya özeti tutmuyor")
        klasor.listFiles().orEmpty().filter { it.name.startsWith("${kayit.id}-") }.forEach { it.delete() }
        val gecici = File(klasor, "${dosya.name}.yeni")
        gecici.writeBytes(veri)
        // Yeni Android sürümleri yazılabilir kod dosyasını çalıştırmaz
        gecici.setReadOnly()
        if (!gecici.renameTo(dosya)) throw IOException("Dosya yerleştirilemedi")
        return dosya
    }

    private fun ozet(veri: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(veri).joinToString("") { "%02x".format(it) }

    private fun ac(kayit: Kayit, dosya: File): YukluEklenti {
        val sinif = ZipFile(dosya).use { zip ->
            val bildirim = zip.getEntry("manifest.json") ?: throw IOException("manifest.json yok")
            JSONObject(zip.getInputStream(bildirim).bufferedReader().readText()).getString("pluginClassName")
        }
        val yukleyici = DexClassLoader(dosya.absolutePath, context.codeCacheDir.absolutePath, null, context.classLoader)
        val eklenti = yukleyici.loadClass(sinif).getDeclaredConstructor().newInstance() as Plugin
        eklenti.filename = dosya.absolutePath
        eklenti.load(context)
        val api = APIHolder.allProviders.toList().last { it.sourcePlugin == dosya.absolutePath }
        return YukluEklenti(kayit.id, kayit.ad.ifBlank { api.name }, eklenti, api)
    }
}
