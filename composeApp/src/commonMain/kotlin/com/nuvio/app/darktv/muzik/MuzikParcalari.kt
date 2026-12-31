package com.nuvio.app.darktv.muzik

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.darktv.DarkTvPanel
import com.nuvio.app.darktv.drama.dramaGecisi

internal val MiniMuzikYuksekligi = 72.dp
internal val canliRengi = Color(0xFFE0263C)
private val kapakRenkleri = listOf(
    0xFFFF8A3C to 0xFF7A1FA2, 0xFF28C7B7 to 0xFF14306E, 0xFFF24D6B to 0xFF2A1050, 0xFFF3C14B to 0xFFA33317,
    0xFF5B8CFF to 0xFF101C4D, 0xFFC06BFF to 0xFF2B0F5C, 0xFF4AD07A to 0xFF0C3B3A, 0xFFFF6FAE to 0xFF5A1140,
)

/** Kapak görseli; görsel yoksa ya da açılmazsa ada göre renkli bir kapak çizilir. */
@Composable
internal fun ParcaKapagi(parca: Parca, modifier: Modifier, kose: Dp, harfBoyu: TextUnit) {
    var geldi by remember(parca.id) { mutableStateOf(false) }
    val (renk1, renk2) = kapakRenkleri[(parca.id.hashCode() and 0x7fffffff) % kapakRenkleri.size]
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(kose))
            .background(Brush.linearGradient(listOf(Color(renk1), Color(renk2)))),
        contentAlignment = Alignment.Center,
    ) {
        if (!geldi) {
            Text(
                text = parca.ad.split(' ').filter { it.firstOrNull()?.isLetterOrDigit() == true }.take(2)
                    .joinToString("") { it.take(1).uppercase() },
                color = Color.White,
                fontSize = harfBoyu,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
        if (parca.kapak != null) {
            // Radyo logoları küçük ve saydam olabildiği için kırpılmadan ortaya konur
            AsyncImage(
                model = parca.kapak,
                contentDescription = null,
                modifier = if (parca.canli) Modifier.fillMaxSize(0.72f) else Modifier.fillMaxSize(),
                contentScale = if (parca.canli) ContentScale.Fit else ContentScale.Crop,
                onSuccess = { geldi = true },
            )
        }
    }
}

@Composable
internal fun CanliYazisi(modifier: Modifier = Modifier) {
    Text(
        text = "Canlı",
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(canliRengi).padding(horizontal = 7.dp, vertical = 2.dp),
        color = Color.White,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
internal fun YuvarlakTus(
    simge: ImageVector,
    etiket: String,
    boy: Dp = 44.dp,
    zemin: Color = Color(0x1FFFFFFF),
    renk: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(boy).clip(CircleShape).background(zemin).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(simge, contentDescription = etiket, tint = renk, modifier = Modifier.size(boy * 0.52f))
    }
}

@Composable
internal fun CalTusu(durum: MuzikDurumu, boy: Dp, zemin: Color, renk: Color) {
    Box(contentAlignment = Alignment.Center) {
        YuvarlakTus(
            simge = if (durum.caliyor) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            etiket = if (durum.caliyor) "Duraklat" else "Çal",
            boy = boy,
            zemin = zemin,
            renk = renk,
        ) { DarkTvMuzik.motor?.durDevam() }
        if (durum.bekliyor) CircularProgressIndicator(modifier = Modifier.size(boy), color = Color(0xFFF59A23), strokeWidth = 2.5.dp)
    }
}

/** Ana ekranda küçük oynatıcı gösterilsin mi. */
@Composable
internal fun miniMuzikGorunur(): Boolean {
    val motor = DarkTvMuzik.motor ?: return false
    val durum by motor.durum.collectAsState()
    val gorunum by DarkTvPanel.gorunum.collectAsState()
    return gorunum.muzik.acik && durum.parca != null
}

@Composable
internal fun MiniMuzik(modifier: Modifier = Modifier, onAc: () -> Unit) {
    val motor = DarkTvMuzik.motor ?: return
    val durum by motor.durum.collectAsState()
    val parca = durum.parca ?: return
    Box(
        modifier = modifier
            .padding(horizontal = 14.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xF5222228))
            .clickable(onClick = onAc),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 9.dp, end = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ParcaKapagi(parca, Modifier.size(44.dp), 11.dp, 15.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(parca.ad, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = durum.hata ?: durum.yayin ?: parca.alt.ifEmpty { if (parca.canli) "Canlı yayın" else "Telefonundan" },
                    color = Color(0xFFB4B4BC),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CalTusu(durum, 42.dp, Color(0x1FFFFFFF), Color.White)
            YuvarlakTus(Icons.Rounded.Close, "Müziği kapat", 38.dp, Color.Transparent, Color(0xFFB4B4BC)) { motor.kapat() }
        }
        val oran = if (parca.canli || durum.sureMs <= 0) 1f else (durum.konumMs.toFloat() / durum.sureMs).coerceIn(0f, 1f)
        Box(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(oran).height(2.5.dp).background(dramaGecisi),
        )
    }
}

internal fun sureYazisi(ms: Long): String {
    val saniye = ms / 1_000
    val saat = saniye / 3_600
    val dakika = (saniye % 3_600) / 60
    val kalan = (saniye % 60).toString().padStart(2, '0')
    return if (saat > 0) "$saat:${dakika.toString().padStart(2, '0')}:$kalan" else "$dakika:$kalan"
}
