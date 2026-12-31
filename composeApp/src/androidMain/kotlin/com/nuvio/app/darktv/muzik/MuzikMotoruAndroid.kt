package com.nuvio.app.darktv.muzik

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.audiofx.Equalizer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/** Radyo ve telefondaki şarkıları çalar; ekran kapalıyken [MuzikServisi] sayesinde sürer. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MuzikMotoruAndroid(private val context: Context) : MuzikMotoru {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _durum = MutableStateFlow(MuzikDurumu())
    override val durum: StateFlow<MuzikDurumu> = _durum.asStateFlow()

    private var oynatici: ExoPlayer? = null
    private var ekolayzer: Equalizer? = null
    private var oturum: MediaSession? = null
    private var kapak: Bitmap? = null
    private var kapakIsi: Job? = null
    private var sayacIsi: Job? = null
    private var uykuIsi: Job? = null
    private var tekrarIsi: Job? = null
    private var bosIsi: Job? = null
    private var denenen = 0

    init {
        aktif = this
    }

    // --- Çalma

    override fun cal(liste: List<Parca>, sira: Int) {
        if (sira !in liste.indices) return
        DarkTvMuzik.kaydiOku()
        _durum.update { it.copy(sira = liste, eko = DarkTvMuzik.kayit.value.eko) }
        siradanCal(sira)
    }

    override fun siradanCal(sira: Int) {
        val parca = _durum.value.sira.getOrNull(sira) ?: return
        denenen = 0
        _durum.update {
            it.copy(su = sira, konumMs = 0, sureMs = parca.sureMs, hata = null, yayin = null, bekliyor = true)
        }
        DarkTvMuzik.calindi(parca)
        DarkTvMuzik.dinlemeBildir(parca)
        kapagiYukle(parca)
        ac(parca, parca.adres)
        oturumuYenile()
        servisiBaslat()
    }

    private fun ac(parca: Parca, adres: String) {
        tekrarIsi?.cancel()
        val oge = MediaItem.Builder().setUri(adres)
        if (parca.hls) oge.setMimeType(MimeTypes.APPLICATION_M3U8)
        val o = oynaticiAl()
        o.setMediaItem(oge.build())
        o.prepare()
        o.playWhenReady = true
    }

    private fun oynaticiAl(): ExoPlayer = oynatici ?: run {
        val ses = context.getSystemService(AudioManager::class.java)?.generateAudioSessionId() ?: AudioManager.ERROR
        val ag = OkHttpDataSource.Factory(
            OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build(),
        ).setUserAgent("DarkMobil/1.0")
        val yeni = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, ag)))
            .build()
        if (ses > 0) yeni.setAudioSessionId(ses)
        yeni.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        yeni.setHandleAudioBecomingNoisy(true)
        yeni.setWakeMode(C.WAKE_MODE_NETWORK)
        yeni.addListener(dinleyici)
        oynatici = yeni
        ekolayzer = if (ses > 0) runCatching { Equalizer(0, ses) }.getOrNull() else null
        _durum.update { it.copy(ekoVar = ekolayzer != null) }
        ekoyuUygula(_durum.value.eko)
        yeni
    }

    private val dinleyici = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val once = _durum.value
            val sure = player.duration.takeIf { it > 0 && once.parca?.canli != true } ?: once.parca?.sureMs ?: 0
            // Yeniden bağlanma beklenirken düğme "duraklat" olarak kalır
            val deniyor = tekrarIsi?.isActive == true
            _durum.update {
                it.copy(
                    caliyor = deniyor || (player.playWhenReady && player.playbackState != Player.STATE_IDLE),
                    bekliyor = deniyor || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING),
                    konumMs = player.currentPosition.coerceAtLeast(0),
                    sureMs = sure,
                )
            }
            if (player.playbackState == Player.STATE_READY) {
                denenen = 0
                if (_durum.value.hata != null) _durum.update { it.copy(hata = null) }
            }
            sayaciYonet()
            oturumuYenile()
        }

        override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
            if (_durum.value.parca?.canli != true) return
            val yazi = mediaMetadata.title?.toString()?.trim()?.takeIf { it.length > 2 }
            _durum.update { it.copy(yayin = yazi) }
            oturumuYenile()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) return
            // Canlı yayın bitmez; sunucu bağlantıyı kestiyse yeniden bağlanılır
            if (_durum.value.parca?.canli == true) yenidenDene() else sonraki(kendiliginden = true)
        }

        override fun onPlayerError(error: PlaybackException) = yenidenDene()
    }

    private fun yenidenDene() {
        val parca = _durum.value.parca ?: return
        denenen += 1
        val adresler = listOfNotNull(parca.adres, parca.yedek)
        if (denenen > (if (parca.canli) 3 else 0)) {
            oynatici?.stop()
            _durum.update {
                it.copy(
                    caliyor = false,
                    bekliyor = false,
                    hata = if (parca.canli) "Bu radyo şu an yayın vermiyor." else "Bu şarkı açılamadı.",
                )
            }
            oturumuYenile()
            return
        }
        tekrarIsi?.cancel()
        tekrarIsi = scope.launch {
            _durum.update { it.copy(bekliyor = true) }
            delay(denenen * 1_200L)
            if (_durum.value.parca?.id == parca.id) ac(parca, adresler[denenen % adresler.size])
        }
    }

    override fun durDevam() {
        val o = oynatici
        val d = _durum.value
        when {
            d.parca == null -> Unit
            d.caliyor || tekrarIsi?.isActive == true -> duraklat()
            o == null || o.playbackState == Player.STATE_IDLE || o.playbackState == Player.STATE_ENDED -> siradanCal(d.su)
            // Duraklatılan canlı yayın kaldığı yerden değil, şu anki yerinden sürer
            d.parca?.canli == true -> siradanCal(d.su)
            else -> {
                o.play()
                servisiBaslat()
            }
        }
    }

    fun duraklat() {
        tekrarIsi?.cancel()
        oynatici?.pause()
        _durum.update { it.copy(caliyor = false, bekliyor = false) }
        oturumuYenile()
    }

    override fun ileri() = sonraki(kendiliginden = false)

    private fun sonraki(kendiliginden: Boolean) {
        val d = _durum.value
        if (d.sira.isEmpty()) return
        val yeni = when {
            kendiliginden && d.tekrar == MuzikTekrari.TEK -> d.su
            d.karisik && d.sira.size > 1 -> d.sira.indices.filter { it != d.su }.random()
            d.su + 1 < d.sira.size -> d.su + 1
            kendiliginden && d.tekrar == MuzikTekrari.KAPALI -> {
                duraklat()
                return
            }
            else -> 0
        }
        siradanCal(yeni)
    }

    override fun geri() {
        val d = _durum.value
        if (d.sira.isEmpty()) return
        if (d.parca?.canli == false && d.konumMs > 4_000) konum(0) else siradanCal(if (d.su > 0) d.su - 1 else d.sira.lastIndex)
    }

    override fun siradanCikar(sira: Int) {
        val d = _durum.value
        if (sira !in d.sira.indices || sira == d.su) return
        _durum.update { it.copy(sira = it.sira.filterIndexed { i, _ -> i != sira }, su = if (sira < it.su) it.su - 1 else it.su) }
    }

    override fun konum(ms: Long) {
        if (_durum.value.parca?.canli == true) return
        oynatici?.seekTo(ms)
        _durum.update { it.copy(konumMs = ms) }
        oturumuYenile()
    }

    override fun karisik() = _durum.update { it.copy(karisik = !it.karisik) }

    override fun tekrar() = _durum.update {
        it.copy(tekrar = MuzikTekrari.entries[(it.tekrar.ordinal + 1) % MuzikTekrari.entries.size])
    }

    override fun uyku(dakika: Int) {
        uykuIsi?.cancel()
        if (dakika <= 0) {
            _durum.update { it.copy(uykuBitis = 0) }
            return
        }
        _durum.update { it.copy(uykuBitis = System.currentTimeMillis() + dakika * 60_000L) }
        uykuIsi = scope.launch {
            delay(dakika * 60_000L)
            // Ses birden kesilmesin
            for (adim in 9 downTo 0) {
                oynatici?.volume = adim / 10f
                delay(400)
            }
            duraklat()
            oynatici?.volume = 1f
            _durum.update { it.copy(uykuBitis = 0) }
        }
    }

    override fun kapat() {
        listOf(sayacIsi, uykuIsi, tekrarIsi, bosIsi, kapakIsi).forEach { it?.cancel() }
        ekolayzer?.release()
        ekolayzer = null
        oynatici?.removeListener(dinleyici)
        oynatici?.release()
        oynatici = null
        oturum?.release()
        oturum = null
        kapak = null
        _durum.value = MuzikDurumu(eko = _durum.value.eko)
        context.stopService(Intent(context, MuzikServisi::class.java))
    }

    private fun sayaciYonet() {
        val caliyor = _durum.value.caliyor
        if (caliyor) {
            bosIsi?.cancel()
            bosIsi = null
            if (sayacIsi?.isActive != true) {
                sayacIsi = scope.launch {
                    while (true) {
                        delay(500)
                        oynatici?.let { o -> _durum.update { it.copy(konumMs = o.currentPosition.coerceAtLeast(0)) } }
                    }
                }
            }
        } else {
            sayacIsi?.cancel()
            // On dakika duraklatılmış kalırsa bildirim ve servis kapanır
            if (bosIsi?.isActive != true && _durum.value.parca != null) {
                bosIsi = scope.launch {
                    delay(10 * 60_000L)
                    if (!_durum.value.caliyor) kapat()
                }
            }
        }
    }

    // --- Ekolayzer

    override fun eko(bantlar: List<Int>) {
        _durum.update { it.copy(eko = bantlar) }
        ekoyuUygula(bantlar)
        DarkTvMuzik.ekoKaydet(bantlar)
    }

    private fun ekoyuUygula(bantlar: List<Int>) {
        val e = ekolayzer ?: return
        runCatching {
            val (alt, ust) = e.bandLevelRange.let { it[0].toInt() to it[1].toInt() }
            for (bant in 0 until e.numberOfBands) {
                // Telefonun bant sayısı farklıysa her bant en yakın sürgüyü izler
                val hz = e.getCenterFreq(bant.toShort()) / 1_000
                val yakin = frekanslar.indices.minBy { abs(kotlin.math.ln(hz.coerceAtLeast(1).toDouble() / frekanslar[it])) }
                e.setBandLevel(bant.toShort(), (bantlar.getOrElse(yakin) { 0 } * 100).coerceIn(alt, ust).toShort())
            }
            e.enabled = bantlar.any { it != 0 }
        }
    }

    // --- Bildirim ve kilit ekranı

    private fun kapagiYukle(parca: Parca) {
        kapak = null
        kapakIsi?.cancel()
        val adres = parca.kapak ?: return
        kapakIsi = scope.launch {
            val istek = ImageRequest.Builder(context).data(adres).size(512).allowHardware(false).build()
            val sonuc = runCatching { SingletonImageLoader.get(context).execute(istek) }.getOrNull() as? SuccessResult
            kapak = sonuc?.let { runCatching { it.image.toBitmap() }.getOrNull() }
            if (kapak != null) oturumuYenile()
        }
    }

    private fun oturumAl(): MediaSession = oturum ?: MediaSession(context, "DarkMobilMuzik").also { yeni ->
        yeni.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                if (!_durum.value.caliyor) durDevam()
            }

            override fun onPause() = duraklat()
            override fun onStop() = kapat()
            override fun onSkipToNext() = ileri()
            override fun onSkipToPrevious() = geri()
            override fun onSeekTo(pos: Long) = konum(pos)
        })
        yeni.isActive = true
        oturum = yeni
    }

    private fun oturumuYenile() {
        val d = _durum.value
        val parca = d.parca ?: return
        val o = oturumAl()
        val bilgi = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, d.yayin ?: parca.ad)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, if (d.yayin != null) parca.ad else parca.alt)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, if (parca.canli) -1 else d.sureMs)
        kapak?.let { bilgi.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) }
        o.setMetadata(bilgi.build())
        val islemler = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            (if (parca.canli) 0L else PlaybackState.ACTION_SEEK_TO)
        val hal = when {
            d.bekliyor -> PlaybackState.STATE_BUFFERING
            d.caliyor -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        o.setPlaybackState(
            PlaybackState.Builder().setActions(islemler)
                .setState(hal, if (parca.canli) PlaybackState.PLAYBACK_POSITION_UNKNOWN else d.konumMs, if (d.caliyor) 1f else 0f)
                .build(),
        )
        MuzikServisi.bildirimiYenile(context, this)
    }

    internal val belirtec: MediaSession.Token? get() = oturum?.sessionToken
    internal val kapakResmi: Bitmap? get() = kapak

    private fun servisiBaslat() {
        // Uygulama arka plandayken Android yeni servis açtırmayabilir; açık olan servis zaten sürer
        runCatching { ContextCompat.startForegroundService(context, Intent(context, MuzikServisi::class.java)) }
    }

    // --- Telefondaki şarkılar

    private val izin = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    override fun izinVar(): Boolean = ContextCompat.checkSelfPermission(context, izin) == PackageManager.PERMISSION_GRANTED

    @Composable
    override fun izinIsteyici(onSonuc: (Boolean) -> Unit): () -> Unit {
        val soran = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onSonuc)
        return { soran.launch(izin) }
    }

    @SuppressLint("InlinedApi")
    override suspend fun telefonSarkilari(): List<Parca> = withContext(Dispatchers.IO) {
        val sutunlar = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val bulunan = mutableListOf<Parca>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            sutunlar,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { satir ->
            while (satir.moveToNext()) {
                val no = satir.getLong(0)
                val adres = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, no)
                bulunan += Parca(
                    id = "telefon-$no",
                    ad = satir.getString(1).orEmpty().ifBlank { "Adsız şarkı" },
                    alt = satir.getString(2).orEmpty().takeIf { it != MediaStore.UNKNOWN_STRING }.orEmpty(),
                    adres = adres.toString(),
                    kapak = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), satir.getLong(3)).toString(),
                    sureMs = satir.getLong(4),
                )
            }
        }
        bulunan
    }

    internal companion object {
        private val frekanslar = listOf(60, 230, 910, 3_600, 14_000)

        /** Servis ve bildirim düğmeleri çalan motora buradan ulaşır. */
        var aktif: MuzikMotoruAndroid? = null
            private set
    }
}
