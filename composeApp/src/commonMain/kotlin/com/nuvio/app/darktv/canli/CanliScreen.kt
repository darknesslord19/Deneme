package com.nuvio.app.darktv.canli

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioBackButton
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.darktv.DarkTvPanel
import com.nuvio.app.darktv.muzik.Cipler

private const val TUMU = "Tümü"

private fun grupRengi(grup: String): Color = when (grupAdi(grup)) {
    "Ulusal" -> Color(0xFF1C2C48)
    "Haber" -> Color(0xFF163438)
    "Çocuk" -> Color(0xFF4A2B12)
    "Belgesel" -> Color(0xFF1F3D1F)
    "Müzik" -> Color(0xFF3B1D46)
    "Spor" -> Color(0xFF451A1A)
    "Dini" -> Color(0xFF2E3A1A)
    else -> Color(0xFF262A33)
}

@Composable
internal fun CanliScreen(onBack: () -> Unit, onOynat: (Kanal) -> Unit) {
    val gorunum by DarkTvPanel.gorunum.collectAsState()
    val ayar = gorunum.canli
    val tum by DarkTvCanli.kanallar.collectAsState()
    val yukleniyor by DarkTvCanli.yukleniyor.collectAsState()
    var secili by rememberSaveable { mutableStateOf(TUMU) }
    var sorgu by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(ayar.adres) { DarkTvCanli.yukle(ayar.adres.trim()) }

    val acik = remember(tum, ayar) {
        val gizliGrup = ayar.gizliKategoriler.toSet()
        val gizliKanal = ayar.gizliKanallar.toSet()
        tum.filter { it.grup !in gizliGrup && it.anahtar !in gizliKanal }
    }
    val gruplar = remember(acik) { acik.map { grupAdi(it.grup) }.distinct() }
    val grup = if (secili in gruplar) secili else TUMU
    val aranan = kanalAnahtari(sorgu)
    val liste = remember(acik, grup, aranan) {
        acik.filter { (grup == TUMU || grupAdi(it.grup) == grup) && (aranan.isEmpty() || aranan in it.anahtar) }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars).padding(top = 10.dp),
    ) {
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
            Column {
                Text("Canlı TV", color = MaterialTheme.colorScheme.onBackground, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("${liste.size} kanal", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        BasicTextField(
            value = sorgu,
            onValueChange = { sorgu = it },
            singleLine = true,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp),
            decorationBox = { alan ->
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (sorgu.isEmpty()) Text("Kanal ara", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    alan()
                }
            },
        )
        Cipler(listOf(TUMU) + gruplar, grup) { secili = it }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, nuvioSafeBottomPadding(24.dp)),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (liste.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        if (yukleniyor) {
                            NuvioLoadingIndicator()
                        } else {
                            Text(
                                if (tum.isEmpty()) "Kanal listesi alınamadı." else "Burada gösterilecek kanal yok.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            items(liste, key = { it.anahtar }) { kanal -> KanalKarti(kanal) { onOynat(kanal) } }
        }
    }
}

@Composable
private fun KanalKarti(kanal: Kanal, onClick: () -> Unit) {
    val sekil = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier.fillMaxWidth().height(126.dp).clip(sekil)
            .background(Brush.verticalGradient(listOf(grupRengi(kanal.grup), Color(0xFF080808))))
            .border(1.dp, Color.White.copy(alpha = 0.1f), sekil)
            .clickable(onClick = onClick).padding(12.dp),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(
                kanal.ad.take(2).uppercase(),
                color = Color.White.copy(alpha = if (kanal.logo.isEmpty()) 0.8f else 0.12f),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            if (kanal.logo.isNotEmpty()) {
                AsyncImage(
                    model = kanal.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(kanal.ad, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Canlı yayın", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
    }
}
