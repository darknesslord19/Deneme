package app.darknes.designlab;

import android.graphics.Bitmap;
import android.widget.Toast;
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
        Toast.makeText(a, "Finding the subject…", Toast.LENGTH_SHORT).show();
        Bitmap in = b.getConfig() == Bitmap.Config.ARGB_8888 ? b : b.copy(Bitmap.Config.ARGB_8888, false);
        SubjectSegmentation.getClient(new SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
                .process(InputImage.fromBitmap(in, 0))
                .addOnSuccessListener(r -> {
                    if (r.getForegroundBitmap() != null) done.accept(r.getForegroundBitmap());
                    else failed.run();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(a, "AI model not ready: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    failed.run();
                });
    }

    static void readText(MainActivity a, Bitmap b, Consumer<String> done) {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                .process(InputImage.fromBitmap(b, 0))
                .addOnSuccessListener(t -> done.accept(t.getText()))
                .addOnFailureListener(e -> Toast.makeText(a, "Could not read the text", Toast.LENGTH_SHORT).show());
    }
}
