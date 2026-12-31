package com.nuvio.app.darktv.muzik

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.darktv.DarkTvPanel
import com.nuvio.app.darktv.drama.dramaGecisi

private enum class MuzikSekmesi(val ad: String) { KESFET("Keşfet"), RADYO("Radyo"), TELEFON("Telefonum"), FAVORI("Favoriler") }

private const val TUM_TURLER = "Tümü"

@Composable
internal fun MuzikScreen(onBack: () -> Unit) {
    val motor = DarkTvMuzik.motor
    val gorunum by DarkTvPanel.gorunum.collectAsState()
    val ayar = gorunum.muzik
    val tumRadyolar by DarkTvMuzik.radyolar.collectAsState()
    val yukleniyor by DarkTvMuzik.radyoYukleniyor.collectAsState()
    val telefon by DarkTvMuzik.telefon.collectAsState()
    val kayit by DarkTvMuzik.kayit.collectAsState()
    val oynaticiAcik by DarkTvMuzik.oynaticiAcik.collectAsState()
    var secilen by rememberSaveable { mutableStateOf(MuzikSekmesi.KESFET) }
    var tur by rememberSaveable { mutableStateOf(TUM_TURLER) }
    var sorgu by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(ayar.radyo, ayar.telefon) {
        DarkTvMuzik.kaydiOku()
        if (ayar.radyo) DarkTvMuzik.radyolariYukle()
        if (ayar.telefon) DarkTvMuzik.telefonuOku()
    }

    val sekmeler = MuzikSekmesi.entries.filter {
        (it != MuzikSekmesi.RADYO || ayar.radyo) && (it != MuzikSekmesi.TELEFON || ayar.telefon)
    }
    val sekme = if (secilen in sekmeler) secilen else MuzikSekmesi.KESFET
    val aranan = radyoAnahtari(sorgu)
    val radyolar = remember(tumRadyolar, ayar) { tumRadyolar.gorunenler(ayar) }
    val sarkilar = remember(telefon, ayar) { telefon.orEmpty().gorunenler(ayar) }
    val favoriler = remember(kayit.favoriler, ayar) { kayit.favoriler.gorunenler(ayar) }
    val son = remember(kayit.son, ayar) { kayit.son.gorunenler(ayar) }
    val ara = { liste: List<Parca> ->
        if (aranan.isEmpty()) liste else liste.filter { aranan in radyoAnahtari(it.ad + it.alt) }
    }
    val cal = { liste: List<Parca>, sira: Int -> motor?.cal(liste, sira) ?: Unit }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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
                Text("Radyo", color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            AramaKutusu(sorgu) { sorgu = it }
            Cipler(sekmeler.map { it.ad }, sekme.ad) { ad -> secilen = MuzikSekmesi.entries.first { it.ad == ad } }
            val altBosluk = nuvioSafeBottomPadding(24.dp) + if (miniMuzikGorunur()) MiniMuzikYuksekligi else 0.dp
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 12.dp, bottom = altBosluk)) {
                when {
                    aranan.isNotEmpty() && sekme == MuzikSekmesi.KESFET -> {
                        val bulunan = ara(radyolar + sarkilar)
                        if (bulunan.isEmpty()) item { Bilgi("\"${sorgu.trim()}\" için sonuç yok.") }
                        satirlar(bulunan, kayit, cal)
                    }

                    sekme == MuzikSekmesi.RADYO -> {
                        item {
                            val turler = listOf(TUM_TURLER) + radyolar.groupingBy { it.tur }.eachCount().entries
                                .sortedByDescending { it.value }.map { it.key }
                            Cipler(turler, tur, kucuk = true) { tur = it }
                        }
                        val liste = ara(if (tur == TUM_TURLER) radyolar else radyolar.filter { it.tur == tur })
                        item { Bolum(if (yukleniyor && radyolar.isEmpty()) "Radyolar yükleniyor" else "${liste.size} canlı radyo") }
                        if (liste.isEmpty()) {
                            item {
                                if (yukleniyor) Bekle() else if (tumRadyolar.isEmpty()) {
                                    Bilgi("Radyo listesi alınamadı.", "Tekrar dene") { DarkTvMuzik.radyolariYukle() }
                                } else {
                                    Bilgi("Burada gösterilecek radyo yok.")
                                }
                            }
                        }
                        satirlar(liste, kayit, cal)
                    }

                    sekme == MuzikSekmesi.TELEFON -> {
                        item(key = "telefon-bas") {
                            val izinIste = motor?.izinIsteyici { verildi -> if (verildi) DarkTvMuzik.telefonuOku() }
                            when {
                                motor == null || !motor.izinVar() && telefon == null -> Bilgi(
                                    "Telefonundaki şarkıları burada dinleyebilirsin. Bunun için müzik dosyalarını okuma izni gerekiyor.",
                                    "İzin ver",
                                ) { izinIste?.invoke() }
                                telefon == null -> Bekle()
                                sarkilar.isEmpty() -> Bilgi("Telefonunda şarkı bulunamadı.")
                                else -> TelefonBasligi(ara(sarkilar), cal)
                            }
                        }
                        satirlar(ara(sarkilar), kayit, cal)
                    }

                    sekme == MuzikSekmesi.FAVORI -> {
                        val liste = ara(favoriler)
                        item { Bolum("Favorilerin") }
                        if (liste.isEmpty()) item { Bilgi("Kalbe bastığın radyo ve şarkılar burada görünür.") }
                        satirlar(liste, kayit, cal)
                    }

                    else -> kesfet(radyolar, sarkilar, son, kayit, yukleniyor, cal) {
                        tur = it
                        secilen = MuzikSekmesi.RADYO
                    }
                }
            }
        }
        if (miniMuzikGorunur()) {
            MiniMuzik(Modifier.align(Alignment.BottomCenter).padding(bottom = nuvioSafeBottomPadding(12.dp))) {
                DarkTvMuzik.oynaticiAcik.value = true
            }
        }
        if (oynaticiAcik && motor != null) {
            MuzikOynaticiEkrani(motor, ayar.sozler) { DarkTvMuzik.oynaticiAcik.value = false }
        }
    }
}

private fun LazyListScope.kesfet(
    radyolar: List<Parca>,
    sarkilar: List<Parca>,
    son: List<Parca>,
    kayit: MuzikKaydi,
    yukleniyor: Boolean,
    cal: (List<Parca>, Int) -> Unit,
    onTur: (String) -> Unit,
) {
    (son.firstOrNull() ?: radyolar.firstOrNull())?.let { one ->
        item {
            val liste = if (son.isNotEmpty()) son else radyolar
            OneCikan(one, if (son.isNotEmpty()) "Kaldığın yerden" else "En çok dinlenen radyo") { cal(liste, 0) }
        }
    }
    if (son.size > 1) raf("Son çalınanlar", son, null, cal)
    if (radyolar.isNotEmpty()) raf("En çok dinlenen radyolar", radyolar.take(20), { onTur(TUM_TURLER) }, cal)
    if (sarkilar.isNotEmpty()) {
        item { Bolum("Telefonundaki şarkılar") }
        satirlar(sarkilar.take(5), kayit, cal, "kesfet-")
    }
    radyolar.groupBy { it.tur }.filter { it.key != "Karışık" && it.value.size > 2 }.entries
        .sortedByDescending { it.value.size }.take(8)
        .forEach { (tur, liste) -> raf(tur, liste.take(20), { onTur(tur) }, cal) }
    if (radyolar.isEmpty() && sarkilar.isEmpty()) {
        item {
            if (yukleniyor) Bekle() else Bilgi("Radyo listesi alınamadı.", "Tekrar dene") { DarkTvMuzik.radyolariYukle() }
        }
    }
}

private fun LazyListScope.raf(baslik: String, liste: List<Parca>, onTumu: (() -> Unit)?, cal: (List<Parca>, Int) -> Unit) {
    item(key = "raf-$baslik") {
        Bolum(baslik, onTumu)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            itemsIndexed(liste, key = { _, p -> p.id }) { sira, parca ->
                Column(modifier = Modifier.width(132.dp).clickable { cal(liste, sira) }) {
                    ParcaKapagi(parca, Modifier.size(132.dp), 18.dp, 38.sp)
                    Text(
                        text = parca.ad,
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(parca.alt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun LazyListScope.satirlar(liste: List<Parca>, kayit: MuzikKaydi, cal: (List<Parca>, Int) -> Unit, onEk: String = "") {
    itemsIndexed(liste, key = { _, p -> onEk + p.id }) { sira, parca ->
        val durum = DarkTvMuzik.motor?.durum?.collectAsState()
        val calan = durum?.value?.parca?.id == parca.id
        val favori = kayit.favoriler.any { it.id == parca.id }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { cal(liste, sira) }.padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ParcaKapagi(parca, Modifier.size(52.dp), 12.dp, 17.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = parca.ad,
                    color = if (calan) Color(0xFFF7A83A) else MaterialTheme.colorScheme.onBackground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(parca.alt, if (parca.sureMs > 0) sureYazisi(parca.sureMs) else "").filter { it.isNotEmpty() }.joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (parca.canli) CanliYazisi()
            YuvarlakTus(
                simge = if (favori) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                etiket = if (favori) "Favorilerden çıkar" else "Favorilere ekle",
                zemin = Color.Transparent,
                renk = if (favori) Color(0xFFF0508F) else MaterialTheme.colorScheme.onSurfaceVariant,
            ) { DarkTvMuzik.favoriDegistir(parca) }
        }
    }
}

@Composable
private fun AramaKutusu(sorgu: String, onDegis: (String) -> Unit) {
    BasicTextField(
        value = sorgu,
        onValueChange = onDegis,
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
                if (sorgu.isEmpty()) Text("Radyo veya şarkı ara", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                alan()
            }
        },
    )
}

@Composable
internal fun Cipler(adlar: List<String>, secili: String, kucuk: Boolean = false, onSec: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        adlar.forEach { ad ->
            val acik = ad == secili
            Box(
                modifier = Modifier
                    .height(if (kucuk) 36.dp else 42.dp)
                    .clip(RoundedCornerShape(50))
                    .then(
                        when {
                            !acik -> Modifier.background(MaterialTheme.colorScheme.surface)
                            kucuk -> Modifier.background(MaterialTheme.colorScheme.onSurface)
                            else -> Modifier.background(dramaGecisi)
                        },
                    )
                    .clickable { onSec(ad) }
                    .padding(horizontal = if (kucuk) 14.dp else 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ad,
                    color = when {
                        !acik -> MaterialTheme.colorScheme.onSurfaceVariant
                        kucuk -> MaterialTheme.colorScheme.surface
                        else -> Color.White
                    },
                    fontSize = if (kucuk) 13.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun Bolum(baslik: String, onTumu: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(baslik, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (onTumu != null) {
            Text(
                text = "Tümü",
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onTumu).padding(horizontal = 10.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun OneCikan(parca: Parca, ust: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp)
            .height(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        ParcaKapagi(parca, Modifier.fillMaxSize(), 24.dp, 64.sp)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0xE6000000)))))
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 88.dp, bottom = 18.dp)) {
            Text(ust, color = Color(0xFFE2E2E6), fontSize = 13.sp)
            Text(parca.ad, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(parca.alt, color = Color(0xFFD0D0D6), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(54.dp).clip(RoundedCornerShape(50)).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Çal", tint = Color(0xFF111111), modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun TelefonBasligi(liste: List<Parca>, cal: (List<Parca>, Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${liste.size} şarkı", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (liste.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(dramaGecisi)
                    .clickable {
                        val motor = DarkTvMuzik.motor
                        if (motor?.durum?.value?.karisik == false) motor.karisik()
                        cal(liste, liste.indices.random())
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text("Karışık çal", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Bekle() {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
        NuvioLoadingIndicator(modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun Bilgi(metin: String, dugme: String? = null, onClick: () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(metin, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
        if (dugme != null) {
            Text(
                text = dugme,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(dramaGecisi)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
