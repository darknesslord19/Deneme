package com.darkness.sahtekonum;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Iki nokta arasindaki yolu FOSSGIS OSRM sunucusundan alir. Arka planda cagrilmali. */
final class Router {
    static final class Result {
        final List<double[]> points = new ArrayList<>();
        double meters;
    }

    /** profile: routed-foot, routed-bike veya routed-car. Yol yoksa null doner. */
    static Result find(String profile, double[] from, double[] to) throws IOException, JSONException {
        String url = String.format(Locale.US,
                "https://routing.openstreetmap.de/%s/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                profile, from[1], from[0], to[1], to[0]);
        JSONObject json = new JSONObject(Places.request(url, null, 30000));
        JSONArray routes = json.optJSONArray("routes");
        if (!"Ok".equals(json.optString("code")) || routes == null || routes.length() == 0) return null;
        JSONObject best = routes.getJSONObject(0);
        JSONArray line = best.getJSONObject("geometry").getJSONArray("coordinates");
        Result r = new Result();
        // Gercek baslangic ve hedef de eklenir; boylece konum yola "ziplamaz"
        r.points.add(from.clone());
        for (int i = 0; i < line.length(); i++) {
            JSONArray c = line.getJSONArray(i);
            r.points.add(new double[]{c.getDouble(1), c.getDouble(0)});
        }
        r.points.add(to.clone());
        for (int i = 1; i < r.points.size(); i++) r.meters += Geo.distance(r.points.get(i - 1), r.points.get(i));
        return r;
    }
}
