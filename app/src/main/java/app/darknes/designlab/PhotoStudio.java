package app.darknes.designlab;

import android.graphics.*;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Adjustments, ready looks, effects and colour tools on one picture, with a live preview. */
final class PhotoStudio {
    static final int ADJUST = 0, LOOKS = 1, EFFECTS = 2, COLOUR = 3;
    private static final String[] TITLES = {"Ayarla", "Filtreler", "Efektler", "Profesyonel Renk"};
    private static final String[] MARKS = {"sliders", "tint", "glow", "palette"};
    private static final String[] TOOLS = {"Eğriler", "HSL", "RGB kanalları", "Renk dengesi", "Seçici renk",
            "Beyaz ayarı", "Gradient harita", "Renk eşleme", "LUT"};

    private final MainActivity a;
    private final Layer layer;
    private final Screen s;
    private final int tab;
    private final Tone.State state = new Tone.State();
    private Bitmap small;                       // the preview source
    private int[] source;
    private int w, h;
    private final Bitmap shown;
    private final BoardView view;
    private final LinearLayout options;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean busy, stale, before, showHistogram, flipX, flipY, picking;
    private int[][] histogram;
    private int tool, band, range, channel;
    private Bitmap secondPicture;

    static void open(MainActivity a, Layer l, int tab) { new PhotoStudio(a, l, tab); }

    private PhotoStudio(MainActivity a, Layer l, int tab) {
        this.a = a;
        this.tab = tab;
        layer = l;
        s = new Screen(a, MARKS[tab], TITLES[tab]);
        small = Fx.fitInside(l.image, 900).copy(Bitmap.Config.ARGB_8888, false);
        w = small.getWidth();
        h = small.getHeight();
        source = Fx.pixels(small);
        shown = small.copy(Bitmap.Config.ARGB_8888, true);
        shown.setHasAlpha(true);
        view = new BoardView(a, shown);
        view.zoomable = true;
        view.margin = .95f;
        view.overlay = this::histogramOverlay;
        view.touch = this::touch;
        s.work.addView(view);
        s.headButton("eye", () -> { before = !before; redraw(); });
        s.headButton("reset", this::reset);
        options = s.column();
        s.controls.addView(options);
        s.done = this::keep;
        s.dialog.setOnDismissListener(x -> worker.shutdown());
        fill();
        s.show();
        redraw();
    }

    // ---------- controls ----------

    private void fill() {
        options.removeAllViews();
        s.into = options;
        if (tab == ADJUST) {
            s.chips(new String[]{"Otomatik düzelt", "Yatay çevir", "Dikey çevir", "Histogram"}, i -> {
                if (i == 0) state.auto = !state.auto;
                else if (i == 1) flip(true);
                else if (i == 2) flip(false);
                else showHistogram = !showHistogram;
                redraw();
            });
            for (int i = 0; i < Tone.ADJUST.length; i++) {
                final int k = i;
                if (Tone.HIGH[i] == 180) ImageTools.hueSlider(s, Tone.ADJUST[i], state.adj[i], v -> { state.adj[k] = v; redraw(); });
                else s.slider(Tone.ADJUST[i], Tone.LOW[i], Tone.HIGH[i], state.adj[i], v -> { state.adj[k] = v; redraw(); });
            }
        } else if (tab == LOOKS) {
            options.addView(cards(Tone.LOOKS, state.look, false));
            if (state.look >= 0) s.slider("Yoğunluk", 0, 100, state.lookAmount, v -> { state.lookAmount = v; redraw(); });
        } else if (tab == EFFECTS) {
            options.addView(cards(Tone.EFFECTS, state.effect, true));
            int e = state.effect;
            if (e < 0) return;
            s.slider("Güç", 0, 100, state.amount, v -> { state.amount = v; redraw(); });
            if (e == Tone.MOTION || e == Tone.SPLIT || e == Tone.LEAK) s.slider("Açı", -180, 180, state.angle, v -> { state.angle = v; redraw(); });
            if (e == Tone.GLITCH || e == Tone.BOKEH) s.slider("Desen", 0, 60, state.angle, v -> { state.angle = v; redraw(); });
            if (e == Tone.FLARE) options.addView(s.text("Işığın yerini resme dokunup sürükleyerek seç.", 12));
            if (e == Tone.DOUBLE) s.chips(new String[]{"İkinci resmi seç"}, i -> pickSecond());
        } else colourControls();
    }

    /** A row of small previews. */
    private View cards(String[] names, int selected, boolean effects) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = s.row();
        Bitmap tiny = Fx.fitInside(small, 150).copy(Bitmap.Config.ARGB_8888, false);
        int tw = tiny.getWidth(), th = tiny.getHeight();
        int[] px = Fx.pixels(tiny);
        for (int i = -1; i < names.length; i++) {
            final int k = i;
            LinearLayout cell = s.column();
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView picture = new ImageView(a);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setImageBitmap(tiny);
            picture.setPadding(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            picture.setBackground(s.round(selected == i ? Ui.GREEN : Ui.CHIP, 12));
            if (i >= 0 && !worker.isShutdown()) worker.execute(() -> {
                Tone.State one = new Tone.State();
                if (effects) { one.effect = k; one.amount = 70; }
                else one.look = k;
                Bitmap made = Fx.of(Tone.apply(px, tw, th, one), tw, th);
                ui.post(() -> picture.setImageBitmap(made));
            });
            cell.addView(picture, s.dp(70), s.dp(78));
            TextView name = s.text(i < 0 ? "Yok" : names[i], 11);
            name.setSingleLine();
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            cell.addView(name, s.dp(74), -2);
            cell.setOnClickListener(v -> {
                if (effects) {
                    state.effect = k;
                    if (k == Tone.DOUBLE && state.second == null) pickSecond();
                } else state.look = k;
                int at = hs.getScrollX();
                fill();
                View again = options.getChildAt(0);
                again.post(() -> again.scrollTo(at, 0));
                redraw();
            });
            row.addView(cell, s.dp(80), -2);
        }
        hs.addView(row);
        return hs;
    }

    private void colourControls() {
        String[] names = TOOLS.clone();
        names[tool] = "✓ " + names[tool];
        s.chips(names, i -> { tool = i; picking = false; fill(); });
        if (tool == 0) {
            String[] channels = {"Tümü", "Kırmızı", "Yeşil", "Mavi"};
            channels[channel] = "✓ " + channels[channel];
            s.chips(channels, i -> { channel = i; fill(); });
            options.addView(new Curve(), -1, s.dp(200));
            options.addView(s.text("Noktayı sürükle; boş yere dokunursan nokta eklenir, kutunun dışına atarsan silinir.", 12));
            s.chips(new String[]{"ACV eğrisi yükle"}, i -> a.pickFile(uri -> {
                try (java.io.InputStream in = a.getContentResolver().openInputStream(uri)) {
                    state.curves = AdobeRead.acv(Adobe.all(in));
                    fill();
                    redraw();
                } catch (Exception e) {
                    a.toast("Bu dosya okunamadı (.acv seç)");
                }
            }));
        } else if (tool == 1 || tool == 4) {
            options.addView(bands());
            int[] v = tool == 1 ? state.hsl[band] : state.selective[band];
            String[] labels = tool == 1 ? new String[]{"Ton", "Doygunluk", "Açıklık"} : new String[]{"Cyan", "Magenta", "Sarı", "Siyah"};
            for (int i = 0; i < labels.length; i++) {
                final int k = i;
                s.slider(labels[i], -100, 100, v[i], p -> { v[k] = p; redraw(); });
            }
        } else if (tool == 2) {
            String[] labels = {"Kırmızı kanalı", "Yeşil kanalı", "Mavi kanalı"};
            for (int i = 0; i < 3; i++) {
                final int k = i;
                s.slider(labels[i], -100, 100, state.channels[i], p -> { state.channels[k] = p; redraw(); });
            }
        } else if (tool == 3) {
            String[] ranges = {"Gölgeler", "Orta tonlar", "Aydınlıklar"};
            ranges[range] = "✓ " + ranges[range];
            s.chips(ranges, i -> { range = i; fill(); });
            String[] labels = {"Cyan  ↔  Kırmızı", "Magenta  ↔  Yeşil", "Sarı  ↔  Mavi"};
            for (int i = 0; i < 3; i++) {
                final int k = i;
                s.slider(labels[i], -100, 100, state.balance[range][i], p -> { state.balance[range][k] = p; redraw(); });
            }
        } else if (tool == 5) {
            s.chips(new String[]{"Otomatik", "Gri noktaya dokun", "Sıfırla"}, i -> {
                picking = i == 1;
                if (i == 0) state.white = Tone.neutral(source);
                else if (i == 2) state.white = new float[]{1, 1, 1};
                else a.toast("Resimde beyaz veya gri olması gereken yere dokun");
                redraw();
            });
        } else if (tool == 6) {
            int[][] maps = {null, {0x1B0A40, 0xFF5E7E, 0xFFE29A}, {0x001F3F, 0x39CCCC, 0xF4FFFF}, {0x14240F, 0x4C6B3A, 0xE9F5C8},
                    {0x000000, 0xB3001B, 0xFFD166}, {0x2B1055, 0x7597DE}, {0x0F2027, 0xD4AF37, 0xFFF8E7}};
            String[] labels = {"Yok", "Gün batımı", "Okyanus", "Orman", "Ateş", "Gece", "Altın"};
            s.chips(labels, i -> { state.map = maps[i]; redraw(); });
            s.slider("Güç", 0, 100, state.mapAmount, p -> { state.mapAmount = p; redraw(); });
        } else if (tool == 7) {
            options.addView(s.text("Renklerini beğendiğin bir resim seç; bu resim ona benzetilir.", 12));
            s.chips(new String[]{"Örnek resim seç", "Kaldır"}, i -> {
                if (i == 1) { state.match = null; redraw(); return; }
                a.pickPictures(false, list -> {
                    if (list.isEmpty()) return;
                    state.match = Tone.stats(Fx.pixels(Fx.fitInside(list.get(0), 500).copy(Bitmap.Config.ARGB_8888, false)));
                    redraw();
                });
            });
            s.slider("Güç", 0, 100, state.matchAmount, p -> { state.matchAmount = p; redraw(); });
        } else {
            options.addView(s.text(state.lut == null ? "Bir .cube LUT dosyası yükle." : "LUT yüklü.", 12));
            s.chips(new String[]{".cube dosyası seç", "Kaldır"}, i -> {
                if (i == 1) { state.lut = null; fill(); redraw(); return; }
                a.pickText(text -> {
                    int[] size = {0};
                    float[] table = Tone.cube(text, size);
                    if (table == null) { a.toast("Bu dosya 3D .cube LUT değil"); return; }
                    state.lut = table;
                    state.lutSize = size[0];
                    fill();
                    redraw();
                });
            });
            s.slider("Güç", 0, 100, state.lutAmount, p -> { state.lutAmount = p; redraw(); });
        }
    }

    private View bands() {
        LinearLayout row = s.row();
        int[] dots = {0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF8E24AA, 0xFFEC407A};
        for (int i = 0; i < dots.length; i++) {
            final int k = i;
            View dot = new View(a);
            android.graphics.drawable.GradientDrawable g = s.round(dots[i], 20);
            if (i == band) g.setStroke(s.dp(3), Ui.INK);
            dot.setBackground(g);
            dot.setContentDescription(Tone.BANDS[i]);
            dot.setOnClickListener(v -> { band = k; fill(); });
            LinearLayout cell = s.row();
            cell.setGravity(Gravity.CENTER);
            cell.addView(dot, s.dp(30), s.dp(30));
            row.addView(cell, new LinearLayout.LayoutParams(0, s.dp(42), 1));
        }
        return row;
    }

    /** The curve of one channel over the histogram. */
    private final class Curve extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int held = -1;
        private final int[][] count = Tone.histogram(source);

        Curve() { super(PhotoStudio.this.a); }

        private float side() { return Math.min(getWidth(), getHeight()) - s.dp(14); }
        private float left() { return (getWidth() - side()) / 2; }

        @Override protected void onDraw(Canvas c) {
            float side = side(), x0 = left(), y0 = s.dp(7);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            c.drawRect(x0, y0, x0 + side, y0 + side, p);
            int which = channel == 0 ? 1 : channel - 1, top = 1;
            for (int i = 1; i < 255; i++) top = Math.max(top, count[which][i]);
            p.setColor(0x33808080);
            for (int i = 0; i < 256; i++) {
                float tall = Math.min(1, count[which][i] / (float) top) * side;
                c.drawRect(x0 + side * i / 256, y0 + side - tall, x0 + side * (i + 1) / 256, y0 + side, p);
            }
            p.setColor(0x22000000);
            for (int i = 1; i < 4; i++) {
                c.drawRect(x0 + side * i / 4, y0, x0 + side * i / 4 + 2, y0 + side, p);
                c.drawRect(x0, y0 + side * i / 4, x0 + side, y0 + side * i / 4 + 2, p);
            }
            int colour = channel == 0 ? Ui.INK : new int[]{0xFFD32F2F, 0xFF2E7D32, 0xFF1565C0}[channel - 1];
            float[] table = Tone.curve(state.curves[channel]);
            Path path = new Path();
            for (int i = 0; i < 256; i++) {
                float x = x0 + side * i / 255, y = y0 + side * (1 - table[i]);
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s.dp(2));
            p.setColor(colour);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            for (float[] q : state.curves[channel]) c.drawCircle(x0 + side * q[0], y0 + side * (1 - q[1]), s.dp(7), p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float side = side(), x = (e.getX() - left()) / side, y = 1 - (e.getY() - s.dp(7)) / side;
            float[][] pts = state.curves[channel];
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                held = -1;
                for (int i = 0; i < pts.length; i++)
                    if (Math.hypot(pts[i][0] - x, pts[i][1] - y) < .1f) held = i;
                if (held < 0 && x > .02f && x < .98f && pts.length < 12) {
                    held = 0;
                    while (held < pts.length && pts[held][0] < x) held++;
                    float[][] more = new float[pts.length + 1][];
                    System.arraycopy(pts, 0, more, 0, held);
                    more[held] = new float[]{x, Math.max(0, Math.min(1, y))};
                    System.arraycopy(pts, held, more, held + 1, pts.length - held);
                    state.curves[channel] = pts = more;
                }
            }
            if (held >= 0 && (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_DOWN)) {
                boolean end = held == 0 || held == pts.length - 1;
                if (!end && (y > 1.2f || y < -.2f)) {
                    float[][] less = new float[pts.length - 1][];
                    System.arraycopy(pts, 0, less, 0, held);
                    System.arraycopy(pts, held + 1, less, held, pts.length - held - 1);
                    state.curves[channel] = less;
                    held = -1;
                } else {
                    float low = held == 0 ? 0 : pts[held - 1][0] + .02f, high = held == pts.length - 1 ? 1 : pts[held + 1][0] - .02f;
                    pts[held][0] = Math.max(low, Math.min(high, x));
                    pts[held][1] = Math.max(0, Math.min(1, y));
                }
                invalidate();
                redraw();
            }
            return true;
        }
    }

    // ---------- picture ----------

    private void touch(int action, float x, float y) {
        if (action == MotionEvent.ACTION_CANCEL) return;
        if (picking && action == MotionEvent.ACTION_UP && x >= 0 && y >= 0 && x < w && y < h) {
            state.white = Tone.neutral(source[(int) y * w + (int) x]);
            picking = false;
            redraw();
        } else if (tab == EFFECTS && state.effect == Tone.FLARE) {
            state.x = Math.max(0, Math.min(1, x / w));
            state.y = Math.max(0, Math.min(1, y / h));
            redraw();
        }
    }

    private void flip(boolean across) {
        if (across) flipX = !flipX;
        else flipY = !flipY;
        small = flipped(small, across, !across);
        source = Fx.pixels(small);
    }

    private static Bitmap flipped(Bitmap b, boolean x, boolean y) {
        if (!x && !y) return b;
        Matrix m = new Matrix();
        m.setScale(x ? -1 : 1, y ? -1 : 1);
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, false).copy(Bitmap.Config.ARGB_8888, false);
    }

    private void pickSecond() {
        a.pickPictures(false, list -> {
            if (list.isEmpty()) return;
            secondPicture = list.get(0);
            state.second = Fx.pixels(cover(secondPicture, w, h));
            redraw();
        });
    }

    private static Bitmap cover(Bitmap b, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        float k = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate((w - b.getWidth() * k) / 2, (h - b.getHeight() * k) / 2);
        new Canvas(out).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    /** Works off the UI thread; while one picture is being made, later changes fold into the next. */
    private void redraw() {
        if (busy) { stale = true; return; }
        if (worker.isShutdown()) return;
        busy = true;
        int[] from = source;
        Tone.State now = state.copy();
        boolean plain = before;
        int width = w, height = h;
        worker.execute(() -> {
            int[] out = plain ? from : Tone.apply(from, width, height, now);
            int[][] count = Tone.histogram(out);
            ui.post(() -> {
                busy = false;
                shown.setPixels(out, 0, width, 0, 0, width, height);
                histogram = count;
                view.invalidate();
                if (stale) { stale = false; redraw(); }
            });
        });
    }

    private void histogramOverlay(Canvas c, Matrix m) {
        if (!showHistogram || histogram == null) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float wide = s.dp(150), tall = s.dp(80), x = s.dp(10), y = s.dp(10);
        p.setColor(0xB3000000);
        c.drawRoundRect(x, y, x + wide, y + tall, s.dp(8), s.dp(8), p);
        int top = 1;
        for (int[] one : histogram) for (int i = 2; i < 254; i++) top = Math.max(top, one[i]);
        int[] colours = {0x99FF5252, 0x9969F0AE, 0x99448AFF};
        for (int k = 0; k < 3; k++) {
            p.setColor(colours[k]);
            for (int i = 0; i < 256; i++) {
                float v = Math.min(1, histogram[k][i] / (float) top) * (tall - s.dp(8));
                c.drawRect(x + wide * i / 256, y + tall - v, x + wide * (i + 1) / 256, y + tall, p);
            }
        }
    }

    private void reset() {
        if (flipX) flip(true);
        if (flipY) flip(false);
        Tone.State fresh = new Tone.State();
        state.adj = fresh.adj; state.curves = fresh.curves; state.hsl = fresh.hsl; state.selective = fresh.selective;
        state.balance = fresh.balance; state.channels = fresh.channels; state.white = fresh.white;
        state.map = null; state.match = null; state.lut = null; state.look = -1; state.effect = -1; state.auto = false;
        fill();
        redraw();
    }

    /** The full picture is made in the background so the screen closes at once. */
    private void keep() {
        Tone.State now = state.copy();
        boolean x = flipX, y = flipY;
        Bitmap second = secondPicture;
        a.toast("Uygulanıyor…");
        new Thread(() -> {
            try {
                Bitmap full = flipped(Fx.fitInside(layer.image, 2400).copy(Bitmap.Config.ARGB_8888, false), x, y);
                int fw = full.getWidth(), fh = full.getHeight();
                if (second != null) now.second = Fx.pixels(cover(second, fw, fh));
                Bitmap made = Fx.of(Tone.apply(Fx.pixels(full), fw, fh, now), fw, fh);
                ui.post(() -> a.replaceKeepingSize(layer, made));
            } catch (OutOfMemoryError e) {
                ui.post(() -> a.toast("Resim çok büyük, uygulanamadı"));
            }
        }).start();
    }
}
