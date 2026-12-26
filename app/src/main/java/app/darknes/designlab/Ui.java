package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** The controls shared by the editor and the tool screens. */
final class Ui {
    static final int BG = 0xFFF8FBF3, BAR = 0xFFEDEFE6, GREEN = 0xFF46693F, LIGHT = 0xFFDAE7D1,
            CHIP = 0xFFE4E8DE, LINE = 0xFFC3C9BC, EDGE = 0xFF747C6F, INK = 0xFF22291F, ACCENT = 0xFFC9F0BC;
    static final int[] COLORS = {0xFF31645B, 0xFF000000, 0xFFFFFFFF, 0xFFEA3323, 0xFFE0533F, 0xFFF7CFD4, 0xFFA92C24,
            0xFFD6005F, 0xFFF4B3CF, 0xFF7A0048, 0xFF8E12A8, 0xFF5B2AB0, 0xFF0000EE, 0xFF4A90E2, 0xFF33E89E,
            0xFF46693F, 0xFF9ACD32, 0xFFFFD43B, 0xFFF49343, 0xFF795548, 0xFF808080};
    static final int[][] GRADIENTS = {{0xFF000000, 0xFFFFFFFF, 1}, {0xFF000000, 0xFFFFFFFF, 0}, {0xFFC2416A, 0xFF25206E, 1},
            {0xFFF09A3E, 0xFFFFD93B, 1}, {0xFF6FE6A8, 0xFF152E3E, 1}, {0xFFE8E870, 0xFF4CAF50, 0},
            {0xFF9E9E9E, 0xFF3B8CF0, 0}, {0xFFA6CE55, 0xFF2F7782, 0}, {0xFFFF512F, 0xFFDD2476, 2},
            {0xFFFF9966, 0xFFFF5E62, 1}, {0xFFF7971E, 0xFFFFD200, 2}, {0xFF11998E, 0xFF38EF7D, 2},
            {0xFF2193B0, 0xFF6DD5ED, 1}, {0xFF1A2980, 0xFF26D0CE, 2}, {0xFF4776E6, 0xFF8E54E9, 2},
            {0xFF8E2DE2, 0xFF4A00E0, 1}, {0xFFEC008C, 0xFFFC6767, 0}, {0xFFF953C6, 0xFFB91D73, 1},
            {0xFFFBD3E9, 0xFFBB377D, 1}, {0xFFFFDEE9, 0xFFB5FFFC, 2}, {0xFFA8EDEA, 0xFFFED6E3, 0},
            {0xFF84FAB0, 0xFF8FD3F4, 2}, {0xFFD4FC79, 0xFF96E6A1, 0}, {0xFF232526, 0xFF414345, 1},
            {0xFF0F2027, 0xFF2C5364, 1}, {0xFF141E30, 0xFF243B55, 2}, {0xFF870000, 0xFF190A05, 1},
            {0xFFC31432, 0xFF240B36, 2}, {0xFFBF953F, 0xFFFCF6BA, 2}, {0xFFD7D2CC, 0xFF304352, 1},
            {0xFF00C6FF, 0xFF0072FF, 1}, {0xFFF4D03F, 0xFF16A085, 2}, {0xFFFF0099, 0xFF493240, 0},
            {0xFF3E5151, 0xFFDECBA4, 1}};
    /** Ready colour families, dark to light. */
    static final int[][] PALETTES = {
            {0xFF211B1A, 0xFF382A28, 0xFF60433D, 0xFF916B60, 0xFFC1A094, 0xFFE8D8CE},
            {0xFF17251F, 0xFF344B3A, 0xFF65745A, 0xFFA6A078, 0xFFD6C99A, 0xFFF1EBDD},
            {0xFF1D1015, 0xFF421B29, 0xFF702B40, 0xFFA64C61, 0xFFD28B96, 0xFFF1DDE0},
            {0xFF111522, 0xFF1E263B, 0xFF303D59, 0xFF536684, 0xFF98A9C4, 0xFFDCE3EF}};
    static final String[] KINDS = {"Linear", "Vertical", "Diagonal", "Radial", "Radial top", "Radial side", "Angle"};

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static GradientDrawable border(Context c, int color, float radius) {
        GradientDrawable g = round(c, color, radius);
        g.setStroke(dp(c, 1), LINE);
        return g;
    }

    /** Rounded only on the side that faces the canvas. */
    static GradientDrawable sheet(Context c, boolean atTop) {
        GradientDrawable g = round(c, BAR, 0);
        float r = dp(c, 28);
        g.setCornerRadii(atTop ? new float[]{0, 0, 0, 0, r, r, r, r} : new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    static LinearLayout column(Context c) { LinearLayout v = new LinearLayout(c); v.setOrientation(LinearLayout.VERTICAL); return v; }
    static LinearLayout row(Context c) { LinearLayout v = new LinearLayout(c); v.setGravity(Gravity.CENTER_VERTICAL); v.setBaselineAligned(false); return v; }

    static TextView text(Context c, String s, int size) {
        TextView t = new TextView(c);
        t.setText(T.t(s));
        t.setTextSize(size);
        t.setTextColor(INK);
        return t;
    }

    static ImageView icon(Context c, String name) {
        ImageView i = new ImageView(c);
        i.setImageResource(c.getResources().getIdentifier("ic_" + name, "drawable", c.getPackageName()));
        return i;
    }

    static ImageView round(Context c, String name, int size, int color, View.OnClickListener l) {
        ImageView i = icon(c, name);
        int p = dp(c, size * .24f);
        i.setPadding(p, p, p, p);
        i.setBackground(round(c, color, size));
        i.setOnClickListener(l);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, size), dp(c, size)));
        return i;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(c, 1), dp(c, 24));
        p.setMargins(dp(c, 3), 0, dp(c, 3), 0);
        v.setLayoutParams(p);
        return v;
    }

    /** Joined buttons with one selected; icons may be null. */
    static LinearLayout segmented(Context c, String[] names, String[] icons, int selected, IntConsumer pick) {
        LinearLayout r = row(c);
        LinearLayout[] cells = new LinearLayout[names.length];
        float end = dp(c, 25);
        IntConsumer paint = k -> {
            for (int i = 0; i < cells.length; i++) {
                GradientDrawable g = round(c, i == k ? LIGHT : BAR, 0);
                float left = i == 0 ? end : 0, right = i == cells.length - 1 ? end : 0;
                g.setCornerRadii(new float[]{left, left, right, right, right, right, left, left});
                cells[i].setBackground(g);
            }
        };
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            LinearLayout cell = row(c);
            cell.setGravity(Gravity.CENTER);
            if (icons != null) cell.addView(icon(c, icons[i]), dp(c, 21), dp(c, 21));
            TextView t = text(c, (icons != null ? "  " : "") + T.t(names[i]), 14);
            t.setSingleLine();
            cell.addView(t);
            cell.setOnClickListener(v -> { paint.accept(k); pick.accept(k); });
            cells[i] = cell;
            if (i > 0) {
                View line = new View(c);
                line.setBackgroundColor(EDGE);
                r.addView(line, dp(c, 1), dp(c, 48));
            }
            r.addView(cell, new LinearLayout.LayoutParams(0, dp(c, 48), 1));
        }
        paint.accept(selected);
        // the outline is drawn on top so no cell can cover it
        GradientDrawable frame = round(c, 0, 25);
        frame.setStroke(Math.max(2, dp(c, 1.3f)), EDGE);
        r.setForeground(frame);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, 10), 0, dp(c, 14));
        r.setLayoutParams(p);
        return r;
    }

    /** Label with value chip, then  −  thick track with a bar thumb  + */
    static LinearLayout slider(Context c, String label, int min, int max, int value, IntConsumer set) {
        LinearLayout box = column(c);
        LinearLayout head = row(c);
        head.addView(text(c, label, 13), new LinearLayout.LayoutParams(0, -2, 1));
        TextView chip = text(c, String.valueOf(value), 11);
        chip.setBackground(round(c, LIGHT, 14));
        chip.setPadding(dp(c, 8), dp(c, 1), dp(c, 8), dp(c, 1));
        head.addView(chip);
        box.addView(head);
        int[] v = {Math.max(min, Math.min(max, value))};
        View track = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float w = getWidth(), mid = getHeight() / 2f, half = dp(c, 2), pad = dp(c, 9);
                float x = pad + (w - 2 * pad) * (v[0] - min) / Math.max(1, max - min);
                p.setColor(LINE);
                canvas.drawRoundRect(pad, mid - half, w - pad, mid + half, half, half, p);
                p.setColor(GREEN);
                canvas.drawRoundRect(pad, mid - half, x, mid + half, half, half, p);
                canvas.drawCircle(x, mid, dp(c, 8), p);
                p.setColor(0xFFFFFFFF);
                canvas.drawCircle(x, mid, dp(c, 3), p);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                float pad = dp(c, 9);
                int n = min + Math.round((max - min) * Math.max(0, Math.min(1, (e.getX() - pad) / (getWidth() - 2 * pad))));
                if (n != v[0] && e.getActionMasked() != MotionEvent.ACTION_CANCEL) {
                    v[0] = n;
                    chip.setText(String.valueOf(n));
                    set.accept(n);
                    invalidate();
                }
                return true;
            }
        };
        LinearLayout line = row(c);
        for (int side = 0; side < 2; side++) {
            final int step = side == 0 ? -1 : 1;
            ImageView b = round(c, side == 0 ? "minus" : "plus", 26, Color.TRANSPARENT, x -> {
                v[0] = Math.max(min, Math.min(max, v[0] + step));
                chip.setText(String.valueOf(v[0]));
                set.accept(v[0]);
                track.invalidate();
            });
            if (side == 1) line.addView(track, new LinearLayout.LayoutParams(0, dp(c, 30), 1));
            line.addView(b);
        }
        ((LinearLayout.LayoutParams) track.getLayoutParams()).setMargins(dp(c, 2), 0, dp(c, 2), 0);
        box.addView(line);
        box.setPadding(0, dp(c, 4), 0, dp(c, 2));
        box.setTag((IntConsumer) n -> {       // moves the knob without calling set
            v[0] = Math.max(min, Math.min(max, n));
            chip.setText(String.valueOf(v[0]));
            track.invalidate();
        });
        return box;
    }

    /** "Color | Gradient" switch, a swatch pill with + and, for gradients, the direction tiles. */
    /** Set by the main screen: lets the user take a colour out of the canvas. */
    static Consumer<IntConsumer> eyedropper;

    /** Colours the user picked, newest first; long press removes one. */
    static java.util.List<Integer> kept(Context c) {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
        for (String x : c.getSharedPreferences("colours", Context.MODE_PRIVATE).getString("kept", "").split(","))
            if (!x.isEmpty()) out.add((int) Long.parseLong(x, 16));
        return out;
    }

    /** The colours of a gradient value; kinds 10 and 11 keep more than two, the kind sitting third. */
    static int[] stops(int[] v) {
        if (v.length < 4 || (v[2] != 10 && v[2] != 11)) return new int[]{v[0], v[1]};
        int[] out = new int[v.length - 1];
        out[0] = v[0];
        out[1] = v[1];
        System.arraycopy(v, 3, out, 2, v.length - 3);
        return out;
    }

    /** Imported swatches go after the colours already there. */
    static void keepAll(Context c, java.util.List<Integer> more) {
        java.util.List<Integer> all = kept(c);
        for (Integer colour : more) if (!all.contains(colour)) all.add(colour);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(400, all.size()); i++) b.append(Integer.toHexString(all.get(i))).append(',');
        c.getSharedPreferences("colours", Context.MODE_PRIVATE).edit().putString("kept", b.toString()).apply();
    }

    static java.util.List<int[]> keptGradients(Context c) {
        java.util.ArrayList<int[]> out = new java.util.ArrayList<>();
        for (String one : c.getSharedPreferences("colours", Context.MODE_PRIVATE).getString("gradients", "").split(";")) {
            if (one.isEmpty()) continue;
            String[] part = one.split(",");
            int[] v = new int[part.length];
            for (int i = 0; i < v.length; i++) v[i] = (int) Long.parseLong(part[i], 16);
            out.add(v);
        }
        return out;
    }

    static void keepGradients(Context c, java.util.List<int[]> more) {
        java.util.List<int[]> all = keptGradients(c);
        all.addAll(0, more);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(300, all.size()); i++) {
            for (int v : all.get(i)) b.append(Integer.toHexString(v)).append(',');
            b.append(';');
        }
        c.getSharedPreferences("colours", Context.MODE_PRIVATE).edit().putString("gradients", b.toString()).apply();
    }

    static void keep(Context c, int colour, boolean add) {
        java.util.List<Integer> all = kept(c);
        all.remove((Integer) colour);
        if (add) all.add(0, colour);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(400, all.size()); i++) b.append(Integer.toHexString(all.get(i))).append(',');
        c.getSharedPreferences("colours", Context.MODE_PRIVATE).edit().putString("kept", b.toString()).apply();
    }

    static LinearLayout colors(Context c, int[] current, boolean gradients, Consumer<int[]> set) {
        LinearLayout box = column(c), content = column(c);
        int[][] now = {current == null || current.length == 0 ? new int[]{0xFF000000} : current.clone()};
        Runnable[] fill = new Runnable[1];
        int[] page = {gradients && now[0].length > 1 ? 1 : 0};
        fill[0] = () -> {
            content.removeAllViews();
            boolean grad = page[0] == 1;
            LinearLayout line = row(c);
            HorizontalScrollView hs = new HorizontalScrollView(c);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setBackground(round(c, CHIP, 30));
            hs.setClipToOutline(true);
            LinearLayout r = row(c);
            r.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
            if (!grad) {
                TextView t = text(c, "Project", 12);
                t.setTextColor(GREEN);
                r.addView(t);
                r.addView(dot(c, now[0].length == 1 ? now[0] : new int[]{now[0][0]}, true, null));
                r.addView(divider(c));
            }
            if (!grad) for (int colour : kept(c)) {          // the user's own colours come first
                int[] value = {colour};
                View mine = dot(c, value, java.util.Arrays.equals(value, now[0]), v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); });
                mine.setOnLongClickListener(v -> { keep(c, colour, false); fill[0].run(); return true; });
                r.addView(mine);
            }
            if (!grad && !kept(c).isEmpty()) r.addView(divider(c));
            if (grad) for (int[] value : keptGradients(c))
                r.addView(dot(c, value, java.util.Arrays.equals(value, now[0]), v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); }));
            int n = grad ? GRADIENTS.length : COLORS.length;
            for (int i = 0; i < n; i++) {
                int[] value = grad ? GRADIENTS[i] : new int[]{COLORS[i]};
                boolean on = java.util.Arrays.equals(value, now[0]);
                r.addView(dot(c, value, on, v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); }));
            }
            hs.addView(r);
            line.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
            ImageView add = round(c, "plus", 52, CHIP, v -> picker(c, now[0][0], first -> {
                keep(c, first, true);
                if (!grad) { now[0] = new int[]{first}; set.accept(now[0].clone()); fill[0].run(); }
                else picker(c, now[0].length > 1 ? now[0][1] : 0xFFFFFFFF, second -> {
                    now[0] = new int[]{first, second, 1};
                    set.accept(now[0].clone());
                    fill[0].run();
                });
            }));
            if (eyedropper != null) {
                ImageView drop = round(c, "dropper", 52, CHIP, v -> eyedropper.accept(first -> {
                    keep(c, first, true);
                    if (!grad) { now[0] = new int[]{first}; set.accept(now[0].clone()); fill[0].run(); }
                    else eyedropper.accept(second -> {
                        keep(c, second, true);
                        now[0] = new int[]{first, second, now[0].length > 2 ? now[0][2] : 1};
                        set.accept(now[0].clone());
                        fill[0].run();
                    });
                }));
                line.addView(drop);
                ((LinearLayout.LayoutParams) drop.getLayoutParams()).leftMargin = dp(c, 8);
            }
            line.addView(add);
            ((LinearLayout.LayoutParams) add.getLayoutParams()).leftMargin = dp(c, 8);
            content.addView(line);
            // the palettes: one pill per family, in a single row that scrolls
            HorizontalScrollView families = new HorizontalScrollView(c);
            families.setHorizontalScrollBarEnabled(false);
            LinearLayout fr = row(c);
            int[][] blends = {{0, 2}, {1, 3}, {2, 4}, {3, 5}, {0, 4}, {1, 5}};
            for (int[] family : PALETTES) {
                LinearLayout pill = row(c);
                pill.setBackground(round(c, CHIP, 30));
                pill.setPadding(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 6));
                for (int i = 0; i < family.length; i++) {
                    int[] value = grad ? new int[]{family[blends[i][0]], family[blends[i][1]], 1} : new int[]{family[i]};
                    boolean on = java.util.Arrays.equals(value, now[0]);
                    pill.addView(dot(c, value, on, v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); }));
                }
                LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-2, -2);
                fp.rightMargin = dp(c, 8);
                fr.addView(pill, fp);
            }
            families.addView(fr);
            content.addView(families);
            ((LinearLayout.LayoutParams) families.getLayoutParams()).topMargin = dp(c, 8);
            if (!grad) return;
            HorizontalScrollView tiles = new HorizontalScrollView(c);
            tiles.setHorizontalScrollBarEnabled(false);
            LinearLayout tr = row(c);
            int[] base = now[0].length > 1 ? now[0] : GRADIENTS[7];
            for (int i = 0; i < KINDS.length; i++) {
                int[] value = {base[0], base[1], i};
                boolean on = now[0].length > 2 && now[0][2] == i;
                LinearLayout cell = column(c);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                View tile = new View(c) {
                    @Override protected void onDraw(Canvas canvas) {
                        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                        float inset = on ? dp(c, 4) : 0;
                        RectF box = new RectF(inset, inset, getWidth() - inset, getHeight() - inset);
                        p.setShader(Render.shader(value, box));
                        canvas.drawRoundRect(box, dp(c, 10), dp(c, 10), p);
                        if (!on) return;
                        p.setShader(null);
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(dp(c, 2.5f));
                        p.setColor(GREEN);
                        canvas.drawRoundRect(dp(c, 1.5f), dp(c, 1.5f), getWidth() - dp(c, 1.5f), getHeight() - dp(c, 1.5f),
                                dp(c, 12), dp(c, 12), p);
                    }
                };
                cell.addView(tile, dp(c, 48), dp(c, 48));
                TextView t = text(c, KINDS[i], 11);
                if (on) t.setTextColor(GREEN);
                t.setGravity(Gravity.CENTER);
                cell.addView(t);
                cell.setOnClickListener(v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); });
                tr.addView(cell, dp(c, 66), -2);
            }
            tiles.addView(tr);
            content.addView(tiles);
            ((LinearLayout.LayoutParams) tiles.getLayoutParams()).topMargin = dp(c, 10);
        };
        if (gradients) box.addView(segmented(c, new String[]{"Color", "Gradient"}, new String[]{"palette", "gradient"},
                page[0], i -> { page[0] = i; fill[0].run(); }));
        box.addView(content);
        fill[0].run();
        return box;
    }

    private static View dot(Context c, int[] value, boolean on, View.OnClickListener l) {
        View v = new View(c) {
            @Override protected void onDraw(Canvas canvas) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                float r = getWidth() / 2f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(c, on ? 2.5f : 1));
                p.setColor(on ? GREEN : LINE);
                canvas.drawCircle(r, r, r - dp(c, 1.5f), p);
                p.setStyle(Paint.Style.FILL);
                float in = r - dp(c, on ? 5 : 2);
                if (value.length == 1) p.setColor(value[0]);
                else p.setShader(Render.shader(value, new RectF(r - in, r - in, r + in, r + in)));
                canvas.drawCircle(r, r, in, p);
            }
        };
        v.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44));
        p.setMargins(dp(c, 4), 0, dp(c, 4), 0);
        v.setLayoutParams(p);
        return v;
    }

    /** Custom colour by hue, saturation and brightness. */
    static void picker(Context c, int start, IntConsumer done) {
        float[] hsv = new float[3];
        Color.colorToHSV(start, hsv);
        LinearLayout v = column(c);
        v.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), 0);
        View preview = new View(c);
        preview.setBackground(round(c, Color.HSVToColor(hsv), 16));
        v.addView(preview, -1, dp(c, 56));
        String[] names = {"Hue", "Saturation", "Brightness"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            int scale = i == 0 ? 1 : 100;
            v.addView(slider(c, names[i], 0, i == 0 ? 360 : 100, (int) (hsv[i] * scale), n -> {
                hsv[k] = n / (float) scale;
                preview.setBackground(round(c, Color.HSVToColor(hsv), 16));
            }));
        }
        new AlertDialog.Builder(c).setView(v)
                .setPositiveButton("Tamam", (d, w) -> done.accept(Color.HSVToColor(hsv)))
                .setNegativeButton("İptal", null).show();
    }

    /** Dialog contents kept off the edges, with each text field in its own rounded box. */
    static View form(View v) {
        Context c = v.getContext();
        if (v instanceof ViewGroup) v.setPadding(0, 0, 0, 0);
        fields(v);
        FrameLayout out = new FrameLayout(c);
        out.setPadding(dp(c, 22), dp(c, 10), dp(c, 22), dp(c, 4));
        out.addView(v, new FrameLayout.LayoutParams(-1, -2));
        return out;
    }

    private static void fields(View v) {
        Context c = v.getContext();
        if (v instanceof EditText) {
            v.setBackground(border(c, BG, 16));
            v.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
            ViewGroup.LayoutParams p = v.getLayoutParams();
            if (p instanceof LinearLayout.LayoutParams) ((LinearLayout.LayoutParams) p).setMargins(0, dp(c, 5), 0, dp(c, 5));
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) fields(g.getChildAt(i));
        }
    }
}
