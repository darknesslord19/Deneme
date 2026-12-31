package com.nuvio.app.darktv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val kartKoyu = Color(0xFF1C1D24)
private val polaroidKagit = Color(0xFFF3EEE3)
private val yilDeseni = Regex("(?:19|20)\\d{2}")

internal fun yilBul(metin: String?): String? = metin?.let { yilDeseni.find(it)?.value }

internal fun renkCoz(hex: String, yedek: Color): Color =
    hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000L or it) } ?: yedek

@Composable
internal fun darkTvEtiket(): DarkTvEtiket {
    val gorunum by DarkTvPanel.gorunum.collectAsStateWithLifecycle()
    return gorunum.etiket
}

/** Panelde seçilen afiş düzeninin çerçevesi. */
internal fun Modifier.darkTvCerceve(duzen: String, ad: String): Modifier = when (duzen) {
    "polaroid" -> rotate(if (ad.hashCode() % 2 == 0) 1.4f else -1.6f)
        .background(polaroidKagit)
        .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 11.dp)
    "cam" -> clip(RoundedCornerShape(22.dp))
        .background(Brush.linearGradient(listOf(Color(0x24FFFFFF), Color(0x0DFFFFFF))))
        .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(22.dp))
        .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 11.dp)
    else -> this
}

internal fun darkTvAfisKosesi(duzen: String, kose: Dp): Shape =
    if (duzen == "polaroid") RectangleShape else RoundedCornerShape(kose)

/** Afişin üzerindeki, rengi ve yeri panelden seçilen yazı. */
@Composable
internal fun BoxScope.DarkTvAfisEtiketi(etiket: DarkTvEtiket, yil: String?) {
    if (!etiket.gorunur(yil)) return
    val renk1 = remember(etiket.renk1) { renkCoz(etiket.renk1, Color(0xFFF59A23)) }
    val renk2 = remember(etiket.renk2) { renkCoz(etiket.renk2, Color(0xFFB0308F)) }
    val yaziRengi = remember(etiket.yaziRengi) { renkCoz(etiket.yaziRengi, Color.White) }
    val saydam = if (etiket.yer == "altcam") 0.78f else 1f
    val zemin = Brush.horizontalGradient(listOf(renk1.copy(alpha = saydam), renk2.copy(alpha = saydam)))
    val hap = RoundedCornerShape(50)
    val sagaYuvarlak = RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp)
    val yer = when (etiket.yer) {
        "sagserit" -> Modifier.align(Alignment.TopEnd).padding(top = 14.dp)
            .background(zemin, RoundedCornerShape(topStart = 9.dp, bottomStart = 9.dp))
        "solhap" -> Modifier.align(Alignment.TopStart).padding(10.dp).background(zemin, hap)
        "saghap" -> Modifier.align(Alignment.TopEnd).padding(10.dp).background(zemin, hap)
        "solalt" -> Modifier.align(Alignment.BottomStart).padding(bottom = 14.dp).background(zemin, sagaYuvarlak)
        "altserit" -> Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(zemin)
        "altcam" -> Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth()
            .background(zemin, RoundedCornerShape(12.dp))
        "capraz" -> Modifier.align(Alignment.TopStart).offset(x = (-40).dp, y = 24.dp).rotate(-45f).width(150.dp)
            .background(zemin)
        else -> Modifier.align(Alignment.TopStart).padding(top = 14.dp).background(zemin, sagaYuvarlak)
    }
    Box(modifier = yer.padding(horizontal = 11.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
        Text(
            text = etiket.yazi,
            color = yaziRengi,
            fontSize = if (etiket.yer == "capraz") 10.sp else 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Afişin altındaki ad ile yıl ve puan hapları. */
@Composable
internal fun DarkTvAfisBilgisi(ad: String, detay: String?, puan: String?, duzen: String) {
    val polaroid = duzen == "polaroid"
    val yaziRengi = if (polaroid) Color(0xFF1D1C1A) else MaterialTheme.colorScheme.onBackground
    Text(
        text = ad,
        modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        color = yaziRengi,
        textAlign = if (polaroid) TextAlign.Center else TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    val gecerliPuan = puan?.toDoubleOrNull()?.takeIf { it > 0 }?.let { ((it * 10).toInt() / 10.0).toString() }
    val kisaDetay = yilBul(detay) ?: detay?.takeIf { it.isNotBlank() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (polaroid) Alignment.CenterHorizontally else Alignment.Start),
    ) {
        if (kisaDetay != null) {
            Hap(polaroid, Modifier.weight(1f, fill = false)) {
                Text(kisaDetay, color = yaziRengi, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (gecerliPuan != null) {
            Hap(polaroid) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = if (polaroid) Color(0xFFA35B00) else Color(0xFFFFB547))) { append("★ ") }
                        append(gecerliPuan)
                    },
                    color = yaziRengi,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
        // Yıl ve puan yoksa da kartların boyu aynı kalsın
        if (kisaDetay == null && gecerliPuan == null) Text("", fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp))
    }
}

@Composable
private fun Hap(polaroid: Boolean, modifier: Modifier = Modifier, icerik: @Composable () -> Unit) {
    val sekil = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .background(if (polaroid) Color(0xFFDDD5C5) else kartKoyu, sekil)
            .border(1.dp, if (polaroid) Color.Transparent else Color(0xFF2D2F39), sekil)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) { icerik() }
}
