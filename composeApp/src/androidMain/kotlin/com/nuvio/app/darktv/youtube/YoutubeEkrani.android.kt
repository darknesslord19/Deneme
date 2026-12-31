package com.nuvio.app.darktv.youtube

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

private fun Context.etkinlik(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.etkinlik()
    else -> null
}

/** Videoyu tam ekran açar ve kapatır. */
private class TamEkran(private val etkinlik: Activity?) : WebChromeClient() {
    private var gorunum: View? = null
    private var geriCagri: CustomViewCallback? = null
    val acik: Boolean get() = gorunum != null

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        val pencere = etkinlik?.window ?: return callback.onCustomViewHidden()
        kapat()
        gorunum = view
        geriCagri = callback
        view.setBackgroundColor(android.graphics.Color.BLACK)
        (pencere.decorView as ViewGroup).addView(view, FrameLayout.LayoutParams(-1, -1))
        WindowCompat.getInsetsController(pencere, pencere.decorView).hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onHideCustomView() = kapat()

    fun kapat() {
        val view = gorunum ?: return
        val pencere = etkinlik?.window ?: return
        (pencere.decorView as ViewGroup).removeView(view)
        WindowCompat.getInsetsController(pencere, pencere.decorView).show(WindowInsetsCompat.Type.systemBars())
        gorunum = null
        geriCagri?.onCustomViewHidden()
        geriCagri = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal actual fun YoutubeEkrani(adres: String, onBack: () -> Unit) {
    val baglam = LocalContext.current
    val tamEkran = remember { TamEkran(baglam.etkinlik()) }
    val sayfa = remember(adres) {
        WebView(baglam).apply {
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            CookieManager.getInstance().setAcceptCookie(true)
            webViewClient = object : WebViewClient() {
                // intent:, market: gibi adresler açılmaz
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme != "https" && request.url.scheme != "http"
            }
            webChromeClient = tamEkran
            loadUrl(adres)
        }
    }
    DisposableEffect(sayfa) {
        onDispose {
            tamEkran.kapat()
            sayfa.destroy()
        }
    }
    BackHandler {
        when {
            tamEkran.acik -> tamEkran.kapat()
            sayfa.canGoBack() -> sayfa.goBack()
            else -> onBack()
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        AndroidView(factory = { sayfa }, modifier = Modifier.fillMaxSize())
    }
}
