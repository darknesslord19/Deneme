package app.darknes.designlab;

import android.graphics.Bitmap;
import android.widget.Toast;
import com.google.android.gms.common.moduleinstall.InstallStatusListener;
import com.google.android.gms.common.moduleinstall.ModuleInstall;
import com.google.android.gms.common.moduleinstall.ModuleInstallClient;
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest;
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter;
import java.nio.FloatBuffer;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.function.Consumer;

/** On-device Google ML Kit models. */
final class Ai {
    /** Cut-out of the main subject, same size as the input. */
    static void subject(MainActivity a, Bitmap b, Consumer<Bitmap> done, Runnable failed) {
        Models.Model own = Models.active(a);
        if (own != null) {
            Models.run(a, own, b, sure -> {
                int w = b.getWidth(), h = b.getHeight();
                int[] px = new int[w * h];
                b.getPixels(px, 0, w, 0, 0, w, h);
                for (int i = 0; i < px.length; i++)
                    px[i] = (px[i] & 0xFFFFFF) | Math.round((px[i] >>> 24) * sure[i]) << 24;
                done.accept(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true));
            }, why -> { a.toast(why); failed.run(); });
            return;
        }
        Bitmap in = b.getConfig() == Bitmap.Config.ARGB_8888 ? b : b.copy(Bitmap.Config.ARGB_8888, false);
        ready(a, client(new SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()), seg ->
                seg.process(InputImage.fromBitmap(in, 0))
                        .addOnSuccessListener(r -> {
                            if (r.getForegroundBitmap() != null) done.accept(r.getForegroundBitmap());
                            else failed.run();
                        })
                        .addOnFailureListener(e -> failed.run()), reason -> failed.run());
    }

    /** How sure the model is that each pixel belongs to the subject, 0..1. */
    static void mask(MainActivity a, Bitmap b, Consumer<float[]> done, Consumer<String> failed) {
        Models.Model own = Models.active(a);
        if (own != null) {
            Models.run(a, own, b, done, failed);
            return;
        }
        int n = b.getWidth() * b.getHeight();
        ready(a, client(new SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build()), seg ->
                seg.process(InputImage.fromBitmap(b, 0))
                        .addOnSuccessListener(r -> {
                            FloatBuffer f = r.getForegroundConfidenceMask();
                            if (f == null) { failed.accept("Konu bulunamadı."); return; }
                            float[] out = new float[n];
                            f.rewind();
                            f.get(out, 0, Math.min(n, f.remaining()));
                            float most = 0;
                            for (float v : out) most = Math.max(most, v);
                            if (most < .5f) failed.accept("Konu bulunamadı.");
                            else done.accept(out);
                        })
                        .addOnFailureListener(e -> failed.accept("AI çalışmadı.")), failed);
    }

    private static SubjectSegmenter client(SubjectSegmenterOptions options) { return SubjectSegmentation.getClient(options); }

    /** The model is fetched by Google Play services the first time; wait for it. */
    private static void ready(MainActivity a, SubjectSegmenter seg, Consumer<SubjectSegmenter> use, Consumer<String> failed) {
        ModuleInstallClient modules = ModuleInstall.getClient(a);
        modules.areModulesAvailable(seg)
                .addOnSuccessListener(r -> {
                    if (r.areModulesAvailable()) {
                        a.toast("Konu aranıyor…");
                        use.accept(seg);
                        return;
                    }
                    a.toast("AI modeli indiriliyor (bir kereye mahsus, internet gerekir)…");
                    boolean[] once = {false};
                    InstallStatusListener[] listener = new InstallStatusListener[1];
                    listener[0] = update -> {
                        int state = update.getInstallState();
                        if (once[0]) return;
                        if (state == ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED) {
                            once[0] = true;
                            modules.unregisterListener(listener[0]);
                            use.accept(seg);
                        } else if (state == ModuleInstallStatusUpdate.InstallState.STATE_FAILED
                                || state == ModuleInstallStatusUpdate.InstallState.STATE_CANCELED) {
                            once[0] = true;
                            modules.unregisterListener(listener[0]);
                            failed.accept("Model indirilemedi.");
                        }
                    };
                    modules.installModules(ModuleInstallRequest.newBuilder().addApi(seg).setListener(listener[0]).build())
                            .addOnSuccessListener(done -> {
                                if (done.areModulesAlreadyInstalled() && !once[0]) { once[0] = true; use.accept(seg); }
                            })
                            .addOnFailureListener(e -> failed.accept("Model indirilemedi."));
                })
                .addOnFailureListener(e -> failed.accept("Google Play hizmetleri kullanılamıyor."));
    }

    static void readText(MainActivity a, Bitmap b, Consumer<String> done) {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                .process(InputImage.fromBitmap(b, 0))
                .addOnSuccessListener(t -> done.accept(t.getText()))
                .addOnFailureListener(e -> Toast.makeText(a, T.t("Yazı okunamadı"), Toast.LENGTH_SHORT).show());
    }
}
