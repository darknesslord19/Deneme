package com.vadi.tools

import androidx.activity.compose.BackHandler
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (path == ROOT) "Tüm dosyalar" else path.substringAfterLast('/'), Modifier.weight(1f))
                IconButton({ newFolder = true }) { Icon(Icons.Outlined.CreateNewFolder, "Yeni klasör") }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 72.dp)) {
                items(entries) { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            RowCard(if (e.dir) Icons.Outlined.Folder else Icons.Outlined.Description, e.name, null, "") {
                                if (e.dir) path = "$path/${e.name}"
                            }
                        }
                        IconButton({ delete = e }) { Icon(Icons.Outlined.Delete, "Sil", tint = Muted) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        Pill("Dosya gönder", Modifier.align(Alignment.BottomEnd), Icons.Outlined.Upload, Light, Bg) {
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
