package app.darknes.designlab;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Reads the sampled tips of a Photoshop brush file (.abr, versions 1, 2, 6, 7 and 10). Plain Java. */
final class Abr {
    static final class Tip {
        int w, h;
        byte[] a;                       // one byte of coverage per pixel, 255 = full paint
    }

    private final byte[] d;
    private int p;

    private Abr(byte[] data) { d = data; }

    private int u8() throws IOException {
        if (p >= d.length) throw new IOException("Fırça dosyası eksik");
        return d[p++] & 255;
    }
    private int u16() throws IOException { return u8() << 8 | u8(); }
    private int i32() throws IOException { return u16() << 16 | u16(); }

    static List<Tip> read(byte[] data) throws IOException {
        Abr r = new Abr(data);
        ArrayList<Tip> out = new ArrayList<>();
        int version = r.u16();
        if (version == 1 || version == 2) r.old(version, out);
        else if (version >= 6 && version <= 10) r.blocks(r.u16(), out);
        else throw new IOException("Bu .abr sürümü okunamıyor");
        return out;
    }

    private void old(int version, List<Tip> out) throws IOException {
        int count = u16();
        for (int i = 0; i < count && p + 6 <= d.length; i++) {
            int type = u16(), size = i32(), next = p + size;
            if (size < 0 || next > d.length) break;
            if (type == 2) {
                p += 6;                                     // misc and spacing
                if (version == 2) {
                    int letters = i32();
                    if (letters < 0 || letters > 10000) break;
                    p += letters * 2;
                }
                p += 1 + 8;                                 // antialias, short bounds
                add(out);
            }
            p = next;
        }
    }

    private void blocks(int sub, List<Tip> out) throws IOException {
        while (p + 12 <= d.length) {
            if (i32() != 0x3842494D) break;                 // 8BIM
            int key = i32(), length = i32(), end = p + length;
            if (length < 0 || end > d.length) end = d.length;
            if (key == 0x73616D70) {                        // samp
                while (p + 4 <= end && out.size() < 500) {
                    int size = i32();
                    if (size <= 0 || size > end - p) break;
                    int start = p;
                    p += sub == 1 ? 47 : 301;
                    try { add(out); } catch (IOException bad) { /* this one tip is skipped */ }
                    p = start + ((size + 3) & ~3);
                }
            }
            p = end;
        }
    }

    /** At p: bounds, depth, compression, then the pixels. */
    private void add(List<Tip> out) throws IOException {
        int top = i32(), left = i32(), bottom = i32(), right = i32();
        int depth = u16(), packed = u8();
        int w = right - left, h = bottom - top;
        if (w <= 0 || h <= 0 || w > 8000 || h > 8000 || (long) w * h > 24_000_000L || (depth != 8 && depth != 16)) return;
        int bytes = depth / 8, row = w * bytes;
        byte[] all = new byte[row * h];
        if (packed == 0) {
            if (all.length > d.length - p) throw new IOException("Fırça dosyası eksik");
            System.arraycopy(d, p, all, 0, all.length);
        } else {
            int[] lengths = new int[h];
            for (int y = 0; y < h; y++) lengths[y] = u16();
            for (int y = 0; y < h; y++) {                    // PackBits, row by row
                int stop = p + lengths[y], x = y * row, edge = x + row;
                while (p < stop && x < edge) {
                    int n = (byte) u8();
                    if (n >= 0) for (int i = 0; i <= n; i++) { int v = u8(); if (x < edge) all[x++] = (byte) v; }
                    else if (n != -128) { int v = u8(); for (int i = 0; i < 1 - n && x < edge; i++) all[x++] = (byte) v; }
                }
                p = stop;
            }
        }
        Tip t = new Tip();
        t.w = w;
        t.h = h;
        if (bytes == 1) t.a = all;
        else {
            t.a = new byte[w * h];
            for (int i = 0; i < w * h; i++) t.a[i] = all[i * 2];
        }
        out.add(t);
    }
}
