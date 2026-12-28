package com.nuvio.tv.core.player

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Reads an HLS master playlist to learn whether it really carries Turkish audio or subtitles,
 * which the stream's label often does not say.
 */
internal object TurkishHlsProbe {
    private const val MAX_BYTES = 256L * 1024L
    private const val PENDING = -1

    private val results = ConcurrentHashMap<String, Int>()
    private val client by lazy {
        OkHttpClient.Builder().callTimeout(4, TimeUnit.SECONDS).build()
    }
    private val hlsUrl = Regex(
        "\\.m3u8?(?:$|[?#&])|/(?:hls|master|playlist)(?:/|$|\\?)",
        RegexOption.IGNORE_CASE
    )
    private val turkishMedia = Regex(
        "LANGUAGE\\s*=\\s*\"(?:tr|tur|turkish)(?:[-_][a-z]{2})?\"|NAME\\s*=\\s*\"(?:türkçe|turkce|turkish)",
        RegexOption.IGNORE_CASE
    )

    /** 2 = Turkish audio, 1 = Turkish subtitles, 0 = neither or not known. */
    fun rankOf(url: String?): Int = url?.let { results[it] }?.coerceAtLeast(0) ?: 0

    /** True when the playlist showed something Turkish. Each address is fetched only once. */
    suspend fun probe(url: String, headers: Map<String, String>?): Boolean {
        if (!url.startsWith("http", ignoreCase = true) || !hlsUrl.containsMatchIn(url)) return false
        if (results.putIfAbsent(url, PENDING) != null) return false
        val rank = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).apply {
                    headers?.forEach { (name, value) -> header(name, value) }
                }.build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use 0
                    val source = response.body?.source() ?: return@use 0
                    source.request(MAX_BYTES)
                    rankPlaylist(source.buffer.snapshot().utf8())
                }
            }.getOrDefault(0)
        }
        results[url] = rank
        return rank > 0
    }

    fun rankPlaylist(playlist: String): Int {
        if (!playlist.trimStart().startsWith("#EXTM3U")) return 0
        var rank = 0
        playlist.lineSequence()
            .filter { it.startsWith("#EXT-X-MEDIA:") && turkishMedia.containsMatchIn(it) }
            .forEach { line ->
                if ("TYPE=AUDIO" in line) return 2
                if ("TYPE=SUBTITLES" in line) rank = 1
            }
        return rank
    }
}
