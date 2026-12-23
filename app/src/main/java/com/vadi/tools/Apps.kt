package com.vadi.tools

import android.net.Uri
import android.provider.OpenableColumns
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

/** Copies a picked document into the cache, keeping its name. Call off the UI thread. */
fun copyToCache(ctx: Context, uri: Uri): File {
    val name = ctx.contentResolver.query(uri, null, null, null, null)?.use {
        if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
    } ?: "dosya"
    val out = File(ctx.cacheDir, name.replace('/', '_'))
    ctx.contentResolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsTab(s: Session) {
    val ctx = LocalContext.current.applicationContext
    var filter by remember { mutableStateOf("Yüklenen") }
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<App>?>(null) }
    var selected by remember { mutableStateOf<App?>(null) }
    var danger by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    var perms by remember { mutableStateOf<Pair<App, List<Pair<String, Boolean>>>?>(null) }

    fun load() { val f = filter; s.run({ it.apps(f) }) { if (f == filter) apps = it } }
    LaunchedEffect(filter) { apps = null; load() }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        s.busy = "APK hazırlanıyor"
        s.run({ tv ->
            val apk = copyToCache(ctx, uri)
            s.busy = apk.name
            try { tv.install(apk) { s.percent = it } } finally { apk.delete() }
        }) { error -> s.busy = null; s.percent = null; s.say(error ?: "Yüklendi."); load() }
    }

    Box(Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Uygulama ara") }, leadingIcon = { Icon(Icons.Outlined.Search, null) })
            Segmented(listOf("Yüklenen", "Sistem", "Dondurulan"), filter) { filter = it }
            val list = apps
            when {
                list == null -> Text("Uygulamalar okunuyor", color = Muted)
                list.isEmpty() -> Text("Uygulama yok", color = Muted)
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 72.dp)) {
                    items(list.filter { it.name.contains(search, true) || it.pkg.contains(search, true) }, key = { it.pkg }) { a ->
                        NameRow(a.name, if (a.bytes > 0) "${a.bytes / 1_048_576} MB" else "") { selected = a }
                    }
                }
            }
        }
        Pill("APK yükle", Modifier.align(Alignment.BottomEnd), Icons.Outlined.Add, Light, Bg) {
            if (s.busy == null) pick.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
        }
    }

    selected?.let { a ->
        val p = q(a.pkg)
        fun act(cmd: String, done: String) { selected = null; s.run({ it.sh(cmd) }) { out ->
            s.say(if ("Exception" in out || "Failure" in out) out.take(200) else done); load() } }
        ModalBottomSheet({ selected = null }, containerColor = Card) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NameRow(a.name, a.pkg) {}
                Pill("TV'de aç", Modifier.fillMaxWidth(), bg = Light, fg = Bg) {
                    act("monkey -p $p -c android.intent.category.LEANBACK_LAUNCHER 1 || monkey -p $p -c android.intent.category.LAUNCHER 1", "${a.name} açıldı.")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Durdur", Modifier.weight(1f), Icons.Outlined.Stop, Chip) { act("am force-stop $p", "${a.name} durduruldu.") }
                    if (filter == "Dondurulan") Pill("Çöz", Modifier.weight(1f), Icons.Outlined.AcUnit, Chip) { act("pm enable $p", "${a.name} açıldı.") }
                    else Pill("Dondur", Modifier.weight(1f), Icons.Outlined.AcUnit, Chip) {
                        danger = "${a.name} dondurulsun mu?" to { act("pm disable-user --user 0 $p", "${a.name} donduruldu.") }
                    }
                    Pill("Yedekle", Modifier.weight(1f), Icons.Outlined.Download, Chip) {
                        // ponytail: copies the base APK only; split APKs need all paths.
                        act("mkdir -p /sdcard/Download && cp \$(pm path $p | head -1 | cut -d: -f2) /sdcard/Download/$p.apk", "TV'de Download klasörüne kopyalandı.")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Sıfırla", Modifier.weight(1f), Icons.Outlined.CleaningServices, Chip, Danger) {
                        danger = "${a.name} sıfırlansın mı? Verileri silinir." to { act("pm clear $p", "Sıfırlandı.") }
                    }
                    Pill("Sil", Modifier.weight(1f), Icons.Outlined.Delete, Chip, Danger) {
                        danger = "${a.name} silinsin mi?" to { act("pm uninstall $p", "Silindi.") }
                    }
                }
                Pill("İzinler", Modifier.fillMaxWidth(), Icons.Outlined.Security, Chip) {
                    selected = null
                    s.run({ it.permissions(a.pkg) }) { perms = a to it }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    perms?.let { (a, list) ->
        AlertDialog(onDismissRequest = { perms = null }, title = { Text("${a.name} izinleri") },
            text = {
                if (list.isEmpty()) Text("Değiştirilebilen izin yok.")
                else LazyColumn {
                    items(list) { (name, granted) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name.substringAfterLast('.'), Modifier.weight(1f))
                            Switch(granted, { on ->
                                val verb = if (on) "grant" else "revoke"
                                // Read the list back, so a refused change shows its real state.
                                s.run({ it.sh("pm $verb ${q(a.pkg)} $name"); it.permissions(a.pkg) }) { perms = a to it }
                            })
                        }
                    }
                }
            },
            confirmButton = { TextButton({ perms = null }) { Text("Kapat") } })
    }
    danger?.let { (question, yes) -> Confirm(question, { danger = null }, yes) }
}
