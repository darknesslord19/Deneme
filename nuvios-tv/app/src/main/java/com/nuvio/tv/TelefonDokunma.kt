package com.nuvio.tv

import android.content.pm.PackageManager
import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull

/**
 * TV bileşenleri yalnızca kumanda tuşuyla tıklanır. Telefonda, başka kimsenin kullanmadığı bir
 * dokunuşu o noktadaki öğenin tıklama eylemine çevirir. TV'de hiçbir şey yapmaz.
 */
@Composable
fun TelefonDokunmaKutusu(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val telefon = remember(context) {
        val pm = context.packageManager
        pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
            !pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    if (!telefon) {
        content()
        return
    }
    val view = LocalView.current
    Box(
        modifier = Modifier.fillMaxSize().pointerInput(view) {
            awaitEachGesture {
                val basis = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                var kullanildi = basis.isConsumed
                var kaydi = false
                var birakildi = false
                val bitti = withTimeoutOrNull(500L) {
                    while (true) {
                        val olay = awaitPointerEvent(PointerEventPass.Final)
                        val parmak = olay.changes.firstOrNull { it.id == basis.id } ?: break
                        if (parmak.isConsumed) kullanildi = true
                        if ((parmak.position - basis.position).getDistance() > viewConfiguration.touchSlop) kaydi = true
                        if (!parmak.pressed) {
                            birakildi = true
                            break
                        }
                    }
                    true
                }
                if (!kullanildi && !kaydi) {
                    if (birakildi) {
                        calistir(view, basis.position, SemanticsActions.OnClick)
                    } else if (bitti == null) {
                        calistir(view, basis.position, SemanticsActions.OnLongClick)
                    }
                }
            }
        }
    ) {
        content()
    }
}

private fun calistir(view: View, nokta: Offset, eylem: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>) {
    val kok = (view as? RootForTest)?.semanticsOwner?.rootSemanticsNode ?: return
    val hedef = bul(kok, nokta, eylem) ?: return
    hedef.config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke()
    hedef.config.getOrNull(eylem)?.action?.invoke()
}

/** Noktanın altındaki en üstte çizilen, eylemi olan en iç öğe. */
private fun bul(
    dugum: SemanticsNode,
    nokta: Offset,
    eylem: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>
): SemanticsNode? {
    val cocuklar = dugum.children
    for (i in cocuklar.indices.reversed()) {
        bul(cocuklar[i], nokta, eylem)?.let { return it }
    }
    return dugum.takeIf { it.boundsInRoot.contains(nokta) && it.config.getOrNull(eylem) != null }
}
