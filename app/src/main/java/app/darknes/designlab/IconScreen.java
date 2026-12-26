package app.darknes.designlab;

import android.app.AlertDialog;
import android.graphics.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;

/** Browsing the icon library, and making app icons from it. */
final class IconScreen {
    private static final int[] COLORS = {Ui.INK, 0xFFFFFFFF, Ui.GREEN, 0xFFE0533F, 0xFFF49343, 0xFFFFD43B, 0xFF4A90E2,
            0xFF1E3A8A, 0xFF8E12A8, 0xFFD6005F, 0xFFC9F0BC, 0xFF111111};

    static void open(MainActivity a) {
        Screen s = new Screen(a, "shapes", "İkonlar");
        s.noDone();
        s.fullList();
        String[] picked = {"leaf"};
        int[] size = {512}, color = {Ui.GREEN}, group = {0};
        String[] query = {""};
        ArrayList<String> found = Icons.find(a, "", 0);

        LinearLayout page = s.column();
        EditText search = new EditText(a);
        search.setHint(found.size() + " ikon içinde ara");
        search.setSingleLine();
        search.setTextSize(14);
        search.setBackground(Ui.border(a, Color.WHITE, 23));
        search.setPadding(s.dp(18), s.dp(11), s.dp(18), s.dp(11));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(s.dp(12), s.dp(10), s.dp(12), s.dp(2));
        page.addView(search, sp);

        GridView grid = new GridView(a);
        grid.setNumColumns(6);
        grid.setVerticalSpacing(s.dp(6));
        grid.setHorizontalSpacing(s.dp(6));
        grid.setPadding(s.dp(10), s.dp(6), s.dp(10), s.dp(6));
        BaseAdapter adapter = new BaseAdapter() {
            public int getCount() { return found.size(); }
            public Object getItem(int i) { return found.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                Cell cell = old instanceof Cell ? (Cell) old : new Cell(a);
                cell.data = Icons.get(a, found.get(i));
                cell.on = found.get(i).equals(picked[0]);
                cell.invalidate();
                return cell;
            }
        };
        grid.setAdapter(adapter);
        Runnable search2 = () -> {
            found.clear();
            found.addAll(Icons.find(a, query[0], group[0]));
            adapter.notifyDataSetChanged();
            grid.setSelection(0);
        };

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = s.row();
        chips.setPadding(s.dp(12), s.dp(4), s.dp(4), s.dp(2));
        TextView[] all = new TextView[Icons.GROUPS.length];
        Runnable light = () -> {
            for (int i = 0; i < all.length; i++) {
                all[i].setBackground(i == group[0] ? Ui.round(a, Ui.GREEN, 16) : Ui.border(a, Color.WHITE, 16));
                all[i].setTextColor(i == group[0] ? Color.WHITE : Ui.INK);
            }
        };
        for (int i = 0; i < all.length; i++) {
            final int k = i;
            all[i] = s.text(Icons.GROUPS[i], 12);
            all[i].setPadding(s.dp(14), s.dp(7), s.dp(14), s.dp(7));
            all[i].setOnClickListener(v -> { group[0] = k; light.run(); search2.run(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = s.dp(8);
            chips.addView(all[i], p);
        }
        light.run();
        hs.addView(chips);
        page.addView(hs);
        page.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout foot = s.column();
        foot.setBackground(Ui.sheet(a, false));
        foot.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(10));
        LinearLayout top = s.row();
        View show = new View(a) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                checker(c, getWidth(), getHeight(), s.dp(8));
                p.setColor(color[0]);
                Icons.draw(c, Icons.get(a, picked[0]), s.dp(8), s.dp(8), getWidth() - s.dp(16), p);
            }
        };
        top.addView(show, s.dp(84), s.dp(84));
        LinearLayout right = s.column();
        TextView name = s.text(picked[0], 15);
        name.setSingleLine();
        right.addView(name);
        right.addView(small(a, s, "SVG kaydet", () -> saveSvg(a, picked[0], size[0], color[0])));
        right.addView(small(a, s, "PNG kaydet", () -> savePng(a, picked[0], size[0], color[0])));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1);
        rp.leftMargin = s.dp(12);
        top.addView(right, rp);
        foot.addView(top);
        foot.addView(Ui.slider(a, "Boyut (px)", 24, 2048, size[0], v -> size[0] = v));
        foot.addView(colorRow(a, s, color, () -> show.invalidate()));
        LinearLayout buttons = s.row();
        buttons.setPadding(0, s.dp(6), 0, s.dp(4));
        pair(s, buttons, "İkon yap", () -> make(a, picked[0], s.dialog), "＋ Tuvale ekle", () -> {
            Layer l = layer(a, picked[0], color[0], Math.min(size[0], 1000));
            s.dialog.dismiss();
            a.addLayers(java.util.Collections.singletonList(l));
        });
        foot.addView(buttons);
        page.addView(foot);

        grid.setOnItemClickListener((g, v, i, id) -> {
            picked[0] = found.get(i);
            name.setText(picked[0]);
            show.invalidate();
            adapter.notifyDataSetChanged();
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
            public void onTextChanged(CharSequence c, int x, int y, int z) {}
            public void afterTextChanged(Editable e) { query[0] = e.toString(); search2.run(); }
        });
        s.work.addView(page);
        s.show();
    }

    private static final class Cell extends View {
        String data = "";
        boolean on;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Cell(android.content.Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) { super.onMeasure(w, w); }
        @Override protected void onDraw(Canvas c) {
            float r = Ui.dp(getContext(), 14), w = getWidth();
            p.setStyle(Paint.Style.FILL);
            p.setColor(on ? Ui.LIGHT : Color.WHITE);
            c.drawRoundRect(1, 1, w - 1, w - 1, r, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Ui.dp(getContext(), on ? 2 : 1));
            p.setColor(on ? Ui.GREEN : Theme.tint(0xFFE2E6DC));
            c.drawRoundRect(1, 1, w - 1, w - 1, r, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(on ? Ui.GREEN : Ui.INK);
            Icons.draw(c, data, w * .24f, w * .24f, w * .52f, p);
        }
    }

    // ---------- making an icon ----------

    private static final String[] GROUNDS = {"Köşeli", "Daire", "Kare", "Altıgen", "Zeminsiz"};

    static void make(MainActivity a, String icon, android.app.Dialog library) {
        Screen s = new Screen(a, "shapes", "İkon Oluştur");
        s.noDone();
        s.fullList();
        int[] ground = {0}, fg = {0xFFFFFFFF}, bg = {Ui.GREEN}, o = {62, 24, 0};     // icon %, corner, shadow
        View show = new View(a) {
            @Override protected void onDraw(Canvas c) {
                float big = Math.min(getWidth() * .5f, getHeight() * .66f);
                paint(c, a, icon, (getWidth() - big) / 2, s.dp(10), big, ground[0], fg[0], bg[0], o);
                float[] sizes = {.34f, .23f, .15f};
                for (int i = 0; i < 3; i++) {
                    float k = big * sizes[i], x = getWidth() * (.25f + .25f * i);
                    paint(c, a, icon, x - k / 2, big + s.dp(22) + (big * .34f - k) / 2, k, ground[0], fg[0], bg[0], o);
                }
            }
        };
        show.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        LinearLayout page = s.column();
        page.addView(show, new LinearLayout.LayoutParams(-1, s.dp(250)));
        ScrollView sv = new ScrollView(a);
        LinearLayout in = s.column();
        in.setPadding(s.dp(14), 0, s.dp(14), s.dp(10));
        sv.addView(in);
        in.addView(s.text("Zemin şekli", 13));
        LinearLayout shapes = s.row();
        TextView[] all = new TextView[GROUNDS.length];
        for (int i = 0; i < all.length; i++) {
            final int k = i;
            all[i] = s.text(GROUNDS[i], 11);
            all[i].setGravity(android.view.Gravity.CENTER);
            all[i].setSingleLine();
            all[i].setOnClickListener(v -> {
                ground[0] = k;
                for (int j = 0; j < all.length; j++) all[j].setBackground(tileBack(a, j == k));
                if (k == 4 && fg[0] == 0xFFFFFFFF) fg[0] = Ui.GREEN;
                show.invalidate();
            });
            all[i].setBackground(tileBack(a, i == 0));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, s.dp(46), 1);
            p.setMargins(s.dp(2), s.dp(4), s.dp(2), s.dp(6));
            shapes.addView(all[i], p);
        }
        in.addView(shapes);
        in.addView(s.text("Simge rengi", 13));
        in.addView(colorRow(a, s, fg, show::invalidate));
        in.addView(s.text("Zemin rengi", 13));
        in.addView(colorRow(a, s, bg, show::invalidate));
        in.addView(Ui.slider(a, "Simge boyutu (%)", 20, 100, o[0], v -> { o[0] = v; show.invalidate(); }));
        in.addView(Ui.slider(a, "Köşe yuvarlaklığı", 0, 100, o[1], v -> { o[1] = v; show.invalidate(); }));
        in.addView(Ui.slider(a, "Gölge", 0, 100, o[2], v -> { o[2] = v; show.invalidate(); }));
        page.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout buttons = s.row();
        buttons.setBackground(Ui.sheet(a, false));
        buttons.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(10));
        pair(s, buttons, "Dışa aktar", () -> export(a, icon, ground[0], fg[0], bg[0], o), "＋ Projeye ekle", () -> {
            ArrayList<Layer> made = new ArrayList<>();
            int number = 1;
            for (Layer l : a.current().layers) number = Math.max(number, l.group + 1);
            if (ground[0] != 4) {
                Layer back = new Layer();
                back.shape = ground[0] == 1 ? "circle" : "square";
                back.radius = ground[0] == 0 ? o[1] : 0;
                if (ground[0] == 3) { back.shape = "icon"; back.outline = HEXAGON; }
                back.fill = new int[]{bg[0]};
                back.w = back.h = 600;
                back.shadow = o[2] > 0;
                back.shadowClear = 100 - o[2];
                back.group = number;
                made.add(back);
            }
            Layer mark = layer(a, icon, fg[0], 600 * o[0] / 100);
            mark.group = made.isEmpty() ? 0 : number;
            made.add(mark);
            for (Layer l : made) { l.cx = a.current().w / 2f; l.cy = a.current().h / 2f; }
            s.dialog.dismiss();
            library.dismiss();                  // straight back to the canvas
            a.addLayers(made);
            a.toast("İkon tuvale eklendi: katmanları ayrı ayrı düzenlenebilir");
        });
        page.addView(buttons);
        s.work.addView(page);
        s.show();
    }

    private static final String HEXAGON = "M12 0L22.4 6V18L12 24L1.6 18V6Z";

    private static android.graphics.drawable.Drawable tileBack(MainActivity a, boolean on) {
        android.graphics.drawable.GradientDrawable g = Ui.round(a, on ? Ui.LIGHT : Color.WHITE, 14);
        g.setStroke(Ui.dp(a, on ? 2 : 1), on ? Ui.GREEN : Ui.LINE);
        return g;
    }

    private static void paint(Canvas c, MainActivity a, String icon, float x, float y, float size, int ground, int fg, int bg, int[] o) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(bg);
        if (o[2] > 0) p.setShadowLayer(size * .05f, 0, size * .03f, (o[2] * 180 / 100) << 24);
        float r = size / 2 * o[1] / 100f;
        if (ground == 0) c.drawRoundRect(x, y, x + size, y + size, r, r, p);
        else if (ground == 1) c.drawCircle(x + size / 2, y + size / 2, size / 2, p);
        else if (ground == 2) c.drawRect(x, y, x + size, y + size, p);
        else if (ground == 3) Icons.draw(c, HEXAGON, x, y, size, p);
        p.setColor(fg);
        if (ground != 4) p.clearShadowLayer();
        float k = size * o[0] / 100f;
        Icons.draw(c, Icons.get(a, icon), x + (size - k) / 2, y + (size - k) / 2, k, p);
    }

    private static void export(MainActivity a, String icon, int ground, int fg, int bg, int[] o) {
        String[] names = {"PNG 1024×1024", "PNG 512×512 (mağaza)", "PNG 192×192 (uygulama)", "PNG 48×48", "SVG (vektör)"};
        int[] sizes = {1024, 512, 192, 48};
        new AlertDialog.Builder(a).setTitle("Dışa aktar").setItems(names, (d, i) -> {
            if (i < 4) {
                Bitmap b = Bitmap.createBitmap(sizes[i], sizes[i], Bitmap.Config.ARGB_8888);
                float room = o[2] > 0 ? sizes[i] * .08f : 0;
                paint(new Canvas(b), a, icon, room, room, sizes[i] - room * 2, ground, fg, bg, o);
                Export.put(a, icon + "_" + sizes[i] + ".png", "image/png", out -> b.compress(Bitmap.CompressFormat.PNG, 100, out));
                return;
            }
            StringBuilder svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1024\" height=\"1024\" viewBox=\"0 0 24 24\">");
            String back = Svg.color(bg);
            if (ground == 0) svg.append("<rect width=\"24\" height=\"24\" rx=\"").append(12 * o[1] / 100f).append("\" ").append(back).append("/>");
            else if (ground == 1) svg.append("<circle cx=\"12\" cy=\"12\" r=\"12\" ").append(back).append("/>");
            else if (ground == 2) svg.append("<rect width=\"24\" height=\"24\" ").append(back).append("/>");
            else if (ground == 3) svg.append("<path d=\"").append(HEXAGON).append("\" ").append(back).append("/>");
            float k = o[0] / 100f;
            svg.append("<path transform=\"translate(").append(12 - 12 * k).append(' ').append(12 - 12 * k).append(") scale(").append(k)
                    .append(")\" d=\"").append(Icons.get(a, icon)).append("\" ").append(Svg.color(fg)).append("/></svg>");
            Export.put(a, icon + ".svg", "image/svg+xml", out -> out.write(svg.toString().getBytes("UTF-8")));
        }).show();
    }

    // ---------- shared pieces ----------

    static Layer layer(MainActivity a, String icon, int color, float size) {
        Layer l = new Layer();
        l.shape = "icon";
        l.text = icon;
        l.outline = Icons.get(a, icon);
        l.fill = new int[]{color};
        l.w = l.h = Math.max(30, size);
        return l;
    }

    private static void saveSvg(MainActivity a, String icon, int size, int color) {
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"" + size + "\" height=\"" + size
                + "\" viewBox=\"0 0 24 24\"><path d=\"" + Icons.get(a, icon) + "\" " + Svg.color(color) + "/></svg>";
        Export.put(a, icon + ".svg", "image/svg+xml", out -> out.write(svg.getBytes("UTF-8")));
    }

    private static void savePng(MainActivity a, String icon, int size, int color) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        Icons.draw(new Canvas(b), Icons.get(a, icon), 0, 0, size, p);
        Export.put(a, icon + "_" + size + ".png", "image/png", out -> b.compress(Bitmap.CompressFormat.PNG, 100, out));
    }

    private static TextView small(MainActivity a, Screen s, String label, Runnable run) {
        TextView t = s.button(label, false, run);
        t.setPadding(s.dp(12), s.dp(5), s.dp(12), s.dp(5));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = s.dp(4);
        t.setLayoutParams(p);
        return t;
    }

    private static void pair(Screen s, LinearLayout row, String left, Runnable a, String right, Runnable b) {
        for (int i = 0; i < 2; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(i == 0 ? 0 : s.dp(8), 0, 0, 0);   // a top margin here would cut the buttons off below
            row.addView(s.button(i == 0 ? left : right, i == 1, i == 0 ? a : b), p);
        }
    }

    /** Round swatches; the last one opens the full picker. */
    private static View colorRow(MainActivity a, Screen s, int[] color, Runnable changed) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = s.row();
        View[] all = new View[COLORS.length];
        Runnable ring = () -> {
            for (int i = 0; i < all.length; i++) {
                android.graphics.drawable.GradientDrawable g = Ui.round(a, COLORS[i], 20);
                g.setStroke(Ui.dp(a, COLORS[i] == color[0] ? 3 : 1), COLORS[i] == color[0] ? 0xFF7DA56F : Ui.LINE);
                all[i].setBackground(g);
            }
        };
        for (int i = 0; i < all.length; i++) {
            final int k = i;
            all[i] = new View(a);
            all[i].setOnClickListener(v -> { color[0] = COLORS[k]; ring.run(); changed.run(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s.dp(28), s.dp(28));
            p.setMargins(0, s.dp(5), s.dp(8), s.dp(5));
            row.addView(all[i], p);
        }
        TextView more = s.text("＋", 20);
        more.setPadding(s.dp(6), 0, s.dp(6), 0);
        more.setOnClickListener(v -> Ui.picker(a, color[0], c -> { color[0] = c; ring.run(); changed.run(); }));
        row.addView(more);
        ring.run();
        hs.addView(row);
        return hs;
    }

    private static void checker(Canvas c, int w, int h, int step) {
        Paint p = new Paint();
        for (int i = 0; i * step < w; i++)
            for (int j = 0; j * step < h; j++) {
                p.setColor((i + j) % 2 == 0 ? Color.WHITE : 0xFFDDDDDD);
                c.drawRect(i * step, j * step, Math.min(w, (i + 1) * step), Math.min(h, (j + 1) * step), p);
            }
    }
}
