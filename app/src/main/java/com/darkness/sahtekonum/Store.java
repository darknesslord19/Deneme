package com.darkness.sahtekonum;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Kayitli konumlar ve rotalar (cihazda, JSON olarak). */
final class Store {
    static final String PLACES = "places", ROUTES = "routes";
    private final SharedPreferences sp;

    Store(Context c) { sp = c.getSharedPreferences("store", Context.MODE_PRIVATE); }

    List<JSONObject> list(String key) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i));
        } catch (JSONException ignored) { }
        return out;
    }

    void save(String key, List<JSONObject> items) {
        sp.edit().putString(key, new JSONArray(items).toString()).apply();
    }

    void add(String key, JSONObject o) {
        List<JSONObject> l = list(key);
        l.add(0, o);
        save(key, l);
    }

    static JSONObject place(String name, double lat, double lng, String type) {
        JSONObject o = new JSONObject();
        try { o.put("name", name).put("lat", lat).put("lng", lng).put("type", type); } catch (JSONException ignored) { }
        return o;
    }

    static JSONObject route(String name, List<double[]> pts) {
        JSONObject o = new JSONObject();
        try { o.put("name", name).put("pts", toJson(pts)); } catch (JSONException ignored) { }
        return o;
    }

    static JSONArray toJson(List<double[]> pts) {
        JSONArray a = new JSONArray();
        try {
            for (double[] p : pts) a.put(new JSONArray().put(p[0]).put(p[1]));
        } catch (JSONException ignored) { }
        return a;
    }

    static List<double[]> fromJson(JSONArray a) {
        List<double[]> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONArray p = a.optJSONArray(i);
            if (p != null) out.add(new double[]{p.optDouble(0), p.optDouble(1)});
        }
        return out;
    }
}
