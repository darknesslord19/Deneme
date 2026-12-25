import app.darknes.designlab.QrTool;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import java.awt.image.BufferedImage;
import java.util.Collections;

/** Reads every shape back with the same library the app uses. */
public class QrCheck {
    static final String TEXT = "https://github.com/darknesslord19/Deneme";

    public static void main(String[] args) throws Exception {
        ByteMatrix q = Encoder.encode(TEXT, ErrorCorrectionLevel.H).getMatrix();
        boolean[][] m = new boolean[q.getHeight()][q.getWidth()];
        for (int y = 0; y < m.length; y++) for (int x = 0; x < m.length; x++) m[y][x] = q.get(x, y) == 1;
        String[][] names = {QrTool.DOTS, QrTool.FRAMES, QrTool.BALLS};
        String[] what = {"desen", "çerçeve", "göz içi"};
        for (int kind = 0; kind < 3; kind++)
            for (int i = 0; i < names[kind].length; i++) {
                boolean ok = false;
                for (int u : new int[]{12, 8, 6, 5, 4})
                    ok |= read(QrTool.draw(m, kind == 0 ? i : 0, kind == 1 ? i : 0, kind == 2 ? i : 0, u));
                System.out.println("QR " + (ok ? "OK   " : "OKUNMADI ") + what[kind] + " " + i + " " + names[kind][i]);
            }
    }

    static boolean read(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        BinaryBitmap b = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, img.getRGB(0, 0, w, h, null, 0, w))));
        try {
            return TEXT.equals(new QRCodeReader().decode(b, Collections.singletonMap(DecodeHintType.TRY_HARDER, Boolean.TRUE)).getText());
        } catch (Exception e) {
            return false;
        }
    }
}
