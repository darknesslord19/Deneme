package app.darknes.designlab;

import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.*;
import android.text.Editable;
import android.text.InputType;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** Documents on real paper: written lines and pictures that flow over pages, printed or saved as PDF. */
final class DocScreen {
    private static final String[] PAPERS = {"A4", "A5", "A3", "Letter"};
    private static final int[][] POINTS = {{595, 842}, {420, 595}, {842, 1191}, {612, 792}};
    private static final String[] STYLES = {"Başlık", "Alt başlık", "Yazı", "Küçük"};
    private static final float[] SIZES = {24, 17, 12, 9.5f};
    private static final String[] FONTS = {"sans-serif", "serif", "monospace", "cursive"};
    private static final String[] FONT_NAMES = {"Düz", "Serif", "Daktilo", "El yazısı"};

    private static final class Block {
        boolean picture;
        String text = "", file = "";
        int style = 2, align = 0, font = 0, width = 100;
        boolean bold;
    }

    private final MainActivity a;
    private final Dialog dialog;
    private final LinearLayout sheet;
    private final ArrayList<Block> blocks = new ArrayList<>();
    private final File dir;
    private String name;
    private int paper, lying, ruling, margin = 20, numbers;
    private int ownW, ownH;
    private String own = "";

    /** A new document on a paper chosen on the paper screen; sizes in points. */
    static void open(MainActivity a, String paperName, int w, int h, int margin) {
        File root = new File(a.getFilesDir(), "docs");
        root.mkdirs();
        DocScreen d = new DocScreen(a, new File(root, "d" + System.currentTimeMillis()));
        d.own = paperName;
        d.ownW = Math.min(w, h);
        d.ownH = Math.max(w, h);
        d.lying = w > h ? 1 : 0;
        d.paper = PAPERS.length;
        d.margin = margin;
        d.save();
    }
    private Block current;

    static void open(MainActivity a) {
        File root = new File(a.getFilesDir(), "docs");
        root.mkdirs();
        File[] all = root.listFiles(File::isDirectory);
        if (all == null || all.length == 0) { new DocScreen(a, new File(root, "d" + System.currentTimeMillis())); return; }
        java.util.Arrays.sort(all, (x, y) -> Long.compare(new File(y, "doc.json").lastModified(), new File(x, "doc.json").lastModified()));
        String[] names = new String[all.length + 1];
        names[0] = "＋  Yeni belge";
        for (int i = 0; i < all.length; i++) names[i + 1] = title(all[i]);
        new Ask(a).setTitle("Belgeler").setItems(names, (d, k) ->
                new DocScreen(a, k == 0 ? new File(root, "d" + System.currentTimeMillis()) : all[k - 1])).show();
    }

    private static String title(File dir) {
        try {
            return new JSONObject(new String(Files.readAllBytes(new File(dir, "doc.json").toPath()), StandardCharsets.UTF_8)).optString("name", "Belge");
        } catch (Exception e) {
            return "Belge";
        }
    }

    private DocScreen(MainActivity a, File dir) {
        this.a = a;
        this.dir = dir;
        dir.mkdirs();
        name = "Belge " + new java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.US).format(new java.util.Date());
        load();
        if (blocks.isEmpty()) {
            Block head = new Block();
            head.style = 0;
            head.bold = true;
            blocks.add(head);
            blocks.add(new Block());
        }
        dialog = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout head = Ui.row(a);
        head.setPadding(dp(12), dp(10), dp(12), dp(10));
        head.setBackground(Ui.sheet(a, true));
        head.addView(pill("‹", () -> dialog.dismiss()), dp(40), dp(40));
        TextView t = Ui.text(a, "Belge", 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(12), 0, 0, 0);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(pill("Önizle", this::preview), dp(78), dp(40));
        View print = pill("Yazdır / PDF", this::out);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(112), dp(40));
        pp.leftMargin = dp(8);
        head.addView(print, pp);
        root.addView(head);

        ScrollView sv = new ScrollView(a);
        sheet = Ui.column(a);
        sheet.setPadding(dp(16), dp(16), dp(16), dp(40));
        sv.addView(sheet);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1);
        sp.setMargins(dp(10), dp(10), dp(10), dp(6));
        sv.setBackground(Ui.round(a, Ui.CARD, 14));
        root.addView(sv, sp);

        LinearLayout tools = Ui.row(a);
        tools.setPadding(dp(8), dp(6), dp(8), dp(8));
        tool(tools, "＋ Satır", () -> add(new Block()));
        tool(tools, "＋ Resim", this::addPicture);
        tool(tools, "Stil", () -> choose("Yazı stili", STYLES, k -> { current.style = k; current.bold = k < 2; }));
        tool(tools, "Kalın", () -> change(b -> b.bold = !b.bold));
        tool(tools, "Hizala", () -> change(b -> b.align = (b.align + 1) % 3));
        tool(tools, "Yazı tipi", () -> choose("Yazı tipi", FONT_NAMES, k -> current.font = k));
        tool(tools, "Resim boyu", () -> {
            if (current == null || !current.picture) { a.toast("Önce bir resme dokun"); return; }
            choose("Resim genişliği", new String[]{"%25", "%50", "%75", "%100"}, k -> current.width = 25 * (k + 1));
        });
        tool(tools, "▲", () -> move(-1));
        tool(tools, "▼", () -> move(1));
        tool(tools, "Sil", () -> change(b -> { blocks.remove(b); current = null; }));
        tool(tools, "Sayfa", this::pageSetup);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setBackgroundColor(Ui.BAR);
        hs.addView(tools);
        root.addView(hs);

        dialog.setContentView(root);
        dialog.setOnDismissListener(d -> save());
        Window w = dialog.getWindow();
        w.setStatusBarColor(Ui.BAR);
        w.setNavigationBarColor(Ui.BAR);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        fill();
        Press.watch(w);
        Press.show(dialog);
    }

    private View pill(String s, Runnable run) {
        TextView t = Ui.text(a, s, 14);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(a, Ui.LIGHT, 20));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private void tool(LinearLayout row, String s, Runnable run) {
        TextView t = Ui.text(a, s, 13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), 0, dp(14), 0);
        t.setBackground(Ui.round(a, Ui.CHIP, 20));
        t.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(40));
        p.rightMargin = dp(6);
        row.addView(t, p);
    }

    private void change(Consumer<Block> how) {
        if (current == null) { a.toast("Önce bir satıra dokun"); return; }
        how.accept(current);
        fill();
    }

    private void choose(String title, String[] names, java.util.function.IntConsumer pick) {
        if (current == null) { a.toast("Önce bir satıra dokun"); return; }
        new Ask(a).setTitle(title).setItems(names, (d, k) -> { pick.accept(k); fill(); }).show();
    }

    private void add(Block b) {
        int at = current == null ? blocks.size() : blocks.indexOf(current) + 1;
        blocks.add(at, b);
        current = b;
        fill();
    }

    private void addPicture() {
        a.pickPictures(false, list -> {
            if (list.isEmpty()) return;
            Block b = new Block();
            b.picture = true;
            b.align = 1;
            b.width = 75;
            b.file = "p" + System.currentTimeMillis() + ".png";
            try (OutputStream out = new FileOutputStream(new File(dir, b.file))) {
                Fx.fitInside(list.get(0), 1800).compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                a.toast("Resim eklenemedi");
                return;
            }
            add(b);
        });
    }

    private void move(int by) {
        if (current == null) { a.toast("Önce bir satıra dokun"); return; }
        int i = blocks.indexOf(current), j = i + by;
        if (j < 0 || j >= blocks.size()) return;
        java.util.Collections.swap(blocks, i, j);
        fill();
    }

    private void pageSetup() {
        String[] names = {"Kağıt: " + (paper == PAPERS.length ? own : PAPERS[paper]), lying == 0 ? "Yön: Dikey" : "Yön: Yatay",
                "Zemin: " + new String[]{"Düz", "Çizgili", "Kareli"}[ruling], "Kenar boşluğu: " + margin + " mm",
                numbers == 1 ? "Sayfa numarası: Var" : "Sayfa numarası: Yok", "Adını değiştir", "Bu belgeyi sil"};
        new Ask(a).setTitle("Sayfa").setItems(names, (d, k) -> {
            if (k == 0) paper = (paper + 1) % (PAPERS.length + (ownW > 0 ? 1 : 0));
            else if (k == 1) lying = 1 - lying;
            else if (k == 2) ruling = (ruling + 1) % 3;
            else if (k == 3) margin = margin >= 30 ? 10 : margin + 5;
            else if (k == 4) numbers = 1 - numbers;
            else if (k == 5) { rename(); return; }
            else {
                new Ask(a).setMessage("Belge silinsin mi?").setNegativeButton("Vazgeç", null)
                        .setPositiveButton("Sil", (x, y) -> { dialog.setOnDismissListener(null); dialog.dismiss(); Design.delete(dir); }).show();
                return;
            }
            pageSetup();
        }).show();
    }

    private void rename() {
        EditText f = new EditText(a);
        f.setText(name);
        new Ask(a).setTitle("Belge adı").setView(f).setNegativeButton("Vazgeç", null)
                .setPositiveButton("Tamam", (d, w) -> name = f.getText().toString().trim()).show();
    }

    private Typeface face(Block b) { return Typeface.create(FONTS[b.font], b.bold ? Typeface.BOLD : Typeface.NORMAL); }

    /** The blocks as editable lines on the screen. */
    private void fill() {
        sheet.removeAllViews();
        for (Block b : blocks) {
            if (b.picture) {
                ImageView v = new ImageView(a);
                v.setAdjustViewBounds(true);
                v.setImageBitmap(picture(b, 900));
                v.setBackground(b == current ? Ui.border(a, 0, 6) : null);
                v.setPadding(dp(4), dp(4), dp(4), dp(4));
                v.setOnClickListener(x -> { current = b; fill(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                        Math.round((a.getResources().getDisplayMetrics().widthPixels - dp(52)) * b.width / 100f), -2);
                p.gravity = b.align == 0 ? Gravity.START : b.align == 1 ? Gravity.CENTER_HORIZONTAL : Gravity.END;
                sheet.addView(v, p);
                continue;
            }
            EditText f = new EditText(a);
            f.setText(b.text);
            f.setHint(STYLES[b.style]);
            f.setTextSize(SIZES[b.style] * 1.25f);
            f.setTypeface(face(b));
            f.setTextColor(0xFF1B1B1B);
            f.setBackground(null);
            f.setPadding(dp(2), dp(4), dp(2), dp(4));
            f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            f.setGravity(b.align == 0 ? Gravity.START : b.align == 1 ? Gravity.CENTER_HORIZONTAL : Gravity.END);
            f.setOnFocusChangeListener((v, has) -> { if (has) current = b; });
            f.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
                public void onTextChanged(CharSequence s, int x, int y, int z) {}
                public void afterTextChanged(Editable e) { b.text = e.toString(); }
            });
            sheet.addView(f, -1, -2);
            if (b == current) f.post(() -> { f.requestFocus(); f.setSelection(f.length()); });
        }
    }

    private Bitmap picture(Block b, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        String path = new File(dir, b.file).getPath();
        BitmapFactory.decodeFile(path, o);
        o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / max);
        o.inJustDecodeBounds = false;
        Bitmap made = BitmapFactory.decodeFile(path, o);
        return made != null ? made : Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
    }

    // ---------- pages ----------

    private int[] size() {
        int[] p = paper == PAPERS.length ? new int[]{ownW, ownH} : POINTS[paper];
        return lying == 0 ? p : new int[]{p[1], p[0]};
    }

    /** Lays the blocks over as many pages as they need. */
    private List<Consumer<Canvas>> pages() {
        int[] size = size();
        float edge = Print.mm(margin), wide = size[0] - 2 * edge, bottom = size[1] - edge;
        List<List<Consumer<Canvas>>> pages = new ArrayList<>();
        pages.add(new ArrayList<>());
        float y = edge;
        for (Block b : blocks) {
            if (b.picture) {
                Bitmap bit = picture(b, 2400);
                float w = wide * b.width / 100, h = w * bit.getHeight() / bit.getWidth();
                if (h > bottom - edge) { w *= (bottom - edge) / h; h = bottom - edge; }
                if (y + h > bottom + .5f) { pages.add(new ArrayList<>()); y = edge; }
                float x = edge + (b.align == 0 ? 0 : b.align == 1 ? (wide - w) / 2 : wide - w);
                RectF to = new RectF(x, y, x + w, y + h);
                pages.get(pages.size() - 1).add(c -> c.drawBitmap(bit, null, to, new Paint(Paint.FILTER_BITMAP_FLAG)));
                y += h + 10;
                continue;
            }
            TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            paint.setTextSize(SIZES[b.style]);
            paint.setTypeface(face(b));
            paint.setColor(0xFF1B1B1B);
            // the layout works in tenths of a point so that line breaks stay exact
            paint.setTextSize(SIZES[b.style] * 10);
            StaticLayout layout = StaticLayout.Builder.obtain(b.text, 0, b.text.length(), paint, Math.round(wide * 10))
                    .setAlignment(b.align == 0 ? Layout.Alignment.ALIGN_NORMAL : b.align == 1 ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_OPPOSITE)
                    .setLineSpacing(0, 1.15f).build();
            for (int i = 0; i < layout.getLineCount(); i++) {
                float top = layout.getLineTop(i) / 10f, tall = (layout.getLineBottom(i) - layout.getLineTop(i)) / 10f;
                if (y + tall > bottom + .5f) { pages.add(new ArrayList<>()); y = edge; }
                float at = y, from = top;
                int first = layout.getLineTop(i), last = layout.getLineBottom(i);
                pages.get(pages.size() - 1).add(c -> {
                    c.save();
                    c.translate(edge, at - from);
                    c.scale(.1f, .1f);
                    c.clipRect(0, first, wide * 10, last);
                    layout.draw(c);
                    c.restore();
                });
                y += tall;
            }
            y += b.style < 2 ? 8 : 3;
        }
        List<Consumer<Canvas>> out = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            List<Consumer<Canvas>> ops = pages.get(i);
            int number = i + 1;
            out.add(c -> {
                c.drawColor(Color.WHITE);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xFFD5DCE4);
                p.setStrokeWidth(.6f);
                if (ruling > 0) for (float line = edge + 20; line <= bottom; line += 20) c.drawLine(edge, line, edge + wide, line, p);
                if (ruling == 2) for (float x = edge; x <= edge + wide + .5f; x += 20) c.drawLine(x, edge, x, edge + (float) Math.floor((bottom - edge) / 20) * 20, p);
                for (Consumer<Canvas> op : ops) op.accept(c);
                if (numbers == 1) {
                    p.setColor(0xFF666666);
                    p.setTextSize(9);
                    p.setTextAlign(Paint.Align.CENTER);
                    c.drawText(String.valueOf(number), size[0] / 2f, size[1] - edge / 2, p);
                }
            });
        }
        return out;
    }

    private void preview() {
        LinearLayout list = Ui.column(a);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        list.setBackgroundColor(0xFF8A8D91);
        int[] size = size();
        List<Consumer<Canvas>> pages = pages();
        float k = 900f / size[0];
        for (int i = 0; i < Math.min(12, pages.size()); i++) {
            Bitmap b = Bitmap.createBitmap(900, Math.round(size[1] * k), Bitmap.Config.RGB_565);
            Canvas c = new Canvas(b);
            c.scale(k, k);
            pages.get(i).accept(c);
            ImageView v = new ImageView(a);
            v.setImageBitmap(b);
            v.setAdjustViewBounds(true);
            v.setPadding(0, 0, 0, dp(10));
            list.addView(v, -1, -2);
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        new Ask(a).setTitle(pages.size() + " sayfa").setView(sv).setPositiveButton("Kapat", null).show();
    }

    private void out() {
        save();
        new Ask(a).setTitle(name).setItems(new String[]{"Yazıcıya gönder", "PDF olarak kaydet"}, (d, k) -> {
            int[] s = size();
            if (k == 0) Print.send(a, name, pages(), s[0], s[1]);
            else Print.save(a, name, pages(), s[0], s[1]);
        }).show();
    }

    // ---------- files ----------

    private void save() {
        try {
            JSONObject o = new JSONObject().put("name", name).put("paper", paper).put("lying", lying).put("ruling", ruling)
                    .put("margin", margin).put("numbers", numbers).put("own", own).put("ownW", ownW).put("ownH", ownH);
            JSONArray list = new JSONArray();
            for (Block b : blocks)
                list.put(new JSONObject().put("picture", b.picture).put("text", b.text).put("file", b.file).put("style", b.style)
                        .put("align", b.align).put("font", b.font).put("width", b.width).put("bold", b.bold));
            o.put("blocks", list);
            Files.write(new File(dir, "doc.json").toPath(), o.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            a.toast("Belge kaydedilemedi");
        }
    }

    private void load() {
        File f = new File(dir, "doc.json");
        if (!f.exists()) return;
        try {
            JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            name = o.optString("name", name);
            own = o.optString("own");
            ownW = o.optInt("ownW");
            ownH = o.optInt("ownH");
            paper = Math.min(PAPERS.length - (ownW > 0 ? 0 : 1), o.optInt("paper"));
            lying = o.optInt("lying");
            ruling = o.optInt("ruling");
            margin = o.optInt("margin", 20);
            numbers = o.optInt("numbers");
            JSONArray list = o.getJSONArray("blocks");
            for (int i = 0; i < list.length(); i++) {
                JSONObject j = list.getJSONObject(i);
                Block b = new Block();
                b.picture = j.optBoolean("picture");
                b.text = j.optString("text");
                b.file = new File(j.optString("file")).getName();
                b.style = Math.max(0, Math.min(3, j.optInt("style", 2)));
                b.align = j.optInt("align");
                b.font = Math.max(0, Math.min(3, j.optInt("font")));
                b.width = j.optInt("width", 100);
                b.bold = j.optBoolean("bold");
                blocks.add(b);
            }
        } catch (Exception e) {
            a.toast("Belge okunamadı");
        }
    }

    private int dp(int v) { return Ui.dp(a, v); }
}
