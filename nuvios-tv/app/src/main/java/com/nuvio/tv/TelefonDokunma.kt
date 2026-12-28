package com.nuvio.tv

import android.content.pm.PackageManager
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import android.content.res.Configuration
import android.content.Context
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

/** Dokunmatik ekranlı, televizyon olmayan cihaz. */
fun telefonMu(context: Context): Boolean {
    val pm = context.packageManager
    return pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
        !pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

/** Oynatıcı açıkken dokunuşların ne yapacağını oynatıcı ekranı bildirir. */
object TelefonDokunma {
    class Oynatici(
        /** Boş yere dokunma: [oran] yatay konumdur (0 sol, 1 sağ). */
        val bos: (oran: Float, cift: Boolean) -> Unit,
        /** Bir düğmeye dokunuldu; kontroller ekranda kalsın. */
        val dugme: () -> Unit
    )

    var oynatici: Oynatici? = null
}

/**
 * TV bileşenleri yalnızca kumanda tuşuyla tıklanır. Telefonda, başka kimsenin kullanmadığı bir
 * dokunuşu o noktadaki öğenin tıklama eylemine çevirir. TV'de hiçbir şey yapmaz.
 * [kok] uygulamanın en dış kutusudur; TV düzeni telefona sığsın diye ölçek de burada ayarlanır.
 */
@Composable
fun TelefonDokunmaKutusu(kok: Boolean = true, content: @Composable () -> Unit) {
    val context = LocalContext.current
    if (!remember(context) { telefonMu(context) }) {
        content()
        return
    }
    val view = LocalView.current
    val sonDokunus = remember { longArrayOf(0L) }
    Box(
        modifier = (if (kok) Modifier.fillMaxSize() else Modifier).pointerInput(view) {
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
                // Video yüzeyi dokunuşu tüketse de oynatıcıda düğmeler çalışmalı
                val oynatici = TelefonDokunma.oynatici
                if (kaydi || (kullanildi && oynatici == null)) return@awaitEachGesture
                if (birakildi) {
                    if (calistir(view, basis.position, SemanticsActions.OnClick)) {
                        oynatici?.dugme?.invoke()
                    } else if (oynatici != null) {
                        val cift = basis.uptimeMillis - sonDokunus[0] < 350L
                        sonDokunus[0] = if (cift) 0L else basis.uptimeMillis
                        oynatici.bos(basis.position.x / size.width, cift)
                    }
                } else if (bitti == null) {
                    calistir(view, basis.position, SemanticsActions.OnLongClick)
                }
            }
        }
    ) {
        if (kok) TelefonOlcegi(content) else content()
    }
}

/** TV ekranı 540 dp yüksekliğindedir; yatay telefonda aynı düzen sığsın diye ekran 480 dp sayılır. */
@Composable
private fun TelefonOlcegi(content: @Composable () -> Unit) {
    val metrikler = LocalContext.current.resources.displayMetrics
    val ayar = LocalConfiguration.current
    val kisa = minOf(metrikler.widthPixels, metrikler.heightPixels)
    val uzun = maxOf(metrikler.widthPixels, metrikler.heightPixels)
    val yogunluk = minOf(metrikler.density, kisa / 480f)
    val yeniAyar = remember(ayar, yogunluk) {
        Configuration(ayar).apply {
            screenHeightDp = (kisa / yogunluk).toInt()
            screenWidthDp = (uzun / yogunluk).toInt()
            densityDpi = (yogunluk * 160).toInt()
        }
    }
    CompositionLocalProvider(
        LocalDensity provides Density(yogunluk, 1f),
        LocalConfiguration provides yeniAyar,
        content = content
    )
}

/** Uygulamadaki açılır pencereler de telefonda dokunulabilsin diye kullanılan sarmalayıcı. */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        TelefonDokunmaKutusu(kok = false, content = content)
    }
}

private fun calistir(view: View, nokta: Offset, eylem: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>): Boolean {
    val kok = (view as? RootForTest)?.semanticsOwner?.rootSemanticsNode ?: return false
    val hedef = bul(kok, nokta, eylem) ?: return false
    hedef.config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke()
    hedef.config.getOrNull(eylem)?.action?.invoke()
    return true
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
