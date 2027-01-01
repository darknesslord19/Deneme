package app.darknes.designlab;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.BlendMode;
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
    static final int CHECK = 0xFFDDDDDD;             // stands for "transparent" in thumbnails
    static int BG = 0xFFF8FBF3, BAR = 0xFFEDEFE6, GREEN = 0xFF46693F, LIGHT = 0xFFDAE7D1, INK = 0xFF22291F;
    static final int[] COLORS = {0xFF000000, 0xFFFFFFFF, 0xFFE60000, 0xFF0000EE, 0xFFF9C6CF, 0xFFA30F1F,
            0xFFD6005F, 0xFFF4B3CF, 0xFF7A0048, 0xFF8E12A8, 0xFF2E7D32, 0xFF33E89E};
    static final int[][] GRADIENTS = {{0xFF222222, 0xFFEEEEEE}, {0xFFC2255C, 0xFF3B1E6E}, {0xFFFFA000, 0xFFFFD43B},
            {0xFF33E89E, 0xFF0F3443}, {0xFFD4FC50, 0xFF2BB673}, {0xFF98D847, 0xFF0E8C80}, {0xFF9E9E9E, 0xFF339AF0}};

    final ArrayList<Page> pages = new ArrayList<>();
    Page page;
    Layer clipboard;
    EditorView editor;
    LinearLayout panel, tools, tabs, side, layerButtons;
    private View titlePill;
    private View toolScroll;
    private FrameLayout stage;
    private ImageView undo, redo, zoomButton, gridButton;
    private LinearLayout headTop, headSecond;
    private boolean freshShape, shapeNew, shapeAgain;
    private Layer shapeLayer;                // the shape whose screen is open
    private LinearLayout head, textHead, dock, quick, gridBar;
    private java.util.ArrayList<TextUi.Tool> gathered;
    private boolean textMode;           // the lettering screen is open only when asked for
    private String tab = "shapes", sideMode;
    private float d;

    private static boolean running;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Crash.watch(this);
        Theme.apply(this);
        Settings.language(this);
        T.load(this);
        getTheme().applyStyle(Theme.style(this), true);
        d = getResources().getDisplayMetrics().density;
        Fonts.init(this);
        getWindow().setStatusBarColor(BAR);
        getWindow().setNavigationBarColor(BAR);
        getWindow().getDecorView().setSystemUiVisibility(Theme.night ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if (Theme.night) getTheme().applyStyle(R.style.Night, true);
        ArrayList<Page> saved = Store.load(this);
        if (saved.isEmpty()) pages.add(page = new Page());
        else { pages.addAll(saved); page = pages.get(0); }
        Autosaves.opened(pages);
        if (b == null) incoming = opened(getIntent());
        if (b != null && running) { build(); return; }      // rebuilt for a new look: nothing to ask
        running = true;
        boolean unfinished = false;
        for (Page one : pages) unfinished |= !one.layers.isEmpty();
        long saved_at = new java.io.File(getFilesDir(), "project/project.json").lastModified();
        boolean ask = unfinished && incoming == null;
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        Splash opening = new Splash(this);
        setContentView(opening);
        opening.postDelayed(() -> {
            if (isDestroyed()) return;
            ((android.view.ViewGroup) opening.getParent()).removeView(opening);
            build();
            addContentView(opening, new android.view.ViewGroup.LayoutParams(-1, -1));      // over the editor while it fades
            if (ask) {                // the question comes up over the opening: the editor never shows in between
                Cinema.restore(this, saved_at);
                opening.postDelayed(() -> {
                    if (isDestroyed()) return;
                    ((android.view.ViewGroup) opening.getParent()).removeView(opening);
                    getWindow().setStatusBarColor(BAR);
                    getWindow().setNavigationBarColor(BAR);
                    Cinema.tourOnce(this);
                }, 600);
                return;
            }
            opening.animate().alpha(0).scaleX(1.03f).scaleY(1.03f).setDuration(Splash.FADE).withEndAction(() -> {
                ((android.view.ViewGroup) opening.getParent()).removeView(opening);
                if (isDestroyed()) return;
                getWindow().setStatusBarColor(BAR);
                getWindow().setNavigationBarColor(BAR);
                Cinema.tourOnce(this);
                openIncoming();
            });
        }, Splash.LENGTH);
    }

    private void build() {
        if (isDestroyed()) return;
        Crash.report(this);
        if (Home.ready(this)) syncHome(false);
        else if (!getSharedPreferences("home", MODE_PRIVATE).getBoolean("asked", false)) {
            getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("asked", true).apply();
            new Handler(getMainLooper()).postDelayed(() -> { if (!isDestroyed()) chooseHome(); }, 600);
        }
        LinearLayout root = column();
        root.setBackgroundColor(BG);

        head = column();
        head.setBackground(Ui.sheet(this, true));
        head.setPadding(dp(12), dp(6), dp(12), dp(8));
        LinearLayout top = row();
        top.setBackground(outline(BAR, 34));
        top.setPadding(dp(5), dp(5), dp(5), dp(5));
        Ui.eyedropper = done -> Eyedropper.open(this, done);
        top.addView(circle("add", this::addMenu));
        top.addView(Ui.divider(this));
        top.addView(circle("export", v -> Export.open(this)));
        FrameLayout middle = new FrameLayout(this);
        TitlePill title = new TitlePill(this);
        title.setBackground(round(GREEN, 30));
        middle.addView(title, new FrameLayout.LayoutParams(dp(150), dp(42), Gravity.CENTER));
        layerButtons = row();
        layerButtons.setGravity(Gravity.CENTER);
        layerButtons.addView(circle("edit", v -> {
            Layer l = editor.selected;
            if (l == null) return;
            if (l.image != null) ImageTools.filters(this, l);
            else if (l.shape.equals("text")) editText(l);
            else shapePanel();
        }));
        layerButtons.addView(circle("trash", v -> remove()));
        middle.addView(layerButtons, new FrameLayout.LayoutParams(-1, -1));
        titlePill = title;
        top.addView(middle, new LinearLayout.LayoutParams(0, dp(44), 1));
        top.addView(Ui.divider(this));
        top.addView(circle("quote", v -> quotes()));
        top.addView(circle("menu", this::menu));
        head.addView(top);
        headTop = top;

        LinearLayout second = row();
        headSecond = second;
        second.setBackground(outline(BAR, 30));
        second.setPadding(dp(6), 0, dp(6), 0);
        undo = small(second, "undo", v -> { page.undo(); drop(); });
        redo = small(second, "redo", v -> { page.redo(); drop(); });
        undo.setOnLongClickListener(v -> { ProTools.history(this); return true; });
        zoomButton = small(second, "zoom", v -> {
            float s = editor.getScaleX() > 1 ? 1 : 1.6f;
            editor.setScaleX(s);
            editor.setScaleY(s);
        });
        gridButton = small(second, "grid", v -> {
            editor.grid = !editor.grid;
            v.setBackground(editor.grid ? round(Ui.LIGHT, 22) : null);
            showGridBar(editor.grid);
            editor.invalidate();
        });
        small(second, "canvases", v -> toggleSide("canvases"));
        small(second, "layers", v -> toggleSide("layers"));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(46));
        sp.setMargins(dp(20), dp(6), dp(20), 0);
        head.addView(second, sp);
        root.addView(head);
        buildTextHead();
        root.addView(textHead);

        stage = new FrameLayout(this);
        editor = new EditorView(this, page);
        editor.text = new EditorView.Lettering() {
            @Override public float size(Layer l) { return textSize(l); }
            @Override public void width(Layer l, float size, float width) {
                // the side handle sets the line width: words move down or up, letters keep their shape
                l.wrap = Math.max(100, Math.round(width * 100 / Math.max(1, size)));
                Render.fit(l, size);
            }
        };
        editor.bandAllowed = () -> panel.getChildCount() == 0;
        editor.onChange = () -> {
            // the sticker panel stays while stickers are moved, the shape screen while its shape is
            if (!stickers && !(editor.editing && editor.selected == shapeLayer)) panel.removeAllViews();
            refresh();
        };
        stage.addView(editor, -1, -1);
        applyGraphics();
        side = column();
        GradientDrawable drawer = round(BAR, 0);             // flush with the edge: nothing shows beside it
        drawer.setCornerRadii(new float[]{0, 0, dp(24), dp(24), dp(24), dp(24), 0, 0});
        side.setBackground(drawer);
        side.setPadding(dp(9), dp(6), dp(6), dp(6));
        side.setVisibility(View.GONE);
        FrameLayout.LayoutParams sideAt = new FrameLayout.LayoutParams(dp(230), -1, Gravity.START);
        sideAt.setMargins(0, dp(12), 0, dp(12));
        stage.addView(side, sideAt);
        buildQuick();
        gridBar = row();
        gridBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams gridAt = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        gridAt.bottomMargin = dp(4);
        stage.addView(gridBar, gridAt);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout foot = column();
        foot.setBackground(Ui.sheet(this, false));
        foot.setPadding(dp(8), dp(8), dp(8), dp(6));
        panel = column();
        foot.addView(panel);
        dock = column();
        foot.addView(dock);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        tools = row();
        tools.setGravity(Gravity.TOP);
        scroll.addView(tools);
        foot.addView(scroll);
        toolScroll = scroll;
        tabs = row();
        foot.addView(tabs);
        root.addView(foot);
        setContentView(root);
        Press.watch(getWindow());
        refresh();
        if (Appearance.again) {
            Appearance.again = false;
            Appearance.open(this, () -> {});
        }
    }

    // ---------- tool strip ----------

    private void refresh() {
        if (panel.getChildCount() == 0) shapeMode(false);
        editor.guide = 0;
        editor.shadowOf = null;
        editor.echoOf = null;
        if (editor.selected != null && !page.layers.contains(editor.selected)) editor.selected = null;
        tools.removeAllViews();
        if (editor.multi != null) {
            editor.multi.retainAll(page.layers);
            editor.selected = null;
        }
        Layer l = editor.selected;
        layerButtons.setVisibility(l != null ? View.VISIBLE : View.GONE);
        titlePill.setVisibility(l != null ? View.GONE : View.VISIBLE);
        toolScroll.setVisibility(panel.getChildCount() == 0 ? View.VISIBLE : View.GONE);
        tabs.setVisibility(panel.getChildCount() == 0 ? View.VISIBLE : View.GONE);
        if (l == null) groupedFor = null;
        boolean written = l != null && editor.multi == null && l.image == null && l.shape.equals("text");
        if (!written) textMode = false;
        boolean lettering = written && textMode;
        boolean docked = lettering && panel.getChildCount() == 0;
        head.setVisibility(lettering ? View.GONE : View.VISIBLE);
        textHead.setVisibility(lettering ? View.VISIBLE : View.GONE);
        dock.setVisibility(docked ? View.VISIBLE : View.GONE);
        showGridBar(editor.grid && !lettering);
        if (lettering) {
            toolScroll.setVisibility(View.GONE);
            tabs.setVisibility(View.GONE);
            ((TextView) ((LinearLayout) textHead.getChildAt(1)).getChildAt(1)).setText(page.w + " × " + page.h);
        }
        if (editor.multi == null && gathered == null && !lettering && !(l != null && l.image == null && l.shape.equals("text") && textMode))
            tool("zoom", "Araç Ara", this::findTool);
        if (editor.multi != null) multiTools();
        else if (l != null) {
            boolean picture = l.image != null, words = !picture && l.shape.equals("text");
            if (l != groupedFor) {
                group = "";
                groupedFor = l;
                if (words) tab = "text";
            }
            if (words && !textMode) {           // touching words only picks them up: the screen stays
                tool("sliders", "Yazı araçları", () -> { textMode = true; refresh(); });
                tool("edit", "Düzenle", () -> editText(l));
                tool("text", "Yazı tipi", () -> fontPanel(l));
                tool("palette", "Renk", () -> colourPanel(l));
                tool("blend", "Blend", () -> Echo.panel(this, l));
                tool("glow", "Parlak yazı", () -> shinePanel(l));
                tool("size", "Boyut", () -> sizePanel(l));
                tool("nudge", "Hassas Taşı", () -> nudgePanel(l));
                tool("copy", "Çoğalt", () -> { Layer n = l.copy(); n.cx += 40; n.cy += 40; insert(n); });
                tool("trash", "Sil", this::remove);
            } else if (words) {
                gathered = new java.util.ArrayList<>();
                textTools(l);
                if (panel.getChildCount() == 0)
                    TextUi.dock(this, dock, l, gathered, () -> fontPanel(l), by -> {
                        page.snapshot();
                        l.w = (l.w - l.padL - l.padR) * by + l.padL + l.padR;
                        l.h = (l.h - l.padT - l.padB) * by + l.padT + l.padB;
                        redraw();
                    });
                gathered = null;
            }
            else if (l.screen != null && !l.device.isEmpty() && !group.isEmpty()) tool("zoom", "Ekranı Ayarla", () -> ScreenFit.open(this, l));
            if (!words) switch (group) {
                case "":
                    if (!picture && l.device.isEmpty()) {
                        tool("palette", "Renk", () -> colourPanel(l));
                        tool("stroke", "Kontur", () -> strokePanel(l));
                        tool("blend", "Blend", () -> Echo.panel(this, l));
                    }
                    if (!l.device.isEmpty()) {
                        tool("image", "Screen picture", () -> pickScreens(l));
                        if (l.screen != null) tool("zoom", "Ekranı Ayarla", () -> ScreenFit.open(this, l));
                    } else if (picture && !frames().isEmpty()) tool("canvases", "Into screen", () -> intoScreen(l));
                    if (words) {
                        tool("edit", "Edit", () -> editText(l));
                        tool("text", "Style", () -> styleSheet(l));
                        tool("bezier", "Redraw letters", () -> LetterScreen.open(this, l));
                    } else if (!picture) tool("edit", "Edit", this::shapePanel);
                    tool("nudge", "Hassas Taşı", () -> nudgePanel(l));
                    tool("size", "Boyut", () -> sizePanel(l));
                    tool("play", "Canlandır", () -> animPanel(l));
                    if (!picture) folder("shadow", "Stil");
                    onPicture(l, "tul", "Tül fırçası", x -> TulScreen.open(this, x));
                    onPicture(l, "mask", "Kırpma", x -> PhotoTools.crop(this, x));
                    onPicture(l, "dropper", "Renk paleti", x -> PhotoTools.palette(this, x));
                    onPicture(l, "blend", "Çift poz", x -> PhotoTools.exposure(this, x));
                    onPicture(l, "blur", "Bulanık fırça", x -> PhotoTools.blur(this, x));
                    onPicture(l, "sliders", "Ayarla", x -> PhotoStudio.open(this, x, PhotoStudio.ADJUST));
                    onPicture(l, "tint", "Filtreler", x -> PhotoStudio.open(this, x, PhotoStudio.LOOKS));
                    onPicture(l, "glow", "Efektler", x -> PhotoStudio.open(this, x, PhotoStudio.EFFECTS));
                    onPicture(l, "depth", "Lens Bulanıklığı", x -> LensBlur.open(this, x));
                    onPicture(l, "wand", "Sihirli Seçim", x -> Select.open(this, x));
                    onPicture(l, "palette", "Renk", x -> PhotoStudio.open(this, x, PhotoStudio.COLOUR));
                    folder("magic", "AI Araçları");
                    folder("face", "Rötuş");
                    folder("scissors", "Kesme");
                    folder("bg_ai", "Arka Plan");
                    folder("crop", "Dönüştür");
                    if (picture) folder("shadow", "Stil");
                    folder("layers", "Katman");
                    tool("replace", "Replace", () -> pickReplace(l));
                    tool("trash", "Delete", this::remove);
                    break;
                case "AI Araçları":
                    back();
                    onPicture(l, "enhance", "AI Büyüt", x -> AiTools.upscale(this, x));
                    onPicture(l, "heal", "Onarım Stüdyosu", x -> AiTools.restore(this, x));
                    onPicture(l, "palette", "Renklendir", x -> ColorStudio.open(this, ColorStudio.PHOTO, x));
                    onPicture(l, "palette", "AI Renk", x -> AiTools.colorize(this, x));
                    onPicture(l, "tint", "Çizim Boyama", x -> ColorStudio.open(this, ColorStudio.DRAWING, x));
                    onPicture(l, "eye", "Kırmızı Göz", x -> ColorStudio.open(this, ColorStudio.RED_EYE, x));
                    onPicture(l, "heal", "AI Nesne Sil", x -> Studio.remove(this, x));
                    onPicture(l, "depth", "3D Fotoğraf", x -> AiTools.depth(this, x));
                    onPicture(l, "tint", "Çizim Efekti", x -> AiTools.cartoon(this, x));
                    break;
                case "Rötuş":
                    back();
                    onPicture(l, "face", "Makeup", x -> Retouch.makeup(this, x));
                    onPicture(l, "face", "Skin Retouch", x -> Studio.skin(this, x));
                    onPicture(l, "eye", "Eye Colour", x -> Studio.eyes(this, x));
                    onPicture(l, "eye", "Kırmızı Göz", x -> ColorStudio.open(this, ColorStudio.RED_EYE, x));
                    onPicture(l, "heal", "Remove Object", x -> Studio.remove(this, x));
                    onPicture(l, "heal", "Healing Brush", x -> MoreTools.brush(this, x, "heal", "Healing Brush", new String[]{"Heal", "Restore"}));
                    tool("copy", "Clone Stamp", () -> Retouch.clone(this));
                    onPicture(l, "enhance", "Sharpen", x -> Studio.sharpen(this, x));
                    onPicture(l, "enhance", "Auto Enhance", x -> replaceImage(x, Fx.autoEnhance(x.image)));
                    onPicture(l, "dodge", "Dodge / Burn", x -> MoreTools.brush(this, x, "dodge", "Dodge / Burn", new String[]{"Lighten", "Darken"}));
                    onPicture(l, "effect", "Effect Brush", x -> MoreTools.brush(this, x, "effect", "Effect Brush", new String[]{"Blur", "Pixelate", "Restore"}));
                    onPicture(l, "liquify", "Liquify", x -> MoreTools.brush(this, x, "liquify", "Liquify", new String[]{"Push", "Bloat", "Pinch", "Restore"}));
                    onPicture(l, "gradient", "Change Sky", x -> Retouch.sky(this, x));
                    onPicture(l, "recolor", "Replace Colour", x -> MoreTools.colorTool(this, x, "recolor", "Replace Colour", "replace"));
                    onPicture(l, "fabric", "Pattern Dress", x -> PatternScreen.open(this, x, null));
                    break;
                case "Kesme":
                    back();
                    onPicture(l, "wand", "Sihirli Seçim", x -> Select.open(this, x));
                    onPicture(l, "lasso", "Magnetic Cut", x -> LassoScreen.open(this, x));
                    onPicture(l, "erase", "Eraser", x -> MoreTools.brush(this, x, "erase", "Eraser", new String[]{"Erase", "Restore"}));
                    onPicture(l, "mask", "Mask", x -> MoreTools.brush(this, x, "mask", "Mask", new String[]{"Erase", "Restore"}));
                    onPicture(l, "erasecolor", "Erase Color", x -> MoreTools.colorTool(this, x, "erasecolor", "Erase Color", "erase"));
                    onPicture(l, "select", "Piece Eraser", x -> CutoutScreen.open(this, x, CutoutScreen.PIECE));
                    onPicture(l, "select", "Smart select", x -> MoreTools.colorTool(this, x, "select", "Smart select", "select"));
                    break;
                case "Arka Plan":
                    back();
                    onPicture(l, "bg_ai", "BG R. Auto", x -> CutoutScreen.open(this, x, CutoutScreen.AUTO));
                    onPicture(l, "erase", "BG R. Manual", x -> CutoutScreen.open(this, x, CutoutScreen.ERASE));
                    onPicture(l, "image", "Arka plan değiştir", x -> Backdrop.change(this, x));
                    onPicture(l, "depth", "Depth Blur", this::depthBlur);
                    onPicture(l, "depth", "Lens Bulanıklığı", x -> LensBlur.open(this, x));
                    onPicture(l, "text", "Text Behind", x -> Studio.textBehind(this, x));
                    onPicture(l, "shadow", "Cast Shadow", x -> Studio.shadow(this, x));
                    break;
                case "Dönüştür":
                    back();
                    onPicture(l, "crop", "Crop", x -> ImageTools.crop(this, x));
                    tool("rotate", "Rotate", () -> { open("Rotate"); slider("Angle", 0, 360, (int) l.angle, v -> l.angle = v); });
                    onPicture(l, "replace", "Yatay çevir", x -> flip(x, -1, 1));
                    onPicture(l, "rotate", "Dikey çevir", x -> flip(x, 1, -1));
                    onPicture(l, "perspective", "Perspektif düzelt", x -> Select.straighten(this, x));
                    onPicture(l, "warp", "Warp", x -> ImageTools.warp(this, x));
                    onPicture(l, "cube", "3D Object", x -> ImageTools.object3d(this, x));
                    tool("size", "Boyut", () -> sizePanel(l));
                    tool("position", "Position", () -> positionPanel(l));
                    tool("relpos", "Relative Position", () -> alignPanel(l));
                    break;
                case "Stil":
                    back();
                    tool("palette", "Color", () -> { open("Color"); swatches("", l.fill, true, c -> {
                        if (l.image == null) l.fill = c;
                        else l.image = tinted(l.image, c);
                    }); });
                    onPicture(l, "canvases", "Çerçeve", x -> Backdrop.frame(this, x));
                    tool("texture", "Texture", () -> pickTexture(l));
                    tool("opacity", "Opacity", () -> { open("Opacity"); slider("Opacity", 0, 100, l.opacity, v -> l.opacity = v); });
                    tool("glow", "Glow", () -> glowPanel(l));
                    tool("stroke", "Stroke", () -> strokePanel(l));
                    tool("shadow", "Shadow", this::shadowPanel);
                    tool("inner", "Inner Shadow", () -> { open("Inner Shadow");
                        innerControls(l);
                        slider("Size", 0, 80, l.inner, v -> l.inner = v);
                        slider("Light angle", 0, 360, l.light, v -> l.light = v); });
                    tool("bevel", "Bevel & Emboss", () -> bevelPanel(l));
                    tool("blend", "Layer blend mode", () -> blendDialog(l));
                    tool("bezier", "Follow Outline", () -> Outline.open(this, l));
                    break;
                default:
                    back();
                    tool("copy", "Copy", () -> { clipboard = l.copy(); toast("Layer copied: Paste puts it in this or any other canvas"); refresh(); });
                    tool("scissors", "Cut", () -> { clipboard = l.copy(); remove(); });
                    tool("canvases", "Duplicate", () -> { Layer n = l.copy(); n.cx += 40; n.cy += 40; insert(n); });
                    tool("front", "To Front", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(l); redraw(); });
                    tool("back", "To Back", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(floor(page), l); redraw(); });
                    tool("merge", "Flatten all", this::flatten);
                    onPicture(l, "watermark", "Watermark", x -> MoreTools.watermark(this, x));
                    onPicture(l, "trace", "Image Trace", x -> MoreTools.adjust(this, x, "trace", "Image Trace", "Colour levels", 2, 8, 4, Fx::trace));
                    if (picture) {
                        tool("resize", "Smart Resize", () -> sizePanel(l));
                        tool("palette", "Palette", () -> PaletteScreen.open(this, l.image));
                        tool("read", "Read Text", () -> readText(l.image));
                    }
            }
        } else if (tab.equals("text")) {
            tool("add", "Text", () -> editText(null));
            tool("quote", "Quotes", this::quotes);
            tool("text", "Yazı düzenleri", () -> Social.lettering(this));
            tool("read", "Read Text", () -> readText(Render.bitmap(page, 1600)));
            tool("table", "Table", () -> ToolStudio.table(this));
            tool("qr", "QR", () -> QrScreen.open(this));
        } else if (tab.equals("magic")) {
            tool("palette", "Palette", () -> PaletteScreen.open(this, Render.bitmap(page, 400)));
            tool("qr", "QR", () -> QrScreen.open(this));
            tool("draw", "Draw", () -> DrawScreen.open(this));
            tool("gradient", "Silk", () -> SilkScreen.open(this));
            tool("canvases", "Templates", () -> TemplateScreen.open(this));
            tool("share", "Sosyal şablon", () -> Social.open(this));
            tool("grid", "Collage", () -> CollageScreen.open(this));
            tool("table", "Mosaic", () -> Combine.mosaic(this));
            tool("image", "Panorama", () -> Combine.panorama(this));
            tool("play", "Animasyon", () -> AnimScreen.open(this));
            tool("play", "GIF Studio", () -> MotionScreen.open(this));
            tool("card", "IBAN Kartı", () -> ToolStudio.iban(this));
            tool("magic", "DesignLab AI", () -> AiLive.open(this));
            tool("magic", "AI Design", () -> AiScreen.open(this));
            tool("magic", "AI Prompt", () -> ToolStudio.prompt(this));
            tool("heal", "Onarım Stüdyosu", this::restorePhoto);
            tool("palette", "Renklendir", () -> ColorStudio.open(this, ColorStudio.PHOTO, null));
            tool("tint", "Çizim Boyama", () -> ColorStudio.open(this, ColorStudio.DRAWING, null));
            tool("eye", "Kırmızı Göz", () -> ColorStudio.open(this, ColorStudio.RED_EYE, null));
        } else if (tab.equals("image")) {
            tool("image", "Görseller", () -> Pack.backgrounds(this));
            tool("palette", "Color", this::colourGround);
            tool("gradient", "Silk", () -> SilkScreen.open(this));
            tool("palette", "Theme colour", this::themePaper);
            tool("opacity", "Transparent", this::clearGround);
            tool("image", "From Gallery", this::pick);
            tool("share", "Sosyal şablon", () -> Social.open(this));
            tool("grid", "Collage", () -> CollageScreen.open(this));
            tool("canvases", "Templates", () -> TemplateScreen.open(this));
        } else {
            tool("shapes", "Shapes", this::shapeSheet);
            tool("sticker", "Icons", () -> IconScreen.open(this));
            tool("image", "Import", this::pick);
            tool("sticker", "Stickers", () -> Stickers.panel(this));
            tool("face", "Karakterler", () -> Characters.open(this));
            tool("shapes", "İkon stüdyosu", () -> IconStudio.open(this));
            tool("draw", "Draw", () -> DrawScreen.open(this));
            tool("magic", "Efekt Fırçası", () -> EffectBrush.open(this));
            tool("bezier", "Pen", () -> MoreTools.bezier(this));
            tool("merge", "Flatten all", this::flatten);
            if (clipboard != null) tool("paste", "Paste", () -> insert(clipboard.copy()));
        }
        tabs.removeAllViews();
        for (String t : new String[]{"palette", "text", "shapes", "image", "magic"}) {
            ImageView i = icon(t);
            i.setPadding(0, dp(7), 0, dp(7));
            if (t.equals(tab)) i.setBackground(round(LIGHT, 20));
            i.setOnClickListener(v -> {
                tab = t;
                editor.multi = null;
                stickers = false;
                toolScroll.setVisibility(View.VISIBLE);
                Layer chosen = editor.selected;       // the T tab keeps the chosen words, with all their tools
                if (!(t.equals("text") && chosen != null && chosen.image == null && chosen.shape.equals("text")))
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

    /** Everything that can be done to the chosen words, in one row. */
    private void textTools(Layer l) {
        tool("roller", "Stil galerisi", () -> styleSheet(l));
        tool("edit", "Düzenle", () -> editText(l));
        tool("trash", "Sil", this::remove);
        tool("text", "Yazı tipi", () -> fontPanel(l));
        tool("palette", "Renk", () -> colourPanel(l));
        tool("blend", "Blend", () -> Echo.panel(this, l));
        tool("canvases", "Çoğalt", () -> { Layer n = l.copy(); n.cx += 40; n.cy += 40; insert(n); });
        tool("multi", "Daha fazla seç", () -> startMulti(l));
        tool("magic", "AI Prompt", () -> ToolStudio.prompt(this));
        tool("front", "Öne getir", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(l); redraw(); });
        tool("back", "Arkaya gönder", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(floor(page), l); redraw(); });
        tool("position", "Konum", () -> stepPanel(l));
        tool("relpos", "Göreli konum", () -> alignPanel(l));
        tool("size", "Boyut", () -> sizePanel(l));
        tool("padding", "İç boşluk", () -> paddingPanel(l));
        tool("texture", "Doku", () -> texturePanel(l));
        tool("opacity", "Opaklık", () -> { open("Opaklık"); slider("Opaklık", 0, 100, l.opacity, v -> l.opacity = v); });
        tool("rotate", "Döndür", () -> { open("Döndür"); slider("Açı", 0, 360, (int) l.angle, v -> l.angle = v); });
        tool("mask", "Maske", () -> maskPanel(l));
        tool("erase", "Silgi", () -> EraseScreen.open(this, l));
        tool("tul", "Tül fırçası", () -> TulScreen.open(this, l));
        tool("bezier", "Harfleri yeniden çiz", () -> LetterScreen.open(this, l));
        tool("fold", "Daralt", () -> foldPanel(l));
        tool("pathfx", "Yol efektleri", () -> PathFx.open(this, l));
        tool("papercut", "Kâğıt kesme", () -> PaperCut.open(this, l));
        tool("colormesh", "Renk geçişi ağı", () -> ColorMesh.open(this, l));
        tool("blend", "Karıştırma", () -> Workshop.steps(this, l));
        tool("envelope", "Zarf", () -> envelopePanel(l));
        tool("mesh", "Ağ", () -> BendScreen.open(this, l, 4, 4, "Ağ"));
        tool("bendbrush", "Bükme fırçası", () -> Workshop.brush(this, l));
        tool("cutfill", "Kes ve doldur", () -> Workshop.builder(this, l));
        tool("puppet", "Kukla", () -> Workshop.puppet(this, l));
        tool("liquid", "Sıvı birleştirme", () -> Workshop.liquid(this, l));
        tool("cutfold", "Kes ve katla", () -> Workshop.cutFold(this, l));
        tool("weave", "Harfleri dokuma", () -> later("Harfleri dokuma"));
        tool("mockup", "Maket", () -> Workshop.mockup(this, l));
        tool("sticker", "Kalın / İtalik", () -> biuPanel(l));
        tool("transform", "Dönüştür", () -> transformPanel(l));
        tool("charstyle", "Karakter stilleri", () -> charPanel(l));
        tool("curve", "Eğri", () -> curvePanel(l));
        tool("perspective", "Perspektif", () -> perspectivePanel(l));
        tool("skew", "Çarpıt", () -> { warpPanel(l, "Çarpıt", new String[]{"Yay", "Alt yay", "Üst yay", "Kemer", "Şişkin", "Bayrak", "Yükselen", "Düz"},
                    new String[]{"Üst yay", "Alt yay", "Köprü", "Kemer", "Şişkin", "Bayrak", "Yükselen", "Düz"});
            refitSlider(l, "Yatay eğim", -100, 100, l.slant, v -> l.slant = v);
            refitSlider(l, "Dikey eğim", -100, 100, l.skewY, v -> l.skewY = v); });
        tool("onpath", "Yol üzerinde", () -> pathPanel(l));
        tool("vertical", "Dikey", () -> verticalPanel(l));
        tool("textbox", "Metin kutusu", () -> { paddingPanel(l);
            refitSlider(l, "Satır genişliği (0 = sınırsız)", 0, 2000, l.wrap, v -> l.wrap = v); });
        tool("backdrop", "Arka plan", () -> backPanel(l));
        tool("al_center", "Hizala", () -> alignText(l));
        tool("paragraph", "Paragraf", () -> paragraphPanel(l));
        tool("parastyle", "Paragraf stilleri", () -> paragraphStyles(l));
        tool("spacing", "Aralık", () -> { open("Aralık");
            refitSlider(l, "Harf aralığı", -20, 100, l.track, v -> l.track = v);
            refitSlider(l, "Satır aralığı", 60, 250, l.leading, v -> l.leading = v); });
        tool("letterspace", "Harf aralığı", () -> { open("Harf aralığı");
            refitSlider(l, "Harf aralığı", -20, 100, l.track, v -> l.track = v); });
        tool("linespace", "Satır aralığı", () -> { open("Satır aralığı");
            refitSlider(l, "Satır aralığı", 60, 250, l.leading, v -> l.leading = v); });
        tool("stroke", "Kontur", () -> strokePanel(l));
        tool("dotted", "Noktalı kenar", () -> { strokePanel(l); l.strokeStyle = java.util.Arrays.asList(Stroke.STYLES).indexOf("Noktalı"); editor.invalidate(); });
        tool("swapfill", "Dolgu / kontur değiştir", () -> swapFill(l));
        tool("shadow", "Gölge", this::shadowPanel);
        tool("glow", "Parlak yazı", () -> shinePanel(l));
        tool("palette", "Harf boya", () -> letterPaintPanel(l));
        tool("sliders", "Harf ayarı", () -> letterTunePanel(l));
        tool("curve", "Dalga", () -> { open("Dalga");
            refitSlider(l, "Dalga yüksekliği", -50, 50, l.wave, v -> l.wave = v);
            refitSlider(l, "Harf eğimi", -35, 35, l.tilt, v -> l.tilt = v); });
        tool("inner", "İç gölge", () -> { open("İç gölge");
            innerControls(l);
            body().addView(text("Kabartma tarzı iç gölge", 12));
            slider("Boyut", 0, 80, l.inner, v -> l.inner = v);
            slider("Işık açısı", 0, 360, l.light, v -> l.light = v); });
        tool("bevel", "Eğim ve kabartma", () -> bevelPanel(l));
        tool("blur", "Bulanıklık", () -> { open("Bulanıklık"); slider("Gauss", 0, 60, l.soft, v -> l.soft = v);
            choices(body(), new String[]{"Diğer bulanıklık türleri"}, -1, i -> Workshop.blur(this, l)); });
        tool("feather", "3D Tüy", () -> Workshop.fur(this, l));
        tool("rotate3d", "3D döndürme", () -> turnPanel(l));
        tool("cube", "3D metin", () -> { open("3D metin"); slider("Derinlik", 0, 80, l.depth, v -> l.depth = v); });
        tool("shadow3d", "3D gölge", () -> { open("3D gölge");
            slider("Uzunluk", 0, 120, l.drop3d, v -> l.drop3d = v);
            slider("Açı", 0, 360, l.drop3dAngle, v -> l.drop3dAngle = v);
            swatches("Renk", new int[]{l.shadowColor}, false, c -> l.shadowColor = c[0]); });
        tool("reflect", "Yansıma", () -> reflectPanel(l));
        tool("layerblend", "Katman karışım modu", () -> blendDialog(l));
        tool("play", "Canlandır", () -> animPanel(l));
        tool("menu", "Hizalama", () -> linePanel(l));
        tool("glow", "Parlama", () -> glowPanel(l));
        tool("bezier", "Dış hat", () -> Outline.open(this, l));
        tool("copy", "Kopyala", () -> { clipboard = l.copy(); toast("Kopyalandı"); refresh(); });
        tool("add", "Yeni yazı", () -> editText(null));
    }

    private void later(String name) {
        open(name);
        body().addView(text("Bu aracın içi henüz hazır değil. Videosunu gönderince aynısı eklenecek.", 14));
    }

    /** A slider that lays the box out again, so the letters keep their size. */
    private void refitSlider(Layer l, String label, int min, int max, int value, IntConsumer set) {
        slider(label, min, max, value, v -> refit(l, () -> set.accept(v)));
    }

    private Switch flag(LinearLayout into, String label, boolean on, Consumer<Boolean> set) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextSize(15);
        s.setChecked(on);
        s.setPadding(dp(4), dp(10), dp(4), dp(10));
        s.setOnCheckedChangeListener((v, c) -> { set.accept(c); editor.invalidate(); });
        into.addView(s, -1, -2);
        return s;
    }

    /** Three round buttons for the side the lines hold to, and justification. */
    private void alignText(Layer l) {
        LinearLayout body = open("Hizala");
        LinearLayout three = row();
        three.setGravity(Gravity.CENTER);
        String[] icons = {"al_left", "al_center", "al_right"};
        int[] side = {1, 0, 2};
        ImageView[] all = new ImageView[3];
        for (int i = 0; i < 3; i++) {
            final int k = i;
            all[i] = Ui.round(this, icons[i], 46, l.align == side[i] ? Ui.LIGHT : Ui.CHIP, v -> {
                refit(l, () -> l.align = side[k]);
                for (int j = 0; j < 3; j++) all[j].setBackground(round(j == k ? Ui.LIGHT : Ui.CHIP, 23));
                editor.invalidate();
            });
            three.addView(all[i]);
            ((LinearLayout.LayoutParams) all[i].getLayoutParams()).setMargins(dp(8), dp(4), dp(8), dp(4));
        }
        body.addView(three, -1, -2);
        flag(body, "İki yana yasla", l.justify, c -> refit(l, () -> l.justify = c));
    }

    private void paragraphPanel(Layer l) {
        alignText(l);
        ((TextView) ((LinearLayout) panel.getChildAt(0)).getChildAt(0)).setText("Paragraf");
        refitSlider(l, "Satır genişliği (0 = sınırsız)", 0, 2000, l.wrap, v -> l.wrap = v);
        refitSlider(l, "Satır aralığı", 60, 250, l.leading, v -> l.leading = v);
    }

    private void paragraphStyles(Layer l) {
        float size = textSize(l);
        LinearLayout body = open("Paragraf stilleri");
        String[] names = {"Başlık", "Alt başlık", "Gövde", "Alıntı", "Not"};
        float[] grow = {1.6f, 1.15f, .8f, .9f, .6f};
        boolean[] bold = {true, true, false, false, false};
        int[] lead = {105, 115, 140, 135, 125}, lean = {0, 0, 0, 20, 0};
        choices(body, names, -1, i -> {
            Render.fit(l, size);
            l.bold = bold[i];
            l.leading = lead[i];
            l.slant = lean[i];
            Render.fit(l, size * grow[i]);
            editor.invalidate();
        });
    }

    private void charPanel(Layer l) {
        LinearLayout body = open("Karakter stilleri");
        flag(body, "Kalın", l.bold, c -> refit(l, () -> l.bold = c));
        flag(body, "Eğik", l.slant != 0, c -> refit(l, () -> l.slant = c ? 22 : 0));
        flag(body, "Altı çizili", l.underline, c -> refit(l, () -> l.underline = c));
        java.util.Locale tr = new java.util.Locale("tr", "TR");
        choices(body, new String[]{"BÜYÜK HARF", "küçük harf"}, -1, i -> {
            refit(l, () -> l.text = i == 0 ? l.text.toUpperCase(tr) : l.text.toLowerCase(tr));
            editor.invalidate();
        });
    }

    private void innerControls(Layer l) {
        if (l.image != null) return;
        Switch on = new Switch(this);
        on.setText("Renkli iç gölge");
        on.setChecked(l.innerOn);
        on.setOnCheckedChangeListener((v, c) -> { l.innerOn = c; editor.invalidate(); });
        body().addView(on);
        swatches("Renk", new int[]{l.innerColor}, false, c -> { l.innerColor = c[0]; on.setChecked(true); });
        slider("Bulanıklık", 0, 40, l.innerBlur, v -> { l.innerBlur = v; on.setChecked(true); });
        slider("X kayması", -30, 30, l.innerX, v -> { l.innerX = v; on.setChecked(true); });
        slider("Y kayması", -30, 30, l.innerY, v -> { l.innerY = v; on.setChecked(true); });
        slider("Yoğunluk %", 0, 100, l.innerAlpha, v -> { l.innerAlpha = v; on.setChecked(true); });
    }

    private final java.util.TreeSet<Integer> chosenLetters = new java.util.TreeSet<>();
    private Layer lettersOf;

    /** One button per letter; the lit ones are what the controls below change. */
    private void letterRow(Layer l, LinearLayout body) {
        if (lettersOf != l) { chosenLetters.clear(); lettersOf = l; }
        java.util.LinkedHashMap<Integer, String> letters = new java.util.LinkedHashMap<>();
        int at = 0;
        for (String line : Render.wrapped(l).split("\n", -1)) {
            for (int k = 0; k < line.length(); ) {
                int n = Character.charCount(line.codePointAt(k));
                if (!line.substring(k, k + n).trim().isEmpty()) letters.put(at + k, line.substring(k, k + n));
                k += n;
            }
            at += line.length() + 1;
        }
        chosenLetters.retainAll(letters.keySet());
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = row();
        java.util.ArrayList<TextView> all = new java.util.ArrayList<>();
        Runnable light = () -> {
            int i = 0;
            for (int key : letters.keySet()) all.get(i++).setBackground(chosenLetters.contains(key) ? round(Ui.ACCENT, 10) : round(Ui.CHIP, 10));
        };
        for (java.util.Map.Entry<Integer, String> e : letters.entrySet()) {
            TextView t = text(e.getValue(), 16);
            t.setText(e.getValue());
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> {
                if (!chosenLetters.remove(e.getKey())) chosenLetters.add(e.getKey());
                light.run();
            });
            all.add(t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(38), dp(38));
            lp.rightMargin = dp(5);
            r.addView(t, lp);
        }
        TextView every = pill("Tümü", false, () -> {
            if (chosenLetters.size() == letters.size()) chosenLetters.clear();
            else chosenLetters.addAll(letters.keySet());
            light.run();
        });
        r.addView(every);
        light.run();
        hs.addView(r);
        body.addView(text("Değişecek harflere dokun", 12));
        body.addView(hs);
    }

    private boolean noLetters() {
        if (!chosenLetters.isEmpty()) return false;
        toast("Önce harf seç");
        return true;
    }

    private void letterPaintPanel(Layer l) {
        LinearLayout body = open("Harf boya");
        letterRow(l, body);
        swatches("Seçili harflerin rengi", l.fill, true, c -> {
            if (!noLetters()) Spans.put(l, chosenLetters, "c", Spans.array(c));
        });
        choices(body(), new String[]{"Seçili harfleri eski haline getir"}, -1, i -> {
            if (noLetters()) return;
            refit(l, () -> Spans.clear(l, chosenLetters));
            editor.invalidate();
        });
    }

    private void letterTunePanel(Layer l) {
        LinearLayout body = open("Harf ayarı");
        letterRow(l, body);
        String[] names = {"Yazının fontu", "Düz", "Serifli", "El yazısı", "Daktilo"};
        String[] fonts = {"", "sans-serif", "serif", "cursive", "monospace"};
        choices(body, names, -1, i -> {
            if (noLetters()) return;
            refit(l, () -> Spans.put(l, chosenLetters, "f", fonts[i]));
            editor.invalidate();
        });
        org.json.JSONObject first = chosenLetters.isEmpty() ? null : Spans.at(Spans.of(l), chosenLetters.first());
        String[][] rows = {{"s", "Boyut %"}, {"o", "Ek kontur"}, {"y", "Yukarı / aşağı"}, {"r", "Döndürme"}};
        int[][] range = {{50, 180, 100}, {0, 20, 0}, {-50, 50, 0}, {-45, 45, 0}};
        for (int i = 0; i < 4; i++) {
            final String key = rows[i][0];
            slider(rows[i][1], range[i][0], range[i][1], first == null ? range[i][2] : first.optInt(key, range[i][2]), v -> {
                if (!noLetters()) refit(l, () -> Spans.put(l, chosenLetters, key, value(v)));
            });
        }
    }

    private static Object value(int v) { return Integer.valueOf(v); }

    /** Ready looks: letter colour, outline colour and width, inner shadow colour and softness (at 130 px letters). */
    private static final String[] SHINE_NAMES = {"Mavi", "Kırmızı", "Altın", "Zümrüt", "Mor", "Buz"};
    private static final int[][] SHINES = {
            {0xFF072656, 0xFF009BF5, 3, 0xFF1469EC, 21}, {0xFF4A0710, 0xFFFF4D5E, 3, 0xFFE0182D, 20}, {0xFF5A3A00, 0xFFFFD54F, 3, 0xFFFFB300, 18},
            {0xFF05362A, 0xFF3DDC97, 3, 0xFF12B886, 20}, {0xFF22084A, 0xFFB388FF, 3, 0xFF7C3AED, 22}, {0xFF0B3A53, 0xFFE1F5FE, 2, 0xFF81D4FA, 16}};

    /** Letter colour, outline and inner shadow together in one place. */
    private void shinePanel(Layer l) {
        open("Parlak yazı");
        shineRows(l);
    }

    private void shineRows(Layer l) {
        LinearLayout body = body();
        body.removeAllViews();
        savedShines(l, body);
        choices(body, SHINE_NAMES, -1, i -> {
            int[] look = SHINES[i];
            RectF r = new RectF();
            Render.textPath(l).computeBounds(r, true);
            float unit = Math.max(1, l.w - l.padL - l.padR) / Math.max(1, r.width()) * 100 / 130f;   // one preview pixel on this layer
            l.fill = new int[]{look[0]};
            java.util.TreeSet<Integer> every = new java.util.TreeSet<>();
            for (int k = 0; k < 500; k++) every.add(k);
            dropLetterColours(l, every);
            l.stroke = new int[]{look[1]};
            l.strokeStyle = 0;
            l.strokePos = 0;
            l.strokeWidth = Math.max(1, Math.min(60, Math.round(look[2] * unit)));
            l.innerOn = true;
            l.innerColor = look[3];
            l.innerBlur = Math.max(1, Math.min(40, Math.round(look[4] * .9f * unit)));
            l.innerX = 0;
            l.innerY = 0;
            l.innerAlpha = 100;
            editor.invalidate();
            shineRows(l);
        });
        body.addView(text("1 · Yazı rengi", 14));
        letterRow(l, body);
        body.addView(text("Harf seçmezsen tüm yazı boyanır", 11));
        swatches("", l.fill, false, c -> {
            if (chosenLetters.isEmpty()) {
                l.fill = c;
                java.util.TreeSet<Integer> every = new java.util.TreeSet<>();
                for (int k = 0; k < 500; k++) every.add(k);
                dropLetterColours(l, every);
            } else Spans.put(l, chosenLetters, "c", Spans.array(c));
        });
        body.addView(text("2 · Dış hat", 14));
        Switch line = new Switch(this);
        line.setText("Dış hat açık");
        line.setChecked(l.strokeWidth > 0);
        line.setOnCheckedChangeListener((v, on) -> {
            l.strokeWidth = on ? 4 : 0;
            editor.invalidate();
            shineRows(l);
        });
        body.addView(line);
        swatches("", l.stroke, false, c -> {
            l.stroke = c;
            if (l.strokeWidth == 0) l.strokeWidth = 4;
        });
        slider("Kalınlık", 0, 40, l.strokeWidth, v -> l.strokeWidth = v);
        body.addView(text("3 · İç gölge", 14));
        innerControls(l);
    }

    /** The user's own looks: saved from the text as it is now, sizes kept relative so they fit any text. */
    private void savedShines(Layer l, LinearLayout body) {
        android.content.SharedPreferences prefs = getSharedPreferences("shines", MODE_PRIVATE);
        org.json.JSONArray all;
        try { all = new org.json.JSONArray(prefs.getString("list", "[]")); }
        catch (org.json.JSONException e) { all = new org.json.JSONArray(); }
        final org.json.JSONArray looks = all;
        RectF r = new RectF();
        Render.textPath(l).computeBounds(r, true);
        float unit = Math.max(.01f, Math.max(1, l.w - l.padL - l.padR) / Math.max(1, r.width()) * 100 / 130f);
        String[] names = new String[looks.length() + 1];
        for (int i = 0; i < looks.length(); i++) names[i] = "★ Görünümüm " + (i + 1);
        names[looks.length()] = "+ Görünümü kaydet";
        choices(body, names, -1, i -> {
            try {
                if (i == looks.length()) {
                    looks.put(new org.json.JSONObject().put("fill", Spans.array(l.fill)).put("stroke", Spans.array(l.stroke))
                            .put("width", l.strokeWidth / unit).put("inner", l.innerOn).put("color", l.innerColor).put("blur", l.innerBlur / unit)
                            .put("x", l.innerX / unit).put("y", l.innerY / unit).put("alpha", l.innerAlpha));
                    prefs.edit().putString("list", looks.toString()).apply();
                    toast("Görünüm kaydedildi");
                } else {
                    org.json.JSONObject o = looks.getJSONObject(i);
                    l.fill = colours(o.getJSONArray("fill"));
                    java.util.TreeSet<Integer> every = new java.util.TreeSet<>();
                    for (int k = 0; k < 500; k++) every.add(k);
                    dropLetterColours(l, every);
                    l.stroke = colours(o.getJSONArray("stroke"));
                    l.strokeWidth = (int) Math.min(60, Math.round(o.getDouble("width") * unit));
                    l.innerOn = o.getBoolean("inner");
                    l.innerColor = o.getInt("color");
                    l.innerBlur = (int) Math.max(1, Math.min(40, Math.round(o.getDouble("blur") * unit)));
                    l.innerX = (int) Math.round(o.getDouble("x") * unit);
                    l.innerY = (int) Math.round(o.getDouble("y") * unit);
                    l.innerAlpha = o.getInt("alpha");
                    editor.invalidate();
                }
            } catch (org.json.JSONException e) { toast("Görünüm okunamadı"); }
            shineRows(l);
        });
        if (looks.length() > 0) {
            String[] drop = {"Kayıtlı görünüm sil"};
            choices(body, drop, -1, i -> {
                String[] mine = java.util.Arrays.copyOf(names, looks.length());
                new Ask(this).setTitle("Hangisi silinsin?").setItems(mine, (d, k) -> {
                    looks.remove(k);
                    prefs.edit().putString("list", looks.toString()).apply();
                    shineRows(l);
                }).setNegativeButton("İptal", null).show();
            });
        }
    }

    private static int[] colours(org.json.JSONArray from) throws org.json.JSONException {
        int[] out = new int[from.length()];
        for (int i = 0; i < out.length; i++) out[i] = from.getInt(i);
        return out;
    }

    /** Takes back the letters' own colours, keeping their size, font and turn. */
    private void dropLetterColours(Layer l, java.util.Set<Integer> letters) {
        org.json.JSONObject all = Spans.of(l);
        for (int i : letters) {
            org.json.JSONObject one = Spans.at(all, i);
            if (one == null) continue;
            one.remove("c");
            if (one.length() == 0) all.remove(String.valueOf(i));
        }
        l.spans = all.length() == 0 ? "" : all.toString();
    }

    private void transformPanel(Layer l) {
        LinearLayout body = open("Dönüştür");
        java.util.Locale tr = new java.util.Locale("tr", "TR");
        String original = l.text;
        body.addView(text("Harf durumu", 13));
        choices(body, new String[]{"BÜYÜK", "küçük", "Başlık Biçimi", "Cümle biçimi", "tERS"}, -1, i -> {
            StringBuilder out = new StringBuilder();
            String low = original.toLowerCase(tr);
            if (i == 0) out.append(original.toUpperCase(tr));
            else if (i == 1) out.append(low);
            else if (i == 4) {
                for (char c : original.toCharArray()) {
                    String one = String.valueOf(c);
                    out.append(Character.isUpperCase(c) ? one.toLowerCase(tr) : one.toUpperCase(tr));
                }
            } else {
                boolean first = true;
                for (char c : low.toCharArray()) {
                    out.append(first && Character.isLetter(c) ? String.valueOf(c).toUpperCase(tr) : String.valueOf(c));
                    if (Character.isLetter(c)) first = false;
                    else if (i == 2 ? Character.isWhitespace(c) : c == '.' || c == '!' || c == '?' || c == '\n') first = true;
                }
            }
            refit(l, () -> l.text = out.toString());
            editor.invalidate();
        });
        float w = l.w, h = l.h;
        slider("Yatay ölçek %", 30, 300, 100, v -> l.w = w * v / 100f);
        slider("Dikey ölçek %", 30, 300, 100, v -> l.h = h * v / 100f);
        flag(body, "Yatay çevir", l.rotY == 180, c -> l.rotY = c ? 180 : 0);
        flag(body, "Dikey çevir", l.rotX == 180, c -> l.rotX = c ? 180 : 0);
    }

    /** "Stil": bold, italic, underline and a button that clears all three. */
    private void biuPanel(Layer l) {
        LinearLayout body = open("Stil");
        LinearLayout four = row();
        four.setGravity(Gravity.CENTER);
        String[] marks = {"B", "I", "U", "✕"};
        TextView[] all = new TextView[4];
        Runnable show = () -> {
            boolean[] on = {l.bold, l.slant != 0, l.underline, false};
            for (int i = 0; i < 4; i++) all[i].setBackground(round(on[i] ? Ui.LIGHT : Ui.CHIP, 23));
        };
        for (int i = 0; i < 4; i++) {
            final int k = i;
            all[i] = text(marks[i], 18);
            all[i].setGravity(Gravity.CENTER);
            all[i].setOnClickListener(v -> {
                refit(l, () -> {
                    if (k == 0) l.bold = !l.bold;
                    else if (k == 1) l.slant = l.slant == 0 ? 22 : 0;
                    else if (k == 2) l.underline = !l.underline;
                    else { l.bold = false; l.slant = 0; l.underline = false; }
                });
                show.run();
                editor.invalidate();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(46), dp(46));
            p.setMargins(dp(8), dp(6), dp(8), dp(6));
            four.addView(all[i], p);
        }
        show.run();
        body.addView(four, -1, -2);
    }

    /** "Dikey metin" lays the line on its side; "Dik harfler" stacks upright letters. */
    private void verticalPanel(Layer l) {
        LinearLayout body = open("Dikey");
        flag(body, "Dikey metin", l.angle == 90 && !l.vertical, c -> {
            if (c) refit(l, () -> l.vertical = false);
            l.angle = c ? 90 : 0;
        });
        flag(body, "Dik harfler (üst üste)", l.vertical, c -> {
            l.angle = 0;
            refit(l, () -> l.vertical = c);
        });
    }

    /** "Konum": the layer moves by the chosen step, or to an edge. */
    private void stepPanel(Layer l) {
        LinearLayout body = open("Konum");
        int[] step = {12};
        slider("Taşıma miktarı (px)", 1, 100, step[0], v -> step[0] = v);
        String[] arrows = {"◀", "▲", "▼", "▶"};
        LinearLayout four = row();
        four.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = text(arrows[i], 17);
            t.setGravity(Gravity.CENTER);
            t.setBackground(round(Ui.CHIP, 23));
            t.setOnClickListener(v -> {
                if (k == 0) l.cx -= step[0];
                else if (k == 1) l.cy -= step[0];
                else if (k == 2) l.cy += step[0];
                else l.cx += step[0];
                editor.invalidate();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(46), dp(46));
            p.setMargins(dp(8), dp(6), dp(8), dp(6));
            four.addView(t, p);
        }
        body.addView(four, -1, -2);
    }

    private void reflectPanel(Layer l) {
        LinearLayout body = open("Yansıma");
        flag(body, "Etkin", l.reflection, c -> l.reflection = c);
        slider("Dikey kayma", -40, 120, l.mirrorGap, v -> l.mirrorGap = v);
        slider("Opaklık %", 0, 100, l.mirrorAlpha, v -> l.mirrorAlpha = v);
        slider("Uzunluk %", 10, 100, l.mirrorLength, v -> l.mirrorLength = v);
    }

    /** A workshop's picture takes the layer's place in the stack. */
    void swapLayer(Layer old, Layer now) {
        int at = page.layers.indexOf(old);
        if (at < 0) return;
        page.snapshot();
        page.layers.set(at, now);
        editor.selected = now;
        closePanel();
        redraw();
        toast("Katman resme dönüştü; yazıya dönmek için geri al.");
    }

    /** Preset buttons that bend the letters with one of Warp's shapes, and the amount. */
    private void warpPanel(Layer l, String title, String[] labels, String[] warps) {
        LinearLayout body = open(title);
        int now = -1;
        for (int i = 0; i < warps.length; i++) if (java.util.Arrays.asList(Warp.NAMES).indexOf(warps[i]) == l.warp) now = i;
        choices(body, labels, now, i -> {
            refit(l, () -> { l.warp = java.util.Arrays.asList(Warp.NAMES).indexOf(warps[i]); if (l.bend == 0) l.bend = 50; });
            editor.invalidate();
        });
        refitSlider(l, "Bükme", -100, 100, l.bend, v -> l.bend = v);
    }

    private void curvePanel(Layer l) {
        String[] looks = {"Düz", "Daire", "Dalga", "S eğrisi", "Zikzak", "Tepe", "Yay", "Yukarı yay", "Aşağı yay"};
        warpPanel(l, "Eğri", looks, new String[]{"Düz", "Yuvarlak", "Dalga", "S eğrisi", "Zikzak", "Tepe", "Kemer", "Üst yay", "Alt yay"});
        refitSlider(l, "Yatay bozulma", -100, 100, l.keyX, v -> l.keyX = v);
        refitSlider(l, "Dikey bozulma", -100, 100, l.keyY, v -> l.keyY = v);
    }

    private void pathPanel(Layer l) {
        String[] looks = {"Yok", "Daire", "Yay", "Dalga", "Sarmal", "Elips"};
        warpPanel(l, "Yol üzerinde", looks, new String[]{"Düz", "Yuvarlak", "Kemer", "Dalga", "Sarmal", "Elips"});
    }

    private void envelopePanel(Layer l) {
        String[] looks = {"Daire", "Kalp", "Papyon", "Büyüt", "Küçült", "Kemer", "Köprü", "Şişkinlik", "Bayrak", "Gülümseme"};
        warpPanel(l, "Zarf", looks, new String[]{"Daire içine", "Kalp", "Papyon", "Büyüt", "Küçült", "Kemer", "Köprü", "Şişkin", "Bayrak", "Gülümseme"});
        choices(body(), new String[]{"Ağ ile elle düzenle"}, -1, i -> BendScreen.open(this, l, 4, 2, "Zarf"));
    }

    private void perspectivePanel(Layer l) {
        LinearLayout body = open("Perspektif");
        String[] looks = {"Geriye yasla", "Öne eğ", "Sola dön", "Sağa dön", "Zemin", "Tavan", "Sıfırla"};
        int[][] set = {{0, 0, 30, 0}, {0, 0, -30, 0}, {0, 0, 0, -35}, {0, 0, 0, 35}, {0, 0, 55, 0}, {0, 0, -55, 0}, {0, 0, 0, 0}};
        choices(body, looks, -1, i -> {
            refit(l, () -> { l.keyX = set[i][0]; l.keyY = set[i][1]; });
            l.rotX = set[i][2];
            l.rotY = set[i][3];
            editor.invalidate();
        });
        refitSlider(l, "Dikey eğim", -80, 80, l.keyY, v -> l.keyY = v);
        refitSlider(l, "Yatay eğim", -80, 80, l.keyX, v -> l.keyX = v);
    }

    /** Ready surfaces poured into the letters; the layer turns into a picture on the first pick. */
    private void texturePanel(Layer l) {
        LinearLayout body = open("Doku");
        int[] strength = {100}, pick = {-1};
        Bitmap[] shape = {null};
        Runnable apply = () -> {
            if (pick[0] < 0) return;
            if (shape[0] == null) {
                if (l.image == null) rasterize(l);
                shape[0] = l.image;
            }
            Bitmap out = shape[0].copy(Bitmap.Config.ARGB_8888, true);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(Math.round(strength[0] * 2.55f));
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
            new Canvas(out).drawBitmap(Textures.make(pick[0]), null, new Rect(0, 0, out.getWidth(), out.getHeight()), p);
            l.image = out;
            editor.invalidate();
        };
        body.addView(text("Hazır dokular", 13));
        choices(body, Textures.NAMES, -1, i -> { pick[0] = i; apply.run(); });
        slider("Doku opaklığı %", 0, 100, strength[0], v -> { strength[0] = v; apply.run(); });
        body.addView(text("Dokularım", 13));
        String[] kept = Home.textures(this).list();
        ArrayList<String> own = new ArrayList<>();
        own.add("Görsel seç");
        if (kept != null) { java.util.Arrays.sort(kept); own.addAll(java.util.Arrays.asList(kept)); }
        choices(body, own.toArray(new String[0]), -1, i -> {
            if (i == 0) { pickTexture(l); return; }
            Bitmap t = BitmapFactory.decodeFile(new java.io.File(Home.textures(this), own.get(i)).getPath());
            if (t == null) { toast("Doku okunamadı"); return; }
            if (l.image == null) rasterize(l);
            Bitmap out = l.image.copy(Bitmap.Config.ARGB_8888, true);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(Math.round(strength[0] * 2.55f));
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
            new Canvas(out).drawBitmap(t, null, new Rect(0, 0, out.getWidth(), out.getHeight()), p);
            l.image = out;
            editor.invalidate();
        });
    }

    private void backPanel(Layer l) {
        LinearLayout body = open("Arka plan");
        swatches("", new int[]{l.back == 0 ? 0xFFFFFFFF : l.back}, false, c -> l.back = c[0]);
        choices(body, new String[]{"Arka planı kaldır"}, -1, i -> { l.back = 0; editor.invalidate(); });
        slider("Köşe yuvarlaklığı", 0, 50, l.backRound, v -> l.backRound = v);
    }

    /** Filled letters become outlined ones and the other way round. */
    private void swapFill(Layer l) {
        page.snapshot();
        if ((l.fill[0] >>> 24) == 0) {
            l.fill = l.stroke.clone();
            l.strokeWidth = 0;
        } else {
            l.stroke = l.fill.clone();
            l.fill = new int[]{0};
            if (l.strokeWidth == 0) l.strokeWidth = 6;
        }
        redraw();
    }

    /** Room inside the box on each side; the letters keep their size. */
    private void paddingPanel(Layer l) {
        open("İç boşluk");
        String[] names = {"Sol iç boşluk", "Üst iç boşluk", "Sağ iç boşluk", "Alt iç boşluk"};
        int[] now = {l.padL, l.padT, l.padR, l.padB};
        for (int i = 0; i < 4; i++) {
            final int side = i;
            slider(names[i], 0, 300, now[i], v -> {
                float ox = (l.padL - l.padR) / 2f, oy = (l.padT - l.padB) / 2f;
                refit(l, () -> {
                    if (side == 0) l.padL = v;
                    else if (side == 1) l.padT = v;
                    else if (side == 2) l.padR = v;
                    else l.padB = v;
                });
                l.cx -= (l.padL - l.padR) / 2f - ox;          // the letters stay where they are
                l.cy -= (l.padT - l.padB) / 2f - oy;
            });
        }
    }

    private void maskPanel(Layer l) {
        LinearLayout body = open("Maske");
        String[] shapes = {"", "square", "circle", "heart", "star", "diamond", "hexagon", "triangle", "wave", "shield", "lib000", "lib080"};
        String[] names = {"Yok", "Kare", "Daire", "Kalp", "Yıldız", "Eşkenar", "Altıgen", "Üçgen", "Dalga", "Kalkan", "Şekil 1", "Şekil 2"};
        shapes[10] = ShapeLibrary.ALL[7][0][0];
        shapes[11] = ShapeLibrary.ALL[7][9][0];
        names[10] = "Leke";
        names[11] = "Damla leke";
        int now = java.util.Arrays.asList(shapes).indexOf(l.mask);
        choices(body, names, now, i -> { l.mask = shapes[i]; editor.invalidate(); });
        TextView more = text("Tüm şekillerden seç  ›", 14);
        more.setPadding(dp(8), dp(10), dp(8), dp(10));
        more.setOnClickListener(v -> ShapeSheet.show(this, kind -> { l.mask = kind; editor.invalidate(); }));
        body.addView(more);
        choices(body, new String[]{"İçini göster", "Dışını göster"}, l.maskOut ? 1 : 0, i -> { l.maskOut = i == 1; editor.invalidate(); });
        slider("Maske boyutu %", 10, 200, l.maskSize, v -> l.maskSize = v);
    }

    private void foldPanel(Layer l) {
        open("Katlama efekti");
        if (l.fold == 0) {                                     // start with a folded sheet, not with nothing
            l.fold = 3; l.foldNotch = 45; l.foldShade = 75; l.foldHeight = 45; l.foldShift = 0;
            editor.invalidate();
        }
        slider("Katlar", 0, 8, l.fold, v -> l.fold = v);
        slider("Çentikler %", 0, 100, l.foldNotch, v -> l.foldNotch = v);
        slider("Gölge %", 0, 100, l.foldShade, v -> l.foldShade = v);
        slider("Gölge yüksekliği %", 5, 100, l.foldHeight, v -> l.foldHeight = v);
        slider("Katları taşı %", -100, 100, l.foldShift, v -> l.foldShift = v);
        slider("Açı", -90, 90, l.foldAngle, v -> l.foldAngle = v);
    }

    /** New control points: the box is laid out again so the letter size stays. */
    void bend(Layer l, String mesh) {
        page.snapshot();
        refit(l, () -> l.mesh = mesh);
        redraw();
    }

    void rubbed(Layer l, String strokes) {
        page.snapshot();
        l.erased = strokes;
        redraw();
    }

    // ---------- choosing several layers ----------

    private void startMulti(Layer first) {
        editor.multi = new ArrayList<>();
        editor.multi.add(first);
        editor.selected = null;
        panel.removeAllViews();
        refresh();
        toast("Eklemek için tuvaldeki diğer katmanlara dokun");
    }

    private void endMulti() {
        editor.multi = null;
        refresh();
    }

    /** Runs a change on every chosen layer as one undo step. */
    private void each(Consumer<Layer> change) {
        page.snapshot();
        for (Layer l : editor.multi) if (!l.locked) change.accept(l);
        redraw();
        refresh();
    }

    /** side: 0 left, 1 middle, 2 right, 3 top, 4 middle, 5 bottom; one layer is placed on the canvas. */
    private void alignMany(int side) {
        float x0 = 0, y0 = 0, x1 = page.w, y1 = page.h;
        if (editor.multi.size() > 1) {
            x0 = y0 = Float.MAX_VALUE;
            x1 = y1 = -Float.MAX_VALUE;
            for (Layer l : editor.multi) {
                x0 = Math.min(x0, l.cx - l.w / 2); x1 = Math.max(x1, l.cx + l.w / 2);
                y0 = Math.min(y0, l.cy - l.h / 2); y1 = Math.max(y1, l.cy + l.h / 2);
            }
        }
        float a0 = x0, b0 = y0, a1 = x1, b1 = y1;
        each(l -> {
            if (side == 0) l.cx = a0 + l.w / 2;
            else if (side == 1) l.cx = (a0 + a1) / 2;
            else if (side == 2) l.cx = a1 - l.w / 2;
            else if (side == 3) l.cy = b0 + l.h / 2;
            else if (side == 4) l.cy = (b0 + b1) / 2;
            else l.cy = b1 - l.h / 2;
        });
    }

    private void multiTools() {
        int count = editor.multi.size();
        tool("close", count + " seçili · Bitti", this::endMulti);
        if (count == 0) return;
        String[] names = {"Sola", "Ortaya", "Sağa", "Üste", "Dikey orta", "Alta"};
        String[] icons = {"go_left", "align", "go_right", "go_up", "align", "go_down"};
        for (int i = 0; i < 6; i++) {
            final int side = i;
            tool(icons[i], names[i], () -> alignMany(side));
        }
        tool("add", "Büyüt", () -> each(l -> { l.w *= 1.05f; l.h *= 1.05f; }));
        tool("minus", "Küçült", () -> each(l -> { l.w /= 1.05f; l.h /= 1.05f; }));
        tool("merge", "Grupla", () -> {
            int free = 1;
            for (Layer l : page.layers) free = Math.max(free, l.group + 1);
            final int group = free;
            each(l -> l.group = group);
            toast("Gruplandı");
        });
        tool("layers", "Grubu çöz", () -> each(l -> l.group = 0));
        tool("canvases", "Çoğalt", () -> {
            page.snapshot();
            ArrayList<Layer> made = new ArrayList<>();
            for (Layer l : editor.multi) { Layer n = l.copy(); n.cx += 40; n.cy += 40; n.group = 0; page.layers.add(n); made.add(n); }
            editor.multi.clear();
            editor.multi.addAll(made);
            redraw();
            refresh();
        });
        tool("trash", "Sil", () -> {
            page.snapshot();
            page.layers.removeAll(editor.multi);
            editor.multi.clear();
            redraw();
            refresh();
        });
    }

    private void fontPanel(Layer l) {
        TextUi.fontScreen(this, l, (font, size) -> {
            page.snapshot();
            float before = textSize(l);
            refit(l, () -> { l.font = font; l.glyphs = ""; l.fontName = ""; });
            float by = size / Math.max(1, before);
            if (Math.abs(by - 1) > .02f) {
                l.w = (l.w - l.padL - l.padR) * by + l.padL + l.padR;
                l.h = (l.h - l.padT - l.padB) * by + l.padT + l.padB;
            }
            refresh();
            redraw();
        });
    }

    /** Side of the lines, how wide they may be and how far apart. */
    private void linePanel(Layer l) {
        LinearLayout body = open("Hizalama");
        body.addView(text("Tuvalde yerleştir", 13));
        choices(body, new String[]{"Sola yasla", "Yatay ortala", "Sağa yasla", "Üste", "Dikey ortala", "Alta"}, -1, i -> {
            float edge = Math.min(page.w, page.h) * .04f, ox = l.cx, oy = l.cy;
            if (i == 0) l.cx = edge + l.w / 2;
            else if (i == 1) l.cx = page.w / 2f;
            else if (i == 2) l.cx = page.w - edge - l.w / 2;
            else if (i == 3) l.cy = edge + l.h / 2;
            else if (i == 4) l.cy = page.h / 2f;
            else l.cy = page.h - edge - l.h / 2;
            if (l.group != 0)
                for (Layer o : page.layers) if (o != l && o.group == l.group && !o.locked) { o.cx += l.cx - ox; o.cy += l.cy - oy; }
            editor.invalidate();
        });
        body.addView(text("Satırların hizası", 13));
        choices(body, new String[]{"Orta", "Sol", "Sağ"}, l.align, i -> { refit(l, () -> l.align = i); editor.invalidate(); });
        slider("Satır genişliği", 300, 2400, l.wrap == 0 ? 2400 : l.wrap, v -> refit(l, () -> l.wrap = v));
        slider("Satır aralığı", 70, 220, l.leading, v -> refit(l, () -> l.leading = v));
        slider("Harf aralığı", -10, 60, l.track, v -> refit(l, () -> l.track = v));
    }

    private String group = "";            // the open tool folder for the selected layer
    private Layer groupedFor;

    private void folder(String icon, String name) {
        tool(icon, name + " ›", () -> { group = name; refresh(); toolScroll.scrollTo(0, 0); });
    }

    private void back() {
        tool("left", "Geri", () -> { group = ""; refresh(); toolScroll.scrollTo(0, 0); });
    }

    private void flip(Layer l, int x, int y) {
        Matrix m = new Matrix();
        m.setScale(x, y);
        replaceKeepingSize(l, Bitmap.createBitmap(l.image, 0, 0, l.image.getWidth(), l.image.getHeight(), m, false));
    }

    private void tool(String icon, String label, Runnable action) {
        if (gathered != null) {
            gathered.add(new TextUi.Tool(icon, label, action));
            return;
        }
        LinearLayout v = column();
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView i = icon(icon);
        i.setPadding(dp(13), dp(13), dp(13), dp(13));
        i.setBackground(round(Theme.tint(0xFFE6E9DF), 18));
        v.addView(i, dp(50), dp(50));
        TextView t = text(label, 11);
        t.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        t.setLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.addView(t);
        v.setOnClickListener(x -> { if (!label.equals("Geri") && !label.endsWith("›") && !label.equals("Araç Ara")) Finder.used(this, label); action.run(); });
        v.setOnLongClickListener(x -> {
            if (label.equals("Geri") || label.endsWith("›")) return false;
            toast(Finder.toggle(this, label) ? "Favorilere eklendi" : "Favorilerden çıkarıldı");
            return true;
        });
        tools.addView(v, dp(68), -2);
    }

    void redraw() {
        coverBackdrop(page);
        editor.invalidate();
        undo.setAlpha(page.canUndo() ? 1 : .3f);
        redo.setAlpha(page.canRedo() ? 1 : .3f);
        if (side.getVisibility() == View.VISIBLE) fillSide();
    }

    @Override
    public void onBackPressed() {
        if (AiLive.back()) return;
        if (textMode && panel.getChildCount() == 0) {       // back leaves the lettering screen first
            textMode = false;
            refresh();
        } else super.onBackPressed();
    }

    void drop() {
        editor.selected = null;
        panel.removeAllViews();
        refresh();
    }

    void insert(Layer l) {
        page.snapshot();
        if (l.cx == 540 && l.cy == 540) { l.cx = page.w / 2f; l.cy = page.h / 2f; }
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
    LinearLayout open(String title) {
        shapeMode(false);
        editor.guide = 0;
        editor.shadowOf = null;
        editor.echoOf = null;
        stickers = false;
        panel.removeAllViews();
        if (!shapeAgain) page.snapshot();        // a swapped shape stays one step to cancel
        shapeAgain = false;
        LinearLayout head = row();
        TextView t = text(title, 16);
        t.setTextColor(GREEN);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.round(this, "close", 42, Ui.CHIP, v -> { page.undo(); closePanel(); }));
        ImageView ok = Ui.round(this, "check", 42, Ui.ACCENT, v -> closePanel());
        head.addView(ok);
        ((LinearLayout.LayoutParams) ok.getLayoutParams()).leftMargin = dp(12);
        head.setPadding(dp(6), 0, dp(2), dp(6));
        panel.addView(head);
        panel.addView(Dress.rule(this, 12));
        toolScroll.setVisibility(View.GONE);
        tabs.setVisibility(View.GONE);
        dock.setVisibility(View.GONE);
        quick.setVisibility(View.GONE);
        // as tall as its content, and scrolls only past the limit
        ScrollView sv = new ScrollView(this) {
            @Override protected void onMeasure(int w, int h) {
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(dp(250), MeasureSpec.AT_MOST));
            }
        };
        LinearLayout body = column();
        sv.addView(body);
        body.setPadding(dp(6), 0, dp(6), dp(6));
        panel.addView(sv, -1, -2);
        redraw();
        return body;
    }

    void closeStage() { closePanel(); }

    /** The space under the canvas, emptied for DesignLab AI. */
    LinearLayout stagePanel() {
        shapeMode(false);
        editor.echoOf = null;
        editor.shadowOf = null;
        stickers = false;
        panel.removeAllViews();
        toolScroll.setVisibility(View.GONE);
        tabs.setVisibility(View.GONE);
        dock.setVisibility(View.GONE);
        quick.setVisibility(View.GONE);
        return panel;
    }

    private void closePanel() {
        shapeMode(false);
        stickers = false;
        panel.removeAllViews();
        refresh();
    }

    /** The scrolling part of the open panel, wherever it sits under the heading. */
    private LinearLayout body() {
        for (int i = panel.getChildCount() - 1; i >= 0; i--)
            if (panel.getChildAt(i) instanceof ScrollView) return (LinearLayout) ((ScrollView) panel.getChildAt(i)).getChildAt(0);
        throw new IllegalStateException("no panel is open");
    }

    private void slider(String label, int min, int max, int value, IntConsumer set) {
        body().addView(Ui.slider(this, label, min, max, value, v -> { set.accept(v); editor.invalidate(); }));
    }

    private void swatches(String label, int[] current, boolean gradients, Consumer<int[]> set) {
        if (!label.isEmpty()) body().addView(text(label, 14));
        body().addView(Ui.colors(this, current, gradients, c -> { set.accept(c); editor.invalidate(); }));
    }

    /** A full turn on either axis, past the back of the letters and round again, with a reset beside ✕ and ✓. */
    private void turnPanel(Layer l) {
        open("3D döndürme");
        Runnable sliders = () -> {
            body().removeAllViews();
            slider("X ekseni", -180, 180, l.rotX, v -> l.rotX = v);
            slider("Y ekseni", -180, 180, l.rotY, v -> l.rotY = v);
        };
        sliders.run();
        ImageView reset = Ui.round(this, "rotate", 42, Ui.CHIP, v -> {
            l.rotX = 0;
            l.rotY = 0;
            sliders.run();
            editor.invalidate();
        });
        LinearLayout head = (LinearLayout) panel.getChildAt(0);
        head.addView(reset, 1);
        ((LinearLayout.LayoutParams) reset.getLayoutParams()).rightMargin = dp(12);
    }

    /** Fill colour at once; outline-only shapes get their line coloured. */
    private void colourPanel(Layer l) {
        LinearLayout body = open("Renk");
        boolean hollow = (l.fill[0] >>> 24) == 0 && l.fill.length == 1 && l.strokeWidth > 0;
        TextUi.colours(this, body, hollow ? l.stroke : l.fill, c -> {
            if (hollow) l.stroke = c;
            else l.fill = c;
            editor.invalidate();
        }, () -> texturePanel(l));
        slider("Opaklık", 0, 100, l.opacity, v -> l.opacity = v);
    }

    /** While a shape is being set up only zoom and grid stay above the canvas. */
    private void shapeMode(boolean on) {
        if (headSecond == null || editor.editing == on) return;
        editor.editing = on;
        headTop.setVisibility(on ? View.GONE : View.VISIBLE);
        for (int i = 0; i < headSecond.getChildCount(); i++) {
            View v = headSecond.getChildAt(i);
            boolean stays = v == zoomButton || v == gridButton || i == headSecond.indexOfChild(gridButton) - 1;
            v.setVisibility(!on || stays ? View.VISIBLE : View.GONE);
        }
        ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) headSecond.getLayoutParams();
        p.setMargins(dp(on ? 110 : 20), dp(6), dp(on ? 110 : 20), 0);
        headSecond.setLayoutParams(p);
        editor.invalidate();
    }

    /** "Şekiller": the shape, its corners, its filling and its outline. */
    private void shapeEditor(Layer l) {
        if (!shapeAgain) shapeNew = freshShape;
        boolean fresh = shapeNew;
        freshShape = false;
        shapeLayer = l;
        LinearLayout body = open("Şekiller");
        panel.removeViews(0, 2);                                 // this screen has its own heading
        LinearLayout head = row();
        ImageView mark = icon("shapes");
        head.addView(mark, dp(22), dp(22));
        TextView t = text("Şekiller", 15);
        t.setTextColor(GREEN);
        t.setPadding(dp(8), 0, 0, 0);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.round(this, "close", 40, Ui.CHIP, v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Onay").setMessage("Mevcut işlemi iptal etmek istediğinize emin misiniz?")
                .setNegativeButton("Hayır", null)
                .setPositiveButton("Evet", (d, i) -> {
                    page.undo();
                    if (fresh) page.undo();                      // a shape that was only just added goes too
                    editor.selected = null;
                    closePanel();
                    redraw();
                }).show()));
        ImageView ok = Ui.round(this, "check", 40, Ui.ACCENT, v -> closePanel());
        head.addView(ok);
        ((LinearLayout.LayoutParams) ok.getLayoutParams()).leftMargin = dp(12);
        head.setPadding(dp(8), 0, dp(4), dp(6));
        panel.addView(head, 0);
        shapeMode(true);

        body.addView(shapePicker(l));
        slider("Yarıçap", 0, 100, l.radius, v -> l.radius = v);
        if (LineShapes.is(l.shape)) {
            slider("Çizgi kalınlığı", 1, 80, l.thick, v -> l.thick = v);
            if (LineShapes.counted(l.shape)) slider("Göz / çizgi sayısı", 1, 16, l.cells, v -> l.cells = v);
        }

        section(body, "bucket", "Dolgu");
        slider("Opaklık", 0, 100, l.fillAlpha, v -> l.fillAlpha = v);
        body.addView(text("Dolgu rengi", 13));
        body.addView(Ui.colors(this, l.fill, true, c -> { l.fill = c; editor.invalidate(); }));

        section(body, "stroke", "Kontur");
        LinearLayout more = column();                            // the dash and corner choices come and go
        slider("Kontur kalınlığı", 0, 60, l.strokeWidth, v -> l.strokeWidth = v);
        body.addView(Ui.segmented(this, new String[]{"Dışarıda", "İçeride", "Orta"}, null, l.strokePos,
                i -> { l.strokePos = i; editor.invalidate(); }));
        Runnable corners = () -> {
            more.removeAllViews();
            if (l.strokeStyle == 4 || l.strokeStyle == 5)
                choices(more, new String[]{"Köşelerde", "Köşelerde değil", "Köşeleri yok say"}, l.strokeCorners,
                        i -> { l.strokeCorners = i; editor.invalidate(); });
        };
        strokeStyles(body, l, corners);
        body.addView(more);
        corners.run();
        Switch round = new Switch(this);
        round.setText("Yuvarlak köşeler\nKapalı: önceki gibi keskin köşeler");
        round.setTextColor(INK);
        round.setTextSize(13);
        round.setChecked(!l.strokeSharp);
        round.setPadding(0, dp(8), 0, dp(8));
        round.setOnCheckedChangeListener((v, c) -> { l.strokeSharp = !c; editor.invalidate(); });
        body.addView(round);
        slider("Opaklık", 0, 100, l.strokeAlpha, v -> l.strokeAlpha = v);
        body.addView(text("Kontur rengi", 13));
        body.addView(Ui.colors(this, l.stroke, true, c -> { l.stroke = c; editor.invalidate(); }));
        body.addView(Ui.segmented(this, new String[]{"", "", ""}, new String[]{"contrast", "minus", "mesh"}, l.strokeBlurKind,
                i -> { l.strokeBlurKind = i; editor.invalidate(); }));
        slider("Bulanıklık yarıçapı", 0, 60, l.strokeBlur, v -> l.strokeBlur = v);
        editor.invalidate();
    }

    private void section(LinearLayout into, String mark, String name) {
        LinearLayout line = row();
        line.setPadding(0, dp(10), 0, dp(4));
        line.addView(icon(mark), dp(20), dp(20));
        TextView t = text(name, 14);
        t.setTextColor(GREEN);
        t.setPadding(dp(8), 0, 0, 0);
        line.addView(t);
        into.addView(line);
    }

    void shapePanel() {
        Layer l = editor.selected;
        if (l == null) return;
        if (l.image == null && !l.shape.equals("text") && !l.shape.equals("letter") && !l.shape.equals("icon")) {
            shapeEditor(l);
            return;
        }
        LinearLayout body = open("Shapes");
        if (l.image == null && !l.shape.equals("text") && !l.shape.equals("letter") && !l.shape.equals("icon")) body.addView(shapePicker(l));
        if (l.shape.equals("square") || l.shape.equals("ln_frame") || l.shape.equals("ln_double"))
            slider("Radius", 0, 100, l.radius, v -> l.radius = v);
        if (LineShapes.is(l.shape)) {
            slider("Çizgi kalınlığı", 1, 80, l.thick, v -> l.thick = v);
            if (LineShapes.counted(l.shape)) slider("Göz / çizgi sayısı", 1, 16, l.cells, v -> l.cells = v);
            slider("Genişlik", 40, page.w * 2, (int) l.w, v -> l.w = v);
            slider("Yükseklik", 40, page.h * 2, (int) l.h, v -> l.h = v);
        }
        slider("Opacity", 0, 100, l.opacity, v -> l.opacity = v);
        swatches("Fill Color", l.fill, true, c -> l.fill = c);
        slider("Stroke Width", 0, 60, l.strokeWidth, v -> l.strokeWidth = v);
        swatches("Stroke Color", l.stroke, true, c -> l.stroke = c);
        if (l.image == null) {
            slider("2. kontur (dışta)", 0, 40, l.stroke2Width, v -> l.stroke2Width = v);
            swatches("2. kontur rengi", l.stroke2, true, c -> l.stroke2 = c);
            slider("3. kontur (en dışta)", 0, 40, l.stroke3Width, v -> l.stroke3Width = v);
            swatches("3. kontur rengi", l.stroke3, true, c -> l.stroke3 = c);
        }
    }

    private void strokePanel(Layer l) {
        LinearLayout body = open("Stroke");
        if (l.strokeWidth == 0) l.strokeWidth = 14;
        body.addView(Ui.segmented(this, Stroke.PLACES, null, l.strokePos, i -> { l.strokePos = i; editor.invalidate(); }));
        strokeStyles(body, l);
        Switch round = new Switch(this);
        round.setText("Yuvarlak köşeler");
        round.setChecked(!l.strokeSharp);
        round.setOnCheckedChangeListener((v, c) -> { l.strokeSharp = !c; editor.invalidate(); });
        body.addView(round);
        body.addView(text("Nokta şekli (Noktalar ve Noktalı için)", 11));
        choices(body, Stroke.MARKS, l.strokeShape, i -> { l.strokeShape = i; editor.invalidate(); });
        slider("Stroke Width", 0, 60, l.strokeWidth, v -> l.strokeWidth = v);
        slider("Kontur opaklığı", 0, 100, l.strokeAlpha, v -> l.strokeAlpha = v);
        swatches("Stroke Color", l.stroke, true, c -> l.stroke = c);
        editor.invalidate();
    }

    /** Every outline style with a picture of itself. */
    private static final int[] STYLE_ORDER = {0, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 1, 2, 3, 4, 5, 6};

    private void strokeStyles(LinearLayout into, Layer l) { strokeStyles(into, l, () -> {}); }

    private void strokeStyles(LinearLayout into, Layer l, Runnable changed) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = row();
        LinearLayout[] all = new LinearLayout[Stroke.STYLES.length];
        for (int at = 0; at < STYLE_ORDER.length; at++) {
            final int i = STYLE_ORDER[at], k = i;
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(4), dp(6), dp(4), dp(6));
            ImageView picture = new ImageView(this);
            picture.setImageBitmap(Stroke.sample(i, dp(54)));
            tile.addView(picture, new LinearLayout.LayoutParams(dp(54), dp(36)));
            TextView name = text(i == 2 ? "Şeritler" : i == 4 ? "Kesik çizgili" : Stroke.STYLES[i], 10);
            name.setGravity(android.view.Gravity.CENTER);
            name.setSingleLine(true);
            tile.addView(name, new LinearLayout.LayoutParams(-1, -2));
            tile.setBackground(i == l.strokeStyle ? round(LIGHT, 14) : outline(BAR, 14));
            name.setTextColor(INK);
            tile.setOnClickListener(v -> {
                for (int j = 0; j < all.length; j++) {
                    all[j].setBackground(j == k ? round(LIGHT, 14) : outline(BAR, 14));
                }
                l.strokeStyle = k;
                changed.run();
                editor.invalidate();
            });
            all[i] = tile;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(68), -2);
            p.setMargins(0, dp(3), dp(6), dp(3));
            r.addView(tile, p);
        }
        hs.addView(r);
        into.addView(hs);
    }

    /** A row of chips with one of them lit. */
    private void choices(LinearLayout into, String[] names, int selected, IntConsumer pick) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = row();
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            all[i] = pill(names[i], false, () -> {
                for (int j = 0; j < all.length; j++) all[j].setBackground(j == k ? round(LIGHT, 14) : outline(BAR, 14));
                pick.accept(k);
            });
            all[i].setPadding(dp(14), dp(8), dp(14), dp(8));
            all[i].setBackground(i == selected ? round(LIGHT, 14) : outline(BAR, 14));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(0, dp(3), dp(6), dp(3));
            r.addView(all[i], p);
        }
        hs.addView(r);
        into.addView(hs);
    }

    /** A picture that fills the canvas, behind every other layer. */
    void addBackdrop(Bitmap b) {
        page.snapshot();
        Layer l = new Layer();
        l.image = b;
        l.w = page.w;
        l.h = page.h;
        l.cx = page.w / 2f;
        l.cy = page.h / 2f;
        page.layers.add(floor(page), l);
        drop();
    }

    private void shadowPanel() {
        Layer l = editor.selected;
        LinearLayout body = open("Gölge");
        Switch drag = new Switch(this);
        drag.setText("Tuvalde parmağınla sürükle");
        drag.setOnCheckedChangeListener((v, c) -> editor.shadowOf = c ? l : null);
        body.addView(drag);
        Switch on = new Switch(this);
        on.setText("Açık");
        on.setChecked(l.shadow);
        on.setOnCheckedChangeListener((v, c) -> { l.shadow = c; editor.invalidate(); });
        body.addView(on);
        String[] looks = {"Yumuşak", "Sert", "Kalkık", "Parıltı", "Neon", "Uzun", "Soldurma", "Yankı", "Retro", "Gün batımı", "Zemine oturan"};
        int[][] values = {{18, 0, 10, 0xFF000000}, {0, 14, 14, 0xFF000000}, {36, 0, 40, 0xFF000000},
                {40, 0, 0, 0xFFFFFFFF}, {28, 0, 0, 0xFF33E89E}, {4, 60, 60, 0xFF000000},
                {60, 30, 30, 0xFF000000}, {0, 26, -26, 0xFF9AA0A6}, {0, 8, 8, 0xFFD9553F}, {24, 0, 22, 0xFFFF7A3C}, {10, 0, 4, 0xFF000000}};
        HorizontalScrollView hs = new HorizontalScrollView(this);
        LinearLayout r = row();
        for (int i = 0; i < looks.length; i++) {
            final int[] v = values[i];
            r.addView(pill(looks[i], false, () -> {
                l.blur = v[0]; l.dx = v[1]; l.dy = v[2]; l.shadowColor = v[3];
                on.setChecked(true); editor.invalidate();
            }));
        }
        hs.addView(r);
        body.addView(hs);
        swatches("Renk", new int[]{l.shadowColor}, false, c -> l.shadowColor = c[0]);
        slider("Şeffaflık", 0, 100, l.shadowClear, v -> { l.shadowClear = v; l.shadow = true; on.setChecked(true); });
        slider("Bulanıklık yarıçapı", 0, 80, l.blur, v -> l.blur = v);
        slider("X kayması", -80, 80, l.dx, v -> l.dx = v);
        slider("Y kayması", -80, 80, l.dy, v -> l.dy = v);
    }

    private void glowPanel(Layer l) {
        open("Glow");
        if (l.glow == 0) l.glow = 20;
        glowControls(l);
        editor.invalidate();
    }

    private void glowControls(Layer l) {
        slider("Kenar parlaklığı", 0, 80, l.glow, v -> l.glow = v);
        slider("Parlaklık gücü", 1, 4, l.glowPower, v -> l.glowPower = v);
        swatches("Parlaklık rengi", new int[]{l.glowColor}, false, c -> {
            l.glowColor = c[0];
            if (l.glow == 0) l.glow = 20;
        });
    }

    private void backgroundPanel() {
        open("Color");
        swatches("", page.bg, true, c -> page.bg = c);
    }

    private void shapeSheet() {
        ShapeSheet.show(this, kind -> {
            Layer l = new Layer();
            l.shape = kind;
            float aspect = Math.max(.025f, Render.aspect(kind));
            if (aspect > 1.4f) l.w = l.w * 1.4f / aspect;                 // tall shapes keep their proportions
            l.h = l.w * aspect;
            if (LineShapes.is(kind)) l.fill = new int[]{INK};
            l.strokePos = 2;
            l.stroke = new int[]{0xFF000000};
            insert(l);
            freshShape = true;
            shapePanel();
        }, true);
    }

    /** The shape of the selected layer with an arrow that opens the library. */
    private View shapePicker(Layer l) {
        LinearLayout pick = row();
        pick.setGravity(android.view.Gravity.CENTER);
        pick.setBackground(round(Ui.CHIP, 18));
        pick.setPadding(dp(6), dp(6), dp(10), dp(6));
        View now = !l.shape.equals("vector") ? ShapeSheet.thumb(this, l.shape, .6f) : new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(Ui.GREEN);
                c.translate(getWidth() / 2f, getHeight() / 2f);
                Layer small = l.copy();
                small.w = getWidth() * .6f;
                small.h = getHeight() * .6f;
                c.drawPath(Render.outlineOf(small), p);
            }
        };
        now.setBackground(round(LIGHT, 14));
        pick.addView(now, dp(46), dp(46));
        TextView chevron = text("  ▾", 16);
        pick.addView(chevron);
        pick.setOnClickListener(v -> ShapeSheet.show(this, kind -> {
            l.shape = kind;
            shapeAgain = true;
            shapePanel();
            editor.invalidate();
        }));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        p.setMargins(0, dp(4), 0, dp(10));
        pick.setLayoutParams(p);
        return pick;
    }

    // ---------- layers and canvases ----------

    void toggleSide(String mode) {
        boolean close = side.getVisibility() == View.VISIBLE && mode.equals(sideMode);
        sideMode = mode;
        side.setVisibility(close ? View.GONE : View.VISIBLE);
        if (!close) fillSide();
    }

    void fillSide() {
        side.removeAllViews();
        boolean layers = sideMode.equals("layers");
        LinearLayout head = row();
        for (String mode : new String[]{"canvases", "layers"}) {
            LinearLayout b = row();
            b.setGravity(Gravity.CENTER);
            b.setBackground(round(mode.equals(sideMode) ? Ui.ACCENT : BAR, 24));
            b.addView(icon(mode), dp(18), dp(18));
            b.addView(text(mode.equals("layers") ? " Katman" : " Tuval", 12));
            b.setOnClickListener(v -> { sideMode = mode; fillSide(); });
            head.addView(b, new LinearLayout.LayoutParams(0, dp(36), 1));
        }
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, -2);
        under.bottomMargin = dp(8);                          // air between the two tabs and what follows
        side.addView(head, under);
        Layer sel = editor.selected;
        if (layers && sel != null) {
            LinearLayout box = column();
            box.setBackground(round(Ui.CHIP, 16));
            box.setPadding(dp(6), dp(6), dp(6), 0);
            LinearLayout r = row();
            r.addView(pill(sel.blend.charAt(0) + sel.blend.substring(1).toLowerCase().replace('_', ' '), true, () -> blendDialog(sel)),
                    new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(Ui.round(this, "lock", 34, sel.locked ? Ui.ACCENT : BAR, v -> { sel.locked = !sel.locked; redraw(); }));
            r.addView(Ui.round(this, "canvases", 34, BAR, v -> { Layer n = sel.copy(); n.cx += 40; n.cy += 40; insert(n); }));
            for (int i = 1; i < r.getChildCount(); i++)
                ((LinearLayout.LayoutParams) r.getChildAt(i).getLayoutParams()).leftMargin = dp(6);
            box.addView(r);
            box.addView(Ui.slider(this, "Opacity", 0, 100, sel.opacity, v -> { sel.opacity = v; editor.invalidate(); }));
            side.addView(box);
        }
        TextView count = text(layers ? "Katmanlar  " + (page.layers.size() - floor(page)) : "Tuvaller  " + pages.size(), 14);
        count.setPadding(dp(6), dp(8), 0, dp(2));
        side.addView(count);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = column();
        sv.addView(list);
        side.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        if (layers) {
            if (page.layers.size() - floor(page) == 0) {          // nothing but the backdrop: say what goes here
                sv.setFillViewport(true);
                list.setGravity(Gravity.CENTER);
                list.setPadding(dp(14), 0, dp(14), 0);
                ImageView mark = icon("layers");
                mark.setAlpha(.45f);
                list.addView(mark, dp(46), dp(46));
                TextView title = text("No layers yet", 15);
                title.setTypeface(null, android.graphics.Typeface.BOLD);
                title.setGravity(Gravity.CENTER);
                title.setPadding(0, dp(10), 0, dp(4));
                list.addView(title, -1, -2);
                TextView hint = text("Add text, a picture or a shape: they show up here, newest on top.", 13);
                hint.setGravity(Gravity.CENTER);
                hint.setAlpha(.7f);
                list.addView(hint, -1, -2);
            }
            for (int i = page.layers.size() - 1; i >= 0; i--) {
                Layer l = page.layers.get(i);
                if (l.backdrop) continue;
                LinearLayout r = card(list, l == sel);
                ImageView grip = icon("drag");
                grip.setPadding(0, dp(12), 0, dp(12));
                r.addView(grip, dp(14), dp(42));
                reorder(r, grip, list, sv, l);
                r.addView(layerThumb(l), dp(36), dp(36));
                LinearLayout words = column();
                words.setPadding(dp(6), 0, 0, 0);
                words.addView(line(layerName(l), 13, true));
                words.addView(line(T.t(l.image != null ? "Picture" : l.shape.equals("text") ? "Text" : "Shape"), 11, false));
                r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
                r.addView(Ui.round(this, l.visible ? "eye" : "eyeoff", 26, Color.TRANSPARENT,
                        v -> { page.snapshot(); l.visible = !l.visible; redraw(); }));
                r.addView(Ui.round(this, "more", 26, Color.TRANSPARENT, v -> LayerSheet.show(this, l)));
                r.setOnClickListener(v -> { editor.selected = l; panel.removeAllViews(); refresh(); });
            }
            LinearLayout back = card(side, false);
            Page plain = new Page();
            plain.bg = page.bg;
            plain.w = page.w;
            plain.h = page.h;
            if (floor(page) > 0) plain.layers.add(page.layers.get(0));
            ImageView ground = thumb(plain);
            framed(ground, null, 10);
            back.addView(ground, dp(42), dp(42));
            String kind = T.t(floor(page) > 0 ? "Görsel" : page.bg == null ? "Transparent" : page.bg.length > 1 ? "Gradient" : "Colour");
            back.addView(text(" Zemin\n " + kind, 11), new LinearLayout.LayoutParams(0, -2, 1));
            View lift = Ui.round(this, "layers", 30, Ui.CHIP, v -> groundToLayer());
            boolean empty = floor(page) == 0 && page.bg == null;       // nothing there to turn into a layer
            lift.setEnabled(!empty);
            lift.setAlpha(empty ? .35f : 1);
            back.addView(lift);
            View dots = Ui.round(this, "more", 30, Ui.CHIP, this::backMenu);
            ((LinearLayout.LayoutParams) dots.getLayoutParams()).leftMargin = dp(10);
            back.addView(dots);
            LinearLayout bottom = row();
            bottom.setGravity(Gravity.CENTER);
            bottom.addView(Ui.round(this, "plus", 38, Ui.CHIP, v -> pick()));
            bottom.addView(Ui.round(this, "merge", 38, Ui.CHIP, v -> flatten()));
            bottom.addView(Ui.round(this, "trash", 38, Ui.CHIP, v -> remove()));
            if (clipboard != null) bottom.addView(Ui.round(this, "paste", 38, Ui.ACCENT, v -> { insert(clipboard.copy()); redraw(); }));
            bottom.setPadding(0, dp(10), 0, dp(2));
            for (int i = 0; i < bottom.getChildCount(); i++) {
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) bottom.getChildAt(i).getLayoutParams();
                p.setMargins(dp(clipboard == null ? 7 : 3), 0, dp(clipboard == null ? 7 : 3), 0);
            }
            side.addView(bottom);
        } else {
            for (int i = 0; i < pages.size(); i++) canvasCard(list, pages.get(i));
            TextView hint = text("Bir tuvalde katmanları kopyala veya kes, burada başka birini aç, sonra yapıştır.", 12);
            hint.setPadding(dp(4), dp(8), dp(4), dp(4));
            list.addView(hint);
            View rule = new View(this);
            rule.setBackgroundColor(Ui.LINE);
            side.addView(rule, new LinearLayout.LayoutParams(-1, dp(1)));
            LinearLayout bottom = row();
            bottom.setGravity(Gravity.CENTER);
            bottom.setPadding(0, dp(8), 0, dp(2));
            bottom.addView(Ui.round(this, "plus", 38, Ui.CHIP, v -> addCanvas()));
            bottom.addView(Ui.round(this, "image", 38, Ui.CHIP, v -> pickPictures(false, got -> {
                if (got.isEmpty()) return;
                addPage(new Page());
                addImage(got.get(0), Page.SIZE);
            })));
            for (int i = 0; i < bottom.getChildCount(); i++)
                ((LinearLayout.LayoutParams) bottom.getChildAt(i).getLayoutParams()).setMargins(dp(8), 0, dp(8), 0);
            side.addView(bottom);
        }
    }

    private String canvasName(Page p) {
        return p.name.isEmpty() ? "Tuval " + (pages.indexOf(p) + 1) : p.name;
    }

    /** A canvas in the side list: its picture, its name, then rename, copy and delete. */
    private void canvasCard(LinearLayout list, Page p) {
        LinearLayout c = column();
        c.setPadding(dp(7), dp(7), dp(7), dp(7));
        GradientDrawable ground = round(p == page ? LIGHT : BG, 18);
        if (p == page) ground.setStroke(dp(2), Ui.EDGE);
        c.setBackground(ground);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        list.addView(c, lp);
        ImageView picture = new ImageView(this);
        picture.setImageBitmap(Render.bitmap(p, 480));
        picture.setBackground(round(CHECK, 12));
        picture.setPadding(dp(2), dp(2), dp(2), dp(2));
        c.addView(picture, new LinearLayout.LayoutParams(-1, dp(108)));
        TextView title = line(canvasName(p), 15, true);
        title.setPadding(dp(4), dp(6), dp(4), 0);
        c.addView(title);
        if (p == page) {
            TextView open = line("Şimdi açık", 12, false);
            open.setPadding(dp(4), 0, dp(4), 0);
            c.addView(open);
        }
        LinearLayout buttons = row();
        buttons.setPadding(0, dp(6), 0, 0);
        View[] three = {
                Ui.round(this, "edit", 34, BAR, v -> renameCanvas(p)),
                Ui.round(this, "copy", 34, BAR, v -> copyCanvas(p)),
                Ui.round(this, "trash", 34, BAR, v -> deleteCanvas(p))};
        three[2].setEnabled(pages.size() > 1);
        three[2].setAlpha(pages.size() > 1 ? 1f : .4f);
        for (View one : three) {
            LinearLayout slot = row();
            slot.setGravity(Gravity.CENTER);
            slot.addView(one);
            buttons.addView(slot, new LinearLayout.LayoutParams(0, -2, 1));
        }
        c.addView(buttons);
        if (clipboard != null) {
            TextView paste = text("Buraya yapıştır", 12);
            paste.setGravity(Gravity.CENTER);
            paste.setTextColor(Ui.ON);
            paste.setBackground(round(GREEN, 14));
            paste.setPadding(0, dp(8), 0, dp(8));
            paste.setOnClickListener(v -> { show(p); insert(clipboard.copy()); redraw(); });
            LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, -2);
            under.topMargin = dp(6);
            c.addView(paste, under);
        }
        c.setOnClickListener(v -> show(p));
    }

    private void renameCanvas(Page p) {
        android.widget.EditText box = new android.widget.EditText(this);
        box.setSingleLine(true);
        box.setText(canvasName(p));
        box.selectAll();
        new Ask(this).setTitle("Tuval adı").setView(box)
                .setPositiveButton("Tamam", (d, i) -> { p.name = box.getText().toString().trim(); fillSide(); })
                .setNegativeButton("İptal", null).show();
    }

    private void copyCanvas(Page p) {
        Page n = new Page();
        n.w = p.w;
        n.h = p.h;
        n.bg = p.bg == null ? null : p.bg.clone();
        for (Layer l : p.layers) n.layers.add(l.copy());
        n.name = canvasName(p) + " kopya";
        pages.add(pages.indexOf(p) + 1, n);
        show(n);
    }

    /** What a layer is called in the list: its words, or its kind and number. */
    String layerName(Layer l) {
        if (!l.name.isEmpty()) return l.name;
        if (l.image == null && l.shape.equals("text")) {
            String words = l.text.replace('\n', ' ').trim();
            return words.isEmpty() ? T.t("Text") : words;
        }
        int n = 0;
        for (Layer other : page.layers) {
            if (other.backdrop) continue;
            if ((other.image != null) == (l.image != null) && (l.image != null || !other.shape.equals("text"))) n++;
            if (other == l) break;
        }
        return (l.image != null ? "Resim " : "Şekil ") + n;
    }

    /** The layer alone, filling a small checkered square; lettering shows as a T. */
    ImageView layerThumb(Layer l) {
        ImageView v;
        if (l.image == null && l.shape.equals("text")) {
            v = icon("text");
            v.setPadding(dp(7), dp(7), dp(7), dp(7));
        } else {
            Layer alone = l.copy();
            Page one = new Page();
            one.bg = null;
            boolean fills = l.w >= page.w && l.h >= page.h;      // a ground-sized picture fills its thumbnail
            one.w = one.h = Math.max(1, Math.round(fills ? Math.min(l.w, l.h) : Math.max(l.w, l.h) * 1.15f));
            alone.cx = alone.cy = one.w / 2f;
            alone.visible = true;
            one.layers.add(alone);
            v = thumb(one);
        }
        framed(v, l.image == null && l.shape.equals("text") ? outline(CHECK, 10) : null, 10);
        return v;
    }

    /** A thumbnail cut to its rounded corners, with the frame drawn over the picture so nothing sticks out. */
    private void framed(ImageView v, GradientDrawable ground, int radius) {
        v.setBackground(ground != null ? ground : checker(dp(radius), dp(5)));
        v.setClipToOutline(true);
        if (ground == null) v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable edge = round(android.graphics.Color.TRANSPARENT, radius);
        edge.setStroke(dp(1), Theme.tint(0xFFC3C9BC));
        v.setForeground(edge);
    }

    /** The squares that stand for "nothing here", with rounded corners. */
    private static android.graphics.drawable.Drawable checker(float radius, int cell) {
        Bitmap two = Bitmap.createBitmap(cell * 2, cell * 2, Bitmap.Config.ARGB_8888);
        two.eraseColor(0xFFFFFFFF);
        Canvas c = new Canvas(two);
        Paint grey = new Paint();
        grey.setColor(CHECK);
        c.drawRect(cell, 0, cell * 2, cell, grey);
        c.drawRect(0, cell, cell, cell * 2, grey);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.BitmapShader(two, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT));
        return new android.graphics.drawable.Drawable() {
            @Override public void draw(Canvas canvas) {
                canvas.drawRoundRect(new android.graphics.RectF(getBounds()), radius, radius, p);
            }
            @Override public void getOutline(android.graphics.Outline outline) { outline.setRoundRect(getBounds(), radius); }
            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(android.graphics.ColorFilter filter) { p.setColorFilter(filter); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    private TextView line(String words, int size, boolean bold) {
        TextView t = text("", size);
        t.setText(words);                               // the user's own words are never translated
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Deletes a canvas; one with work on it only after asking, as this cannot be undone. */
    private void deleteCanvas(Page p) {
        Runnable go = () -> {
            int at = pages.indexOf(p);
            if (at < 0) return;
            pages.remove(at);
            if (pages.isEmpty()) pages.add(new Page());
            show(p == page ? pages.get(Math.min(at, pages.size() - 1)) : page);
        };
        if (p.layers.isEmpty()) go.run();
        else new Ask(this).setMessage(canvasName(p) + " silinsin mi? Geri alınamaz.")
                .setPositiveButton("Sil", (d, i) -> go.run()).setNegativeButton("İptal", null).show();
    }

    /**
     * Moving a layer up or down in the list: drag it by the dots, or press and hold anywhere on its row.
     * The list shows the top layer first.
     */
    private void reorder(LinearLayout row, View grip, LinearLayout list, ScrollView sv, Layer l) {
        float[] start = new float[2];                  // finger and scroll position at the start
        boolean[] dragging = {false};
        int[] to = {0};
        Runnable lift = () -> {
            dragging[0] = true;
            to[0] = list.indexOfChild(row);
            start[1] = sv.getScrollY();
            row.getParent().requestDisallowInterceptTouchEvent(true);
            row.setPressed(false);
            row.setElevation(dp(8));
            row.setAlpha(.92f);
            row.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        };
        View.OnTouchListener touch = (v, e) -> {
            int action = e.getActionMasked(), from = list.indexOfChild(row);
            if (action == MotionEvent.ACTION_DOWN) {
                start[0] = e.getRawY();
                if (v == grip) lift.run();
                else row.postDelayed(lift, 450);
                return v == grip;
            }
            if (!dragging[0]) {
                if (action != MotionEvent.ACTION_MOVE || Math.abs(e.getRawY() - start[0]) > dp(10)) row.removeCallbacks(lift);
                return v == grip;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                int[] box = new int[2];
                sv.getLocationOnScreen(box);
                if (e.getRawY() < box[1] + dp(30)) sv.scrollBy(0, -dp(8));
                else if (e.getRawY() > box[1] + sv.getHeight() - dp(30)) sv.scrollBy(0, dp(8));
                float moved = e.getRawY() - start[0] + sv.getScrollY() - start[1];
                row.setTranslationY(moved);
                float middle = row.getTop() + row.getHeight() / 2f + moved;
                int place = 0;
                for (int i = 0; i < list.getChildCount(); i++) {
                    View other = list.getChildAt(i);
                    if (other != row && other.getTop() + other.getHeight() / 2f < middle) place++;
                }
                to[0] = place;
                float step = row.getHeight() + dp(6);
                for (int i = 0; i < list.getChildCount(); i++) {
                    View other = list.getChildAt(i);
                    if (other != row) other.setTranslationY(i > from && i <= place ? -step : i < from && i >= place ? step : 0);
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                dragging[0] = false;
                row.setElevation(0);
                row.setAlpha(1);
                for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).setTranslationY(0);
                if (action == MotionEvent.ACTION_UP && to[0] != from && page.layers.contains(l)) {
                    page.snapshot();
                    page.layers.remove(l);
                    page.layers.add(Math.max(floor(page), page.layers.size() - to[0]), l);
                    redraw();
                }
            }
            return true;
        };
        row.setOnTouchListener(touch);
        grip.setOnTouchListener(touch);
    }

    // ---------- a picture as the ground ----------

    /** 1 when the first layer is the background picture, so nothing is moved under it. */
    static int floor(Page p) { return !p.layers.isEmpty() && p.layers.get(0).backdrop ? 1 : 0; }

    private static void coverBackdrop(Page p) {
        if (floor(p) == 0) return;
        Layer l = p.layers.get(0);
        if (l.image == null) return;
        float k = Math.max(p.w / (float) l.image.getWidth(), p.h / (float) l.image.getHeight());
        l.w = l.image.getWidth() * k;
        l.h = l.image.getHeight() * k;
        l.cx = p.w / 2f;
        l.cy = p.h / 2f;
        l.angle = 0;
    }

    /** The caller takes the undo snapshot. */
    void setBackdrop(Bitmap picture) {
        Layer l = floor(page) > 0 ? page.layers.get(0) : new Layer();
        if (!l.backdrop) page.layers.add(0, l);
        l.backdrop = true;
        l.locked = true;
        l.visible = true;
        l.image = picture;
        redraw();
    }

    private void dropBackdrop() { if (floor(page) > 0) page.layers.remove(0); }

    private void clearGround() {
        page.snapshot();
        dropBackdrop();
        page.bg = null;
        redraw();
    }

    private void colourGround() {
        if (floor(page) > 0) { page.snapshot(); dropBackdrop(); redraw(); }
        backgroundPanel();
    }

    /** The ground becomes an ordinary layer and the ground itself turns transparent. */
    private void groundToLayer() {
        Layer l;
        if (floor(page) > 0) {
            page.snapshot();
            l = page.layers.get(0);
            l.backdrop = false;
            l.locked = false;
        } else {
            if (page.bg == null) return;
            Page only = new Page();
            only.w = page.w;
            only.h = page.h;
            only.bg = page.bg;
            l = new Layer();
            l.image = Render.bitmap(only, 2048);
            l.w = page.w;
            l.h = page.h;
            l.cx = page.w / 2f;
            l.cy = page.h / 2f;
            page.snapshot();
            page.layers.add(0, l);
        }
        l.name = T.t("Arka plan");
        page.bg = null;                 // otherwise a colour chosen before the picture would show again
        editor.selected = l;
        panel.removeAllViews();
        toast("Arka plan artık bir katman");
        refresh();
        redraw();
    }

    private Uri shot;

    private void camera() {
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, "cekim-" + System.currentTimeMillis() + ".jpg");
        v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/DesignLab");
        try {
            shot = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            getSharedPreferences("camera", MODE_PRIVATE).edit().putString("shot", String.valueOf(shot)).apply();
            startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, shot), 40);
        } catch (RuntimeException none) {
            if (shot != null) getContentResolver().delete(shot, null, null);
            toast("Kamera açılamadı");
        }
    }

    private void taken(boolean kept) {
        Uri from = shot != null ? shot : Uri.parse(getSharedPreferences("camera", MODE_PRIVATE).getString("shot", ""));
        shot = null;
        if (!kept) { getContentResolver().delete(from, null, null); return; }
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), from), (dec, info, src) -> {
                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                if (big > 2048) dec.setTargetSampleSize((big + 2047) / 2048);
            });
            page.snapshot();
            setBackdrop(b);
        } catch (Exception e) {
            toast(T.t("Could not open the picture"));
        }
    }

    /** Paints the canvas in the theme's own paper; it then follows the theme when that changes. */
    private void themePaper() {
        page.snapshot();
        dropBackdrop();
        page.bg = new int[]{Theme.paper()};
        redraw();
    }

    private void backMenu(View anchor) {
        Dress.Menu m = new Dress.Menu(this);
        m.add("Photo from gallery", () -> pickPictures(false, got -> {
            if (got.isEmpty()) return;
            page.snapshot();
            setBackdrop(got.get(0));
        }));
        m.add("Görseller", () -> Pack.backgrounds(this));
        m.add("Kamera", this::camera);
        m.add("Colour", this::colourGround);
        m.add("Theme colour", this::themePaper);
        m.add("Transparent", this::clearGround);
        m.upward().show(anchor);
    }

    private LinearLayout card(LinearLayout list, boolean active) {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(5), dp(8), dp(3), dp(8));
        r.setBackground(active ? outline(LIGHT, 16) : round(BG, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        list.addView(r, lp);
        return r;
    }

    ImageView thumb(Page p) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(Render.bitmap(p, 160));
        return v;
    }

    private boolean stickers = false;                    // the sticker panel is open

    /** The empty panel the stickers are built into. */
    LinearLayout stickerHost() {
        panel.removeAllViews();
        stickers = true;
        LinearLayout body = column();
        panel.addView(body);
        refresh();
        return body;
    }

    Layer placeSticker(Bitmap b, float longSide) {
        page.snapshot();
        Layer l = new Layer();
        l.image = b;
        float k = longSide / Math.max(b.getWidth(), b.getHeight());
        l.w = b.getWidth() * k;
        l.h = b.getHeight() * k;
        l.cx = page.w / 2f;
        l.cy = page.h / 2f;
        page.layers.add(l);
        editor.selected = l;
        refresh();
        return l;
    }

    void stickerDone(java.util.List<Layer> added, boolean keep) {
        if (!keep && !added.isEmpty()) {
            page.snapshot();
            page.layers.removeAll(added);
            editor.selected = null;
        }
        stickers = false;
        panel.removeAllViews();
        refresh();
        redraw();
    }

    /** The ＋ button: everything that can be put on the canvas. */
    private void addMenu(View anchor) {
        LinearLayout card = column();
        card.setBackground(round(BAR, 24));
        card.setPadding(dp(8), dp(10), dp(8), dp(10));
        android.widget.PopupWindow popup = new android.widget.PopupWindow(card, dp(230), -2, true);
        String[] names = {"Metin", "Bugünün tarihi", "Çıkartma", "Şekiller", "Galeriden", "Emoji", "Yazı belgesi", "Davetiye", "Kartvizit", "Yazdır", "Araçlar", "Kağıt seç", "Karakterler", "İkon stüdyosu"};
        String[] icons = {"text", "calendar", "sticker", "shapes", "image", "smile", "text", "sticker", "canvases", "export", "sliders", "resize", "face", "shapes"};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            LinearLayout line = row();
            line.setPadding(dp(8), dp(7), dp(8), dp(7));
            ImageView mark = icon(icons[i]);
            mark.setPadding(dp(7), dp(7), dp(7), dp(7));
            mark.setBackground(round(LIGHT, 12));
            line.addView(mark, dp(34), dp(34));
            TextView name = text(names[i], 15);
            name.setPadding(dp(14), 0, 0, 0);
            line.addView(name);
            line.setOnClickListener(v -> {
                popup.dismiss();
                stickers = false;
                panel.removeAllViews();
                editor.multi = null;
                refresh();
                if (k == 0) addText("Darknes Lord");
                else if (k == 1) addText(new java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.US).format(new java.util.Date()));
                else if (k == 2) Stickers.panel(this);
                else if (k == 3) shapeSheet();
                else if (k == 4) pick();
                else if (k == 5) EmojiSheet.show(this, e -> placeSticker(Stickers.draw("emoji", e, 0, 500), 320));
                else if (k == 6) DocScreen.open(this);
                else if (k == 7) Cards.invitation(this);
                else if (k == 8) Cards.business(this);
                else if (k == 9) PrintScreen.open(this, page);
                else if (k == 10) ProTools.open(this);
                else if (k == 11) PaperScreen.open(this);
                else if (k == 12) Characters.open(this);
                else IconStudio.open(this);
            });
            card.addView(line, -1, -2);
        }
        popup.setElevation(dp(8));
        popup.showAsDropDown(anchor, -dp(4), dp(6));
    }

    void addCanvas() {
        Page p = new Page();
        pages.add(p);
        show(p);
        toast("New canvas");
    }

    void show(Page p) {
        page = p;
        editor.page = p;
        coverBackdrop(p);
        drop();
    }

    Page current() { return page; }

    void showPage(int i) { show(pages.get(i)); }

    /** An empty canvas in place of the open work. */
    void startOver() {
        ArrayList<Page> one = new ArrayList<>();
        one.add(new Page());
        replacePages(one);
        Store.save(this, pages);
    }

    /** Guides as far inside the edges as the paper margin. */
    void showMargins(int pixels) {
        SmartGrid.margins(pixels);
        editor.grid = true;
        redrawAll();
    }

    /** Steps back (negative) or forward through the history. */
    void travel(int steps) {
        for (int i = 0; i < -steps; i++) page.undo();
        for (int i = 0; i < steps; i++) page.redo();
        drop();
        redraw();
    }

    Layer chosenText() {
        Layer l = editor.selected;
        return l != null && l.image == null && l.shape.equals("text") ? l : null;
    }

    void redrawAll() {
        refresh();
        redraw();
    }

    void addPicture(Bitmap b, float share) {
        Layer l = new Layer();
        l.image = b;
        float k = Math.min(page.w * share / b.getWidth(), page.h * share / b.getHeight());
        l.w = b.getWidth() * k;
        l.h = b.getHeight() * k;
        l.cx = page.w / 2f;
        l.cy = page.h / 2f;
        insert(l);
    }

    /** Every tool that fits what is selected, from all its folders. */
    private void findTool() {
        java.util.ArrayList<TextUi.Tool> found = new java.util.ArrayList<>();
        Layer l = editor.selected;
        if (l != null && l.image == null && l.shape.equals("text")) {
            gathered = found;
            textTools(l);
            gathered = null;
        } else {
            String was = group, tabWas = tab;
            String[] where = l != null ? new String[]{"", "AI Araçları", "Rötuş", "Kesme", "Arka Plan", "Dönüştür", "Stil", "Katman"}
                    : new String[]{"palette", "text", "shapes", "image", "magic"};
            for (String one : where) {
                if (l != null) group = one;
                else tab = one;
                gathered = found;
                refresh();
            }
            gathered = null;
            group = was;
            tab = tabWas;
            refresh();
        }
        Finder.open(this, found);
    }


    // ---------- files ----------

    private void menu(View anchor) {
        Settings.menu(this, anchor,
                new String[]{"Kaydet / Paylaş", "İkonlar", "Projelerim", "Dosya aç (.design, .psd, .plp)", "Adobe dosyası ekle",
                        "DesignLab klasörü", "Tuval boyutu", "Katmanları grupla", T.t("New canvas"), T.t("Clear canvas"), "Otomatik kaydı kurtar", "Ayarlar"},
                new String[]{"export-variant", "shape-outline", "folder-outline", "folder-open-outline", "file-import-outline",
                        "folder-outline", "resize", "layers-outline", "plus-box-outline", "trash-can-outline", "backup-restore", "cog-outline"},
                new Runnable[]{() -> Export.open(this), () -> IconScreen.open(this), () -> Library.open(this), this::openFile,
                        () -> pickFile(this::addAdobe), this::chooseHome, () -> chooseSize(false), this::groupDialog, this::addCanvas,
                        () -> new Ask(this).setMessage(T.t("Remove all layers?"))
                                .setPositiveButton(T.t("Remove"), (a, b) -> { page.snapshot(); page.layers.clear(); drop(); })
                                .setNegativeButton("İptal", null).show(),
                        () -> Autosaves.open(this), () -> Settings.open(this)});
    }

    ArrayList<Page> pages() { return pages; }

    void importAdobe() { pickFile(this::addAdobe); }

    void applyGraphics() {
        android.content.SharedPreferences p = Settings.box(this);
        int mode = p.getInt("graphics", 0);
        boolean safe = mode == 2 || mode == 0 && p.getBoolean("fell", false);
        if (editor != null) editor.setLayerType(safe ? View.LAYER_TYPE_SOFTWARE : mode == 1 ? View.LAYER_TYPE_HARDWARE
                : View.LAYER_TYPE_NONE, null);
    }

    @Override protected void onDestroy() {
        Settings.gone();
        super.onDestroy();
    }

    @Override protected void onStart() {
        super.onStart();
        Settings.guard(this);
    }

    private void pick() { gallery(1); }

    private void fontsChosen(int request, Intent data) {
        if (request == 7 && data.getData() != null) {
            getContentResolver().takePersistableUriPermission(data.getData(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Fonts.setFolder(this, data.getData());
        }
        toast("Yazı tipleri ekleniyor…");
        new Thread(() -> {                          // copying a big folder must not freeze the screen
            int added = 0;
            if (request == 7) added = Fonts.scan(this);
            else if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    if (Fonts.add(this, data.getClipData().getItemAt(i).getUri(), null)) added++;
            } else if (data.getData() != null && Fonts.add(this, data.getData(), null)) added = 1;
            int n = added;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                toast(n > 0 ? n + " yazı tipi eklendi" : "Yeni .ttf / .otf bulunamadı");
                if (editor.selected != null && editor.selected.shape.equals("text")) { closePanel(); fontPanel(editor.selected); }
            });
        }).start();
    }

    /** Hands one or several chosen pictures to a tool. */
    private Consumer<String> textWaiting;

    void pickText(Consumer<String> done) {
        textWaiting = done;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 30);
    }

    private Consumer<Uri> fileWaiting;

    /** Any one file, for a tool that reads it itself. */
    void pickFile(Consumer<Uri> done) {
        fileWaiting = done;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 31);
    }

    void addBrushes(Uri uri, Runnable after) {
        String found = null;
        try (android.database.Cursor q = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst()) found = q.getString(0);
        } catch (Exception ignored) {}
        String name = found == null ? "fırça" : found;
        if (!Brushes.isBrush(name)) { toast("Bir .abr veya resim dosyası seç"); return; }
        toast("Fırçalar ekleniyor…");
        new Thread(() -> {
            int added = 0;
            String why = "Bu dosyada fırça bulunamadı";
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                added = Brushes.add(this, in, name);
            } catch (java.io.IOException e) {
                if (e.getMessage() != null) why = e.getMessage();
            } catch (Exception | OutOfMemoryError ignored) {}
            int n = added;
            String problem = why;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                toast(n > 0 ? n + " fırça eklendi" : problem);
                after.run();
            });
        }).start();
    }

    /** Any Adobe preset file; an .ai drawing comes in as a picture layer. */
    void addAdobe(Uri uri) {
        String found = null;
        try (android.database.Cursor q = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst()) found = q.getString(0);
        } catch (Exception ignored) {}
        String name = found == null ? "" : found;
        if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".ai")) { openAi(uri); return; }
        if (!Adobe.handles(name)) { toast("ABR, CSH, EPS, AI, PAT, GRD, ASL, ACO veya ASE seç"); return; }
        toast("Dosya okunuyor…");
        new Thread(() -> {
            String said;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                said = Adobe.add(this, in, name);
            } catch (java.io.IOException e) {
                said = e.getMessage();
            } catch (Exception | OutOfMemoryError e) {
                said = "Dosya okunamadı";
            }
            String text = said;
            runOnUiThread(() -> { if (!isDestroyed()) toast(text); });
        }).start();
    }

    /** Illustrator files saved "PDF compatible" (the usual way) have a PDF inside. */
    private void openAi(Uri uri) {
        try (android.os.ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(uri, "r");
             android.graphics.pdf.PdfRenderer pdf = new android.graphics.pdf.PdfRenderer(fd)) {
            android.graphics.pdf.PdfRenderer.Page first = pdf.openPage(0);
            float k = 2000f / Math.max(first.getWidth(), first.getHeight());
            Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(first.getWidth() * k)), Math.max(1, Math.round(first.getHeight() * k)), Bitmap.Config.ARGB_8888);
            first.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            first.close();
            Layer l = new Layer();
            float max = Math.min(page.w, page.h) * .8f, aspect = b.getHeight() / (float) b.getWidth();
            l.w = aspect > 1 ? max / aspect : max;
            l.h = l.w * aspect;
            l.image = b;
            insert(l);
        } catch (Exception | OutOfMemoryError e) {
            toast("Bu AI dosyası açılamadı (PDF uyumlu kaydedilmemiş olabilir)");
        }
    }

    void addShapeFile(Uri uri, Runnable after) {
        String found = null;
        try (android.database.Cursor q = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst()) found = q.getString(0);
        } catch (Exception ignored) {}
        String name = found == null ? "şekil.eps" : found;
        if (!Imports.is(name)) { toast("Bir .csh veya .eps dosyası seç"); return; }
        toast("Şekil okunuyor…");
        new Thread(() -> {
            String why = null;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                Imports.add(this, in, name);
            } catch (java.io.IOException e) {
                why = e.getMessage();
            } catch (Exception | OutOfMemoryError e) {
                why = "Dosya okunamadı";
            }
            String problem = why;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                toast(problem == null ? "Şekil eklendi" : problem);
                after.run();
            });
        }).start();
    }

    /** An imported shape from the Shapes sheet becomes a new layer. */
    void insertImport(Imports.Item it) {
        Layer l = new Layer();
        float max = Math.min(page.w, page.h) * .7f;
        l.w = it.aspect > 1 ? max / it.aspect : max;
        l.h = l.w * it.aspect;
        if (it.picture != null) {
            l.shape = "square";
            l.image = it.picture.copy(Bitmap.Config.ARGB_8888, true);
        } else {
            l.shape = "vector";
            l.outline = it.outline;
            l.fill = new int[]{it.color};
        }
        insert(l);
        if (it.picture == null) shapePanel();
    }

    void chooseHome() {
        new Ask(this).setTitle("DesignLab klasörü")
                .setMessage("Açılan ekranda \"DesignLab\" adında bir klasör oluşturup \"Bu klasörü kullan\" de. İçine Fontlar, Fırçalar, Dokular, Şekiller, Adobe, Resimler ve Projeler klasörleri açılır.")
                .setPositiveButton("Seç", (d, i) -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 32))
                .setNegativeButton("Sonra", null).show();
    }

    /** Fonts, brushes and textures dropped into the folder, read without holding the screen. */
    void syncHome(boolean tell) {
        new Thread(() -> {
            int n = Home.sync(this);
            if (tell || n > 0) runOnUiThread(() -> { if (!isDestroyed() && n > 0) toast(n + " yeni dosya DesignLab klasöründen alındı"); });
        }).start();
    }

    void addPage(Page p) {
        pages.add(p);
        show(p);
    }

    private static Consumer<java.util.List<Uri>> urisWaiting;

    /** Any number of pictures, handed over as they are (their files are copied, not redrawn). */
    void pickFiles(Consumer<java.util.List<Uri>> done) {
        urisWaiting = done;
        gallery(33);
    }

    void pickPictures(boolean many, Consumer<java.util.List<Bitmap>> done) {
        Pick.waiting = done;
        gallery(many ? 5 : 4);
    }

    private void deliver(Intent data, int limit) {
        Consumer<java.util.List<Bitmap>> done = Pick.waiting;
        Pick.waiting = null;
        if (done == null) return;
        ArrayList<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null)
            for (int i = 0; i < data.getClipData().getItemCount() && uris.size() < limit; i++)
                uris.add(data.getClipData().getItemAt(i).getUri());
        else if (data.getData() != null) uris.add(data.getData());
        ArrayList<Bitmap> out = new ArrayList<>();
        int largest = uris.size() > 8 ? 700 : 1600;          // many pictures must fit in memory
        for (Uri u : uris) {
            try {
                out.add(ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), u), (dec, info, src) -> {
                    dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                    if (big > largest) dec.setTargetSampleSize((big + largest - 1) / largest);
                }));
            } catch (Exception e) {
                toast("Could not open the picture");
            }
        }
        if (!out.isEmpty()) done.accept(out);
    }

    /** Device layers of this canvas, left to right and top to bottom. */
    private ArrayList<Layer> frames() {
        ArrayList<Layer> out = new ArrayList<>();
        for (Layer l : page.layers) if (!l.device.isEmpty()) out.add(l);
        java.util.Collections.sort(out, (x, y) -> Math.abs(x.cy - y.cy) > 250 ? Float.compare(x.cy, y.cy) : Float.compare(x.cx, y.cx));
        return out;
    }

    void addDevice(Object[] device, Bitmap shot) {
        Bitmap frame = Mockup.render(device, shot, 1400);
        Layer l = new Layer();
        l.device = (String) device[0];
        l.screen = shot;
        l.image = frame;
        float k = 820f / Math.max(frame.getWidth(), frame.getHeight());
        l.w = frame.getWidth() * k;
        l.h = frame.getHeight() * k;
        insert(l);
        if (shot != null) ScreenFit.open(this, l);
    }

    /** Puts a picture on a device's screen; the frame keeps its place and size. */
    private void fillScreen(Layer l, Bitmap shot) {
        l.screen = shot;
        l.screenZoom = 1;
        l.screenX = l.screenY = 0;
        l.screenWide = l.screenTall = 1;
        l.image = Mockup.render(Mockup.find(l.device), shot, 1400);
    }

    /** Choose one or more pictures: the first goes to this device, the rest to the other empty ones. */
    private void pickScreens(Layer l) {
        pickPictures(true, shots -> {
            page.snapshot();
            fillScreen(l, shots.get(0));
            int next = 1;
            for (Layer other : frames())
                if (other != l && other.screen == null && next < shots.size()) fillScreen(other, shots.get(next++));
            redraw();
            refresh();
            ScreenFit.open(this, l);
        });
    }

    private void intoScreen(Layer picture) {
        chooseFrame(false, picture.image, l -> {
            page.layers.remove(picture);
            editor.selected = l;
            redraw();
            refresh();
            ScreenFit.open(this, l);
        });
    }

    private void offerScreen(Bitmap b) {
        chooseFrame(true, b, l -> {
            editor.selected = l;
            redraw();
            refresh();
            ScreenFit.open(this, l);
        });
    }

    private void chooseFrame(boolean mayAdd, Bitmap shot, Consumer<Layer> done) {
        ArrayList<Layer> list = frames();
        ArrayList<String> names = new ArrayList<>();
        for (int i = 0; i < list.size(); i++)
            names.add((i + 1) + ". " + list.get(i).device + " ekranına" + (list.get(i).screen == null ? " (boş)" : ""));
        if (mayAdd) names.add("Ayrı bir resim olarak ekle");
        new Ask(this).setTitle("Resim nereye?").setItems(names.toArray(new String[0]), (d, i) -> {
            if (i >= list.size()) { addImage(shot, 800); return; }
            page.snapshot();
            fillScreen(list.get(i), shot);
            done.accept(list.get(i));
        }).show();
    }

    void setScreen(Layer l, Bitmap rendered, float zoom, float x, float y) {
        page.snapshot();
        l.image = rendered;
        l.screenZoom = zoom;
        l.screenX = x;
        l.screenY = y;
        redraw();
    }

    /** The current canvas as one picture. */
    Bitmap canvasPicture(int size) { return Render.bitmap(page, size); }

    void addLayers(java.util.List<Layer> made) {
        page.snapshot();
        page.layers.addAll(made);
        drop();
    }

    /** A preset as a page; longest > 0 renders the device frames sharp. */
    Page build(Presets.Preset p, int longest) {
        Page out = new Page();
        out.bg = p.bg.clone();
        Object[] device = Mockup.find(p.device);
        Bitmap frame = Mockup.render(device, null, longest > 0 ? longest : 300);
        for (float[] at : p.place) {
            Layer l = new Layer();
            l.image = frame;
            l.device = p.device;
            l.h = at[2];
            l.w = at[2] * frame.getWidth() / frame.getHeight();
            l.cx = at[0];
            l.cy = at[1];
            l.angle = at[3];
            l.shadow = true;
            l.blur = 30;
            out.layers.add(l);
        }
        String[] words = {p.title, p.sub};
        for (int i = 0; i < 2; i++) {
            Layer t = new Layer();
            t.shape = "text";
            t.text = words[i];
            t.fill = new int[]{p.ink};
            t.bold = i == 0;
            Render.fit(t, i == 0 ? p.titleSize : p.titleSize * .45f);
            float room = p.titleX == 540 ? 1000 : Math.min(p.titleX, 1080 - p.titleX) * 2 - 40;
            if (t.w > room) { t.h *= room / t.w; t.w = room; }
            t.cx = p.titleX;
            t.cy = p.titleY + i * p.titleSize * 1.05f;
            out.layers.add(t);
        }
        return out;
    }

    void applyPreset(Presets.Preset p) {
        applyLook(build(p, 900));
        toast("Çerçeveye ya da telefona dokunup \"Ekran Resmi\" ile resmini yerleştir");
    }

    /** A template or ready design; a canvas with work on it is not overwritten without asking. */
    void applyLook(Page look) {
        if (page.layers.isEmpty()) {
            putLook(look);
            return;
        }
        new Ask(this).setTitle("Bu tuvalde çalışman var. Tasarım nereye açılsın?")
                .setItems(new String[]{"Yeni tuvalde aç", "Bu tuvalin üzerine"}, (d, i) -> {
                    if (i == 0) {
                        addCanvas();
                        page.bg = null;
                    }
                    putLook(look);
                })
                .setNegativeButton("İptal", null).show();
    }

    /** The open canvas becomes this design (one undo step). */
    void replaceLook(Page look) { putLook(look); }

    private void putLook(Page look) {
        page.snapshot();
        page.w = look.w;
        page.h = look.h;
        page.bg = look.bg == null ? null : look.bg.clone();
        page.layers.clear();
        for (Layer l : look.layers) page.layers.add(l.copy());
        drop();
    }

    java.util.List<String> savedLooks() {
        ArrayList<String> names = new ArrayList<>();
        String[] all = new java.io.File(getFilesDir(), "looks").list();
        if (all != null) names.addAll(java.util.Arrays.asList(all));
        java.util.Collections.sort(names);
        return names;
    }

    Page loadLook(String name) {
        ArrayList<Page> p = Store.load(this, "looks/" + name);
        return p.isEmpty() ? null : p.get(0);
    }

    void saveLook() {
        String name = "Tasarım " + (savedLooks().size() + 1);
        ArrayList<Page> one = new ArrayList<>();
        one.add(page);
        Store.save(this, one, "looks/" + name);
        toast(name + " kaydedildi");
    }

    // ---------- projects, files and canvas size ----------

    ArrayList<Page> allPages() { return pages; }

    /** Opens other canvases; if there is work on screen, asks whether to keep it open beside them. */
    void openPages(ArrayList<Page> next) {
        boolean work = false;
        for (Page p : pages) work |= !p.layers.isEmpty();
        if (!work) {
            replacePages(next);
            return;
        }
        new Ask(this).setTitle("Açık çalışman var. Proje nasıl açılsın?")
                .setItems(new String[]{"Yeni tuvalde aç (açık çalışma kalsın)", "Açık çalışmayı kapat ve aç"}, (d, i) -> {
                    if (i == 0) {
                        int first = pages.size();
                        pages.addAll(next);
                        show(pages.get(first));
                        toast("Tuval " + (first + 1) + " olarak açıldı");
                    } else {
                        Library.keep(this, "Otomatik yedek");
                        toast("Açık çalışma \"Otomatik yedek\" adıyla Projelerim'e kaydedildi");
                        replacePages(next);
                    }
                })
                .setNegativeButton("İptal", null).show();
    }

    void saveNow() { Store.save(this, pages); }

    void replacePages(ArrayList<Page> next) {
        pages.clear();
        pages.addAll(next);
        show(pages.get(0));
    }

    void openFile() {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 20);
    }

    void backup() {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, "DesignLab_yedek_" + System.currentTimeMillis() + ".zip");
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/DesignLab");
        Store.save(this, pages);
        try (OutputStream out = getContentResolver().openOutputStream(
                getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v))) {
            Design.backup(this, out);
            toast("Yedek Download/DesignLab klasörüne kaydedildi");
        } catch (Exception e) {
            toast("Yedeklenemedi");
        }
    }

    void restoreBackup() {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 21);
    }

    private void fileChosen(int request, Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (request == 21) {
                int n = Design.restore(this, in);
                toast(n > 0 ? n + " proje geri yüklendi: Projelerim'e bak" : "Bu dosyada proje bulunamadı");
                return;
            }
            String named = "";
            try (android.database.Cursor q = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (q != null && q.moveToFirst() && q.getString(0) != null) named = q.getString(0).toLowerCase(java.util.Locale.ROOT);
            } catch (Exception ignored) {}
            if (named.endsWith(".plp")) {
                Plp.Result made = Plp.read(in);
                ArrayList<Page> one = new ArrayList<>();
                one.add(made.page);
                openPages(one);
                toast(made.skipped == 0 ? "PixelLab projesi açıldı" : "PixelLab projesi açıldı, " + made.skipped + " öğe aktarılamadı");
                return;
            }
            java.io.BufferedInputStream b = new java.io.BufferedInputStream(in);
            b.mark(4);
            int first = b.read(), second = b.read();
            b.reset();
            if (first == '8' && second == 'B') {
                Psd.File f = Psd.read(b);
                Page p = new Page();
                float k = Math.min(1, 2048f / Math.max(f.w, f.h));
                float unit = 1080f / Math.max(f.w, f.h);
                p.w = Math.round(f.w * unit);
                p.h = Math.round(f.h * unit);
                p.bg = null;
                for (Psd.Part part : f.parts) {
                    Layer l = new Layer();
                    Bitmap full = Bitmap.createBitmap(part.argb, part.w, part.h, Bitmap.Config.ARGB_8888);
                    l.image = k < 1 ? Bitmap.createScaledBitmap(full, Math.max(1, Math.round(part.w * k)), Math.max(1, Math.round(part.h * k)), true) : full;
                    l.w = part.w * unit;
                    l.h = part.h * unit;
                    l.cx = (part.left + part.w / 2f) * unit;
                    l.cy = (part.top + part.h / 2f) * unit;
                    l.opacity = Math.round(part.opacity / 2.55f);
                    l.visible = part.visible;
                    l.blend = part.blend;
                    p.layers.add(l);
                }
                ArrayList<Page> one = new ArrayList<>();
                one.add(p);
                openPages(one);
            } else openPages(Design.unpack(this, b));
        } catch (Exception | OutOfMemoryError e) {
            toast(e instanceof java.io.IOException && e.getMessage() != null ? e.getMessage() : "Dosya açılamadı");
        }
    }

    private static final String[] SIZE_NAMES = {"Kare 1080×1080", "Gönderi 1080×1350", "Hikâye 1080×1920", "Kapak / video 1920×1080",
            "Logo 1024×1024", "Özel boyut…", "Kağıt boyutu…"};
    private static final int[][] SIZES = {{1080, 1080}, {1080, 1350}, {1080, 1920}, {1920, 1080}, {1024, 1024}};

    /** A new canvas of a chosen size, or the open one resized with its content. */
    void chooseSize(boolean fresh) {
        new Ask(this).setTitle(fresh ? "Yeni tuval" : "Tuval boyutu")
                .setItems(SIZE_NAMES, (d, i) -> {
                    if (i < SIZES.length) { sized(fresh, SIZES[i][0], SIZES[i][1]); return; }
                    if (i == SIZES.length + 1) { PaperScreen.open(this); return; }
                    Library.ask(this, "Genişlik x yükseklik (ör. 1200x800)", page.w + "x" + page.h, t -> {
                        String[] p = t.toLowerCase(java.util.Locale.ROOT).split("[x×* ]+");
                        try {
                            int w = Integer.parseInt(p[0].trim()), h = Integer.parseInt(p[1].trim());
                            if (w < 64 || h < 64 || w > 4096 || h > 4096) toast("64 ile 4096 arasında olmalı");
                            else sized(fresh, w, h);
                        } catch (RuntimeException e) {
                            toast("Örnek: 1200x800");
                        }
                    });
                }).show();
    }

    private void sized(boolean fresh, int w, int h) {
        if (fresh) {
            Page p = new Page();
            p.w = w;
            p.h = h;
            pages.add(p);
            show(p);
            return;
        }
        page.snapshot();
        float k = Math.min(w / (float) page.w, h / (float) page.h);
        for (Layer l : page.layers) {
            boolean covers = l.w >= page.w - 1 && l.h >= page.h - 1;      // a background picture keeps covering
            float grow = covers ? Math.max(w / l.w, h / l.h) : k;
            l.cx = w / 2f + (l.cx - page.w / 2f) * k;
            l.cy = h / 2f + (l.cy - page.h / 2f) * k;
            l.w *= grow;
            l.h *= grow;
        }
        page.w = w;
        page.h = h;
        drop();
    }

    private void groupDialog() {
        if (page.layers.size() < 2) { toast("En az iki katman gerekli"); return; }
        ArrayList<Layer> list = new ArrayList<>(page.layers);
        java.util.Collections.reverse(list);
        String[] names = new String[list.size()];
        boolean[] on = new boolean[list.size()];
        for (int i = 0; i < names.length; i++) {
            Layer l = list.get(i);
            names[i] = (l.image != null ? "Resim" : l.shape.equals("text") ? l.text : "Şekil") + " " + (names.length - i)
                    + (l.group != 0 ? "  (grup " + l.group + ")" : "");
            on[i] = l == editor.selected;
        }
        new Ask(this).setTitle("Birlikte hareket edecek katmanlar")
                .setMultiChoiceItems(names, on, (d, i, c) -> on[i] = c)
                .setPositiveButton("Grupla", (d, i) -> group(list, on, true))
                .setNeutralButton("Grubu çöz", (d, i) -> group(list, on, false))
                .setNegativeButton("İptal", null).show();
    }

    private void group(java.util.List<Layer> list, boolean[] on, boolean join) {
        page.snapshot();
        int number = 0;
        if (join) {
            for (Layer l : page.layers) number = Math.max(number, l.group);
            number++;
        }
        for (int i = 0; i < on.length; i++) if (on[i]) list.get(i).group = number;
        redraw();
        toast(join ? "Gruplandı: birini sürükleyince hepsi gelir" : "Grup çözüldü");
    }

    /** The person chooses where the picture comes from. */
    private void gallery(int request) {
        String[] names = {"Galeri", "Dosya yöneticisi", "Diğer uygulamalar"};
        new Ask(this).setTitle("Resim nereden seçilsin?").setItems(names, (d, i) -> {
            Intent any = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            final boolean several = request == 5 || request == 33;
            if (request >= 4) any.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, several);
            Intent from;
            if (i == 0) {
                from = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                from.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
            } else if (i == 1) {
                from = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            } else from = Intent.createChooser(any, "Resim seç");
            if (several) {                              // several at once
                from.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                if (i == 0 && android.os.Build.VERSION.SDK_INT >= 33)
                    from = new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                            .putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 50);
            }
            try {
                startActivityForResult(from, request);
            } catch (android.content.ActivityNotFoundException none) {
                startActivityForResult(any, request);
            }
        }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == 40) {
            if (editor == null) new Handler(getMainLooper()).postDelayed(() -> { if (!isDestroyed()) taken(result == RESULT_OK); }, 2500);
            else taken(result == RESULT_OK);
            return;
        }
        if (result != RESULT_OK || data == null) return;
        if (editor == null) {   // the phone closed us while the file picker was open: wait for the screen to be built
            new Handler(getMainLooper()).postDelayed(() -> { if (!isDestroyed()) onActivityResult(request, result, data); }, 1500);
            return;
        }
        if (request == 91) {
            AiLive.heard(this, data);
            return;
        }
        if (request == 31) {
            Consumer<Uri> done = fileWaiting;
            fileWaiting = null;
            if (done != null && data.getData() != null) done.accept(data.getData());
            return;
        }
        if (request == 33) {
            Consumer<java.util.List<Uri>> done = urisWaiting;
            urisWaiting = null;
            ArrayList<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null)
                for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
            else if (data.getData() != null) uris.add(data.getData());
            if (done != null && !uris.isEmpty()) done.accept(uris);
            return;
        }
        if (request == 32) {
            if (data.getData() != null && Home.set(this, data.getData())) {
                toast("DesignLab klasörü hazır");
                syncHome(true);
            } else toast("Klasör kullanılamadı, başka bir yer dene");
            return;
        }
        if (request == 30) {                                  // a text file for a tool, such as a .cube table
            if (data.getData() != null && textWaiting != null)
                try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                    java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                    byte[] part = new byte[65536];
                    for (int n; (n = in.read(part)) > 0 && all.size() < 12_000_000; ) all.write(part, 0, n);
                    textWaiting.accept(all.toString("UTF-8"));
                } catch (Exception e) {
                    toast("Dosya okunamadı");
                }
            return;
        }
        if (request >= 20) { if (data.getData() != null) fileChosen(request, data.getData()); return; }
        if (request == 6 || request == 7) { fontsChosen(request, data); return; }
        if (request >= 4) { deliver(data, request == 5 ? 60 : 1); return; }
        if (data.getData() == null) return;
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), data.getData()),
                    (dec, info, src) -> {
                        dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                        if (big > 2048) dec.setTargetSampleSize((big + 2047) / 2048);
                    });
            if (request == 1 || request == 2 && target != null) {
                Layer into = target;
                CropScreen.open(this, b, cut -> {
                    if (request == 2) replaceImage(into, cut);
                    else if (!frames().isEmpty()) offerScreen(cut);
                    else addImage(cut, 800);
                });
            }
            else if (request == 3 && target != null) {
                if (target.image == null) rasterize(target);
                Bitmap shape = target.image;
                Bitmap out = shape.copy(Bitmap.Config.ARGB_8888, true);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
                new Canvas(out).drawBitmap(b, null, new Rect(0, 0, out.getWidth(), out.getHeight()), p);
                replaceImage(target, out);
            }
        } catch (Exception e) {
            toast(T.t("Could not open the picture"));
        }
    }

    // ---------- small view helpers ----------

    private int dp(int v) { return Math.round(v * d); }
    void toast(String s) { Toast.makeText(this, T.t(s), Toast.LENGTH_SHORT).show(); }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setGravity(Gravity.CENTER_VERTICAL); v.setBaselineAligned(false); return v; }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(T.t(s));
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
        g.setStroke(dp(1), Theme.tint(0xFFC3C9BC));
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
        if (Theme.night) i.setColorFilter(Ui.INK);
        return i;
    }

    private ImageView circle(String name, View.OnClickListener l) {
        ImageView i = icon(name);
        i.setPadding(dp(10), dp(10), dp(10), dp(10));
        i.setBackground(outline(Theme.tint(0xFFE4E8DE), 24));
        i.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMargins(dp(3), 0, dp(3), 0);
        i.setLayoutParams(lp);
        return i;
    }

    private ImageView small(LinearLayout parent, String name, View.OnClickListener l) {
        if (parent.getChildCount() > 0) parent.addView(Ui.divider(this));
        ImageView i = icon(name);
        i.setPadding(0, dp(11), 0, dp(11));
        i.setOnClickListener(l);
        parent.addView(i, new LinearLayout.LayoutParams(0, -1, 1));
        return i;
    }

    // ---------- text, stickers, shared by the tool screens ----------

    void editText(Layer old) {
        TextUi.editor(this, old, t -> {
            if (old == null) { addText(t); return; }
            page.snapshot();
            refit(old, () -> {
                old.text = t;
                if (old.wrap == 0) old.wrap = WRAP;
            });
            float fits = Math.min(1, Math.min(page.w * .96f / old.w, page.h * .96f / old.h));
            old.w *= fits;                       // longer words must not run off the canvas
            old.h *= fits;
            old.cx = Math.max(old.w / 2, Math.min(page.w - old.w / 2, old.cx));
            old.cy = Math.max(old.h / 2, Math.min(page.h - old.h / 2, old.cy));
            editor.selected = old;
            refresh();
            redraw();
        }, side -> {
            page.snapshot();
            refit(old, () -> {
                old.justify = side < 0;
                if (side >= 0) old.align = side;
            });
            redraw();
        }, () -> { if (editor.selected != null) fontPanel(editor.selected); });
    }

    private void buildTextHead() {
        textHead = row();
        textHead.setPadding(dp(12), dp(8), dp(12), dp(8));
        textHead.addView(headButton("‹", TextUi.PAPER, TextUi.INK, 26, this::drop), dp(46), dp(46));
        LinearLayout names = column();
        names.addView(text("Yazı katmanı", 15));
        names.addView(text("", 12));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
        np.leftMargin = dp(10);
        textHead.addView(names, np);
        String[] icons = {"undo", "redo"};
        for (int i = 0; i < 2; i++) {
            final boolean back = i == 0;
            ImageView b = icon(icons[i]);
            b.setPadding(dp(12), dp(12), dp(12), dp(12));
            b.setBackground(round(TextUi.PAPER, 14));
            b.setOnClickListener(v -> {                     // the same layer stays chosen
                int at = page.layers.indexOf(editor.selected);
                panel.removeAllViews();
                if (back) page.undo();
                else page.redo();
                editor.selected = at >= 0 && at < page.layers.size() ? page.layers.get(at) : null;
                refresh();
                redraw();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(46), dp(46));
            p.rightMargin = dp(8);
            textHead.addView(b, p);
        }
        textHead.addView(headButton("Bitti", TextUi.DEEP, Ui.ON, 14, this::drop), -2, dp(46));
        textHead.setVisibility(View.GONE);
    }

    private TextView headButton(String label, int back, int ink, int size, Runnable run) {
        TextView t = text(label, size);
        t.setTextColor(ink);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), 0, dp(16), 0);
        t.setBackground(round(back, 14));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    /** The small dark bar over the canvas while lettering. */
    /** The canvas makes room for the bar while it is there. */
    private void showGridBar(boolean show) {
        if (show) GridUi.fill(gridBar, page.w, page.h, editor::invalidate);
        gridBar.setVisibility(show ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) editor.getLayoutParams();
        int room = show ? dp(52) : 0;
        if (p.bottomMargin != room) {
            p.bottomMargin = room;
            editor.setLayoutParams(p);
        }
    }

    /** The little menu that waits above the chosen layer once it has come to rest. */
    private void buildQuick() {
        quick = row();
        quick.setBackground(outline(BAR, 26));
        quick.setPadding(dp(6), dp(3), dp(6), dp(3));
        quick.setElevation(dp(6));
        quick.setVisibility(View.GONE);
        stage.addView(quick, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
        editor.getViewTreeObserver().addOnPreDrawListener(() -> { placeQuick(); return true; });
    }

    private String quickShown = "";

    private void placeQuick() {
        android.graphics.RectF at = panel.getChildCount() == 0 && !stickers && side.getVisibility() != View.VISIBLE ? editor.resting() : null;
        if (at == null) {
            if (quick.getVisibility() != View.GONE) quick.setVisibility(View.GONE);
            return;
        }
        Layer l = editor.selected;
        String kind = l.locked ? "locked" : "free";
        if (!kind.equals(quickShown)) {
            quickShown = kind;
            quick.removeAllViews();
            if (l.locked) quickButton("unlock", () -> { editor.selected.locked = false; redraw(); });
            else {
                quickButton("copy", () -> { Layer n = editor.selected.copy(); n.cx += 40; n.cy += 40; insert(n); });
                quickButton("edit", () -> {
                    Layer now = editor.selected;
                    if (now.image != null) ImageTools.filters(this, now);
                    else if (now.shape.equals("text")) editText(now);
                    else shapePanel();
                });
                quickButton("lock", () -> { editor.selected.locked = true; redraw(); });
                quickButton("trash", this::remove);
            }
            quickButton("more", this::quickMenu);
        }
        if (quick.getVisibility() != View.VISIBLE) quick.setVisibility(View.VISIBLE);
        quick.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int wide = quick.getMeasuredWidth(), tall = quick.getMeasuredHeight();
        float x = Math.max(dp(4), Math.min(stage.getWidth() - wide - dp(4), at.centerX() - wide / 2f));
        float y = at.top - tall - dp(14);                       // above it; below the turning handle if there is no room
        if (y < dp(4)) y = Math.min(stage.getHeight() - tall - dp(4), at.bottom + dp(46));
        if (quick.getTranslationX() != x) quick.setTranslationX(x);
        if (quick.getTranslationY() != y) quick.setTranslationY(y);
    }

    private void quickButton(String name, Runnable run) {
        ImageView v = icon(name);
        v.setPadding(dp(11), dp(11), dp(11), dp(11));
        if (name.equals("trash")) v.setColorFilter(0xFFE8938A);
        v.setOnClickListener(x -> { if (editor.selected != null) run.run(); });
        quick.addView(v, dp(44), dp(44));
    }

    /** Everything else that can be done with the chosen layer, as a list. */
    private void quickMenu() {
        Layer l = editor.selected;
        if (l == null) return;
        LinearLayout card = column();
        card.setPadding(dp(8), 0, dp(8), 0);
        ScrollView sv = new ScrollView(this);
        sv.addView(card);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        FrameLayout box = new FrameLayout(this);               // the list scrolls inside the rounded card, never past it
        box.setBackground(round(BAR, 24));
        box.setClipToOutline(true);
        box.setPadding(0, dp(8), 0, dp(8));
        box.addView(sv);
        android.widget.PopupWindow popup = new android.widget.PopupWindow(box, dp(250), Math.min(dp(440), stage.getHeight() + dp(120)), true);
        popup.setElevation(dp(8));
        boolean picture = l.image != null;
        menuLine(card, popup, "copy", "Kopyala", () -> { clipboard = l.copy(); toast("Kopyalandı"); refresh(); });
        if (!l.locked) {
            menuLine(card, popup, "scissors", "Kes", () -> { clipboard = l.copy(); remove(); });
            menuLine(card, popup, "multi", "Daha fazla seç", () -> startMulti(l));
            menuLine(card, popup, "canvases", "Çoğalt", () -> { Layer n = l.copy(); n.cx += 40; n.cy += 40; insert(n); });
            if (picture || !l.shape.equals("text")) menuLine(card, popup, "image", "Arka plan yap", () -> asBackground(l));
            menuLine(card, popup, "pathfx", "Yol efektleri", () -> PathFx.open(this, l));
            menuLine(card, popup, "fold", "Katlama", () -> foldPanel(l));
            if (!picture) menuLine(card, popup, "swapfill", "Dolgu / kontur değiştir", () -> swapFill(l));
            menuLine(card, popup, "blend", "Karıştırma", () -> Workshop.steps(this, l));
            menuLine(card, popup, "envelope", "Zarf", () -> envelopePanel(l));
            menuLine(card, popup, "liquid", "Sıvı birleştirme", () -> Workshop.liquid(this, l));
            menuLine(card, popup, "cutfold", "Kes ve katla", () -> Workshop.cutFold(this, l));
            menuLine(card, popup, "papercut", "Kâğıt kesme", () -> PaperCut.open(this, l));
            menuLine(card, popup, "colormesh", "Renk geçişi ağı", () -> ColorMesh.open(this, l));
            menuLine(card, popup, "cutfill", "Şekil oluşturucu / Bıçak", () -> Workshop.builder(this, l));
            menuLine(card, popup, "mockup", "Maket", () -> Workshop.mockup(this, l));
            menuLine(card, popup, "play", "Canlandır", () -> animPanel(l));
        }
        menuLine(card, popup, "export", "PNG olarak kaydet", () -> savePiece(l));
        if (!l.locked) {
            menuLine(card, popup, "front", "Öne getir", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(l); redraw(); });
            menuLine(card, popup, "back", "Arkaya gönder", () -> { page.snapshot(); page.layers.remove(l); page.layers.add(floor(page), l); redraw(); });
            menuLine(card, popup, "relpos", "Göreli konum", () -> alignPanel(l));
            menuLine(card, popup, "rotate", "Döndür", () -> { open("Döndür"); slider("Açı", 0, 360, (int) l.angle, v -> l.angle = v); });
        }
        popup.showAtLocation(stage, Gravity.CENTER, 0, -dp(40));
    }

    private void menuLine(LinearLayout into, android.widget.PopupWindow popup, String mark, String label, Runnable run) {
        LinearLayout line = row();
        line.setPadding(dp(8), dp(6), dp(8), dp(6));
        ImageView i = icon(mark);
        i.setPadding(dp(7), dp(7), dp(7), dp(7));
        i.setBackground(round(LIGHT, 12));
        line.addView(i, dp(32), dp(32));
        TextView name = text(label, 14);
        name.setPadding(dp(14), 0, 0, 0);
        line.addView(name);
        line.setOnClickListener(v -> {
            popup.dismiss();
            if (page.layers.contains(editor.selected)) run.run();
        });
        into.addView(line);
    }

    /** The layer grown to cover the canvas and sent behind everything. */
    private void asBackground(Layer l) {
        page.snapshot();
        float k = Math.max(page.w / Math.max(1, l.w), page.h / Math.max(1, l.h));
        l.w *= k;
        l.h *= k;
        l.angle = 0;
        l.cx = page.w / 2f;
        l.cy = page.h / 2f;
        page.layers.remove(l);
        page.layers.add(floor(page), l);
        drop();
    }

    /** Only this layer, on a clear ground. */
    private void savePiece(Layer l) {
        float k = Math.min(3, 2000f / Math.max(1, Math.max(l.w, l.h)));
        int w = Math.max(1, Math.round(l.w * k * 1.3f)), h = Math.max(1, Math.round(l.h * k * 1.3f));
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(b);
        c.translate(w / 2f, h / 2f);
        c.scale(k, k);
        Layer flat = l.copy();
        flat.cx = 0;
        flat.cy = 0;
        flat.angle = 0;
        Render.layer(c, flat, k);
        Export.put(this, "DesignLab-" + System.currentTimeMillis() + ".png", "image/png",
                out -> b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out));
    }

    float textSize(Layer l) { return 100 * Math.max(1, l.h - l.padT - l.padB) / textHeight(l); }

    void refreshCanvas() { redraw(); }

    /** A new layer directly below another. */
    void putUnder(Layer above, Layer l) {
        page.snapshot();
        page.layers.add(Math.max(0, page.layers.indexOf(above)), l);
        editor.selected = l;
        panel.removeAllViews();
        refresh();
        redraw();
    }

    /** Photo, then the words, then the cut-out subject again, and an outline of the words on top of all. */
    void stackText(Layer photo, Bitmap cut, String words) {
        page.snapshot();
        Layer t = new Layer();
        t.shape = "text";
        t.text = words;
        t.font = "sans-serif-condensed";
        t.fill = new int[]{0xFFFFFFFF};
        Render.fit(t, 100);
        float k = photo.w * .92f / t.w;
        t.w *= k;
        t.h *= k;
        t.cx = photo.cx;
        t.cy = photo.cy - photo.h * .12f;
        Layer subject = photo.copy();
        subject.image = cut;
        subject.shadow = false;
        subject.strokeWidth = 0;
        Layer line = t.copy();
        line.fill = new int[]{0x00FFFFFF};              // only the outline shows in front
        line.stroke = new int[]{0xFFFFFFFF};
        line.strokeWidth = 3;
        int at = page.layers.indexOf(photo) + 1;
        page.layers.add(at, t);
        page.layers.add(at + 1, subject);
        page.layers.add(at + 2, line);
        editor.selected = t;
        panel.removeAllViews();
        refresh();
        redraw();
        toast("Yazıyı taşırsan çerçeve katmanını da aynı yere getir; istemezsen Katmanlar'dan sil");
    }

    /** Result of a selection: a new piece above the layer, a new picture for it, or a replacement for it. */
    void useSelection(Layer l, Layer added, Bitmap rest, Layer instead) {
        page.snapshot();
        int at = page.layers.indexOf(l);
        if (rest != null) l.image = rest;
        if (instead != null) page.layers.set(at, instead);
        if (added != null) page.layers.add(at + 1, added);
        editor.selected = added != null ? added : instead != null ? instead : l;
        panel.removeAllViews();
        refresh();
        redraw();
    }

    /** Every text that uses this font takes the new letters. */
    void updateFont(String name) {
        for (Page p : pages)
            for (Layer l : p.layers)
                if (l.shape.equals("text") && l.fontName.equals(name)) {
                    float size = textSize(l);
                    Glyphs.use(this, name, l);
                    Render.fit(l, size);
                }
        redraw();
    }

    /** One shape layer per letter; the text stays, hidden. */
    void lettersToShapes(Layer text) {
        float unit = textSize(text) / 100;
        Path whole = Render.textPath(text);
        RectF all = Glyphs.bounds(whole);
        Paint p = Render.textPaint(text);
        p.setTextAlign(Paint.Align.LEFT);
        org.json.JSONObject set = Glyphs.of(text.glyphs);
        ArrayList<Layer> made = new ArrayList<>();
        ArrayList<RectF> boxes = new ArrayList<>();
        RectF span = new RectF();
        String[] lines = Render.wrapped(text).split("\n", -1);
        int at = 0;
        float[] wide = new float[lines.length];
        float widest = 0;
        for (int i = 0; i < lines.length; i++) {
            wide[i] = p.measureText(lines[i]) + text.track * Math.max(0, lines[i].codePointCount(0, lines[i].length()) - 1);
            widest = Math.max(widest, wide[i]);
        }
        for (int i = 0; i < lines.length; i++) {
            float x = text.align == 1 ? -widest / 2 : text.align == 2 ? widest / 2 - wide[i] : -wide[i] / 2;
            for (int k = 0; k < lines[i].length(); ) {
                int n = Character.charCount(lines[i].codePointAt(k));
                String ch = lines[i].substring(k, k + n), key = Glyphs.key(set, at + k, ch);
                if (!ch.trim().isEmpty() && n == 1) {
                    String outline = key != null ? set.optString(key) : Shape2.write(Glyphs.trace(Render.textPaint(text), ch));
                    RectF box = Glyphs.bounds(Glyphs.path(Shape2.read(outline), 1 / Glyphs.UNIT));
                    box.offset(x, i * text.leading);
                    if (!box.isEmpty()) {
                        Layer l = text.copy();
                        l.shape = "letter";
                        l.outline = outline;
                        l.text = "";
                        made.add(l);
                        boxes.add(box);
                        if (made.size() == 1) span.set(box);
                        else span.union(box);
                    }
                }
                x += p.measureText(ch) + text.track;
                k += n;
            }
            at += lines[i].length() + 1;
        }
        if (made.isEmpty()) return;
        page.snapshot();
        float k = text.w / Math.max(1, all.width());
        double turn = Math.toRadians(text.angle);
        for (int i = 0; i < made.size(); i++) {
            Layer l = made.get(i);
            RectF b = boxes.get(i);
            float dx = (b.centerX() - span.centerX()) * k, dy = (b.centerY() - span.centerY()) * k;
            l.cx = text.cx + (float) (dx * Math.cos(turn) - dy * Math.sin(turn));
            l.cy = text.cy + (float) (dx * Math.sin(turn) + dy * Math.cos(turn));
            l.w = b.width() * k;
            l.h = b.height() * k;
            page.layers.add(l);
        }
        text.visible = false;
        drop();
    }

    private float textHeight(Layer l) {
        RectF r = new RectF();
        Render.textPath(l).computeBounds(r, true);
        return Math.max(1, r.height());
    }

    private static final int WRAP = 900;   // about twenty letters to a line

    /** Lays the words out again: same letter size, and any sideways stretch the user gave stays. */
    private void refit(Layer l, Runnable change) {
        RectF r = new RectF();
        Render.textPath(l).computeBounds(r, true);
        float size = textSize(l), stretch = Math.max(1, l.w - l.padL - l.padR) / Math.max(1, l.h - l.padT - l.padB) / Math.max(.001f, r.width() / Math.max(1, r.height()));
        change.run();
        Render.fit(l, size);
        if (Math.abs(stretch - 1) > .03f) l.w = (l.w - l.padL - l.padR) * stretch + l.padL + l.padR;
    }

    private void addText(String t) {
        Layer l = new Layer();
        l.shape = "text";
        l.text = t;
        l.fill = new int[]{GREEN};
        float scale = Math.min(page.w, page.h) / 1080f;          // the same share of any canvas
        l.wrap = WRAP;
        l.align = 1;
        Render.fit(l, 56 * scale);
        float k = Math.min(1, Math.min(page.w * .9f / l.w, page.h * .9f / l.h));   // never wider or taller than the canvas
        l.w *= k;
        l.h *= k;
        l.cx = page.w / 2f;
        l.cy = page.h / 2f;
        insert(l);
    }

    private void styleSheet(Layer l) {
        float size = textSize(l);
        StyleSheet.show(this, l, size, s -> {
            page.snapshot();
            refit(l, () -> StyleSheet.apply(l, s, size));
            closePanel();
            editor.invalidate();
        });
    }

    /** Movement of the chosen layer (and of its group), with a small live preview. */
    void animPanel(Layer l) {
        LinearLayout body = open("Canlandır");
        java.util.ArrayList<Layer> moving = new java.util.ArrayList<>();
        for (Layer o : page.layers) if (o == l || (l.group > 0 && o.group == l.group)) moving.add(o);
        android.widget.ImageView preview = new android.widget.ImageView(this);
        body.addView(preview, -1, dp(120));
        choices(body, Anim.NAMES, l.anim, i -> { for (Layer o : moving) o.anim = i; });
        slider("Hız", 1, 4, l.animSpeed, v -> { for (Layer o : moving) o.animSpeed = v; });
        TextView export = text("Çıkartma / video olarak kaydet  ›", 15);
        export.setGravity(android.view.Gravity.CENTER);
        export.setPadding(dp(12), dp(12), dp(12), dp(12));
        export.setBackground(round(LIGHT, 22));
        export.setOnClickListener(v -> AnimScreen.open(this));
        body.addView(export);
        float k = 360f / Math.max(page.w, page.h);
        int w = Math.max(1, Math.round(page.w * k)), h = Math.max(1, Math.round(page.h * k));
        Page shown = page;
        preview.post(new Runnable() {
            @Override public void run() {
                if (!preview.isAttachedToWindow()) return;
                float t = System.currentTimeMillis() % 3000 / 3000f;
                preview.setImageBitmap(Anim.frame(shown, t, 3, w, h, false));
                preview.postDelayed(this, 60);
            }
        });
    }

    private void textPanel() {
        Layer l = editor.selected;
        LinearLayout body = open("Text");
        glowControls(l);
        TextView gallery = text("Yazı stilleri galerisi  ›", 15);
        gallery.setGravity(android.view.Gravity.CENTER);
        gallery.setPadding(dp(12), dp(12), dp(12), dp(12));
        gallery.setBackground(round(LIGHT, 22));
        gallery.setOnClickListener(v -> styleSheet(l));
        body.addView(gallery);
        body.addView(text("Hizalama", 13));
        choices(body, new String[]{"Orta", "Sol", "Sağ"}, l.align, i -> {
            refit(l, () -> l.align = i);
            editor.invalidate();
        });
        int[][] spacing = {{-10, 60}, {70, 220}, {-50, 50}};
        String[] spacingNames = {"Harf aralığı", "Satır aralığı", "Eğme"};
        int[] now = {l.track, l.leading, l.slant};
        for (int k = 0; k < 3; k++) {
            final int which = k;
            body.addView(Ui.slider(this, spacingNames[k], spacing[k][0], spacing[k][1], now[k], v -> {
                refit(l, () -> {
                    if (which == 0) l.track = v;
                    else if (which == 1) l.leading = v;
                    else l.slant = v;
                });
                editor.invalidate();
            }));
        }
        body.addView(Ui.slider(this, "Satır genişliği", 300, 2400, l.wrap == 0 ? 2400 : l.wrap, v -> {
            refit(l, () -> l.wrap = v);
            editor.invalidate();
        }));
        body.addView(text("Yazı şekli", 13));
        choices(body, Warp.NAMES, l.warp, i -> {
            float size = textSize(l);
            l.warp = i;
            Render.fit(l, size);
            editor.invalidate();
        });
        body.addView(Ui.slider(this, "Bükme", -100, 100, l.bend, v -> {
            float size = textSize(l);
            l.bend = v;
            Render.fit(l, size);
            editor.invalidate();
        }));
        choices(body, new String[]{"Yazı tipi seç"}, -1, i -> fontPanel(l));
        Switch mirror = new Switch(this);
        mirror.setText("Yansıma");
        mirror.setChecked(l.reflection);
        mirror.setOnCheckedChangeListener((v, c) -> { l.reflection = c; editor.invalidate(); });
        body.addView(mirror);
        slider("3D Depth", 0, 60, l.depth, v -> l.depth = v);
        swatches("Fill", l.fill, true, c -> l.fill = c);
        slider("Stroke Width", 0, 30, l.strokeWidth, v -> l.strokeWidth = v);
        swatches("Stroke Color", l.stroke, true, c -> l.stroke = c);
    }

    private void quotes() {
        QuoteSheet.open(this, this::addText);
    }

    /** The repair screen on the chosen picture, or else on the topmost one. */
    private void restorePhoto() {
        Layer l = editor.selected != null && editor.selected.image != null ? editor.selected : null;
        for (int i = page.layers.size() - 1; l == null && i >= 0; i--)
            if (page.layers.get(i).image != null && page.layers.get(i).visible) l = page.layers.get(i);
        RestoreStudio.open(this, l);
    }

    void addImage(Bitmap b, float longest) {
        Layer l = new Layer();
        l.image = b;
        float k = longest / Math.max(b.getWidth(), b.getHeight());
        l.w = b.getWidth() * k;
        l.h = b.getHeight() * k;
        insert(l);
    }

    /** For edited copies of the same picture: the layer keeps its size even if the copy has fewer pixels. */
    void replaceKeepingSize(Layer l, Bitmap b) {
        float w = l.w, h = l.h;
        replaceImage(l, b);
        l.w = w;
        l.h = h;
        redraw();
    }

    /** New picture and new size in one undo step. */
    void replaceSized(Layer l, Bitmap b, float w, float h) {
        page.snapshot();
        l.image = b;
        l.w = w;
        l.h = h;
        redraw();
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

    void rasterize(Layer l) {
        Layer copy = l.copy();
        int pad = l.strokeWidth + l.depth + 4;
        Bitmap b = Bitmap.createBitmap((int) l.w + pad * 2, (int) l.h + pad * 2, Bitmap.Config.ARGB_8888);
        copy.cx = b.getWidth() / 2f;
        copy.cy = b.getHeight() / 2f;
        copy.angle = 0;
        copy.shadow = false;
        copy.reflection = false;
        copy.opacity = 100;
        copy.blend = "Normal";
        Render.layer(new Canvas(b), copy, 1);
        page.snapshot();
        l.image = b;
        l.w = b.getWidth();
        l.h = b.getHeight();
        l.depth = 0;
        l.strokeWidth = 0;
        l.inner = 0;
        l.bevel = 0;
        l.reflection = false;
        panel.removeAllViews();
        refresh();
    }

    /** Picture tools also work on shapes and text: the layer is turned into a picture first. */
    private void onPicture(Layer l, String icon, String label, Consumer<Layer> action) {
        tool(icon, label, () -> {
            if (l.image == null) rasterize(l);
            action.accept(l);
        });
    }

    private void depthBlur(Layer l) {
        Bitmap original = l.image;
        Ai.subject(this, original, cut -> {
            Bitmap out = Fx.blur(original, 30).copy(Bitmap.Config.ARGB_8888, true);
            new Canvas(out).drawBitmap(cut, null, new Rect(0, 0, out.getWidth(), out.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG));
            replaceImage(l, out);
        }, () -> toast("Depth Blur needs the AI model"));
    }

    private void readText(Bitmap b) {
        Ai.readText(this, b, found -> {
            if (found.trim().isEmpty()) toast("No text found");
            else addText(found);
        });
    }

    private Bitmap tinted(Bitmap src, int[] colors) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(src, 0, 0, null);
        Paint p = new Paint();
        p.setColor(colors[0]);
        if (colors.length > 1)
            p.setShader(Render.shader(colors, new RectF(0, 0, src.getWidth(), src.getHeight())));
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        c.drawRect(0, 0, src.getWidth(), src.getHeight(), p);
        return out;
    }

    private void positionPanel(Layer l) {
        open("Position");
        slider("X", 0, page.w, (int) l.cx, v -> l.cx = v);
        slider("Y", 0, page.h, (int) l.cy, v -> l.cy = v);
    }

    private int nudge = 1;                        // step in canvas pixels, remembered

    /** Moves the layer by an exact number of pixels; holding an arrow keeps it moving. */
    private void nudgePanel(Layer l) {
        if (l.locked) { toast("Katman kilitli"); return; }
        LinearLayout body = open("Hassas Taşı");
        TextView where = text("", 13);
        where.setGravity(Gravity.CENTER);
        Runnable show = () -> where.setText("X: " + Math.round(l.cx) + "   Y: " + Math.round(l.cy));
        slider("Adım (px)", 1, 50, nudge, v -> nudge = v);
        LinearLayout arrows = row();
        arrows.setGravity(Gravity.CENTER);
        String[] icons = {"go_left", "go_right", "go_up", "go_down"};
        int[][] ways = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int i = 0; i < 4; i++) {
            final int[] way = ways[i];
            Runnable step = () -> {
                l.cx += way[0] * nudge;
                l.cy += way[1] * nudge;
                if (l.group != 0)                        // grouped layers go along
                    for (Layer other : page.layers)
                        if (other != l && other.group == l.group && !other.locked) {
                            other.cx += way[0] * nudge;
                            other.cy += way[1] * nudge;
                        }
                editor.invalidate();
                show.run();
            };
            ImageView arrow = Ui.round(this, icons[i], 56, Ui.CHIP, v -> step.run());
            Runnable repeat = new Runnable() {
                public void run() {
                    if (!arrow.isPressed() || !arrow.isAttachedToWindow()) return;
                    step.run();
                    arrow.postDelayed(this, 60);
                }
            };
            arrow.setOnLongClickListener(v -> { repeat.run(); return true; });
            arrows.addView(arrow);
            ((LinearLayout.LayoutParams) arrow.getLayoutParams()).setMargins(dp(8), dp(6), dp(8), dp(4));
        }
        body.addView(arrows);
        body.addView(where, new LinearLayout.LayoutParams(-1, -2));
        show.run();
    }

    private int nudgeStep = 1;

    /** Where the layer sits on the canvas: nine anchors, centring, edge margin and fine steps. */
    private void alignPanel(Layer l) {
        if (l.locked) { toast("Katman kilitli"); return; }
        LinearLayout body = open("Konumlandır");
        int[] at = {-1, -1};                                  // column and row of the chosen anchor, -1 = left alone
        int[] margin = {Math.round(Math.min(page.w, page.h) * .04f)};
        View[] cells = new View[9];
        TextView where = text("", 12);
        where.setGravity(Gravity.CENTER);
        double turn = Math.toRadians(l.angle);
        float cos = (float) Math.abs(Math.cos(turn)), sin = (float) Math.abs(Math.sin(turn));
        float halfW = (l.w * cos + l.h * sin) / 2, halfH = (l.w * sin + l.h * cos) / 2;   // as seen, when turned
        Runnable show = () -> {
            where.setText("X " + Math.round(l.cx - halfW) + " px      Y " + Math.round(l.cy - halfH) + " px");
            for (int i = 0; i < 9; i++) {
                boolean on = i % 3 == at[0] && i / 3 == at[1];
                cells[i].setBackground(round(on ? Ui.GREEN : Ui.CHIP, 12));
                ((FrameLayout) cells[i]).getChildAt(0).setBackground(round(on ? Ui.BAR : Ui.INK, 2));
            }
            editor.invalidate();
        };
        Runnable place = () -> {
            float ox = l.cx, oy = l.cy, m = margin[0];
            if (at[0] >= 0) l.cx = at[0] == 0 ? m + halfW : at[0] == 1 ? page.w / 2f : page.w - m - halfW;
            if (at[1] >= 0) l.cy = at[1] == 0 ? m + halfH : at[1] == 1 ? page.h / 2f : page.h - m - halfH;
            follow(l, l.cx - ox, l.cy - oy);
            show.run();
        };

        LinearLayout main = row();
        LinearLayout pad = column();
        pad.setPadding(dp(5), dp(5), dp(5), dp(5));
        pad.setBackground(round(Ui.LIGHT, 18));
        LinearLayout line = null;
        for (int i = 0; i < 9; i++) {
            if (i % 3 == 0) { line = row(); pad.addView(line); }
            final int col = i % 3, rows = i / 3;
            FrameLayout cell = new FrameLayout(this);
            View block = new View(this);
            cell.addView(block, new FrameLayout.LayoutParams(dp(11), dp(8),
                    (rows == 0 ? Gravity.TOP : rows == 1 ? Gravity.CENTER_VERTICAL : Gravity.BOTTOM)
                            | (col == 0 ? Gravity.LEFT : col == 1 ? Gravity.CENTER_HORIZONTAL : Gravity.RIGHT)));
            cell.setPadding(dp(5), dp(5), dp(5), dp(5));
            cell.setOnClickListener(v -> { at[0] = col; at[1] = rows; place.run(); });
            cells[i] = cell;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(38));
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            line.addView(cell, lp);
        }
        main.addView(pad, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout side = column();
        String[][] centres = {{"format-horizontal-align-center", "Yatay ortala"}, {"format-vertical-align-center", "Dikey ortala"}, {"crosshairs", "Tam ortala"}};
        for (int i = 0; i < 3; i++) {
            final int which = i;
            LinearLayout r = row();
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(10), 0, dp(6), 0);
            r.setBackground(outline(Ui.BAR, 13));
            r.addView(Icons.view(this, centres[i][0], Ui.GREEN), dp(20), dp(20));
            TextView t = text(centres[i][1], 12);
            t.setPadding(dp(8), 0, 0, 0);
            r.addView(t);
            r.setOnClickListener(v -> {
                if (which != 1) at[0] = 1;
                if (which != 0) at[1] = 1;
                place.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
            if (i > 0) lp.topMargin = dp(6);
            side.addView(r, lp);
        }
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -1, 1);
        sp.leftMargin = dp(10);
        main.addView(side, sp);
        body.addView(main, new LinearLayout.LayoutParams(-1, dp(136)));

        body.addView(Ui.slider(this, "Kenar boşluğu", 0, Math.max(40, Math.min(page.w, page.h) / 4), margin[0], v -> {
            margin[0] = v;
            editor.guide = v;
            place.run();
        }));
        editor.guide = margin[0];

        LinearLayout steps = row();
        String[] arrows = {"←", "↑", "↓", "→"};
        int[][] by = {{-1, 0}, {0, -1}, {0, 1}, {1, 0}};
        for (int i = 0; i < 5; i++) {
            final int n = i;
            TextView t = text(i < 4 ? arrows[i] : nudgeStep + " px", i < 4 ? 17 : 12);
            t.setGravity(Gravity.CENTER);
            t.setBackground(round(i < 4 ? Ui.CHIP : Ui.LIGHT, 12));
            if (i == 4) t.setTextColor(Ui.GREEN);
            t.setOnClickListener(v -> {
                if (n == 4) {
                    nudgeStep = nudgeStep == 1 ? 10 : 1;
                    t.setText(nudgeStep + " px");
                    return;
                }
                float dx = by[n][0] * nudgeStep, dy = by[n][1] * nudgeStep;
                at[by[n][0] != 0 ? 0 : 1] = -1;
                l.cx += dx;
                l.cy += dy;
                follow(l, dx, dy);
                show.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1);
            if (i > 0) lp.leftMargin = dp(6);
            steps.addView(t, lp);
        }
        body.addView(steps);
        body.addView(where, new LinearLayout.LayoutParams(-1, -2));
        show.run();
    }

    /** The rest of a group moves with the layer that was placed. */
    private void follow(Layer l, float dx, float dy) {
        if (l.group != 0)
            for (Layer o : page.layers) if (o != l && o.group == l.group && !o.locked) { o.cx += dx; o.cy += dy; }
    }

    private boolean keepRatio = true;

    /** Width and height as a share of the canvas; with the ratio kept, one moves the other. */
    private void sizePanel(Layer l) {
        if (l.locked) { toast("Katman kilitli"); return; }
        LinearLayout body = open("Boyut");
        float[] ratio = {l.h / Math.max(1, l.w)};
        Switch keep = new Switch(this);
        keep.setText("Oranı koru");
        keep.setChecked(keepRatio);
        keep.setPadding(dp(4), 0, dp(4), dp(4));
        keep.setOnCheckedChangeListener((b, on) -> { keepRatio = on; ratio[0] = l.h / Math.max(1, l.w); });
        body.addView(keep, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout[] bars = new LinearLayout[2];
        for (int axis = 0; axis < 2; axis++) {
            final int side = axis;
            float share = side == 0 ? l.w * 100 / page.w : l.h * 100 / page.h;
            bars[side] = Ui.slider(this, side == 0 ? "Genişlik %" : "Yükseklik %", 1, 300, Math.round(share), v -> {
                float w = l.w, h = l.h;
                if (side == 0) {
                    w = v * page.w / 100f;
                    if (keepRatio) h = w * ratio[0];
                } else {
                    h = v * page.h / 100f;
                    if (keepRatio) w = h / Math.max(.001f, ratio[0]);
                }
                resizeLayer(l, w, h);
                if (keepRatio) {
                    float other = side == 0 ? l.h * 100 / page.h : l.w * 100 / page.w;
                    ((IntConsumer) bars[1 - side].getTag()).accept(Math.round(other));
                }
                editor.invalidate();
            });
            body.addView(bars[side]);
        }
    }

    /** Resizes a layer; grouped layers scale with it around its centre. */
    private void resizeLayer(Layer l, float w, float h) {
        float fx = w / Math.max(1, l.w), fy = h / Math.max(1, l.h);
        if (l.group != 0)
            for (Layer other : page.layers)
                if (other != l && other.group == l.group && !other.locked) {
                    other.cx = l.cx + (other.cx - l.cx) * fx;
                    other.cy = l.cy + (other.cy - l.cy) * fy;
                    other.w *= fx;
                    other.h *= fy;
                }
        l.w = w;
        l.h = h;
    }

    private void bevelPanel(Layer l) {
        LinearLayout body = open("Bevel & Emboss");
        String[] names = {"Off", "Soft emboss", "Sharp emboss", "Puffy", "Deep stamp"};
        int[][] values = {{0, 135}, {18, 135}, {8, 135}, {60, 120}, {24, 315}};
        HorizontalScrollView hs = new HorizontalScrollView(this);
        LinearLayout r = row();
        for (int i = 0; i < names.length; i++) {
            final int[] v = values[i];
            r.addView(pill(names[i], false, () -> { l.bevel = v[0]; l.light = v[1]; editor.invalidate(); }));
        }
        hs.addView(r);
        body.addView(hs);
        slider("Size", 0, 90, l.bevel, v -> l.bevel = v);
        slider("Light angle", 0, 360, l.light, v -> l.light = v);
    }

    void blendDialog(Layer l) {
        String[] names = {"Normal", "Multiply", "Screen", "Overlay", "Darken", "Lighten", "Color Dodge", "Color Burn",
                "Hard Light", "Soft Light", "Difference", "Exclusion", "Hue", "Saturation", "Color", "Luminosity"};
        new Ask(this).setTitle("Karışım Modu").setItems(T.all(names), (d, i) -> {
            page.snapshot();
            String mode = i == 0 ? "Normal" : names[i].toUpperCase(java.util.Locale.US).replace(' ', '_');
            l.blend = mode;
            redraw();
        }).show();
    }

    private void flatten() {
        if (page.layers.isEmpty()) return;
        Bitmap all = Render.bitmap(page, 2160);
        page.snapshot();
        page.layers.clear();
        page.bg = null;
        Layer n = new Layer();
        n.image = all;
        n.w = page.w;
        n.h = page.h;
        n.cx = page.w / 2f;
        n.cy = page.h / 2f;
        page.layers.add(n);
        drop();
    }

    private Layer target;

    void pickReplace(Layer l) {
        if (!l.device.isEmpty()) { pickScreens(l); return; }
        target = l;
        gallery(2);
    }

    private void pickTexture(Layer l) {
        target = l;
        gallery(3);
    }

    @Override protected void onStop() {
        super.onStop();
        Settings.stopped();
        if (Settings.box(this).getBoolean("autosave", true) && !pages.isEmpty()) Store.save(this, pages);
        Autosaves.keep(this, pages);
    }

    private final Handler clock = new Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (editor != null) Autosaves.keep(MainActivity.this, pages);
            clock.postDelayed(this, 60_000);
        }
    };

    private Uri incoming;                 // a project tapped elsewhere, waiting for the editor

    private Uri opened(Intent i) {
        boolean again = i == null || (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
        return again || !Intent.ACTION_VIEW.equals(i.getAction()) ? null : i.getData();
    }

    private void openIncoming() {
        Uri uri = incoming;
        if (uri == null || editor == null) return;
        incoming = null;
        fileChosen(20, uri);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        Uri uri = opened(i);
        if (uri == null) return;
        incoming = uri;
        openIncoming();                   // during the opening animation it waits for its end
    }

    @Override protected void onResume() {
        super.onResume();
        clock.removeCallbacks(tick);
        clock.postDelayed(tick, 60_000);
    }

    @Override protected void onPause() {
        clock.removeCallbacks(tick);
        super.onPause();
    }
}
