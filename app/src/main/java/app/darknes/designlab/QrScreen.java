package app.darknes.designlab;

import android.content.ContentValues;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;
import java.io.OutputStream;
import java.util.Collections;

final class QrScreen {
    private static final String[] KINDS = {"Link", "Text", "Email", "SMS", "Contact", "Location", "Phone", "WiFi"};
    private static final String[][] FIELDS = {{"Address"}, {"Text"}, {"Email", "Subject"}, {"Phone", "Message"},
            {"Name", "Phone", "Email"}, {"Latitude", "Longitude"}, {"Phone"}, {"Network name", "Password"}};

    static void open(MainActivity a) {
        Screen s = new Screen(a, "qr", "QR Generator");
        int[] kind = {0}, look = {0};
        BoardView preview = new BoardView(a, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888));
        s.work.addView(preview);
        TextView info = s.text("", 12);
        info.setGravity(Gravity.CENTER);
        LinearLayout fields = s.column();
        EditText[] in = new EditText[3];
        boolean[] ready = {false};
        Runnable update = () -> {
            String[] v = new String[3];
            boolean any = false;
            for (int i = 0; i < 3; i++) {
                v[i] = in[i] == null ? "" : in[i].getText().toString().trim();
                any |= !v[i].isEmpty();
            }
            String content = any ? content(kind[0], v) : "DesignLab";
            try {
                QRCode code = Encoder.encode(content, ErrorCorrectionLevel.H,
                        Collections.singletonMap(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8"));
                preview.bitmap = paint(a, code.getMatrix(), look[0]);
                int n = code.getMatrix().getWidth();
                info.setText("Sürüm " + code.getVersion().getVersionNumber() + "  -  " + n + " x " + n
                        + "  -  Hata düzeltme H  -  " + content.length() + " karakter");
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
                in[i] = new EditText(a);
                in[i].setHint(T.t(FIELDS[kind[0]][i]));
                in[i].addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence c, int x, int y, int z) {}
                    public void onTextChanged(CharSequence c, int x, int y, int z) {}
                    public void afterTextChanged(Editable e) { update.run(); }
                });
                fields.addView(in[i]);
            }
            update.run();
        };
        s.controls.addView(info);
        s.chips(KINDS, i -> { kind[0] = i; form.run(); });
        s.controls.addView(fields);
        s.chips(new String[]{"Green", "Black", "White"}, i -> { look[0] = i; update.run(); });
        s.chips(new String[]{"Save to gallery"}, i -> {
            if (ready[0]) save(a, preview.bitmap);
            else Toast.makeText(a, T.t("Fill in the content first"), Toast.LENGTH_SHORT).show();
        });
        // "Done" adds the code to the design.
        s.done = () -> { if (ready[0]) a.addImage(preview.bitmap, 500); };
        ((android.view.View) s.controls.getParent()).getLayoutParams().height = s.dp(330);
        form.run();
        s.show();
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

    private static void save(MainActivity a, Bitmap b) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "QR_" + System.currentTimeMillis() + ".png");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DesignLab");
        Uri uri = a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        try (OutputStream out = a.getContentResolver().openOutputStream(uri)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            Toast.makeText(a, T.t("Saved to Pictures/DesignLab"), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(a, T.t("Could not save"), Toast.LENGTH_SHORT).show();
        }
    }
}
