package app.darknes.designlab;

import org.json.JSONArray;
import org.json.JSONObject;

/** Looks given to single letters: colour (c), size % (s), font (f), extra outline (o), rise (y) and turn (r). */
final class Spans {
    static JSONObject of(Layer l) {
        if (l.spans.isEmpty()) return new JSONObject();
        try {
            return new JSONObject(l.spans);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static JSONObject at(JSONObject all, int letter) { return all.optJSONObject(String.valueOf(letter)); }

    static void put(Layer l, java.util.Set<Integer> letters, String key, Object value) {
        JSONObject all = of(l);
        try {
            for (int i : letters) {
                JSONObject one = at(all, i);
                if (one == null) all.put(String.valueOf(i), one = new JSONObject());
                one.put(key, value);
            }
        } catch (Exception ignored) {
        }
        l.spans = all.toString();
    }

    static void clear(Layer l, java.util.Set<Integer> letters) {
        JSONObject all = of(l);
        for (int i : letters) all.remove(String.valueOf(i));
        l.spans = all.length() == 0 ? "" : all.toString();
    }

    static JSONArray array(int[] colors) {
        JSONArray a = new JSONArray();
        for (int c : colors) a.put(c);
        return a;
    }

    static int[] colors(JSONObject one) {
        JSONArray a = one == null ? null : one.optJSONArray("c");
        if (a == null || a.length() == 0) return null;
        int[] out = new int[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = a.optInt(i);
        return out;
    }
}
