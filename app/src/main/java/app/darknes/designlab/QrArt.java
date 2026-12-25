package app.darknes.designlab;

import android.graphics.*;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import java.util.Collections;

/** The picture of a styled QR code. */
final class QrArt {
    static final String[] LOGOS = {"link", "wifi", "phone", "email", "map-marker", "chat", "music", "play", "shopping", "star",
            "heart", "camera", "web", "account"};
    static final int[] LOGO_COLOURS = {0xFF2E7D32, 0xFF3949AB, 0xFF0288D1, 0xFF1565C0, 0xFFC62828, 0xFF00897B, 0xFF8E24AA,
            0xFFD32F2F, 0xFFEF6C00, 0xFFF9A825, 0xFFAD1457, 0xFF5E35B1, 0xFF00695C, 0xFF455A64};
    static final int NO_LOGO = 0, APP_LOGO = 1, OWN_LOGO = 2, FIRST_ICON = 3;
    static final int CLEAR = 0, COLOUR = 1, PICTURE = 2;
    private static final int SIDE = 960;

    static final class Look {
        int dots = 3, frame = 4, ball = 3;
        int[] code = {0xFF2F5A28, 0xFF0B1A08, 2};
        int[] eye;                                  // null: as the code
        int back = CLEAR;
        int[] fill = {0xFFFFFFFF};
        Bitmap picture, ownLogo;
        int plate = 92, blur = 0;
        int logo = APP_LOGO, logoSize = 50;
        String caption = "";
        int captionColour = 0xFF1B2118;
    }

    static Bitmap draw(MainActivity a, ByteMatrix q, Look k) {
        int n = q.getWidth();
        boolean[][] m = new boolean[n][n];
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) m[y][x] = q.get(x, y) == 1;
        float u = SIDE / (n + 4f), edge = 2 * u;
        String[] lines = k.caption.trim().isEmpty() ? new String[0] : k.caption.trim().split("\n");
        int height = SIDE + lines.length * 86 + (lines.length > 0 ? 30 : 0);
        Bitmap out = Bitmap.createBitmap(SIDE, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF all = new RectF(0, 0, SIDE, height);

        if (k.back == COLOUR) {
            if (k.fill.length > 1) p.setShader(Render.shader(k.fill, all));
            else p.setColor(k.fill[0]);
            c.drawRect(all, p);
            p.setShader(null);
        } else if (k.back == PICTURE && k.picture != null) {
            Bitmap photo = k.blur > 0 ? Fx.blur(Fx.fitInside(k.picture, 1100), k.blur) : k.picture;
            float z = Math.max(SIDE / (float) photo.getWidth(), height / (float) photo.getHeight());
            Matrix place = new Matrix();
            place.setScale(z, z);
            place.postTranslate((SIDE - photo.getWidth() * z) / 2, (height - photo.getHeight() * z) / 2);
            p.setColor(Color.BLACK);
            c.drawBitmap(photo, place, p);
            if (k.plate > 0) {                      // a light card under the code so it can be read
                p.setColor(Color.argb(k.plate * 255 / 100, 255, 255, 255));
                c.drawRoundRect(u * .7f, u * .7f, SIDE - u * .7f, height - u * .7f, u * 2, u * 2, p);
            }
        }

        float hole = k.logo == NO_LOGO ? 0 : n * (.14f + .12f * k.logoSize / 100f);
        Path body = new Path(), eyes = new Path();
        QrShapes.body(pen(body), m, k.dots, u, hole);
        QrShapes.eyes(pen(eyes), n, k.frame, k.ball, u);
        RectF area = new RectF(0, 0, n * u, n * u);
        c.save();
        c.translate(edge, edge);
        paint(p, k.code, area);
        c.drawPath(body, p);
        paint(p, k.eye == null ? k.code : k.eye, area);
        c.drawPath(eyes, p);
        p.setShader(null);
        c.restore();

        if (k.logo != NO_LOGO) logo(a, c, k, SIDE / 2f, hole * u);
        if (lines.length > 0) {
            p.setColor(k.captionColour);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            for (int i = 0; i < lines.length; i++) {
                p.setTextSize(62);
                float wide = p.measureText(lines[i]);
                if (wide > SIDE - 2 * edge) p.setTextSize(62 * (SIDE - 2 * edge) / wide);
                c.drawText(lines[i], SIDE / 2f, SIDE - u * .2f + i * 86 + 30, p);
            }
        }
        return out;
    }

    static QrShapes.Pen pen(Path path) {
        return xy -> {
            path.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
            path.close();
        };
    }

    private static void paint(Paint p, int[] colour, RectF area) {
        p.setColor(colour[0] | 0xFF000000);
        p.setShader(colour.length > 1 ? Render.shader(colour, area) : null);
    }

    private static void logo(MainActivity a, Canvas c, Look k, float mid, float side) {
        float half = side / 2, left = mid - half;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF box = new RectF(left, left, left + side, left + side);
        if (k.logo == APP_LOGO) {
            android.graphics.drawable.Drawable icon = a.getDrawable(R.drawable.ic_launcher);
            icon.setBounds(Math.round(box.left), Math.round(box.top), Math.round(box.right), Math.round(box.bottom));
            icon.draw(c);
        } else if (k.logo == OWN_LOGO && k.ownLogo != null) {
            float z = Math.min(side / k.ownLogo.getWidth(), side / k.ownLogo.getHeight());
            float w = k.ownLogo.getWidth() * z, h = k.ownLogo.getHeight() * z;
            c.drawBitmap(k.ownLogo, null, new RectF(mid - w / 2, mid - h / 2, mid + w / 2, mid + h / 2), p);
        } else if (k.logo >= FIRST_ICON) {
            p.setColor(LOGO_COLOURS[k.logo - FIRST_ICON]);
            c.drawRoundRect(box, side * .26f, side * .26f, p);
            String data = Icons.get(a, LOGOS[k.logo - FIRST_ICON]);
            if (data == null) return;
            p.setColor(Color.WHITE);
            Icons.draw(c, data, left + side * .16f, left + side * .16f, side * .68f, p);
        }
    }

    /** Whether the reader the app ships with gets the same text back. */
    static boolean readable(Bitmap b, String text) {
        for (int side : new int[]{640, 420, 300}) {
            Bitmap flat = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(flat);
            c.drawColor(Color.WHITE);
            c.drawBitmap(b, new Rect(0, 0, b.getWidth(), b.getWidth()), new Rect(0, 0, side, side), new Paint(Paint.FILTER_BITMAP_FLAG));
            int[] px = Fx.pixels(flat);
            try {
                BinaryBitmap image = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(side, side, px)));
                if (text.equals(new QRCodeReader().decode(image, Collections.singletonMap(DecodeHintType.TRY_HARDER, Boolean.TRUE)).getText()))
                    return true;
            } catch (Exception e) {
                // not found at this size: try the next
            }
        }
        return false;
    }
}
