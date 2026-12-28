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
    static int BG = 0xFFF8FBF3, BAR = 0xFFEDEFE6, GREEN = 0xFF46693F, LIGHT = 0xFFDAE7D1,
            CHIP = 0xFFE4E8DE, LINE = 0xFFC3C9BC, EDGE = 0xFF747C6F, INK = 0xFF22291F, ACCENT = 0xFFC9F0BC;
    static final int[] COLORS = {0xFF000000, 0xFFFFFFFF, 0xFFFE0000, 0xFFF24234, 0xFFFECBD0, 0xFFB51A1A, 0xFFE81D63,
            0xFFF7BACF, 0xFF870C4D, 0xFF9B25AE, 0xFF6639B5, 0xFF3D4FB4, 0xFF2094F2, 0xFFB9DDF9,
            0xFF0D46A0, 0xFF01A7F3, 0xFF00BBD3, 0xFF009588, 0xFF4AAD4E, 0xFFC7E5C7, 0xFF1A5D20,
            0xFF8AC248, 0xFFCCDA38, 0xFFFFEA3C, 0xFFFEF8C3, 0xFFF47E15, 0xFFFFC007, 0xFFFE9700,
            0xFFFE5521, 0xFF775347, 0xFF9E9E9E, 0xFFF4F4F4, 0xFFDFDFDF, 0xFFBCBCBC, 0x00000000,
            0xFF202020, 0xFF5F7B8A};
    static final int[][] GRADIENTS = {{0xFF090909, 0xFFF3F3F3, 1}, {0xFF11110D, 0xFFF2F0F1, 0}, {0xFFBB3462, 0xFF24256F, 1},
            {0xFFF5991B, 0xFFFDCF00, 1}, {0xFF33DF99, 0xFF0D3B45, 1}, {0xFFD5DF58, 0xFF49B74A, 0},
            {0xFF9B9D9D, 0xFF2693EF, 0}, {0xFFEE0B76, 0xFFFD6305, 1}, {0xFFF7BE0F, 0xFF0EB9CA, 1},
            {0xFFE8E8E8, 0xFFABABAB, 1}, {0xFFF900CD, 0xFF3E2D9C, 1}, {0xFF55AC2E, 0xFFA1DC5E, 1},
            {0xFF7B007C, 0xFF29002A, 3}, {0xFF208643, 0xFF6EB444, 3}, {0xFF00062E, 0xFF00326E, 3},
            {0xFF71496C, 0xFF543360, 3}, {0xFF34E09C, 0xFF146E60, 3}, {0xFFD7E05C, 0xFF76C24B, 3},
            {0xFFEF0A75, 0xFFF94B23, 3}, {0xFFD4AE56, 0xFFAE863A, 22, 0xFF895E1D, 0xFF815618, 0xFFA07732, 0xFFBF994B, 0xFFCDA757, 0xFFA37D31, 0xFF79530C}, {0xFF6BEEDC, 0xFF23AF9A, 2},
            {0xFF1CECFD, 0xFF910EFA, 1}, {0xFFE71400, 0xFF910C00, 2}, {0xFF65BDDF, 0xFFDA638C, 2},
            {0xFFDD5283, 0xFF6F2894, 2}, {0xFF0C94FB, 0xFFAF06F9, 2}, {0xFFFDF144, 0xFFFD8A38, 1},
            {0xFF22B6B8, 0xFF162D7B, 2}, {0xFF760089, 0xFFE00F7A, 1}, {0xFF2BB7E5, 0xFF4EA5E6, 22, 0xFF7193E7, 0xFF9983E6, 0xFFC16FE5, 0xFFCC69CF, 0xFFD761AF, 0xFFE15A95, 0xFFEB537B},
            {0xFFF3DE07, 0xFFECA302, 2}, {0xFFD4BA75, 0xFFE6D493, 22, 0xFFF8EEB2, 0xFFEBDD9D, 0xFFD3BD7A, 0xFFD0B972, 0xFFECDE9F, 0xFFFFFFC4, 0xFFFFFFE9}, {0xFFF89775, 0xFFE94545, 2},
            {0xFFF29122, 0xFFDA29EF, 2}, {0xFF00D8F9, 0xFF0F4FD5, 1}, {0xFFAF1E94, 0xFF370463, 1},
            {0xFFD82437, 0xFF7E3E92, 2}, {0xFFFA00B5, 0xFFC1008A, 2}, {0xFFECE39A, 0xFFD8C273, 22, 0xFFC3A14D, 0xFFB89035, 0xFFCAAA55, 0xFFDEC87D, 0xFFEDE09D, 0xFFE9DC9B, 0xFFE6D998},
            {0xFFF9E644, 0xFFD0B400, 2}, {0xFFFAE1A9, 0xFFF03A5F, 2}, {0xFF4956D1, 0xFF654DBF, 22, 0xFF8044AD, 0xFF9D3B9B, 0xFFB93487, 0xFFC72F74, 0xFFD62B61, 0xFFE22551, 0xFFED2041},
            {0xFFFB696A, 0xFFEC0B87, 1}, {0xFF2A4F92, 0xFF1E3772, 2}, {0xFFEF0012, 0xFF132E81, 2},
            {0xFFFED8AF, 0xFFFECF9B, 22, 0xFFFEC688, 0xFFFEC98E, 0xFFFDD19E, 0xFFFDD8AC, 0xFFFCDDB5, 0xFFFCD5AB, 0xFFFCCDA1}, {0xFF8DCBFF, 0xFF1584FF, 2}, {0xFF3F83A1, 0xFF5A278E, 2},
            {0xFFF09518, 0xFFFB572A, 2}, {0xFFC740F8, 0xFF7302E6, 1}, {0xFF0075F9, 0xFF08F69A, 1},
            {0xFFCFFAD9, 0xFFD8F1C3, 22, 0xFFE1E8AE, 0xFFEDDF9C, 0xFFF7D589, 0xFFF7C186, 0xFFF6AE83, 0xFFF59B7F, 0xFFF4877C}, {0xFFF79F40, 0xFFE90E83, 1}, {0xFF55426F, 0xFF7E385B, 22, 0xFFA72E48, 0xFFCF2334, 0xFFED3127, 0xFFF26A27, 0xFFF9A32D, 0xFFFAD147, 0xFFFBFF61},
            {0xFFCB82F1, 0xFF9128CE, 2}, {0xFF61F79F, 0xFF16B54D, 2}, {0xFFFAA4B2, 0xFFAA1EAC, 1},
            {0xFF5C055B, 0xFFA3066A, 2}, {0xFFFAB210, 0xFFF24A3A, 2}, {0xFF404040, 0xFF020202, 2},
            {0xFF0046F7, 0xFF0031BC, 2}, {0xFF003BF8, 0xFF0031EA, 22, 0xFF0027DD, 0xFF001ACF, 0xFF0016CC, 0xFF0016CA, 0xFF0016CA, 0xFF0016CA, 0xFF0016CA}, {0xFF5F39A6, 0xFF360292, 2},
            {0xFFFCFCFC, 0xFFEEEEEE, 22, 0xFFE1E1E1, 0xFFE3E3E3, 0xFFEDEDED, 0xFFF6F6F6, 0xFFFAFAFA, 0xFFEEEEEE, 0xFFE3E3E3}, {0xFF067F8D, 0xFF2A042E, 2}, {0xFFF5F5F5, 0xFFE5E5E5, 22, 0xFFD5D5D5, 0xFFCBCBCB, 0xFFD7D7D7, 0xFFE3E3E3, 0xFFE4E4E4, 0xFFDADADA, 0xFFD0D0D0},
            {0xFFA4A4A4, 0xFFC4C4C4, 22, 0xFFE4E4E4, 0xFFF2F2F2, 0xFFD6D6D6, 0xFFC9C9C9, 0xFFEBEBEB, 0xFFFFFFFF, 0xFFFFFFFF}, {0xFF04807D, 0xFF8AC446, 23}};
    /** Ready colour families, dark to light. */
    static final int[][] PALETTES = {
            {0xFF211B1A, 0xFF382A28, 0xFF60433D, 0xFF916B60, 0xFFC1A094, 0xFFE8D8CE},
            {0xFF17251F, 0xFF344B3A, 0xFF65745A, 0xFFA6A078, 0xFFD6C99A, 0xFFF1EBDD},
            {0xFF1D1015, 0xFF421B29, 0xFF702B40, 0xFFA64C61, 0xFFD28B96, 0xFFF1DDE0},
            {0xFF111522, 0xFF1E263B, 0xFF303D59, 0xFF536684, 0xFF98A9C4, 0xFFDCE3EF}};
    static final String[] KINDS = {"Doğrusal", "Dikey", "Çapraz", "Radyal", "Üstte radyal", "Yanda radyal", "Açı",
            "Yansıtılmış", "Elmas", "Oval", "Dikdörtgen", "Koni", "Sarmal", "Işınlar", "Halkalar", "Şeritler", "Serbest"};
    /** The number each of those types is stored as; 7–11 belong to metal, foil, pastel and many-colour values. */
    static final int[] KIND_IDS = {0, 1, 2, 3, 4, 5, 6, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21};

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static int CARD = 0xFFFFFFFF;
    /** Writing and marks laid on the accent colour. */
    static int ON = 0xFFFFFFFF;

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
        if (Theme.night) i.setColorFilter(INK);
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
        if (v.length < 4 || (v[2] != 10 && v[2] != 11 && v[2] != 22)) return new int[]{v[0], v[1]};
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
            r.addView(divider(c));
            int[][] blends = {{0, 2}, {1, 3}, {2, 4}, {3, 5}, {0, 4}, {1, 5}};
            for (int[] family : PALETTES)
                for (int i = 0; i < family.length; i++) {
                    int[] value = grad ? new int[]{family[blends[i][0]], family[blends[i][1]], 1} : new int[]{family[i]};
                    boolean on = java.util.Arrays.equals(value, now[0]);
                    r.addView(dot(c, value, on, v -> { now[0] = value.clone(); set.accept(value.clone()); fill[0].run(); }));
                }
            hs.addView(r);
            line.addView(hs, new LinearLayout.LayoutParams(0, -2, 1));
            Runnable fromPicture = eyedropper == null ? null : () -> eyedropper.accept(first -> {
                keep(c, first, true);
                now[0] = new int[]{first};
                set.accept(now[0].clone());
                fill[0].run();
            });
            Runnable edit = () -> GradientEditor.open(c, now[0], made -> {
                keepGradients(c, java.util.Collections.singletonList(made));
                now[0] = made.clone();
                set.accept(made.clone());
                fill[0].run();
            });
            ImageView add = round(c, "plus", 44, CHIP, v -> {
                if (grad) edit.run();
                else picker(c, now[0][0], first -> {
                    keep(c, first, true);
                    now[0] = new int[]{first};
                    set.accept(now[0].clone());
                    fill[0].run();
                }, fromPicture);
            });
            line.addView(add);
            ((LinearLayout.LayoutParams) add.getLayoutParams()).leftMargin = dp(c, 8);
            content.addView(line);
            if (!grad) return;
            HorizontalScrollView tiles = new HorizontalScrollView(c);
            tiles.setHorizontalScrollBarEnabled(false);
            LinearLayout tr = row(c);
            int[] base = now[0].length > 1 ? now[0] : new int[]{0xFF98CC48, 0xFF007C7C};
            for (int i = 0; i < KINDS.length; i++) {
                int[] value = {base[0], base[1], KIND_IDS[i]};
                int is = now[0].length > 2 ? now[0][2] : -1;
                if (is == GradientValue.KIND) {
                    GradientValue turned = GradientValue.of(now[0]);
                    turned.home(KIND_IDS[i]);
                    value = turned.value();
                    is = now[0][3];
                }
                int[] chosen = value;
                boolean on = (is == 22 || is == 23 ? 2 : is == 10 ? 0 : is == 11 ? 1 : is) == KIND_IDS[i];
                LinearLayout cell = column(c);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                View tile = new View(c) {
                    @Override protected void onDraw(Canvas canvas) {
                        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                        float inset = on ? dp(c, 4) : 0;
                        RectF box = new RectF(inset, inset, getWidth() - inset, getHeight() - inset);
                        p.setShader(Render.shader(chosen, box));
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
                cell.setOnClickListener(v -> { now[0] = chosen.clone(); set.accept(chosen.clone()); fill[0].run(); });
                tr.addView(cell, dp(c, 66), -2);
            }
            tiles.addView(tr);
            content.addView(tiles);
            ((LinearLayout.LayoutParams) tiles.getLayoutParams()).topMargin = dp(c, 10);
        };
        if (gradients) box.addView(segmented(c, new String[]{"Renk", "Gradyan"}, new String[]{"palette", "gradient"},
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
                if (value.length == 1 && value[0] >>> 24 == 0) {       // see-through: a chequer board
                    Path round = new Path();
                    round.addCircle(r, r, in, Path.Direction.CW);
                    canvas.save();
                    canvas.clipPath(round);
                    float q = dp(c, 6);
                    for (int y = 0; y * q < 2 * r; y++)
                        for (int x = 0; x * q < 2 * r; x++) {
                            p.setColor((x + y) % 2 == 0 ? 0xFFFFFFFF : 0xFFDDDDDD);
                            canvas.drawRect(x * q, y * q, x * q + q, y * q + q, p);
                        }
                    canvas.restore();
                    return;
                }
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
    static void picker(Context c, int start, IntConsumer done) { picker(c, start, done, null); }

    static void picker(Context c, int start, IntConsumer done, Runnable fromPicture) {
        float[] hsv = new float[3];
        Color.colorToHSV(start, hsv);
        LinearLayout v = column(c);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        v.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), 0);
        View preview = new View(c);
        EditText code = new EditText(c);
        code.setSingleLine();
        code.setTextSize(14);
        code.setGravity(Gravity.CENTER);
        code.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        View wheel = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - dp(c, 4);
                int[] around = new int[7];
                for (int i = 0; i < 7; i++) around[i] = Color.HSVToColor(new float[]{i * 60 % 360, 1, 1});
                p.setStyle(Paint.Style.FILL);
                p.setShader(new android.graphics.SweepGradient(cx, cy, around, null));
                canvas.drawCircle(cx, cy, r, p);
                p.setShader(new android.graphics.RadialGradient(cx, cy, r, 0xFFFFFFFF, 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, r, p);
                p.setShader(null);
                double a = Math.toRadians(hsv[0]);
                float x = cx + (float) Math.cos(a) * hsv[1] * r, y = cy + (float) Math.sin(a) * hsv[1] * r;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(c, 3));
                p.setColor(0xFFFFFFFF);
                canvas.drawCircle(x, y, dp(c, 9), p);
                p.setStrokeWidth(dp(c, 1));
                p.setColor(0xFF000000);
                canvas.drawCircle(x, y, dp(c, 11), p);
            }
        };
        LinearLayout[] bars = new LinearLayout[2];
        Runnable show = () -> {
            int now = Color.HSVToColor(hsv);
            preview.setBackground(round(c, now, 24));
            code.setText(String.format(java.util.Locale.US, "#%06X", now & 0xFFFFFF));
            wheel.invalidate();
        };
        wheel.setOnTouchListener((view, e) -> {
            view.getParent().requestDisallowInterceptTouchEvent(true);
            float cx = view.getWidth() / 2f, cy = view.getHeight() / 2f, r = Math.min(cx, cy) - dp(c, 4);
            float x = e.getX() - cx, y = e.getY() - cy;
            hsv[0] = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
            hsv[1] = (float) Math.min(1, Math.hypot(x, y) / r);
            if (hsv[2] < .15f) {                       // from black, a touched colour should be seen
                hsv[2] = 1;
                ((IntConsumer) bars[1].getTag()).accept(100);
            }
            ((IntConsumer) bars[0].getTag()).accept(Math.round(hsv[1] * 100));
            show.run();
            return true;
        });
        code.setOnEditorActionListener((t, id, e) -> {
            String typed = code.getText().toString().trim().replace("#", "");
            if (typed.matches("[0-9a-fA-F]{6}")) {
                Color.colorToHSV(0xFF000000 | Integer.parseInt(typed, 16), hsv);
                ((IntConsumer) bars[0].getTag()).accept(Math.round(hsv[1] * 100));
                ((IntConsumer) bars[1].getTag()).accept(Math.round(hsv[2] * 100));
                show.run();
            }
            return false;
        });
        LinearLayout head = row(c);
        head.addView(preview, dp(c, 44), dp(c, 44));
        head.addView(code, dp(c, 130), -2);
        ((LinearLayout.LayoutParams) code.getLayoutParams()).leftMargin = dp(c, 10);
        v.addView(head, -2, -2);
        v.addView(wheel, dp(c, 210), dp(c, 210));
        String[] names = {"Doygunluk", "Parlaklık"};
        for (int i = 0; i < 2; i++) {
            final int k = i + 1;
            bars[i] = slider(c, names[i], 0, 100, Math.round(hsv[k] * 100), n -> {
                hsv[k] = n / 100f;
                show.run();
            });
            v.addView(bars[i], -1, -2);
        }
        show.run();
        ScrollView fits = new ScrollView(c);
        fits.addView(v);
        AlertDialog.Builder ask = new Ask(c).setView(fits)
                .setPositiveButton("Tamam", (d, w) -> done.accept(Color.HSVToColor(hsv)))
                .setNegativeButton("İptal", null);
        if (fromPicture != null) ask.setNeutralButton("Resimden al", (d, w) -> fromPicture.run());
        ask.show();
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
