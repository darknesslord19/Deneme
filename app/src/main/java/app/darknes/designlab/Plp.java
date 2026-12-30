package app.darknes.designlab;

import android.graphics.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.util.HashMap;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Opens a PixelLab project (.plp): a zip with data.plab (JSON) and the pictures and fonts under res/.
 * Positions there are on a 708 wide stand-in of the canvas. Effects the app cannot read are left out.
 */
final class Plp {
    private Plp() {}

    static final class Result {
        final Page page = new Page();
        int skipped;
    }

    /*
     * The zip is read through its own directory. PixelLab writes names such as "/res/u3a7", which
     * Android 14's ZipInputStream refuses; no name here is ever used as a path on disk.
     */
    private static Map entries(InputStream in) throws IOException {
        ByteArrayOutputStream whole = new ByteArrayOutputStream();
        byte[] part = new byte[65536];
        for (int n; (n = in.read(part)) > 0; ) {
            if (whole.size() + n > 80_000_000) throw new IOException("Proje çok büyük");
            whole.write(part, 0, n);
        }
        byte[] z = whole.toByteArray();
        int end = z.length - 22;
        while (end >= 0 && end >= z.length - 65557 && u32(z, end) != 0x06054b50L) end--;
        if (end < 0 || u32(z, end) != 0x06054b50L) throw new IOException("Proje dosyası eksik veya bozuk");
        int count = u16(z, end + 10);
        if (count > 600) throw new IOException("Proje çok büyük");
        Map all = new Map();
        long total = 0;
        try {
            int at = (int) u32(z, end + 16);
            for (int i = 0; i < count; i++) {
                if (u32(z, at) != 0x02014b50L) break;
                int method = u16(z, at + 10), packed = (int) u32(z, at + 20), nameLength = u16(z, at + 28);
                long size = u32(z, at + 24);
                int local = (int) u32(z, at + 42);
                String name = new String(z, at + 46, nameLength, "UTF-8");
                at += 46 + nameLength + u16(z, at + 30) + u16(z, at + 32);
                if (name.endsWith("/")) continue;
                total += size;
                if (total > 160_000_000L) throw new IOException("Proje çok büyük");
                int from = local + 30 + u16(z, local + 26) + u16(z, local + 28);
                byte[] out;
                if (method == 0) out = java.util.Arrays.copyOfRange(z, from, from + packed);
                else if (method == 8) out = inflate(z, from, packed, (int) size);
                else continue;
                all.put(name.substring(name.lastIndexOf('/') + 1), out);
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException | NegativeArraySizeException | DataFormatException e) {
            throw new IOException("Proje dosyası eksik veya bozuk");
        }
        return all;
    }

    private static byte[] inflate(byte[] z, int from, int packed, int size) throws DataFormatException {
        Inflater inflater = new Inflater(true);
        try {
            inflater.setInput(z, from, packed);
            byte[] out = new byte[size];
            int done = 0;
            while (done < size) {
                int n = inflater.inflate(out, done, size - done);
                if (n == 0) throw new DataFormatException("short");
                done += n;
            }
            return out;
        } finally {
            inflater.end();
        }
    }

    private static int u16(byte[] b, int at) { return (b[at] & 255) | (b[at + 1] & 255) << 8; }

    private static long u32(byte[] b, int at) { return u16(b, at) | (long) u16(b, at + 2) << 16; }

    private static final class Map extends HashMap<String, byte[]> {}

    static Result read(InputStream in) throws Exception {
        Map files = entries(in);
        byte[] data = files.get("data.plab");
        if (data == null) throw new IOException("Bu bir PixelLab projesi değil (data.plab yok)");
        JSONObject d = new JSONObject(new String(data, "UTF-8"));
        Result r = new Result();
        Page p = r.page;
        float wide = (float) d.optDouble("bgWidth", 1080), tall = (float) d.optDouble("bgHeight", 1080);
        if (!(wide > 0 && tall > 0)) throw new IOException("Projede tuval boyutu yok");
        float down = Math.min(1, 4000 / Math.max(wide, tall));
        p.w = Math.max(16, Math.round(wide * down));
        p.h = Math.max(16, Math.round(tall * down));
        int ground = d.optInt("bgColor", -1);
        p.bg = (ground >>> 24) == 0 ? null : new int[]{ground};
        if (d.optInt("bgType") == 2) {
            int[] g = gradient(d.optString("bgGradientV2"));
            if (g != null) p.bg = g;
        }
        Bitmap back = picture(files, d.optJSONObject("bgPhotoSrc"));
        if (back != null) {
            Layer l = new Layer();
            l.image = back;
            float k = Math.max(p.w / (float) back.getWidth(), p.h / (float) back.getHeight());
            l.w = back.getWidth() * k;
            l.h = back.getHeight() * k;
            l.cx = p.w / 2f;
            l.cy = p.h / 2f;
            l.name = "Arka plan resmi";
            p.layers.add(l);
        }
        JSONObject all = d.optJSONObject("objectsBundle");
        JSONArray order = d.optJSONArray("objectsIds");
        if (all == null || order == null) return r;
        for (int i = 0; i < Math.min(300, order.length()); i++) {
            String key = order.optString(i);
            JSONObject o = all.optJSONObject(key);
            Layer l = null;
            if (o != null) {
                float unit = p.w / (float) Math.max(1, o.optDouble("shapeOldContainerWidth", 708));
                l = o.has("textTextString") ? words(files, o, unit) : shape(files, o, unit);
            }
            if (l == null) r.skipped++;
            else p.layers.add(l);
        }
        return r;
    }

    private static float number(JSONObject o, String key, float other) {
        double v = o.optDouble(key, other);
        return Double.isNaN(v) || Double.isInfinite(v) ? other : (float) v;
    }

    /** "v2;kind;points;colour/colour;stop/stop" */
    private static int[] gradient(String s) {
        String[] parts = s.split(";");
        if (parts.length < 4) return null;
        String[] colours = parts[3].split("/");
        try {
            int first = (int) Long.parseLong(colours[0].trim()), end = (int) Long.parseLong(colours[colours.length - 1].trim());
            return new int[]{first, end, 1};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String fileName(String path) { return path.substring(path.lastIndexOf('/') + 1); }

    private static Bitmap picture(Map files, JSONObject source) {
        if (source == null) return null;
        byte[] b = files.get(fileName(source.optString("imgSrcPath")));
        if (b == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2048) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(b, 0, b.length, o);
    }

    private static Layer shape(Map files, JSONObject o, float unit) {
        float w = number(o, "shapeWidth", 0) * unit, h = number(o, "shapeHeight", 0) * unit;
        if (!(w >= 1 && h >= 1)) return null;
        Layer l = new Layer();
        l.image = picture(files, o.optJSONObject("shapeImageSrc"));
        boolean over = o.optBoolean("shapeColorOverlayEnabled");
        int colour = o.optInt("shapeColorOverlayColor", 0xFF888888);
        if (l.image == null) l.fill = new int[]{colour};
        else if (over) {
            Bitmap tinted = Bitmap.createBitmap(l.image.getWidth(), l.image.getHeight(), Bitmap.Config.ARGB_8888);
            Paint paint = new Paint();
            paint.setColorFilter(new PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN));
            new Canvas(tinted).drawBitmap(l.image, 0, 0, paint);
            l.image = tinted;
        }
        l.w = w;
        l.h = h;
        l.cx = number(o, "shapeX", 0) * unit + w / 2;
        l.cy = number(o, "shapeY", 0) * unit + h / 2;
        l.angle = number(o, "shapeRotation", 0);
        l.opacity = Math.max(0, Math.min(100, o.optInt("shapeOpacity", 100)));
        l.visible = !o.optBoolean("objectHidden");
        l.locked = o.optBoolean("objectLocked");
        if (o.optBoolean("shapeStrokeEnabled")) {
            l.strokeWidth = Math.max(1, Math.round(number(o, "shapeStrokeWidth", 2) * unit));
            l.stroke = new int[]{o.optInt("shapeStrokeColor", 0xFF000000)};
        }
        if (o.optBoolean("shapeShadowEnabled")) {
            l.shadow = true;
            l.shadowColor = o.optInt("shapeShadowColor", 0xFF000000);
            l.blur = Math.round(number(o, "shapeShadowRadius", 10) * unit);
            l.dx = Math.round(number(o, "shapeShadowDx", 0) * unit);
            l.dy = Math.round(number(o, "shapeShadowDy", 0) * unit);
        }
        return l;
    }

    private static JSONObject first(JSONObject o, String key) {
        JSONObject all = o.optJSONObject(key);
        return all == null ? null : all.optJSONObject("interval1");
    }

    private static Layer words(Map files, JSONObject o, float unit) {
        Layer l = new Layer();
        l.shape = "text";
        l.text = o.optString("textTextString");
        if (l.text.isEmpty()) return null;
        l.bold = false;
        JSONObject colour = first(o, "textTextColor");
        l.fill = new int[]{colour == null ? 0xFFFFFFFF : colour.optInt("textsIntervalsColor", 0xFFFFFFFF)};
        if (o.optInt("textTextFillType", 1) == 2) {
            int[] g = gradient(o.optString("textTextGradientV2"));
            if (g != null) l.fill = g;
        }
        JSONObject font = first(o, "textTextFont");
        if (font != null) {
            String file = fileName(font.optString("textsIntervalsFont"));
            byte[] bytes = files.get(file);
            if (bytes != null && Fonts.keep("PixelLab " + file, bytes)) l.font = Fonts.key(Fonts.kept("PixelLab " + file, bytes));
        }
        int side = o.optInt("textAlignment", 8388659);
        l.align = side == 17 || side == 49 ? 1 : side == 53 || side == 8388661 ? 2 : 0;
        float size = number(o, "textTextSize", 32) * unit;
        Render.fit(l, Math.max(4, Math.min(2000, size)));
        float left = number(o, "shapeX", 0) * unit, box = number(o, "textMaxWidth", -1) * unit;
        if (box > 0 && l.align == 1) l.cx = left + box / 2;
        else if (box > 0 && l.align == 2) l.cx = left + box - l.w / 2;
        else l.cx = left + l.w / 2;
        l.cy = number(o, "shapeY", 0) * unit + l.h / 2;
        l.angle = number(o, "textRotation", 0);
        l.opacity = Math.max(0, Math.min(100, o.optInt("textOpacity", 100)));
        l.visible = !o.optBoolean("objectHidden");
        l.locked = o.optBoolean("objectLocked");
        if (o.optBoolean("textStrokeEnabled")) {
            l.strokeWidth = Math.max(1, Math.round(number(o, "textStrokeWidth", 4) * unit));
            l.stroke = new int[]{o.optInt("textStrokeColor", 0xFF000000)};
        }
        if (o.optBoolean("textOuterEnabled")) {
            l.shadow = true;
            l.shadowColor = o.optInt("textOuterColor", 0xFF000000);
            l.blur = Math.round(number(o, "textOuterRadius", 10) * unit);
            l.dx = Math.round(number(o, "textOuterDx", 0) * unit);
            l.dy = Math.round(number(o, "textOuterDy", 0) * unit);
        }
        if (o.optBoolean("textThreeDEnabled")) l.depth = Math.max(1, Math.min(60, Math.round(number(o, "textThreeDDepth", 25) * unit / 2)));
        if (o.optBoolean("textBgEnabled")) l.back = o.optInt("textBgColor", 0x80000000);
        return l;
    }
}
