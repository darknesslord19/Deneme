package com.vadi.tools

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

@Composable
fun ConnectScreen(s: Session) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf(listOf<String>()) }
    var scanning by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var ask by remember { mutableStateOf(false) }

    fun search() = scope.launch { scanning = true; found = Tv.scan(); scanning = false }
    fun connect(host: String) {
        connecting = host
        job = scope.launch {
            // Not a child of this job, so "Vazgeç" returns at once.
            val attempt = CoroutineScope(Dispatchers.IO).async { runCatching { Tv.connect(ctx, host) } }
            val result = try { attempt.await() } catch (e: CancellationException) {
                attempt.invokeOnCompletion { if (it == null) CoroutineScope(Dispatchers.IO).launch { attempt.await().getOrNull()?.close() } }
                throw e
            }
            result.onSuccess { s.tv = it }.onFailure { s.say("Bağlanılamadı: ${it.message}") }
            connecting = null
        }
    }
    LaunchedEffect(Unit) { search() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(16.dp))
        Image(painterResource(R.drawable.logo), null, Modifier.size(96.dp))
        Text("Vadi Tools", fontSize = 28.sp)
        Text(if (connecting != null) "TV'ye bağlanıyor" else "Bağlanmak için TV'ni seç", color = Muted)
        found.forEach { host ->
            RowCard(Icons.Outlined.Tv, "Android TV", host, if (connecting == host) "Bağlanıyor" else "Yeni") {
                if (connecting == null) connect(host)
            }
        }
        if (connecting != null) {
            Text("TV ekranına bak. \"USB hata ayıklamaya izin verilsin mi?\" diye sorarsa \"Her zaman izin ver\"i işaretleyip onayla.")
            Pill("Vazgeç", Modifier.fillMaxWidth()) { job?.cancel(); connecting = null }
        } else {
            Pill(if (scanning) "Aranıyor…" else "Yeniden ara", Modifier.fillMaxWidth(), Icons.Outlined.Search) { if (!scanning) search() }
            RowCard(Icons.Outlined.Wifi, "IP adresiyle bağlan", null, "›") { ask = true }
        }
        s.message?.let { Text(it, color = Danger) }
    }
    if (ask) TextDialog("IP adresi", "192.168.1.101", { ask = false }) { ask = false; connect(it) }
}
