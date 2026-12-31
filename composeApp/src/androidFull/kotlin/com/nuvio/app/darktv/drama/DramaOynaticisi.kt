package com.nuvio.app.darktv.drama

import com.nuvio.app.darktv.DarkTvPanel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.common.text.Cue
import android.util.TypedValue
import android.graphics.Typeface
import android.content.Context
import android.net.Uri
import android.view.Gravity
import android.view.TextureView
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.SubtitleView
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private class HazirBolum(
    val link: ExtractorLink,
    val istemci: OkHttpClient,
    val basliklar: Map<String, String>,
    val altyazi: File?,
    val altyaziTuru: String,
)

private val temelIstemci by lazy {
    OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
}

@Composable
internal fun DramaOynaticisi(
    motor: DramaMotoruAndroid,
    dizi: DramaDizi,
    bolum: DramaBolum,
    baslangicMs: Long,
    duraklat: Boolean,
    kontrolAcik: Boolean,
    modifier: Modifier,
    onDurum: (DramaOynatma) -> Unit,
) {
    val context = LocalContext.current
    val durumBildir by rememberUpdatedState(onDurum)
    var sira by remember { mutableStateOf(0) }
    var baglantilar by remember { mutableStateOf<DramaBaglantilari?>(null) }
    var hazir by remember { mutableStateOf<HazirBolum?>(null) }

    LaunchedEffect(sira) {
        durumBildir(DramaOynatma.Hazirlaniyor)
        hazir = null
        try {
            val bulunan = baglantilar ?: motor.baglantilar(dizi, bolum).also { baglantilar = it }
            val link = bulunan.linkler.getOrNull(sira)
            if (link == null) {
                durumBildir(DramaOynatma.Hata("Bu bölüm açılamadı. Sonraki bölümü deneyebilirsin."))
            } else {
                hazir = withContext(Dispatchers.IO) { bolumuHazirla(context, dizi, bulunan, link) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            durumBildir(DramaOynatma.Hata(e.message ?: "Bu bölüm açılamadı."))
        }
    }

    hazir?.let { bolumHazir ->
        VideoYuzeyi(
            hazir = bolumHazir,
            baslangicMs = baslangicMs,
            duraklat = duraklat,
            kontrolAcik = kontrolAcik,
            modifier = modifier,
            onDurum = { durumBildir(it) },
            onAcilmadi = { sira += 1 },
        )
    }
}

private fun bolumuHazirla(context: Context, dizi: DramaDizi, bulunan: DramaBaglantilari, link: ExtractorLink): HazirBolum {
    val basliklar = buildMap {
        put("User-Agent", USER_AGENT)
        if (link.referer.isNotBlank()) put("Referer", link.referer)
        putAll(link.headers)
    }
    val araci = bulunan.araci(link)
    val istemci = if (araci != null) temelIstemci.newBuilder().addInterceptor(araci).build() else temelIstemci
    // Dublajlı bölümde altyazı açılmaz
    val secilen = if (dizi.dublaj) null else bulunan.altyazilar.firstOrNull { it.turkceMi() } ?: bulunan.altyazilar.singleOrNull()
    val icerik = secilen?.let { altyazi ->
        runCatching {
            val istek = Request.Builder().url(altyazi.url)
            (basliklar + altyazi.headers.orEmpty()).forEach { (ad, deger) -> istek.header(ad, deger) }
            istemci.newBuilder().callTimeout(8, TimeUnit.SECONDS).build().newCall(istek.build()).execute().use { yanit ->
                if (yanit.isSuccessful) yanit.body?.string() else null
            }
        }.getOrNull()
    }?.removePrefix("\uFEFF")?.trimStart()?.takeIf { "-->" in it }
    val dosya = icerik?.let { metin -> File(context.cacheDir, "drama_altyazi_${bulunan.hashCode()}.txt").apply { writeText(metin) } }
    val tur = if (icerik?.startsWith("WEBVTT") == true) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
    return HazirBolum(link, istemci, basliklar, dosya, tur)
}

/** Dosyadaki konum bilgisi atılır; yazı hep bizim belirlediğimiz yerde durur. */
@androidx.annotation.OptIn(UnstableApi::class)
private fun Cue.altaAl(): Cue =
    if (text == null) {
        this
    } else {
        buildUpon()
            .setLine(Cue.DIMEN_UNSET, Cue.TYPE_UNSET)
            .setLineAnchor(Cue.TYPE_UNSET)
            .setPosition(Cue.DIMEN_UNSET)
            .setPositionAnchor(Cue.TYPE_UNSET)
            .setSize(Cue.DIMEN_UNSET)
            .build()
    }

private fun SubtitleFile.turkceMi(): Boolean =
    lang.lowercase().let { it.startsWith("tr") || it.startsWith("tür") || it.startsWith("tur") }

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoYuzeyi(
    hazir: HazirBolum,
    baslangicMs: Long,
    duraklat: Boolean,
    kontrolAcik: Boolean,
    modifier: Modifier,
    onDurum: (DramaOynatma) -> Unit,
    onAcilmadi: () -> Unit,
) {
    val context = LocalContext.current
    val yasam = LocalLifecycleOwner.current
    val duraklatildi by rememberUpdatedState(duraklat)
    val durumBildir by rememberUpdatedState(onDurum)
    val acilmadi by rememberUpdatedState(onAcilmadi)
    val kap = remember(context) { VideoKabi(context) }
    val gorunum by DarkTvPanel.gorunum.collectAsStateWithLifecycle()

    val oynatici = remember(hazir) {
        val ag = OkHttpDataSource.Factory(hazir.istemci).setDefaultRequestProperties(hazir.basliklar)
        val oge = MediaItem.Builder().setUri(hazir.link.url)
        when (hazir.link.type) {
            ExtractorLinkType.M3U8 -> oge.setMimeType(MimeTypes.APPLICATION_M3U8)
            ExtractorLinkType.DASH -> oge.setMimeType(MimeTypes.APPLICATION_MPD)
            else -> Unit
        }
        hazir.altyazi?.let { dosya ->
            val altyazi = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(dosya))
                .setMimeType(hazir.altyaziTuru)
                .setLanguage("tr")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            oge.setSubtitleConfigurations(listOf(altyazi))
        }
        val yeni = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, ag)))
            .build()
        yeni.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            true,
        )
        yeni.setHandleAudioBecomingNoisy(true)
        yeni.trackSelectionParameters = yeni.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage("tr")
            .setPreferredTextLanguage("tr")
            .build()
        yeni.setMediaItem(oge.build(), baslangicMs)
        yeni.prepare()
        yeni.playWhenReady = !duraklatildi
        yeni
    }

    DisposableEffect(oynatici, yasam) {
        val dinleyici = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) durumBildir(DramaOynatma.Bitti)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                kap.boyutla(videoSize)
            }

            override fun onCues(cueGroup: CueGroup) {
                kap.altyazi.setCues(cueGroup.cues.map { it.altaAl() })
            }

            override fun onPlayerError(error: PlaybackException) {
                acilmadi()
            }
        }
        val izleyici = LifecycleEventObserver { _, olay ->
            when (olay) {
                Lifecycle.Event.ON_START -> if (!duraklatildi) oynatici.play()
                Lifecycle.Event.ON_STOP -> oynatici.pause()
                else -> Unit
            }
        }
        oynatici.addListener(dinleyici)
        oynatici.setVideoTextureView(kap.doku)
        yasam.lifecycle.addObserver(izleyici)
        onDispose {
            yasam.lifecycle.removeObserver(izleyici)
            oynatici.removeListener(dinleyici)
            oynatici.clearVideoSurface()
            oynatici.release()
            kap.altyazi.setCues(emptyList())
        }
    }

    LaunchedEffect(oynatici, duraklat) { oynatici.playWhenReady = !duraklat }

    LaunchedEffect(oynatici) {
        var bekleme = 0
        var basladi = false
        while (true) {
            if (oynatici.playbackState == Player.STATE_READY) {
                basladi = true
                durumBildir(DramaOynatma.Oynuyor(oynatici.currentPosition, oynatici.duration.coerceAtLeast(0)))
            } else if (!basladi) {
                bekleme += 1
                // 25 saniyede başlamadıysa kaynağın sıradaki adresi denenir
                if (bekleme > 50) {
                    acilmadi()
                    break
                }
            }
            delay(500)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { kap },
        update = {
            it.keepScreenOn = !duraklat
            it.yaziyiAyarla(gorunum.drama.yaziBoyu, gorunum.drama.yaziStili, kontrolAcik)
        },
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
private class VideoKabi(context: Context) : FrameLayout(context) {
    val doku = TextureView(context)
    val altyazi = SubtitleView(context)
    private val cerceve = AspectRatioFrameLayout(context)

    init {
        cerceve.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        cerceve.addView(doku, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        altyazi.setApplyEmbeddedStyles(false)
        altyazi.setApplyEmbeddedFontSizes(false)
        yaziyiAyarla("orta", "kutu", true)
        addView(cerceve, LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
        addView(altyazi, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    fun yaziyiAyarla(boy: String, stil: String, kontrolAcik: Boolean) {
        val punto = when (boy) {
            "kucuk" -> 17f
            "buyuk" -> 24f
            else -> 20f
        }
        val kenarli = stil == "kenar"
        altyazi.setStyle(
            CaptionStyleCompat(
                android.graphics.Color.WHITE,
                if (kenarli) android.graphics.Color.TRANSPARENT else 0xB8000000.toInt(),
                android.graphics.Color.TRANSPARENT,
                if (kenarli) CaptionStyleCompat.EDGE_TYPE_OUTLINE else CaptionStyleCompat.EDGE_TYPE_NONE,
                android.graphics.Color.BLACK,
                Typeface.DEFAULT_BOLD,
            ),
        )
        altyazi.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, punto)
        // Tuşlar açıkken yazı onların üstüne çıkar
        altyazi.setBottomPaddingFraction(if (kontrolAcik) 0.29f else 0.11f)
    }

    fun boyutla(boyut: VideoSize) {
        if (boyut.width == 0 || boyut.height == 0) return
        val oran = boyut.width * boyut.pixelWidthHeightRatio / boyut.height
        // Dikey video ekranı doldurur, yatay video kırpılmadan sığar
        cerceve.resizeMode = if (oran < 0.8f) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
        cerceve.setAspectRatio(oran)
    }
}
