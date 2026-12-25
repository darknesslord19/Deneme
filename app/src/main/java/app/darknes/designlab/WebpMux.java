package app.darknes.designlab;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/** Joins still WebP pictures of one size into an animated WebP. Plain Java. */
final class WebpMux {
    static void write(OutputStream out, int w, int h, List<byte[]> stills, List<Integer> times) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(new byte[]{'W', 'E', 'B', 'P'});
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        head.write(0x12);                       // animation + alpha
        head.write(new byte[3]);
        three(head, w - 1);
        three(head, h - 1);
        chunk(body, "VP8X", head.toByteArray());
        chunk(body, "ANIM", new byte[]{0, 0, 0, 0, 0, 0});
        for (int i = 0; i < stills.size(); i++) {
            ByteArrayOutputStream f = new ByteArrayOutputStream();
            three(f, 0);
            three(f, 0);
            three(f, w - 1);
            three(f, h - 1);
            three(f, times.get(i));
            f.write(0x02);                      // replace, do not blend
            byte[] s = stills.get(i);
            int at = 12;
            while (at + 8 <= s.length) {
                String id = new String(s, at, 4, "US-ASCII");
                int n = (s[at + 4] & 255) | (s[at + 5] & 255) << 8 | (s[at + 6] & 255) << 16 | (s[at + 7] & 255) << 24;
                int whole = Math.min(s.length - at, 8 + n + (n & 1));
                if (id.equals("ALPH") || id.equals("VP8 ") || id.equals("VP8L")) {
                    f.write(s, at, whole);
                    if ((whole & 1) != 0) f.write(0);
                }
                at += whole;
            }
            chunk(body, "ANMF", f.toByteArray());
        }
        byte[] all = body.toByteArray();
        out.write(new byte[]{'R', 'I', 'F', 'F'});
        for (int i = 0; i < 4; i++) out.write((all.length >> (8 * i)) & 255);
        out.write(all);
        out.flush();
    }

    private static void three(ByteArrayOutputStream o, int v) {
        o.write(v & 255);
        o.write((v >> 8) & 255);
        o.write((v >> 16) & 255);
    }

    private static void chunk(ByteArrayOutputStream o, String id, byte[] data) throws IOException {
        o.write(id.getBytes("US-ASCII"));
        for (int i = 0; i < 4; i++) o.write((data.length >> (8 * i)) & 255);
        o.write(data);
        if ((data.length & 1) != 0) o.write(0);
    }
}
