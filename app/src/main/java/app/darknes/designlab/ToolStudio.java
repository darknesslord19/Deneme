package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;

/**
 * The table studio and the offline "AI Prompt". assets/tools.html is the approved preview itself; it only ever
 * loads that file (no network). The table comes back as a picture, an AI design as ordinary, editable layers.
 */
final class ToolStudio {
    private final MainActivity a;
    private final Dialog dialog;
    private final WebView web;

    static void table(MainActivity a) { new ToolStudio(a, "tb"); }
    static void prompt(MainActivity a) { new ToolStudio(a, "ap"); }
    static void iban(MainActivity a) { new ToolStudio(a, "ib"); }

    private ToolStudio(MainActivity a, String part) {
        this.a = a;
        web = new WebView(a);
        dialog = new Dialog(a, android.R.style.Theme_Material_NoActionBar) {
            @Override public void onBackPressed() {          // first close what is open inside the page
                web.evaluateJavascript("window.back?window.back():false", done -> { if (!"true".equals(done)) dismiss(); });
            }
        };
        web.setBackgroundColor(0xFF1B1D21);
        WebSettings set = web.getSettings();
        set.setJavaScriptEnabled(true);
        set.setDomStorageEnabled(true);                  // the IBAN card remembers what was typed, on this phone only
        set.setBlockNetworkLoads(true);
        set.setTextZoom(100);
        final int w = a.page.w, h = a.page.h;
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @Override public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript("window.setCanvas&&window.setCanvas(" + w + "," + h + ")", null);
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
            dialog.getWindow().setStatusBarColor(0xFF1B1D21);
            dialog.getWindow().setNavigationBarColor(0xFF1B1D21);
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF1B1D21));
        }
        dialog.setOnDismissListener(d -> web.destroy());
        web.loadUrl("file:///android_asset/" + (part.equals("ib") ? "iban.html" : "tools.html#" + part));
        dialog.show();
    }

    private static Bitmap decode(String url) {
        byte[] png = Base64.decode(url.substring(url.indexOf(',') + 1), Base64.DEFAULT);
        return BitmapFactory.decodeByteArray(png, 0, png.length);
    }

    @JavascriptInterface public void close() { a.runOnUiThread(dialog::dismiss); }

    /** The finished table, as one picture layer. */
    @JavascriptInterface public void add(String url) {
        Bitmap b = decode(url);
        a.runOnUiThread(() -> {
            if (b == null) { a.toast("Resim alınamadı"); return; }
            a.addImage(b, Math.min(a.page.w, a.page.h) * .9f);
            dialog.dismiss();
        });
    }

    /* ---- the IBAN card ---- */
    @JavascriptInterface public void copy(String text) {
        a.runOnUiThread(() -> ((android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE))
                .setPrimaryClip(android.content.ClipData.newPlainText("IBAN", text)));
    }

    @JavascriptInterface public void save(String url) { card(url, null); }

    @JavascriptInterface public void share(String url, String text) { card(url, text); }

    /** Saves the card to Pictures; with words also hands it to another app. */
    private void card(String url, String text) {
        Bitmap b = decode(url);
        a.runOnUiThread(() -> {
            if (b == null) { a.toast("Kart alınamadı"); return; }
            android.net.Uri uri = Export.put(a, "IBAN_" + System.currentTimeMillis() + ".png", "image/png",
                    out -> b.compress(Bitmap.CompressFormat.PNG, 100, out));
            if (uri == null || text == null) return;
            android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/png")
                    .putExtra(android.content.Intent.EXTRA_STREAM, uri).putExtra(android.content.Intent.EXTRA_TEXT, text)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(android.content.Intent.createChooser(send, "Karşıya gönder"));
        });
    }

    @JavascriptInterface public void color(String now) {
        int start;
        try { start = Color.parseColor(now); } catch (RuntimeException e) { start = Color.WHITE; }
        final int from = start;
        a.runOnUiThread(() -> Ui.picker(dialog.getContext(), from, c -> web.evaluateJavascript(
                "window.gotColor&&window.gotColor('" + String.format("#%06x", c & 0xFFFFFF) + "')", null)));
    }

    @JavascriptInterface public void pick() {
        a.runOnUiThread(() -> a.pickPictures(false, list -> {
            if (list.isEmpty() || !dialog.isShowing()) return;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            list.get(0).compress(Bitmap.CompressFormat.PNG, 100, out);
            web.evaluateJavascript("window.setPhoto('data:image/png;base64,"
                    + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) + "')", null);
        }));
    }

    @JavascriptInterface public void design(String json) {
        a.runOnUiThread(() -> {
            try {
                JSONObject d = new JSONObject(json);
                Page made = read(d);
                String where = d.optString("where");
                dialog.dismiss();
                if (where.startsWith("Bu tasar")) a.addLayers(fitted(made));
                else if (where.startsWith("Tüm")) a.replaceLook(made);
                else a.applyLook(made);
            } catch (Exception e) {
                a.toast("Tasarım aktarılamadı");
            }
        });
    }

    /** The new layers scaled into the canvas that is open. */
    private java.util.List<Layer> fitted(Page made) {
        float k = Math.min(a.page.w / (float) made.w, a.page.h / (float) made.h);
        for (Layer l : made.layers) {
            l.cx = a.page.w / 2f + (l.cx - made.w / 2f) * k;
            l.cy = a.page.h / 2f + (l.cy - made.h / 2f) * k;
            l.w *= k;
            l.h *= k;
            l.strokeWidth = Math.round(l.strokeWidth * k);
        }
        return made.layers;
    }

    private static int mix(int c, int to, float t) {
        return Color.rgb(Math.round(Color.red(c) * (1 - t) + Color.red(to) * t),
                Math.round(Color.green(c) * (1 - t) + Color.green(to) * t),
                Math.round(Color.blue(c) * (1 - t) + Color.blue(to) * t));
    }

    private static Layer box(String shape, double cx, double cy, double w, double h, int color) {
        Layer l = new Layer();
        l.shape = shape;
        l.cx = (float) cx;
        l.cy = (float) cy;
        l.w = (float) Math.max(1, w);
        l.h = (float) Math.max(1, h);
        l.fill = new int[]{color};
        return l;
    }

    private static Layer words(String text, double size, boolean bold, int color, double cx, double cy, double widest) {
        Layer l = new Layer();
        l.shape = "text";
        l.text = text;
        l.bold = false;                                          // the bold file is bold already
        l.align = 1;
        l.font = Fonts.ASSET + (bold ? "Poppins Kalın.ttf" : "Poppins.ttf");
        l.fill = new int[]{color};
        Render.fit(l, (float) size);
        if (l.w > widest) {
            l.h *= (float) (widest / l.w);
            l.w = (float) widest;
        }
        l.cx = (float) cx;
        l.cy = (float) cy;
        return l;
    }

    private static void put(Page p, Layer l, String name) {
        l.name = name;
        p.layers.add(l);
    }

    private static Page read(JSONObject d) throws Exception {
        Page p = new Page();
        p.w = d.getInt("W");
        p.h = d.getInt("H");
        JSONArray all = d.getJSONArray("L");
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i);
            String type = o.getString("type"), name = o.optString("name");
            int c = Color.parseColor(o.getString("c"));
            double x = o.optDouble("x", p.w / 2.0), y = o.optDouble("y", p.h / 2.0);
            switch (type) {
                case "bg":
                    p.bg = o.has("c2") ? new int[]{c, Color.parseColor(o.getString("c2")), 2}
                            : new int[]{mix(c, Color.WHITE, .08f), mix(c, Color.BLACK, .18f), 2};
                    break;
                case "art": {                                     // a drawn part of a card, cut to its size
                    Bitmap picture = decode(o.getString("png"));
                    if (picture == null) break;
                    Layer l = new Layer();
                    l.image = picture;
                    l.cx = (float) x;
                    l.cy = (float) y;
                    l.w = (float) o.getDouble("w");
                    l.h = (float) o.getDouble("h");
                    put(p, l, name);
                    break;
                }
                case "word": {                                    // stays editable text, kept inside its box
                    String kind = o.optString("font");
                    double wide = o.getDouble("w"), tall = o.getDouble("h");
                    Layer l = new Layer();
                    l.shape = "text";
                    l.text = o.getString("t");
                    l.bold = false;
                    l.align = 1;
                    l.font = Fonts.ASSET + (kind.equals("script") ? "Chorus El Yazısı.otf" : kind.equals("popb") ? "Poppins Kalın.ttf" : "Poppins.ttf");
                    int second = Color.parseColor(o.optString("c2", o.getString("c")));
                    l.fill = second == c ? new int[]{c} : new int[]{c, second, 2};
                    l.track = (int) Math.round(o.optDouble("track", 0) * 100);   // measured at size 100
                    Render.fit(l, (float) tall);
                    float k = (float) Math.min(wide / l.w, tall * 1.45 / l.h);
                    l.w *= k;
                    l.h *= k;
                    l.cx = (float) x;
                    l.cy = (float) y;
                    l.angle = (float) o.optDouble("angle", 0);
                    put(p, l, name);
                    break;
                }
                case "circle": {
                    double r = o.getDouble("r");
                    Layer l = box("circle", x, y, r * 2, r * 2, c);
                    l.opacity = (int) Math.round(o.optDouble("a", 1) * 100);
                    put(p, l, name);
                    break;
                }
                case "frame": {
                    double m = o.getDouble("m");
                    Layer l = box("square", p.w / 2.0, p.h / 2.0, p.w - 2 * m, p.h - 2 * m, 0x00000000);
                    l.radius = (int) Math.round(m * .7 * 100 / (Math.min(l.w, l.h) / 2));
                    l.stroke = new int[]{c};
                    l.strokeWidth = (int) Math.max(1, Math.round(m * .12));
                    l.strokePos = 2;
                    put(p, l, name);
                    break;
                }
                case "line": {
                    double w = o.getDouble("w");
                    put(p, box("square", x, y + w * .0225, w, w * .045, c), name);
                    break;
                }
                case "photo": {
                    double r = o.getDouble("r");
                    String url = d.optString("photo");
                    Bitmap art = url.isEmpty() ? null : decode(url);
                    if (art == null) break;
                    Layer l = box("square", x, y, r * 2, r * 2, 0xFFFFFFFF);
                    l.image = art;
                    put(p, l, name);
                    Layer ring = box("circle", x, y, r * 2, r * 2, 0x00000000);
                    ring.stroke = new int[]{c};
                    ring.strokeWidth = (int) Math.max(1, Math.round(r * .07));
                    ring.strokePos = 2;
                    put(p, ring, "Fotoğraf halkası");
                    break;
                }
                case "text":
                    put(p, words(o.getString("t"), o.getDouble("s"), o.optInt("b") == 1, c, x, y, p.w * .86), name);
                    break;
                case "badge": {
                    double s = o.getDouble("s");
                    Layer t = words(o.getString("t"), s, true, Color.parseColor(o.getString("ink")), x, y, p.w * .86 - s * 1.2);
                    Layer pill = box("square", x, y, t.w + s * 1.2, s * 1.7, c);
                    pill.radius = 100;
                    put(p, pill, name);
                    put(p, t, name + " yazısı");
                    break;
                }
                default:
                    break;
            }
        }
        return p;
    }
}
