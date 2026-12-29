package app.darknes.designlab;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.face.FaceLandmark;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/** Upscaling, filling, colouring, face repair and depth: the sums around each downloaded model. All block; call off the UI thread. */
final class AiRun {
    private AiRun() {}

    interface Stop { boolean now(); }

    static boolean roomFor(Context c, long bytes) {
        ActivityManager.MemoryInfo free = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(free);
        return free.availMem >= bytes;
    }

    private static FloatBuffer buffer(int count) {
        return ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    /** Runs the model on named inputs and returns the first output. */
    private static float[] run(Context c, Models.Model m, Map<String, FloatBuffer> inputs, Map<String, long[]> shapes, int outputs) throws Exception {
        synchronized (Models.class) {
            OrtEnvironment env = OrtEnvironment.getEnvironment();
            OrtSession session = Models.session(env, Models.file(c, m), m.id);
            HashMap<String, OnnxTensor> in = new HashMap<>();
            try {
                for (String name : inputs.keySet()) {
                    inputs.get(name).rewind();
                    in.put(name, OnnxTensor.createTensor(env, inputs.get(name), shapes.get(name)));
                }
                try (OrtSession.Result result = session.run(in)) {
                    float[] out = new float[outputs];
                    ((OnnxTensor) result.get(0)).getFloatBuffer().get(out);
                    return out;
                }
            } finally {
                for (OnnxTensor t : in.values()) t.close();
                Models.rest();
            }
        }
    }

    private static float[] one(Context c, Models.Model m, FloatBuffer in, long[] shape, int outputs) throws Exception {
        String name;
        synchronized (Models.class) {
            name = Models.session(OrtEnvironment.getEnvironment(), Models.file(c, m), m.id).getInputNames().iterator().next();
        }
        return run(c, m, java.util.Collections.singletonMap(name, in), java.util.Collections.singletonMap(name, shape), outputs);
    }

    private static FloatBuffer planes(int[] px, float[] mean, float[] std) {
        FloatBuffer in = buffer(3 * px.length);
        for (int k = 0; k < 3; k++)
            for (int v : px) in.put(((v >> (16 - 8 * k) & 255) / 255f - mean[k]) / std[k]);
        return in;
    }

    private static int byteOf(float v) { return v <= 0 ? 0 : v >= 1 ? 255 : (int) (v * 255 + .5f); }

    private static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    // ---------- Real-ESRGAN: four times larger, in tiles ----------

    static Bitmap upscale(Context c, Bitmap source, int times, IntConsumer percent, Stop stop) throws Exception {
        Models.Model m = Models.tool("esrgan");
        Bitmap src = Fx.fitInside(source, times == 4 ? 1024 : 1600);
        int w = src.getWidth(), h = src.getHeight(), core = 112, pad = 8, side = core + 2 * pad;
        int[] px = pixels(src);
        int[] out = new int[w * times * h * times];
        int done = 0, total = ((w + core - 1) / core) * ((h + core - 1) / core);
        float[] none = {0, 0, 0}, unit = {1, 1, 1};
        int[] tile = new int[side * side];
        for (int ty = 0; ty < h; ty += core)
            for (int tx = 0; tx < w; tx += core) {
                if (stop.now()) return null;
                for (int y = 0; y < side; y++)
                    for (int x = 0; x < side; x++)
                        tile[y * side + x] = px[Math.max(0, Math.min(h - 1, ty + y - pad)) * w + Math.max(0, Math.min(w - 1, tx + x - pad))];
                int big = side * 4;
                float[] r = one(c, m, planes(tile, none, unit), new long[]{1, 3, side, side}, 3 * big * big);
                int step = 4 / times;                     // two times: average each 2 x 2 of the four times result
                for (int y = 0; y < Math.min(core, h - ty) * times; y++)
                    for (int x = 0; x < Math.min(core, w - tx) * times; x++) {
                        float red = 0, green = 0, blue = 0;
                        for (int j = 0; j < step; j++)
                            for (int i = 0; i < step; i++) {
                                int at = (pad * 4 + y * step + j) * big + pad * 4 + x * step + i;
                                red += r[at];
                                green += r[big * big + at];
                                blue += r[2 * big * big + at];
                            }
                        float n = step * step;
                        int alpha = px[(ty + y / times) * w + tx + x / times] >>> 24;
                        out[(ty * times + y) * w * times + tx * times + x] = alpha << 24 | byteOf(red / n) << 16 | byteOf(green / n) << 8 | byteOf(blue / n);
                    }
                percent.accept(++done * 100 / total);
            }
        Bitmap made = Bitmap.createBitmap(w * times, h * times, Bitmap.Config.ARGB_8888);
        made.setPixels(out, 0, w * times, 0, 0, w * times, h * times);
        return made;
    }

    // ---------- LaMa: fills what was painted ----------

    static int[] inpaint(Context c, int[] part, boolean[] hole, int w, int h) throws Exception {
        Models.Model m = Models.tool("lama");
        int n = 512;
        Bitmap small = Bitmap.createScaledBitmap(Bitmap.createBitmap(part, w, h, Bitmap.Config.ARGB_8888), n, n, true);
        int[] px = pixels(small);
        FloatBuffer image = planes(px, new float[]{0, 0, 0}, new float[]{1, 1, 1}), mask = buffer(n * n);
        float[] marks = new float[n * n];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (hole[y * w + x]) {
                    int sx = x * n / w, sy = y * n / h;
                    for (int j = Math.max(0, sy - 3); j <= Math.min(n - 1, sy + 3); j++)
                        for (int i = Math.max(0, sx - 3); i <= Math.min(n - 1, sx + 3); i++) marks[j * n + i] = 1;
                }
        mask.put(marks);
        String picture = null, holes = null;
        synchronized (Models.class) {
            OrtSession s = Models.session(OrtEnvironment.getEnvironment(), Models.file(c, m), m.id);
            for (String name : s.getInputNames())
                if (name.toLowerCase(java.util.Locale.ROOT).contains("mask")) holes = name;
                else picture = name;
        }
        Map<String, FloatBuffer> in = new HashMap<>();
        Map<String, long[]> shapes = new HashMap<>();
        in.put(picture, image);
        shapes.put(picture, new long[]{1, 3, n, n});
        in.put(holes, mask);
        shapes.put(holes, new long[]{1, 1, n, n});
        float[] r = run(c, m, in, shapes, 3 * n * n);
        float most = 0;
        for (float v : r) most = Math.max(most, v);
        float k = most > 2 ? 1 / 255f : 1;                // some exports answer in 0..255
        int[] filled = new int[n * n];
        for (int i = 0; i < n * n; i++)
            filled[i] = 0xFF000000 | byteOf(r[i] * k) << 16 | byteOf(r[n * n + i] * k) << 8 | byteOf(r[2 * n * n + i] * k);
        int[] back = pixels(Bitmap.createScaledBitmap(Bitmap.createBitmap(filled, n, n, Bitmap.Config.ARGB_8888), w, h, true));
        // only the painted place changes, with a soft edge of a few pixels around it
        float[] soft = new float[w * h];
        for (int i = 0; i < soft.length; i++) soft[i] = hole[i] ? 1 : 0;
        blur(soft, w, h, 3);
        int[] out = part.clone();
        for (int i = 0; i < out.length; i++) {
            float a = hole[i] ? 1 : Math.min(1, soft[i] * 2);
            if (a > 0) out[i] = mix(out[i], back[i], a);
        }
        return out;
    }

    private static int mix(int under, int over, float a) {
        int r = Math.round((under >> 16 & 255) * (1 - a) + (over >> 16 & 255) * a);
        int g = Math.round((under >> 8 & 255) * (1 - a) + (over >> 8 & 255) * a);
        int b = Math.round((under & 255) * (1 - a) + (over & 255) * a);
        return (under & 0xFF000000) | r << 16 | g << 8 | b;
    }

    static void blur(float[] v, int w, int h, int r) {
        float[] line = new float[Math.max(w, h)];
        for (int pass = 0; pass < 2; pass++) {
            int lines = pass == 0 ? h : w, length = pass == 0 ? w : h, step = pass == 0 ? 1 : w;
            for (int l = 0; l < lines; l++) {
                int first = pass == 0 ? l * w : l;
                for (int i = 0; i < length; i++) line[i] = v[first + i * step];
                float sum = 0;
                for (int i = -r; i <= r; i++) sum += line[Math.max(0, Math.min(length - 1, i))];
                for (int i = 0; i < length; i++) {
                    v[first + i * step] = sum / (2 * r + 1);
                    sum += line[Math.min(length - 1, i + r + 1)] - line[Math.max(0, i - r)];
                }
            }
        }
    }

    // ---------- DDColor: keeps the light of the photo and adds the two colour channels ----------

    private static final float[] LINEAR = new float[256];
    static { for (int i = 0; i < 256; i++) { float v = i / 255f; LINEAR[i] = v <= .04045f ? v / 12.92f : (float) Math.pow((v + .055f) / 1.055f, 2.4); } }

    private static float lightness(int p) {
        float y = .212671f * LINEAR[p >> 16 & 255] + .715160f * LINEAR[p >> 8 & 255] + .072169f * LINEAR[p & 255];
        return y > .008856f ? 116 * (float) Math.cbrt(y) - 16 : 903.3f * y;
    }

    private static float curve(float v) { return v <= .0031308f ? 12.92f * v : 1.055f * (float) Math.pow(v, 1 / 2.4) - .055f; }

    private static float unf(float t) { return t > .206893f ? t * t * t : (t - 16 / 116f) / 7.787f; }

    private static int lab(float l, float a, float b) {
        float fy = (l + 16) / 116, x = .950456f * unf(fy + a / 500), y = unf(fy), z = 1.088754f * unf(fy - b / 200);
        float r = 3.240479f * x - 1.53715f * y - .498535f * z;
        float g = -.969256f * x + 1.875991f * y + .041556f * z;
        float bl = .055648f * x - .204043f * y + 1.057311f * z;
        return byteOf(curve(Math.max(0, r))) << 16 | byteOf(curve(Math.max(0, g))) << 8 | byteOf(curve(Math.max(0, bl)));
    }

    /** Which part each pixel of a 256 x 256 copy is: 0 background, 1 hair, 2 body, 3 face, 4 clothes, 5 other. */
    static String parts(Context c, Bitmap source) throws Exception {
        Models.Model m = Models.tool("parts");
        int n = 256;
        Bitmap small = Bitmap.createScaledBitmap(source, n, n, true);
        int[] px = pixels(small);
        synchronized (Models.class) {
            OrtEnvironment env = OrtEnvironment.getEnvironment();
            OrtSession session = Models.session(env, Models.file(c, m), m.id);
            String name = session.getInputNames().iterator().next();
            long[] want = ((ai.onnxruntime.TensorInfo) session.getInputInfo().get(name).getInfo()).getShape();
            boolean planar = want.length == 4 && want[1] == 3;
            FloatBuffer in = buffer(3 * n * n);
            if (planar) for (int k = 0; k < 3; k++) for (int v : px) in.put((v >> (16 - 8 * k) & 255) / 255f);
            else for (int v : px) for (int k = 0; k < 3; k++) in.put((v >> (16 - 8 * k) & 255) / 255f);
            in.rewind();
            long[] shape = planar ? new long[]{1, 3, n, n} : new long[]{1, n, n, 3};
            try (OnnxTensor t = OnnxTensor.createTensor(env, in, shape);
                 OrtSession.Result result = session.run(Collections.singletonMap(name, t))) {
                OnnxTensor o = (OnnxTensor) result.get(0);
                long[] got = o.getInfo().getShape();
                FloatBuffer out = o.getFloatBuffer();
                boolean first = got.length == 4 && got[1] == 6;
                char[] map = new char[n * n];
                for (int i = 0; i < n * n; i++) {
                    int best = 0;
                    float most = -Float.MAX_VALUE;
                    for (int k = 0; k < 6; k++) {
                        float v = out.get(first ? k * n * n + i : i * 6 + k);
                        if (v > most) { most = v; best = k; }
                    }
                    map[i] = (char) ('0' + best);
                }
                return new String(map);
            } finally {
                Models.rest();
            }
        }
    }

    static Bitmap colorize(Context c, Bitmap source, float strength) throws Exception {
        Models.Model m = Models.tool("ddcolor");
        Bitmap src = Fx.fitInside(source, 1800);
        int w = src.getWidth(), h = src.getHeight(), n = 512;
        int[] px = pixels(src), small = pixels(Bitmap.createScaledBitmap(src, n, n, true));
        for (int i = 0; i < small.length; i++) {
            int grey = lab(lightness(small[i]), 0, 0);
            small[i] = 0xFF000000 | grey;
        }
        float[] ab = one(c, m, planes(small, new float[]{0, 0, 0}, new float[]{1, 1, 1}), new long[]{1, 3, n, n}, 2 * n * n);
        for (int y = 0; y < h; y++) {
            float sy = Math.max(0, Math.min(n - 1, (y + .5f) * n / h - .5f));
            int y0 = (int) sy, y1 = Math.min(n - 1, y0 + 1);
            float fy = sy - y0;
            for (int x = 0; x < w; x++) {
                float sx = Math.max(0, Math.min(n - 1, (x + .5f) * n / w - .5f));
                int x0 = (int) sx, x1 = Math.min(n - 1, x0 + 1);
                float fx = sx - x0;
                float[] both = new float[2];
                for (int k = 0; k < 2; k++) {
                    int o = k * n * n;
                    float top = ab[o + y0 * n + x0] * (1 - fx) + ab[o + y0 * n + x1] * fx;
                    float low = ab[o + y1 * n + x0] * (1 - fx) + ab[o + y1 * n + x1] * fx;
                    both[k] = Math.max(-127, Math.min(127, top * (1 - fy) + low * fy)) * strength;
                }
                int p = px[y * w + x];
                px[y * w + x] = (p & 0xFF000000) | lab(lightness(p), both[0], both[1]);
            }
        }
        Bitmap made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        made.setPixels(px, 0, w, 0, 0, w, h);
        return made;
    }

    // ---------- GFPGAN: each face is turned upright, repaired at 512 and put back ----------

    /** Where the eyes and mouth corners sit in a 512 face crop the model was trained on: image-left first. */
    private static final float[][] TEMPLATE = {{192.98f, 239.95f}, {318.90f, 240.19f}, {201.26f, 371.41f}, {313.09f, 371.15f}};

    /** The turn, size and shift that best takes the found points onto the template. */
    private static Matrix align(float[][] from) {
        float mx = 0, my = 0, nx = 0, ny = 0;
        for (int i = 0; i < from.length; i++) { mx += from[i][0]; my += from[i][1]; nx += TEMPLATE[i][0]; ny += TEMPLATE[i][1]; }
        mx /= from.length; my /= from.length; nx /= from.length; ny /= from.length;
        float a = 0, b = 0, size = 0;
        for (int i = 0; i < from.length; i++) {
            float x = from[i][0] - mx, y = from[i][1] - my, u = TEMPLATE[i][0] - nx, v = TEMPLATE[i][1] - ny;
            a += x * u + y * v;
            b += x * v - y * u;
            size += x * x + y * y;
        }
        a /= size;
        b /= size;
        Matrix out = new Matrix();
        out.setValues(new float[]{a, -b, nx - a * mx + b * my, b, a, ny - b * mx - a * my, 0, 0, 1});
        return out;
    }

    private static float[][] points(Face f) {
        int[] kinds = {FaceLandmark.LEFT_EYE, FaceLandmark.RIGHT_EYE, FaceLandmark.MOUTH_LEFT, FaceLandmark.MOUTH_RIGHT};
        float[][] p = new float[4][];
        for (int i = 0; i < 4; i++) {
            FaceLandmark mark = f.getLandmark(kinds[i]);
            if (mark == null) return null;
            p[i] = new float[]{mark.getPosition().x, mark.getPosition().y};
        }
        for (int i = 0; i < 4; i += 2)
            if (p[i][0] > p[i + 1][0]) { float[] swap = p[i]; p[i] = p[i + 1]; p[i + 1] = swap; }
        return p;
    }

    /** Null when no face was found. */
    static Bitmap faces(Context c, Bitmap source, float strength) throws Exception {
        Models.Model m = Models.tool("gfpgan");
        Bitmap picture = Fx.fitInside(source, 2000).copy(Bitmap.Config.ARGB_8888, true);
        List<Face> found = com.google.android.gms.tasks.Tasks.await(FaceDetection.getClient(new FaceDetectorOptions.Builder()
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).build())
                .process(InputImage.fromBitmap(picture, 0)));
        int n = 512, repaired = 0;
        for (Face face : found) {
            float[][] p = points(face);
            if (p == null || repaired >= 6) continue;
            Matrix to = align(p), back = new Matrix();
            if (!to.invert(back)) continue;
            Bitmap crop = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas cc = new Canvas(crop);
            cc.drawColor(0xFF808080);
            cc.drawBitmap(picture, to, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            float[] half = {.5f, .5f, .5f};
            float[] r = one(c, m, planes(pixels(crop), half, half), new long[]{1, 3, n, n}, 3 * n * n);
            int[] out = new int[n * n];
            for (int y = 0; y < n; y++)
                for (int x = 0; x < n; x++) {
                    int i = y * n + x;
                    float edge = Math.min(1, Math.max(0, (Math.min(Math.min(x, n - 1 - x), Math.min(y, n - 1 - y)) - 12) / 56f));
                    out[i] = Math.round(255 * edge * strength) << 24 | byteOf((r[i] + 1) / 2) << 16
                            | byteOf((r[n * n + i] + 1) / 2) << 8 | byteOf((r[2 * n * n + i] + 1) / 2);
                }
            crop.setPixels(out, 0, n, 0, 0, n, n);
            new Canvas(picture).drawBitmap(crop, back, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            repaired++;
        }
        return repaired == 0 ? null : picture;
    }

    // ---------- Depth Anything: how near each point is, 0 far .. 1 near ----------

    static final int DEPTH = 518;

    static float[] depth(Context c, Bitmap source) throws Exception {
        Models.Model m = Models.tool("depth");
        int n = DEPTH;
        int[] px = pixels(Bitmap.createScaledBitmap(source, n, n, true));
        float[] d = one(c, m, planes(px, new float[]{.485f, .456f, .406f}, new float[]{.229f, .224f, .225f}), new long[]{1, 3, n, n}, n * n);
        float low = 1e9f, high = -1e9f;
        for (float v : d) { low = Math.min(low, v); high = Math.max(high, v); }
        float range = Math.max(1e-6f, high - low);
        for (int i = 0; i < d.length; i++) d[i] = (d[i] - low) / range;
        return d;
    }
}
