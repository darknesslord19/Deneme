package com.nuvio.app.darktv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState

// Kendi rakamlarımız: yazı tipinden bağımsız, iç çizgisiz (60x100 kutuda tek çizgi)
private val RAKAMLAR = listOf(
    "M30 10C14 10 10 28 10 50S14 90 30 90S50 72 50 50S46 10 30 10Z",
    "M16 28L36 10V90",
    "M11 30C11 4 50 4 50 30C50 46 34 58 11 90H51",
    "M12 20C20 4 50 6 48 28C47 42 36 48 24 48C38 48 50 56 50 68C50 94 18 96 10 80",
    "M40 90V10L9 66H53",
    "M47 10H16L13 46C24 36 50 40 50 64C50 94 18 96 10 80",
    "M46 14C24 4 10 28 10 60C10 100 50 98 50 66C50 40 20 38 11 56",
    "M9 10H50L24 90",
    "M30 10C8 10 8 46 30 48C54 50 56 90 30 90S6 50 30 48C52 46 52 10 30 10Z",
    "M49 44C40 62 10 60 10 34C10 2 50 0 50 40C50 72 36 96 14 86",
)

/** Top 10 rafında afişe sıra numarası ekler. Stil panelden seçilir: dev, kose, altin. */
@Composable
internal fun DarkTvNumarali(no: Int, yatay: Boolean, afis: @Composable () -> Unit) {
    val gorunum = DarkTvPanel.gorunum.value
    val stil = gorunum.ana.top10
    val kart = rememberPosterCardStyleUiState()
    // Numara yalnızca afişin üstünde durur, altındaki film adına taşmaz
    val en: Dp = if (yatay) (kart.widthDp * 1.6f).dp else kart.widthDp.dp
    val boy: Dp = if (yatay) en * 9f / 16f else en * 1.5f
    val bosluk = if (stil == "dev") 16.dp else 0.dp
    Box {
        Box(Modifier.padding(start = bosluk)) { afis() }
        Box(Modifier.width(en + bosluk).height(boy)) {
            when (stil) {
                "kose" -> Kose(no)
                "altin" -> Altin(no)
                else -> DevRakam(no, boy * 0.42f)
            }
        }
    }
}

@Composable
private fun BoxScope.DevRakam(no: Int, yukseklik: Dp) {
    val yazi = no.toString()
    val yollar = remember(yazi) { yazi.map { PathParser().parsePathString(RAKAMLAR[it - '0']).toPath() } }
    val en = (if (yazi.length > 1) 130f else 82f)
    val boyut = Modifier.align(Alignment.BottomStart).size(yukseklik * (en / 116f), yukseklik)
    fun DrawScope.ciz(kalinlik: Float, karisim: BlendMode) {
        val olcek = size.height / 116f
        withTransform({
            scale(olcek, olcek, androidx.compose.ui.geometry.Offset.Zero)
            translate(4f, 8f)
        }) {
            yollar.forEachIndexed { i, yol ->
                withTransform({
                    translate(left = 7f + i * 54f, top = 0f)
                    if (yollar.size > 1 && i == 0) {
                        translate(left = 8f, top = 0f)
                        scale(0.8f, 1f, androidx.compose.ui.geometry.Offset.Zero)
                    }
                }) {
                    drawPath(
                        path = yol,
                        color = Color.White,
                        style = Stroke(width = kalinlik, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        blendMode = karisim,
                    )
                }
            }
        }
    }
    // Cam görünümü: çok soluk dolgu ve ince beyaz kenar
    Canvas(boyut.graphicsLayer(alpha = 0.14f, compositingStrategy = CompositingStrategy.Offscreen)) {
        ciz(17f, BlendMode.SrcOver)
    }
    Canvas(boyut.graphicsLayer(alpha = 0.6f, compositingStrategy = CompositingStrategy.Offscreen)) {
        ciz(19f, BlendMode.SrcOver)
        ciz(15f, BlendMode.Clear)
    }
}

private val bayrak = GenericShape { boyut, _ ->
    lineTo(boyut.width, 0f)
    lineTo(boyut.width, boyut.height)
    lineTo(boyut.width / 2f, boyut.height * 0.8f)
    lineTo(0f, boyut.height)
    close()
}

@Composable
private fun BoxScope.Kose(no: Int) {
    Box(
        Modifier.align(Alignment.TopStart).padding(start = 8.dp).size(32.dp, 40.dp).clip(bayrak)
            .background(Brush.linearGradient(listOf(Color(0xFFEF3340), Color(0xFF8D0F1F)))),
        contentAlignment = Alignment.Center,
    ) {
        Text("$no", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun BoxScope.Altin(no: Int) {
    Box(
        Modifier.align(Alignment.TopStart).padding(6.dp).size(30.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFFFFE9A0), Color(0xFFC9942A)))),
        contentAlignment = Alignment.Center,
    ) {
        Text("$no", color = Color(0xFF2A1D00), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall)
    }
}
