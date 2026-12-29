package com.nuvio.tv

import android.content.Context
import android.util.Log
import com.nuvio.tv.core.plugin.PluginManager
import com.nuvio.tv.domain.repository.AddonRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Depodaki uzaktan/eklentiler.json listesini uygulamaya uygular.
 * Yalnızca listeden eklenenler, listeden çıkınca silinir; elle eklenenlere dokunulmaz.
 */
@Singleton
class RemoteSources @Inject constructor(
    @ApplicationContext context: Context,
    private val addons: AddonRepository,
    private val plugins: PluginManager,
    private val httpClient: OkHttpClient
) {
    private val prefs = context.getSharedPreferences("uzaktan_eklentiler", Context.MODE_PRIVATE)

    /** [onInstalling] yalnızca listede henüz kurulmamış bir öğe varsa çağrılır. */
    suspend fun sync(onInstalling: suspend () -> Unit = {}) = withContext(Dispatchers.IO) {
        val json = runCatching { JSONObject(download()) }
            .onFailure { Log.w(TAG, "Liste alınamadı", it) }
            .getOrNull() ?: return@withContext
        val wantedAddons = json.urls("addons") ?: return@withContext
        val wantedPlugins = json.urls("plugins") ?: return@withContext

        val oldAddons = prefs.getStringSet("addons", emptySet()).orEmpty()
        val installedPlugins = prefs.getStringSet("plugins", emptySet()).orEmpty()
            .map { it.substringBeforeLast('|') }.toSet()
        if (!oldAddons.containsAll(wantedAddons) || !installedPlugins.containsAll(wantedPlugins)) {
            withContext(Dispatchers.Main) { onInstalling() }
        }
        (oldAddons - wantedAddons).forEach { url -> runCatching { addons.removeAddon(url) } }
        wantedAddons.forEach { url -> runCatching { addons.addAddon(url) } }
        prefs.edit().putStringSet("addons", wantedAddons).apply()

        // "istenen adres|depo kimliği" biçiminde saklanır
        val oldPlugins = prefs.getStringSet("plugins", emptySet()).orEmpty()
            .associate { it.substringBeforeLast('|') to it.substringAfterLast('|') }
        val kept = mutableSetOf<String>()
        oldPlugins.forEach { (url, id) ->
            if (url !in wantedPlugins) runCatching { plugins.removeRepository(id) }
        }
        wantedPlugins.forEach { url ->
            val oldId = oldPlugins[url]
            if (oldId != null && plugins.repositories.first().any { it.id == oldId }) {
                kept.add("$url|$oldId")
            } else {
                runCatching { plugins.addRepository(url).getOrThrow() }
                    .onSuccess { kept.add("$url|${it.id}") }
                    .onFailure { Log.w(TAG, "Depo eklenemedi: $url", it) }
            }
        }
        prefs.edit().putStringSet("plugins", kept).apply()
    }

    /** Up to 3 denemeyle alır; her deneme, ağın yavaş/aksak olduğu durumlar için kendi DNS yoluna sahip paylaşılan istemciyi kullanır. */
    private fun download(): String {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val request = Request.Builder()
                    .url("$LIST_URL?t=${System.currentTimeMillis()}")
                    .header("Cache-Control", "no-cache")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful && !body.isNullOrBlank()) return body
                    lastError = java.io.IOException("HTTP ${response.code}")
                }
            } catch (e: Exception) {
                lastError = e
            }
            if (attempt < 2) Thread.sleep(1_000L * (attempt + 1))
        }
        throw lastError ?: java.io.IOException("Liste alınamadı")
    }

    private fun JSONObject.urls(key: String): Set<String>? = optJSONArray(key)?.let { array ->
        (0 until array.length()).map { array.optString(it).trim() }.filter { it.isNotEmpty() }.toSet()
    }

    private companion object {
        const val TAG = "RemoteSources"
        const val LIST_URL =
            "https://raw.githubusercontent.com/darknesslord19/Deneme/nuvio-turkce-oncelik/nuvios-tv/uzaktan/eklentiler.json"
    }
}
