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
        SharedPreferences p = a.getSharedPreferences("ai", Context.MODE_PRIVATE);
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText ask = field(a, box, "Ne tasarlayayım? (ör. yaz indirimi afişi)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(a).setTitle("Yapay zekâ ile tasarla").setView(Ui.form(box))
                .setPositiveButton("Oluştur", (d, w) -> {
                    String prompt = ask.getText().toString().trim();
                    if (key(a).isEmpty()) settings(a);
                    else if (!prompt.isEmpty()) run(a, p, prompt);
                })
                .setNeutralButton("Ayarlar", (d, w) -> settings(a))
                .setNegativeButton("İptal", null).show();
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

    private static java.io.File keyFile(Context c) { return new java.io.File(c.getNoBackupFilesDir(), "ai-key"); }

    private static String key(Context c) {
        try { return new String(java.nio.file.Files.readAllBytes(keyFile(c).toPath()), "UTF-8"); }
        catch (Exception e) { return ""; }
    }

    private static void saveKey(MainActivity a, String key) {
        try { java.nio.file.Files.write(keyFile(a).toPath(), key.getBytes("UTF-8")); }
        catch (Exception e) { a.toast("Anahtar kaydedilemedi"); }
    }

    private static void settings(MainActivity a) {
        SharedPreferences p = a.getSharedPreferences("ai", Context.MODE_PRIVATE);
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText url = field(a, box, "Adres (https://…)", p.getString("url", "https://api.anthropic.com/v1/messages"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText model = field(a, box, "Model adı", p.getString("model", ""), InputType.TYPE_CLASS_TEXT);
        EditText key = field(a, box, "API anahtarı", key(a), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView note = Ui.text(a, "Anthropic veya OpenAI uyumlu bir adres kullan. Anahtar yalnızca bu telefonda saklanır; kullanım ücreti kendi hesabına yazılır.", 12);
        box.addView(note);
        new AlertDialog.Builder(a).setTitle("Yapay zekâ ayarları").setView(Ui.form(box))
                .setPositiveButton("Kaydet", (d, w) -> {
                    saveKey(a, key.getText().toString().trim());
                    p.edit().putString("url", url.getText().toString().trim())
                            .putString("model", model.getText().toString().trim()).apply();
                })
                .setNegativeButton("İptal", null).show();
    }

    private static void run(MainActivity a, SharedPreferences p, String prompt) {
        String address = p.getString("url", ""), model = p.getString("model", ""), key = key(a);
        if (!address.startsWith("https://")) { a.toast("Adres https:// ile başlamalı"); return; }
        a.toast("Tasarım isteniyor…");
        new Thread(() -> {
            try {
                Page made = read(ask(address, model, key, prompt));
                a.runOnUiThread(() -> preview(a, made));
            } catch (Exception e) {
                a.runOnUiThread(() -> a.toast("Olmadı: " + e.getMessage()));
            }
        }).start();
    }

    private static String ask(String address, String model, String key, String prompt) throws Exception {
        boolean anthropic = address.contains("anthropic");
        JSONArray messages = new JSONArray();
        if (!anthropic) messages.put(new JSONObject().put("role", "system").put("content", RULES));
        messages.put(new JSONObject().put("role", "user").put("content", prompt));
        JSONObject body = new JSONObject().put("model", model).put("messages", messages);
        if (anthropic) body.put("system", RULES).put("max_tokens", 4000);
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
        if (code >= 300 || code < 200) throw new Exception("sunucu " + code + " " + text.substring(0, Math.min(120, text.length())));
        JSONObject r = new JSONObject(text);
        if (!anthropic) return r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
        JSONArray parts = r.getJSONArray("content");
        for (int i = 0; i < parts.length(); i++)
            if (parts.getJSONObject(i).optString("type").equals("text")) return parts.getJSONObject(i).getString("text");
        throw new Exception("boş yanıt");
    }

    private static int color(String s, int other) {
        try { return Color.parseColor(s); } catch (Exception e) { return other; }
    }

    private static Page read(String answer) throws Exception {
        int from = answer.indexOf('{'), to = answer.lastIndexOf('}');
        if (from < 0 || to < from) throw new Exception("yanıtta tasarım yok");
        JSONObject j = new JSONObject(answer.substring(from, to + 1));
        Page page = new Page();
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
            int c = color(o.optString("color"), 0xFF222222);
            l.fill = o.has("color2") ? new int[]{c, color(o.optString("color2"), c), 2} : new int[]{c};
            if (l.shape.equals("text")) {
                l.text = o.optString("text", "");
                if (l.text.isEmpty()) continue;
                l.bold = o.optBoolean("bold", true);
                Render.fit(l, (float) Math.max(12, Math.min(300, o.optDouble("size", 60))));
                if (l.w > 1040) { l.h *= 1040 / l.w; l.w = 1040; }
            } else {
                l.w = (float) Math.max(4, Math.min(1600, o.optDouble("w", 300)));
                l.h = (float) Math.max(4, Math.min(1600, o.optDouble("h", 300)));
            }
            l.cx = (float) o.optDouble("cx", 540);
            l.cy = (float) o.optDouble("cy", 540);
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
        new AlertDialog.Builder(a).setTitle("Önizleme").setView(v)
                .setPositiveButton("Uygula", (d, w) -> a.applyLook(made))
                .setNegativeButton("Vazgeç", null).show();
    }
}
