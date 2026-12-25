package app.darknes.designlab;

import android.graphics.Bitmap;
import java.util.List;
import java.util.function.Consumer;

/** Who is waiting for pictures from the gallery. */
final class Pick {
    static Consumer<List<Bitmap>> waiting;
}
