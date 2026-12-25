package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;
import java.util.ArrayDeque;
import java.util.ArrayList;

/** Redraw the letters of a text: points, push, grow and shrink on the outline. */
final class LetterScreen {
    private static final String[] MODES = {"Noktalar", "İt", "Şişir", "Daralt"};
    private static final String[] ICONS = {"bezier", "liquify", "plus", "minus"};
    private static final String[] LINE_NAMES = {"Üst", "Büyük harf", "Küçük harf", "Taban", "Alt"};
    private static String clipboard = "";

    private final MainActivity a;
    private final Layer layer;
    private final Screen s;
    private final ArrayList<Integer> places = new ArrayList<>();    // where each editable character sits in the text
    private final float[] guides = new float[5];
    private final JSONObject set;
    private final View canvas;
    private int place, mode, brush = 60;
    private boolean onlyThis, snap = true, points = true;
    private ArrayList<ArrayList<float[]>> shape;
    private final ArrayDeque<String[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private int contour = -1, node = -1, part;                      // part: 0 node, 1 in, 2 out, 3 segment
    private float t, scale = 1, ox, oy, zoom = 1, panX, panY, span, midX, midY, lx, ly, downX, downY, snapX = Float.NaN, snapY = Float.NaN;
    private boolean pinching, moved;
    private String beforeStroke;
    private LinearLayout modes, letters, extra;

    static void open(MainActivity a, Layer l) {
        if (l.text.replaceAll("\\s", "").isEmpty()) return;
        new LetterScreen(a, l);
    }

    private LetterScreen(MainActivity a, Layer l) {
        this.a = a;
        layer = l;
        set = Glyphs.of(l.glyphs);
        for (int i = 0; i < l.text.length(); i++)
            if (!Character.isWhitespace(l.text.charAt(i)) && !Character.isSurrogate(l.text.charAt(i))) places.add(i);
        s = new Screen(a, "text", "Harfleri Yeniden Çiz");
        s.headButton("undo", () -> history(undo, redo));
        s.headButton("redo", () -> history(redo, undo));
        Paint p = Render.textPaint(l);
        p.setTextSize(100 * Glyphs.UNIT);
        Rect caps = new Rect(), small = new Rect();
        p.getTextBounds("H", 0, 1, caps);
        p.getTextBounds("x", 0, 1, small);
        Paint.FontMetrics m = p.getFontMetrics();
        guides[0] = m.ascent; guides[1] = caps.top; guides[2] = small.top; guides[3] = 0; guides[4] = m.descent;

        canvas = new View(a) {
            @Override protected void onDraw(Canvas c) { paintLetter(c); }
            @Override public boolean onTouchEvent(MotionEvent e) {
                getParent().requestDisallowInterceptTouchEvent(true);
                touch(e);
                invalidate();
                return true;
            }
        };
        s.work.addView(canvas);
        LinearLayout corner = s.column();
        corner.addView(Ui.round(a, "resize", 36, Ui.CHIP, v -> { zoom = 1; panX = panY = 0; canvas.invalidate(); }));
        corner.addView(Ui.round(a, "eye", 36, Ui.CHIP, v -> { points = !points; canvas.invalidate(); }));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP | android.view.Gravity.END);
        lp.setMargins(0, s.dp(8), s.dp(8), 0);
        s.work.addView(corner, lp);

        modes = s.row();
        extra = s.column();
        letters = s.row();
        HorizontalScrollView h1 = new HorizontalScrollView(a), h2 = new HorizontalScrollView(a);
        h1.setHorizontalScrollBarEnabled(false);
        h2.setHorizontalScrollBarEnabled(false);
        h1.addView(modes);
        h2.addView(letters);
        s.controls.addView(h1);
        s.controls.addView(extra);
        s.controls.addView(h2);
        s.done = this::keep;
        load(0);
        fillModes();
        s.show();
    }

    private String ch() { return String.valueOf(layer.text.charAt(places.get(place))); }

    private void load(int which) {
        place = which;
        int at = places.get(which);
        String key = Glyphs.key(set, at, ch());
        onlyThis = key != null && key.startsWith("i:");
        shape = key != null ? Shape2.read(set.optString(key)) : Glyphs.trace(Render.textPaint(layer), ch());
        contour = node = -1;
        zoom = 1;
        panX = panY = 0;
        fillLetters();
        canvas.invalidate();
    }

    /** Writes the letter on screen into the set. */
    private void store() {
        try {
            int at = places.get(place);
            if (onlyThis) set.put("i:" + at, Shape2.write(shape));
            else {
                set.remove("i:" + at);
                set.put("c:" + ch(), Shape2.write(shape));
            }
        } catch (Exception e) {
            a.toast("Kaydedilemedi");
        }
        fillLetters();
        canvas.invalidate();
    }

    private void remember(String before) {
        undo.push(new String[]{String.valueOf(place), before});
        if (undo.size() > 60) undo.removeLast();
        redo.clear();
    }

    private void history(ArrayDeque<String[]> from, ArrayDeque<String[]> to) {
        if (from.isEmpty()) return;
        String[] step = from.pop();
        if (Integer.parseInt(step[0]) != place) load(Integer.parseInt(step[0]));
        to.push(new String[]{step[0], Shape2.write(shape)});
        shape = Shape2.read(step[1]);
        contour = node = -1;
        store();
        fillModes();
    }

    private void change(Runnable edit) {
        String before = Shape2.write(shape);
        edit.run();
        remember(before);
        store();
        fillModes();
    }

    private TextView chip(LinearLayout row, String label, boolean on, Runnable action) {
        TextView t = s.button(label, false, action);
        t.setTextSize(13);
        if (on) t.setBackground(Ui.round(a, Ui.LIGHT, 20));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(0, s.dp(3), s.dp(6), s.dp(3));
        row.addView(t, p);
        return t;
    }

    private void fillModes() {
        modes.removeAllViews();
        for (int i = 0; i < MODES.length; i++) {
            final int k = i;
            chip(modes, MODES[i], mode == i, () -> { mode = k; node = -1; fillModes(); canvas.invalidate(); });
        }
        extra.removeAllViews();
        String[] help = {"Noktayı sürükle veya kenarı bükmek için sürükle. Nokta eklemek için çizgiye dokun.",
                "Sürükleyerek çizgiyi it.", "Dokunup sürükledikçe harf şişer.", "Dokunup sürükledikçe harf daralır."};
        extra.addView(s.text(help[mode], 11));
        LinearLayout row = s.row();
        if (mode == 0) {
            chip(row, "Köşe / yumuşak", false, () -> {
                if (node < 0) a.toast("Önce bir nokta seç");
                else change(() -> Shape2.toggle(shape.get(contour), node));
            });
            chip(row, "Noktayı sil", false, () -> {
                if (node < 0 || shape.get(contour).size() <= 3) a.toast("Silinecek bir nokta seç");
                else change(() -> { shape.get(contour).remove(node); node = -1; });
            });
            chip(row, "Çizgilere yapış", snap, () -> { snap = !snap; fillModes(); });
        } else s.into = extra;
        chip(row, "Yalnız bu harf", onlyThis, () -> { onlyThis = !onlyThis; change(() -> {}); });
        chip(row, "Kopyala", false, () -> { clipboard = Shape2.write(shape); a.toast("Harf kopyalandı"); });
        chip(row, "Yapıştır", false, () -> {
            if (clipboard.isEmpty()) a.toast("Önce bir harf kopyala");
            else change(() -> { shape = Shape2.read(clipboard); node = -1; });
        });
        chip(row, "Sıfırla", false, () -> change(() -> { shape = Glyphs.trace(Render.textPaint(layer), ch()); node = -1; }));
        HorizontalScrollView h = new HorizontalScrollView(a);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(row);
        extra.addView(h);
        if (mode != 0) {
            s.into = extra;
            s.slider("Fırça boyutu", 20, 150, brush, v -> brush = v);
        }
    }

    private void fillLetters() {
        letters.removeAllViews();
        for (int i = 0; i < places.size(); i++) {
            final int k = i;
            int at = places.get(i);
            String c = String.valueOf(layer.text.charAt(at));
            TextView t = s.text(c + (Glyphs.key(set, at, c) != null ? "•" : ""), 20);
            t.setGravity(android.view.Gravity.CENTER);
            t.setTypeface(Fonts.face(layer.font, true));
            t.setBackground(Ui.round(a, i == place ? Ui.ACCENT : Ui.CHIP, 22));
            t.setOnClickListener(v -> { load(k); fillModes(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s.dp(44), s.dp(44));
            p.setMargins(0, s.dp(4), s.dp(6), s.dp(4));
            letters.addView(t, p);
        }
    }

    // ---------- drawing and touch ----------

    // not named draw: inside the anonymous View that would mean View.draw and recurse forever
    private void paintLetter(Canvas c) {
        float w = canvas.getWidth(), h = canvas.getHeight();
        if (contour < 0 && node < 0 && beforeStroke == null) {       // keep the frame still while editing
            Paint p = Render.textPaint(layer);
            p.setTextSize(100 * Glyphs.UNIT);
            float wide = Math.max(400, p.measureText(ch())), tall = guides[4] - guides[0];
            scale = Math.min(w * .8f / wide, h * .92f / tall);
            ox = (w - wide * scale) / 2;
            oy = (h - tall * scale) / 2 - guides[0] * scale;
        }
        c.save();
        c.translate(panX, panY);
        c.scale(zoom, zoom, w / 2, h / 2);
        float thin = s.dp(1) / zoom;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeWidth(thin);
        p.setTextSize(s.dp(9) / zoom);
        for (int i = 0; i < guides.length; i++) {
            float y = oy + guides[i] * scale;
            p.setColor(0x44000000);
            c.drawLine(-w, y, w * 2, y, p);
            p.setColor(0x88000000);
            c.drawText(LINE_NAMES[i], s.dp(4), y - thin * 2, p);
        }
        c.translate(ox, oy);
        p.setColor(0xFF1B2118);
        c.drawPath(Glyphs.path(shape, scale), p);
        p.setColor(0xAA2F7D6D);
        if (!Float.isNaN(snapX)) c.drawLine(snapX * scale, -h, snapX * scale, h * 2, p);
        if (!Float.isNaN(snapY)) c.drawLine(-w, snapY * scale, w * 2, snapY * scale, p);
        if (points && mode == 0)
            for (int k = 0; k < shape.size(); k++)
                for (int i = 0; i < shape.get(k).size(); i++) {
                    float[] n = shape.get(k).get(i);
                    float x = n[0] * scale, y = n[1] * scale, r = s.dp(4) / zoom;
                    boolean on = k == contour && i == node;
                    if (on) {
                        p.setColor(0xFF2F7D6D);
                        for (int side = 2; side <= 4; side += 2) {
                            c.drawLine(x, y, n[side] * scale, n[side + 1] * scale, p);
                            c.drawCircle(n[side] * scale, n[side + 1] * scale, r, p);
                        }
                    }
                    p.setColor(on ? Ui.GREEN : Color.WHITE);
                    if (n[Shape2.SMOOTH] == 1) c.drawCircle(x, y, r, p);
                    else c.drawRect(x - r, y - r, x + r, y + r, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(Ui.GREEN);
                    if (n[Shape2.SMOOTH] == 1) c.drawCircle(x, y, r, p);
                    else c.drawRect(x - r, y - r, x + r, y + r, p);
                    p.setStyle(Paint.Style.FILL);
                }
        if (mode != 0 && beforeStroke != null) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(Ui.GREEN);
            c.drawCircle(lx * scale, ly * scale, brush * scale, p);
        }
        c.restore();
    }

    private float[] toLetter(float x, float y) {
        float w = canvas.getWidth() / 2f, h = canvas.getHeight() / 2f;
        return new float[]{((x - panX - w) / zoom + w - ox) / scale, ((y - panY - h) / zoom + h - oy) / scale};
    }

    private float reach() { return s.dp(16) / zoom / scale; }

    private void pick(float x, float y) {
        float best = reach();
        if (node >= 0) {                                     // handles of the chosen node first
            float[] n = shape.get(contour).get(node);
            for (int side = 1; side <= 2; side++)
                if (Math.hypot(x - n[side * 2], y - n[side * 2 + 1]) < best) { part = side; return; }
        }
        int fk = -1, fi = -1;
        for (int k = 0; k < shape.size(); k++)
            for (int i = 0; i < shape.get(k).size(); i++) {
                float[] n = shape.get(k).get(i);
                float d = (float) Math.hypot(x - n[0], y - n[1]);
                if (d < best) { best = d; fk = k; fi = i; }
            }
        if (fi >= 0) { contour = fk; node = fi; part = 0; return; }
        best = reach();
        for (int k = 0; k < shape.size(); k++)
            for (int i = 0; i < shape.get(k).size(); i++)
                for (int q = 1; q < 40; q++) {
                    float[] at = Shape2.at(shape.get(k).get(i), shape.get(k).get((i + 1) % shape.get(k).size()), q / 40f);
                    float d = (float) Math.hypot(x - at[0], y - at[1]);
                    if (d < best) { best = d; fk = k; fi = i; t = q / 40f; }
                }
        contour = fk;
        node = fi;
        part = fi >= 0 ? 3 : 0;
    }

    private void touch(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) pinching = false;
        if (e.getPointerCount() >= 2) {
            float x = (e.getX(0) + e.getX(1)) / 2, y = (e.getY(0) + e.getY(1)) / 2;
            float d = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
            if (!pinching) {                                 // a second finger: undo what the first one began
                pinching = true;
                if (beforeStroke != null && moved) shape = Shape2.read(beforeStroke);
                beforeStroke = null;
                contour = node = -1;
                snapX = snapY = Float.NaN;
            } else if (action == MotionEvent.ACTION_MOVE && span > 0) {
                float next = Math.max(.6f, Math.min(8, zoom * d / span)), k = next / zoom;
                float w = canvas.getWidth() / 2f, h = canvas.getHeight() / 2f;
                panX = x - w - (midX - w - panX) * k;
                panY = y - h - (midY - h - panY) * k;
                zoom = next;
            }
            span = action == MotionEvent.ACTION_POINTER_UP ? 0 : d;
            midX = x;
            midY = y;
            return;
        }
        if (pinching) return;
        float[] q = toLetter(e.getX(), e.getY());
        if (action == MotionEvent.ACTION_DOWN) {
            moved = false;
            downX = lx = q[0];
            downY = ly = q[1];
            beforeStroke = Shape2.write(shape);
            if (mode == 0) pick(q[0], q[1]);
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (!moved && Math.hypot(q[0] - downX, q[1] - downY) * scale * zoom < s.dp(4)) return;
            moved = true;
            float dx = q[0] - lx, dy = q[1] - ly;
            lx = q[0];
            ly = q[1];
            if (mode != 0) sculpt(q[0], q[1], dx, dy);
            else if (node >= 0) drag(q[0], q[1], dx, dy);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            String before = beforeStroke;
            beforeStroke = null;
            snapX = snapY = Float.NaN;
            if (mode == 0 && !moved && part == 3 && node >= 0) {
                node = Shape2.split(shape.get(contour), node, t);
                part = 0;
                moved = true;
            } else if (mode != 0 && !moved) {
                sculpt(q[0], q[1], 0, 0);
                moved = mode >= 2;
            }
            if (moved && before != null) {
                remember(before);
                store();
            }
        }
    }

    private void drag(float x, float y, float dx, float dy) {
        ArrayList<float[]> c = shape.get(contour);
        float[] n = c.get(node);
        if (part == 1 || part == 2) Shape2.handle(n, part == 1, x, y);
        else if (part == 3) {                                // bend the side: move its two handles
            float[] b = c.get((node + 1) % c.size());
            float u = 1 - t, k1 = 3 * u * u * t, k2 = 3 * u * t * t, f = 1 / Math.max(.05f, k1 * k1 + k2 * k2);
            n[Shape2.SMOOTH] = 0;
            b[Shape2.SMOOTH] = 0;
            n[Shape2.OX] += dx * k1 * f; n[Shape2.OY] += dy * k1 * f;
            b[Shape2.IX] += dx * k2 * f; b[Shape2.IY] += dy * k2 * f;
        } else {
            float tx = x, ty = y;
            snapX = snapY = Float.NaN;
            if (snap) {
                for (float g : guides) if (Math.abs(ty - g) < reach() / 2) snapY = ty = g;
                for (ArrayList<float[]> other : shape)
                    for (float[] o : other) {
                        if (o == n) continue;
                        if (Float.isNaN(snapX) && Math.abs(tx - o[0]) < reach() / 3) snapX = tx = o[0];
                        if (Float.isNaN(snapY) && Math.abs(ty - o[1]) < reach() / 3) snapY = ty = o[1];
                    }
            }
            Shape2.move(n, tx - n[0], ty - n[1]);
        }
    }

    /** Push drags nearby points; grow and shrink move them along the outline's normal. */
    private void sculpt(float x, float y, float dx, float dy) {
        for (ArrayList<float[]> c : shape) {
            // a long side under the brush gets more points first, so it can bend locally
            for (int i = 0; i < c.size() && c.size() < 200; i++) {
                float[] a0 = c.get(i), b0 = c.get((i + 1) % c.size());
                float[] mid = Shape2.at(a0, b0, .5f);
                if (Math.hypot(b0[0] - a0[0], b0[1] - a0[1]) > brush * 1.2f && Math.hypot(mid[0] - x, mid[1] - y) < brush * 1.5f) {
                    Shape2.split(c, i, .5f);
                    i--;
                }
            }
        }
        for (ArrayList<float[]> c : shape) {
            float[][] move = new float[c.size()][2];
            for (int i = 0; i < c.size(); i++) {
                float[] n = c.get(i);
                float d = (float) Math.hypot(n[0] - x, n[1] - y) / brush;
                if (d >= 1) continue;
                float k = (1 - d * d) * (1 - d * d);
                if (mode == 1) { move[i][0] = dx * k; move[i][1] = dy * k; continue; }
                float[] prev = c.get((i + c.size() - 1) % c.size()), next = c.get((i + 1) % c.size());
                float nx = next[1] - prev[1], ny = prev[0] - next[0], len = Math.max(1e-3f, (float) Math.hypot(nx, ny));
                nx /= len;
                ny /= len;
                // point the normal out of the filled area
                if (inside(n[0] + nx * 4, n[1] + ny * 4)) { nx = -nx; ny = -ny; }
                float amount = 5 * k * (mode == 2 ? 1 : -1);
                move[i][0] = nx * amount;
                move[i][1] = ny * amount;
            }
            for (int i = 0; i < c.size(); i++) Shape2.move(c.get(i), move[i][0], move[i][1]);
        }
    }

    private boolean inside(float x, float y) {
        boolean in = false;
        for (ArrayList<float[]> c : shape)
            for (int i = 0; i < c.size(); i++) {
                float[] a0 = c.get(i), b0 = c.get((i + 1) % c.size()), p = a0;
                for (int q = 1; q <= 6; q++) {
                    float[] r = q == 6 ? b0 : Shape2.at(a0, b0, q / 6f);
                    if (p[1] > y != r[1] > y && x < (r[0] - p[0]) * (y - p[1]) / (r[1] - p[1]) + p[0]) in = !in;
                    p = r;
                }
            }
        return in;
    }

    // ---------- keeping the result ----------

    private void keep() {
        if (set.length() == 0) return;
        ArrayList<String> names = new ArrayList<>();
        ArrayList<Runnable> actions = new ArrayList<>();
        names.add("Bu yazıda kullan");
        actions.add(() -> apply(null));
        if (!layer.fontName.isEmpty()) {
            names.add("\"" + layer.fontName + "\" yazı tipini güncelle");
            actions.add(() -> {
                apply(layer.fontName);
                a.updateFont(layer.fontName);
            });
        }
        names.add("Yeni yazı tipi olarak kaydet");
        actions.add(() -> {
            EditText input = new EditText(a);
            input.setText("Yazı tipim " + (Glyphs.names(a).size() + 1));
            new AlertDialog.Builder(a).setTitle("Yazı tipinin adı").setView(Ui.form(input))
                    .setPositiveButton("Kaydet", (d, i) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) return;
                        apply(name);
                        a.toast(name + " yazı tiplerine eklendi");
                    })
                    .setNegativeButton("İptal", (d, i) -> apply(null)).show();
        });
        names.add("Şekil olarak ekle");
        actions.add(() -> {
            apply(null);
            a.lettersToShapes(layer);
        });
        new AlertDialog.Builder(a).setTitle("Yeni harfleri sakla")
                .setItems(names.toArray(new String[0]), (d, i) -> actions.get(i).run()).show();
    }

    private void apply(String fontName) {
        float size = a.textSize(layer);
        a.current().snapshot();
        layer.glyphs = set.toString();
        if (fontName != null) {
            layer.fontName = fontName;
            Glyphs.save(a, fontName, layer);
        }
        Render.fit(layer, size);
        a.refreshCanvas();
    }
}
