package com.nuvio.app.darktv.drama

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.darktv.DarkTvPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

internal val dramaGecisi = Brush.horizontalGradient(listOf(Color(0xFFF59A23), Color(0xFFB0308F)))
private val koyuEtiket = Color(0xD90B0B0D)

private enum class DramaDili(val ad: String, val uygun: (DramaDizi) -> Boolean) {
    TUMU("Tümü", { true }),
    TURKCE("Türkçe", { it.dublaj }),
    YABANCI("Yabancı", { !it.dublaj }),
}

@Composable
internal fun DramaScreen(onBack: () -> Unit) {
    var secili by remember { mutableStateOf<DramaDizi?>(null) }
    LaunchedEffect(Unit) { DarkTvDrama.baslat() }
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DramaListesi(onBack = onBack, onSec = { secili = it })
        secili?.let { dizi -> DramaOynaticiEkrani(dizi = dizi, onKapat = { secili = null }) }
    }
}

@Composable
private fun DramaListesi(onBack: () -> Unit, onSec: (DramaDizi) -> Unit) {
    val durum by DarkTvDrama.durum.collectAsStateWithLifecycle()
    val kayit by DarkTvDrama.kayit.collectAsStateWithLifecycle()
    val gorunum by DarkTvPanel.gorunum.collectAsStateWithLifecycle()
    var dil by rememberSaveable { mutableStateOf(DramaDili.TUMU) }
    var sorgu by rememberSaveable { mutableStateOf("") }
    var favoriler by rememberSaveable { mutableStateOf(false) }
    var kaynaklarAcik by remember { mutableStateOf(false) }
    val izgara = rememberLazyGridState()

    LaunchedEffect(sorgu) {
        delay(500)
        if (sorgu.trim() != DarkTvDrama.durum.value.sorgu) DarkTvDrama.ara(sorgu)
    }

    val aramada = sorgu.trim().length > 1
    val tumu = when {
        favoriler -> kayit.favoriler
        aramada -> durum.sonuclar
        else -> durum.diziler
    }
    val gorunen = remember(tumu, dil) { tumu.filter(dil.uygun).distinctBy { it.anahtar } }
    val devamEdilen = if (!aramada && !favoriler) kayit.izlenenler.filter { dil.uygun(it.dizi) }.take(2) else emptyList()

    LaunchedEffect(izgara, durum.devam, durum.yukleniyor, aramada, favoriler, dil) {
        if (aramada || favoriler || !durum.devam || durum.yukleniyor) return@LaunchedEffect
        snapshotFlow { izgara.layoutInfo }
            .map { (it.visibleItemsInfo.lastOrNull()?.index ?: 0) >= it.totalItemsCount - 8 }
            .distinctUntilChanged()
            .filter { it }
            .collect { DarkTvDrama.devaminiYukle() }
    }

    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).padding(top = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NuvioBackButton(
                onClick = onBack,
                modifier = Modifier.size(42.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                iconSize = 24.dp,
            )
            Text(
                text = if (favoriler) "Favoriler" else "Drama Dizileri",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            YuvarlakDugme(if (favoriler) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favoriler") {
                favoriler = !favoriler
            }
            YuvarlakDugme(Icons.Filled.Tune, "Kaynaklar") { kaynaklarAcik = true }
        }
        BasicTextField(
            value = sorgu,
            onValueChange = { sorgu = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            singleLine = true,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            decorationBox = { alan ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                ) {
                    if (sorgu.isEmpty()) Text("Drama ara", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    alan()
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp),
        ) {
            DramaDili.entries.forEach { secenek ->
                val acik = secenek == dil
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .then(if (acik) Modifier.background(dramaGecisi) else Modifier)
                        .clickable { dil = secenek },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${secenek.ad} (${tumu.count(secenek.uygun)})",
                        color = if (acik) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        if (durum.yukleniyor && !favoriler && !aramada && durum.toplam > 0 && durum.hazir < durum.toplam) {
            Text(
                text = "Kaynaklar hazırlanıyor · ${durum.hazir}/${durum.toplam}",
                modifier = Modifier.padding(start = 18.dp, top = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val sutun = when {
                maxWidth >= 840.dp -> 5
                maxWidth >= 520.dp -> 3
                else -> 2
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(sutun),
                state = izgara,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = nuvioSafeBottomPadding(24.dp)),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (devamEdilen.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { Baslik("İzlemeye devam et") }
                    items(devamEdilen, key = { "devam-${it.dizi.anahtar}" }) { izleme ->
                        DramaKarti(izleme.dizi, gorunum.drama.bolumSayisi, izleme, onSec)
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { Baslik("Tüm dramalar") }
                }
                items(gorunen, key = { it.anahtar }) { dizi ->
                    DramaKarti(dizi, gorunum.drama.bolumSayisi, null, onSec)
                }
                val bekliyor = (aramada && durum.araniyor) || (!aramada && !favoriler && durum.yukleniyor)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                        if (bekliyor) {
                            NuvioLoadingIndicator(modifier = Modifier.size(30.dp))
                        } else if (gorunen.isEmpty()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when {
                                        favoriler -> "Henüz favori drama yok."
                                        aramada -> "Bu aramada drama bulunamadı."
                                        else -> durum.hata ?: "Burada gösterilecek drama yok."
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                )
                                if (!favoriler && !aramada && durum.diziler.isEmpty()) {
                                    Text(
                                        text = "Tekrar dene",
                                        modifier = Modifier
                                            .padding(top = 14.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(dramaGecisi)
                                            .clickable { DarkTvDrama.baslat() }
                                            .padding(horizontal = 22.dp, vertical = 12.dp),
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (kaynaklarAcik) KaynakPenceresi(durum.kaynaklar) { kaynaklarAcik = false }
}

@Composable
private fun Baslik(metin: String) {
    Text(metin, color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun YuvarlakDugme(simge: ImageVector, etiket: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(simge, contentDescription = etiket, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun DramaAfisi(dizi: DramaDizi, modifier: Modifier) {
    val baglam = LocalPlatformContext.current
    val istek = remember(dizi.afis, dizi.afisBasliklari, baglam) {
        val kurucu = ImageRequest.Builder(baglam).data(dizi.afis)
        if (dizi.afisBasliklari.isNotEmpty()) {
            val basliklar = NetworkHeaders.Builder()
            dizi.afisBasliklari.forEach { (ad, deger) -> basliklar[ad] = deger }
            kurucu.httpHeaders(basliklar.build())
        }
        kurucu.build()
    }
    AsyncImage(model = istek, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}

@Composable
private fun DramaKarti(dizi: DramaDizi, sayiGoster: Boolean, izleme: DramaIzleme?, onSec: (DramaDizi) -> Unit) {
    if (sayiGoster) LaunchedEffect(dizi.anahtar) { DarkTvDrama.bolumSayisiniBul(dizi) }
    val sayi = dizi.bolumSayisi ?: izleme?.toplamBolum?.takeIf { it > 0 } ?: DarkTvDrama.bolumSayilari[dizi.anahtar]
    val sekil = RoundedCornerShape(16.dp)
    Column(modifier = Modifier.fillMaxWidth().clickable { onSec(dizi) }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(sekil)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color(0xFF2A2A2E), sekil),
        ) {
            DramaAfisi(dizi, Modifier.fillMaxSize())
            Text(
                text = if (dizi.dublaj) "Türkçe Dublaj" else "Altyazılı",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                    .then(if (dizi.dublaj) Modifier.background(dramaGecisi) else Modifier.background(koyuEtiket))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            if (sayiGoster) {
                Text(
                    text = if (izleme != null) "${izleme.bolum} / ${sayi ?: "?"}" else sayi?.let { "$it Bölüm" } ?: "Kısa Drama",
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(koyuEtiket)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(
            text = dizi.ad,
            modifier = Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KaynakPenceresi(kaynaklar: List<DramaKaynak>, onKapat: () -> Unit) {
    val motor = DarkTvDrama.motor ?: return
    val girisAc = motor.girisAcici()
    NuvioModalBottomSheet(
        onDismissRequest = onKapat,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = nuvioSafeBottomPadding(24.dp))) {
            item {
                Column {
                    Baslik("Drama kaynakları (${kaynaklar.size})")
                    Text(
                        text = "Bazı bölümler üyelik ister. Kendi hesabın varsa buradan girebilirsin.",
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
            }
            items(kaynaklar, key = { it.id }) { kaynak ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(kaynak.ad, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    if (kaynak.girisVar) {
                        Text(
                            text = "Ayarlar / Giriş",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x22FFFFFF))
                                .clickable { girisAc(kaynak.id) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
