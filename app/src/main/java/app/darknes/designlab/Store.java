package app.darknes.designlab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.IdentityHashMap;

/** Keeps the open canvases between launches. */
final class Store {
    static ArrayList<Page> load(Context c) { return load(c, "project"); }

    static ArrayList<Page> load(Context c, String folder) { return loadFrom(new File(c.getFilesDir(), folder)); }

    static ArrayList<Page> loadFrom(File dir) {
        ArrayList<Page> pages = read(dir);
        Theme.repaper(pages);
        return pages;
    }

    private static ArrayList<Page> read(File dir) {
        ArrayList<Page> pages = new ArrayList<>();
        try {
            JSONArray all = new JSONArray(new String(Files.readAllBytes(new File(dir, "project.json").toPath()),
                    StandardCharsets.UTF_8));
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.getJSONObject(i);
                Page p = new Page();
                p.bg = o.has("bg") ? ints(o.getJSONArray("bg")) : null;
                p.w = o.optInt("w", Page.SIZE);
                p.h = o.optInt("h", Page.SIZE);
                p.name = o.optString("name");
                JSONArray layers = o.getJSONArray("layers");
                for (int j = 0; j < layers.length(); j++) {
                    JSONObject x = layers.getJSONObject(j);
                    Layer l = new Layer();
                    l.shape = x.getString("shape"); l.text = x.getString("text"); l.font = x.getString("font");
                    l.cx = (float) x.getDouble("cx"); l.cy = (float) x.getDouble("cy");
                    l.w = (float) x.getDouble("w"); l.h = (float) x.getDouble("h");
                    l.angle = (float) x.getDouble("angle");
                    l.radius = x.getInt("radius"); l.fillAlpha = x.optInt("fillAlpha", 100); l.strokeBlur = x.optInt("strokeBlur"); l.strokeBlurKind = x.optInt("strokeBlurKind"); l.strokeCorners = x.optInt("strokeCorners"); l.opacity = x.getInt("opacity"); l.depth = x.getInt("depth");
                    l.fill = ints(x.getJSONArray("fill")); l.stroke = ints(x.getJSONArray("stroke"));
                    l.strokeWidth = x.getInt("strokeWidth"); l.shadow = x.getBoolean("shadow");
                    l.visible = x.getBoolean("visible"); l.locked = x.getBoolean("locked");
                    l.bold = x.getBoolean("bold"); l.reflection = x.getBoolean("reflection");
                    l.shadowClear = x.optInt("shadowClear", 30); l.shadowColor = x.getInt("shadowColor"); l.blur = x.getInt("blur");
                    l.dx = x.getInt("dx"); l.dy = x.getInt("dy");
                    l.thick = x.optInt("thick", 14); l.cells = x.optInt("cells", 5);
                    l.glow = x.optInt("glow"); l.glowColor = x.optInt("glowColor", 0xFFFFE066); l.glowPower = x.optInt("glowPower", 2);
                    l.anim = x.optInt("anim"); l.animSpeed = x.optInt("animSpeed", 2); l.padL = x.optInt("padL"); l.padT = x.optInt("padT"); l.padR = x.optInt("padR"); l.padB = x.optInt("padB");
                    l.mask = x.optString("mask"); l.maskOut = x.optBoolean("maskOut"); l.maskSize = x.optInt("maskSize", 100);
                    l.erased = x.optString("erased"); l.mesh = x.optString("mesh"); l.fold = x.optInt("fold");
                    l.foldShift = x.optInt("foldShift", 25); l.foldShade = x.optInt("foldShade", 45); l.foldNotch = x.optInt("foldNotch"); l.foldHeight = x.optInt("foldHeight", 100); l.foldAngle = x.optInt("foldAngle");
                    l.warp = x.optInt("warp"); l.bend = x.optInt("bend", 50); l.group = x.optInt("group");
                    l.track = x.optInt("track"); l.leading = x.optInt("leading", 115); l.align = x.optInt("align"); l.slant = x.optInt("slant"); l.wrap = x.optInt("wrap");
                    l.justify = x.optBoolean("justify"); l.vertical = x.optBoolean("vertical"); l.underline = x.optBoolean("underline");
                    l.keyX = x.optInt("keyX"); l.keyY = x.optInt("keyY"); l.skewY = x.optInt("skewY"); l.rotX = x.optInt("rotX"); l.rotY = x.optInt("rotY");
                    l.echo = x.optString("echo"); l.soft = x.optInt("soft"); l.drop3d = x.optInt("drop3d"); l.drop3dAngle = x.optInt("drop3dAngle", 45);
                    l.back = x.optInt("back"); l.backRound = x.optInt("backRound", 20);
                    l.mirrorGap = x.optInt("mirrorGap", 4); l.mirrorAlpha = x.optInt("mirrorAlpha", 55); l.mirrorLength = x.optInt("mirrorLength", 60);
                    l.blend = x.optString("blend", "Normal"); l.inner = x.optInt("inner");
                    l.bevel = x.optInt("bevel"); l.light = x.optInt("light", 135);
                    l.glyphs = x.optString("glyphs"); l.fontName = x.optString("fontName"); l.outline = x.optString("outline"); l.strokeStyle = x.optInt("strokeStyle"); l.strokeAlpha = x.optInt("strokeAlpha", 100); l.strokeSharp = x.optBoolean("strokeSharp");
                    l.strokePos = x.optInt("strokePos"); l.strokeShape = x.optInt("strokeShape");
                    if (x.has("image")) {
                        l.image = BitmapFactory.decodeFile(new File(dir, new File(x.getString("image")).getName()).getPath());
                        if (l.image == null) continue;
                    }
                    l.device = x.optString("device");
                    l.name = x.optString("name"); l.clip = x.optBoolean("clip"); l.backdrop = x.optBoolean("backdrop");
                    l.screenZoom = (float) x.optDouble("screenZoom", 1);
                    l.screenX = (float) x.optDouble("screenX", 0);
                    l.screenWide = (float) x.optDouble("screenWide", 1);
                    l.screenTall = (float) x.optDouble("screenTall", 1);
                    l.screenY = (float) x.optDouble("screenY", 0);
                    if (x.has("screen")) l.screen = BitmapFactory.decodeFile(new File(dir, new File(x.getString("screen")).getName()).getPath());
                    l.side = x.optInt("side");
                    l.spans = x.optString("spans"); l.wave = x.optInt("wave"); l.tilt = x.optInt("tilt"); l.innerOn = x.optBoolean("innerOn");
                    l.innerColor = x.optInt("innerColor", 0xFF06224A); l.innerBlur = x.optInt("innerBlur", 6); l.innerX = x.optInt("innerX", 4);
                    l.innerY = x.optInt("innerY", 6); l.innerAlpha = x.optInt("innerAlpha", 80);
                    l.stroke2Width = x.optInt("stroke2Width"); l.stroke3Width = x.optInt("stroke3Width");
                    if (x.has("stroke2")) l.stroke2 = ints(x.getJSONArray("stroke2"));
                    if (x.has("stroke3")) l.stroke3 = ints(x.getJSONArray("stroke3"));
                    p.layers.add(l);
                }
                pages.add(p);
            }
        } catch (Exception e) {
            pages.clear(); // nothing saved yet, or unreadable
        }
        return pages;
    }

    static void save(Context c, ArrayList<Page> pages) { save(c, pages, "project"); }

    static void save(Context c, ArrayList<Page> pages, String folder) { saveTo(new File(c.getFilesDir(), folder), pages); }

    static void saveTo(File dir, ArrayList<Page> pages) {
        try {
            dir.mkdirs();
            IdentityHashMap<Bitmap, String> names = new IdentityHashMap<>();
            JSONArray all = new JSONArray();
            long stamp = System.currentTimeMillis();
            for (Page p : pages) {
                JSONObject o = new JSONObject();
                o.put("w", p.w).put("h", p.h).put("name", p.name);
                if (p.bg != null) o.put("bg", array(p.bg));
                JSONArray layers = new JSONArray();
                for (Layer l : p.layers) {
                    JSONObject x = new JSONObject();
                    x.put("name", l.name).put("clip", l.clip).put("backdrop", l.backdrop).put("shape", l.shape).put("text", l.text).put("font", l.font)
                            .put("cx", l.cx).put("cy", l.cy).put("w", l.w).put("h", l.h).put("angle", l.angle)
                            .put("radius", l.radius).put("fillAlpha", l.fillAlpha).put("strokeBlur", l.strokeBlur).put("strokeBlurKind", l.strokeBlurKind).put("strokeCorners", l.strokeCorners).put("opacity", l.opacity).put("depth", l.depth)
                            .put("fill", array(l.fill)).put("stroke", array(l.stroke))
                            .put("strokeWidth", l.strokeWidth).put("shadow", l.shadow)
                            .put("visible", l.visible).put("locked", l.locked)
                            .put("bold", l.bold).put("reflection", l.reflection)
                            .put("shadowColor", l.shadowColor).put("shadowClear", l.shadowClear).put("blur", l.blur).put("dx", l.dx).put("dy", l.dy)
                            .put("glyphs", l.glyphs).put("fontName", l.fontName).put("outline", l.outline).put("strokeStyle", l.strokeStyle).put("strokePos", l.strokePos).put("strokeShape", l.strokeShape).put("strokeAlpha", l.strokeAlpha).put("strokeSharp", l.strokeSharp).put("blend", l.blend).put("inner", l.inner).put("bevel", l.bevel).put("light", l.light);
                    x.put("side", l.side);
                    x.put("spans", l.spans).put("wave", l.wave).put("tilt", l.tilt).put("innerOn", l.innerOn).put("innerColor", l.innerColor)
                            .put("innerBlur", l.innerBlur).put("innerX", l.innerX).put("innerY", l.innerY).put("innerAlpha", l.innerAlpha)
                            .put("stroke2Width", l.stroke2Width).put("stroke3Width", l.stroke3Width).put("stroke2", array(l.stroke2)).put("stroke3", array(l.stroke3));
                    x.put("thick", l.thick).put("cells", l.cells).put("glow", l.glow).put("glowColor", l.glowColor).put("glowPower", l.glowPower);
                    x.put("padL", l.padL).put("padT", l.padT).put("padR", l.padR).put("padB", l.padB).put("mask", l.mask)
                            .put("maskOut", l.maskOut).put("maskSize", l.maskSize).put("erased", l.erased).put("mesh", l.mesh)
                            .put("fold", l.fold).put("foldShift", l.foldShift).put("foldShade", l.foldShade).put("foldNotch", l.foldNotch).put("foldHeight", l.foldHeight).put("foldAngle", l.foldAngle);
                    x.put("anim", l.anim).put("animSpeed", l.animSpeed).put("warp", l.warp).put("bend", l.bend).put("group", l.group);
                    x.put("track", l.track).put("leading", l.leading).put("align", l.align).put("slant", l.slant).put("wrap", l.wrap);
                    x.put("justify", l.justify).put("vertical", l.vertical).put("underline", l.underline).put("keyX", l.keyX).put("keyY", l.keyY)
                            .put("skewY", l.skewY).put("rotX", l.rotX).put("rotY", l.rotY).put("soft", l.soft).put("drop3d", l.drop3d)
                            .put("echo", l.echo).put("drop3dAngle", l.drop3dAngle).put("back", l.back).put("backRound", l.backRound)
                            .put("mirrorGap", l.mirrorGap).put("mirrorAlpha", l.mirrorAlpha).put("mirrorLength", l.mirrorLength);
                    if (l.image != null) {
                        String name = names.get(l.image);
                        if (name == null) {
                            name = stamp + "_" + names.size() + ".png";
                            try (FileOutputStream out = new FileOutputStream(new File(dir, name))) {
                                l.image.compress(Bitmap.CompressFormat.PNG, 100, out);
                            }
                            names.put(l.image, name);
                        }
                        x.put("image", name);
                    }
                    if (!l.device.isEmpty())
                        x.put("device", l.device).put("screenZoom", l.screenZoom).put("screenWide", l.screenWide).put("screenTall", l.screenTall).put("screenX", l.screenX).put("screenY", l.screenY);
                    if (l.screen != null) {
                        String name = names.get(l.screen);
                        if (name == null) {
                            name = stamp + "_" + names.size() + ".png";
                            try (FileOutputStream out = new FileOutputStream(new File(dir, name))) {
                                l.screen.compress(Bitmap.CompressFormat.PNG, 100, out);
                            }
                            names.put(l.screen, name);
                        }
                        x.put("screen", name);
                    }
                    layers.put(x);
                }
                all.put(o.put("layers", layers));
            }
            File tmp = new File(dir, "project.tmp");
            Files.write(tmp.toPath(), all.toString().getBytes(StandardCharsets.UTF_8));
            if (!tmp.renameTo(new File(dir, "project.json"))) return;
            File[] old = dir.listFiles((d, n) -> n.endsWith(".png") && !n.startsWith(stamp + "_"));
            if (old != null) for (File f : old) f.delete();
        } catch (Exception e) {
            android.util.Log.e("DesignLab", "save failed", e);
        }
    }

    private static JSONArray array(int[] v) {
        JSONArray a = new JSONArray();
        for (int i : v) a.put(i);
        return a;
    }

    private static int[] ints(JSONArray a) throws Exception {
        int[] v = new int[a.length()];
        for (int i = 0; i < v.length; i++) v[i] = a.getInt(i);
        return v;
    }
}
