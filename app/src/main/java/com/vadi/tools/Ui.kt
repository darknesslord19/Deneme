package com.vadi.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Pill(label: String?, modifier: Modifier = Modifier, icon: ImageVector? = null,
         bg: Color = Card, fg: Color = Light, onClick: () -> Unit) {
    Row(modifier.clip(CircleShape).background(bg).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Icon(it, label, tint = fg, modifier = Modifier.size(20.dp)) }
        if (icon != null && label != null) Spacer(Modifier.width(8.dp))
        label?.let { Text(it, color = fg, maxLines = 1) }
    }
}

@Composable
fun Segmented(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Card).padding(4.dp)) {
        options.forEach {
            Pill(it, Modifier.weight(1f), bg = if (it == selected) Chip else Card,
                fg = if (it == selected) Light else Muted) { onSelect(it) }
        }
    }
}

@Composable
fun RowCard(icon: ImageVector, title: String, sub: String?, trailing: String, color: Color = Light, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, color = color)
            sub?.let { Text(it, color = Muted, fontSize = 12.sp) }
        }
        Text(trailing, color = Muted, fontSize = 13.sp)
    }
}

@Composable
fun Avatar(name: String) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Chip), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase())
    }
}

@Composable
fun NameRow(name: String, trailing: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(name)
        Text(name, Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(trailing, color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun TextDialog(title: String, hint: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, placeholder = { Text(hint) }, singleLine = true) },
        confirmButton = { TextButton({ if (text.isNotBlank()) onOk(text.trim()) }) { Text("Tamam") } },
        dismissButton = { TextButton(onDismiss) { Text("Vazgeç") } })
}

@Composable
fun Confirm(question: String, onDismiss: () -> Unit, onYes: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, text = { Text(question) },
        confirmButton = { TextButton({ onDismiss(); onYes() }) { Text("Evet", color = Danger) } },
        dismissButton = { TextButton(onDismiss) { Text("Vazgeç") } })
}
