package com.vadi.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val ROOT = "/sdcard"

@Composable
fun FilesTab(s: Session) {
    val ctx = LocalContext.current.applicationContext
    var path by remember { mutableStateOf(ROOT) }
    var entries by remember { mutableStateOf(listOf<Entry>()) }
    var newFolder by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<Entry?>(null) }

    fun load() { val p = path; s.run({ it.files(p) }) { if (p == path) entries = it } }
    LaunchedEffect(path) { entries = emptyList(); load() }
    BackHandler(path != ROOT) { path = path.substringBeforeLast('/') }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = path
        s.busy = "Dosya hazırlanıyor"
        s.run({ tv ->
            val f = copyToCache(ctx, uri)
            s.busy = f.name
            try { tv.push(f, "$target/${f.name}") { s.percent = it } } finally { f.delete() }
        }) { s.busy = null; s.percent = null; s.say("Gönderildi."); load() }
    }

    Box(Modifier.fillMaxSize()) {
        Column {
            Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T(if (path == ROOT) "Tüm dosyalar" else path.substringAfterLast('/'), 16, FontWeight.Bold,
                    modifier = Modifier.weight(1f), lines = 1)
                RoundButton(R.drawable.ic_folder_plus, bg = Card) { newFolder = true }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 72.dp)) {
                items(entries) { e ->
                    var menu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().height(60.dp).clickable { if (e.dir) path = "$path/${e.name}" },
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).surface(RoundedCornerShape(14.dp), Tint), Alignment.Center) {
                            Ic(if (e.dir) R.drawable.ic_folder else R.drawable.ic_file, 20.dp)
                        }
                        T(e.name, 15, FontWeight.Medium, modifier = Modifier.weight(1f).padding(horizontal = 14.dp), lines = 1)
                        Box {
                            RoundButton(R.drawable.ic_ellipsis_vertical, 36.dp, Color.Transparent, Muted) { menu = true }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem({ Text("Sil", color = Danger) }, { menu = false; delete = e })
                            }
                        }
                    }
                }
            }
        }
        Pill("Dosya gönder", Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp), R.drawable.ic_upload, Light, Bg) {
            if (s.busy == null) pick.launch(arrayOf("*/*"))
        }
    }
    if (newFolder) TextDialog("Yeni klasör", "Klasör adı", { newFolder = false }) { name ->
        newFolder = false
        val p = "$path/$name"
        s.run({ it.sh("mkdir ${q(p)}") }) { load() }
    }
    delete?.let { e ->
        val p = "$path/${e.name}"
        Confirm("${e.name} kalıcı olarak silinsin mi?", { delete = null }) { s.run({ it.sh("rm -rf ${q(p)}") }) { load() } }
    }
}
