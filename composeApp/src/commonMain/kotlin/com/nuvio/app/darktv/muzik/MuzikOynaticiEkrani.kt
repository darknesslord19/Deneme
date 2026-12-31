package com.nuvio.app.darktv.muzik

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.ArtworkBackdrop
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.core.ui.rememberArtworkBackdrop
import com.nuvio.app.features.watchprogress.WatchProgressClock
import kotlin.math.roundToInt

private val vurgu = Color(0xFFF7A83A)
private val soluk = Color(0xFFC4C4CC)

private enum class AltPencere { SIRA, EKO, UYKU }

private sealed interface SozDurumu {
    data object Araniyor : SozDurumu
    data object Yok : SozDurumu
    data class Var(val sozler: Sozler) : SozDurumu
}

@Composable
internal fun MuzikOynaticiEkrani(motor: MuzikMotoru, sozlerAcik: Boolean, onKapat: () -> Unit) {
    val durum by motor.durum.collectAsState()
    val kayit by DarkTvMuzik.kayit.collectAsState()
    val parca = durum.parca
    var sozGoster by remember { mutableStateOf(false) }
    var pencere by remember { mutableStateOf<AltPencere?>(null) }
    PlatformBackHandler(enabled = true) { if (sozGoster) sozGoster = false else onKapat() }
    LaunchedEffect(parca == null) { if (parca == null) onKapat() }
    if (parca == null) return
    val favori = kayit.favoriler.any { it.id == parca.id }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0D))
            // Dokunuşlar alttaki listeye geçmesin
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        ArtworkBackdrop(rememberArtworkBackdrop(parca.kapak))
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = nuvioSafeBottomPadding(14.dp)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                YuvarlakTus(Icons.Rounded.KeyboardArrowDown, "Küçült", onClick = onKapat)
                Text(
                    text = if (parca.canli) "Canlı radyo" else "Telefonundan çalıyor",
                    modifier = Modifier.weight(1f),
                    color = soluk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                YuvarlakTus(
                    simge = if (favori) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    etiket = if (favori) "Favorilerden çıkar" else "Favorilere ekle",
                    renk = if (favori) Color(0xFFF0508F) else Color.White,
                ) { DarkTvMuzik.favoriDegistir(parca) }
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (sozGoster && sozlerAcik) {
                    SozAlani(parca, durum)
                } else {
                    ParcaKapagi(parca, Modifier.size(minOf(maxWidth, maxHeight, 380.dp)), 26.dp, 92.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(parca.ad, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = durum.hata ?: durum.yayin ?: parca.alt.ifEmpty { "Bilinmeyen sanatçı" },
                        color = if (durum.hata != null) Color(0xFFFF8D98) else soluk,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (parca.canli) CanliYazisi(Modifier.padding(start = 12.dp))
            }
            if (!parca.canli) KonumCubugu(durum, motor::konum) else Box(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                YuvarlakTus(
                    Icons.Filled.Shuffle,
                    if (durum.karisik) "Karışık çalma açık" else "Karışık çalma kapalı",
                    zemin = Color.Transparent,
                    renk = if (durum.karisik) vurgu else Color.White,
                    onClick = motor::karisik,
                )
                YuvarlakTus(Icons.Rounded.SkipPrevious, "Önceki", 56.dp, onClick = motor::geri)
                CalTusu(durum, 74.dp, Color.White, Color(0xFF111111))
                YuvarlakTus(Icons.Rounded.SkipNext, "Sonraki", 56.dp, onClick = motor::ileri)
                YuvarlakTus(
                    if (durum.tekrar == MuzikTekrari.TEK) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    when (durum.tekrar) {
                        MuzikTekrari.KAPALI -> "Tekrar kapalı"
                        MuzikTekrari.LISTE -> "Liste tekrarlanıyor"
                        MuzikTekrari.TEK -> "Tek şarkı tekrarlanıyor"
                    },
                    zemin = Color.Transparent,
                    renk = if (durum.tekrar != MuzikTekrari.KAPALI) vurgu else Color.White,
                    onClick = motor::tekrar,
                )
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sozlerAcik) AltTus(Icons.Rounded.Lyrics, "Sözler", sozGoster, Modifier.weight(1f)) { sozGoster = !sozGoster }
                AltTus(Icons.AutoMirrored.Rounded.QueueMusic, "Sıra", false, Modifier.weight(1f)) { pencere = AltPencere.SIRA }
                AltTus(Icons.Rounded.GraphicEq, "Ekolayzer", durum.eko.any { it != 0 }, Modifier.weight(1f)) { pencere = AltPencere.EKO }
                val kalan = ((durum.uykuBitis - WatchProgressClock.nowEpochMs()) / 60_000 + 1).coerceAtLeast(1)
                AltTus(Icons.Rounded.Bedtime, if (durum.uykuBitis > 0) "$kalan dk" else "Uyku", durum.uykuBitis > 0, Modifier.weight(1f)) {
                    pencere = AltPencere.UYKU
                }
            }
        }
    }
    pencere?.let { acik -> Pencere(acik, durum, motor) { pencere = null } }
}

@Composable
private fun AltTus(simge: ImageVector, ad: String, secili: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val renk = if (secili) vurgu else Color.White
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color(0x1AFFFFFF)).clickable(onClick = onClick).padding(vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(simge, contentDescription = null, tint = renk, modifier = Modifier.size(22.dp))
        Text(ad, color = renk, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
    }
}

@Composable
private fun KonumCubugu(durum: MuzikDurumu, onKonum: (Long) -> Unit) {
    // Parmak çubuktayken çalan konum çubuğu geri çekmesin
    var suruklenen by remember(durum.parca?.id) { mutableStateOf<Float?>(null) }
    val sure = durum.sureMs.coerceAtLeast(1).toFloat()
    val konum = (suruklenen ?: durum.konumMs.toFloat()).coerceIn(0f, sure)
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Slider(
            value = konum,
            onValueChange = { suruklenen = it },
            onValueChangeFinished = {
                suruklenen?.let { onKonum(it.toLong()) }
                suruklenen = null
            },
            valueRange = 0f..sure,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = vurgu, inactiveTrackColor = Color(0x33FFFFFF)),
        )
        Row {
            Text(sureYazisi(konum.toLong()), modifier = Modifier.weight(1f), color = soluk, fontSize = 12.sp)
            Text(sureYazisi(durum.sureMs), color = soluk, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SozAlani(parca: Parca, durum: MuzikDurumu) {
    val aranan = if (parca.canli) durum.yayin else null
    var sonuc by remember(parca.id, aranan) { mutableStateOf<SozDurumu>(SozDurumu.Araniyor) }
    LaunchedEffect(parca.id, aranan) {
        sonuc = DarkTvMuzik.sozler(parca, aranan)?.let { SozDurumu.Var(it) } ?: SozDurumu.Yok
    }
    when (val s = sonuc) {
        SozDurumu.Araniyor -> NuvioLoadingIndicator(modifier = Modifier.size(30.dp))
        SozDurumu.Yok -> Text(
            text = if (parca.canli && aranan == null) "Bu radyo çalan şarkının adını göndermiyor." else "Bu şarkının sözleri bulunamadı.",
            color = soluk,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        is SozDurumu.Var -> {
            val liste = rememberLazyListState()
            val simdiki = if (s.sozler.zamanli) s.sozler.satirlar.indexOfLast { it.zamanMs <= durum.konumMs + 250 } else -1
            LaunchedEffect(simdiki) { if (simdiki >= 0) liste.animateScrollToItem((simdiki - 3).coerceAtLeast(0)) }
            LazyColumn(state = liste, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 20.dp)) {
                itemsIndexed(s.sozler.satirlar) { i, satir ->
                    Text(
                        text = satir.metin.ifEmpty { "♪" },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        color = if (!s.sozler.zamanli || i == simdiki) Color.White else Color(0x80FFFFFF),
                        fontSize = if (s.sozler.zamanli) 22.sp else 18.sp,
                        lineHeight = 28.sp,
                        fontWeight = if (s.sozler.zamanli) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private val hazirEko = listOf(
    "Düz" to listOf(0, 0, 0, 0, 0),
    "Bas" to listOf(7, 5, 0, 0, 1),
    "Pop" to listOf(-1, 2, 4, 2, -1),
    "Rock" to listOf(5, 2, -1, 3, 5),
    "Vokal" to listOf(-3, 0, 4, 4, 1),
)
private val bantAdlari = listOf("Bas", "Alt orta", "Orta", "Üst orta", "Tiz")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Pencere(acik: AltPencere, durum: MuzikDurumu, motor: MuzikMotoru, onKapat: () -> Unit) {
    NuvioModalBottomSheet(onDismissRequest = onKapat, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val metin = MaterialTheme.colorScheme.onSurface
        Text(
            text = when (acik) {
                AltPencere.SIRA -> "Sıradakiler"
                AltPencere.EKO -> "Ekolayzer"
                AltPencere.UYKU -> "Uyku zamanlayıcısı"
            },
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            color = metin,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        when (acik) {
            AltPencere.SIRA -> LazyColumn(
                state = rememberLazyListState(initialFirstVisibleItemIndex = (durum.su - 1).coerceAtLeast(0)),
                contentPadding = PaddingValues(bottom = nuvioSafeBottomPadding(20.dp)),
            ) {
                itemsIndexed(durum.sira, key = { _, p -> p.id }) { i, parca ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { motor.siradanCal(i) }.padding(start = 18.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ParcaKapagi(parca, Modifier.size(44.dp), 11.dp, 15.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(parca.ad, color = if (i == durum.su) vurgu else metin, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(parca.alt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (i != durum.su) {
                            YuvarlakTus(Icons.Rounded.Close, "Sıradan çıkar", zemin = Color.Transparent, renk = MaterialTheme.colorScheme.onSurfaceVariant) {
                                motor.siradanCikar(i)
                            }
                        }
                    }
                }
            }

            AltPencere.EKO -> Column(modifier = Modifier.padding(bottom = nuvioSafeBottomPadding(20.dp))) {
                if (!durum.ekoVar) {
                    Text("Bu telefon ekolayzeri desteklemiyor.", modifier = Modifier.padding(18.dp), color = metin, fontSize = 15.sp)
                } else {
                    Cipler(hazirEko.map { it.first }, hazirEko.firstOrNull { it.second == durum.eko }?.first.orEmpty(), kucuk = true) { ad ->
                        motor.eko(hazirEko.first { it.first == ad }.second)
                    }
                    bantAdlari.forEachIndexed { i, ad ->
                        val deger = durum.eko.getOrElse(i) { 0 }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(ad, modifier = Modifier.width(74.dp), color = metin, fontSize = 14.sp)
                            Slider(
                                value = deger.toFloat(),
                                onValueChange = { yeni ->
                                    val db = yeni.roundToInt()
                                    if (db != deger) motor.eko(List(5) { k -> if (k == i) db else durum.eko.getOrElse(k) { 0 } })
                                },
                                modifier = Modifier.weight(1f),
                                valueRange = -10f..10f,
                                colors = SliderDefaults.colors(thumbColor = vurgu, activeTrackColor = vurgu, inactiveTrackColor = Color(0x33FFFFFF)),
                            )
                            Text(
                                text = if (deger > 0) "+$deger" else "$deger",
                                modifier = Modifier.width(38.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }

            AltPencere.UYKU -> Column(modifier = Modifier.padding(bottom = nuvioSafeBottomPadding(20.dp))) {
                listOf(15, 30, 45, 60, 90).forEach { dakika ->
                    UykuSatiri("$dakika dakika sonra dur") {
                        motor.uyku(dakika)
                        onKapat()
                    }
                }
                if (durum.uykuBitis > 0) {
                    UykuSatiri("Zamanlayıcıyı kapat", Color(0xFFFF8D98)) {
                        motor.uyku(0)
                        onKapat()
                    }
                }
            }
        }
    }
}

@Composable
private fun UykuSatiri(metin: String, renk: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Text(
        text = metin,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 15.dp),
        color = renk,
        fontSize = 16.sp,
    )
}
