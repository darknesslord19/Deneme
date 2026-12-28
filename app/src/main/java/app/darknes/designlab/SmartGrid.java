package app.darknes.designlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import java.util.ArrayList;
import java.util.List;

/** Guides, the grid, snapping and the distances: the settings, the sums and the drawing. */
final class SmartGrid {
    private SmartGrid() {}

    static final String[] COMPOSITIONS = {"Yok", "Üçte birler", "Phi ızgarası", "Çaprazlar", "Altın üçgenler", "Altın sarmal"};
    static final String[] LAYOUTS = {"Orta", "Üçte birler", "Çeyrekler", "Altın oran", "Kenar boşlukları", "Beşte birler", "Altıda birler", "Güvenli alan"};
    static final int[] COLORS = {0xFFF01391, 0xFFE53238, 0xFFF59608, 0xFFFDE943, 0xFF55C255, 0xFF12CFCF, 0xFF3B82F6, 0xFF7C3AED, 0xFFFFFFFF, 0xFF212121};

    private static SharedPreferences p;
    static void load(Context c) { if (p == null) p = c.getApplicationContext().getSharedPreferences("grid", 0); }

    static boolean on(String key) { return p.getBoolean(key, !key.equals("diagonal")); }
    static void set(String key, boolean v) { p.edit().putBoolean(key, v).apply(); }
    static int num(String key) {
        int usual = key.equals("strength") ? 5 : key.equals("cell") ? 50 : key.equals("columns") ? 4 : key.equals("gutter") ? 20
                : key.equals("margin") ? 40 : key.equals("thick") ? 12 : key.equals("textSize") ? 105 : key.equals("line") ? 1
                : key.equals("guideColor") ? COLORS[0] : key.equals("distanceColor") ? COLORS[6] : key.equals("gridColor") ? COLORS[8] : 0;
        return p.getInt(key, usual);
    }
    static void set(String key, int v) { p.edit().putInt(key, v).apply(); }
    static void reset() { p.edit().clear().apply(); }

    // ---------- guides: "x:fraction:pixels" ----------

    private static final String QUARTERS = "x:.25:-5,x:.25:5,x:.5:-5,x:.5:5,x:.75:-5,x:.75:5,y:.25:-5,y:.25:5,y:.5:-5,y:.5:5,y:.75:-5,y:.75:5";

    static List<Float> guides(boolean across, float full) {
        List<Float> out = new ArrayList<>();
        for (String one : p.getString("guides", QUARTERS).split(",")) {
            String[] part = one.split(":");
            if (part.length == 3 && part[0].equals(across ? "x" : "y")) out.add(Float.parseFloat(part[1]) * full + Float.parseFloat(part[2]));
        }
        return out;
    }

    static void margins(int pixels) {
        StringBuilder s = new StringBuilder();
        for (String axis : new String[]{"x", "y"}) {
            add(s, axis, 0, pixels);
            add(s, axis, 1, -pixels);
        }
        p.edit().putString("guides", s.toString()).putInt("mode", 0).apply();
    }

    static void clearGuides() { p.edit().putString("guides", "").apply(); }

    private static void add(StringBuilder s, String axis, double fraction, int pixels) {
        if (s.length() > 0) s.append(',');
        s.append(axis).append(':').append((float) fraction).append(':').append(pixels);
    }

    static void layout(int which) {
        StringBuilder s = new StringBuilder();
        for (String axis : new String[]{"x", "y"}) {
            if (which == 0) add(s, axis, .5, 0);
            else if (which == 3) { add(s, axis, .382, 0); add(s, axis, .618, 0); }
            else if (which == 4) { add(s, axis, 0, num("margin")); add(s, axis, 1, -num("margin")); }
            else if (which == 7) { add(s, axis, .05, 0); add(s, axis, .95, 0); }
            else {
                int parts = which == 1 ? 3 : which == 2 ? 4 : which == 5 ? 5 : 6;
                for (int i = 1; i < parts; i++) add(s, axis, (double) i / parts, 0);
            }
        }
        p.edit().putString("guides", s.toString()).apply();
    }

    /** Columns and rows with a margin on every side and a gutter between them. */
    static void columns(int width, int height) {
        StringBuilder s = new StringBuilder();
        int margin = num("margin"), gutter = num("gutter");
        for (String axis : new String[]{"x", "y"}) {
            int full = axis.equals("x") ? width : height, count = num(axis.equals("x") ? "columns" : "rows");
            if (count < 1) continue;
            float cell = (full - 2f * margin - (count - 1f) * gutter) / count;
            if (cell <= 0) continue;
            for (int i = 0; i < count; i++) {
                float start = margin + i * (cell + gutter);
                add(s, axis, 0, Math.round(start));
                add(s, axis, 0, Math.round(start + cell));
            }
        }
        p.edit().putString("guides", s.toString()).apply();
    }

    // ---------- snapping ----------

    static final class Box {
        float cx, cy, w, h;
        Box(float cx, float cy, float w, float h) { this.cx = cx; this.cy = cy; this.w = w; this.h = h; }
        float l() { return cx - w / 2; }
        float r() { return cx + w / 2; }
        float t() { return cy - h / 2; }
        float b() { return cy + h / 2; }
    }

    static final class Result {
        float cx, cy;
        final List<Float> xs = new ArrayList<>(), ys = new ArrayList<>();
        final List<float[]> slants = new ArrayList<>();          // two points
        final List<float[]> gaps = new ArrayList<>();            // x1, y1, x2, y2, length, 1 when it equals another
    }

    private static List<Float> targets(boolean across, float full, List<Box> others, boolean shown) {
        List<Float> t = new ArrayList<>();
        if (on("canvas")) { t.add(0f); t.add(full / 2); t.add(full); }
        if (on("layers"))
            for (Box o : others) {
                t.add(across ? o.l() : o.t());
                t.add(across ? o.cx : o.cy);
                t.add(across ? o.r() : o.b());
            }
        if (shown) {
            if (p.getInt("mode", 0) == 0) t.addAll(guides(across, full));
            else for (float v = num("cell"); v < full; v += Math.max(10, num("cell"))) t.add(v);
        }
        return t;
    }

    private static float[] nearest(float centre, float size, List<Float> targets, float reach) {
        float best = reach, out = centre, line = Float.NaN;
        for (float target : targets)
            for (float part : new float[]{-size / 2, 0, size / 2}) {
                float off = Math.abs(centre + part - target);
                if (off < best) { best = off; out = target - part; line = target; }
            }
        return new float[]{out, line, best};
    }

    /** A centre that leaves the same room on both sides, or the same room the neighbours already leave. */
    private static float spaced(Box m, List<Box> others, boolean across, float reach) {
        float size = across ? m.w : m.h, centre = across ? m.cx : m.cy, best = reach, out = Float.NaN;
        List<Float> places = new ArrayList<>();
        for (Box a : others)
            for (Box b : others) {
                if (a == b) continue;
                float aEnd = across ? a.r() : a.b(), bStart = across ? b.l() : b.t(), bEnd = across ? b.r() : b.b(), aStart = across ? a.l() : a.t();
                float gap = bStart - aEnd;
                if (gap <= 0) continue;
                if (gap > size) places.add((aEnd + bStart) / 2);
                places.add(bEnd + gap + size / 2);
                places.add(aStart - gap - size / 2);
            }
        for (float place : places)
            if (Math.abs(place - centre) < best) { best = Math.abs(place - centre); out = place; }
        return out;
    }

    static Result snap(Box m, List<Box> others, float width, float height, float reach, boolean shown) {
        Result out = new Result();
        out.cx = m.cx;
        out.cy = m.cy;
        boolean smart = on("smart") && num("strength") > 0;
        boolean heldX = false, heldY = false;
        if (smart) {
            float[] x = nearest(m.cx, m.w, targets(true, width, others, shown), reach);
            float[] y = nearest(m.cy, m.h, targets(false, height, others, shown), reach);
            if (!Float.isNaN(x[1])) { out.cx = x[0]; out.xs.add(x[1]); heldX = true; }
            if (!Float.isNaN(y[1])) { out.cy = y[0]; out.ys.add(y[1]); heldY = true; }
            if (on("equal")) {
                float ex = spaced(m, others, true, reach), ey = spaced(m, others, false, reach);
                if (!Float.isNaN(ex) && (!heldX || Math.abs(ex - m.cx) <= x[2])) { out.cx = ex; out.xs.clear(); heldX = true; }
                if (!Float.isNaN(ey) && (!heldY || Math.abs(ey - m.cy) <= y[2])) { out.cy = ey; out.ys.clear(); heldY = true; }
            }
            if (on("diagonal") && !heldX && !heldY) {
                List<float[]> anchors = new ArrayList<>();
                anchors.add(new float[]{0, 0});
                anchors.add(new float[]{width, 0});
                anchors.add(new float[]{0, height});
                anchors.add(new float[]{width, height});
                for (Box o : others) anchors.add(new float[]{o.cx, o.cy});
                float best = reach;
                for (float[] a : anchors)
                    for (int slope = -1; slope <= 1; slope += 2) {
                        float dx = m.cx - a[0], dy = m.cy - a[1], along = (dx + slope * dy) / 2;
                        float px = a[0] + along, py = a[1] + slope * along, off = (float) Math.hypot(px - m.cx, py - m.cy);
                        if (off < best) {
                            best = off;
                            out.cx = px;
                            out.cy = py;
                            out.slants.clear();
                            out.slants.add(new float[]{a[0], a[1], px, py});
                        }
                    }
            }
        }
        if (on("distances")) gaps(new Box(out.cx, out.cy, m.w, m.h), others, width, height, out);
        return out;
    }

    private static void gaps(Box m, List<Box> others, float width, float height, Result out) {
        if (others.isEmpty()) {                                    // nothing around: the room to the canvas edges
            gap(out, 0, m.cy, m.l(), m.cy);
            gap(out, m.r(), m.cy, width, m.cy);
            gap(out, m.cx, 0, m.cx, m.t());
            gap(out, m.cx, m.b(), m.cx, height);
            return;
        }
        Box left = null, right = null, up = null, down = null;
        for (Box o : others) {
            boolean beside = o.b() > m.t() - m.h && o.t() < m.b() + m.h, over = o.r() > m.l() && o.l() < m.r();
            if (beside && o.r() <= m.l() + .5f && (left == null || o.r() > left.r())) left = o;
            if (beside && o.l() >= m.r() - .5f && (right == null || o.l() < right.l())) right = o;
            if (over && o.b() <= m.t() + .5f && (up == null || o.b() > up.b())) up = o;
            if (over && o.t() >= m.b() - .5f && (down == null || o.t() < down.t())) down = o;
        }
        if (left != null) gap(out, left.r(), m.cy, m.l(), m.cy);
        if (right != null) gap(out, m.r(), m.cy, right.l(), m.cy);
        if (up != null) gap(out, m.cx, up.b(), m.cx, m.t());
        if (down != null) gap(out, m.cx, m.b(), m.cx, down.t());
        for (float[] a : out.gaps)
            for (float[] b : out.gaps)
                if (a != b && (a[1] == a[3]) == (b[1] == b[3]) && Math.abs(a[4] - b[4]) < 1) a[5] = 1;
    }

    private static void gap(Result out, float x1, float y1, float x2, float y2) {
        float length = Math.abs(x2 - x1) + Math.abs(y2 - y1);
        if (length >= 1 && (x2 > x1 || y2 > y1)) out.gaps.add(new float[]{x1, y1, x2, y2, length, 0});
    }

    // ---------- drawing, in screen pixels: the page starts at (left, top) and is scaled ----------

    private static Paint stroke(int color, float width, int style, float d) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width * d);
        if (style == 1) paint.setPathEffect(new DashPathEffect(new float[]{5 * d, 4 * d}, 0));
        if (style == 2) {
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setPathEffect(new DashPathEffect(new float[]{.1f, 4 * d}, 0));
        }
        return paint;
    }

    private static void line(Canvas c, float x1, float y1, float x2, float y2, Paint paint) {
        Path path = new Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        c.drawPath(path, paint);
    }

    /** The grid or the guides, and the composition lines, under the handles. */
    static void overlay(Canvas c, float left, float top, float scale, float w, float h, float d) {
        float wide = w * scale, tall = h * scale;
        c.save();
        c.clipRect(left, top, left + wide, top + tall);
        int gridColor = num("gridColor"), faint = gridColor & 0x00FFFFFF | 0x99000000;
        if (p.getInt("mode", 0) == 1) {
            float step = Math.max(10, num("cell")) * scale;
            while (step < 6 * d) step *= 2;
            int style = num("gridStyle");
            Paint under = stroke(0x22000000, style == 1 ? 3 : 1.6f, 0, d), over = stroke(faint, style == 1 ? 2 : .8f, 0, d);
            under.setStrokeCap(Paint.Cap.ROUND);
            over.setStrokeCap(Paint.Cap.ROUND);
            for (Paint paint : new Paint[]{under, over}) {
                if (style == 1) {
                    for (float x = step; x < wide; x += step)
                        for (float y = step; y < tall; y += step) c.drawPoint(left + x, top + y, paint);
                } else if (style == 2) {
                    float rise = (float) Math.tan(Math.PI / 6);
                    for (float x = step; x < wide; x += step) c.drawLine(left + x, top, left + x, top + tall, paint);
                    for (float y = -wide * rise; y < tall + wide * rise; y += step) {
                        c.drawLine(left, top + y, left + wide, top + y + wide * rise, paint);
                        c.drawLine(left, top + y, left + wide, top + y - wide * rise, paint);
                    }
                } else {
                    for (float x = step; x < wide; x += step) c.drawLine(left + x, top, left + x, top + tall, paint);
                    for (float y = step; y < tall; y += step) c.drawLine(left, top + y, left + wide, top + y, paint);
                }
            }
        } else {
            Paint paint = stroke(0x66505A66, num("thick") / 12f, num("line"), d);
            for (float x : guides(true, w)) line(c, left + x * scale, top, left + x * scale, top + tall, paint);
            for (float y : guides(false, h)) line(c, left, top + y * scale, left + wide, top + y * scale, paint);
        }
        int base = num("baseline");
        if (base > 0) {
            Paint paint = stroke(0x553B82F6, .7f, 0, d);
            for (float y = base; y < h; y += Math.max(4, base)) c.drawLine(left, top + y * scale, left + wide, top + y * scale, paint);
        }
        composition(c, left, top, wide, tall, num("composition"), stroke(num("guideColor") & 0x00FFFFFF | 0xB0000000, num("thick") / 10f, 0, d));
        c.restore();
    }

    private static void composition(Canvas c, float left, float top, float wide, float tall, int kind, Paint paint) {
        float right = left + wide, bottom = top + tall;
        if (kind == 1 || kind == 2)
            for (float f : kind == 1 ? new float[]{1 / 3f, 2 / 3f} : new float[]{.382f, .618f}) {
                c.drawLine(left + wide * f, top, left + wide * f, bottom, paint);
                c.drawLine(left, top + tall * f, right, top + tall * f, paint);
            }
        else if (kind == 3) {
            c.drawLine(left, top, right, bottom, paint);
            c.drawLine(right, top, left, bottom, paint);
        } else if (kind == 4) {
            float k = tall * tall / (wide * wide + tall * tall);
            c.drawLine(left, bottom, right, top, paint);
            c.drawLine(left, top, left + wide * k, bottom - tall * k, paint);
            c.drawLine(right, bottom, right - wide * k, top + tall * k, paint);
        } else if (kind == 5) {
            RectF room = new RectF(left, top, right, bottom);
            for (int i = 0; i < 9; i++) {
                float cut = .618f;
                RectF square = new RectF(room), oval;
                switch (i % 4) {
                    case 0: square.right = room.left + room.width() * cut; room.left = square.right;
                        oval = new RectF(square.left, square.top, square.right + square.width(), square.bottom + square.height());
                        c.drawArc(oval, 180, 90, false, paint); break;
                    case 1: square.bottom = room.top + room.height() * cut; room.top = square.bottom;
                        oval = new RectF(square.left - square.width(), square.top, square.right, square.bottom + square.height());
                        c.drawArc(oval, 270, 90, false, paint); break;
                    case 2: square.left = room.right - room.width() * cut; room.right = square.left;
                        oval = new RectF(square.left - square.width(), square.top - square.height(), square.right, square.bottom);
                        c.drawArc(oval, 0, 90, false, paint); break;
                    default: square.top = room.bottom - room.height() * cut; room.bottom = square.top;
                        oval = new RectF(square.left, square.top - square.height(), square.right + square.width(), square.bottom);
                        c.drawArc(oval, 90, 90, false, paint);
                }
            }
        }
    }

    /** What the snapping found while a layer moves. */
    static void result(Canvas c, Result r, float left, float top, float scale, float w, float h, float d) {
        if (r == null) return;
        Paint guide = stroke(num("guideColor"), num("thick") / 10f, num("line"), d);
        for (float x : r.xs) line(c, left + x * scale, top, left + x * scale, top + h * scale, guide);
        for (float y : r.ys) line(c, left, top + y * scale, left + w * scale, top + y * scale, guide);
        for (float[] s : r.slants) {
            float dx = s[2] - s[0], dy = s[3] - s[1];
            line(c, left + s[0] * scale, top + s[1] * scale, left + (s[2] + dx * .3f) * scale, top + (s[3] + dy * .3f) * scale, guide);
        }
        float size = num("textSize") / 10f * d;
        Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG), solid = new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(Color.WHITE);
        ink.setTextSize(size);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextAlign(Paint.Align.CENTER);
        for (float[] g : r.gaps) {
            if (g[5] != 1) continue;                 // only equal spacing between layers; edge room is drawn by the editor
            boolean equal = true, across = g[1] == g[3];
            int color = equal ? num("guideColor") : num("distanceColor");
            Paint paint = stroke(color, 1.2f, 0, d);
            float x1 = left + g[0] * scale, y1 = top + g[1] * scale, x2 = left + g[2] * scale, y2 = top + g[3] * scale, tick = 4 * d;
            c.drawLine(x1, y1, x2, y2, paint);
            c.drawLine(x1 - (across ? 0 : tick), y1 - (across ? tick : 0), x1 + (across ? 0 : tick), y1 + (across ? tick : 0), paint);
            c.drawLine(x2 - (across ? 0 : tick), y2 - (across ? tick : 0), x2 + (across ? 0 : tick), y2 + (across ? tick : 0), paint);
            String words = equal ? "=" : Math.round(g[4]) + " px";
            float half = ink.measureText(words) / 2 + 4 * d, mx = (x1 + x2) / 2, my = (y1 + y2) / 2 - (across ? size * .9f + 3 * d : 0);
            solid.setColor(color);
            ink.setColor(color == Color.WHITE || color == 0xFFFDE943 ? Color.BLACK : Color.WHITE);
            c.drawRoundRect(mx - half, my - size * .75f, mx + half, my + size * .75f, 4 * d, 4 * d, solid);
            c.drawText(words, mx, my + size * .36f, ink);
        }
    }
}
