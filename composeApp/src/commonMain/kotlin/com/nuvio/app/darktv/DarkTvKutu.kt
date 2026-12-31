package com.nuvio.app.darktv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSupported
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.posterCardClickable

private val zeminRengi = Color(0xFF0D0D0D)
private val griFiltre = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Panelden gelen platform ya da kategori kutusu. */
@Composable
internal fun DarkTvKutu(
    ad: String,
    platform: DarkTvPlatform?,
    kapak: DarkTvKapak?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val sekil = RoundedCornerShape(18.dp)
    Box(modifier = modifier.aspectRatio(if (platform != null) 1.66f else 1.77f).clip(sekil)) {
        when {
            platform != null -> PlatformYuzu(ad, platform, sekil)
            kapak != null -> KategoriYuzu(ad, kapak)
        }
        if (onClick != null) Box(Modifier.fillMaxSize().posterCardClickable(onClick = onClick, onLongClick = null))
    }
}

@Composable
private fun PlatformYuzu(ad: String, platform: DarkTvPlatform, sekil: RoundedCornerShape) {
    val renk = Color(platform.renk)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val zemin = Brush.radialGradient(
                    listOf(lerp(zeminRengi, renk, 0.48f), lerp(zeminRengi, renk, 0.17f)),
                    center = Offset(size.width * 0.8f, size.height * 0.1f),
                    radius = size.width,
                )
                onDrawBehind { drawRect(zemin) }
            }
            .border(1.dp, lerp(Color(0xFF2A2A2C), renk, 0.45f), sekil),
    ) {
        if (platform.logo != null) {
            AsyncImage(
                model = platform.logo,
                contentDescription = ad,
                modifier = Modifier.align(BiasAlignment(0f, -0.28f)).fillMaxWidth(0.56f).fillMaxHeight(0.38f),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(
                text = platform.yazi ?: ad.uppercase(),
                modifier = Modifier.align(BiasAlignment(0f, -0.28f)).padding(horizontal = 12.dp),
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
        Text(
            text = ad,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 15.dp, bottom = 11.dp, end = 34.dp),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "↗",
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 10.dp),
            color = Color(0xFFCFCFD4),
            fontSize = 15.sp,
        )
    }
}

/** TV uygulamasındaki kategori kapağı: tek renge boyanmış film görseli, simge ve ad. */
@Composable
private fun KategoriYuzu(ad: String, kapak: DarkTvKapak) {
    val yol = remember(kapak.simge) { PathParser().parsePathString(kapak.simge).toPath() }
    val renk1 = Color(kapak.renk1)
    val renk2 = Color(kapak.renk2)
    // Eski Android'lerde "renk" karışımı yok; orada görsel renkle çarpılır
    val karisim = if (BlendMode.Color.isSupported()) BlendMode.Color else BlendMode.Modulate
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(renk1, renk2))),
        )
        if (kapak.gorsel != null) {
            AsyncImage(
                model = kapak.gorsel,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val renk = Brush.linearGradient(listOf(renk1, renk2), end = Offset(size.width, size.height))
                        onDrawWithContent {
                            drawContent()
                            drawRect(renk, blendMode = karisim)
                        }
                    },
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.33f),
                colorFilter = griFiltre,
            )
            Box(
                modifier = Modifier.fillMaxSize().drawWithCache {
                    val golge = Brush.linearGradient(
                        listOf(Color(0xD9000000), Color.Transparent),
                        start = Offset(0f, size.height),
                        end = Offset(size.width * 0.3f, size.height * 0.2f),
                    )
                    onDrawBehind { drawRect(golge) }
                },
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(13.dp)
                .size(38.dp)
                .background(Color(0x66000000), CircleShape)
                .border(1.dp, Color(0x55FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(20.dp)) {
                scale(size.width / 24f, pivot = Offset.Zero) {
                    drawPath(yol, Color.White, style = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 15.dp, vertical = 11.dp)) {
            Text("KATEGORİ", color = Color(0xCCFFFFFF), fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 2.sp)
            Text(
                text = ad.replace('i', 'İ').replace('ı', 'I').uppercase(),
                color = Color.White,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
