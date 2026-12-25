package app.darknes.designlab;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.function.IntConsumer;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    static final String[] FONTS = {"sans-serif", "sans-serif-black", "sans-serif-condensed", "serif", "monospace", "cursive", "casual"};
    static final int BG = 0xFFF8FBF3, BAR = 0xFFEDEFE6, GREEN = 0xFF46693F, LIGHT = 0xFFDAE7D1, INK = 0xFF22291F;
    static final int[] COLORS = {0xFF000000, 0xFFFFFFFF, 0xFFE60000, 0xFF0000EE, 0xFFF9C6CF, 0xFFA30F1F,
            0xFFD6005F, 0xFFF4B3CF, 0xFF7A0048, 0xFF8E12A8, 0xFF2E7D32, 0xFF33E89E};
    static final int[][] GRADIENTS = {{0xFF222222, 0xFFEEEEEE}, {0xFFC2255C, 0xFF3B1E6E}, {0xFFFFA000, 0xFFFFD43B},
            {0xFF33E89E, 0xFF0F3443}, {0xFFD4FC50, 0xFF2BB673}, {0xFF98D847, 0xFF0E8C80}, {0xFF9E9E9E, 0xFF339AF0}};

    private final ArrayList<Page> pages = new ArrayList<>();
    private Page page = new Page();
    private Layer clipboard;
    private EditorView editor;
    private LinearLayout panel, tools, tabs, side;
    private FrameLayout stage;
    private ImageView undo, redo;
    private String tab = "shapes", sideMode;
    private float d;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BAR);
        getWindow().setNavigationBarColor(BAR);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ArrayList<Page> saved = Store.load(this);
        if (saved.isEmpty()) pages.add(page);
        else { pages.addAll(saved); page = pages.get(0); }
        splash();
        new Handler(getMainLooper()).postDelayed(this::build, 1300);
    }

    private void splash() {
        LinearLayout v = column();
        v.setGravity(Gravity.CENTER);
        v.setBackgroundColor(0xFFF0FBEA);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        v.addView(logo, dp(96), dp(96));
        TextView name = text("DesignLab", 30);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        v.addView(name);
        TextView sub = text("Text on photo. Shapes, layers and more.", 14);
        sub.setGravity(Gravity.CENTER);
        v.addView(sub);
        setContentView(v);
    }

    private void build() {
        if (isDestroyed()) return;
        LinearLayout root = column();
        root.setBackgroundColor(BG);

        LinearLayout head = column();
        head.setBackground(round(BAR, 28));
        head.setPadding(dp(12), dp(6), dp(12), dp(8));
        LinearLayout top = row();
        top.addView(circle("add", v -> addCanvas()));
        top.addView(circle("export", v -> export()));
        LinearLayout title = row();
        title.setGravity(Gravity.CENTER);
        title.setBackground(round(GREEN, 30));
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_launcher);
        mark.setPadding(dp(3), dp(3), dp(3), dp(3));
        mark.setBackground(round(Color.WHITE, 30));
        title.addView(mark, dp(28), dp(28));
        TextView name = text("  DesignLab", 16);
        name.setTextColor(Color.WHITE);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        title.addView(name);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, dp(44), 1);
        tp.setMargins(dp(10), 0, dp(10), 0);
        top.addView(title, tp);
        top.addView(circle("quote", v -> quotes()));
        top.addView(circle("menu", this::menu));
        head.addView(top);

        LinearLayout second = row();
        second.setBackground(outline(BAR, 30));
        undo = small(second, "undo", v -> { page.undo(); drop(); });
        redo = small(second, "redo", v -> { page.redo(); drop(); });
        small(second, "zoom", v -> {
            float s = editor.getScaleX() > 1 ? 1 : 1.6f;
            editor.setScaleX(s);
            editor.setScaleY(s);
        });
        small(second, "grid", v -> { editor.grid = !editor.grid; editor.invalidate(); });
        small(second, "canvases", v -> toggleSide("canvases"));
        small(second, "layers", v -> toggleSide("layers"));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(46));
        sp.setMargins(dp(20), dp(6), dp(20), 0);
        head.addView(second, sp);
        root.addView(head);

        stage = new FrameLayout(this);
        editor = new EditorView(this, page);
        editor.onChange = () -> { panel.removeAllViews(); refresh(); };
        stage.addView(editor, -1, -1);
        side = column();
        side.setBackground(round(BAR, 16));
        side.setPadding(dp(6), dp(6), dp(6), dp(6));
        side.setVisibility(View.GONE);
        stage.addView(side, new FrameLayout.LayoutParams(dp(170), -1, Gravity.START));
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout foot = column();
        foot.setBackground(round(BAR, 28));
        foot.setPadding(dp(8), dp(8), dp(8), dp(6));
        panel = column();
        foot.addView(panel);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        tools = row();
        scroll.addView(tools);
        foot.addView(scroll);
        tabs = row();
        foot.addView(tabs);
        root.addView(foot);
        setContentView(root);
        refresh();
    }

    // ---------- tool strip ----------

    private void refresh() {
        if (editor.selected != null && !page.layers.contains(editor.selected)) editor.selected = null;
        tools.removeAllViews();
        Layer l = editor.selected;
        if (l != null) {
            tool("copy", "Copy", () -> { clipboard = l.copy(); toast("Layer copied"); });
            tool("canvases", "Duplicate", () -> { Layer n = l.copy(); n.cx += 40; n.cy += 40; insert(n); });
            if (l.image == null && !l.shape.equals("text")) tool("edit", "Edit", this::shapePanel);
            if (l.shape.equals("text") && l.image == null) {
                tool("edit", "Edit", () -> editText(l));
                tool("text", "Style", this::textPanel);
            }
            if (l.image != null) {
                tool("crop", "Crop", () -> ImageTools.crop(this, l));
                tool("warp", "Warp", () -> ImageTools.warp(this, l));
                tool("cube", "3D Object", () -> ImageTools.object3d(this, l));
                tool("magic", "BG R. Auto", () -> replaceImage(l, ImageTools.removeBackground(l.image)));
                tool("erase", "BG R. Manual", () -> ImageTools.erase(this, l));
                tool("opacity", "Filters", () -> ImageTools.filters(this, l));
                tool("palette", "Palette", () -> PaletteScreen.open(this, l.image));
            } else {
                tool("cube", "Rasterize", () -> rasterize(l));
            }
            tool("shadow", "Shadow", this::shadowPanel);
            tool("opacity", "Opacity", () -> { open("Opacity"); slider("Opacity", 0, 100, l.opacity, v -> l.opacity = v); });
            tool("rotate", "Rotate", () -> { open("Rotate"); slider("Angle", 0, 360, (int) l.angle, v -> l.angle = v); });
            tool("front", "To Front", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(l); redraw(); });
            tool("back", "To Back", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(0, l); redraw(); });
            tool("trash", "Delete", this::remove);
        } else if (tab.equals("text")) {
            tool("add", "Text", () -> editText(null));
            tool("quote", "Quotes", this::quotes);
            tool("qr", "QR", () -> QrScreen.open(this));
        } else if (tab.equals("magic")) {
            tool("palette", "Palette", () -> PaletteScreen.open(this, Render.bitmap(page, 400)));
            tool("qr", "QR", () -> QrScreen.open(this));
            tool("draw", "Draw", () -> ImageTools.draw(this));
        } else if (tab.equals("image")) {
            tool("palette", "Color", this::backgroundPanel);
            tool("opacity", "Transparent", () -> { page.snapshot(); page.bg = null; redraw(); });
            tool("image", "From Gallery", this::pick);
        } else {
            tool("shapes", "Shapes", this::shapeSheet);
            tool("image", "Import", this::pick);
            tool("sticker", "Stickers", this::stickers);
            tool("draw", "Draw", () -> ImageTools.draw(this));
            if (clipboard != null) tool("paste", "Paste", () -> insert(clipboard.copy()));
        }
        tabs.removeAllViews();
        for (String t : new String[]{"palette", "text", "shapes", "image", "magic"}) {
            ImageView i = icon(t);
            i.setPadding(0, dp(7), 0, dp(7));
            if (t.equals(tab)) i.setBackground(round(LIGHT, 20));
            i.setOnClickListener(v -> {
                tab = t;
                editor.selected = null;
                panel.removeAllViews();
                if (t.equals("palette")) backgroundPanel();
                redraw();
                refresh();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1);
            lp.setMargins(dp(10), dp(3), dp(10), dp(3));
            tabs.addView(i, lp);
        }
        redraw();
    }

    private void tool(String icon, String label, Runnable action) {
        LinearLayout v = column();
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView i = icon(icon);
        i.setPadding(dp(13), dp(13), dp(13), dp(13));
        i.setBackground(round(0xFFE6E9DF, 18));
        v.addView(i, dp(50), dp(50));
        TextView t = text(label, 11);
        t.setGravity(Gravity.CENTER);
        v.addView(t);
        v.setOnClickListener(x -> action.run());
        tools.addView(v, dp(68), -2);
    }

    private void redraw() {
        editor.invalidate();
        undo.setAlpha(page.canUndo() ? 1 : .3f);
        redo.setAlpha(page.canRedo() ? 1 : .3f);
        if (side.getVisibility() == View.VISIBLE) fillSide();
    }

    private void drop() {
        editor.selected = null;
        panel.removeAllViews();
        refresh();
    }

    private void insert(Layer l) {
        page.snapshot();
        page.layers.add(l);
        editor.selected = l;
        panel.removeAllViews();
        refresh();
    }

    private void remove() {
        if (editor.selected == null) { toast("Select a layer first"); return; }
        page.snapshot();
        page.layers.remove(editor.selected);
        drop();
    }

    // ---------- panels ----------

    /** Opens an empty panel. One snapshot covers all changes made in it, so ✕ takes them back. */
    private LinearLayout open(String title) {
        panel.removeAllViews();
        page.snapshot();
        LinearLayout head = row();
        TextView t = text(title, 14);
        t.setTextColor(GREEN);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(pill("✕", false, () -> { page.undo(); drop(); }));
        head.addView(pill("✓", true, () -> { panel.removeAllViews(); redraw(); }));
        panel.addView(head);
        ScrollView sv = new ScrollView(this);
        LinearLayout body = column();
        sv.addView(body);
        panel.addView(sv, -1, dp(190));
        redraw();
        return body;
    }

    private LinearLayout body() { return (LinearLayout) ((ScrollView) panel.getChildAt(1)).getChildAt(0); }

    private void slider(String label, int min, int max, int value, IntConsumer set) {
        LinearLayout head = row();
        head.addView(text(label, 13), new LinearLayout.LayoutParams(0, -2, 1));
        TextView n = text(String.valueOf(value), 12);
        n.setBackground(round(LIGHT, 12));
        n.setPadding(dp(10), dp(2), dp(10), dp(2));
        head.addView(n);
        body().addView(head);
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(value);
        s.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));
        s.setThumbTintList(android.content.res.ColorStateList.valueOf(GREEN));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int p, boolean user) {
                n.setText(String.valueOf(p));
                if (user) { set.accept(p); editor.invalidate(); }
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        body().addView(s, -1, dp(34));
    }

    private void swatches(String label, Consumer<int[]> set) {
        body().addView(text(label, 13));
        for (boolean gradient : new boolean[]{false, true}) {
            HorizontalScrollView h = new HorizontalScrollView(this);
            h.setHorizontalScrollBarEnabled(false);
            LinearLayout r = row();
            int n = gradient ? GRADIENTS.length : COLORS.length;
            for (int i = 0; i < n; i++) {
                int[] c = gradient ? GRADIENTS[i] : new int[]{COLORS[i]};
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        gradient ? c : new int[]{c[0], c[0]});
                g.setShape(GradientDrawable.OVAL);
                g.setStroke(dp(1), 0xFFBFC6B8);
                View dot = new View(this);
                dot.setBackground(g);
                dot.setOnClickListener(v -> { set.accept(c.clone()); editor.invalidate(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(30));
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                r.addView(dot, lp);
            }
            h.addView(r);
            body().addView(h);
        }
    }

    private void shapePanel() {
        Layer l = editor.selected;
        open("Shapes");
        if (l.shape.equals("square")) slider("Radius", 0, 100, l.radius, v -> l.radius = v);
        swatches("Fill", c -> l.fill = c);
        slider("Stroke Width", 0, 60, l.strokeWidth, v -> l.strokeWidth = v);
        swatches("Stroke Color", c -> l.stroke = c);
    }

    private void shadowPanel() {
        Layer l = editor.selected;
        LinearLayout body = open("Shadow");
        Switch on = new Switch(this);
        on.setText("Enabled");
        on.setChecked(l.shadow);
        on.setOnCheckedChangeListener((v, c) -> { l.shadow = c; editor.invalidate(); });
        body.addView(on);
        swatches("Color", c -> l.shadowColor = c[0]);
        slider("Blur Radius", 0, 80, l.blur, v -> l.blur = v);
        slider("Offset X", -80, 80, l.dx, v -> l.dx = v);
        slider("Offset Y", -80, 80, l.dy, v -> l.dy = v);
    }

    private void backgroundPanel() {
        open("Color");
        swatches("Background", c -> page.bg = c);
    }

    private void shapeSheet() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout v = column();
        v.setBackground(round(BG, 28));
        v.setPadding(dp(16), dp(16), dp(16), dp(20));
        v.addView(text("Shapes", 18));
        GridLayout g = new GridLayout(this);
        g.setColumnCount(6);
        for (String kind : Render.SHAPES) {
            View cell = new View(this) {
                @Override protected void onDraw(Canvas c) {
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(GREEN);
                    c.translate(getWidth() / 2f, getHeight() / 2f);
                    c.drawPath(Render.path(kind, getWidth() * .55f, getHeight() * .55f, 0), p);
                }
            };
            cell.setBackground(round(BAR, 14));
            cell.setOnClickListener(x -> {
                Layer l = new Layer();
                l.shape = kind;
                insert(l);
                dialog.dismiss();
                shapePanel();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = lp.height = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 6 - dp(6);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            g.addView(cell, lp);
        }
        v.addView(g);
        dialog.setContentView(v);
        Window w = dialog.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        dialog.show();
        w.setLayout(-1, -2);
    }

    // ---------- layers and canvases ----------

    private void toggleSide(String mode) {
        boolean close = side.getVisibility() == View.VISIBLE && mode.equals(sideMode);
        sideMode = mode;
        side.setVisibility(close ? View.GONE : View.VISIBLE);
        if (!close) fillSide();
    }

    private void fillSide() {
        side.removeAllViews();
        LinearLayout head = row();
        head.addView(pill("Layers", sideMode.equals("layers"), () -> { sideMode = "layers"; fillSide(); }));
        head.addView(pill("Canvases " + pages.size(), sideMode.equals("canvases"), () -> { sideMode = "canvases"; fillSide(); }));
        side.addView(head);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = column();
        sv.addView(list);
        side.addView(sv, -1, -1);
        if (sideMode.equals("layers")) {
            if (page.layers.isEmpty()) list.addView(text("No layers yet", 13));
            for (int i = page.layers.size() - 1; i >= 0; i--) {
                Layer l = page.layers.get(i);
                Page one = new Page();
                one.bg = null;
                one.layers.add(l);
                LinearLayout r = card(list, l == editor.selected);
                r.addView(thumb(one), dp(44), dp(44));
                r.addView(pill(l.visible ? "◉" : "◌", false, () -> { page.snapshot(); l.visible = !l.visible; redraw(); }));
                r.addView(pill(l.locked ? "🔒" : "🔓", false, () -> { l.locked = !l.locked; redraw(); }));
                r.setOnClickListener(v -> { editor.selected = l; panel.removeAllViews(); refresh(); });
            }
        } else {
            for (int i = 0; i < pages.size(); i++) {
                Page p = pages.get(i);
                LinearLayout r = card(list, p == page);
                r.addView(thumb(p), dp(60), dp(60));
                r.addView(text("  Canvas " + (i + 1), 13));
                r.setOnClickListener(v -> show(p));
            }
        }
    }

    private LinearLayout card(LinearLayout list, boolean active) {
        LinearLayout r = row();
        r.setPadding(dp(6), dp(6), dp(6), dp(6));
        r.setBackground(active ? outline(LIGHT, 14) : round(BG, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        list.addView(r, lp);
        return r;
    }

    private ImageView thumb(Page p) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(Render.bitmap(p, 160));
        return v;
    }

    private void addCanvas() {
        Page p = new Page();
        pages.add(p);
        show(p);
        toast("New canvas");
    }

    private void show(Page p) {
        page = p;
        editor.page = p;
        drop();
    }

    Page current() { return page; }

    // ---------- files ----------

    private void menu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        m.getMenu().add("Save as PNG").setOnMenuItemClickListener(i -> { export(); return true; });
        m.getMenu().add("New canvas").setOnMenuItemClickListener(i -> { addCanvas(); return true; });
        m.getMenu().add("Clear canvas").setOnMenuItemClickListener(i -> {
            new AlertDialog.Builder(this).setMessage("Remove all layers?")
                    .setPositiveButton("Remove", (a, b) -> { page.snapshot(); page.layers.clear(); drop(); })
                    .setNegativeButton("Cancel", null).show();
            return true;
        });
        m.show();
    }

    private void pick() {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE), 1);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null) return;
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), data.getData()),
                    (dec, info, src) -> {
                        dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        if (big > 2048) dec.setTargetSampleSize((big + 2047) / 2048);
                    });
            addImage(b, 800);
        } catch (Exception e) {
            toast("Could not open the picture");
        }
    }

    private void export() {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "DesignLab_" + System.currentTimeMillis() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DesignLab");
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            Render.bitmap(page, 2160).compress(Bitmap.CompressFormat.PNG, 100, out);
            toast("Saved to Pictures/DesignLab");
        } catch (Exception e) {
            toast("Could not save");
        }
    }

    // ---------- small view helpers ----------

    private int dp(int v) { return Math.round(v * d); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setGravity(Gravity.CENTER_VERTICAL); return v; }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(INK);
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private GradientDrawable outline(int color, int radius) {
        GradientDrawable g = round(color, radius);
        g.setStroke(dp(1), 0xFFC3C9BC);
        return g;
    }

    private TextView pill(String s, boolean on, Runnable action) {
        TextView t = text(s, 12);
        t.setPadding(dp(8), dp(6), dp(8), dp(6));
        if (on) t.setBackground(round(LIGHT, 14));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    ImageView icon(String name) {
        ImageView i = new ImageView(this);
        i.setImageResource(getResources().getIdentifier("ic_" + name, "drawable", getPackageName()));
        return i;
    }

    private ImageView circle(String name, View.OnClickListener l) {
        ImageView i = icon(name);
        i.setPadding(dp(10), dp(10), dp(10), dp(10));
        i.setBackground(outline(0xFFE4E8DE, 24));
        i.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMargins(dp(3), 0, dp(3), 0);
        i.setLayoutParams(lp);
        return i;
    }

    private ImageView small(LinearLayout parent, String name, View.OnClickListener l) {
        ImageView i = icon(name);
        i.setPadding(0, dp(11), 0, dp(11));
        i.setOnClickListener(l);
        parent.addView(i, new LinearLayout.LayoutParams(0, -1, 1));
        return i;
    }

    // ---------- text, stickers, shared by the tool screens ----------

    private void editText(Layer old) {
        EditText input = new EditText(this);
        input.setHint("Write something");
        if (old != null) input.setText(old.text);
        new AlertDialog.Builder(this).setTitle("Text").setView(input)
                .setPositiveButton("OK", (a, b) -> {
                    String t = input.getText().toString();
                    if (t.trim().isEmpty()) return;
                    if (old == null) addText(t);
                    else {
                        page.snapshot();
                        float size = 100 * old.h / textHeight(old);
                        old.text = t;
                        Render.fit(old, size);
                        redraw();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private float textHeight(Layer l) {
        RectF r = new RectF();
        Render.textPath(l).computeBounds(r, true);
        return Math.max(1, r.height());
    }

    private void addText(String t) {
        Layer l = new Layer();
        l.shape = "text";
        l.text = t;
        l.fill = new int[]{GREEN};
        Render.fit(l, 150);
        if (l.w > 960) { l.h *= 960 / l.w; l.w = 960; }
        insert(l);
        textPanel();
    }

    private void textPanel() {
        Layer l = editor.selected;
        LinearLayout body = open("Text");
        HorizontalScrollView h = new HorizontalScrollView(this);
        LinearLayout r = row();
        for (String f : FONTS) {
            TextView t = pill(f.replace("sans-serif", "sans"), false, () -> {
                l.font = f;
                Render.fit(l, 100 * l.h / textHeight(l));
                editor.invalidate();
            });
            t.setTypeface(Typeface.create(f, Typeface.BOLD));
            r.addView(t);
        }
        h.addView(r);
        body.addView(h);
        Switch mirror = new Switch(this);
        mirror.setText("Reflection");
        mirror.setChecked(l.reflection);
        mirror.setOnCheckedChangeListener((v, c) -> { l.reflection = c; editor.invalidate(); });
        body.addView(mirror);
        slider("3D Depth", 0, 60, l.depth, v -> l.depth = v);
        swatches("Fill", c -> l.fill = c);
        slider("Stroke Width", 0, 30, l.strokeWidth, v -> l.strokeWidth = v);
        swatches("Stroke Color", c -> l.stroke = c);
    }

    private void quotes() {
        String[] q = {"Simplicity is the soul of design", "Make it happen", "Dream big, start small",
                "Her g\u00fcn yeni bir ba\u015flang\u0131\u00e7", "Hayal et, tasarla, payla\u015f", "Az, \u00e7oktur"};
        new AlertDialog.Builder(this).setTitle("Quotes").setItems(q, (d, i) -> addText(q[i])).show();
    }

    private void stickers() {
        String[] e = {"\u2b50", "\u2764\ufe0f", "\ud83d\udd25", "\ud83c\udf89", "\ud83c\udf84", "\ud83e\udd8c", "\ud83c\udf81", "\u2744\ufe0f", "\ud83d\ude0e", "\ud83d\ude80", "\ud83c\udf3f", "\ud83d\udcf7"};
        new AlertDialog.Builder(this).setTitle("Stickers").setItems(e, (d, i) -> {
            Bitmap b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(240);
            p.setTextAlign(Paint.Align.CENTER);
            new Canvas(b).drawText(e[i], 150, 235, p);
            addImage(b, 300);
        }).show();
    }

    void addImage(Bitmap b, float longest) {
        Layer l = new Layer();
        l.image = b;
        float k = longest / Math.max(b.getWidth(), b.getHeight());
        l.w = b.getWidth() * k;
        l.h = b.getHeight() * k;
        insert(l);
    }

    /** New picture for a layer; the old one stays in the undo history. */
    void replaceImage(Layer l, Bitmap b) {
        page.snapshot();
        float k = l.w / l.image.getWidth();
        l.image = b;
        l.w = b.getWidth() * k;
        l.h = b.getHeight() * k;
        redraw();
    }

    private void rasterize(Layer l) {
        Layer copy = l.copy();
        int pad = l.strokeWidth + l.depth + 4;
        Bitmap b = Bitmap.createBitmap((int) l.w + pad * 2, (int) l.h + pad * 2, Bitmap.Config.ARGB_8888);
        copy.cx = b.getWidth() / 2f;
        copy.cy = b.getHeight() / 2f;
        copy.angle = 0;
        copy.shadow = false;
        copy.reflection = false;
        copy.opacity = 100;
        Render.layer(new Canvas(b), copy, 1);
        page.snapshot();
        l.image = b;
        l.w = b.getWidth();
        l.h = b.getHeight();
        l.depth = 0;
        l.strokeWidth = 0;
        panel.removeAllViews();
        refresh();
    }

    @Override protected void onStop() {
        super.onStop();
        Store.save(this, pages);
    }
}
