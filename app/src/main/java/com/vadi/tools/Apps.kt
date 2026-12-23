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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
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

    fun load() {
        val f = filter
        s.run({ it.apps(f) }) { list ->
            if (f == filter) apps = list
            // Names and icons arrive afterwards, so the list shows at once.
            s.run({ it.describe(list.map { a -> a.pkg }) })
        }
    }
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

    val tv = s.tv ?: return
    Box(Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(search, { search = it }, "Uygulama ara", R.drawable.ic_search)
            Segmented(listOf("Yüklenen", "Sistem", "Dondurulan"), filter) { filter = it }
            val list = apps
            when {
                list == null -> Empty(R.drawable.ic_layout_grid, "Uygulamalar okunuyor", "TV'den liste geliyor.")
                list.isEmpty() && filter == "Dondurulan" -> Empty(R.drawable.ic_snowflake, "Dondurulan uygulama yok",
                    "Silemediğin veya şimdilik istemediğin uygulamaları dondurursan burada durur.")
                list.isEmpty() -> Empty(R.drawable.ic_layout_grid, "Uygulama yok", "")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 72.dp)) {
                    items(list.filter { tv.name(it.pkg).contains(search, true) || it.pkg.contains(search, true) }, key = { it.pkg }) { a ->
                        AppRow(tv.name(a.pkg), tv.meta[a.pkg]?.icon, if (a.bytes > 0) "${a.bytes / 1_048_576} MB" else "") { selected = a }
                    }
                }
            }
        }
        Pill("APK yükle", Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp), R.drawable.ic_plus, Light, Bg) {
            if (s.busy == null) pick.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
        }
    }

    selected?.let { a ->
        val p = q(a.pkg)
        val name = tv.name(a.pkg)
        fun act(cmd: String, done: String) { selected = null; s.run({ it.sh(cmd) }) { out ->
            s.say(if ("Exception" in out || "Failure" in out) out.take(200) else done); load() } }
        ModalBottomSheet({ selected = null }, containerColor = Card, shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(name, tv.meta[a.pkg]?.icon, 64.dp)
                    Column(Modifier.padding(start = 16.dp)) {
                        T(name, 22, FontWeight.Bold, lines = 1)
                        T(a.pkg, 14, color = Muted, lines = 1)
                    }
                }
                Pill("TV'de aç", Modifier.fillMaxWidth().padding(top = 2.dp), bg = Light, fg = Bg) {
                    act("monkey -p $p -c android.intent.category.LEANBACK_LAUNCHER 1 || monkey -p $p -c android.intent.category.LAUNCHER 1", "$name açıldı.")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("Durdur", R.drawable.ic_square, Modifier.weight(1f), Tint) { act("am force-stop $p", "$name durduruldu.") }
                    if (filter == "Dondurulan") Tile("Çöz", R.drawable.ic_snowflake, Modifier.weight(1f), Tint) { act("pm enable $p", "$name açıldı.") }
                    else Tile("Dondur", R.drawable.ic_snowflake, Modifier.weight(1f), Tint) {
                        danger = "$name dondurulsun mu?" to { act("pm disable-user --user 0 $p", "$name donduruldu.") }
                    }
                    Tile("Yedekle", R.drawable.ic_download, Modifier.weight(1f), Tint) {
                        // ponytail: copies the base APK only; split APKs need all paths.
                        act("mkdir -p /sdcard/Download && cp \$(pm path $p | head -1 | cut -d: -f2) /sdcard/Download/$p.apk", "TV'de Download klasörüne kopyalandı.")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("Sıfırla", R.drawable.ic_eraser, Modifier.weight(1f), Tint, Danger) {
                        danger = "$name sıfırlansın mı? Verileri silinir." to { act("pm clear $p", "Sıfırlandı.") }
                    }
                    Tile("Sil", R.drawable.ic_trash_2, Modifier.weight(1f), Tint, Danger) {
                        danger = "$name silinsin mi?" to { act("pm uninstall $p", "Silindi.") }
                    }
                }
                Pill("İzinler", Modifier.fillMaxWidth(), R.drawable.ic_shield, Tint) {
                    selected = null
                    s.run({ it.permissions(a.pkg) }) { perms = a to it }
                }
            }
        }
    }
    perms?.let { (a, list) ->
        AlertDialog(onDismissRequest = { perms = null }, title = { Text("${tv.name(a.pkg)} izinleri") },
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

@Composable
private fun Empty(icon: Int, title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Ic(icon, 28.dp, Muted)
        T(title, 16, Semi)
        T(sub, 14, color = Muted, align = TextAlign.Center)
    }
}
