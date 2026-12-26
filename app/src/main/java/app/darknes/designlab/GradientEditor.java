package app.darknes.designlab;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Random;
import java.util.function.Consumer;

/** The full screen gradient editor: points on the preview, a bar of colours, then style, ready colours and blending. */
final class GradientEditor {
    private static final String[] READY = {"Altın", "Gümüş", "Krom", "Bakır", "Gökkuşağı", "Gün batımı", "Okyanus", "Ateş",
            "Neon", "Pastel", "Orman", "Solma"};
    private static final float[][] AT = {{0, .3f, .55f, .76f, 1}, {0, .3f, .55f, .72f, 1}, {0, .48f, .5f, .78f, 1},
            {0, .3f, .55f, .76f, 1}, {0, .2f, .4f, .6f, .8f, 1}, {0, .4f, .7f, 1}, {0, .45f, .75f, 1}, {0, .35f, .7f, 1},
            {0, .5f, 1}, {0, .33f, .66f, 1}, {0, .55f, 1}, {0, 1}};
    private static final int[][] TONES = {{0xFF7A5A14, 0xFFF7E27A, 0xFFB98A2E, 0xFFFFF4B8, 0xFF8F6A1E},
            {0xFF63676D, 0xFFF4F5F7, 0xFF9A9EA6, 0xFFFFFFFF, 0xFF70747A}, {0xFF23262B, 0xFFFFFFFF, 0xFF3A4550, 0xFFBFD7EA, 0xFFFFFFFF},
            {0xFF5E2C17, 0xFFE8A277, 0xFF9A4B28, 0xFFF7C9A8, 0xFF73391F},
            {0xFFFF3B30, 0xFFFF9F1C, 0xFFFFE135, 0xFF2EC477, 0xFF2E86FF, 0xFF8B3DFF},
            {0xFF2D1457, 0xFFB83268, 0xFFFF6B45, 0xFFFFD06B}, {0xFF03224C, 0xFF0A6FB8, 0xFF35C4D6, 0xFFD9FBF4},
            {0xFF3A0303, 0xFFC21807, 0xFFFF7A00, 0xFFFFE066}, {0xFF00F0FF, 0xFF7A00FF, 0xFFFF00C8},
            {0xFFFFD1DC, 0xFFFFF5B8, 0xFFC9F2D0, 0xFFC7DBFF}, {0xFF0B2E13, 0xFF2F7D32, 0xFFA9D86E}, {0xFF000000, 0x00FFFFFF}};

    private final Context c;
    private final GradientValue g;
    private final Dialog dialog;
    private final LinearLayout page;
    private final View preview, bar;
    private Bitmap shown;
    private GradientValue.Stop picked;
    private int tab;

    static void open(Context c, int[] start, Consumer<int[]> save) { new GradientEditor(c, start, save); }

    private GradientEditor(Context c, int[] start, Consumer<int[]> save) {
        this.c = c;
        g = GradientValue.of(start);
        picked = g.stops.get(g.stops.size() - 1);
        dialog = new Dialog(c, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(c);
        root.setBackgroundColor(Ui.BG);

        LinearLayout head = Ui.row(c);
        head.setPadding(dp(12), dp(10), dp(12), dp(10));
        head.setBackground(Ui.sheet(c, true));
        View mark = Icons.view(c, "palette-outline", Ui.INK);
        head.addView(mark, dp(28), dp(28));
        TextView title = bold("Gradyan", 21);
        title.setPadding(dp(12), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView no = bold("İptal", 14);
        no.setTextColor(Ui.GREEN);
        no.setPadding(dp(16), dp(10), dp(16), dp(10));
        no.setOnClickListener(v -> dialog.dismiss());
        head.addView(no);
        TextView yes = bold("Kaydet", 14);
        yes.setTextColor(Color.WHITE);
        yes.setGravity(Gravity.CENTER);
        yes.setBackground(Ui.round(c, Ui.GREEN, 22));
        yes.setOnClickListener(v -> { save.accept(g.value()); dialog.dismiss(); });
        head.addView(yes, dp(92), dp(40));
        root.addView(head);
        root.addView(Dress.rule(a, 0));

        LinearLayout body = Ui.column(c);
        body.setPadding(dp(12), dp(8), dp(12), dp(20));
        preview = preview();
        int tall = Math.min(c.getResources().getDisplayMetrics().widthPixels - dp(24),
                Math.round(c.getResources().getDisplayMetrics().heightPixels * .38f));
        body.addView(preview, -1, tall);
        bar = bar();
        body.addView(bar, -1, dp(60));

        LinearLayout tools = Ui.row(c);
        tools.setGravity(Gravity.CENTER);
        tool(tools, "plus", this::add);
        tool(tools, "trash-can-outline", () -> {
            if (g.stops.size() <= 2) return;
            int i = g.stops.indexOf(picked);
            g.stops.remove(picked);
            picked = g.stops.get(Math.max(0, i - 1));
            changed();
        });
        tool(tools, "chevron-left", () -> move(-.02f));
        tool(tools, "format-color-fill", this::pick);
        tool(tools, "chevron-right", () -> move(.02f));
        tool(tools, "palette-outline", this::swatches);
        body.addView(tools);

        page = Ui.column(c);
        LinearLayout tabs = Ui.segmented(c, new String[]{"Stil", "Renkler", "Karıştırma"}, null, 0, k -> { tab = k; fill(); });
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(10);
        body.addView(tabs, tp);
        body.addView(page);
        ScrollView sv = new ScrollView(c);
        sv.addView(body);
        root.addView(sv, -1, -1);

        dialog.setContentView(root);
        Press.watch(dialog.getWindow());
        Window w = dialog.getWindow();
        w.setStatusBarColor(Ui.BAR);
        w.setNavigationBarColor(Ui.BAR);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        redraw(false);
        fill();
        Press.show(dialog);
    }

    // ---------- changes ----------

    private void redraw(boolean moving) {
        float w = preview.getWidth(), h = preview.getHeight();
        if (w < 1) { w = c.getResources().getDisplayMetrics().widthPixels - dp(24); h = w; }
        float scale = (moving ? 180 : 420) / Math.max(w, h);
        shown = g.picture(Math.max(2, Math.round(w * scale)), Math.max(2, Math.round(h * scale)));
        preview.invalidate();
        bar.invalidate();
    }

    private void changed() {
        g.sort();
        redraw(false);
        fill();
    }

    private void add() {
        if (g.stops.size() >= 12) return;
        g.sort();
        int i = g.stops.indexOf(picked), j = i + 1 < g.stops.size() ? i + 1 : i - 1;
        float at = (picked.at + g.stops.get(j).at) / 2;
        picked = new GradientValue.Stop(at, g.color(at));
        g.stops.add(picked);
        changed();
    }

    private void move(float by) {
        picked.at = Math.max(0, Math.min(1, picked.at + by));
        changed();
    }

    private void set(int color) {
        picked.color = color;
        changed();
    }

    private void pick() {
        Ui.picker(c, picked.color, this::set, Ui.eyedropper == null ? null : () -> Ui.eyedropper.accept(this::set));
    }

    private void swatches() {
        LinearLayout grid = Ui.column(c);
        grid.setPadding(dp(14), dp(16), dp(14), dp(6));
        AlertDialog ask = new Ask(c).setView(grid).setNegativeButton("Kapat", null).create();
        LinearLayout row = null;
        for (int i = 0; i < Ui.COLORS.length; i++) {
            if (i % 6 == 0) grid.addView(row = Ui.row(c));
            int color = Ui.COLORS[i];
            View dot = new View(c);
            GradientDrawable d = Ui.round(c, color, 20);
            d.setStroke(dp(1), Ui.LINE);
            dot.setBackground(d);
            dot.setOnClickListener(v -> { ask.dismiss(); set(color); });
            LinearLayout cell = Ui.column(c);
            cell.setGravity(Gravity.CENTER);
            cell.addView(dot, dp(38), dp(38));
            row.addView(cell, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        ask.show();
    }

    // ---------- the preview with its two points ----------

    private View preview() {
        return new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            int held = -1;

            @Override protected void onSizeChanged(int w, int h, int ow, int oh) { post(() -> redraw(false)); }

            @Override protected void onDraw(Canvas canvas) {
                if (shown == null) return;
                float w = getWidth(), h = getHeight();
                Path round = new Path();
                round.addRoundRect(0, 0, w, h, dp(22), dp(22), Path.Direction.CW);
                canvas.save();
                canvas.clipPath(round);
                chequer(canvas, 0, 0, w, h);
                canvas.drawBitmap(shown, null, new RectF(0, 0, w, h), p);
                canvas.restore();
                float ax = g.p[0] * w, ay = g.p[1] * h, bx = g.p[2] * w, by = g.p[3] * h;
                double angle = Math.atan2(by - ay, bx - ax);
                for (int pass = 0; pass < 2; pass++) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    p.setStrokeWidth(dp(pass == 0 ? 5 : 2.5f));
                    p.setColor(pass == 0 ? 0x66000000 : 0xFFFFFFFF);
                    canvas.drawLine(ax, ay, bx, by, p);
                    for (int i = 1; i <= 3; i++) {
                        float x = ax + (bx - ax) * i / 3.4f, y = ay + (by - ay) * i / 3.4f;
                        for (int side = -1; side <= 1; side += 2)
                            canvas.drawLine(x, y, x - (float) Math.cos(angle + side * .65) * dp(8), y - (float) Math.sin(angle + side * .65) * dp(8), p);
                    }
                }
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 2; i++) {
                    float x = Math.max(dp(14), Math.min(w - dp(14), i == 0 ? ax : bx)), y = Math.max(dp(14), Math.min(h - dp(14), i == 0 ? ay : by));
                    p.setColor(0x66000000);
                    canvas.drawCircle(x, y, dp(14), p);
                    p.setColor(Color.WHITE);
                    canvas.drawCircle(x, y, dp(12.5f), p);
                    p.setColor(g.color(i));
                    canvas.drawCircle(x, y, dp(9), p);
                }
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                float x = e.getX() / getWidth(), y = e.getY() / getHeight();
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    double a = Math.hypot((x - g.p[0]) * getWidth(), (y - g.p[1]) * getHeight());
                    double b = Math.hypot((x - g.p[2]) * getWidth(), (y - g.p[3]) * getHeight());
                    held = a < b ? 0 : 2;
                }
                if (held < 0) return false;
                g.p[held] = Math.max(0, Math.min(1, x));
                g.p[held + 1] = Math.max(0, Math.min(1, y));
                boolean up = e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL;
                redraw(!up);
                if (up) held = -1;
                return true;
            }
        };
    }

    // ---------- the bar with its stops ----------

    private View bar() {
        return new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            boolean holding;

            private float x(float at) { return dp(16) + at * (getWidth() - dp(32)); }

            @Override protected void onDraw(Canvas canvas) {
                RectF track = new RectF(x(0), dp(10), x(1), dp(40));
                chequer(canvas, track.left, track.top, track.right, track.bottom);
                for (int i = 0; i < 160; i++) {
                    float left = track.left + track.width() * i / 160, right = track.left + track.width() * (i + 1) / 160;
                    p.setColor(g.color(i / 159f));
                    canvas.drawRect(left, track.top, right + 1, track.bottom, p);
                }
                for (GradientValue.Stop s : g.stops) {
                    float at = x(s.at);
                    Path flag = new Path();
                    flag.moveTo(at - dp(13), dp(7));
                    flag.lineTo(at + dp(13), dp(7));
                    flag.lineTo(at + dp(13), dp(42));
                    flag.lineTo(at, dp(56));
                    flag.lineTo(at - dp(13), dp(42));
                    flag.close();
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(Color.WHITE);
                    canvas.drawPath(flag, p);
                    p.setColor(s.color);
                    canvas.drawRect(at - dp(11), dp(9), at + dp(11), dp(40), p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(s == picked ? 3 : 1));
                    p.setColor(s == picked ? Ui.GREEN : Ui.EDGE);
                    canvas.drawPath(flag, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }

            @Override public boolean onTouchEvent(MotionEvent e) {
                float at = Math.max(0, Math.min(1, (e.getX() - dp(16)) / (getWidth() - dp(32))));
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    holding = false;
                    float near = dp(22);
                    for (GradientValue.Stop s : g.stops)
                        if (Math.abs(x(s.at) - e.getX()) < near) {
                            near = Math.abs(x(s.at) - e.getX());
                            picked = s;
                            holding = true;
                        }
                    if (!holding && g.stops.size() < 12) {              // a touch on an empty place adds a colour there
                        g.sort();
                        picked = new GradientValue.Stop(at, g.color(at));
                        g.stops.add(picked);
                        holding = true;
                    }
                }
                if (!holding) return true;
                picked.at = at;
                g.sort();
                if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) changed();
                else redraw(true);
                return true;
            }
        };
    }

    private void chequer(Canvas canvas, float left, float top, float right, float bottom) {
        Paint p = new Paint();
        float q = dp(8);
        for (int y = 0; top + y * q < bottom; y++)
            for (int x = 0; left + x * q < right; x++) {
                p.setColor((x + y) % 2 == 0 ? 0xFFFFFFFF : 0xFFDDDDDD);
                canvas.drawRect(left + x * q, top + y * q, Math.min(right, left + x * q + q), Math.min(bottom, top + y * q + q), p);
            }
    }

    // ---------- the three pages ----------

    private void fill() {
        page.removeAllViews();
        if (tab == 0) styles();
        else if (tab == 1) ready();
        else blending();
    }

    private void styles() {
        hint("Stil", "Taşımak için önizlemedeki noktaları sürükleyin");
        LinearLayout row = null;
        for (int i = 0; i < Ui.KINDS.length; i++) {
            if (i % 6 == 0) page.addView(row = Ui.row(c));
            int kind = Ui.KIND_IDS[i];
            GradientValue one = GradientValue.of(g.value());
            one.home(kind);
            row.addView(tile(Ui.KINDS[i], one.picture(72, 72), dp(52), kind == g.type, () -> { g.home(kind); changed(); }),
                    new LinearLayout.LayoutParams(0, -2, 1));
        }
        for (int i = Ui.KINDS.length; i % 6 != 0; i++) row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private void ready() {
        LinearLayout top = Ui.row(c);
        top.setPadding(0, dp(10), 0, dp(6));
        LinearLayout names = Ui.column(c);
        names.addView(bold("Hazır renkler", 15));
        names.addView(Ui.text(c, "Kullanmak için dokunun, stil korunur", 12));
        top.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        TextView dice = bold("Rastgele", 13);
        dice.setGravity(Gravity.CENTER);
        dice.setBackground(Ui.round(c, Ui.LIGHT, 22));
        dice.setOnClickListener(v -> {
            Random r = new Random();
            g.stops.clear();
            int count = 2 + r.nextInt(3);
            float hue = r.nextFloat() * 360;
            for (int i = 0; i < count; i++)
                g.stops.add(new GradientValue.Stop(i / (count - 1f), Color.HSVToColor(new float[]{
                        (hue + i * (30 + r.nextInt(60))) % 360, .55f + r.nextFloat() * .4f, .7f + r.nextFloat() * .3f})));
            picked = g.stops.get(0);
            changed();
        });
        top.addView(dice, dp(96), dp(40));
        page.addView(top);
        LinearLayout row = null;
        for (int i = 0; i < READY.length; i++) {
            if (i % 5 == 0) page.addView(row = Ui.row(c));
            int k = i;
            GradientValue one = new GradientValue();
            one.home(0);
            for (int j = 0; j < AT[i].length; j++) one.stops.add(new GradientValue.Stop(AT[i][j], TONES[i][j]));
            row.addView(tile(READY[i], one.picture(96, 42), dp(36), false, () -> {
                g.stops.clear();
                for (int j = 0; j < AT[k].length; j++) g.stops.add(new GradientValue.Stop(AT[k][j], TONES[k][j]));
                picked = g.stops.get(0);
                changed();
            }), new LinearLayout.LayoutParams(0, -2, 1));
        }
        for (int i = READY.length; i % 5 != 0; i++) row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));

        TextView mine = bold("Gradyanlarım", 15);
        mine.setPadding(0, dp(14), 0, dp(4));
        page.addView(mine);
        LinearLayout saved = null;
        java.util.List<int[]> all = Ui.keptGradients(c);
        for (int i = 0; i < Math.min(40, all.size()); i++) {
            if (i % 5 == 0) page.addView(saved = Ui.row(c));
            int[] v = all.get(i);
            GradientValue one = GradientValue.of(v);
            saved.addView(tile("", one.picture(96, 42), dp(36), false, () -> {
                GradientValue from = GradientValue.of(v);
                g.stops.clear();
                g.stops.addAll(from.stops);
                picked = g.stops.get(0);
                changed();
            }), new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (saved != null)
            for (int i = Math.min(40, all.size()); i % 5 != 0; i++) saved.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        if (c instanceof MainActivity) {
            TextView load = Ui.text(c, "Photoshop .grd dosyası içe aktar", 13);
            load.setTextColor(Ui.GREEN);
            load.setPadding(dp(14), dp(12), dp(14), dp(12));
            load.setBackground(Ui.round(c, Ui.BAR, 20));
            load.setOnClickListener(v -> { dialog.dismiss(); ((MainActivity) c).importAdobe(); });
            page.addView(load);
        }
    }

    private void blending() {
        LinearLayout repeat = Ui.segmented(c, new String[]{"Bir kez", "Tekrarla", "Ayna"}, null, g.repeat,
                k -> { g.repeat = k; redraw(false); });
        LinearLayout blend = Ui.segmented(c, new String[]{"Eşit", "Yumuşat", "Canlı", "Adımlar"}, null, g.blend,
                k -> { g.blend = k; redraw(false); });
        for (LinearLayout one : new LinearLayout[]{repeat, blend}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = dp(16);
            page.addView(one, p);
        }
    }

    // ---------- pieces ----------

    private View tile(String name, Bitmap picture, int height, boolean on, Runnable run) {
        LinearLayout cell = Ui.column(c);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(3), dp(4), dp(3), dp(4));
        View v = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float inset = on ? dp(4) : 0;
                RectF box = new RectF(inset, inset, getWidth() - inset, getHeight() - inset);
                Path round = new Path();
                round.addRoundRect(box, dp(10), dp(10), Path.Direction.CW);
                canvas.save();
                canvas.clipPath(round);
                chequer(canvas, box.left, box.top, box.right, box.bottom);
                canvas.drawBitmap(picture, null, box, p);
                canvas.restore();
                if (!on) return;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2.5f));
                p.setColor(Ui.GREEN);
                canvas.drawRoundRect(dp(1.5f), dp(1.5f), getWidth() - dp(1.5f), getHeight() - dp(1.5f), dp(12), dp(12), p);
                p.setStyle(Paint.Style.FILL);
            }
        };
        cell.addView(v, dp(52), height);
        if (!name.isEmpty()) {
            TextView t = Ui.text(c, name, 11);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine();
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (on) t.setTextColor(Ui.GREEN);
            cell.addView(t);
        }
        cell.setOnClickListener(x -> run.run());
        return cell;
    }

    private void tool(LinearLayout row, String icon, Runnable run) {
        LinearLayout round = Ui.row(c);
        round.setGravity(Gravity.CENTER);
        round.setBackground(Ui.round(c, Ui.CHIP, 24));
        round.addView(Icons.view(c, icon, Ui.INK), dp(22), dp(22));
        round.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
        p.setMargins(dp(5), dp(6), dp(5), 0);
        row.addView(round, p);
    }

    private void hint(String name, String about) {
        LinearLayout r = Ui.row(c);
        r.setPadding(0, dp(12), 0, dp(6));
        r.addView(bold(name, 15));
        TextView t = Ui.text(c, about, 12);
        t.setPadding(dp(10), 0, 0, 0);
        r.addView(t);
        page.addView(r);
    }

    private TextView bold(String s, int sp) {
        TextView t = Ui.text(c, s, sp);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(float v) { return Ui.dp(c, v); }
}
