package com.vadi.tools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.*
import java.util.concurrent.Executors

val Bg = Color(0xFF0B1124)
val Card = Color(0xFF141D36)
val Chip = Color(0xFF2D3D6B)
val Light = Color(0xFFD6DAE5)
val Muted = Color(0xFF8C95AE)
val Danger = Color(0xFFE57C80)

/** Shared state: the connected TV, the progress bar and the toast line. */
class Session(private val scope: CoroutineScope) {
    var tv by mutableStateOf<Tv?>(null)
    var busy by mutableStateOf<String?>(null)
    var percent by mutableStateOf<Int?>(null)
    var message by mutableStateOf<String?>(null)
    private val io = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private var toast: Job? = null

    fun say(text: String) {
        message = text
        toast?.cancel()
        toast = scope.launch { delay(5000); message = null }
    }

    /** Runs TV commands one at a time, off the UI thread. */
    fun <T> run(block: (Tv) -> T, done: (T) -> Unit = {}) {
        val t = tv ?: return
        scope.launch {
            try { done(withContext(io) { block(t) }) }
            catch (e: Exception) { busy = null; percent = null; say("Hata: ${e.message}") }
        }
    }

    fun disconnect() {
        runCatching { tv?.close() }
        tv = null
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Card, primary = Light, onPrimary = Bg)) {
                val scope = rememberCoroutineScope()
                val session = remember { Session(scope) }
                Surface(color = Bg) {
                    Box(Modifier.fillMaxSize().background(Bg).systemBarsPadding().imePadding()) {
                        if (session.tv == null) ConnectScreen(session) else MainScreen(session)
                    }
                }
            }
        }
    }
}
