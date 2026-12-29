package app.darknes.designlab;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.function.Consumer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/** The downloadable background removal models: what they are, fetching them, and running them on the phone. */
final class Models {
    static final class Model {
        final String id, name, about, tag, license, url, sha256, icon;
        final long size;
        final int side, quality, speed;
        final float[] mean, std;
        Model(String id, String name, String about, String tag, String license, long size, String url, String sha256,
              int side, float[] mean, float[] std, int quality, int speed, String icon) {
            this.id = id; this.name = name; this.about = about; this.tag = tag; this.license = license;
            this.size = size; this.url = url; this.sha256 = sha256; this.side = side;
            this.mean = mean; this.std = std; this.quality = quality; this.speed = speed; this.icon = icon;
        }
    }

    private static final float[] IMAGENET = {.485f, .456f, .406f}, IMAGENET_D = {.229f, .224f, .225f}, HALF = {.5f, .5f, .5f};

    static final Model[] ALL = {
            new Model("birefnet", "BiRefNet Lite", "Saç, tüy ve ince kenarlarda en iyisi", "Önerilen", "MIT", 80353891L,
                    "https://huggingface.co/sohak-gg/clearcut-birefnet-lite-mobile/resolve/main/birefnet_lite_mobile.onnx",
                    "e45685d797a4424d9aff5e194e13fe55c4b981332afd10bd0550027feda909fa", 1024, IMAGENET, IMAGENET_D, 95, 30, "magic"),
            new Model("modnet", "MODNet", "İnsan ve portre fotoğrafları", "Portre", "Apache 2.0", 25888640L,
                    "https://huggingface.co/Xenova/modnet/resolve/main/onnx/model.onnx",
                    "07c308cf0fc7e6e8b2065a12ed7fc07e1de8febb7dc7839d7b7f15dd66584df9", 512, HALF, HALF, 75, 65, "face"),
            new Model("u2netp", "U²-Net Lite", "Çok küçük ve hızlı, kenarlar kaba", "Küçük", "Apache 2.0", 4574861L,
                    "https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx",
                    "309c8469258dda742793dce0ebea8e6dd393174f89934733ecc8b14c76f4ddd8", 320, IMAGENET, IMAGENET_D, 40, 100, "feather")};

    /** Tells hair, skin and clothes apart for automatic colouring (Google MediaPipe, ONNX conversion). */
    static final Model PARTS = new Model("parts", "Portre parçaları", "Saç, ten, kıyafet ve arka planı ayırır", "Portre", "Apache 2.0", 16454497L,
            "https://huggingface.co/FreeHugsForRobots/ps-skin-seg/resolve/main/selfie_multiclass_256x256.onnx",
            "13961350bb2099688eb96182ffe26f24eb12c77b1df278a2ec95bbdc923136e1", 0, null, null, 85, 90, "face");

    /** Models of the photo tools. Sizes and hashes are those listed where each file is published. */
    static final Model[] TOOLS = {
            new Model("esrgan", "Real-ESRGAN", "AI piksel artırma", "Büyütme", "BSD-3", 4866420L,
                    "https://huggingface.co/momoapps/optimix-models/resolve/main/realesr-general-x4v3.onnx",
                    "7b10e80021ec3e0ff35017ae5022791879d93a799b2e201e1010a37510202266", 0, null, null, 90, 60, "up"),
            new Model("depth", "Depth Anything V2", "3D fotoğraf ve derinlik", "3D", "Apache 2.0", 27258801L,
                    "https://huggingface.co/onnx-community/depth-anything-v2-small/resolve/main/onnx/model_quantized.onnx",
                    "fcf51f1b230362b28690bb9d1809bf0431f29cad20534e3f589bd7285547f20d", 0, null, null, 85, 60, "cube"),
            new Model("ddcolor", "DDColor", "Siyah beyazı renklendirme", "Renk", "Apache 2.0", 56619279L,
                    "https://huggingface.co/momoapps/optimix-models/resolve/main/ddcolor-paper-tiny-int8.onnx",
                    "29f3a5f5f794959faebaf034a142c34712833623f9ce672f6ef8f0a8ae8e5f5a", 0, null, null, 80, 45, "color"),
            new Model("gfpgan", "GFPGAN", "Yüz onarma", "Onarım", "Apache 2.0", 85567123L,
                    "https://huggingface.co/momoapps/optimix-models/resolve/main/gfpgan-v1.4-int8.onnx",
                    "9771b4b4eb9568d4458bbee4ebb59ef9380827a6f91a5814603b08bf356db91b", 0, null, null, 90, 30, "face"),
            new Model("lama", "LaMa", "Akıllı nesne silme", "Silme", "Apache 2.0", 208044816L,
                    "https://huggingface.co/Carve/LaMa-ONNX/resolve/main/lama_fp32.onnx",
                    "1faef5301d78db7dda502fe59966957ec4b79dd64e16f03ed96913c7a4eb68d6", 0, null, null, 95, 30, "heal")};

    static Model tool(String id) {
        if (id.equals(PARTS.id)) return PARTS;
        for (Model m : TOOLS) if (m.id.equals(id)) return m;
        throw new IllegalArgumentException(id);
    }

    static void rest() {
        MAIN.removeCallbacks(RELEASE);
        MAIN.postDelayed(RELEASE, 120_000);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile String loading;           // id of the model being downloaded
    private static volatile boolean cancel;
    private static volatile long received;
    static Runnable changed;                          // the open models screen, told about progress

    private static SharedPreferences box(Context c) { return c.getSharedPreferences("models", Context.MODE_PRIVATE); }

    static File file(Context c, Model m) {
        File d = new File(c.getFilesDir(), "models");
        d.mkdirs();
        return new File(d, m.id + ".onnx");
    }

    static boolean has(Context c, Model m) { return file(c, m).length() == m.size; }

    /** The chosen downloadable model, or null for the built-in one. */
    static Model active(Context c) {
        String id = box(c).getString("use", "");
        for (Model m : ALL) if (m.id.equals(id) && has(c, m)) return m;
        return null;
    }

    static void use(Context c, Model m) { box(c).edit().putString("use", m == null ? "" : m.id).apply(); }

    static void remove(Context c, Model m) {
        file(c, m).delete();
        if (box(c).getString("use", "").equals(m.id)) use(c, null);
    }

    static boolean loading(Model m) { return m.id.equals(loading); }
    static long received() { return received; }
    static void cancel() { cancel = true; }

    private static void tell() { MAIN.post(() -> { if (changed != null) changed.run(); }); }

    static void download(MainActivity a, Model m) {
        if (loading != null) { a.toast("Önce süren indirme bitsin"); return; }
        Context c = a.getApplicationContext();
        if (c.getFilesDir().getUsableSpace() < m.size + 100_000_000L) { a.toast("Telefonda yeterli boş alan yok"); return; }
        loading = m.id;
        cancel = false;
        received = 0;
        tell();
        new Thread(() -> {
            File part = new File(file(c, m).getPath() + ".part");
            String problem = null;
            try {
                HttpURLConnection link = (HttpURLConnection) new URL(m.url).openConnection();
                link.setConnectTimeout(20_000);
                link.setReadTimeout(60_000);
                link.setRequestProperty("user-agent", "DesignLab");
                if (link.getResponseCode() != 200) throw new IOException("sunucu " + link.getResponseCode());
                MessageDigest sum = MessageDigest.getInstance("SHA-256");
                try (InputStream in = link.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                    byte[] buf = new byte[65536];
                    long shown = 0;
                    for (int n; !cancel && (n = in.read(buf)) > 0; ) {
                        out.write(buf, 0, n);
                        sum.update(buf, 0, n);
                        received += n;
                        if (received > m.size) throw new IOException("dosya beklenenden büyük");
                        if (received - shown > 500_000) { shown = received; tell(); }
                    }
                }
                if (!cancel) {
                    StringBuilder hex = new StringBuilder();
                    for (byte b : sum.digest()) hex.append(String.format("%02x", b & 255));
                    if (!hex.toString().equals(m.sha256)) throw new IOException("dosya doğrulanamadı");
                    if (!part.renameTo(file(c, m))) throw new IOException("dosya kaydedilemedi");
                }
            } catch (Exception e) {
                problem = "İndirilemedi: " + e.getMessage();
            }
            part.delete();
            loading = null;
            String said = problem != null ? problem : cancel ? "İndirme iptal edildi" : m.name + " indirildi";
            MAIN.post(() -> { if (!a.isDestroyed()) a.toast(said); });
            tell();
        }).start();
    }

    /** The same answer as Ai.mask: how sure the model is for each pixel, 0..1. */
    static void run(MainActivity a, Model m, Bitmap b, Consumer<float[]> done, Consumer<String> failed) {
        ActivityManager.MemoryInfo free = new ActivityManager.MemoryInfo();
        ((ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(free);
        if (m.side > 512 && free.availMem < 1_300_000_000L) {
            failed.accept(m.name + " için boş bellek yetmiyor.");
            return;
        }
        a.toast(m.name + " çalışıyor…");
        long begun = android.os.SystemClock.elapsedRealtime();
        new Thread(() -> {
            float[] out = null;
            String why = m.name + " çalışmadı.";
            try {
                out = infer(file(a, m), m, b);
                float most = 0;
                for (float v : out) most = Math.max(most, v);
                if (most < .5f) { out = null; why = "Konu bulunamadı."; }
            } catch (Exception | OutOfMemoryError | UnsatisfiedLinkError e) {
                android.util.Log.e("DesignLab", "model " + m.id, e);
            }
            float[] result = out;
            String problem = why;
            MAIN.post(() -> {
                if (a.isDestroyed()) return;
                if (result != null) {
                    a.toast(m.name + ": " + Math.max(1, (android.os.SystemClock.elapsedRealtime() - begun) / 1000) + " sn");
                    done.accept(result);
                }
                else failed.accept(problem);
            });
        }).start();
    }

    // Loading the model takes seconds, so it stays ready for two minutes after the last picture.
    private static OrtSession kept;
    private static String keptId = "";
    private static final Runnable RELEASE = () -> new Thread(Models::close).start();

    static synchronized OrtSession session(OrtEnvironment env, File model, String id) throws Exception {
        if (kept != null && keptId.equals(id)) return kept;
        close();
        try (OrtSession.SessionOptions o = new OrtSession.SessionOptions()) {
            o.setIntraOpNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
            o.setCPUArenaAllocator(false);              // the large model would otherwise keep far more memory
            o.setMemoryPatternOptimization(false);
            o.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
            kept = env.createSession(model.getPath(), o);
            keptId = id;
            return kept;
        }
    }

    private static synchronized void close() {
        try { if (kept != null) kept.close(); } catch (Exception ignored) { }
        kept = null;
        keptId = "";
    }

    private static synchronized float[] infer(File model, Model m, Bitmap b) throws Exception {
        int n = m.side, w = b.getWidth(), h = b.getHeight();
        Bitmap small = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(small);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(b, null, new Rect(0, 0, n, n), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[n * n];
        small.getPixels(px, 0, n, 0, 0, n, n);
        FloatBuffer in = ByteBuffer.allocateDirect(3 * n * n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int c = 0; c < 3; c++)
            for (int v : px) in.put(((v >> (16 - 8 * c) & 255) / 255f - m.mean[c]) / m.std[c]);
        in.rewind();
        float[] small1 = new float[n * n];
        OrtEnvironment env = OrtEnvironment.getEnvironment();
        MAIN.removeCallbacks(RELEASE);
        try {
            OrtSession session = session(env, model, m.id);
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, in, new long[]{1, 3, n, n});
                 OrtSession.Result result = session.run(Collections.singletonMap(session.getInputNames().iterator().next(), tensor))) {
                ((OnnxTensor) result.get(0)).getFloatBuffer().get(small1);
            }
        } catch (Exception | OutOfMemoryError e) {
            close();
            throw e;
        }
        MAIN.postDelayed(RELEASE, 120_000);
        if (m.id.equals("u2netp")) {                     // its output is stretched to the full range
            float low = 1e9f, high = -1e9f;
            for (float v : small1) { low = Math.min(low, v); high = Math.max(high, v); }
            float range = Math.max(1e-6f, high - low);
            for (int i = 0; i < small1.length; i++) small1[i] = (small1[i] - low) / range;
        }
        float[] out = new float[w * h];
        for (int y = 0; y < h; y++) {
            float sy = Math.max(0, Math.min(n - 1, (y + .5f) * n / h - .5f));
            int y0 = (int) sy, y1 = Math.min(n - 1, y0 + 1);
            float fy = sy - y0;
            for (int x = 0; x < w; x++) {
                float sx = Math.max(0, Math.min(n - 1, (x + .5f) * n / w - .5f));
                int x0 = (int) sx, x1 = Math.min(n - 1, x0 + 1);
                float fx = sx - x0;
                float top = small1[y0 * n + x0] * (1 - fx) + small1[y0 * n + x1] * fx;
                float low = small1[y1 * n + x0] * (1 - fx) + small1[y1 * n + x1] * fx;
                out[y * w + x] = Math.max(0, Math.min(1, top * (1 - fy) + low * fy));
            }
        }
        return out;
    }
}
