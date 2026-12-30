package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayOutputStream;

/**
 * Colouring a photo, colouring a drawing and fixing red eyes. assets/color.html is the approved preview itself;
 * it only ever loads that file (no network). The result comes back as a picture.
 */
final class ColorStudio {
    static final String PHOTO = "cz", DRAWING = "bo", RED_EYE = "kg";

    private final MainActivity a;
    private final Dialog dialog;
    private final WebView web;
    private final Layer target;
    private final String tool;
    private boolean offered;
    private volatile boolean other;          // another picture was opened inside the screen

    static void open(MainActivity a, String tool, Layer l) { new ColorStudio(a, tool, l); }

    private ColorStudio(MainActivity a, String tool, Layer l) {
        this.a = a;
        this.target = l;
        this.tool = tool;
        web = new WebView(a);
        dialog = new Dialog(a, android.R.style.Theme_Material_NoActionBar) {
            @Override public void onBackPressed() {
                new Ask(getContext()).setTitle("Çıkılsın mı?").setMessage("Tuvale eklemediğin boyama kaybolur.")
                        .setPositiveButton("Çık", (d, w) -> dismiss()).setNegativeButton("Kal", null).show();
            }
        };
        web.setBackgroundColor(Ui.BAR);
        WebSettings set = web.getSettings();
        set.setJavaScriptEnabled(true);
        set.setBlockNetworkLoads(true);
        set.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @Override public void onPageFinished(WebView v, String url) {
                String picture = l == null || l.image == null ? "" : encode(l.image);
                v.evaluateJavascript(themeScript(), null);
                v.evaluateJavascript("window.open_('" + tool + "','" + picture + "')", null);
            }
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail gone) {
                dialog.dismiss();
                a.toast("Pencere kapandı, tekrar açabilirsin");
                return true;
            }
        });
        web.addJavascriptInterface(this, "App");
        web.setFitsSystemWindows(true);
        dialog.setContentView(web);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setStatusBarColor(Ui.BAR);
            dialog.getWindow().setNavigationBarColor(Ui.BAR);
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BAR));
            if (pale(Ui.BG)) dialog.getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        dialog.setOnDismissListener(d -> web.destroy());
        web.loadUrl("file:///android_asset/color.html");
        dialog.show();
    }

    private static boolean pale(int c) {
        return Color.red(c) * .3f + Color.green(c) * .59f + Color.blue(c) * .11f > 150;
    }

    private static String hex(int c) { return "'" + String.format("#%06x", c & 0xFFFFFF) + "'"; }

    /** The chosen theme's colours: screen, bar, tile, chosen tile, main colour, writing, picture ground, writing on the main colour. */
    private static String themeScript() {
        return "window.theme(" + hex(Ui.BAR) + ',' + hex(Ui.BAR) + ',' + hex(Ui.CHIP) + ',' + hex(Ui.LIGHT) + ','
                + hex(Ui.GREEN) + ',' + hex(Ui.INK) + ',' + hex(Ui.BG) + ','
                + hex(pale(Ui.GREEN) ? 0xFF15170F : Color.WHITE) + ")";
    }

    private static String encode(Bitmap b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Fx.fitInside(b, 2000).compress(Bitmap.CompressFormat.PNG, 100, out);
        return "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    private static Bitmap decode(String url) {
        byte[] bytes = Base64.decode(url.substring(url.indexOf(',') + 1), Base64.DEFAULT);
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    private void script(String js) {
        a.runOnUiThread(() -> { if (dialog.isShowing()) web.evaluateJavascript(js, null); });
    }

    @JavascriptInterface public void close() { a.runOnUiThread(dialog::dismiss); }

    /**
     * The result. From a selected picture: red eyes are fixed in that picture (undo brings it back),
     * colouring becomes a new layer lying exactly over it, keeping its cut-out shape.
     */
    @JavascriptInterface public void add(String url) {
        Bitmap made = decode(url);
        a.runOnUiThread(() -> {
            if (made == null) { a.toast("Resim alınamadı"); return; }
            if (target == null || other || !a.page.layers.contains(target))
                a.addImage(made, Math.min(a.page.w, a.page.h) * .9f);
            else {
                Bitmap b = shaped(made, target.image);
                if (RED_EYE.equals(tool)) a.replaceKeepingSize(target, b);
                else {
                    float x = target.cx, y = target.cy, w = target.w, h = target.h, turn = target.angle;
                    a.addImage(b, Math.max(w, h));
                    Layer l = a.page.layers.get(a.page.layers.size() - 1);
                    l.cx = x;
                    l.cy = y;
                    l.w = w;
                    l.h = h;
                    l.angle = turn;
                    a.redraw();
                }
            }
            dialog.dismiss();
        });
    }

    /** The clear parts of the original stay clear. */
    private static Bitmap shaped(Bitmap made, Bitmap original) {
        if (original == null || !original.hasAlpha()) return made;
        Bitmap out = made.copy(Bitmap.Config.ARGB_8888, true);
        out.setHasAlpha(true);
        Paint keep = new Paint(Paint.FILTER_BITMAP_FLAG);
        keep.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        new Canvas(out).drawBitmap(original, null, new Rect(0, 0, out.getWidth(), out.getHeight()), keep);
        return out;
    }

    @JavascriptInterface public void color(String now) {
        int start;
        try { start = Color.parseColor(now); } catch (RuntimeException e) { start = Color.WHITE; }
        final int from = start;
        a.runOnUiThread(() -> Ui.picker(dialog.getContext(), from, c -> script(
                "window.gotColor&&window.gotColor('" + String.format("#%06x", c & 0xFFFFFF) + "')")));
    }

    @JavascriptInterface public void pick(String tool) {
        String load = "bo".equals(tool) ? "loadBo" : "kg".equals(tool) ? "loadKg" : "loadCz";
        a.runOnUiThread(() -> a.pickPictures(false, list -> {
            if (list.isEmpty()) return;
            other = true;
            script("window." + load + "('" + encode(list.get(0)) + "')");
        }));
    }

    /**
     * Starts telling the parts of the picture apart and answers later through gotParts.
     * False when the model is not on the phone, so the page uses its own rules instead.
     */
    @JavascriptInterface public boolean segment(String url) {
        Models.Model m = Models.PARTS;
        if (!Models.has(a, m)) {
            if (!offered) {
                offered = true;
                a.runOnUiThread(() -> new Ask(dialog.getContext()).setTitle("Daha iyi otomatik doldurma")
                        .setMessage("Saç, ten ve kıyafeti tanıyan model bir kez indirilir (" + Math.round(m.size / 1e6) + " MB). Şimdilik basit yöntem kullanılıyor.")
                        .setPositiveButton("İndir", (d, w) -> Models.download(a, m))
                        .setNegativeButton("Sonra", null).show());
            }
            return false;
        }
        if (!AiRun.roomFor(a, 300_000_000L)) return false;
        Bitmap b = decode(url);
        if (b == null) return false;
        new Thread(() -> {
            String map = "";
            try {
                map = AiRun.parts(a, b);
            } catch (Exception | OutOfMemoryError | UnsatisfiedLinkError e) {
                android.util.Log.e("DesignLab", "parts", e);
            }
            script("window.gotParts&&window.gotParts('" + map + "')");
        }).start();
        return true;
    }
}
