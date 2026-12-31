package com.nuvio.app.darktv.drama

import kotlinx.coroutines.delay
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.darktv.DarkTvPanel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Dikey tam ekran oynatıcı: yukarı kaydırınca sonraki bölüm. */
@Composable
internal fun DramaOynaticiEkrani(dizi: DramaDizi, onKapat: () -> Unit) {
    val motor = DarkTvDrama.motor ?: return
    var detay by remember(dizi.anahtar) { mutableStateOf<DramaDetay?>(null) }
    var hata by remember(dizi.anahtar) { mutableStateOf<String?>(null) }
    var deneme by remember(dizi.anahtar) { mutableStateOf(0) }
    PlatformBackHandler(enabled = true, onBack = onKapat)

    LaunchedEffect(dizi.anahtar, deneme) {
        hata = null
        try {
            val gelen = motor.detay(dizi)
            if (gelen.bolumler.isEmpty()) hata = "Bu dizinin bölümleri bulunamadı." else detay = gelen
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            hata = e.message?.takeIf { it.isNotBlank() } ?: "Dizi açılamadı."
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black).clickable(remember { MutableInteractionSource() }, null) {}) {
        val acilan = detay
        if (acilan != null) {
            BolumAkisi(motor, acilan, onKapat)
        } else {
            DramaAfisi(dizi, Modifier.fillMaxSize())
            Box(modifier = Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                val mesaj = hata
                if (mesaj == null) DurumHapi("Hazırlanıyor…", true) else HataKutusu(mesaj) { deneme += 1 }
            }
            UstSatir("Drama", onKapat, Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun BolumAkisi(motor: DramaMotoru, detay: DramaDetay, onKapat: () -> Unit) {
    val dizi = detay.dizi
    val bolumler = detay.bolumler
    val onceki = remember(dizi.anahtar) { DarkTvDrama.izleme(dizi) }
    val ilkSayfa = remember(dizi.anahtar) { bolumler.indexOfFirst { it.no == onceki?.bolum }.coerceAtLeast(0) }
    val sayfalar = rememberPagerState(initialPage = ilkSayfa) { bolumler.size }
    val kapsam = rememberCoroutineScope()
    val kayit by DarkTvDrama.kayit.collectAsStateWithLifecycle()
    val gorunum by DarkTvPanel.gorunum.collectAsStateWithLifecycle()
    val favori = kayit.favoriler.any { it.anahtar == dizi.anahtar }
    var duraklat by remember { mutableStateOf(false) }
    var bolumListesi by remember { mutableStateOf(false) }
    var durum by remember { mutableStateOf<DramaOynatma>(DramaOynatma.Hazirlaniyor) }
    var deneme by remember { mutableStateOf(0) }
    val sayfa = sayfalar.settledPage
    val bolum = bolumler[sayfa]
    var kontrol by remember { mutableStateOf(true) }
    var dokunma by remember { mutableStateOf(0) }
    val oynuyor = durum is DramaOynatma.Oynuyor
    // Hazırlanırken, hatada ve duraklatınca tuşlar ekranda kalır
    val acik = kontrol || duraklat || !oynuyor
    LaunchedEffect(kontrol, duraklat, oynuyor, dokunma) {
        if (kontrol && !duraklat && oynuyor) {
            delay(3_000)
            kontrol = false
        }
    }
    fun git(hedef: Int) {
        dokunma += 1
        if (hedef in bolumler.indices) kapsam.launch { sayfalar.animateScrollToPage(hedef) }
    }
    fun baslangic(b: DramaBolum): Long = onceki?.takeIf { it.bolum == b.no }?.konumMs ?: 0L

    LaunchedEffect(sayfa) {
        durum = DramaOynatma.Hazirlaniyor
        duraklat = false
        kontrol = true
        DarkTvDrama.izlendi(dizi, bolum.no, baslangic(bolum), bolumler.size)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        VerticalPager(state = sayfalar, modifier = Modifier.fillMaxSize()) { indeks ->
            // Dokununca tuşlar çıkar ya da gizlenir; kaydırma sonraki bölüme geçer
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black)
                    .clickable(remember { MutableInteractionSource() }, null) {
                        if (duraklat) {
                            duraklat = false
                            kontrol = false
                        } else {
                            kontrol = !acik
                        }
                    },
            ) {
                DramaAfisi(dizi, Modifier.fillMaxSize())
                Box(modifier = Modifier.fillMaxSize().background(Color(0x73000000)))
                if (indeks == sayfa) {
                    val buBolum = bolumler[indeks]
                    key(buBolum.veri, deneme) {
                        var kaydedilen by remember { mutableStateOf(0L) }
                        var hazirlandi by remember { mutableStateOf(false) }
                        motor.Oynatici(
                            dizi = dizi,
                            bolum = buBolum,
                            baslangicMs = baslangic(buBolum),
                            duraklat = duraklat,
                            kontrolAcik = acik,
                            modifier = Modifier.fillMaxSize(),
                            onDurum = { yeni ->
                                durum = yeni
                                if (yeni is DramaOynatma.Oynuyor) {
                                    if (yeni.konumMs - kaydedilen > 5_000 || yeni.konumMs < kaydedilen) {
                                        kaydedilen = yeni.konumMs
                                        DarkTvDrama.izlendi(dizi, buBolum.no, yeni.konumMs, bolumler.size)
                                    }
                                    // Sonraki bölüm beklemeden açılsın
                                    if (!hazirlandi && yeni.sureMs > 0 && yeni.konumMs > yeni.sureMs * 7 / 10) {
                                        hazirlandi = true
                                        bolumler.getOrNull(indeks + 1)?.let { motor.onHazirla(dizi, it) }
                                    }
                                }
                                if (yeni is DramaOynatma.Bitti) {
                                    // Biten bölüm yeniden açılırsa baştan başlasın
                                    DarkTvDrama.izlendi(dizi, buBolum.no, 0L, bolumler.size)
                                    if (gorunum.drama.otomatikGecis) git(indeks + 1)
                                }
                            },
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = acik,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000)))),
            )
        }
        Box(modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp)) {
            when (val d = durum) {
                DramaOynatma.Hazirlaniyor -> DurumHapi("Hazırlanıyor…", true)
                is DramaOynatma.Hata -> HataKutusu(d.mesaj) {
                    durum = DramaOynatma.Hazirlaniyor
                    deneme += 1
                }
                else -> if (duraklat) DurumHapi("Duraklatıldı", false)
            }
        }
        AnimatedVisibility(acik, Modifier.align(Alignment.TopCenter), fadeIn(), fadeOut()) {
            UstSatir("${bolum.no} / ${bolumler.size}", onKapat, Modifier)
        }
        AnimatedVisibility(acik, Modifier.align(Alignment.BottomCenter), fadeIn(), fadeOut()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 16.dp, end = 12.dp, bottom = 18.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(dizi.ad, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${bolum.no}. Bölüm · ${if (dizi.dublaj) "Türkçe Dublaj" else "Altyazılı"}",
                        modifier = Modifier.padding(top = 2.dp),
                        color = Color(0xFFC4C4CB),
                        fontSize = 13.sp,
                    )
                    Text(
                        text = "Bölümler (${bolumler.size})",
                        modifier = Modifier
                            .padding(top = 11.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33FFFFFF))
                            .clickable { bolumListesi = true }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    YanDugme(
                        simge = if (favori) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        etiket = "Favori",
                        renk = if (favori) Color(0xFFFF4D6D) else Color.White,
                    ) {
                        dokunma += 1
                        DarkTvDrama.favoriDegistir(dizi)
                    }
                    YanDugme(
                        simge = if (duraklat) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        etiket = if (duraklat) "Oynat" else "Duraklat",
                    ) {
                        duraklat = !duraklat
                        kontrol = true
                    }
                    YanDugme(Icons.Filled.KeyboardArrowUp, "Önceki bölüm") { git(sayfa - 1) }
                    YanDugme(Icons.Filled.KeyboardArrowDown, "Sonraki bölüm") { git(sayfa + 1) }
                }
            }
        }
        val oynayan = durum as? DramaOynatma.Oynuyor
        val oran = if (oynayan != null && oynayan.sureMs > 0) (oynayan.konumMs.toFloat() / oynayan.sureMs).coerceIn(0f, 1f) else 0f
        Box(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .height(if (acik) 3.dp else 2.dp)
                .alpha(if (acik) 1f else 0.45f)
                .background(Color(0x33FFFFFF)),
        ) {
            Box(modifier = Modifier.fillMaxWidth(oran).fillMaxHeight().background(dramaGecisi))
        }
    }
    if (bolumListesi) {
        BolumPenceresi(dizi, bolumler, sayfa, onKapat = { bolumListesi = false }) { hedef ->
            bolumListesi = false
            kapsam.launch { sayfalar.scrollToPage(hedef) }
        }
    }
}

@Composable
private fun UstSatir(metin: String, onKapat: () -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Hap(metin, null)
        Spacer(modifier = Modifier.weight(1f))
        Hap("Kapat", onKapat)
    }
}

@Composable
private fun Hap(metin: String, onClick: (() -> Unit)?) {
    Text(
        text = metin,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xAA000000))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 17.dp, vertical = 11.dp),
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun DurumHapi(metin: String, donen: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC000000))
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (donen) NuvioLoadingIndicator(modifier = Modifier.size(18.dp))
        Text(metin, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HataKutusu(mesaj: String, onTekrar: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xE6141416)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(mesaj, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
        Text(
            text = "Tekrar dene",
            modifier = Modifier
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(50))
                .background(dramaGecisi)
                .clickable(onClick = onTekrar)
                .padding(horizontal = 22.dp, vertical = 11.dp),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun YanDugme(simge: ImageVector, etiket: String, renk: Color = Color.White, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0x99000000)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(simge, contentDescription = etiket, tint = renk, modifier = Modifier.size(25.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BolumPenceresi(
    dizi: DramaDizi,
    bolumler: List<DramaBolum>,
    acik: Int,
    onKapat: () -> Unit,
    onSec: (Int) -> Unit,
) {
    val izgara = rememberLazyGridState(initialFirstVisibleItemIndex = (acik - 10).coerceAtLeast(0))
    NuvioModalBottomSheet(onDismissRequest = onKapat, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(dizi.ad, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${bolumler.size} bölüm",
                modifier = Modifier.padding(bottom = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                state = izgara,
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                contentPadding = PaddingValues(bottom = nuvioSafeBottomPadding(20.dp)),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                items(bolumler.indices.toList()) { indeks ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.25f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(if (indeks == acik) Modifier.background(dramaGecisi) else Modifier.background(Color(0x14FFFFFF)))
                            .clickable { onSec(indeks) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${bolumler[indeks].no}",
                            color = if (indeks < acik) Color(0xFF85858D) else Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
