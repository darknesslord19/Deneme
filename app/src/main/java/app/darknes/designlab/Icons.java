package app.darknes.designlab;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** The icon library (assets/icons.tsv): name and path in a 24×24 box. */
final class Icons {
    private static LinkedHashMap<String, String> all;
    private static final LinkedHashMap<String, Path> CACHE = new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Path> e) { return size() > 400; }
    };

    static synchronized LinkedHashMap<String, String> all(Context c) {
        if (all != null) return all;
        all = new LinkedHashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("icons.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                int tab = line.indexOf('\t');
                if (tab > 0) all.put(line.substring(0, tab), line.substring(tab + 1));
            }
        } catch (java.io.IOException e) {
            android.util.Log.e("DesignLab", "icons", e);
        }
        return all;
    }

    static String get(Context c, String name) {
        String d = all(c).get(name);
        return d != null ? d : "M2 2H22V22H2Z";
    }

    /** The icon in its own 24×24 box. */
    static synchronized Path path(String data) {
        Path done = CACHE.get(data);
        if (done != null) return done;
        Path p = new Path();
        try {
            IconPath.parse(data, new IconPath.Sink() {
                public void move(float x, float y) { p.moveTo(x, y); }
                public void line(float x, float y) { p.lineTo(x, y); }
                public void cubic(float a, float b, float c, float d, float x, float y) { p.cubicTo(a, b, c, d, x, y); }
                public void close() { p.close(); }
            });
        } catch (RuntimeException broken) {
            p.addRect(2, 2, 22, 22, Path.Direction.CW);      // an unreadable saved path
        }
        CACHE.put(data, p);
        return p;
    }

    static void draw(Canvas c, String data, float x, float y, float size, Paint p) {
        c.save();
        c.translate(x, y);
        c.scale(size / 24, size / 24);
        c.drawPath(path(data), p);
        c.restore();
    }

    static View view(Context c, String name, int color) {
        String data = get(c, name);
        return new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                p.setColor(color);
                float s = Math.min(getWidth(), getHeight());
                Icons.draw(canvas, data, (getWidth() - s) / 2, (getHeight() - s) / 2, s, p);
            }
        };
    }

    // ---------- finding ----------

    static final String[] GROUPS = {"Tümü", "Arayüz", "Sosyal", "Doğa", "Ulaşım", "Yiyecek", "Spor", "Medya"};
    private static final String[] WORDS = {"",
            "home arrow menu close check plus minus magnify cog bell account star heart trash pencil delete chevron lock eye filter share download upload",
            "facebook instagram twitter whatsapp youtube linkedin github discord reddit snapchat pinterest spotify twitch chat message forum email phone",
            "leaf flower tree weather water fire paw dog cat bird fish bug mountain earth moon sun snow cloud sprout cactus",
            "car bus train airplane bike ship ferry taxi truck motorbike rocket map compass gas subway scooter road parking",
            "food coffee cup beer glass pizza hamburger fruit cake ice-cream noodles bread egg carrot silverware chef bottle tea",
            "soccer basketball football tennis run swim dumbbell golf volleyball baseball trophy medal whistle ski yoga chess",
            "play pause stop music camera video image microphone headphones volume film movie radio television speaker record skip"};
    /** Turkish words people type, and what the icon names say. */
    private static final String[][] TURKISH = {{"ev", "home"}, {"kalp", "heart"}, {"yıldız", "star"}, {"kişi", "account"},
            {"kullanıcı", "account"}, {"zil", "bell"}, {"ayar", "cog"}, {"ara", "magnify"}, {"kamera", "camera"}, {"resim", "image"},
            {"müzik", "music"}, {"telefon", "phone"}, {"posta", "email"}, {"konum", "map-marker"}, {"sepet", "cart"},
            {"hediye", "gift"}, {"yaprak", "leaf"}, {"çiçek", "flower"}, {"ağaç", "tree"}, {"araba", "car"}, {"uçak", "airplane"},
            {"bisiklet", "bike"}, {"yemek", "food"}, {"kahve", "coffee"}, {"ateş", "fire"}, {"su", "water"}, {"güneş", "sunny"},
            {"ay", "moon"}, {"bulut", "cloud"}, {"ok", "arrow"}, {"kilit", "lock"}, {"göz", "eye"}, {"çöp", "trash"},
            {"kalem", "pencil"}, {"kitap", "book"}, {"saat", "clock"}, {"takvim", "calendar"}, {"para", "cash"},
            {"kedi", "cat"}, {"köpek", "dog"}, {"kuş", "bird"}, {"kelebek", "butterfly"}, {"taç", "crown"}, {"okul", "school"}};

    static ArrayList<String> find(Context c, String typed, int group) {
        String q = typed.trim().toLowerCase(new java.util.Locale("tr"));
        String turkish = null;
        for (String[] t : TURKISH) if (t[0].equals(q)) turkish = t[1];
        String english = q.replace('ı', 'i').replace(' ', '-');
        String[] words = WORDS[group].split(" ");
        ArrayList<String> first = new ArrayList<>(), then = new ArrayList<>();
        for (String name : all(c).keySet()) {
            if (group > 0) {
                boolean in = false;
                for (String w : words) in |= name.equals(w) || name.startsWith(w + "-");
                if (!in) continue;
            }
            if (q.isEmpty()) first.add(name);
            else if (turkish != null && (name.equals(turkish) || name.startsWith(turkish + "-") || name.endsWith("-" + turkish))) first.add(name);
            else if (turkish == null || q.length() > 3) {
                if (name.equals(english) || name.startsWith(english)) first.add(name);
                else if (name.contains(english)) then.add(name);
            }
        }
        first.addAll(then);
        return first;
    }
}
