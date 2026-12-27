package app.darknes.designlab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The pictures that come with the app (assets/library): backgrounds, computed for this app. */
final class Pack {
    static final String[][] BACKGROUNDS = {{"", "Tümü"}, {"gradient", "Gradyanlar"}, {"studio", "Stüdyo"}, {"podium", "Podyumlar"},
            {"paper", "Kağıt"}, {"pattern", "Desenler"}, {"comic", "Çizgi roman"}, {"light", "Işık"}, {"layer", "Katmanlar"},
            {"texture", "Dokular"}, {"sky", "Gökyüzü"}};
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final android.util.LruCache<String, Bitmap> THUMBS = new android.util.LruCache<String, Bitmap>(12 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    /** Names in a folder, those of one group only when it is given ("sky" matches "10sky_…"). */
    static List<String> names(Context c, String folder, String group) {
        List<String> out = new ArrayList<>();
        try {
            String[] all = c.getAssets().list("library/" + folder);
            java.util.Arrays.sort(all);
            for (String f : all) {
                if (!f.endsWith(".webp") || f.endsWith("_t.webp")) continue;
                if (group.isEmpty() || f.matches("\\d+" + group + "_.*")) out.add(folder + "/" + f.substring(0, f.length() - 5));
            }
        } catch (IOException e) {
            android.util.Log.e("DesignLab", "library", e);
        }
        return out;
    }

    static Bitmap open(Context c, String file) {
        try (InputStream in = c.getAssets().open("library/" + file + ".webp")) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            android.util.Log.e("DesignLab", "library", e);
            return null;
        }
    }

    /** Puts the small picture into the view, decoding it off the screen's thread. */
    static void thumb(ImageView into, String name) {
        into.setTag(name);
        Bitmap ready = THUMBS.get(name);
        if (ready != null) { into.setImageBitmap(ready); return; }
        Context c = into.getContext().getApplicationContext();
        WORKER.execute(() -> {
            Bitmap made = open(c, name + "_t");
            if (made == null) return;
            THUMBS.put(name, made);
            into.post(() -> { if (name.equals(into.getTag())) into.setImageBitmap(made); });
        });
    }

    /** The background chooser under the canvas; ✕ takes the choice back. */
    static void backgrounds(MainActivity a) {
        LinearLayout body = a.open("Görseller");
        HorizontalScrollView chipScroll = new HorizontalScrollView(a), rowScroll = new HorizontalScrollView(a);
        chipScroll.setHorizontalScrollBarEnabled(false);
        rowScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.row(a), row = Ui.row(a);
        chipScroll.addView(chips);
        rowScroll.addView(row);
        body.addView(chipScroll);
        body.addView(rowScroll, -1, Ui.dp(a, 84));
        int[] at = {0};
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            chips.removeAllViews();
            row.removeAllViews();
            rowScroll.scrollTo(0, 0);
            for (int i = 0; i < BACKGROUNDS.length; i++) {
                int k = i;
                TextView t = Ui.text(a, BACKGROUNDS[i][1], 13);
                t.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
                t.setBackground(at[0] == i ? Ui.round(a, Ui.LIGHT, 14) : Ui.border(a, Ui.BAR, 14));
                t.setOnClickListener(x -> { at[0] = k; fill[0].run(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
                p.setMargins(0, Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8));
                chips.addView(t, p);
            }
            for (String name : names(a, "bg", BACKGROUNDS[at[0]][0])) {
                ImageView i = new ImageView(a);
                i.setScaleType(ImageView.ScaleType.CENTER_CROP);
                i.setBackground(Ui.round(a, Ui.BAR, 14));
                i.setClipToOutline(true);
                thumb(i, name);
                i.setOnClickListener(x -> {
                    Bitmap full = open(a, name);
                    if (full != null) a.setBackdrop(full);
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(a, 76), Ui.dp(a, 76));
                p.setMargins(0, 0, Ui.dp(a, 8), 0);
                row.addView(i, p);
            }
        };
        fill[0].run();
    }
}
