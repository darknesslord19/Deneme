package app.darknes.designlab;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;

final class QrScreen {
    private static final String[] KINDS = {"Link", "Text", "Email", "SMS", "Contact", "Location", "Phone", "WiFi"};
    private static final String[][] FIELDS = {{"Address"}, {"Text"}, {"Email", "Subject"}, {"Phone", "Message"},
            {"Name", "Phone", "Email"}, {"Latitude", "Longitude"}, {"Phone"}, {"Network name", "Password"}};

    private static final String[] ICONS = {"link", "text", "mail", "send", "contact", "pin", "phone", "wifi"};
    private static final String[] LOOKS = {"Green", "Black", "White"};

    static void open(MainActivity a) {
        Screen s = new Screen(a, "qr", "QR Generator");
        s.noDone();
        s.fullList();
        int[] kind = {0}, look = {0}, tab = {0};
        boolean[] ready = {false};
        Bitmap[] code = {Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)};
        String[] last = {""};

        LinearLayout page = s.column();
        LinearLayout tabs = s.row();
        page.addView(tabs);
        page.addView(line(a), -1, s.dp(1));
        ScrollView scroll = new ScrollView(a);
        LinearLayout body = s.column();
        body.setPadding(s.dp(18), s.dp(14), s.dp(18), s.dp(20));
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout foot = s.row();
        foot.setBackground(Ui.sheet(a, false));
        foot.setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(12));
        page.addView(foot);
        s.work.addView(page);

        // ---- the create page, built once ----
        LinearLayout create = s.column();
        int side = a.getResources().getDisplayMetrics().widthPixels - s.dp(110);
        BoardView preview = new BoardView(a, code[0]);
        preview.margin = .9f;
        preview.setBackground(Ui.border(a, Color.WHITE, 30));
        preview.setClipToOutline(true);
        preview.setEnabled(false);
        LinearLayout.LayoutParams square = new LinearLayout.LayoutParams(side, side);
        square.gravity = Gravity.CENTER_HORIZONTAL;
        create.addView(preview, square);
        TextView info = s.text("", 11);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, s.dp(8), 0, s.dp(10));
        create.addView(info);
        LinearLayout note = s.row();
        note.setBackground(Ui.round(a, 0xFFBDEBF0, 18));
        note.setPadding(s.dp(14), s.dp(12), s.dp(14), s.dp(12));
        note.addView(Ui.icon(a, "info"), s.dp(22), s.dp(22));
        TextView hint = s.text("", 12);
        hint.setPadding(s.dp(10), 0, 0, 0);
        note.addView(hint, new LinearLayout.LayoutParams(0, -2, 1));
        create.addView(note);
        LinearLayout title = s.row();
        title.setPadding(0, s.dp(18), 0, s.dp(10));
        title.addView(Ui.icon(a, "draw"), s.dp(24), s.dp(24));
        TextView content = s.text("Content", 15);
        content.setTextColor(Ui.GREEN);
        content.setPadding(s.dp(10), 0, 0, 0);
        title.addView(content);
        create.addView(title);
        HorizontalScrollView kindsScroll = new HorizontalScrollView(a);
        kindsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout kinds = s.row();
        kindsScroll.addView(kinds);
        create.addView(kindsScroll);
        LinearLayout fields = s.column();
        create.addView(fields);
        LinearLayout looks = s.row();
        looks.setPadding(0, s.dp(14), 0, 0);
        create.addView(looks);

        EditText[] in = new EditText[3];
        Runnable update = () -> {
            String[] v = new String[3];
            boolean any = false;
            for (int i = 0; i < 3; i++) {
                v[i] = in[i] == null ? "" : in[i].getText().toString().trim();
                any |= !v[i].isEmpty();
            }
            String text = any ? content(kind[0], v) : "DesignLab";
            last[0] = text;
            hint.setText(look[0] == 2 ? "Saydam zemin: beyaz kodu koyu ve düz bir alana koy."
                    : "Saydam zemin: kodu açık ve düz bir alana koy.");
            try {
                QRCode q = Encoder.encode(text, ErrorCorrectionLevel.H,
                        Collections.singletonMap(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8"));
                code[0] = paint(a, q.getMatrix(), look[0]);
                preview.bitmap = code[0];
                int n = q.getMatrix().getWidth();
                info.setText("Sürüm " + q.getVersion().getVersionNumber() + "  -  " + n + " x " + n
                        + "  -  Hata düzeltme H  -  " + text.length() + " karakter");
                ready[0] = any;
            } catch (Exception e) {
                info.setText(T.t("Too long for a QR code"));
                ready[0] = false;
            }
            preview.invalidate();
        };
        Runnable form = () -> {
            fields.removeAllViews();
            for (int i = 0; i < 3; i++) in[i] = null;
            for (int i = 0; i < FIELDS[kind[0]].length; i++) {
                String name = T.t(FIELDS[kind[0]][i]);
                EditText e = new EditText(a);
                e.setHint(name);
                e.setTextSize(15);
                e.setBackground(Ui.border(a, Color.TRANSPARENT, 24));
                e.setPadding(s.dp(18), s.dp(16), s.dp(18), s.dp(16));
                FrameLayout box = new FrameLayout(a);
                FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-1, -2);
                at.topMargin = s.dp(8);
                box.addView(e, at);
                TextView label = s.text(name, 11);
                label.setBackgroundColor(MainActivity.BG);
                label.setPadding(s.dp(5), 0, s.dp(5), 0);
                label.setVisibility(View.INVISIBLE);
                FrameLayout.LayoutParams on = new FrameLayout.LayoutParams(-2, -2);
                on.leftMargin = s.dp(16);
                box.addView(label, on);
                e.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
                    public void onTextChanged(CharSequence c, int x, int y, int z) {}
                    public void afterTextChanged(Editable t) {
                        label.setVisibility(t.length() > 0 ? View.VISIBLE : View.INVISIBLE);
                        update.run();
                    }
                });
                in[i] = e;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.topMargin = s.dp(6);
                fields.addView(box, p);
            }
            update.run();
        };
        Runnable[] chips = new Runnable[1];
        chips[0] = () -> {
            kinds.removeAllViews();
            for (int i = 0; i < KINDS.length; i++) {
                final int k = i;
                LinearLayout c = chip(a, s, ICONS[i], KINDS[i], kind[0] == i);
                c.setOnClickListener(v -> { kind[0] = k; chips[0].run(); form.run(); });
                kinds.addView(c);
            }
            looks.removeAllViews();
            for (int i = 0; i < LOOKS.length; i++) {
                final int k = i;
                LinearLayout c = chip(a, s, null, LOOKS[i], look[0] == i);
                c.setOnClickListener(v -> { look[0] = k; chips[0].run(); update.run(); });
                looks.addView(c);
            }
        };

        // ---- tabs, saved codes and the bottom bar ----
        Runnable[] show = new Runnable[1];
        show[0] = () -> {
            tabs.removeAllViews();
            String[] names = {"Create", "Saved"}, icons = {"qr", "folder"};
            for (int i = 0; i < 2; i++) {
                final int k = i;
                LinearLayout cell = s.column();
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, s.dp(10), 0, 0);
                cell.addView(Ui.icon(a, icons[i]), s.dp(26), s.dp(26));
                TextView t = s.text(names[i], 13);
                t.setTextColor(Ui.GREEN);
                cell.addView(t);
                View mark = new View(a);
                mark.setBackground(Ui.round(a, tab[0] == i ? Ui.GREEN : Color.TRANSPARENT, 3));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s.dp(44), s.dp(3));
                p.topMargin = s.dp(8);
                cell.addView(mark, p);
                cell.setOnClickListener(v -> { tab[0] = k; show[0].run(); });
                tabs.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            }
            body.removeAllViews();
            foot.setVisibility(tab[0] == 0 ? View.VISIBLE : View.GONE);
            if (tab[0] == 0) { body.addView(create); return; }
            File[] files = folder(a).listFiles();
            if (files == null || files.length == 0) {
                body.addView(s.text("Henüz kaydedilmiş kod yok.", 13));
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
                ImageView bin = Ui.round(a, "trash", 38, Ui.CHIP, v -> { f.delete(); show[0].run(); });
                row.addView(bin);
                ((LinearLayout.LayoutParams) bin.getLayoutParams()).leftMargin = s.dp(8);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.bottomMargin = s.dp(10);
                body.addView(row, p);
            }
        };
        Runnable fill = () -> Toast.makeText(a, T.t("Fill in the content first"), Toast.LENGTH_SHORT).show();
        foot.addView(Ui.round(a, "share", 46, Ui.CHIP, v -> {
            if (!ready[0]) { fill.run(); return; }
            Uri uri = save(a, code[0]);
            if (uri != null) a.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Paylaş"));
        }));
        TextView keep = s.button("Save", false, () -> {
            if (!ready[0]) { fill.run(); return; }
            try (OutputStream out = new FileOutputStream(new File(folder(a), System.currentTimeMillis() + ".png"))) {
                code[0].compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                Toast.makeText(a, T.t("Could not save"), Toast.LENGTH_SHORT).show();
                return;
            }
            save(a, code[0]);
        });
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, s.dp(46), 1);
        kp.setMargins(s.dp(8), 0, s.dp(8), 0);
        foot.addView(keep, kp);
        TextView add = s.button("Add to design", true, () -> {
            if (!ready[0]) { fill.run(); return; }
            a.addImage(code[0], 500);
            s.dialog.dismiss();
        });
        foot.addView(add, new LinearLayout.LayoutParams(0, s.dp(46), 1.5f));

        chips[0].run();
        form.run();
        show[0].run();
        s.show();
    }

    private static File folder(MainActivity a) {
        File f = new File(a.getFilesDir(), "qr");
        f.mkdirs();
        return f;
    }

    private static View line(MainActivity a) {
        View v = new View(a);
        v.setBackgroundColor(Ui.LINE);
        return v;
    }

    private static LinearLayout chip(MainActivity a, Screen s, String icon, String label, boolean on) {
        LinearLayout c = s.row();
        c.setBackground(on ? Ui.round(a, Ui.LIGHT, 18) : Ui.border(a, Color.TRANSPARENT, 18));
        c.setPadding(s.dp(14), s.dp(9), s.dp(16), s.dp(9));
        if (icon != null) c.addView(Ui.icon(a, icon), s.dp(20), s.dp(20));
        TextView t = s.text(label, 13);
        if (icon != null) t.setPadding(s.dp(8), 0, 0, 0);
        c.addView(t);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = s.dp(8);
        c.setLayoutParams(p);
        return c;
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

    /** Rounded, connected modules with leaf-shaped eyes and the logo in the middle. */
    private static Bitmap paint(MainActivity a, ByteMatrix m, int look) {
        int n = m.getWidth(), u = 24, quiet = 2, size = (n + quiet * 2) * u;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(look == 2 ? Color.WHITE : Color.BLACK);
        if (look == 0) p.setShader(new LinearGradient(0, 0, size, size, 0xFF2F5A28, 0xFF050D04, Shader.TileMode.CLAMP));
        c.translate(quiet * u, quiet * u);
        int hole = n / 5;
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                if (!on(m, x, y, hole)) continue;
                float cx = x * u + u / 2f, cy = y * u + u / 2f, r = u * .45f;
                c.drawCircle(cx, cy, r, p);
                if (on(m, x + 1, y, hole)) c.drawRect(cx, cy - r, cx + u, cy + r, p);
                if (on(m, x, y + 1, hole)) c.drawRect(cx - r, cy, cx + r, cy + u, p);
            }
        int[][] eyes = {{0, 0}, {n - 7, 0}, {0, n - 7}};
        for (int[] e : eyes) {
            float x = e[0] * u, y = e[1] * u, big = u * 2.5f, small = u * .2f;
            float[] radii = {big, big, small, small, big, big, small, small};
            Path ring = new Path();
            ring.addRoundRect(x, y, x + 7 * u, y + 7 * u, radii, Path.Direction.CW);
            ring.addRoundRect(x + u, y + u, x + 6 * u, y + 6 * u, radii, Path.Direction.CCW);
            c.drawPath(ring, p);
            Path dot = new Path();
            dot.addRoundRect(x + 2 * u, y + 2 * u, x + 5 * u, y + 5 * u,
                    new float[]{u, u, small, small, u, u, small, small}, Path.Direction.CW);
            c.drawPath(dot, p);
        }
        float mid = n * u / 2f, half = hole * u / 2f;
        android.graphics.drawable.Drawable logo = a.getDrawable(R.drawable.ic_launcher);
        logo.setBounds((int) (mid - half), (int) (mid - half), (int) (mid + half), (int) (mid + half));
        logo.draw(c);
        return b;
    }

    private static boolean on(ByteMatrix m, int x, int y, int hole) {
        int n = m.getWidth();
        if (x >= n || y >= n) return false;
        if ((x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)) return false;
        if (Math.abs(x - n / 2) <= hole / 2 && Math.abs(y - n / 2) <= hole / 2) return false;
        return m.get(x, y) == 1;
    }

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
