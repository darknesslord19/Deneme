package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** The controls shared by the editor and the tool screens. */
final class Ui {
    static final int BG = 0xFFF8FBF3, BAR = 0xFFEDEFE6, GREEN = 0xFF46693F, LIGHT = 0xFFDAE7D1,
            CHIP = 0xFFE4E8DE, LINE = 0xFFC3C9BC, INK = 0xFF22291F, ACCENT = 0xFFC9F0BC;
    static final int[] COLORS = {0xFF31645B, 0xFF000000, 0xFFFFFFFF, 0xFFEA3323, 0xFFE0533F, 0xFFF7CFD4, 0xFFA92C24,
            0xFFD6005F, 0xFFF4B3CF, 0xFF7A0048, 0xFF8E12A8, 0xFF5B2AB0, 0xFF0000EE, 0xFF4A90E2, 0xFF33E89E,
            0xFF46693F, 0xFF9ACD32, 0xFFFFD43B, 0xFFF49343, 0xFF795548, 0xFF808080};
    static final int[][] GRADIENTS = {{0xFF000000, 0xFFFFFFFF, 1}, {0xFF000000, 0xFFFFFFFF, 0}, {0xFFC2416A, 0xFF25206E, 1},
            {0xFFF09A3E, 0xFFFFD93B, 1}, {0xFF6FE6A8, 0xFF152E3E, 1}, {0xFFE8E870, 0xFF4CAF50, 0}, {0xFF9E9E9E, 0xFF3B8CF0, 0},
            {0xFFA6CE55, 0xFF2F7782, 0}};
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
    static LinearLayout row(Context c) { LinearLayout v = new LinearLayout(c); v.setGravity(Gravity.CENTER_VERTICAL); return v; }

    static TextView text(Context c, String s, int size) {
        TextView t = new TextView(c);
        t.setText(s);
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
        r.setBackground(border(c, BAR, 26));
        r.setClipToOutline(true);
        r.setPadding(dp(c, 1), dp(c, 1), dp(c, 1), dp(c, 1));
        LinearLayout[] cells = new LinearLayout[names.length];
        IntConsumer paint = k -> {
            for (int i = 0; i < cells.length; i++) cells[i].setBackgroundColor(i == k ? LIGHT : BAR);
        };
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            LinearLayout cell = row(c);
            cell.setGravity(Gravity.CENTER);
            if (icons != null) cell.addView(icon(c, icons[i]), dp(c, 20), dp(c, 20));
            TextView t = text(c, (icons != null ? "  " : "") + names[i], 13);
            t.setSingleLine();
            cell.addView(t);
            cell.setOnClickListener(v -> { paint.accept(k); pick.accept(k); });
            cells[i] = cell;
            if (i > 0) {
                View line = new View(c);
                line.setBackgroundColor(LINE);
                r.addView(line, dp(c, 1), dp(c, 42));
            }
            r.addView(cell, new LinearLayout.LayoutParams(0, dp(c, 42), 1));
        }
        paint.accept(selected);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, 8), 0, dp(c, 8));
        r.setLayoutParams(p);
        return r;
    }

    /** Label with value chip, then  −  thick track with a bar thumb  + */
    static LinearLayout slider(Context c, String label, int min, int max, int value, IntConsumer set) {
        LinearLayout box = column(c);
        LinearLayout head = row(c);
        head.addView(text(c, label, 14), new LinearLayout.LayoutParams(0, -2, 1));
        TextView chip = text(c, String.valueOf(value), 12);
        chip.setBackground(round(c, LIGHT, 14));
        chip.setPadding(dp(c, 11), dp(c, 3), dp(c, 11), dp(c, 3));
        head.addView(chip);
        box.addView(head);
        int[] v = {Math.max(min, Math.min(max, value))};
        View track = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float w = getWidth(), mid = getHeight() / 2f, half = dp(c, 8), pad = dp(c, 3);
                float x = pad + (w - 2 * pad) * (v[0] - min) / Math.max(1, max - min), gap = dp(c, 6);
                p.setColor(GREEN);
                if (x - gap > 0) canvas.drawRoundRect(0, mid - half, x - gap, mid + half, half / 2, half / 2, p);
                p.setColor(LIGHT);
                if (x + gap < w) canvas.drawRoundRect(x + gap, mid - half, w, mid + half, half / 2, half / 2, p);
                p.setColor(GREEN);
                canvas.drawCircle(w - half, mid, dp(c, 2), p);
                canvas.drawRoundRect(x - dp(c, 2), mid - dp(c, 16), x + dp(c, 2), mid + dp(c, 16), dp(c, 2), dp(c, 2), p);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                int n = min + Math.round((max - min) * Math.max(0, Math.min(1, e.getX() / getWidth())));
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
            ImageView b = round(c, side == 0 ? "minus" : "plus", 36, CHIP, x -> {
                v[0] = Math.max(min, Math.min(max, v[0] + step));
                chip.setText(String.valueOf(v[0]));
                set.accept(v[0]);
                track.invalidate();
            });
            if (side == 1) line.addView(track, new LinearLayout.LayoutParams(0, dp(c, 36), 1));
            line.addView(b);
        }
        ((LinearLayout.LayoutParams) track.getLayoutParams()).setMargins(dp(c, 8), 0, dp(c, 8), 0);
        box.addView(line);
        box.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return box;
    }

    /** "Color | Gradient" switch, a swatch pill with + and, for gradients, the direction tiles. */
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
            r.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));
            if (!grad) {
                TextView t = text(c, "Project", 12);
                t.setTextColor(GREEN);
                r.addView(t);
                r.addView(dot(c, now[0].length == 1 ? now[0] : new int[]{now[0][0]}, true, null));
                r.addView(divider(c));
            }
            int n = grad ? GRADIENTS.length : COLORS.length;
            for (int i = 0; i < n; i++) {
                int[] value = grad ? GRADIENTS[i] : new int[]{COLORS[i]};
                boolean on = java.util.Arrays.equals(value, now[0]);
                r.addView(dot(c, value, on, v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); }));
            }
            hs.addView(r);
            line.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
            ImageView add = round(c, "plus", 44, CHIP, v -> picker(c, now[0][0], first -> {
                if (!grad) { now[0] = new int[]{first}; set.accept(now[0].clone()); fill[0].run(); }
                else picker(c, now[0].length > 1 ? now[0][1] : 0xFFFFFFFF, second -> {
                    now[0] = new int[]{first, second, 1};
                    set.accept(now[0].clone());
                    fill[0].run();
                });
            }));
            line.addView(add);
            ((LinearLayout.LayoutParams) add.getLayoutParams()).leftMargin = dp(c, 8);
            content.addView(line);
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
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40));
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
                .setPositiveButton("OK", (d, w) -> done.accept(Color.HSVToColor(hsv)))
                .setNegativeButton("Cancel", null).show();
    }
}
