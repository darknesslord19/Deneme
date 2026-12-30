package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.InputType;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** "Describe it" design: the user's own AI service returns layers as JSON, shown before they are applied. */
final class AiScreen {
    private static final String RULES = "You design square 1080x1080 compositions. Answer with JSON only, no prose: "
            + "{\"bg\":[\"#RRGGBB\",\"#RRGGBB\"],\"layers\":[{\"type\":\"text|square|circle|triangle|star|heart|hexagon\","
            + "\"cx\":540,\"cy\":540,\"w\":400,\"h\":200,\"size\":80,\"text\":\"...\",\"color\":\"#RRGGBB\",\"color2\":\"#RRGGBB\","
            + "\"angle\":0,\"radius\":0,\"opacity\":100,\"bold\":true}]}. cx,cy are centres. For text give size, not w or h. "
            + "Layers are listed bottom first. Keep everything inside the canvas with good contrast. At most 25 layers.";

    static void open(MainActivity a) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText ask = field(a, box, "Ne tasarlayayım? (ör. yaz indirimi afişi)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new Ask(a).setTitle("AI ile tasarla").setView(Ui.form(box))
                .setPositiveButton("Oluştur", (d, w) -> {
                    String prompt = ask.getText().toString().trim();
                    if (Keys.key(a, Keys.active(a)).isEmpty()) Settings.keys(a);
                    else if (!prompt.isEmpty()) run(a, prompt);
                })
                .setNeutralButton("Anahtarlar", (d, w) -> Settings.keys(a))
                .setNegativeButton("İptal", null).show();
    }

    static void failed(MainActivity a, Exception e) {
        if (a.isDestroyed()) return;
        new Ask(a).setTitle("Tasarlanamadı").setMessage(explain(e))
                .setPositiveButton("AI ayarları", (d, w) -> Settings.keys(a))
                .setNegativeButton("Kapat", null).show();
    }

    private static EditText field(MainActivity a, LinearLayout box, String hint, String value, int type) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(14);
        e.setInputType(type);
        box.addView(e);
        return e;
    }

    private static void run(MainActivity a, String prompt) {
        Keys.Provider v = Keys.active(a);
        String address = Keys.url(a, v), model = Keys.model(a, v), key = Keys.key(a, v);
        if (!address.startsWith("https://")) { a.toast("Adres https:// ile başlamalı"); return; }
        a.toast(v.name + " tasarlıyor…");
        new Thread(() -> {
            try {
                Page made = read(ask(address, model, key, prompt));
                a.runOnUiThread(() -> preview(a, made));
            } catch (Exception e) {
                a.runOnUiThread(() -> failed(a, e));
            }
        }).start();
    }

    private static String ask(String address, String model, String key, String prompt) throws Exception {
        return ask(address, model, key, prompt, RULES);
    }

    static String ask(String address, String model, String key, String prompt, String rules) throws Exception {
        boolean anthropic = address.contains("anthropic");
        JSONArray messages = new JSONArray();
        if (!anthropic) messages.put(new JSONObject().put("role", "system").put("content", rules));
        messages.put(new JSONObject().put("role", "user").put("content", prompt));
        JSONObject body = new JSONObject().put("model", model).put("messages", messages);
        if (anthropic) body.put("system", rules).put("max_tokens", 4000);
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setInstanceFollowRedirects(false);                 // the key goes only to the typed address
        c.setRequestMethod("POST");
        c.setConnectTimeout(20_000);
        c.setReadTimeout(120_000);
        c.setDoOutput(true);
        c.setRequestProperty("content-type", "application/json");
        if (anthropic) {
            c.setRequestProperty("x-api-key", key);
            c.setRequestProperty("anthropic-version", "2023-06-01");
        } else c.setRequestProperty("authorization", "Bearer " + key);
        try (OutputStream o = c.getOutputStream()) { o.write(body.toString().getBytes("UTF-8")); }
        int code = c.getResponseCode();
        InputStream in = code < 300 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; in != null && (n = in.read(buf)) > 0; ) all.write(buf, 0, n);
        String text = all.toString("UTF-8");
        if (code >= 300 || code < 200) throw new Refused(code, text);
        JSONObject r = new JSONObject(text);
        if (!anthropic) {
            JSONObject first = r.getJSONArray("choices").getJSONObject(0);
            String said = first.getJSONObject("message").optString("content", "");
            if (said.isEmpty()) throw new Exception("Model boş yanıt verdi (" + first.optString("finish_reason", "?") + "). Başka bir model seç.");
            return said;
        }
        JSONArray parts = r.getJSONArray("content");
        for (int i = 0; i < parts.length(); i++)
            if (parts.getJSONObject(i).optString("type").equals("text")) return parts.getJSONObject(i).getString("text");
        throw new Exception("boş yanıt");
    }

    /** A status other than success, with what the service said about it. */
    static final class Refused extends Exception {
        final int code;
        Refused(int code, String body) {
            super(reason(body));
            this.code = code;
        }
    }

    private static String reason(String body) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(body);
        String said = m.find() ? m.group(1).replace("\\n", " ").replace("\\\"", "\"") : body.trim();
        return said.substring(0, Math.min(200, said.length()));
    }

    /** Why it failed, in words that say what to do. */
    static String explain(Exception e) {
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException) return "İnternete bağlanılamadı.";
        if (e instanceof java.net.SocketTimeoutException) return "Yanıt gelmedi (zaman aşımı). Tekrar dene ya da daha hızlı bir model seç.";
        if (!(e instanceof Refused)) return String.valueOf(e.getMessage());
        int code = ((Refused) e).code;
        String why = code == 401 || code == 403 ? "Anahtar kabul edilmedi."
                : code == 400 && String.valueOf(e.getMessage()).toLowerCase(java.util.Locale.ROOT).contains("api key") ? "Anahtar geçersiz."
                : code == 404 ? "Bu model bulunamadı. \"Modelleri getir\" ile listeden seç."
                : code == 429 ? "Kota doldu ya da çok sık istek gitti. Biraz bekle ya da daha küçük bir model (lite) seç."
                : code >= 500 ? "Servis şu an yoğun, biraz sonra tekrar dene."
                : "İstek reddedildi.";
        return why + "\n\nSunucu " + code + ": " + e.getMessage();
    }

    /** The chat models this key may use, newest names first. */
    static java.util.List<String> models(String address, String key) throws Exception {
        boolean anthropic = address.contains("anthropic");
        String list = anthropic ? address.replace("/v1/messages", "/v1/models?limit=100") : address.replace("/chat/completions", "/models");
        if (list.equals(address)) throw new Exception("Bu adresten model listesi alınamıyor");
        HttpURLConnection c = (HttpURLConnection) new URL(list).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(20_000);
        c.setReadTimeout(30_000);
        if (anthropic) {
            c.setRequestProperty("x-api-key", key);
            c.setRequestProperty("anthropic-version", "2023-06-01");
        } else c.setRequestProperty("authorization", "Bearer " + key);
        int code = c.getResponseCode();
        InputStream in = code < 300 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; in != null && (n = in.read(buf)) > 0 && all.size() < 4_000_000; ) all.write(buf, 0, n);
        String text = all.toString("UTF-8");
        if (code >= 300 || code < 200) throw new Refused(code, text);
        JSONArray data = new JSONObject(text).getJSONArray("data");
        java.util.List<String> found = new java.util.ArrayList<>();
        for (int i = 0; i < data.length(); i++) {
            String id = data.getJSONObject(i).optString("id");
            if (id.startsWith("models/")) id = id.substring(7);
            if (!id.isEmpty() && !id.matches("(?i).*(embed|tts|whisper|audio|image|imagen|veo|lyria|dall|moderation|realtime|live|aqa|transcribe|video|robotics).*"))
                found.add(id);
        }
        java.util.Collections.sort(found, java.util.Collections.reverseOrder());
        return found;
    }

    private static int color(String s, int other) {
        try { return Color.parseColor(s); } catch (Exception e) { return other; }
    }

    private static Page read(String answer) throws Exception {
        return read(answer, 1080, 1080);
    }

    static Page read(String answer, int wide, int tall) throws Exception {
        int from = answer.indexOf('{'), to = answer.lastIndexOf('}');
        if (from < 0 || to < from) throw new Exception("yanıtta tasarım yok");
        JSONObject j = new JSONObject(answer.substring(from, to + 1));
        Page page = new Page();
        page.w = wide;
        page.h = tall;
        JSONArray bg = j.optJSONArray("bg");
        if (bg != null && bg.length() > 0) {
            int first = color(bg.getString(0), Color.WHITE);
            page.bg = bg.length() > 1 ? new int[]{first, color(bg.getString(1), first), 2} : new int[]{first};
        }
        JSONArray layers = j.getJSONArray("layers");
        for (int i = 0; i < Math.min(25, layers.length()); i++) {
            JSONObject o = layers.getJSONObject(i);
            Layer l = new Layer();
            l.shape = o.optString("type", "square");
            l.name = o.optString("name", "");
            int c = color(o.optString("color"), 0xFF222222);
            l.fill = o.has("color2") ? new int[]{c, color(o.optString("color2"), c), 2} : new int[]{c};
            if (l.shape.equals("text")) {
                l.text = o.optString("text", "");
                if (l.text.isEmpty()) continue;
                l.bold = o.optBoolean("bold", true);
                Render.fit(l, (float) Math.max(12, Math.min(300, o.optDouble("size", 60))));
                float widest = wide - 40;
                if (l.w > widest) { l.h *= widest / l.w; l.w = widest; }
            } else {
                l.w = (float) Math.max(4, Math.min(1600, o.optDouble("w", 300)));
                l.h = (float) Math.max(4, Math.min(1600, o.optDouble("h", 300)));
            }
            l.cx = (float) o.optDouble("cx", wide / 2.0);
            l.cy = (float) o.optDouble("cy", tall / 2.0);
            l.angle = (float) o.optDouble("angle", 0);
            l.radius = o.optInt("radius", 0);
            l.opacity = Math.max(0, Math.min(100, o.optInt("opacity", 100)));
            page.layers.add(l);
        }
        return page;
    }

    private static void preview(MainActivity a, Page made) {
        ImageView v = new ImageView(a);
        v.setImageBitmap(Render.bitmap(made, 720));
        v.setAdjustViewBounds(true);
        int pad = Ui.dp(a, 16);
        v.setPadding(pad, pad, pad, 0);
        new Ask(a).setTitle("Önizleme").setView(v)
                .setPositiveButton("Uygula", (d, w) -> a.applyLook(made))
                .setNegativeButton("Vazgeç", null).show();
    }
}
