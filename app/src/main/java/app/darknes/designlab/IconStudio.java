package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayOutputStream;

/**
 * The icon studio. The page in assets/studio.html is the approved preview itself, so the app draws exactly what
 * was shown. It only ever loads that file (no network), and talks to the app for three things.
 */
final class IconStudio {
    private final MainActivity a;
    private final Dialog dialog;
    private final WebView web;

    static void open(MainActivity a) { new IconStudio(a); }

    private IconStudio(MainActivity a) {
        this.a = a;
        dialog = new Dialog(a, android.R.style.Theme_Material_NoActionBar);
        web = new WebView(a);
        web.setBackgroundColor(0xFF333620);
        WebSettings set = web.getSettings();
        set.setJavaScriptEnabled(true);
        set.setDomStorageEnabled(true);
        set.setBlockNetworkLoads(true);
        set.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            // if the page's own process dies (low memory), close the studio instead of taking the app with it
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail gone) {
                dialog.dismiss();
                a.toast("İkon stüdyosu kapandı, tekrar açabilirsin");
                return true;
            }
        });
        web.addJavascriptInterface(this, "App");
        web.setFitsSystemWindows(true);
        dialog.setContentView(web);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setStatusBarColor(0xFF414329);
            dialog.getWindow().setNavigationBarColor(0xFF414329);
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF414329));
        }
        dialog.setOnDismissListener(d -> web.destroy());
        web.loadUrl("file:///android_asset/studio.html");
        dialog.show();
    }

    @JavascriptInterface public void close() { a.runOnUiThread(dialog::dismiss); }

    @JavascriptInterface public void add(String url) {
        byte[] png = Base64.decode(url.substring(url.indexOf(',') + 1), Base64.DEFAULT);
        Bitmap b = BitmapFactory.decodeByteArray(png, 0, png.length);
        a.runOnUiThread(() -> {
            if (b == null) { a.toast("İkon alınamadı"); return; }
            a.addImage(b, 720);
            dialog.dismiss();
        });
    }

    /** "Kendi ikonum": the gallery is Android's, the drawing is the page's. */
    @JavascriptInterface public void pick() {
        a.runOnUiThread(() -> a.pickPictures(false, list -> {
            if (list.isEmpty() || !dialog.isShowing()) return;
            Bitmap art = list.get(0);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            art.compress(Bitmap.CompressFormat.PNG, 100, out);
            web.evaluateJavascript("window.setOwn('data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) + "')", null);
        }));
    }
}
