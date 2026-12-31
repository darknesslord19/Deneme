package com.nuvio.app.darktv.youtube

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalUriHandler

@Composable
internal actual fun YoutubeEkrani(adres: String, onBack: () -> Unit) {
    val tarayici = LocalUriHandler.current
    LaunchedEffect(adres) {
        tarayici.openUri(adres)
        onBack()
    }
}
