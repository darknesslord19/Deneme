package com.nuvio.app.darktv

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Tanıtım afişinin içe dışa büyüme ölçeği. */
@Composable
internal fun darkTvAfisBuyumesi(): State<Float> {
    val gorunum by DarkTvPanel.gorunum.collectAsStateWithLifecycle()
    val (hedef, sure) = when (gorunum.ana.afisHareketi) {
        "belirgin" -> 1.28f to 6_000
        "kapali" -> return remember { mutableStateOf(1f) }
        else -> 1.13f to 9_000
    }
    return rememberInfiniteTransition(label = "afis").animateFloat(
        initialValue = 1f,
        targetValue = hedef,
        animationSpec = infiniteRepeatable(tween(sure, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "afisOlcegi",
    )
}
