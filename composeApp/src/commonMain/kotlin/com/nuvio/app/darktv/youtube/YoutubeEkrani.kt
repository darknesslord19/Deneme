package com.nuvio.app.darktv.youtube

import androidx.compose.runtime.Composable

/** YouTube ve YouTube Müzik sayfasını uygulama içinde açar. */
@Composable
internal expect fun YoutubeEkrani(adres: String, onBack: () -> Unit)
