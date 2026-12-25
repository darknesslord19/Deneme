package app.darknes.designlab;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/** Animated GIF writer: a median-cut palette per frame, light dithering, LZW. Plain Java. */
final class GifEncoder {
    private final OutputStream out;
    private final int w, h;

    GifEncoder(OutputStream out, int w, int h) throws IOException {
        this.out = out;
        this.w = w;
        this.h = h;
        for (char c : "GIF89a".toCharArray()) out.write(c);
        number(w);
        number(h);
        out.write(0x70);
        out.write(0);
        out.write(0);
        out.write(0x21); out.write(0xFF); out.write(11);
        for (char c : "NETSCAPE2.0".toCharArray()) out.write(c);
        out.write(3); out.write(1); number(0); out.write(0);
    }

    private void number(int v) throws IOException { out.write(v & 255); out.write((v >> 8) & 255); }

    /** pixels are ARGB; transparency is not kept. */
    void frame(int[] pixels, int milliseconds) throws IOException { frame(pixels, milliseconds, false); }

    /** With clear, see-through pixels stay see-through (the last colour is kept free for them). */
    void frame(int[] pixels, int milliseconds, boolean clear) throws IOException {
        int[] palette = palette(pixels);
        if (clear && palette.length > 255) palette = java.util.Arrays.copyOf(palette, 255);
        byte[] index = map(pixels, palette);
        if (clear) for (int i = 0; i < index.length; i++) if (pixels[i] >>> 24 < 128) index[i] = (byte) 255;
        out.write(0x21); out.write(0xF9); out.write(4); out.write(clear ? 0x09 : 0x04);
        number(Math.max(2, milliseconds / 10));
        out.write(clear ? 255 : 0); out.write(0);
        out.write(0x2C);
        number(0); number(0); number(w); number(h);
        out.write(0x87);                                   // own table of 256 colours
        for (int i = 0; i < 256; i++) {
            int c = i < palette.length ? palette[i] : 0;
            out.write((c >> 16) & 255); out.write((c >> 8) & 255); out.write(c & 255);
        }
        lzw(index);
    }

    void finish() throws IOException { out.write(0x3B); out.flush(); }

    private static final class Box {
        final int from, to;
        int channel, range;
        Box(int[] c, int from, int to) {
            this.from = from;
            this.to = to;
            for (int shift = 0; shift <= 16; shift += 8) {
                int lo = 255, hi = 0;
                for (int i = from; i < to; i++) {
                    int v = (c[i] >> shift) & 255;
                    if (v < lo) lo = v;
                    if (v > hi) hi = v;
                }
                if (hi - lo > range) { range = hi - lo; channel = shift; }
            }
        }
    }

    static int[] palette(int[] pixels) {
        int step = Math.max(1, pixels.length / 30000) | 1;
        int[] sample = new int[(pixels.length + step - 1) / step];
        for (int i = 0, n = 0; i < pixels.length; i += step) sample[n++] = pixels[i] & 0xFFFFFF;
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Box(sample, 0, sample.length));
        while (boxes.size() < 256) {
            Box widest = null;
            for (Box b : boxes)
                if (b.to - b.from > 1 && b.range > 0 && (widest == null || (long) b.range * (b.to - b.from) > (long) widest.range * (widest.to - widest.from))) widest = b;
            if (widest == null) break;
            sort(sample, widest);
            // split at the median, but never through a run of equal values
            int shift = widest.channel, mid = (widest.from + widest.to) / 2;
            int value = (sample[mid] >> shift) & 255;
            int low = mid, high = mid;
            while (low > widest.from && ((sample[low - 1] >> shift) & 255) == value) low--;
            while (high < widest.to && ((sample[high] >> shift) & 255) == value) high++;
            int cut = low > widest.from && (high >= widest.to || mid - low <= high - mid) ? low : high;
            boxes.remove(widest);
            boxes.add(new Box(sample, widest.from, cut));
            boxes.add(new Box(sample, cut, widest.to));
        }
        int[] out = new int[boxes.size()];
        for (int k = 0; k < out.length; k++) {
            Box b = boxes.get(k);
            long r = 0, g = 0, bl = 0;
            for (int i = b.from; i < b.to; i++) { r += sample[i] >> 16; g += (sample[i] >> 8) & 255; bl += sample[i] & 255; }
            int n = b.to - b.from;
            out[k] = (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (bl / n);
        }
        return out;
    }

    private static void sort(int[] sample, Box b) {
        int shift = b.channel, n = b.to - b.from;
        int[] start = new int[257], copy = Arrays.copyOfRange(sample, b.from, b.to);
        for (int v : copy) start[((v >> shift) & 255) + 1]++;
        for (int i = 1; i < 257; i++) start[i] += start[i - 1];
        for (int i = 0; i < n; i++) sample[b.from + start[(copy[i] >> shift) & 255]++] = copy[i];
    }

    private byte[] map(int[] px, int[] palette) {
        short[] cache = new short[1 << 18];
        Arrays.fill(cache, (short) -1);
        int[] bayer = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
        HashMap<Integer, Integer> exact = new HashMap<>();
        for (int i = 0; i < palette.length; i++) exact.put(palette[i], i);
        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int c = px[y * w + x] & 0xFFFFFF;
                Integer same = exact.get(c);
                if (same != null) { out[y * w + x] = (byte) (int) same; continue; }
                int d = bayer[(y & 3) * 4 + (x & 3)] - 8;
                int r = clamp(((c >> 16) & 255) + d), g = clamp(((c >> 8) & 255) + d), b = clamp((c & 255) + d);
                int key = (r >> 2) << 12 | (g >> 2) << 6 | b >> 2;
                if (cache[key] < 0) {
                    int best = 0, score = Integer.MAX_VALUE;
                    for (int i = 0; i < palette.length; i++) {
                        int dr = r - (palette[i] >> 16), dg = g - ((palette[i] >> 8) & 255), db = b - (palette[i] & 255);
                        int s = 3 * dr * dr + 6 * dg * dg + db * db;
                        if (s < score) { score = s; best = i; }
                    }
                    cache[key] = (short) best;
                }
                out[y * w + x] = (byte) cache[key];
            }
        return out;
    }

    private static int clamp(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }

    private int bits, count, size;
    private final byte[] block = new byte[255];

    private void code(int c, int width) throws IOException {
        bits |= c << count;
        count += width;
        while (count >= 8) { put(bits & 255); bits >>>= 8; count -= 8; }
    }

    private void put(int b) throws IOException {
        block[size++] = (byte) b;
        if (size == 255) flush();
    }

    private void flush() throws IOException {
        if (size == 0) return;
        out.write(size);
        out.write(block, 0, size);
        size = 0;
    }

    private void lzw(byte[] data) throws IOException {
        out.write(8);
        bits = count = size = 0;
        HashMap<Integer, Integer> table = new HashMap<>();
        int width = 9, next = 258, prefix = data[0] & 255;
        code(256, width);
        for (int i = 1; i < data.length; i++) {
            int k = data[i] & 255, key = prefix << 8 | k;
            Integer found = table.get(key);
            if (found != null) { prefix = found; continue; }
            code(prefix, width);
            if (next < 4096) {
                if (next == 1 << width) width++;
                table.put(key, next++);
            } else {
                code(256, width);
                table.clear();
                width = 9;
                next = 258;
            }
            prefix = k;
        }
        code(prefix, width);
        code(257, width);
        if (count > 0) put(bits & 255);
        flush();
        out.write(0);
    }
}
