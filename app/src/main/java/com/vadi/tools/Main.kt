package com.vadi.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun MainScreen(s: Session) {
    var tab by remember { mutableStateOf(0) }
    val tv = s.tv ?: return
    val tabs = listOf("Kumanda" to R.drawable.ic_move, "Uygulamalar" to R.drawable.ic_layout_grid,
        "Araçlar" to R.drawable.ic_wrench, "Dosyalar" to R.drawable.ic_folder)

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp).height(54.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable { s.disconnect() }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f, fill = false)) {
                    T(tv.model, 24, FontWeight.Bold, lines = 1)
                    T("Android ${tv.version}, ${tv.host}", 13, color = Muted)
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.padding(bottom = 14.dp)) { Ic(R.drawable.ic_chevrons_up_down, 20.dp, Muted) }
            }
            if (tab == 0) RoundButton(R.drawable.ic_power, 52.dp, Card) { s.run({ it.key(26) }) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> RemoteTab(s)
                1 -> AppsTab(s)
                2 -> ToolsTab(s)
                else -> FilesTab(s)
            }
        }
        val line = s.busy ?: s.message
        if (line != null) Row(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 54.dp).surface(CircleShape, Tint)
            .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (s.busy != null) {
                Gauge(s.percent ?: 0, 30.dp)
                Spacer(Modifier.width(14.dp))
            }
            T(line, 15, FontWeight.Medium, modifier = Modifier.weight(1f), lines = if (s.busy != null) 1 else 5)
            if (s.busy != null) s.percent?.let { T(if (it < 100) "%$it" else "TV bitiriyor", 14, color = Muted) }
        }
        Row(Modifier.padding(top = 10.dp, bottom = 12.dp).fillMaxWidth().surface(CircleShape).padding(6.dp)) {
            tabs.forEachIndexed { i, (name, icon) ->
                Pill(if (i == tab) name else null, Modifier.weight(if (i == tab) 2.6f else 1f), icon,
                    bg = if (i == tab) Light else Color.Transparent, fg = if (i == tab) Bg else Muted, height = 52.dp) { tab = i }
            }
        }
    }
}
