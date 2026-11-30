package com.darkness.sahtekonum;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Yer arama (Photon) ve bolge kesfi (Overpass). Ag cagrilari arka planda yapilmali. */
final class Places {
    private static final String USER_AGENT = "SahteKonumApp/2.2 (+https://github.com/darknesslord19/Deneme)";
    private static final String[] OVERPASS = {
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"};

    static final class Place {
        String name = "", info = "", osmType = "", kind = "";
        long osmId;
        double lat, lng;

        /** Icinde mahalle/yer listelenebilecek bir yerlesim veya idari bolge mi? */
        boolean explorable() {
            return kind.matches("city|town|state|province|county|district|municipality|suburb|borough"
                    + "|village|quarter|neighbourhood|administrative");
        }
    }

    /** Liste turu: baslik ve Overpass filtreleri. */
    static final class Category {
        final String title, about;
        final int icon;
        final String[] filters;

        Category(String title, String about, int icon, String... filters) {
            this.title = title;
            this.about = about;
            this.icon = icon;
            this.filters = filters;
        }
    }

    static final Category[] CATEGORIES = {
            new Category("İlçeler", "İlin ilçeleri", R.drawable.ic_map,
                    "relation[\"boundary\"=\"administrative\"][\"admin_level\"=\"6\"]"),
            new Category("Mahalleler ve köyler", "Haritada kayıtlı yerleşimler", R.drawable.ic_home,
                    "nwr[\"place\"~\"^(suburb|quarter|neighbourhood|village|hamlet)$\"]",
                    "relation[\"boundary\"=\"administrative\"][\"admin_level\"=\"8\"]"),
            new Category("Gezilecek yerler", "Müze, tarihi yer, seyir noktası", R.drawable.ic_star,
                    "nwr[\"tourism\"~\"^(attraction|museum|viewpoint|zoo|theme_park)$\"]",
                    "nwr[\"historic\"~\"^(monument|castle|archaeological_site)$\"]"),
            new Category("Meydanlar ve parklar", "Meydan, park", R.drawable.ic_terrain,
                    "nwr[\"place\"=\"square\"]", "nwr[\"leisure\"=\"park\"]"),
            new Category("Alışveriş merkezleri", "AVM ve çarşılar", R.drawable.ic_list,
                    "nwr[\"shop\"=\"mall\"]", "nwr[\"amenity\"=\"marketplace\"]"),
            new Category("Ulaşım", "Havalimanı, gar, istasyon, otogar", R.drawable.ic_car,
                    "nwr[\"aeroway\"=\"aerodrome\"]", "nwr[\"railway\"=\"station\"]",
                    "nwr[\"amenity\"~\"^(bus_station|ferry_terminal)$\"]"),
            new Category("Hastaneler", "Hastaneler", R.drawable.ic_help, "nwr[\"amenity\"=\"hospital\"]"),
            new Category("Okul ve üniversiteler", "Üniversite ve okullar", R.drawable.ic_school,
                    "nwr[\"amenity\"~\"^(university|college|school)$\"]"),
            new Category("Camiler ve ibadet yerleri", "İbadet yerleri", R.drawable.ic_pin,
                    "nwr[\"amenity\"=\"place_of_worship\"]"),
            new Category("Stadyum ve spor", "Stadyum, spor merkezi", R.drawable.ic_run,
                    "nwr[\"leisure\"~\"^(stadium|sports_centre)$\"]")};

    private static final Map<String, List<Place>> CACHE =
            Collections.synchronizedMap(new LinkedHashMap<String, List<Place>>(16, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, List<Place>> e) {
                    return size() > 20;
                }
            });

    static List<Place> suggest(String query, double lat, double lng) throws IOException, JSONException {
        String url = "https://photon.komoot.io/api/?limit=10&q=" + URLEncoder.encode(query, "UTF-8")
                + String.format(Locale.US, "&lat=%.4f&lon=%.4f", lat, lng);
        JSONArray features = new JSONObject(request(url, null, 10000)).getJSONArray("features");
        List<Place> out = new ArrayList<>();
        for (int i = 0; i < features.length(); i++) {
            JSONObject f = features.getJSONObject(i);
            JSONObject p = f.getJSONObject("properties");
            JSONArray c = f.getJSONObject("geometry").getJSONArray("coordinates");
            Place place = new Place();
            place.lng = c.getDouble(0);
            place.lat = c.getDouble(1);
            place.name = p.optString("name", p.optString("street"));
            if (place.name.isEmpty()) continue;
            place.osmType = p.optString("osm_type");
            place.osmId = p.optLong("osm_id");
            String key = p.optString("osm_key");
            if (key.equals("place") || key.equals("boundary")) place.kind = p.optString("osm_value");
            Set<String> parts = new LinkedHashSet<>();
            for (String k : new String[]{"street", "district", "city", "county", "state", "country"}) {
                String v = p.optString(k);
                if (!v.isEmpty() && !v.equals(place.name)) parts.add(v);
            }
            place.info = join(parts);
            out.add(place);
        }
        return out;
    }

    private static String join(Set<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String s : parts) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
        }
        return sb.toString();
    }

    private static String buildQuery(Place area, Category category) {
        String scope, setup = "";
        // Overpass alan kimligi: iliski ve yol kimliklerine sabit eklenir
        if (area.osmType.equals("R") || area.osmType.equals("W")) {
            long id = (area.osmType.equals("R") ? 3600000000L : 2400000000L) + area.osmId;
            setup = "area(id:" + id + ")->.a;";
            scope = "(area.a)";
        } else {
            int radius = area.kind.matches("city|state|province") ? 15000
                    : area.kind.matches("town|county|district|municipality") ? 7000 : 2000;
            scope = String.format(Locale.US, "(around:%d,%.6f,%.6f)", radius, area.lat, area.lng);
        }
        StringBuilder q = new StringBuilder("[out:json][timeout:60];").append(setup).append('(');
        for (String f : category.filters) q.append(f).append("[\"name\"]").append(scope).append(';');
        return q.append(");out tags center 3000;").toString();
    }

    static List<Place> explore(Place area, Category category) throws IOException, JSONException {
        String query = buildQuery(area, category);
        List<Place> cached = CACHE.get(query);
        if (cached != null) return cached;
        String body = "data=" + URLEncoder.encode(query, "UTF-8");
        JSONObject json = null;
        IOException failure = null;
        for (String server : OVERPASS) {
            try {
                json = new JSONObject(request(server, body, 70000));
                // Zaman asimi gibi hatalar 200 yaniti icinde "remark" olarak gelir
                if (!json.optString("remark").contains("error")) break;
                failure = new IOException(json.optString("remark"));
                json = null;
            } catch (IOException e) {
                failure = e;
            }
        }
        if (json == null) throw failure != null ? failure : new IOException("yanit yok");

        JSONArray elements = json.getJSONArray("elements");
        Map<String, Place> unique = new LinkedHashMap<>();
        for (int i = 0; i < elements.length(); i++) {
            JSONObject e = elements.getJSONObject(i);
            JSONObject tags = e.optJSONObject("tags");
            JSONObject at = e.has("center") ? e.getJSONObject("center") : e;
            if (tags == null || !at.has("lat")) continue;
            Place p = new Place();
            p.name = tags.optString("name:tr", tags.optString("name"));
            p.lat = at.getDouble("lat");
            p.lng = at.getDouble("lon");
            String type = e.optString("type");
            p.osmType = type.equals("relation") ? "R" : type.equals("way") ? "W" : "N";
            p.osmId = e.getLong("id");
            p.kind = tags.has("place") ? tags.optString("place")
                    : "administrative".equals(tags.optString("boundary")) ? "administrative" : "";
            p.info = String.format(Locale.US, "%.5f, %.5f", p.lat, p.lng);
            // Ayni yer hem nokta hem sinir olarak gelebilir; sinir olani tercih edilir
            String key = p.name + String.format(Locale.US, "|%.2f|%.2f", p.lat, p.lng);
            if (!unique.containsKey(key) || p.osmType.equals("R")) unique.put(key, p);
        }
        List<Place> out = new ArrayList<>(unique.values());
        Collator tr = Collator.getInstance(new Locale("tr", "TR"));
        Collections.sort(out, (a, b) -> tr.compare(a.name, b.name));
        CACHE.put(query, out);
        return out;
    }

    private static String request(String url, String postBody, int timeoutMs) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Referer", "https://github.com/darknesslord19/Deneme");
            if (postBody != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(postBody.getBytes(StandardCharsets.UTF_8));
                }
            }
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) bytes.write(buffer, 0, n);
                return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }
}
