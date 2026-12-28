package com.nuvio.tv.core.player

/**
 * Some plugins hand out the address of an embed web page instead of a video. The player cannot open
 * those and waits on each one until it times out, so automatic selection leaves them out.
 */
object EmbedPageSource {
    private val HOSTS = listOf(
        "vidsrc.me", "vidsrc.to", "vidsrc.cc", "vidsrc.xyz", "vidsrc.net", "vidsrc.in",
        "vidlink.pro", "vidfast.pro", "player.videasy.net", "embed.smashystream.com",
        "multiembed.mov", "2embed.cc", "2embed.org", "autoembed.co", "autoembed.cc",
        "embed.su", "moviesapi.club", "vidjoy.pro", "vidbinge.dev", "vidora.su", "mapple.uk"
    )
    private val VIDEO_PATH = Regex("\\.(m3u8?|mpd|mp4|mkv|webm|ts|avi)", RegexOption.IGNORE_CASE)

    fun isWebPage(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { java.net.URI(url.trim().replace(" ", "%20")) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (VIDEO_PATH.containsMatchIn(url)) return false
        return HOSTS.any { host == it || host.endsWith(".$it") }
    }
}
