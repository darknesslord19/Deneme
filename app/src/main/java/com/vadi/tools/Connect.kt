package com.vadi.tools

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable
private fun TvCard(icon: Int, title: String, sub: String?, onClick: () -> Unit, trailing: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(80.dp).surface().clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).surface(CircleShape, Tint), Alignment.Center) { Ic(icon) }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            T(title, 16, Semi, lines = 1)
            sub?.let { T(it, 14, color = Muted) }
        }
        trailing()
    }
}

@Composable
fun ConnectScreen(s: Session) {
    val ctx = LocalContext.current.applicationContext
    val prefs = remember { ctx.getSharedPreferences("tvs", 0) }
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf(listOf<String>()) }
    var scanning by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var ask by remember { mutableStateOf(false) }

    fun search() = scope.launch { scanning = true; found = Tv.scan(); scanning = false }
    fun cancel() { job?.cancel(); connecting = null }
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(30.dp))
        Image(painterResource(R.drawable.logo), null, Modifier.size(112.dp))
        Spacer(Modifier.height(12.dp))
        T("Vadi Tools", 30, FontWeight.Bold)
        T(if (connecting != null) "TV'ye bağlanıyor" else "Bağlanmak için TV'ni seç", color = Muted)
        Spacer(Modifier.height(8.dp))
        (found + listOfNotNull(connecting)).distinct().forEach { host ->
            TvCard(R.drawable.ic_tv, prefs.getString(host, null) ?: "Android TV", host,
                { if (connecting == null) connect(host) }) {
                if (connecting == host) {
                    T("Bağlanıyor", 14, color = Muted)
                    Box(Modifier.padding(start = 16.dp).clickable { cancel() }.padding(8.dp)) { Ic(R.drawable.ic_x, 22.dp, Muted) }
                } else T("Yeni", 14, color = Muted)
            }
        }
        if (connecting != null) {
            Column(Modifier.fillMaxWidth().surface().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                T("TV ekranına bak. \"USB hata ayıklamaya izin verilsin mi?\" diye sorarsa \"Her zaman izin ver\"i işaretleyip onayla.")
                Pill("Vazgeç", Modifier.fillMaxWidth(), bg = Tint) { cancel() }
            }
        } else {
            Pill(if (scanning) "Aranıyor…" else "Yeniden ara", Modifier.fillMaxWidth(), R.drawable.ic_search, Tint) {
                if (!scanning) search()
            }
            TvCard(R.drawable.ic_wifi, "IP adresiyle bağlan", null, { ask = true }) { Ic(R.drawable.ic_chevron_right, 20.dp, Muted) }
        }
        s.message?.let { T(it, 14, color = Danger) }
        Spacer(Modifier.height(12.dp))
    }
    if (ask) TextDialog("IP adresi", "192.168.1.101", { ask = false }) { ask = false; connect(it) }
}
