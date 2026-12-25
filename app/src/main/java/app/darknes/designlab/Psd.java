package app.darknes.designlab;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Photoshop files with 8-bit RGB layers: enough to carry layers both ways. */
final class Psd {
    static final class Part {
        String name = "Katman";
        int left, top, w, h, opacity = 255;
        boolean visible = true;
        String blend = "Normal";
        int[] argb = new int[0];
    }
    static final class File {
        int w, h;
        final List<Part> parts = new ArrayList<>();      // bottom first
    }

    private static final String[][] BLENDS = {{"Normal", "norm"}, {"MULTIPLY", "mul "}, {"SCREEN", "scrn"}, {"OVERLAY", "over"},
            {"DARKEN", "dark"}, {"LIGHTEN", "lite"}, {"COLOR_DODGE", "div "}, {"COLOR_BURN", "idiv"}, {"HARD_LIGHT", "hLit"},
            {"SOFT_LIGHT", "sLit"}, {"DIFFERENCE", "diff"}, {"EXCLUSION", "smud"}, {"HUE", "hue "}, {"SATURATION", "sat "},
            {"COLOR", "colr"}, {"LUMINOSITY", "lum "}};

    // ---------- writing ----------

    static void write(OutputStream stream, File f, int[] composite) throws IOException {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(stream));
        out.writeBytes("8BPS");
        out.writeShort(1);
        out.write(new byte[6]);
        out.writeShort(4);
        out.writeInt(f.h);
        out.writeInt(f.w);
        out.writeShort(8);
        out.writeShort(3);
        out.writeInt(0);            // colour mode data
        out.writeInt(0);            // image resources

        ByteArrayOutputStream info = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(info);
        d.writeShort(f.parts.size());
        int[] shifts = {24, 16, 8, 0};
        int[] ids = {-1, 0, 1, 2};
        for (Part p : f.parts) {
            d.writeInt(p.top);
            d.writeInt(p.left);
            d.writeInt(p.top + p.h);
            d.writeInt(p.left + p.w);
            d.writeShort(4);
            for (int c = 0; c < 4; c++) {
                d.writeShort(ids[c]);
                d.writeInt(2 + p.w * p.h);
            }
            d.writeBytes("8BIM");
            String key = "norm";
            for (String[] b : BLENDS) if (b[0].equals(p.blend)) key = b[1];
            d.writeBytes(key);
            d.writeByte(p.opacity);
            d.writeByte(0);
            d.writeByte(p.visible ? 0 : 2);
            d.writeByte(0);
            ByteArrayOutputStream extra = new ByteArrayOutputStream();
            DataOutputStream e = new DataOutputStream(extra);
            e.writeInt(0);          // mask
            e.writeInt(0);          // blending ranges
            byte[] ascii = p.name.getBytes(StandardCharsets.US_ASCII);
            int n = Math.min(ascii.length, 31);
            e.writeByte(n);
            e.write(ascii, 0, n);
            for (int i = n + 1; i % 4 != 0; i++) e.writeByte(0);
            e.writeBytes("8BIMluni");        // the real name, with Turkish letters
            int chars = p.name.length(), size = 4 + chars * 2;
            e.writeInt(size + (size % 4 == 0 ? 0 : 2));
            e.writeInt(chars);
            e.writeChars(p.name);
            if (size % 4 != 0) e.writeShort(0);
            d.writeInt(extra.size());
            d.write(extra.toByteArray());
        }
        for (Part p : f.parts)
            for (int shift : shifts) {
                d.writeShort(0);
                byte[] plane = new byte[p.w * p.h];
                for (int i = 0; i < plane.length; i++) plane[i] = (byte) (p.argb[i] >>> shift);
                d.write(plane);
            }
        if (info.size() % 2 != 0) d.writeByte(0);
        out.writeInt(info.size() + 8);
        out.writeInt(info.size());
        info.writeTo(out);
        out.writeInt(0);            // global mask

        out.writeShort(0);          // the flat picture, red green blue alpha
        for (int shift : new int[]{16, 8, 0, 24}) {
            byte[] plane = new byte[f.w * f.h];
            for (int i = 0; i < plane.length; i++) plane[i] = (byte) (composite[i] >>> shift);
            out.write(plane);
        }
        out.flush();
    }

    // ---------- reading ----------

    static File read(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(stream));
        if (in.readInt() != 0x38425053) throw new IOException("PSD değil");
        if (in.readShort() != 1) throw new IOException("Büyük (PSB) dosyalar desteklenmiyor");
        skip(in, 6);
        int channels = in.readShort();
        File f = new File();
        f.h = in.readInt();
        f.w = in.readInt();
        int depth = in.readShort(), mode = in.readShort();
        if (depth != 8 || (mode != 3 && mode != 1)) throw new IOException("Yalnız 8 bit RGB veya gri PSD açılabiliyor");
        if (f.w < 1 || f.h < 1 || f.w > 8000 || f.h > 8000 || (long) f.w * f.h > 24_000_000L)
            throw new IOException("Resim çok büyük");
        skip(in, in.readInt() & 0xFFFFFFFFL);
        skip(in, in.readInt() & 0xFFFFFFFFL);
        long section = in.readInt() & 0xFFFFFFFFL;
        boolean done = false;
        if (section > 0) {
            long infoLength = in.readInt() & 0xFFFFFFFFL;
            long used = 4;
            if (infoLength > 0) {
                byte[] info = new byte[(int) Math.min(infoLength, 200_000_000L)];
                in.readFully(info);
                used += infoLength;
                layers(new DataInputStream(new ByteArrayInputStream(info)), f, mode);
                done = !f.parts.isEmpty();
            }
            skip(in, section - used);
        }
        if (!done) {                                    // no layers: take the flat picture
            Part p = new Part();
            p.name = "Arka plan";
            p.w = f.w;
            p.h = f.h;
            p.argb = new int[f.w * f.h];
            java.util.Arrays.fill(p.argb, 0xFF000000);
            int compression = in.readShort();
            if (compression > 1) throw new IOException("Bu sıkıştırma desteklenmiyor");
            int[] lengths = null;
            if (compression == 1) {
                lengths = new int[channels * f.h];
                for (int i = 0; i < lengths.length; i++) lengths[i] = in.readUnsignedShort();
            }
            int colors = mode == 3 ? 3 : 1;
            for (int c = 0; c < channels && c <= colors; c++) {
                byte[] plane = new byte[f.w * f.h];
                if (compression == 0) in.readFully(plane);
                else for (int y = 0; y < f.h; y++) unpack(in, lengths[c * f.h + y], plane, y * f.w, f.w);
                put(p.argb, plane, c == colors ? -1 : c, mode);
            }
            f.parts.add(p);
        }
        return f;
    }

    private static void layers(DataInputStream in, File f, int mode) throws IOException {
        int count = Math.abs(in.readShort());
        if (count > 500) throw new IOException("Çok fazla katman");
        List<int[]> ids = new ArrayList<>(), sizes = new ArrayList<>();
        List<Part> all = new ArrayList<>();
        long total = 0;
        for (int i = 0; i < count; i++) {
            Part p = new Part();
            p.top = in.readInt();
            p.left = in.readInt();
            p.h = in.readInt() - p.top;
            p.w = in.readInt() - p.left;
            total += Math.max(0, (long) p.w * p.h);
            if (p.w > 8000 || p.h > 8000 || total > 80_000_000L) throw new IOException("Resim çok büyük");
            int n = in.readShort();
            int[] id = new int[n], size = new int[n];
            for (int c = 0; c < n; c++) {
                id[c] = in.readShort();
                size[c] = in.readInt();
            }
            skip(in, 4);
            byte[] key = new byte[4];
            in.readFully(key);
            for (String[] b : BLENDS) if (b[1].equals(new String(key, StandardCharsets.US_ASCII))) p.blend = b[0];
            p.opacity = in.readUnsignedByte();
            in.readUnsignedByte();
            p.visible = (in.readUnsignedByte() & 2) == 0;
            in.readUnsignedByte();
            byte[] extra = new byte[in.readInt()];
            in.readFully(extra);
            name(extra, p);
            all.add(p);
            ids.add(id);
            sizes.add(size);
        }
        for (int i = 0; i < count; i++) {
            Part p = all.get(i);
            int w = Math.max(0, p.w), h = Math.max(0, p.h);
            p.argb = new int[w * h];
            java.util.Arrays.fill(p.argb, 0xFF000000);
            for (int c = 0; c < ids.get(i).length; c++) {
                int id = ids.get(i)[c];
                byte[] data = new byte[sizes.get(i)[c]];
                in.readFully(data);
                if (id < -1 || id > 2 || w == 0 || h == 0) continue;     // masks are left out
                DataInputStream d = new DataInputStream(new ByteArrayInputStream(data));
                int compression = d.readShort();
                byte[] plane = new byte[w * h];
                if (compression == 0) d.readFully(plane);
                else if (compression == 1) {
                    int[] lengths = new int[h];
                    for (int y = 0; y < h; y++) lengths[y] = d.readUnsignedShort();
                    for (int y = 0; y < h; y++) unpack(d, lengths[y], plane, y * w, w);
                } else throw new IOException("Bu sıkıştırma desteklenmiyor");
                put(p.argb, plane, id, mode);
            }
            if (w > 0 && h > 0) f.parts.add(p);                          // group markers are empty
        }
    }

    private static void name(byte[] extra, Part p) throws IOException {
        DataInputStream e = new DataInputStream(new ByteArrayInputStream(extra));
        skip(e, e.readInt());
        skip(e, e.readInt());
        int n = e.readUnsignedByte();
        byte[] ascii = new byte[n];
        e.readFully(ascii);
        p.name = new String(ascii, StandardCharsets.UTF_8);
        skip(e, (4 - (n + 1) % 4) % 4);
        while (e.available() >= 12) {
            skip(e, 4);
            byte[] key = new byte[4];
            e.readFully(key);
            int size = e.readInt();
            if (new String(key, StandardCharsets.US_ASCII).equals("luni")) {
                int chars = Math.min(e.readInt(), 200);
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < chars; i++) s.append(e.readChar());
                p.name = s.toString().replace("\0", "");
                return;
            }
            skip(e, size + (size & 1));
        }
    }

    private static void put(int[] argb, byte[] plane, int id, int mode) {
        for (int i = 0; i < plane.length; i++) {
            int v = plane[i] & 255;
            if (id == -1) argb[i] = argb[i] & 0x00FFFFFF | v << 24;
            else if (mode == 1) argb[i] = argb[i] & 0xFF000000 | v << 16 | v << 8 | v;
            else argb[i] = argb[i] & ~(255 << (16 - 8 * id)) | v << (16 - 8 * id);
        }
    }

    private static void unpack(DataInputStream in, int length, byte[] out, int at, int width) throws IOException {
        byte[] src = new byte[length];
        in.readFully(src);
        int i = 0, x = 0;
        while (i < length && x < width) {
            int n = src[i++];
            if (n >= 0) {
                for (int k = 0; k <= n && x < width && i < length; k++) out[at + x++] = src[i++];
            } else if (n != -128 && i < length) {
                byte v = src[i++];
                for (int k = 0; k <= -n && x < width; k++) out[at + x++] = v;
            }
        }
    }

    private static void skip(DataInputStream in, long n) throws IOException {
        while (n > 0) {
            long s = in.skip(n);
            if (s <= 0) {
                in.readByte();
                s = 1;
            }
            n -= s;
        }
    }
}
