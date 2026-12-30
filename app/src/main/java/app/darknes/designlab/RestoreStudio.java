package app.darknes.designlab;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** One screen to bring back an old photo: cracks, faces, colour, size; before and after under a line. */
final class RestoreStudio {
    private static final int CRACKS = 0, PAINT = 1, FACE = 2, COLOR = 3, UP = 4, TONE = 5;
    private static final String[] NAMES = {"Çatlak ve leke", "Boyayıp sil", "Yüz onarma", "Renklendirme", "AI büyütme", "Netlik ve ton"};
    private static final String[] NOTES = {"Otomatik", "Elle boya", "GFPGAN", "DDColor", "Real-ESRGAN", "Kontrast"};
    private static final String[] MODEL = {null, null, "gfpgan", "ddcolor", "esrgan", null};
    private static final long[] ROOM = {0, 0, 1_000_000_000L, 700_000_000L, 400_000_000L, 0};

    private static final class State {
        final Bitmap picture;
        final int done;                  // one bit for each card
        State(Bitmap picture, int done) { this.picture = picture; this.done = done; }
    }

    private final MainActivity a;
    private final Layer target;
    private final Screen s;
    private final Bitmap original;
    private final ArrayDeque<State> past = new ArrayDeque<>();
    private State now;
    private int times = 2, power = 90, sense = 60;
    private boolean busy, closed;
    private volatile boolean stopped;

    private Compare stage;
    private TextView size, waiting;
    private LinearLayout cover;
    private final LinearLayout[] cards = new LinearLayout[6];
    private final TextView[] titles = new TextView[6], twice = new TextView[2];

    static void open(MainActivity a, Layer l) {
        if (l == null || l.image == null) { a.toast("Önce tuvale bir fotoğraf ekleyip seç"); return; }
        new RestoreStudio(a, l).show();
    }

    private RestoreStudio(MainActivity a, Layer l) {
        this.a = a;
        target = l;
        original = Fx.fitInside(l.image, 1400).copy(Bitmap.Config.ARGB_8888, false);
        now = new State(original, 0);
        s = new Screen(a, "heal", "Onarım Stüdyosu");
    }

    private void show() {
        stage = new Compare();
        s.work.addView(stage);
        ((LinearLayout.LayoutParams) s.work.getLayoutParams()).setMargins(s.dp(8), s.dp(8), s.dp(8), s.dp(8));
        cover = s.column();
        cover.setGravity(Gravity.CENTER);
        cover.setPadding(s.dp(24), s.dp(24), s.dp(24), s.dp(24));
        cover.setBackgroundColor(0xC0000000);
        cover.setClickable(true);
        ProgressBar spin = new ProgressBar(a);
        cover.addView(spin, s.dp(42), s.dp(42));
        waiting = s.text("", 14);
        waiting.setTextColor(Color.WHITE);
        waiting.setGravity(Gravity.CENTER);
        waiting.setPadding(0, s.dp(10), 0, s.dp(10));
        cover.addView(waiting);
        TextView stop = s.text("İptal", 14);
        stop.setTextColor(Color.WHITE);
        stop.setPaintFlags(stop.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        stop.setPadding(s.dp(16), s.dp(8), s.dp(16), s.dp(8));
        stop.setOnClickListener(v -> { stopped = true; rest(); });
        cover.addView(stop);
        cover.setVisibility(View.GONE);
        s.work.addView(cover, -1, -1);

        LinearLayout c = s.controls;
        size = s.text("", 11);
        size.setPadding(s.dp(2), 0, 0, s.dp(8));
        c.addView(size);
        TextView all = s.button("✨  Tek dokunuşla onar", true, this::everything);
        c.addView(all, -1, -2);
        // three in a row, so that every control is on the screen at once. The space above a row belongs
        // to the row: a top margin inside a vertically centred row pushes the card out of its bottom
        for (int row = 0; row < 2; row++) {
            LinearLayout line = s.row();
            for (int i = 0; i < 3; i++) {
                int k = row * 3 + i;
                LinearLayout card = s.column();
                card.setGravity(Gravity.CENTER);
                card.setPadding(s.dp(4), s.dp(8), s.dp(4), s.dp(8));
                titles[k] = s.text(NAMES[k], 12);
                titles[k].setTypeface(Typeface.DEFAULT_BOLD);
                titles[k].setGravity(Gravity.CENTER);
                titles[k].setMaxLines(2);
                card.addView(titles[k]);
                TextView note = s.text(NOTES[k], 10);
                note.setAlpha(.65f);
                note.setGravity(Gravity.CENTER);
                note.setSingleLine();
                card.addView(note);
                card.setOnClickListener(v -> tap(k));
                card.setMinimumHeight(s.dp(62));
                cards[k] = card;
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
                p.leftMargin = i == 0 ? 0 : s.dp(6);
                line.addView(card, p);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = s.dp(6);
            c.addView(line, lp);
        }
        LinearLayout big = s.row();
        for (int i = 0; i < 2; i++) {
            int k = i;
            twice[i] = s.button(i == 0 ? "2x" : "4x", false, () -> { times = k == 0 ? 2 : 4; refresh(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.leftMargin = i == 0 ? 0 : s.dp(6);
            big.addView(twice[i], p);
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = s.dp(8);
        c.addView(big, bp);
        TextView back = s.button("Sıfırla", false, () -> {
            if (!busy && now.done != 0) push(new State(original, 0));
        });
        LinearLayout tune = s.column();
        TextView more = s.button("Ayarlar", false, () -> {
            tune.setVisibility(tune.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
            fit();
        });
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, -2, 1);
        mp.leftMargin = s.dp(6);
        big.addView(more, mp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1);
        rp.leftMargin = s.dp(6);
        big.addView(back, rp);
        s.into = tune;
        s.slider("Yüz ve renk gücü", 20, 100, power, p -> power = p);
        s.slider("Çatlak hassasiyeti", 20, 100, sense, p -> sense = p);
        s.into = c;
        tune.setVisibility(View.GONE);
        c.addView(tune);
        s.doneButton().setText("Uygula");
        s.headButton("undo", () -> {
            if (busy || past.isEmpty()) return;
            now = past.pop();
            refresh();
        });
        s.done = this::apply;
        s.dialog.setOnDismissListener(d -> { closed = true; stopped = true; });
        refresh();
        fit();
        s.show();
    }

    /** The sheet is as tall as what it shows, never more than half the screen (then it scrolls). */
    private void fit() {
        android.util.DisplayMetrics screen = a.getResources().getDisplayMetrics();
        View sheet = (View) s.controls.getParent();
        s.controls.measure(View.MeasureSpec.makeMeasureSpec(screen.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        sheet.getLayoutParams().height = Math.min(s.controls.getMeasuredHeight(), screen.heightPixels / 2);
        sheet.requestLayout();
    }

    private void push(State next) {
        past.push(now);
        while (past.size() > 4) past.removeLast();
        now = next;
        refresh();
        stage.sweep();
    }

    private void refresh() {
        for (int k = 0; k < 6; k++) {
            boolean did = (now.done & 1 << k) != 0;
            GradientDrawable g = s.round(Ui.CHIP, 16);
            g.setStroke(s.dp(did ? 2 : 1), did ? MainActivity.GREEN : Ui.EDGE);
            cards[k].setBackground(g);
            titles[k].setText((did ? "✓ " : "") + T.t(NAMES[k]));
        }
        for (int i = 0; i < 2; i++) {
            boolean on = times == (i == 0 ? 2 : 4);
            twice[i].setBackground(s.round(on ? MainActivity.GREEN : Ui.CHIP, 20));
            twice[i].setTextColor(on ? Ui.ON : MainActivity.INK);
        }
        Bitmap b = now.picture;
        size.setText((b.getWidth() == original.getWidth() ? b.getWidth() + " × " + b.getHeight() + " px"
                : original.getWidth() + " × " + original.getHeight() + " → " + b.getWidth() + " × " + b.getHeight() + " px")
                + "   ·   Çizgiyi sürükleyip karşılaştır");
        stage.invalidate();
    }

    private void tap(int k) {
        if (busy) return;
        if (k == PAINT) {
            State from = now;
            Studio.remove(a, from.picture, made -> push(new State(made, from.done | 1 << PAINT)));
            return;
        }
        if (MODEL[k] != null && !AiTools.ready(a, MODEL[k], ROOM[k])) return;
        run(new int[]{k});
    }

    /** All steps that suit the picture; models that are not on the phone are offered first. */
    private void everything() {
        if (busy) return;
        boolean grey = Scratch.colourless(pixels(original));
        ArrayList<Integer> steps = new ArrayList<>();
        ArrayList<Models.Model> missing = new ArrayList<>();
        for (int k : new int[]{CRACKS, TONE, FACE, COLOR, UP}) {
            if ((now.done & 1 << k) != 0 || k == COLOR && !grey) continue;
            if (MODEL[k] != null) {
                Models.Model m = Models.tool(MODEL[k]);
                if (!Models.has(a, m)) { missing.add(m); continue; }
                if (!AiRun.roomFor(a, ROOM[k])) continue;
            }
            steps.add(k);
        }
        int[] list = new int[steps.size()];
        for (int i = 0; i < list.length; i++) list[i] = steps.get(i);
        if (missing.isEmpty()) {
            if (list.length == 0) a.toast("Bütün adımlar uygulandı");
            else run(list);
            return;
        }
        StringBuilder said = new StringBuilder("Tam onarım için bir kez indirilecekler:\n");
        long total = 0;
        for (Models.Model m : missing) {
            said.append("\n• ").append(m.name).append(" (").append(Math.round(m.size / 1e6)).append(" MB)");
            total += m.size;
        }
        new Ask(a).setTitle("Modeller eksik").setMessage(said.toString())
                .setPositiveButton("İndir (" + Math.round(total / 1e6) + " MB)", (d, w) -> {
                    for (Models.Model m : missing) Models.download(a, m);
                    Settings.models(a);
                })
                .setNegativeButton("Modelsiz devam", (d, w) -> { if (list.length > 0 && !closed) run(list); })
                .show();
    }

    private void run(int[] steps) {
        busy = true;
        stopped = false;
        waiting.setText("Hazırlanıyor…");
        cover.setVisibility(View.VISIBLE);
        State from = now;
        int strength = power, sensitivity = sense, scale = times;
        new Thread(() -> {
            Bitmap picture = from.picture;
            int done = from.done;
            String problem = null;
            for (int i = 0; i < steps.length && !stopped; i++) {
                int k = steps[i];
                String title = NAMES[k] + (steps.length > 1 ? "  (" + (i + 1) + "/" + steps.length + ")" : "");
                say(title + "…");
                try {
                    Bitmap made = step(k, picture, strength, sensitivity, scale, title);
                    if (made != null) { picture = made; done |= 1 << k; }
                    else if (!stopped && steps.length == 1)
                        problem = k == FACE ? "Fotoğrafta yüz bulunamadı" : k == CRACKS ? "Belirgin çatlak bulunamadı" : NAMES[k] + " yapılamadı";
                } catch (Exception | OutOfMemoryError | UnsatisfiedLinkError e) {
                    android.util.Log.e("DesignLab", NAMES[k], e);
                    problem = e instanceof OutOfMemoryError ? "Bellek yetmedi" : NAMES[k] + " çalışmadı";
                }
            }
            State next = new State(picture, done);
            String said = problem;
            a.runOnUiThread(() -> {
                if (closed || stopped) return;
                rest();
                if (next.picture != from.picture) push(next);
                if (said != null) a.toast(said);
            });
        }).start();
    }

    private void rest() {
        busy = false;
        cover.setVisibility(View.GONE);
    }

    private void say(String what) {
        a.runOnUiThread(() -> waiting.setText(what));
    }

    private Bitmap step(int k, Bitmap source, int strength, int sensitivity, int scale, String title) throws Exception {
        if (k == FACE) return AiRun.faces(a, source, strength / 100f);
        if (k == COLOR) return AiRun.colorize(a, source, .5f + strength / 180f);
        if (k == UP) return AiRun.upscale(a, source, scale, p -> say(title + "  %" + p), () -> stopped);
        int w = source.getWidth(), h = source.getHeight();
        int[] px = pixels(source), out;
        if (k == TONE) out = Scratch.tone(px, w, h, 60);
        else {
            boolean[] hole = Scratch.find(px, w, h, sensitivity, faces(source));
            int marked = 0;
            for (boolean m : hole) if (m) marked++;
            if (marked < 20) return null;
            out = Scratch.heal(px, hole, w, h);
        }
        Bitmap made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        made.setPixels(out, 0, w, 0, 0, w, h);
        return made;
    }

    /** Eyes, noses and mouths are kept out of the automatic crack search. */
    private static boolean[] faces(Bitmap picture) {
        int w = picture.getWidth(), h = picture.getHeight();
        boolean[] keep = new boolean[w * h];
        try {
            List<Face> found = com.google.android.gms.tasks.Tasks.await(FaceDetection.getClient(new FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).build())
                    .process(InputImage.fromBitmap(picture, 0)), 20, java.util.concurrent.TimeUnit.SECONDS);
            for (Face face : found) {
                Rect box = face.getBoundingBox();
                float rx = box.width() * .42f, ry = box.height() * .48f;
                for (int y = Math.max(0, box.top); y < Math.min(h, box.bottom); y++)
                    for (int x = Math.max(0, box.left); x < Math.min(w, box.right); x++) {
                        float u = (x - box.exactCenterX()) / rx, v = (y - box.exactCenterY()) / ry;
                        if (u * u + v * v < 1) keep[y * w + x] = true;
                    }
            }
        } catch (Exception e) {
            android.util.Log.e("DesignLab", "faces", e);       // without the detector the search still runs
        }
        return keep;
    }

    private static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    /** The result goes onto the canvas as a new layer over the photo, which stays as it was. */
    private void apply() {
        if (now.done == 0) { a.toast("Değişiklik yapılmadı"); return; }
        Bitmap made = now.picture;
        if (!a.page.layers.contains(target)) {
            a.addImage(made, Math.min(a.page.w, a.page.h) * .9f);
            return;
        }
        float x = target.cx, y = target.cy, w = target.w, h = target.h, turn = target.angle;
        a.addImage(made, Math.max(w, h));
        Layer l = a.page.layers.get(a.page.layers.size() - 1);
        l.cx = x;
        l.cy = y;
        l.w = w;
        l.h = h;
        l.angle = turn;
        a.redraw();
    }

    /** The photo before on the left of the line, after on its right. */
    private final class Compare extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF box = new RectF();
        private float split = .5f;
        private android.animation.ValueAnimator swing;

        Compare() { super(a); }

        /** After a step the line runs across once, so the change is seen. */
        void sweep() {
            if (swing != null) swing.cancel();
            swing = android.animation.ValueAnimator.ofFloat(0, 1);
            swing.setDuration(1600);
            swing.addUpdateListener(v -> {
                split = .5f - .45f * (float) Math.sin((float) v.getAnimatedValue() * Math.PI * 2);
                invalidate();
            });
            swing.start();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (swing != null) swing.cancel();
            if (box.width() > 0) split = Math.max(0, Math.min(1, (e.getX() - box.left) / box.width()));
            invalidate();
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            Bitmap after = now.picture;
            float gap = s.dp(4);
            float k = Math.min((getWidth() - 2 * gap) / after.getWidth(), (getHeight() - 2 * gap) / after.getHeight());
            float w = after.getWidth() * k, h = after.getHeight() * k;
            box.set((getWidth() - w) / 2, (getHeight() - h) / 2, (getWidth() + w) / 2, (getHeight() + h) / 2);
            c.drawBitmap(after, null, box, paint);
            float at = box.left + box.width() * split;
            c.save();
            c.clipRect(box.left, box.top, at, box.bottom);
            c.drawBitmap(original, null, box, paint);
            c.restore();
            paint.setColor(Color.WHITE);
            c.drawRect(at - s.dp(1), box.top, at + s.dp(1), box.bottom, paint);
            c.drawCircle(at, box.centerY(), s.dp(16), paint);
            paint.setColor(0xFF222222);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(s.dp(16));
            c.drawText("‹ ›", at, box.centerY() + s.dp(5), paint);
            tag(c, T.t("Önce"), box.left + s.dp(8), box.top + s.dp(8), false);
            tag(c, T.t("Sonra"), box.right - s.dp(8), box.top + s.dp(8), true);
        }

        private void tag(Canvas c, String text, float x, float y, boolean fromRight) {
            paint.setTextSize(s.dp(11));
            paint.setTextAlign(Paint.Align.LEFT);
            float wide = paint.measureText(text) + s.dp(18);
            if (fromRight) x -= wide;
            paint.setColor(0x99000000);
            c.drawRoundRect(x, y, x + wide, y + s.dp(24), s.dp(12), s.dp(12), paint);
            paint.setColor(Color.WHITE);
            c.drawText(text, x + s.dp(9), y + s.dp(16), paint);
        }
    }
}
