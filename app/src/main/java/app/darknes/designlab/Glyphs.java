package app.darknes.designlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Iterator;

/**
 * Redrawn letters. A layer keeps them as JSON: key "c:A" for every A, key "i:3" for the fourth
 * character only; the value is the outline in text-size-100 units, pen position at 0,0.
 */
final class Glyphs {
    static final float UNIT = 10;      // the editor works at ten times the drawing size

    static JSONObject of(String json) {
        try { return json.isEmpty() ? new JSONObject() : new JSONObject(json); }
        catch (Exception e) { return new JSONObject(); }
    }

    static String key(JSONObject set, int index, String ch) {
        return set.has("i:" + index) ? "i:" + index : set.has("c:" + ch) ? "c:" + ch : null;
    }

    static Path path(ArrayList<ArrayList<float[]>> shape, float scale) {
        Path p = new Path();
        p.setFillType(Path.FillType.EVEN_ODD);
        for (ArrayList<float[]> c : shape) {
            if (c.size() < 2) continue;
            p.moveTo(c.get(0)[0] * scale, c.get(0)[1] * scale);
            for (int i = 0; i < c.size(); i++) {
                float[] a = c.get(i), b = c.get((i + 1) % c.size());
                p.cubicTo(a[Shape2.OX] * scale, a[Shape2.OY] * scale, b[Shape2.IX] * scale, b[Shape2.IY] * scale,
                        b[Shape2.X] * scale, b[Shape2.Y] * scale);
            }
            p.close();
        }
        return p;
    }

    /** The font's own outline of one character as editable nodes. */
    static ArrayList<ArrayList<float[]>> trace(Paint paint, String ch) {
        Paint p = new Paint(paint);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(100 * UNIT);
        Path path = new Path();
        p.getTextPath(ch, 0, ch.length(), 0, 0, path);
        float[] flat = path.approximate(.7f);                 // {fraction, x, y}...
        ArrayList<ArrayList<float[]>> shape = new ArrayList<>();
        ArrayList<float[]> line = new ArrayList<>();
        for (int i = 0; i < flat.length; i += 3) {
            boolean jump = i > 0 && flat[i] == flat[i - 3] && (flat[i + 1] != flat[i - 2] || flat[i + 2] != flat[i - 1]);
            if (jump) { close(shape, line); line = new ArrayList<>(); }
            line.add(new float[]{flat[i + 1], flat[i + 2]});
        }
        close(shape, line);
        return shape;
    }

    /** Resamples a flattened outline evenly, then fits curves to it. */
    private static void close(ArrayList<ArrayList<float[]>> shape, ArrayList<float[]> line) {
        if (line.size() < 3) return;
        float[] first = line.get(0), last = line.get(line.size() - 1);
        if (Math.hypot(first[0] - last[0], first[1] - last[1]) > .5f) line.add(first.clone());
        float total = 0;
        for (int i = 1; i < line.size(); i++) total += Math.hypot(line.get(i)[0] - line.get(i - 1)[0], line.get(i)[1] - line.get(i - 1)[1]);
        int n = Math.max(12, Math.min(600, Math.round(total / 8)));
        ArrayList<float[]> even = new ArrayList<>();
        float step = total / n, walked = 0, next = 0;
        for (int i = 1; i < line.size() && even.size() < n; i++) {
            float[] a = line.get(i - 1), b = line.get(i);
            float d = (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
            while (next <= walked + d && even.size() < n) {
                float t = d == 0 ? 0 : (next - walked) / d;
                even.add(new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t});
                next += step;
            }
            walked += d;
        }
        shape.add(Shape2.fit(even, 4));
    }

    // ---------- "My fonts": a base family plus redrawn letters under a name ----------

    private static SharedPreferences store(Context c) { return c.getSharedPreferences("fonts", Context.MODE_PRIVATE); }

    static ArrayList<String> names(Context c) {
        ArrayList<String> n = new ArrayList<>(store(c).getAll().keySet());
        java.util.Collections.sort(n);
        return n;
    }

    static void save(Context c, String name, Layer l) {
        JSONObject all = of(l.glyphs), letters = new JSONObject();
        try {
            for (Iterator<String> it = all.keys(); it.hasNext(); ) {
                String k = it.next();
                if (k.startsWith("c:")) letters.put(k, all.getString(k));
            }
            // letters redrawn for one place only become that letter in the font
            for (int i = 0; i < l.text.length(); i++)
                if (all.has("i:" + i)) letters.put("c:" + l.text.charAt(i), all.getString("i:" + i));
            store(c).edit().putString(name, new JSONObject().put("base", l.font).put("letters", letters).toString()).apply();
        } catch (Exception e) {
            android.util.Log.e("DesignLab", "font save failed", e);
        }
    }

    static void use(Context c, String name, Layer l) {
        JSONObject f = of(store(c).getString(name, ""));
        l.font = f.optString("base", l.font);
        JSONObject letters = f.optJSONObject("letters");
        l.glyphs = letters == null ? "" : letters.toString();
        l.fontName = name;
    }

    static RectF bounds(Path p) {
        RectF r = new RectF();
        p.computeBounds(r, true);
        return r;
    }
}
