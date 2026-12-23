package com.vadi.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun RemoteTab(s: Session) {
    var mode by remember { mutableStateOf("Tuşlar") }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Segmented(listOf("Tuşlar", "Fare", "Klavye"), mode) { mode = it }
        when (mode) {
            "Tuşlar" -> Keys(s)
            "Fare" -> Touchpad(s, Modifier.weight(1f))
            else -> Keyboard(s)
        }
    }
}

@Composable
private fun Keys(s: Session) {
    fun key(code: Int) = s.run({ it.key(code) })

    @Composable
    fun RowScope.Key(icon: Int, code: Int, bg: Boolean = true) =
        Pill(null, Modifier.weight(1f), icon, if (bg) Card else androidx.compose.ui.graphics.Color.Transparent, height = 58.dp) { key(code) }

    @Composable
    fun BoxScope.Arrow(icon: Int, code: Int, at: Alignment) =
        Box(Modifier.align(at).padding(14.dp).size(62.dp).clickable { key(code) }, Alignment.Center) { Ic(icon, 30.dp) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(vertical = 14.dp).widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f).surface(CircleShape)) {
            Arrow(R.drawable.ic_chevron_up, 19, Alignment.TopCenter)
            Arrow(R.drawable.ic_chevron_down, 20, Alignment.BottomCenter)
            Arrow(R.drawable.ic_chevron_left, 21, Alignment.CenterStart)
            Arrow(R.drawable.ic_chevron_right, 22, Alignment.CenterEnd)
            Box(Modifier.align(Alignment.Center).size(142.dp).surface(CircleShape, Bg).padding(7.dp)
                .surface(CircleShape, Light).clickable { key(23) }, Alignment.Center) {
                // the little craters on the "moon" button
                Canvas(Modifier.fillMaxSize()) {
                    val crater = Tint.copy(alpha = 0.09f)
                    drawCircle(crater, 11.dp.toPx(), Offset(size.width * .29f, size.height * .22f))
                    drawCircle(crater, 6.dp.toPx(), Offset(size.width * .48f, size.height * .14f))
                    drawCircle(crater, 14.dp.toPx(), Offset(size.width * .68f, size.height * .79f))
                    drawCircle(crater, 5.dp.toPx(), Offset(size.width * .41f, size.height * .81f))
                }
                T("Tamam", 18, Semi, Bg)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Key(R.drawable.ic_undo_2, 4); Key(R.drawable.ic_house, 3); Key(R.drawable.ic_menu, 82); Key(R.drawable.ic_settings, 176)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f).surface(CircleShape)) {
                Key(R.drawable.ic_volume_1, 25, false); Key(R.drawable.ic_volume_x, 164, false); Key(R.drawable.ic_volume_2, 24, false)
            }
            Row(Modifier.weight(1f).surface(CircleShape)) {
                Key(R.drawable.ic_rewind, 89, false); Key(R.drawable.ic_play_pause, 85, false); Key(R.drawable.ic_fast_forward, 90, false)
            }
        }
    }
}

@Composable
private fun Touchpad(s: Session, modifier: Modifier) {
    fun click() = s.run({ it.mouse(1, 0, 0); it.mouse(0, 0, 0) })
    Box(modifier.fillMaxWidth().surface(RoundedCornerShape(32.dp)).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            var moved = Offset.Zero
            var scroll = 0f
            var fingers = 1
            var last = down.uptimeMillis
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) { last = event.changes.first().uptimeMillis; break }
                fingers = maxOf(fingers, pressed.size)
                val d = pressed.first().positionChange()
                moved += Offset(abs(d.x), abs(d.y))
                if (fingers > 1) {
                    scroll += d.y
                    val steps = (scroll / 60).toInt()
                    if (steps != 0) { scroll -= steps * 60; s.run({ it.mouse(0, 0, 0, steps) }) }
                } else if (d != Offset.Zero) s.run({ it.mouse(0, d.x.toInt(), d.y.toInt()) })
                event.changes.forEach { it.consume() }
            }
            if (fingers == 1 && moved.x + moved.y < 24 && last - down.uptimeMillis < 300) click()
        }
    }, Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Ic(R.drawable.ic_mouse_pointer_2, 36.dp, Muted)
            T("Kaydır, imleç gitsin.\nDokun, tıklasın.\nİki parmakla sayfayı kaydır.", color = Muted, align = TextAlign.Center)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Pill(null, Modifier.weight(1f), R.drawable.ic_undo_2, height = 58.dp) { s.run({ it.key(4) }) }
        Pill(null, Modifier.weight(1f), R.drawable.ic_house, height = 58.dp) { s.run({ it.key(3) }) }
    }
}

@Composable
private fun Keyboard(s: Session) {
    var text by remember { mutableStateOf("") }
    T("Önce TV'de yazı kutusunu seç, sonra buraya yaz.", 15, color = Muted)
    Field(text, { text = it }, "TV'ye yazılacak metin")
    Pill("Gönder", Modifier.fillMaxWidth(), bg = if (text.isEmpty()) Light.copy(alpha = 0.35f) else Light, fg = Bg) {
        // Android's "input text" only takes ASCII, and uses %s for a space.
        val plain = text.map { c -> "çğıöşüÇĞİÖŞÜ".indexOf(c).let { if (it < 0) c else "cgiosuCGIOSU"[it] } }
            .joinToString("").filter { it.code in 32..126 }
        if (plain.isNotEmpty()) s.run({ it.sh("input text " + q(plain.replace(" ", "%s"))) }) { text = "" }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Pill("Harf sil", Modifier.weight(1f), R.drawable.ic_delete, Tint) { s.run({ it.key(67) }) }
        Pill("Enter", Modifier.weight(1f), R.drawable.ic_corner_down_left, Tint) { s.run({ it.key(66) }) }
    }
}
