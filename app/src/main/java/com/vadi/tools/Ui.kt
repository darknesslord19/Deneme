package com.vadi.tools

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalTextApi::class)
val Onest = FontFamily(listOf(400, 500, 600, 700).map {
    Font(R.font.onest, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})

val AppType = Typography().run {
    fun TextStyle.onest() = copy(fontFamily = Onest, letterSpacing = 0.sp)
    copy(bodyLarge = TextStyle(fontFamily = Onest, fontSize = 16.sp), bodyMedium = bodyMedium.onest(),
        bodySmall = bodySmall.onest(), labelLarge = labelLarge.onest(), titleLarge = titleLarge.onest(),
        headlineSmall = headlineSmall.onest())
}

val Semi = FontWeight.SemiBold

@Composable
fun Ic(id: Int, size: Dp = 22.dp, tint: Color = Light) = Icon(painterResource(id), null, Modifier.size(size), tint)

@Composable
fun T(text: String, size: Int = 16, weight: FontWeight = FontWeight.Normal, color: Color = Light,
      modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE, align: TextAlign? = null) =
    Text(text, modifier, color = color, fontSize = size.sp, fontWeight = weight, maxLines = lines,
        overflow = TextOverflow.Ellipsis, textAlign = align, lineHeight = (size * 1.4f).sp)

fun Modifier.surface(shape: Shape = RoundedCornerShape(28.dp), color: Color = Card) = clip(shape).background(color)

/** Fully rounded button: optional icon and label in a row. */
@Composable
fun Pill(label: String?, modifier: Modifier = Modifier, icon: Int? = null, bg: Color = Card, fg: Color = Light,
         height: Dp = 54.dp, weight: FontWeight = Semi, onClick: () -> Unit) {
    Row(modifier.height(height).surface(CircleShape, bg).clickable(onClick = onClick).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Ic(it, 22.dp, fg) }
        if (icon != null && label != null) Spacer(Modifier.width(10.dp))
        label?.let { T(it, 15, weight, fg, lines = 1) }
    }
}

/** Square-ish tile with the icon above the label. */
@Composable
fun Tile(label: String, icon: Int, modifier: Modifier = Modifier, bg: Color = Card, fg: Color = Light, onClick: () -> Unit) {
    Column(modifier.height(84.dp).surface(RoundedCornerShape(26.dp), bg).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ic(icon, 22.dp, fg)
        Spacer(Modifier.height(10.dp))
        T(label, 13, FontWeight.Medium, fg, lines = 1)
    }
}

@Composable
fun Segmented(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().surface(CircleShape).padding(4.dp)) {
        options.forEach {
            Pill(it, Modifier.weight(1f), bg = if (it == selected) Chip else Color.Transparent,
                fg = if (it == selected) Light else Muted, height = 42.dp) { onSelect(it) }
        }
    }
}

@Composable
fun RoundButton(icon: Int, size: Dp = 44.dp, bg: Color = Tint, fg: Color = Light, onClick: () -> Unit) {
    Box(Modifier.size(size).surface(CircleShape, bg).clickable(onClick = onClick), Alignment.Center) { Ic(icon, 20.dp, fg) }
}

@Composable
fun AppIcon(name: String, icon: ImageBitmap?, size: Dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    if (icon != null) Image(icon, null, Modifier.size(size).clip(shape))
    else Box(Modifier.size(size).surface(shape, Tint), Alignment.Center) { T(name.take(1).uppercase(), 16, Semi, Muted) }
}

@Composable
fun AppRow(name: String, icon: ImageBitmap?, trailing: String, iconSize: Dp = 48.dp, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(iconSize + 20.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(name, icon, iconSize)
        T(name, 16, Semi, modifier = Modifier.weight(1f).padding(horizontal = 14.dp), lines = 1)
        T(trailing, 14, color = Muted)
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

/** The rounded, borderless input used for search and the keyboard tab. */
@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, icon: Int? = null) {
    androidx.compose.foundation.text.BasicTextField(value, onChange, singleLine = true,
        textStyle = TextStyle(fontFamily = Onest, fontSize = 16.sp, color = Light),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Light),
        decorationBox = { inner ->
            Row(Modifier.fillMaxWidth().height(52.dp).surface(CircleShape).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically) {
                icon?.let { Ic(it, 20.dp, Muted); Spacer(Modifier.width(14.dp)) }
                Box { if (value.isEmpty()) T(hint, color = Muted); inner() }
            }
        })
}
