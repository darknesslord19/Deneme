package com.vadi.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun RemoteTab(s: Session) {
    var mode by remember { mutableStateOf("Tuşlar") }
    fun key(code: Int) = s.run({ it.key(code) })

    @Composable
    fun Keys(vararg keys: Pair<ImageVector, Int>) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { (icon, code) -> Pill(null, Modifier.weight(1f), icon) { key(code) } }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Segmented(listOf("Tuşlar", "Fare", "Klavye"), mode) { mode = it }
        when (mode) {
            "Tuşlar" -> Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(Card)) {
                    @Composable
                    fun arrow(icon: ImageVector, code: Int, at: Alignment) =
                        IconButton({ key(code) }, Modifier.align(at).padding(12.dp).size(64.dp)) { Icon(icon, null) }
                    arrow(Icons.Outlined.KeyboardArrowUp, 19, Alignment.TopCenter)
                    arrow(Icons.Outlined.KeyboardArrowDown, 20, Alignment.BottomCenter)
                    arrow(Icons.Outlined.KeyboardArrowLeft, 21, Alignment.CenterStart)
                    arrow(Icons.Outlined.KeyboardArrowRight, 22, Alignment.CenterEnd)
                    Box(Modifier.align(Alignment.Center).size(128.dp).clip(CircleShape).background(Light).clickable { key(23) },
                        contentAlignment = Alignment.Center) { Text("Tamam", color = Bg) }
                }
                Keys(Icons.AutoMirrored.Outlined.Undo to 4, Icons.Outlined.Home to 3, Icons.Outlined.Menu to 82, Icons.Outlined.Settings to 176)
                Keys(Icons.AutoMirrored.Outlined.VolumeDown to 25, Icons.AutoMirrored.Outlined.VolumeOff to 164,
                    Icons.AutoMirrored.Outlined.VolumeUp to 24, Icons.Outlined.FastRewind to 89,
                    Icons.Outlined.PlayArrow to 85, Icons.Outlined.FastForward to 90)
            }
            "Fare" -> {
                var drag by remember { mutableStateOf(Offset.Zero) }
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card)
                    .pointerInput(Unit) { detectTapGestures { key(23) } }
                    .pointerInput(Unit) {
                        detectDragGestures(onDragStart = { drag = Offset.Zero }) { change, d ->
                            change.consume(); drag += d
                            if (maxOf(abs(drag.x), abs(drag.y)) > 120) {
                                key(if (abs(drag.x) > abs(drag.y)) { if (drag.x > 0) 22 else 21 } else { if (drag.y > 0) 20 else 19 })
                                drag = Offset.Zero
                            }
                        }
                    }, contentAlignment = Alignment.Center) {
                    Text("Kaydır, seçim gitsin.\nDokun, tıklasın.", color = Muted, textAlign = TextAlign.Center)
                }
                Keys(Icons.AutoMirrored.Outlined.Undo to 4, Icons.Outlined.Home to 3)
            }
            else -> {
                var text by remember { mutableStateOf("") }
                Text("Önce TV'de yazı kutusunu seç, sonra buraya yaz.", color = Muted)
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("TV'ye yazılacak metin") },
                    shape = RoundedCornerShape(24.dp))
                Pill("Gönder", Modifier.fillMaxWidth(), bg = Light, fg = Bg) {
                    // Android's "input text" only takes ASCII, and uses %s for a space.
                    val plain = text.map { c -> "çğıöşüÇĞİÖŞÜ".indexOf(c).let { if (it < 0) c else "cgiosuCGIOSU"[it] } }
                        .joinToString("").filter { it.code in 32..126 }
                    if (plain.isNotEmpty()) s.run({ it.sh("input text " + q(plain.replace(" ", "%s"))) }) { text = "" }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Harf sil", Modifier.weight(1f), Icons.AutoMirrored.Outlined.Backspace) { key(67) }
                    Pill("Enter", Modifier.weight(1f), Icons.AutoMirrored.Outlined.KeyboardReturn) { key(66) }
                }
            }
        }
    }
}
