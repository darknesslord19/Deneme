package com.vadi.tools

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

private fun saveToGallery(ctx: Context, file: File, video: Boolean = false) {
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "TV_${System.currentTimeMillis()}" + if (video) ".mp4" else ".png")
        put(MediaStore.MediaColumns.MIME_TYPE, if (video) "video/mp4" else "image/png")
    }
    // ponytail: works without a storage permission on Android 10+.
    val target = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val uri = ctx.contentResolver.insert(target, values)!!
    ctx.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
}

@Composable
private fun Gauge(percent: Int?, label: String, sub: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(56.dp)) {
            drawCircle(Chip)
            drawArc(if ((percent ?: 0) >= 90) Danger else Light, -90f, 3.6f * (percent ?: 0), true)
        }
        Text("%${percent ?: "–"}", fontSize = 18.sp)
        Text(label, fontSize = 13.sp)
        Text(sub, color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun ToolsTab(s: Session) {
    val ctx = LocalContext.current.applicationContext
    var stats by remember { mutableStateOf<Stats?>(null) }
    var procs by remember { mutableStateOf(listOf<Proc>()) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    var shell by remember { mutableStateOf(false) }

    fun refresh() { s.run({ it.stats() to it.running() }) { stats = it.first; procs = it.second } }
    LaunchedEffect(Unit) { while (true) { if (s.busy == null) refresh(); delay(5000) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).padding(14.dp)
        Row(card) {
            val st = stats
            Gauge(st?.ram, "Bellek", st?.let { "${it.ramFree} MB boş" } ?: "", Modifier.weight(1f))
            Gauge(st?.disk, "Depolama", st?.let { "${it.diskFree} MB boş" } ?: "", Modifier.weight(1f))
            Gauge(st?.cpu, "İşlemci", if (st?.cpu == null) "ölçülüyor" else "kullanımda", Modifier.weight(1f))
        }
        stats?.let { Text("Ağ: indirme ${it.down} KB/sn, yükleme ${it.up} KB/sn", color = Muted, fontSize = 13.sp) }
        Text("Arkada çalışanlar")
        Column(card) {
            procs.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { NameRow(p.name, "${p.mb} MB") {} }
                    IconButton({ s.run({ it.sh("am force-stop ${q(p.pkg)}") }) { refresh() } }) { Icon(Icons.Outlined.Stop, "Durdur") }
                }
            }
        }
        Text("İşlemler")
        Pill("Önbelleği temizle", Modifier.fillMaxWidth(), Icons.Outlined.CleaningServices, Light, Bg) {
            if (s.busy == null) {
                s.busy = "Önbellekler temizleniyor"
                s.run({ it.clearCache() }) { s.busy = null; s.say("$it MB yer açıldı."); refresh() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Ekranı çek", Modifier.weight(1f), Icons.Outlined.PhotoCamera) {
                s.run({ tv ->
                    val f = File(ctx.cacheDir, "tv.png")
                    tv.screenshot(f); saveToGallery(ctx, f)
                }) { s.say("Ekran görüntüsü galeriye kaydedildi.") }
            }
            Pill("Uyut", Modifier.weight(1f), Icons.Outlined.Bedtime) { s.run({ it.key(223) }) }
        }
        Pill("Ekran kaydı (30 sn)", Modifier.fillMaxWidth(), Icons.Outlined.Videocam) {
            if (s.busy == null) {
                s.busy = "Ekran kaydediliyor (30 sn)"
                s.run({ tv ->
                    val f = File(ctx.cacheDir, "tv.mp4")
                    tv.record(f, 30); saveToGallery(ctx, f, video = true); f.delete()
                }) { s.busy = null; s.say("Kayıt galeriye kaydedildi.") }
            }
        }
        Pill("Komut satırı", Modifier.fillMaxWidth(), Icons.Outlined.Terminal) { shell = true }
        Pill("TV'yi kapat", Modifier.fillMaxWidth(), Icons.Outlined.PowerSettingsNew, fg = Danger) {
            confirm = "TV kapatılsın mı?" to { s.run({ it.sh("reboot -p") }) { s.disconnect() } }
        }
        Pill("Yeniden başlat", Modifier.fillMaxWidth(), Icons.Outlined.Refresh) {
            confirm = "TV yeniden başlatılsın mı?" to { s.run({ it.sh("reboot") }) { s.disconnect() } }
        }
        Pill("Hata ayıklamayı kapat", Modifier.fillMaxWidth(), Icons.Outlined.PowerOff, fg = Danger) {
            confirm = "Hata ayıklama kapatılsın mı? Tekrar bağlanmak için TV ayarlarından açman gerekir." to {
                s.run({ it.sh("settings put global adb_enabled 0") }) { s.disconnect() }
            }
        }
    }
    if (shell) ShellDialog(s) { shell = false }
    confirm?.let { (question, yes) -> Confirm(question, { confirm = null }, yes) }
}

@Composable
private fun ShellDialog(s: Session, onDismiss: () -> Unit) {
    var command by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Komut satırı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(command, { command = it }, placeholder = { Text("getprop ro.product.model") }, singleLine = true)
                Box(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    Text(output, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        },
        confirmButton = { TextButton({
            if (command.isNotBlank()) { val c = command; s.run({ it.sh(c).take(20000) }) { output = it.ifEmpty { "(çıktı yok)" } } }
        }) { Text("Çalıştır") } },
        dismissButton = { TextButton(onDismiss) { Text("Kapat") } })
}
