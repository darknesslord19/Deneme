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
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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

/** A "moon phase": the lit part grows from the right as the value rises. */
@Composable
fun Gauge(percent: Int, size: Dp) {
    Canvas(Modifier.size(size)) {
        val r = this.size.width / 2
        val p = percent.coerceIn(0, 100) / 100f
        drawCircle(Tint)
        if (p <= 0f) return@Canvas
        val w = r * kotlin.math.abs(1 - 2 * p)
        val lit = Path().apply {
            arcTo(Rect(0f, 0f, 2 * r, 2 * r), -90f, 180f, true)
            arcTo(Rect(r - w, 0f, r + w, 2 * r), 90f, if (p <= .5f) -180f else 180f, false)
            close()
        }
        drawPath(lit, if (percent >= 90) Danger else Light)
    }
}

@Composable
private fun Stat(percent: Int?, label: String, sub: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Gauge(percent ?: 0, 66.dp)
        T("%${percent ?: "–"}", 18, FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        T(label, 14, FontWeight.Medium)
        T(sub, 13, color = Muted)
    }
}

private fun free(mb: Long) = if (mb >= 1024) String.format(java.util.Locale("tr"), "%.1f GB boş", mb / 1024f) else "$mb MB boş"

@Composable
fun ToolsTab(s: Session) {
    val ctx = LocalContext.current.applicationContext
    val tv = s.tv ?: return
    var stats by remember { mutableStateOf<Stats?>(null) }
    var procs by remember { mutableStateOf(listOf<Proc>()) }
    var cache by remember { mutableStateOf<Long?>(null) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var shell by remember { mutableStateOf(false) }

    fun refresh() {
        s.run({ it.stats() to it.running() }) { (st, list) ->
            stats = st; procs = list
            s.run({ it.describe(list.map { p -> p.pkg }) })
        }
    }
    LaunchedEffect(Unit) {
        s.run({ it.cacheMb() }) { cache = it }
        while (true) { if (s.busy == null) refresh(); delay(5000) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().surface().padding(vertical = 22.dp, horizontal = 8.dp)) {
            val st = stats
            Stat(st?.ram, "Bellek", st?.let { free(it.ramFree) } ?: "", Modifier.weight(1f))
            Stat(st?.disk, "Depolama", st?.let { free(it.diskFree) } ?: "", Modifier.weight(1f))
            Stat(st?.cpu, "İşlemci", if (st?.cpu == null) "ölçülüyor" else "kullanımda", Modifier.weight(1f))
        }
        T("Arkada çalışanlar", 18, FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 14.dp))
        Column(Modifier.fillMaxWidth().surface().padding(horizontal = 14.dp, vertical = 6.dp)) {
            procs.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { AppRow(tv.name(p.pkg), tv.meta[p.pkg]?.icon, "${p.mb} MB", 40.dp) {} }
                    Spacer(Modifier.width(12.dp))
                    RoundButton(R.drawable.ic_square) { s.run({ it.sh("am force-stop ${q(p.pkg)}") }) { refresh() } }
                }
            }
        }
        T("İşlemler", 18, FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 14.dp))
        Row(Modifier.fillMaxWidth().height(76.dp).surface(color = Light).clickable {
            if (s.busy == null) {
                s.busy = "Önbellekler temizleniyor"
                s.run({ it.clearCache() to it.cacheMb() }) { (freed, left) ->
                    s.busy = null; cache = left; s.say("$freed MB yer açıldı."); refresh()
                }
            }
        }.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic(R.drawable.ic_brush_cleaning, 24.dp, Bg)
            Column(Modifier.padding(start = 18.dp)) {
                T("Önbelleği temizle", 16, Semi, Bg)
                T(cache?.let { "Yaklaşık $it MB geçici dosya var" } ?: "Hesaplar ve ayarlara dokunmaz", 13, color = Chip)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("Ekranı çek", R.drawable.ic_camera, Modifier.weight(1f)) {
                s.run({ t ->
                    val f = File(ctx.cacheDir, "tv.png")
                    t.screenshot(f); saveToGallery(ctx, f)
                }) { s.say("Ekran görüntüsü galeriye kaydedildi.") }
            }
            Tile("Uyut", R.drawable.ic_moon_star, Modifier.weight(1f)) { s.run({ it.key(223) }) }
            Tile("Yeniden başlat", R.drawable.ic_rotate_cw, Modifier.weight(1f)) {
                confirm = "TV yeniden başlatılsın mı?" to { s.run({ it.sh("reboot") }) { s.disconnect() } }
            }
        }
        Row(Modifier.fillMaxWidth().surface().clickable {
            confirm = "Hata ayıklama kapatılsın mı? Tekrar bağlanmak için TV ayarlarından açman gerekir." to {
                s.run({ it.sh("settings put global adb_enabled 0") }) { s.disconnect() }
            }
        }.padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic(R.drawable.ic_unplug, 24.dp, Danger)
            Column(Modifier.padding(start = 18.dp)) {
                T("Hata ayıklamayı kapat", 16, Semi, Danger)
                T("USB girişi çalışmıyorsa veya uygulamayı bir süre kullanmayacaksan", 13, color = Muted)
            }
        }
        // extras, below the original layout
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("Ekran kaydı", R.drawable.ic_video, Modifier.weight(1f)) {
                if (s.busy == null) {
                    s.busy = "Ekran kaydediliyor (30 sn)"
                    s.run({ t ->
                        val f = File(ctx.cacheDir, "tv.mp4")
                        t.record(f, 30); saveToGallery(ctx, f, video = true); f.delete()
                    }) { s.busy = null; s.say("Kayıt galeriye kaydedildi.") }
                }
            }
            Tile("Komut satırı", R.drawable.ic_terminal, Modifier.weight(1f)) { shell = true }
            Tile("TV'yi kapat", R.drawable.ic_power, Modifier.weight(1f), fg = Danger) {
                confirm = "TV kapatılsın mı?" to { s.run({ it.sh("reboot -p") }) { s.disconnect() } }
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
