package app.darknes.designlab;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.nio.file.Files;

/** The AI services "AI ile tasarla" can use. Each key stays on the phone and goes only to its own service. */
final class Keys {
    static final class Provider {
        final String id, name, company, url, model;
        Provider(String id, String name, String company, String url, String model) {
            this.id = id; this.name = name; this.company = company; this.url = url; this.model = model;
        }
    }

    static final Provider[] ALL = {
            new Provider("claude", "Claude", "Anthropic", "https://api.anthropic.com/v1/messages", "claude-sonnet-5-6"),
            new Provider("gemini", "Gemini", "Google", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", "gemini-3.8-flash"),
            new Provider("openai", "ChatGPT", "OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-6.1-terra"),
            new Provider("grok", "Grok", "xAI", "https://api.x.ai/v1/chat/completions", "grok-4.7"),
            new Provider("deepseek", "DeepSeek", "DeepSeek", "https://api.deepseek.com/chat/completions", "deepseek-flash"),
            new Provider("openrouter", "OpenRouter", "Tek anahtarla birçok model", "https://openrouter.ai/api/v1/chat/completions", "openrouter/auto"),
            new Provider("custom", "Özel", "Kendi adresin", "", "")};

    private static SharedPreferences box(Context c) {
        SharedPreferences p = c.getSharedPreferences("ai", Context.MODE_PRIVATE);
        File old = new File(c.getNoBackupFilesDir(), "ai-key");
        if (old.exists()) {                              // the single key of earlier versions moves to its own service
            String url = p.getString("url", ""), id = url.startsWith("https://api.anthropic.com/") ? "claude"
                    : url.startsWith("https://api.openai.com/") ? "openai" : "custom";
            if (old.renameTo(file(c, id))) p.edit().putString("use", id).putString("url_" + id, url)
                    .putString("model_" + id, p.getString("model", "")).apply();
        }
        return p;
    }

    private static File file(Context c, String id) { return new File(c.getNoBackupFilesDir(), "ai-key-" + id); }

    static String key(Context c, Provider v) {
        box(c);
        try { return new String(Files.readAllBytes(file(c, v.id).toPath()), "UTF-8"); }
        catch (Exception e) { return ""; }
    }

    static String url(Context c, Provider v) {
        return v.id.equals("custom") ? box(c).getString("url_custom", "") : v.url;
    }

    static String model(Context c, Provider v) {
        String m = box(c).getString("model_" + v.id, "");
        return m.isEmpty() ? v.model : m;
    }

    static Provider active(Context c) {
        String id = box(c).getString("use", "claude");
        for (Provider v : ALL) if (v.id.equals(id)) return v;
        return ALL[0];
    }

    static void use(Context c, Provider v) { box(c).edit().putString("use", v.id).apply(); }

    static boolean save(Context c, Provider v, String key, String model, String url) {
        try {
            Files.write(file(c, v.id).toPath(), key.getBytes("UTF-8"));
        } catch (Exception e) {
            return false;
        }
        SharedPreferences.Editor e = box(c).edit().putString("model_" + v.id, model).putString("use", v.id);
        if (v.id.equals("custom")) e.putString("url_custom", url);
        e.apply();
        return true;
    }

    static void remove(Context c, Provider v) { file(c, v.id).delete(); }
}
