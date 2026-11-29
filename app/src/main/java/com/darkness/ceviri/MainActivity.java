package com.darkness.ceviri;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.*;

public class MainActivity extends Activity {
    private static final String REAL = "www.vacationstogo.com";
    private static final String PROXY = "www-vacationstogo-com.translate.goog";
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        TextView bar = new TextView(this);
        bar.setPadding(24, 16, 24, 16);
        web = new WebView(this);
        root.addView(bar);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String h = u.getHost();
                if (PROXY.equals(h) || REAL.equals(h)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                String h = Uri.parse(url).getHost();
                bar.setText("Resmi uygulama değildir • " + (PROXY.equals(h)
                    ? REAL + " (Google Çeviri; kişisel/ödeme bilgisi girmeyin)" : h));
            }
        });
        web.loadUrl("https://" + PROXY + "/?_x_tr_sl=en&_x_tr_tl=tr&_x_tr_hl=tr");
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
