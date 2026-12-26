package app.darknes.designlab;

import android.app.Dialog;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Random;

/** The drawing studio: tools, brushes, colours and guides. */
final class DrawScreen {
    /** name, category, then size factor %, hardness, roundness, angle, spacing %, scatter, taper %, turns with stroke */
    private static final Object[][] BRUSHES = {
            {"Ink pen", "Pens", 100, 100, 100, 0, 6, 0, 60, 0}, {"Technical pen", "Pens", 100, 100, 100, 0, 6, 0, 0, 0},
            {"Brush pen", "Pens", 110, 100, 100, 0, 5, 0, 100, 0}, {"Gel pen", "Pens", 100, 80, 100, 0, 6, 0, 0, 0},
            {"Pencil", "Pencils", 70, 40, 100, 0, 8, 25, 0, 0}, {"Graphite", "Pencils", 140, 10, 100, 0, 10, 45, 0, 0},
            {"Italic marker", "Ink & calligraphy", 120, 100, 20, 45, 4, 0, 0, 0}, {"Dip pen", "Ink & calligraphy", 100, 100, 35, 40, 4, 0, 80, 0},
            {"Sumi brush", "Ink & calligraphy", 160, 30, 50, 0, 5, 10, 100, 1},
            {"Marker", "Markers", 180, 100, 100, 0, 8, 0, 0, 0}, {"Highlighter", "Markers", 220, 100, 25, 80, 5, 0, 0, 0},
            {"Soft paint", "Paint", 220, 0, 100, 0, 8, 0, 0, 0}, {"Chalk", "Paint", 160, 60, 100, 0, 30, 60, 0, 0},
            {"Spray", "Paint", 60, 20, 100, 0, 25, 300, 0, 0},
            // figure brushes: the name picks the shape from Figures
            {"Kelebek", "Figürler", 300, 100, 100, 0, 130, 40, 0, 0}, {"Yaprak", "Figürler", 280, 100, 100, 0, 90, 60, 0, 0},
            {"Yıldız", "Figürler", 260, 100, 100, 0, 120, 60, 0, 0}, {"Kalp", "Figürler", 260, 100, 100, 0, 120, 40, 0, 0},
            {"Çiçek", "Figürler", 280, 100, 100, 0, 120, 50, 0, 0}, {"Kar tanesi", "Figürler", 260, 100, 100, 0, 130, 80, 0, 0},
            {"Damla", "Figürler", 220, 100, 100, 0, 120, 30, 0, 0}, {"Işıltı", "Figürler", 240, 100, 100, 0, 110, 120, 0, 0}};
    private static final String[] NIB = {"Size %", "Hardness", "Roundness", "Angle", "Spacing %", "Scatter", "Taper %"};
    private static final int[] NIB_MIN = {10, 0, 5, 0, 1, 0, 0}, NIB_MAX = {400, 100, 100, 180, 100, 300, 100};

    private final MainActivity a;
    private final Dialog dialog;
    private final int cw, ch;
    private final Bitmap under, ink, stroke;
    private final ArrayDeque<Bitmap> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private final ArrayList<float[]> points = new ArrayList<>();
    private final String[] tools = {"Brush", "Eraser", "Pen", "Lazy", "Arc", "Fill", "Gradient"};
    private final String[] toolIcons = {"draw", "erase", "bezier", "lazy", "arc", "fill", "gradient"};
    private final float[] nib = new float[7];
    private boolean turns, grid, mirror, shapes = true, used;
    private int tool = 0, tab = 0, brush = 0, size = 15, opacity = 100;
    private String category = "Pens";
    private int[] color = {0xFF000000};
    private float x0, y0, lx, ly, travelled, finger[] = new float[2];
    private boolean down;
    private float gap;
    private BoardView board;
    private LinearLayout panel, bar;
    private final Random random = new Random(1);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable snapShape = this::detectShape;

    static void open(MainActivity a) { new DrawScreen(a).show(); }

    private DrawScreen(MainActivity a) {
        this.a = a;
        cw = a.current().w;
        ch = a.current().h;
        under = Render.bitmap(a.current(), Math.max(cw, ch));
        ink = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        stroke = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
        dialog = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        choose(0);
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private String custom;              // one of the user's own tips, instead of a built-in brush
    private static final String MINE = "Benim";

    private void chooseMine(String name) {
        custom = name;
        float[] start = {100, 100, 100, 0, 100, 0, 0};
        System.arraycopy(start, 0, nib, 0, 7);
        turns = false;
    }

    private void choose(int i) {
        custom = null;
        brush = i;
        for (int k = 0; k < 7; k++) nib[k] = (Integer) BRUSHES[i][k + 2];
        turns = (Integer) BRUSHES[i][9] == 1;
    }

    private void show() {
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout head = Ui.column(a);
        head.setBackground(Ui.sheet(a, true));
        head.setPadding(dp(12), dp(8), dp(12), dp(10));
        LinearLayout title = Ui.row(a);
        title.setBackground(Ui.border(a, Ui.BAR, 34));
        title.setPadding(dp(6), dp(6), dp(6), dp(6));
        title.addView(Ui.round(a, "close", 42, Ui.CHIP, v -> dialog.dismiss()));
        TextView name = Ui.text(a, "Draw", 18);
        name.setGravity(Gravity.CENTER);
        title.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        title.addView(Ui.round(a, "check", 42, Ui.ACCENT, v -> {
            flush();
            if (used) a.addImage(ink, Math.max(cw, ch));
            dialog.dismiss();
        }));
        head.addView(title);
        bar = Ui.row(a);
        bar.setGravity(Gravity.CENTER);
        bar.setBackground(Ui.border(a, Ui.BAR, 30));
        head.addView(bar, -1, dp(52));
        ((LinearLayout.LayoutParams) bar.getLayoutParams()).topMargin = dp(6);
        root.addView(head);

        board = new BoardView(a, ink) {
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(tool == 1 ? 255 : opacity * 255 / 100);
                if (tool != 1) c.drawBitmap(stroke, toScreen, p);
                c.save();
                c.concat(toScreen);
                p.setAlpha(255);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2);
                p.setColor(0x66000000);
                if (grid) for (int i = 1; i < 4; i++) {
                    c.drawLine(cw * i / 4f, 0, cw * i / 4f, ch, p);
                    c.drawLine(0, ch * i / 4f, cw, ch * i / 4f, p);
                }
                p.setColor(0xFF3B82F6);
                if (mirror) c.drawLine(cw / 2f, 0, cw / 2f, ch, p);
                if (down && tool == 3) {       // the string of the lazy brush
                    p.setStrokeWidth(4);
                    c.drawCircle(finger[0], finger[1], 90, p);
                    c.drawLine(lx, ly, finger[0], finger[1], p);
                }
                p.setStyle(Paint.Style.FILL);
                if (tool == 2) for (float[] q : points) c.drawCircle(q[0], q[1], 14, p);
                c.restore();
            }
        };
        board.margin = .97f;
        board.back = under;
        board.brush = () -> tool == 0 || tool == 1 || tool == 3 ? Math.max(3, size * board.scale() / 2f) : 0f;
        board.touch = this::touch;
        root.addView(board, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout foot = Ui.column(a);
        foot.setBackground(Ui.sheet(a, false));
        ScrollView sv = new ScrollView(a);
        panel = Ui.column(a);
        panel.setPadding(dp(16), dp(12), dp(16), dp(16));
        sv.addView(panel);
        foot.addView(sv);
        root.addView(foot, -1, dp(290));
        dialog.setContentView(root);
        Press.watch(dialog.getWindow());
        fillBar();
        fillPanel();
        Press.show(dialog);
        Window w = dialog.getWindow();
        w.setStatusBarColor(Ui.BAR);
        w.setNavigationBarColor(Ui.BAR);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    private void fillBar() {
        bar.removeAllViews();
        add("undo", false, () -> history(undo, redo));
        add("redo", false, () -> history(redo, undo));
        bar.addView(Ui.divider(a));
        add("draw", tool == 0, () -> pick(0));
        add("erase", tool == 1, () -> pick(1));
        View dot = new View(a);
        dot.setBackground(Ui.border(a, color[0], 20));
        dot.setOnClickListener(v -> { tab = 2; fillPanel(); });
        bar.addView(dot, dp(32), dp(32));
        bar.addView(Ui.divider(a));
        add("trash", false, () -> { remember(); ink.eraseColor(0); points.clear(); board.invalidate(); });
        add("grid", grid, () -> { grid = !grid; fillBar(); board.invalidate(); });
    }

    private void add(String icon, boolean on, Runnable action) {
        bar.addView(Ui.round(a, icon, 40, on ? Ui.ACCENT : Ui.BAR, v -> action.run()));
    }

    private void pick(int t) {
        flush();
        tool = t;
        points.clear();
        fillBar();
        fillPanel();
        board.invalidate();
    }

    private void fillPanel() {
        panel.removeAllViews();
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = Ui.row(a);
        for (int i = 0; i < tools.length; i++) {
            final int k = i;
            LinearLayout cell = Ui.column(a);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView icon = Ui.icon(a, toolIcons[i]);
            icon.setPadding(dp(13), dp(13), dp(13), dp(13));
            icon.setBackground(Ui.round(a, tool == i ? Ui.GREEN : Ui.CHIP, 18));
            if (tool == i) icon.setColorFilter(Color.WHITE);
            cell.addView(icon, dp(50), dp(50));
            TextView t = Ui.text(a, tools[i], 11);
            t.setGravity(Gravity.CENTER);
            if (tool == i) t.setTextColor(Ui.GREEN);
            cell.addView(t);
            cell.setOnClickListener(v -> pick(k));
            r.addView(cell, dp(62), -2);
        }
        hs.addView(r);
        panel.addView(hs);
        panel.addView(Ui.slider(a, "Pen Size", 1, 150, size, v -> { size = v; board.invalidate(); }));
        if (tool == 0 || tool == 1 || tool == 3) panel.addView(board.liftSlider());
        panel.addView(Ui.slider(a, "Brush opacity", 5, 100, opacity, v -> opacity = v));
        panel.addView(Ui.segmented(a, new String[]{"Tool", "Brush", "Colour", "Guides"},
                new String[]{"sliders", "draw", "palette", "guides"}, tab, i -> { tab = i; fillPanel(); }));
        if (tab == 0) {
            String[] help = {"Draw with your finger.", "Rub out what you drew.",
                    "Tap to add points; a smooth line runs through them.", "The line follows your finger on a string, for steady curves.",
                    "Drag from one end to the other to make an arc.", "Tap an area to fill it.", "Drag to lay a gradient."};
            panel.addView(Ui.text(a, help[tool], 13));
            if (tool == 2) panel.addView(chip("Remove last point", false, () -> {
                if (points.size() > 0) points.remove(points.size() - 1);
                penPreview();
            }));
        } else if (tab == 1) brushes();
        else if (tab == 2) panel.addView(Ui.colors(a, color, false, c -> { color = c; fillBar(); }));
        else {
            panel.addView(toggle("Grid", grid, on -> { grid = on; fillBar(); board.invalidate(); }));
            panel.addView(toggle("Mirror symmetry", mirror, on -> { mirror = on; board.invalidate(); }));
            panel.addView(toggle("Shape detection: hold still at the end of a stroke", shapes, on -> shapes = on));
        }
    }

    private Switch toggle(String label, boolean on, java.util.function.Consumer<Boolean> set) {
        Switch s = new Switch(a);
        s.setText(T.t(label));
        s.setChecked(on);
        s.setPadding(0, dp(10), 0, dp(10));
        s.setOnCheckedChangeListener((v, c) -> set.accept(c));
        return s;
    }

    private TextView chip(String label, boolean on, Runnable action) {
        TextView t = Ui.text(a, label, 13);
        t.setPadding(dp(14), dp(9), dp(14), dp(9));
        t.setBackground(on ? Ui.round(a, Ui.GREEN, 16) : Ui.border(a, Ui.BAR, 16));
        if (on) t.setTextColor(Color.WHITE);
        t.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(0, dp(4), dp(8), dp(4));
        t.setLayoutParams(p);
        return t;
    }

    private void brushes() {
        LinearLayout current = Ui.row(a);
        current.addView(custom == null ? preview(brush, Color.BLACK) : mine(custom, Color.BLACK), dp(150), dp(58));
        current.addView(Ui.text(a, custom == null ? "  " + T.t((String) BRUSHES[brush][0]) + "\n  " + T.t((String) BRUSHES[brush][1])
                        : "  " + Brushes.label(custom) + "\n  " + MINE, 13),
                new LinearLayout.LayoutParams(0, -2, 1));
        current.addView(Ui.round(a, "sliders", 44, Ui.CHIP, v -> settings()));
        panel.addView(current);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = Ui.row(a);
        for (String c : new String[]{"Pens", "Pencils", "Ink & calligraphy", "Markers", "Paint", "Figürler", MINE})
            r.addView(chip(c, c.equals(category), () -> { category = c; fillPanel(); }));
        hs.addView(r);
        panel.addView(hs);
        HorizontalScrollView ps = new HorizontalScrollView(a);
        ps.setHorizontalScrollBarEnabled(false);
        LinearLayout pr = Ui.row(a);
        if (category.equals(MINE)) {
            pr.addView(chip("+ Fırça ekle (.abr)", false, () -> a.pickFile(uri -> a.addBrushes(uri, () -> {
                category = MINE;
                fillPanel();
            }))));
            for (String name : Brushes.names(a)) {
                LinearLayout cell = Ui.column(a);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.addView(mine(name, Ui.GREEN), dp(96), dp(58));
                TextView label = Ui.text(a, Brushes.label(name), 11);
                label.setGravity(Gravity.CENTER);
                label.setSingleLine();
                cell.addView(label, -1, -2);
                cell.setOnClickListener(v -> { chooseMine(name); fillPanel(); });
                cell.setOnLongClickListener(v -> {
                    new Ask(a).setMessage("\"" + Brushes.label(name) + "\" fırçası silinsin mi?")
                            .setPositiveButton("Sil", (x, y) -> {
                                Brushes.remove(a, name);
                                if (name.equals(custom)) choose(brush);
                                fillPanel();
                            }).setNegativeButton("İptal", null).show();
                    return true;
                });
                pr.addView(cell, dp(104), -2);
            }
        }
        for (int i = 0; i < BRUSHES.length; i++) {
            if (!BRUSHES[i][1].equals(category)) continue;
            final int k = i;
            LinearLayout cell = Ui.column(a);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.addView(preview(i, Ui.GREEN), dp(96), dp(58));
            TextView name = Ui.text(a, (String) BRUSHES[i][0], 11);
            name.setGravity(Gravity.CENTER);
            cell.addView(name, -1, -2);
            cell.setOnClickListener(v -> { choose(k); fillPanel(); });
            pr.addView(cell, dp(104), -2);
        }
        ps.addView(pr);
        panel.addView(ps);
    }

    private View preview(int index, int tint) {
        View v = new View(a) {
            @Override protected void onDraw(Canvas c) {
                int keepBrush = brush, keepSize = size;
                String keepCustom = custom;
                float[] keep = nib.clone();
                boolean keepTurns = turns;
                if (index != brush || keepCustom != null) choose(index);
                size = dp(7);
                wave(c, getWidth(), getHeight(), tint);
                brush = keepBrush;
                custom = keepCustom;
                size = keepSize;
                System.arraycopy(keep, 0, nib, 0, 7);
                turns = keepTurns;
            }
        };
        v.setBackground(Ui.border(a, Ui.BG, 14));
        return v;
    }

    /** A small picture of one of the user's tips. */
    private View mine(String name, int tint) {
        ImageView v = new ImageView(a);
        v.setImageBitmap(Brushes.tip(a, name));
        v.setColorFilter(tint);
        v.setPadding(dp(4), dp(4), dp(4), dp(4));
        v.setBackground(Ui.border(a, Ui.BG, 14));
        return v;
    }

    private void wave(Canvas c, int w, int h, int tint) {
        random.setSeed(7);
        gap = 0;
        float px = w * .1f, py = h * .5f;
        for (int i = 1; i <= 40; i++) {
            float t = i / 40f, x = w * (.1f + .8f * t), y = h * (.5f - .22f * (float) Math.sin(t * Math.PI * 2));
            float taper = 1 - nib[6] / 100f * (1 - (float) Math.sin(Math.max(.05f, Math.min(.95f, t)) * Math.PI));
            segment(c, px, py, x, y, taper, tint);
            px = x;
            py = y;
        }
    }

    private void settings() {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = Ui.column(a);
        v.setBackground(Ui.sheet(a, false));
        v.setPadding(dp(18), dp(16), dp(18), dp(18));
        v.addView(Ui.text(a, "Brush settings", 20));
        v.addView(Ui.text(a, (String) BRUSHES[brush][0], 12));
        View sample = new View(a) {
            @Override protected void onDraw(Canvas c) {
                int keep = size;
                size = dp(14);
                wave(c, getWidth(), getHeight(), Color.BLACK);
                size = keep;
            }
        };
        sample.setBackground(Ui.round(a, Ui.CARD, 18));
        v.addView(sample, -1, dp(120));
        ScrollView sv = new ScrollView(a);
        LinearLayout body = Ui.column(a);
        for (int i = 0; i < 7; i++) {
            final int k = i;
            body.addView(Ui.slider(a, NIB[i], NIB_MIN[i], NIB_MAX[i], (int) nib[i], n -> { nib[k] = n; sample.invalidate(); }));
        }
        body.addView(toggle("Turn with the stroke", turns, on -> { turns = on; sample.invalidate(); }));
        sv.addView(body);
        v.addView(sv, -1, dp(340));
        d.setContentView(v);
        Press.watch(d.getWindow());
        Press.show(d);
        d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        d.getWindow().setGravity(Gravity.BOTTOM);
        d.getWindow().setLayout(-1, -2);
    }

    // ---------- painting ----------

    /** Stamps the nib along a line. */
    private void segment(Canvas c, float ax, float ay, float bx, float by, float taper, int tint) {
        float r = Math.max(.6f, size * nib[0] / 100f * taper / 2), length = (float) Math.hypot(bx - ax, by - ay);
        float step = Math.max(.7f, r * 2 * nib[4] / 100f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(tint);
        if (nib[1] < 100) {
            p.setAlpha((int) (255 * (.15f + .85f * nib[1] / 100f)));
            p.setMaskFilter(new BlurMaskFilter(Math.max(.5f, r * (100 - nib[1]) / 120f), BlurMaskFilter.Blur.NORMAL));
        }
        float direction = turns ? (float) Math.toDegrees(Math.atan2(by - ay, bx - ax)) : 0;
        if (custom != null) {               // the user's tip, its longer side eight pen sizes at 100 %
            Bitmap tip = Brushes.tip(a, custom);
            if (tip == null) return;
            p.setMaskFilter(null);
            p.setAlpha(255);
            p.setFilterBitmap(true);
            float side = Math.max(2, size * nib[0] / 100f * taper * 8), k = side / Math.max(tip.getWidth(), tip.getHeight());
            float every = Math.max(4, side * nib[4] / 100f), d = gap;
            for (; d <= length; d += every) {
                float at = length == 0 ? 0 : d / length, spread = side * nib[5] / 200f;
                c.save();
                c.translate(ax + (bx - ax) * at + (random.nextFloat() - .5f) * spread, ay + (by - ay) * at + (random.nextFloat() - .5f) * spread);
                c.rotate(nib[3] + direction);
                c.scale(k, k);
                c.drawBitmap(tip, -tip.getWidth() / 2f, -tip.getHeight() / 2f, p);
                c.restore();
            }
            gap = d - length;
            return;
        }
        int figure = BRUSHES[brush][1].equals("Figürler")
                ? java.util.Arrays.asList(Figures.NAMES).indexOf((String) BRUSHES[brush][0]) : -1;
        if (figure >= 0) {                  // spacing carries over from one short piece to the next
            p.setMaskFilter(null);
            p.setAlpha(255);
            float d = gap;
            for (; d <= length; d += Math.max(4, step)) {
                float k = length == 0 ? 0 : d / length, spread = r * nib[5] / 100f;
                float x = ax + (bx - ax) * k + (random.nextFloat() - .5f) * 2 * spread;
                float y = ay + (by - ay) * k + (random.nextFloat() - .5f) * 2 * spread;
                Figures.stamp(c, figure, x, y, r * (.7f + .5f * random.nextFloat()),
                        nib[3] + (random.nextFloat() - .5f) * 70, p);
            }
            gap = d - length;
            return;
        }
        for (float d = 0; d <= length; d += step) {
            float k = length == 0 ? 0 : d / length;
            float x = ax + (bx - ax) * k, y = ay + (by - ay) * k;
            float spread = r * nib[5] / 100f;
            x += (random.nextFloat() - .5f) * 2 * spread;
            y += (random.nextFloat() - .5f) * 2 * spread;
            c.save();
            c.translate(x, y);
            c.rotate(nib[3] + direction);
            c.drawOval(-r, -r * nib[2] / 100f, r, r * nib[2] / 100f, p);
            c.restore();
            if (length == 0) break;
        }
    }

    private void line(float ax, float ay, float bx, float by) {
        float taper = 1;
        if (nib[6] > 0) taper = 1 - nib[6] / 100f * (1 - Math.min(1, .15f + travelled / 140));
        travelled += (float) Math.hypot(bx - ax, by - ay);
        Canvas c = new Canvas(tool == 1 ? ink : stroke);
        Paint clear = null;
        if (tool == 1) {
            clear = new Paint(Paint.ANTI_ALIAS_FLAG);
            clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            clear.setStrokeCap(Paint.Cap.ROUND);
            clear.setStrokeWidth(size);
        }
        for (int i = 0; i < (mirror ? 2 : 1); i++) {
            float x1 = i == 0 ? ax : cw - ax, x2 = i == 0 ? bx : cw - bx;
            if (clear != null) c.drawLine(x1, ay, x2, by, clear);
            else segment(c, x1, ay, x2, by, taper, color[0]);
        }
    }

    private void touch(int action, float x, float y) {
        finger = new float[]{x, y};
        if (action == MotionEvent.ACTION_DOWN) {
            down = true;
            x0 = lx = x;
            y0 = ly = y;
            travelled = 0;
            gap = 0;
            if (tool != 2) remember();
            if (tool == 0 || tool == 1) { points.clear(); points.add(new float[]{x, y}); line(x, y, x, y); }
            if (tool == 3) { points.clear(); points.add(new float[]{x, y}); }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (tool == 0 || tool == 1) {
                if (Math.hypot(x - lx, y - ly) > 8) {
                    handler.removeCallbacks(snapShape);
                    if (shapes && tool == 0) handler.postDelayed(snapShape, 600);
                }
                line(lx, ly, x, y);
                points.add(new float[]{x, y});
                lx = x;
                ly = y;
            } else if (tool == 3) {
                float d = (float) Math.hypot(x - lx, y - ly);
                if (d > 90) {
                    float k = (d - 90) / d, nx = lx + (x - lx) * k, ny = ly + (y - ly) * k;
                    line(lx, ly, nx, ny);
                    lx = nx;
                    ly = ny;
                }
            } else if (tool == 4) {
                stroke.eraseColor(0);
                travelled = 1000;
                arc(x0, y0, x, y);
            } else if (tool == 6) {
                stroke.eraseColor(0);
                Paint p = new Paint();
                p.setShader(new LinearGradient(x0, y0, x + .1f, y, color[0], color[0] & 0x00FFFFFF, Shader.TileMode.CLAMP));
                new Canvas(stroke).drawPaint(p);
            }
        } else {
            down = false;
            handler.removeCallbacks(snapShape);
            if (action == MotionEvent.ACTION_UP) {
                if (tool == 2) { remember(); points.add(new float[]{x, y}); penPreview(); return; }
                if (tool == 5) flood((int) x, (int) y);
            }
            if (tool != 2) commit();
        }
    }

    private void arc(float ax, float ay, float bx, float by) {
        float mx = (ax + bx) / 2 + (by - ay) * .35f, my = (ay + by) / 2 - (bx - ax) * .35f, px = ax, py = ay;
        for (int i = 1; i <= 40; i++) {
            float t = i / 40f, u = 1 - t;
            float x = u * u * ax + 2 * u * t * mx + t * t * bx, y = u * u * ay + 2 * u * t * my + t * t * by;
            line(px, py, x, y);
            px = x;
            py = y;
        }
    }

    /** Pen lines stay editable until another tool is chosen. */
    private void penPreview() {
        stroke.eraseColor(0);
        travelled = 1000;
        if (points.size() == 1) line(points.get(0)[0], points.get(0)[1], points.get(0)[0], points.get(0)[1]);
        for (int i = 0; i + 1 < points.size(); i++) {
            float[] p0 = points.get(Math.max(0, i - 1)), p1 = points.get(i), p2 = points.get(i + 1),
                    p3 = points.get(Math.min(points.size() - 1, i + 2));
            float px = p1[0], py = p1[1];
            for (int s = 1; s <= 24; s++) {
                float t = s / 24f, t2 = t * t, t3 = t2 * t;
                float x = .5f * (2 * p1[0] + (p2[0] - p0[0]) * t + (2 * p0[0] - 5 * p1[0] + 4 * p2[0] - p3[0]) * t2 + (3 * p1[0] - p0[0] - 3 * p2[0] + p3[0]) * t3);
                float y = .5f * (2 * p1[1] + (p2[1] - p0[1]) * t + (2 * p0[1] - 5 * p1[1] + 4 * p2[1] - p3[1]) * t2 + (3 * p1[1] - p0[1] - 3 * p2[1] + p3[1]) * t3);
                line(px, py, x, y);
                px = x;
                py = y;
            }
        }
        used = true;
        board.invalidate();
    }

    /** Holding still turns a rough stroke into a line, an ellipse or a box. */
    private void detectShape() {
        if (!down || points.size() < 4) return;
        RectF box = new RectF(points.get(0)[0], points.get(0)[1], points.get(0)[0], points.get(0)[1]);
        float length = 0;
        for (int i = 1; i < points.size(); i++) {
            box.union(points.get(i)[0], points.get(i)[1]);
            length += Math.hypot(points.get(i)[0] - points.get(i - 1)[0], points.get(i)[1] - points.get(i - 1)[1]);
        }
        float[] first = points.get(0), last = points.get(points.size() - 1);
        float chord = (float) Math.hypot(last[0] - first[0], last[1] - first[1]);
        stroke.eraseColor(0);
        travelled = 1000;
        if (chord > length * .92f) line(first[0], first[1], last[0], last[1]);
        else {
            float corner = 0;   // how much of the stroke hugs the box rather than the ellipse
            for (float[] p : points) {
                float nx = (p[0] - box.centerX()) / Math.max(1, box.width() / 2), ny = (p[1] - box.centerY()) / Math.max(1, box.height() / 2);
                corner += Math.hypot(nx, ny);
            }
            if (corner / points.size() > 1.08f) {
                line(box.left, box.top, box.right, box.top);
                line(box.right, box.top, box.right, box.bottom);
                line(box.right, box.bottom, box.left, box.bottom);
                line(box.left, box.bottom, box.left, box.top);
            } else {
                float px = box.right, py = box.centerY();
                for (int i = 1; i <= 72; i++) {
                    double t = i * Math.PI / 36;
                    float x = box.centerX() + box.width() / 2 * (float) Math.cos(t), y = box.centerY() + box.height() / 2 * (float) Math.sin(t);
                    line(px, py, x, y);
                    px = x;
                    py = y;
                }
            }
        }
        down = false;
        commit();
    }

    private void flood(int x, int y) {
        if (x < 0 || y < 0 || x >= cw || y >= ch) return;
        int[] px = Fx.pixels(ink);
        int[] marked = px.clone();
        for (int i = 0; i < marked.length; i++) if ((marked[i] >>> 24) == 0) marked[i] = 0x01000000;
        boolean[] in = Fx.region(marked, cw, ch, x, y, 60, true);
        int[] out = new int[px.length];
        for (int i = 0; i < px.length; i++) if (in[i]) out[i] = color[0];
        stroke.setPixels(out, 0, cw, 0, 0, cw, ch);
    }

    private void commit() {
        if (tool != 1) {
            Paint p = new Paint();
            p.setAlpha(opacity * 255 / 100);
            new Canvas(ink).drawBitmap(stroke, 0, 0, p);
            stroke.eraseColor(0);
        }
        used = true;
        board.invalidate();
    }

    private void remember() {
        if (tool == 2 && points.size() > 0) return;
        undo.push(ink.copy(Bitmap.Config.ARGB_8888, false));
        if (undo.size() > 8) undo.removeLast();
        redo.clear();
    }

    private void history(ArrayDeque<Bitmap> from, ArrayDeque<Bitmap> to) {
        if (from.isEmpty()) return;
        to.push(ink.copy(Bitmap.Config.ARGB_8888, false));
        Bitmap b = from.pop();
        ink.eraseColor(0);
        stroke.eraseColor(0);
        points.clear();
        new Canvas(ink).drawBitmap(b, 0, 0, null);
        board.invalidate();
    }

    /** Finishes an open pen line when the tool changes or the screen closes. */
    void flush() { if (tool == 2 && !points.isEmpty()) commit(); }
}
