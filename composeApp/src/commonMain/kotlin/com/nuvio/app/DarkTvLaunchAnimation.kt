package com.nuvio.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import kotlin.math.cos
import kotlin.math.sin

private const val INTRO_SECONDS = 2.8f

/** Dark TV açılışı: TV uygulamasındaki StartupSplashScreen ile aynı hareketler. */
@Composable
internal fun DarkTvLaunchAnimation(onFinished: () -> Unit) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var sure by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
        val baslangic = withFrameNanos { it }
        var bitti = false
        while (true) {
            withFrameNanos { sure = (it - baslangic) / 1_000_000_000f }
            if (!bitti && sure >= INTRO_SECONDS) {
                bitti = true
                currentOnFinished()
            }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DarkTvSymbol(sure = { sure })
        Text(
            text = buildAnnotatedString {
                append("Dark")
                withStyle(SpanStyle(color = Color(0xFFEE6744))) { append("TV") }
            },
            color = Color.White,
            fontSize = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.graphicsLayer {
                val o = gecis(sure, 1.6f, 0.6f)
                alpha = o
                translationY = (1f - o) * 30f
            },
        )
        Text(
            text = "Sınırsız Eğlence. Kolay İzle.",
            color = Color(0xFFCFC8BF),
            fontSize = 16.sp,
            modifier = Modifier.graphicsLayer { alpha = gecis(sure, 1.9f, 0.6f) },
        )
    }
}

/** [basla] saniyesinden itibaren [uzunluk] saniyede 0'dan 1'e, sonunda hafif taşarak ilerler. */
private fun yayli(sure: Float, basla: Float, uzunluk: Float): Float {
    val t = ((sure - basla) / uzunluk).coerceIn(0f, 1f) - 1f
    return t * t * (2.7f * t + 1.7f) + 1f
}

private fun gecis(sure: Float, basla: Float, uzunluk: Float): Float =
    FastOutSlowInEasing.transform(((sure - basla) / uzunluk).coerceIn(0f, 1f))

private fun yol(veri: String): Path = PathParser().parsePathString(veri).toPath()

@Composable
private fun DarkTvSymbol(sure: () -> Float) {
    val mor = remember { yol("M519 712C519 680 527 655 545 627L692 393C725 342 775 318 827 318C850 318 870 322 890 330L900 600L700 950L573 830C540 795 519 755 519 712Z") }
    val sari = remember { yol("M775 430C800 355 870 312 945 312C965 312 980 315 1000 321L1295 417C1370 442 1421 510 1421 585C1421 605 1417 622 1410 645L1310 950C1290 1010 1260 1040 1220 1060L800 900L700 650Z") }
    val turuncu = remember { yol("M552 735C552 660 600 595 668 570L800 540L1240 800L1290 915C1294 932 1294 945 1294 955C1294 1030 1245 1100 1165 1122L862 1208C845 1212 830 1213 813 1213C735 1213 665 1160 645 1085L560 785C554 765 552 750 552 735Z") }
    val disHat = remember { yol("M796 670L796 632C796 600 822 576 855 576L963 576C1065 576 1142 655 1142 755C1142 855 1065 933 963 933L925 933C897 933 880 910 880 872L965 872C1030 872 1081 820 1081 755C1081 690 1030 638 965 638L850 638C825 638 806 652 796 670Z") }
    val cubuk = remember { yol("M796 715C796 682 822 661 857 661L857 885C857 905 870 922 887 933L850 933C818 933 796 905 796 875Z") }
    val oynat = remember { yol("M912 705C912 694 925 690 935 695L1018 743C1027 749 1027 761 1018 767L935 815C925 820 912 815 912 805Z") }
    val krem = Color(0xFFF6E3C2)

    Canvas(modifier = Modifier.size(180.dp)) {
        val t = sure()
        val k = size.width / 945f
        withTransform({
            scale(k, k, Offset.Zero)
            translate(-500f, -290f + if (t > 2.2f) sin((t - 2.2f) * 2f) * 12f else 0f)
        }) {
            fun parca(sekil: Path, renk: Color, basla: Float, dx: Float, dy: Float, aci: Float) {
                val o = yayli(t, basla, 0.7f)
                val kalan = 1f - o
                withTransform({
                    translate(dx * kalan, dy * kalan)
                    rotate(aci * kalan, Offset(960f, 760f))
                }) { drawPath(sekil, renk.copy(alpha = o.coerceIn(0f, 1f))) }
            }
            parca(mor, Color(0xFF7C3F58), 0.1f, -600f, -200f, -90f)
            parca(sari, Color(0xFFF3AD3D), 0.25f, 600f, -200f, 80f)
            parca(turuncu, Color(0xFFEE6744), 0.4f, -200f, 600f, -70f)

            val kare = yayli(t, 0.75f, 0.6f)
            if (kare > 0f) {
                withTransform({ scale(kare, kare, Offset(958f, 755f)) }) {
                    drawRoundRect(
                        color = Color(0xFF2A2622),
                        topLeft = Offset(660f, 458f),
                        size = Size(596f, 595f),
                        cornerRadius = CornerRadius(160f)
                    )
                }
            }
            drawPath(cubuk, krem.copy(alpha = gecis(t, 1.15f, 0.4f)))
            val d = gecis(t, 1.25f, 0.45f)
            withTransform({ translate((1f - d) * 200f, 0f) }) { drawPath(disHat, krem.copy(alpha = d)) }
            val atim = if (t > 2.6f) 1f + 0.09f * (1f - cos((t - 2.6f) * 3.9f)) else 1f
            val o = yayli(t, 1.55f, 0.5f) * atim
            if (o > 0f) {
                withTransform({ scale(o, o, Offset(965f, 755f)) }) { drawPath(oynat, krem) }
            }
        }
    }
}

