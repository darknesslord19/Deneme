package app.darknes.designlab;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;

/** The QR studio: a fixed preview, one panel per matter, and the saved codes. */
final class QrScreen {
    private static final String[] KINDS = {"Bağlantı", "Yazı", "E-posta", "SMS", "Kişi", "Konum", "Telefon", "WiFi"};
    private static final String[][] FIELDS = {{"Adres"}, {"Yazı"}, {"E-posta", "Konu"}, {"Telefon", "Mesaj"},
            {"Ad", "Telefon", "E-posta"}, {"Enlem", "Boylam"}, {"Telefon"}, {"Ağ adı", "Şifre"}};
    private static final String[] ICONS = {"link", "text", "mail", "send", "contact", "pin", "phone", "wifi"};
    private static final String[] TABS = {"İçerik", "Renk", "Arka plan", "Desen", "Gözler", "Logo", "Yazı"};
    private static final String[] TAB_ICONS = {"link", "palette", "image", "shape-outline", "eye", "star", "format-text"};

    private final MainActivity a;
    private final Screen s;
    private final QrArt.Look look = new QrArt.Look();
    private final String[][] typed = new String[KINDS.length][3];
    private final ExecutorService checker = Executors.newSingleThreadExecutor();
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private final LinearLayout tabs, create, panel, bar, saved;
    private final ScrollView panelScroll, savedScroll;
    private final BoardView preview;
    private final TextView status;
    private Bitmap code = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    private int kind, tab, page, eyeColour;
    private boolean ready;
    private int turn;

    static void open(MainActivity a) { new QrScreen(a); }

    private QrScreen(MainActivity a) {
        this.a = a;
        for (String[] t : typed) Arrays.fill(t, "");
        s = new Screen(a, "qr", "QR Oluşturucu");
        s.noDone();
        s.fullList();
        LinearLayout root = s.column();
        tabs = s.row();
        tabs.setBackground(s.round(Ui.BAR, 24));
        tabs.setPadding(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.setMargins(s.dp(16), s.dp(8), s.dp(16), s.dp(8));
        root.addView(tabs, tp);

        create = s.column();
        root.addView(create, new LinearLayout.LayoutParams(-1, 0, 1));
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        int side = Math.min(dm.widthPixels - s.dp(90), (int) (dm.heightPixels * .34f));
        preview = new BoardView(a, code);
        preview.margin = .94f;
        preview.setBackground(Ui.border(a, Color.WHITE, 24));
        preview.setClipToOutline(true);
        preview.setEnabled(false);
        LinearLayout.LayoutParams square = new LinearLayout.LayoutParams(side, side);
        square.gravity = Gravity.CENTER_HORIZONTAL;
        create.addView(preview, square);
        status = s.text("", 11);
        status.setGravity(Gravity.CENTER);
        status.setPadding(s.dp(12), s.dp(5), s.dp(12), s.dp(5));
        create.addView(status);
        panelScroll = new ScrollView(a);
        panel = s.column();
        panel.setPadding(s.dp(16), s.dp(4), s.dp(16), s.dp(12));
        panelScroll.addView(panel);
        create.addView(panelScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = s.row();
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(0, s.dp(5), 0, s.dp(3));
        create.addView(bar);
        LinearLayout foot = s.row();
        foot.setBackground(Ui.sheet(a, false));
        foot.setPadding(s.dp(14), s.dp(8), s.dp(14), s.dp(8));
        create.addView(foot);
        buttons(foot);

        savedScroll = new ScrollView(a);
        saved = s.column();
        saved.setPadding(s.dp(16), s.dp(8), s.dp(16), s.dp(16));
        savedScroll.addView(saved);
        root.addView(savedScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        s.work.addView(root);
        s.dialog.setOnDismissListener(x -> checker.shutdown());

        showPage(0);
        showBar();
        showPanel();
        update();
        s.show();
    }

    // ---------- frame of the screen ----------

    private void showPage(int which) {
        page = which;
        tabs.removeAllViews();
        String[] names = {"Oluştur", "Kayıtlılar"}, icons = {"qr", "folder"};
        for (int i = 0; i < 2; i++) {
            final int k = i;
            LinearLayout cell = s.row();
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(s.round(page == i ? Ui.GREEN : Color.TRANSPARENT, 20));
            ImageView mark = Ui.icon(a, icons[i]);
            if (page == i) mark.setColorFilter(Color.WHITE);
            cell.addView(mark, s.dp(20), s.dp(20));
            TextView t = s.text(names[i], 14);
            t.setPadding(s.dp(8), 0, 0, 0);
            if (page == i) t.setTextColor(Color.WHITE);
            cell.addView(t);
            cell.setOnClickListener(v -> showPage(k));
            tabs.addView(cell, new LinearLayout.LayoutParams(0, s.dp(36), 1));
        }
        create.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
        savedScroll.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        if (page == 1) showSaved();
    }

    private void showBar() {
        bar.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ShapeIcon mark = new ShapeIcon(TAB_ICONS[i], tab == i ? Ui.GREEN : Ui.INK);
            FrameLayout pill = new FrameLayout(a);
            pill.setBackground(s.round(tab == i ? Ui.LIGHT : Color.TRANSPARENT, 14));
            pill.addView(mark, new FrameLayout.LayoutParams(s.dp(20), s.dp(20), Gravity.CENTER));
            cell.addView(pill, s.dp(42), s.dp(28));
            TextView t = s.text(TABS[i], 10);
            t.setSingleLine();
            t.setGravity(Gravity.CENTER);
            if (tab == i) t.setTextColor(Ui.GREEN);
            cell.addView(t);
            cell.setOnClickListener(v -> { tab = k; showBar(); showPanel(); panelScroll.scrollTo(0, 0); });
            bar.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }

    /** An icon out of the bundled set, by name. */
    private final class ShapeIcon extends View {
        private final String data;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ShapeIcon(String name, int colour) {
            super(a);
            data = app.darknes.designlab.Icons.get(a, name);
            p.setColor(colour);
        }
        @Override protected void onDraw(Canvas c) {
            if (data != null) app.darknes.designlab.Icons.draw(c, data, 0, 0, Math.min(getWidth(), getHeight()), p);
        }
    }

    private void buttons(LinearLayout foot) {
        Runnable fill = () -> Toast.makeText(a, T.t("Fill in the content first"), Toast.LENGTH_SHORT).show();
        foot.addView(Ui.round(a, "share", 44, Ui.CHIP, v -> {
            if (!ready) { fill.run(); return; }
            Uri uri = save(a, code);
            if (uri != null) a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Paylaş"));
        }));
        TextView keep = s.button("Save", false, () -> {
            if (!ready) { fill.run(); return; }
            try (OutputStream out = new FileOutputStream(new File(folder(a), System.currentTimeMillis() + ".png"))) {
                code.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                Toast.makeText(a, T.t("Could not save"), Toast.LENGTH_SHORT).show();
                return;
            }
            save(a, code);
        });
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, s.dp(44), 1);
        kp.setMargins(s.dp(8), 0, s.dp(8), 0);
        foot.addView(keep, kp);
        TextView add = s.button("Add to design", true, () -> {
            if (!ready) { fill.run(); return; }
            a.addImage(code, 500);
            s.dialog.dismiss();
        });
        foot.addView(add, new LinearLayout.LayoutParams(0, s.dp(44), 1.5f));
    }

    private void showSaved() {
        saved.removeAllViews();
        File[] files = folder(a).listFiles();
        if (files == null || files.length == 0) {
            saved.addView(s.text("Henüz kaydedilmiş kod yok.", 13));
            return;
        }
        Arrays.sort(files, (x, y) -> y.getName().compareTo(x.getName()));
        for (File f : files) {
            Bitmap b = BitmapFactory.decodeFile(f.getPath());
            if (b == null) continue;
            LinearLayout row = s.row();
            row.setBackground(Ui.border(a, Color.WHITE, 18));
            row.setPadding(s.dp(10), s.dp(10), s.dp(10), s.dp(10));
            ImageView i = new ImageView(a);
            i.setImageBitmap(b);
            row.addView(i, s.dp(76), s.dp(76));
            row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
            row.addView(s.button("Add to design", true, () -> { a.addImage(b, 500); s.dialog.dismiss(); }));
            ImageView bin = Ui.round(a, "trash", 38, Ui.CHIP, v -> { f.delete(); showSaved(); });
            row.addView(bin);
            ((LinearLayout.LayoutParams) bin.getLayoutParams()).leftMargin = s.dp(8);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = s.dp(10);
            saved.addView(row, p);
        }
    }

    // ---------- the code ----------

    /** Draws the code again; the reading test follows on its own thread. */
    private void update() {
        String[] v = typed[kind];
        boolean any = false;
        for (String x : v) any |= !x.trim().isEmpty();
        String text = any ? content(kind, new String[]{v[0].trim(), v[1].trim(), v[2].trim()}) : "DesignLab";
        ready = false;
        try {
            QRCode q = Encoder.encode(text, ErrorCorrectionLevel.H,
                    Collections.singletonMap(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8"));
            code = QrArt.draw(a, q.getMatrix(), look);
            ready = any;
        } catch (Exception e) {
            status.setText(T.t("Too long for a QR code"));
            return;
        }
        preview.bitmap = code;
        preview.invalidate();
        int mine = ++turn;
        Bitmap test = code;
        if (checker.isShutdown()) return;
        checker.execute(() -> {
            if (mine != turn) return;
            boolean ok = QrArt.readable(test, text);
            ui.post(() -> {
                if (mine != turn) return;
                status.setText(ok ? (look.back == QrArt.CLEAR ? "✓ Okunabilir · saydam zemin, açık bir yere koy" : "✓ Okunabilir")
                        : "⚠ Okunamayabilir: rengi koyulaştır ya da sade bir şekil seç");
                status.setTextColor(ok ? Ui.GREEN : 0xFFC62828);
            });
        });
    }

    // ---------- panels ----------

    private void showPanel() {
        panel.removeAllViews();
        s.into = panel;
        if (tab == 0) contentPanel();
        else if (tab == 1) colourPanel();
        else if (tab == 2) backPanel();
        else if (tab == 3) {
            title("Kod deseni");
            grid(QrShapes.DOTS, 5, look.dots, i -> sample(0, i), i -> look.dots = i);
        } else if (tab == 4) {
            title("Göz çerçevesi");
            grid(QrShapes.FRAMES, 5, look.frame, i -> sample(1, i), i -> look.frame = i);
            title("Göz içi");
            grid(QrShapes.BALLS, 5, look.ball, i -> sample(2, i), i -> look.ball = i);
        } else if (tab == 5) logoPanel();
        else captionPanel();
    }

    private void title(String name) {
        TextView t = s.text(name, 13);
        t.setTextColor(Ui.GREEN);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, s.dp(8), 0, s.dp(6));
        panel.addView(t);
    }

    private void choice(String[] names, int selected, IntConsumer pick) {
        LinearLayout row = s.row();
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = s.button(names[i], false, () -> pick.accept(k));
            t.setPadding(s.dp(4), s.dp(7), s.dp(4), s.dp(7));
            if (i == selected) t.setBackground(s.round(Ui.LIGHT, 20));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.rightMargin = i < names.length - 1 ? s.dp(8) : 0;
            row.addView(t, p);
        }
        panel.addView(row);
    }

    private interface Art { Bitmap of(int index); }

    /** Tiles with a picture and a name; the chosen one is framed. */
    private void grid(String[] names, int columns, int selected, Art art, IntConsumer pick) {
        LinearLayout row = null;
        View[] tiles = new View[names.length];
        for (int i = 0; i < names.length; i++) {
            if (i % columns == 0) {
                row = s.row();
                panel.addView(row);
            }
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            ImageView picture = new ImageView(a);
            picture.setImageBitmap(art.of(i));
            picture.setPadding(s.dp(9), s.dp(9), s.dp(9), s.dp(9));
            picture.setBackground(tile(i == selected));
            tiles[i] = picture;
            cell.addView(picture, s.dp(54), s.dp(54));
            TextView t = s.text(names[i], 10);
            t.setSingleLine();
            t.setGravity(Gravity.CENTER);
            cell.addView(t);
            cell.setOnClickListener(v -> {
                for (int j = 0; j < tiles.length; j++) tiles[j].setBackground(tile(j == k));
                pick.accept(k);
                update();
            });
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        for (int i = names.length; i % columns != 0; i++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private android.graphics.drawable.Drawable tile(boolean on) {
        android.graphics.drawable.GradientDrawable g = s.round(on ? Ui.LIGHT : Color.WHITE, 13);
        g.setStroke(s.dp(on ? 2 : 1), on ? Ui.GREEN : Ui.LINE);
        return g;
    }

    /** A small picture of one shape. */
    private Bitmap sample(int what, int i) {
        Bitmap b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF1B2118);
        Path path = new Path();
        if (what == 0) {
            int[][] at = {{0, 0}, {1, 0}, {1, 1}, {2, 1}, {0, 2}, {2, 2}};
            for (int[] d : at) QrShapes.dot(QrArt.pen(path), i == 23 ? 10 : i, d[0] * 40, d[1] * 40, 40,
                    d[1] != 2 && d[0] == (d[1] == 0 ? 0 : 1), d[0] == 1 && d[1] == 0);
            if (i == 23) {
                path.reset();
                QrShapes.ngon(QrArt.pen(path), 44, 44, 44, 6, 30);
                QrShapes.ngon(QrArt.pen(path), 100, 60, 20, 6, 30);
                QrShapes.ngon(QrArt.pen(path), 20, 100, 20, 6, 30);
                QrShapes.ngon(QrArt.pen(path), 80, 100, 20, 6, 30);
            }
        } else if (what == 1) QrShapes.frame(QrArt.pen(path), i, 4, 4, 112, 0);
        else QrShapes.ball(QrArt.pen(path), i, 12, 12, 96, 0);
        c.drawPath(path, p);
        return b;
    }

    private void contentPanel() {
        title("İçerik türü");
        LinearLayout row = null;
        for (int i = 0; i < KINDS.length; i++) {
            if (i % 4 == 0) {
                row = s.row();
                panel.addView(row);
            }
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(0, s.dp(7), 0, s.dp(6));
            cell.setBackground(tile(kind == i));
            cell.addView(Ui.icon(a, ICONS[i]), s.dp(20), s.dp(20));
            TextView name = s.text(KINDS[i], 11);
            name.setGravity(Gravity.CENTER);
            cell.addView(name, -1, -2);
            cell.setOnClickListener(v -> { kind = k; showPanel(); update(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            row.addView(cell, p);
        }
        for (int i = 0; i < FIELDS[kind].length; i++) {
            final int k = i, of = kind;
            EditText e = field(FIELDS[kind][i], typed[kind][i]);
            e.addTextChangedListener(after(text -> { typed[of][k] = text; update(); }));
        }
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(a);
        e.setHint(T.t(hint));
        e.setText(value);
        e.setTextSize(15);
        e.setBackground(Ui.border(a, Color.TRANSPARENT, 22));
        e.setPadding(s.dp(18), s.dp(13), s.dp(18), s.dp(13));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = s.dp(8);
        panel.addView(e, p);
        return e;
    }

    private static TextWatcher after(java.util.function.Consumer<String> then) {
        return new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
            public void onTextChanged(CharSequence c, int x, int y, int z) {}
            public void afterTextChanged(Editable t) { then.accept(t.toString()); }
        };
    }

    private void colourPanel() {
        choice(new String[]{"Kod rengi", "Göz rengi"}, eyeColour, i -> { eyeColour = i; showPanel(); });
        if (eyeColour == 1) {
            TextView same = s.button(look.eye == null ? "✓ Kodla aynı renkte" : "Kodla aynı renge döndür", false, () -> {
                look.eye = null;
                showPanel();
                update();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = s.dp(8);
            panel.addView(same, p);
        }
        int[] now = eyeColour == 0 || look.eye == null ? look.code : look.eye;
        panel.addView(Ui.colors(a, now, true, c -> {
            if (eyeColour == 0) look.code = c;
            else look.eye = c;
            update();
        }));
    }

    private void backPanel() {
        choice(new String[]{"Saydam", "Renk / gradyan", "Resim"}, look.back, i -> {
            look.back = i;
            if (i == QrArt.PICTURE && look.picture == null) look.picture = Backdrop.scene(0, 960, 960);
            showPanel();
            update();
        });
        if (look.back == QrArt.COLOUR) panel.addView(Ui.colors(a, look.fill, true, c -> { look.fill = c; update(); }));
        if (look.back != QrArt.PICTURE) return;
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = s.row();
        for (int i = -1; i < Backdrop.SCENES.length; i++) {
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView picture = i < 0 ? Ui.icon(a, "image") : new ImageView(a);
            if (i >= 0) picture.setImageBitmap(Backdrop.scene(i, 140, 140));
            int pad = s.dp(i < 0 ? 17 : 3);
            picture.setPadding(pad, pad, pad, pad);
            picture.setBackground(s.round(Ui.CHIP, 12));
            cell.addView(picture, s.dp(62), s.dp(62));
            TextView name = s.text(i < 0 ? "Galeriden" : Backdrop.SCENES[i], 10);
            name.setSingleLine();
            name.setGravity(Gravity.CENTER);
            cell.addView(name, s.dp(68), -2);
            cell.setOnClickListener(v -> {
                if (k < 0) a.pickPictures(false, list -> {
                    if (list.isEmpty()) return;
                    look.picture = Fx.fitInside(list.get(0), 1400);
                    update();
                });
                else {
                    look.picture = Backdrop.scene(k, 960, 960);
                    update();
                }
            });
            row.addView(cell, s.dp(72), -2);
        }
        hs.addView(row);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = s.dp(10);
        panel.addView(hs, p);
        s.slider("Kodun altındaki beyaz zemin", 0, 100, look.plate, v -> { look.plate = v; update(); });
        s.slider("Resmi bulanıklaştır", 0, 40, look.blur, v -> { look.blur = v; update(); });
    }

    private void logoPanel() {
        title("Ortadaki simge");
        String[] names = new String[QrArt.FIRST_ICON + QrArt.LOGOS.length];
        String[] icons = {"Bağlantı", "WiFi", "Telefon", "E-posta", "Konum", "Sohbet", "Müzik", "Oynat", "Alışveriş", "Yıldız",
                "Kalp", "Kamera", "Web", "Kişi"};
        names[0] = "Yok";
        names[1] = "Uygulama";
        names[2] = "Galeriden";
        System.arraycopy(icons, 0, names, QrArt.FIRST_ICON, icons.length);
        grid(names, 5, look.logo, this::logoSample, i -> {
            look.logo = i;
            if (i == QrArt.OWN_LOGO) a.pickPictures(false, list -> {
                if (list.isEmpty()) return;
                look.ownLogo = Fx.fitInside(list.get(0), 500);
                update();
            });
        });
        s.slider("Simge boyutu", 0, 100, look.logoSize, v -> { look.logoSize = v; update(); });
    }

    private Bitmap logoSample(int i) {
        Bitmap b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (i == QrArt.APP_LOGO) {
            android.graphics.drawable.Drawable d = a.getDrawable(R.drawable.ic_launcher);
            d.setBounds(0, 0, 120, 120);
            d.draw(c);
            return b;
        }
        p.setColor(i >= QrArt.FIRST_ICON ? QrArt.LOGO_COLOURS[i - QrArt.FIRST_ICON] : Color.TRANSPARENT);
        c.drawRoundRect(0, 0, 120, 120, 30, 30, p);
        String data = Icons.get(a, i == 0 ? "cancel" : i == QrArt.OWN_LOGO ? "image-plus" : QrArt.LOGOS[i - QrArt.FIRST_ICON]);
        p.setColor(i >= QrArt.FIRST_ICON ? Color.WHITE : 0xFF1B2118);
        if (data != null) Icons.draw(c, data, 18, 18, 84, p);
        return b;
    }

    private void captionPanel() {
        title("Kodun altındaki yazı");
        field("Örnek: Beni tara", look.caption).addTextChangedListener(after(text -> { look.caption = text; update(); }));
        title("Yazı rengi");
        panel.addView(Ui.colors(a, new int[]{look.captionColour}, false, c -> { look.captionColour = c[0]; update(); }));
    }

    // ---------- files and text ----------

    private static File folder(MainActivity a) {
        File f = new File(a.getFilesDir(), "qr");
        f.mkdirs();
        return f;
    }

    private static String content(int kind, String[] v) {
        switch (kind) {
            case 2: return "mailto:" + v[0] + (v[1].isEmpty() ? "" : "?subject=" + Uri.encode(v[1]));
            case 3: return "SMSTO:" + v[0] + ":" + v[1];
            case 4: return "BEGIN:VCARD\nVERSION:3.0\nFN:" + v[0] + "\nTEL:" + v[1] + "\nEMAIL:" + v[2] + "\nEND:VCARD";
            case 5: return "geo:" + v[0] + "," + v[1];
            case 6: return "tel:" + v[0];
            case 7: return "WIFI:T:" + (v[1].isEmpty() ? "nopass" : "WPA") + ";S:" + escape(v[0]) + ";P:" + escape(v[1]) + ";;";
            default: return v[0];
        }
    }

    private static String escape(String s) { return s.replaceAll("([\\\\;,:\"])", "\\\\$1"); }

    private static Uri save(MainActivity a, Bitmap b) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "QR_" + System.currentTimeMillis() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DesignLab");
        Uri uri = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            Toast.makeText(a, T.t("Saved to Pictures/DesignLab"), Toast.LENGTH_SHORT).show();
            return uri;
        } catch (Exception e) {
            Toast.makeText(a, T.t("Could not save"), Toast.LENGTH_SHORT).show();
            return null;
        }
    }
}
