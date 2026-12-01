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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Yer arama (Photon) ve bolge kesfi (Overpass). Ag cagrilari arka planda yapilmali. */
final class Places {
    private static final String USER_AGENT = "SahteKonumApp/2.8 (+https://github.com/darknesslord19/Deneme)";
    private static final String[] OVERPASS = {
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter"};

    static final class Place {
        String name = "", info = "", osmType = "", kind = "";
        /** Kesif sonuclarinda: devlet/ozel bilgisi ve adres. */
        String owner = "", detail = "";
        /** 0 degilse bu yaricapta (metre) arama yapilir. */
        int radius;
        boolean named = true;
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
        String owner;

        Category only(String value) {
            owner = value;
            return this;
        }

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
                    "nwr[\"place\"~\"^(suburb|quarter|neighbourhood|village|hamlet)$\"]", "relation[\"boundary\"=\"administrative\"][\"admin_level\"=\"8\"]"),
            new Category("Tüm hastaneler", "Devlet, özel ve diğerleri", R.drawable.ic_hospital,
                    "nwr[\"amenity\"~\"^(hospital)$\"]"),
            new Category("Devlet hastaneleri", "Adından veya kaydından devlet olduğu anlaşılanlar", R.drawable.ic_hospital,
                    "nwr[\"amenity\"~\"^(hospital)$\"]").only("Devlet"),
            new Category("Özel hastaneler", "Adından veya kaydından özel olduğu anlaşılanlar", R.drawable.ic_hospital,
                    "nwr[\"amenity\"~\"^(hospital)$\"]").only("Özel"),
            new Category("Sağlık merkezi ve klinikler", "Aile sağlığı merkezi, klinik, diş", R.drawable.ic_hospital,
                    "nwr[\"amenity\"~\"^(clinic|doctors|dentist)$\"]"),
            new Category("Eczaneler", "Eczaneler", R.drawable.ic_hospital,
                    "nwr[\"amenity\"~\"^(pharmacy)$\"]"),
            new Category("Resmi kurumlar", "Belediye, emniyet, jandarma, PTT, adliye", R.drawable.ic_work,
                    "nwr[\"amenity\"~\"^(townhall|police|post_office|courthouse|fire_station)$\"]", "nwr[\"office\"=\"government\"]"),
            new Category("Kafeler", "Kafe ve pastane", R.drawable.ic_cafe,
                    "nwr[\"amenity\"~\"^(cafe)$\"]", "nwr[\"shop\"~\"^(pastry|bakery)$\"]"),
            new Category("Restoranlar", "Restoran ve hızlı yemek", R.drawable.ic_food,
                    "nwr[\"amenity\"~\"^(restaurant|fast_food)$\"]"),
            new Category("Parklar ve meydanlar", "Park, bahçe, meydan", R.drawable.ic_terrain,
                    "nwr[\"place\"=\"square\"]", "nwr[\"leisure\"~\"^(park|garden|playground)$\"]"),
            new Category("Gezilecek yerler", "Müze, tarihi yer, seyir noktası", R.drawable.ic_star,
                    "nwr[\"tourism\"~\"^(attraction|museum|viewpoint|zoo|theme_park)$\"]", "nwr[\"historic\"~\"^(monument|castle|archaeological_site)$\"]"),
            new Category("Marketler ve AVM", "Market, AVM, çarşı, pazar", R.drawable.ic_shop,
                    "nwr[\"shop\"~\"^(mall|supermarket|convenience|department_store)$\"]", "nwr[\"amenity\"~\"^(marketplace)$\"]"),
            new Category("Benzin istasyonları", "Akaryakıt ve şarj", R.drawable.ic_fuel,
                    "nwr[\"amenity\"~\"^(fuel|charging_station)$\"]"),
            new Category("Banka ve ATM", "Banka şubesi ve ATM", R.drawable.ic_bank,
                    "nwr[\"amenity\"~\"^(bank|atm)$\"]"),
            new Category("Oteller", "Otel, pansiyon, misafirhane", R.drawable.ic_hotel,
                    "nwr[\"tourism\"~\"^(hotel|motel|guest_house|hostel)$\"]"),
            new Category("Ulaşım", "Havalimanı, gar, istasyon, otogar", R.drawable.ic_car,
                    "nwr[\"aeroway\"=\"aerodrome\"]", "nwr[\"railway\"=\"station\"]", "nwr[\"amenity\"~\"^(bus_station|ferry_terminal)$\"]"),
            new Category("Okul ve üniversiteler", "Üniversite, okul, kütüphane", R.drawable.ic_school,
                    "nwr[\"amenity\"~\"^(university|college|school|library)$\"]"),
            new Category("Camiler ve ibadet yerleri", "İbadet yerleri", R.drawable.ic_pin,
                    "nwr[\"amenity\"~\"^(place_of_worship)$\"]"),
            new Category("Stadyum ve spor", "Stadyum, spor merkezi", R.drawable.ic_run,
                    "nwr[\"leisure\"~\"^(stadium|sports_centre|fitness_centre)$\"]")};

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
        return parsePhoton(features);
    }

    /** Noktaya en yakin kaydin adresi; Android adres servisi yanit vermezse kullanilir. */
    static String addressAt(double lat, double lng) throws IOException, JSONException {
        String url = String.format(Locale.US, "https://photon.komoot.io/reverse?lat=%.6f&lon=%.6f&limit=1", lat, lng);
        List<Place> found = parsePhoton(new JSONObject(request(url, null, 12000)).getJSONArray("features"));
        if (found.isEmpty()) return null;
        Place p = found.get(0);
        return p.info.isEmpty() ? p.name : p.name + ", " + p.info;
    }

    private static List<Place> parsePhoton(JSONArray features) throws JSONException {
        List<Place> out = new ArrayList<>();
        for (int i = 0; i < features.length(); i++) {
            JSONObject f = features.getJSONObject(i);
            JSONObject p = f.getJSONObject("properties");
            JSONArray c = f.getJSONObject("geometry").getJSONArray("coordinates");
            Place place = new Place();
            place.lng = c.getDouble(0);
            place.lat = c.getDouble(1);
            place.named = !p.optString("name").isEmpty();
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
        if (area.radius == 0 && (area.osmType.equals("R") || area.osmType.equals("W"))) {
            long id = (area.osmType.equals("R") ? 3600000000L : 2400000000L) + area.osmId;
            setup = "area(id:" + id + ")->.a;";
            scope = "(area.a)";
        } else {
            int radius = area.radius > 0 ? area.radius : area.kind.matches("city|state|province") ? 15000
                    : area.kind.matches("town|county|district|municipality") ? 7000 : 2000;
            scope = String.format(Locale.US, "(around:%d,%.6f,%.6f)", radius, area.lat, area.lng);
        }
        StringBuilder q = new StringBuilder("[out:json][timeout:40];").append(setup).append('(');
        for (String f : category.filters) q.append(f).append("[\"name\"]").append(scope).append(';');
        return q.append(");out tags center 3000;").toString();
    }

    /** Overpass filtrelerinden Photon etiketleri: nwr["amenity"~"^(a|b)$"] -> amenity:a, amenity:b */
    private static List<String> photonTags(Category category) {
        Pattern single = Pattern.compile("^\\w+\\[\"(\\w+)\"(?:=\"(\\w+)\"|~\"\\^\\(([\\w|]+)\\)\\$\")\\]$");
        List<String> tags = new ArrayList<>();
        for (String filter : category.filters) {
            Matcher m = single.matcher(filter);
            if (!m.matches()) continue; // iki kosullu filtreler yalnizca Overpass ile aranir
            String values = m.group(2) != null ? m.group(2) : m.group(3);
            for (String value : values.split("\\|")) tags.add(m.group(1) + ":" + value);
        }
        return tags;
    }

    /** Noktanin cevresindeki en yakin yerler (Photon reverse). */
    private static List<Place> nearby(Place area, Category category) throws IOException, JSONException {
        List<String> tags = photonTags(category);
        if (tags.isEmpty()) return new ArrayList<>();
        StringBuilder url = new StringBuilder(String.format(Locale.US,
                "https://photon.komoot.io/reverse?lat=%.6f&lon=%.6f&radius=%d&limit=50",
                area.lat, area.lng, area.radius / 1000));
        for (String tag : tags) url.append("&osm_tag=").append(URLEncoder.encode(tag, "UTF-8"));
        List<Place> out = new ArrayList<>();
        for (Place p : parsePhoton(new JSONObject(request(url.toString(), null, 12000)).getJSONArray("features"))) {
            if (!p.named) continue;
            if (category.filters[0].contains("\"hospital\"")) p.owner = ownerOf(p.name, "");
            p.detail = p.info;
            out.add(p);
        }
        return out;
    }

    static List<Place> explore(Place area, Category category) throws IOException, JSONException {
        if (area.radius > 0) {
            try {
                List<Place> quick = byOwner(nearby(area, category), category);
                if (!quick.isEmpty()) return quick;
            } catch (IOException | JSONException ignored) {
                // Overpass ile tekrar denenir
            }
        }
        String query = buildQuery(area, category);
        List<Place> cached = CACHE.get(query);
        if (cached != null) return byOwner(cached, category);
        JSONArray elements = overpass(query, 45000).getJSONArray("elements");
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
            if ("hospital".equals(tags.optString("amenity"))) p.owner = ownerOf(p.name, tags.optString("operator:type"));
            String street = tags.optString("addr:street");
            p.detail = street.isEmpty() ? tags.optString("operator") : street;
            // Ayni yer hem nokta hem sinir olarak gelebilir; sinir olani tercih edilir
            String key = p.name + String.format(Locale.US, "|%.2f|%.2f", p.lat, p.lng);
            if (!unique.containsKey(key) || p.osmType.equals("R")) unique.put(key, p);
        }
        List<Place> out = new ArrayList<>(unique.values());
        Collator tr = Collator.getInstance(new Locale("tr", "TR"));
        Collections.sort(out, (a, b) -> tr.compare(a.name, b.name));
        CACHE.put(query, out);
        return byOwner(out, category);
    }

    /** Her cagrida yeni liste doner; siralama onbellegi etkilemez. */
    private static List<Place> byOwner(List<Place> all, Category category) {
        List<Place> out = new ArrayList<>();
        for (Place p : all) if (category.owner == null || category.owner.equals(p.owner)) out.add(p);
        return out;
    }

    /** OpenStreetMap'te bu bilgi eksik olabildigi icin ada da bakilir; belirsizse bos kalir. */
    private static String ownerOf(String name, String operatorType) {
        String n = name.toLowerCase(new Locale("tr", "TR"));
        if (operatorType.startsWith("private") || n.contains("özel")) return "Özel";
        if (n.contains("üniversite") || n.contains("tıp fakültesi")) return "Üniversite";
        if (operatorType.equals("government") || operatorType.equals("public") || n.contains("devlet")
                || n.contains("eğitim ve araştırma") || n.contains("şehir hastanesi")) return "Devlet";
        return "";
    }

    /** Verilen noktayi iceren ilce (6) ve il (4) sinirlari; once ilce. */
    static List<Place> areasAt(double lat, double lng) throws IOException, JSONException {
        String query = String.format(Locale.US, "[out:json][timeout:25];is_in(%.6f,%.6f)->.a;"
                + "area.a[\"boundary\"=\"administrative\"][\"admin_level\"~\"^(4|6)$\"];out tags;", lat, lng);
        JSONArray elements = overpass(query, 20000).getJSONArray("elements");
        List<Place> out = new ArrayList<>();
        for (int i = 0; i < elements.length(); i++) {
            JSONObject e = elements.getJSONObject(i);
            JSONObject tags = e.optJSONObject("tags");
            long id = e.optLong("id");
            if (tags == null || id < 3600000000L) continue;
            Place p = new Place();
            p.name = tags.optString("name:tr", tags.optString("name"));
            p.osmType = "R";
            p.osmId = id - 3600000000L;
            p.kind = "6".equals(tags.optString("admin_level")) ? "district" : "province";
            p.lat = lat;
            p.lng = lng;
            if (p.kind.equals("district")) out.add(0, p); else out.add(p);
        }
        return out;
    }

    private static JSONObject overpass(String query, int timeoutMs) throws IOException, JSONException {
        String body = "data=" + URLEncoder.encode(query, "UTF-8");
        IOException failure = new IOException("yanit yok");
        for (String server : OVERPASS) {
            try {
                JSONObject json = new JSONObject(request(server, body, timeoutMs));
                // Zaman asimi gibi hatalar 200 yaniti icinde "remark" olarak gelir
                if (!json.optString("remark").contains("error")) return json;
                failure = new IOException(json.optString("remark"));
            } catch (IOException e) {
                failure = e;
            }
        }
        throw failure;
    }

    static String request(String url, String postBody, int timeoutMs) throws IOException {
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
