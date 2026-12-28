package com.nuvio.tv.ui.screens.player

import android.util.Log
import com.nuvio.tv.R
import com.nuvio.tv.core.debrid.DirectDebridPlayableResult
import com.nuvio.tv.core.player.StreamAutoPlaySelector
import com.nuvio.tv.data.local.PlayerSettings
import com.nuvio.tv.domain.model.Stream
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SOURCE_FALLBACK_POLL_COUNT = 30
private const val SOURCE_FALLBACK_POLL_INTERVAL_MS = 500L

/** After this long with no picture, a source that cannot fall back shows an error. */
private const val SOURCE_GIVE_UP_SECONDS = 35

/**
 * Treats a source that shows no first frame within the configured start-up time as failed, so it
 * falls back to the next matching source. Where no fallback applies (a source the user picked, or
 * the last one allowed) an error replaces the endless buffering after [SOURCE_GIVE_UP_SECONDS].
 * Internal retries of the same link do not start the clock again.
 */
internal fun PlayerRuntimeController.scheduleSourceStartupTimeout() {
    val url = currentStreamUrl
    if (sourceStartupTimeoutJob?.isActive == true && sourceStartupTimeoutUrl == url) return
    sourceStartupTimeoutJob?.cancel()
    sourceStartupTimeoutUrl = url
    sourceStartupTimeoutJob = scope.launch {
        fun stillWaiting() = !hasRenderedFirstFrame && currentStreamUrl == url &&
            _uiState.value.error == null && !isInBackground

        val timeoutSeconds = streamAutoPlayFallbackStartupTimeoutSeconds
        delay(timeoutSeconds * 1_000L)
        if (!stillWaiting()) return@launch
        val message = context.getString(R.string.player_error_source_startup_timeout, timeoutSeconds)
        // The check comes first: asking the last source to fall back would also forget its saved link.
        if (sourceFallbackAttempts < streamAutoPlayFallbackMaxSources &&
            tryFallbackToNextSourceAfterError(message)
        ) {
            Log.w(PlayerRuntimeController.TAG, "Source showed no first frame in ${timeoutSeconds}s, falling back")
            return@launch
        }
        // A torrent may need long to find peers.
        if (_uiState.value.isTorrentStream || url.isBlank() || url.startsWith("torrent://")) return@launch
        val remaining = (SOURCE_GIVE_UP_SECONDS - timeoutSeconds).coerceAtLeast(0)
        delay(remaining * 1_000L)
        if (!stillWaiting()) return@launch
        _exoPlayer?.stop()
        _uiState.update {
            it.copy(
                error = context.getString(
                    R.string.player_error_source_startup_timeout,
                    timeoutSeconds + remaining
                ),
                isBuffering = false,
                showLoadingOverlay = false,
                showPauseOverlay = false
            )
        }
    }
}

/**
 * Starts the fallback over for a stream that replaced the playing one in place, such as the next
 * episode. Only a stream auto source selection picked falls back, [autoSelection] then holds the
 * sources tried before it, and the count belongs to the episode the sources were tried for.
 */
internal fun PlayerRuntimeController.restartSourceFallback(
    playbackUrl: String,
    autoSelection: SourceFallbackHandoff.TriedSources?
) {
    sourceFallbackJob?.cancel()
    autoSelectedSourceUrl = playbackUrl.takeIf { url ->
        autoSelection != null && url.isNotBlank() && !url.startsWith("torrent://")
    }
    sourceFallbackAttempts = autoSelection?.attempts ?: 0
    sourceFallbackTriedKeys.clear()
    autoSelection?.let { tried -> sourceFallbackTriedKeys += tried.keys }
}

/** Shows [errorMessage] as the playback error unless the next matching source is tried instead. */
internal fun PlayerRuntimeController.showErrorUnlessSourceFallback(errorMessage: String) {
    if (tryFallbackToNextSourceAfterError(errorMessage)) return
    _uiState.update {
        it.copy(
            error = errorMessage,
            isBuffering = false,
            showLoadingOverlay = false,
            showPauseOverlay = false
        )
    }
}

/**
 * When the auto-selected source fails before playback starts, quietly plays the next source that
 * auto source selection would pick, up to the configured number of further sources. It never
 * applies to a source the user picked, and it excludes the engine switch on error.
 *
 * Returns `true` when a fallback was started and the error must not be shown yet.
 */
internal fun PlayerRuntimeController.tryFallbackToNextSourceAfterError(
    errorMessage: String,
    evenIfPlaying: Boolean = false
): Boolean {
    if (sourceFallbackJob?.isActive == true) return true
    if (!streamAutoPlayFallbackActive || autoSwitchInternalPlayerOnErrorEnabled) return false
    if (!evenIfPlaying && hasRenderedFirstFrame && !tunneledFirstFrameAssumed) return false
    val failedUrl = currentStreamUrl
    if (failedUrl.isBlank() || failedUrl != autoSelectedSourceUrl) return false
    if (sourceFallbackAttempts >= streamAutoPlayFallbackMaxSources) {
        // The last source tried was saved for reuse when it started playing, but it failed.
        streamCacheKey?.let { key -> scope.launch { streamLinkCacheDataStore.remove(key) } }
        return false
    }
    val videoId = currentVideoId ?: contentId ?: return false

    val state = _uiState.value
    val failedAddonName = currentAddonName
    val failedInfoHash = state.currentStreamInfoHash ?: navigationArgs.infoHash
    sourceFallbackTriedKeys += "url:$failedUrl"
    val season = currentSeason
    val episode = currentEpisode

    sourceFallbackJob = scope.launch {
        showRecoveryOverlay()
        // Joins the shared source search, so results the stream screen already found are reused.
        loadSourceStreams(forceRefresh = false)
        val settings = playerSettingsDataStore.playerSettings.first()
        val installedAddonNames = streamAddonsFor(videoId).map { it.displayName }.toSet()

        var polls = 0
        while (sourceFallbackAttempts < streamAutoPlayFallbackMaxSources) {
            val sources = _uiState.value
            val next = nextSourceFallbackCandidate(
                streams = sources.sourceAllStreams,
                settings = settings,
                installedAddonNames = installedAddonNames,
                triedKeys = sourceFallbackTriedKeys,
                failedAddonName = failedAddonName,
                failedInfoHash = failedInfoHash
            )
            if (next == null) {
                val searchDone = !sources.isLoadingSourceStreams &&
                    (sources.sourceAllStreams.isNotEmpty() || sources.sourceStreamsError != null)
                if (searchDone || polls >= SOURCE_FALLBACK_POLL_COUNT) break
                delay(SOURCE_FALLBACK_POLL_INTERVAL_MS)
                polls++
                continue
            }
            sourceFallbackTriedKeys += next.sourceFallbackKey()
            sourceFallbackAttempts++

            val playable = (directDebridResolver.resolveToPlayableStream(next, season, episode)
                as? DirectDebridPlayableResult.Success)?.stream
            val url = playable?.getStreamUrl()
            if (playable == null || url.isNullOrBlank() || url == failedUrl) {
                Log.d(PlayerRuntimeController.TAG, "Fallback source from ${next.addonName} has no playable link, trying the next one")
                continue
            }
            Log.i(
                PlayerRuntimeController.TAG,
                "Source failed to start, falling back to ${playable.name ?: playable.addonName} from ${playable.addonName}"
            )
            switchToSourceStream(playable)
            autoSelectedSourceUrl = currentStreamUrl
            sourceFallbackTriedKeys += "url:$currentStreamUrl"
            return@launch
        }

        // The last source that failed may have been saved for reuse.
        streamCacheKey?.let { streamLinkCacheDataStore.remove(it) }
        _uiState.update {
            it.copy(
                error = errorMessage,
                isBuffering = false,
                showLoadingOverlay = false,
                showPauseOverlay = false
            )
        }
    }
    return true
}

private const val TOO_SHORT_LIMIT_MS = 8 * 60_000L
private const val SHORT_FORM_RUNTIME_MINUTES = 15

/**
 * A trailer or sample that slipped through auto source selection is recognised by being far
 * shorter than the title should be, and replaced by the next source. Short dramas and other
 * short titles are left alone, as is anything whose running time is unknown, and any source
 * the user picked.
 */
internal fun PlayerRuntimeController.skipTooShortAutoSource(durationMs: Long, isLive: Boolean) {
    if (isLive || durationMs <= 0L) return
    if (currentStreamUrl != autoSelectedSourceUrl) return
    val expectedMinutes = expectedRuntimeMinutes() ?: return
    if (!isFarTooShort(durationMs, expectedMinutes)) return
    tryFallbackToNextSourceAfterError(
        context.getString(R.string.player_error_source_too_short),
        evenIfPlaying = true
    )
}

/** Under eight minutes and under a third of a title that is not short by nature. */
internal fun isFarTooShort(durationMs: Long, expectedMinutes: Int): Boolean =
    expectedMinutes >= SHORT_FORM_RUNTIME_MINUTES &&
        durationMs < TOO_SHORT_LIMIT_MS &&
        durationMs < expectedMinutes * 60_000L / 3

private fun PlayerRuntimeController.expectedRuntimeMinutes(): Int? {
    val season = currentSeason
    val episode = currentEpisode
    if (season != null && episode != null) {
        // An episode never borrows the series' running time: short dramas often list none.
        return metaVideos.firstOrNull { it.season == season && it.episode == episode }?.runtime
    }
    val text = metaRuntimeText?.lowercase() ?: return null
    val hours = Regex("(\\d+)\\s*h").find(text)?.groupValues?.get(1)?.toIntOrNull()
    if (hours != null) {
        val rest = Regex("h\\D*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return hours * 60 + rest
    }
    return Regex("\\d+").find(text)?.value?.toIntOrNull()
}

/**
 * The best stream auto source selection would pick from [streams], leaving out the sources
 * already tried and other copies of the torrent that failed.
 */
internal fun nextSourceFallbackCandidate(
    streams: List<Stream>,
    settings: PlayerSettings,
    installedAddonNames: Set<String>,
    triedKeys: Set<String>,
    failedAddonName: String?,
    failedInfoHash: String?
): Stream? {
    val untried = streams.filterNot { stream ->
        stream.sourceFallbackKey() in triedKeys ||
            (failedInfoHash != null && stream.addonName == failedAddonName &&
                stream.getEffectiveInfoHash().equals(failedInfoHash, ignoreCase = true))
    }
    return StreamAutoPlaySelector.selectAutoPlayStream(
        streams = untried,
        mode = settings.streamAutoPlayMode,
        regexPattern = settings.streamAutoPlayRegex,
        source = settings.streamAutoPlaySource,
        installedAddonNames = installedAddonNames,
        selectedAddons = settings.streamAutoPlaySelectedAddons,
        selectedPlugins = settings.streamAutoPlaySelectedPlugins,
        preferredAudioLanguage = settings.preferredAudioLanguage
    )
}

/** Identifies a source across fresh, prepared and resolved copies of the same stream. */
internal fun Stream.sourceFallbackKey(): String =
    getEffectiveInfoHash()?.lowercase()?.let { hash -> "torrent:$addonName:$hash:${getEffectiveFileIdx() ?: -1}" }
        ?: getStreamUrl()?.let { url -> "url:$url" }
        ?: "meta:$addonName:${name.orEmpty()}:${description.orEmpty()}"
