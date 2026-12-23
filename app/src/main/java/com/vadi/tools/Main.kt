package com.vadi.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MainScreen(s: Session) {
    var tab by remember { mutableStateOf(0) }
    val tv = s.tv ?: return
    val tabs = listOf("Kumanda" to Icons.Outlined.OpenWith, "Uygulamalar" to Icons.Outlined.GridView,
        "Araçlar" to Icons.Outlined.Build, "Dosyalar" to Icons.Outlined.Folder)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { s.disconnect() }) {
                Text("${tv.model} ⇅", fontSize = 24.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Android ${tv.version}, ${tv.host}", color = Muted, fontSize = 12.sp)
            }
            if (tab == 0) Pill(null, icon = Icons.Outlined.PowerSettingsNew) { s.run({ it.key(26) }) }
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
        if (line != null) Row(Modifier.fillMaxWidth().clip(CircleShape).background(Card).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (s.busy != null) {
                val p = s.percent
                if (p != null && p < 100) CircularProgressIndicator({ p / 100f }, Modifier.size(22.dp))
                else CircularProgressIndicator(Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
            }
            Text(line, Modifier.weight(1f), maxLines = if (s.busy != null) 1 else 5, overflow = TextOverflow.Ellipsis)
            if (s.busy != null) s.percent?.let { Text(if (it < 100) "%$it" else "TV bitiriyor", color = Muted) }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(CircleShape).background(Card).padding(6.dp)) {
            tabs.forEachIndexed { i, (name, icon) ->
                Pill(if (i == tab) name else null, Modifier.weight(if (i == tab) 2.4f else 1f), icon,
                    bg = if (i == tab) Light else Card, fg = if (i == tab) Bg else Muted) { tab = i }
            }
        }
    }
}
