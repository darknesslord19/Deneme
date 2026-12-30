package app.darknes.designlab;

import android.content.Intent;
import android.graphics.Color;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/**
 * "DesignLab AI": the user's own AI service designs, and a cursor places the layers one by one on the canvas, slowly
 * enough to follow. Every layer is an ordinary, editable one; the whole design can be taken back.
 */
final class AiLive {
    private static final String[] EXAMPLES = {"Kahve dükkanı için yuvarlak logo, adı \"DARKNES\"", "Yaz indirimi afişi, büyük %50 yazısı", "Doğum günü davetiyesi, sıcak renkler"};
    private static AiLive now;
    private static boolean slow = true;
    private static String last = "";

    private final MainActivity a;
    private final Page page;
    private String prompt;
    private int run;                       // anything started before the newest run is dropped
    private boolean paused, waiting, changed, replaying;
    private TextView status;
    private List<Layer> made = new ArrayList<>();

    static void open(MainActivity a) { ask(a, last); }

    private static void ask(MainActivity a, String start) {
        LinearLayout box = Ui.column(a);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText words = new EditText(a);
        words.setHint("Ne tasarlayayım?");
        words.setText(start);
        words.setTextSize(14);
        words.setMinLines(3);
        words.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        box.addView(words);
        for (String e : EXAMPLES) {
            TextView t = Ui.text(a, "✦ " + e, 12);
            t.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 2));
            t.setOnClickListener(x -> words.setText(e));
            box.addView(t);
        }
        TextView with = Ui.text(a, "Model: " + Keys.active(a).name + "  ·  değiştirmek için dokun", 11);
        with.setPadding(0, Ui.dp(a, 10), 0, 0);
        with.setOnClickListener(x -> Settings.keys(a));
        box.addView(with);
        new Ask(a).setTitle("DesignLab AI").setView(Ui.form(box))
                .setPositiveButton("Gönder", (d, w) -> {
                    last = words.getText().toString().trim();
                    if (last.isEmpty()) return;
                    if (Keys.key(a, Keys.active(a)).isEmpty()) Settings.keys(a);
                    else start(a, last);
                })
                .setNeutralButton("🎤 Sesle", (d, w) -> {
                    last = words.getText().toString().trim();
                    listen(a);
                })
                .setNegativeButton("İptal", null).show();
    }

    private static void listen(MainActivity a) {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
        try { a.startActivityForResult(i, 91); }
        catch (android.content.ActivityNotFoundException e) { a.toast("Telefonda ses tanıma yok"); }
    }

    static void heard(MainActivity a, Intent data) {
        ArrayList<String> said = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (said != null && !said.isEmpty()) last = (last + " " + said.get(0)).trim();
        ask(a, last);
    }

    /** Back while a design is being made or waits for an answer. */
    static boolean back() {
        if (now == null) return false;
        now.stop();
        return true;
    }

    private static void start(MainActivity a, String prompt) {
        if (now != null) return;
        if (!a.page.layers.isEmpty()) a.addCanvas();         // work already there is left as it is
        now = new AiLive(a, a.page, prompt);
        now.go();
    }

    private AiLive(MainActivity a, Page page, String prompt) {
        this.a = a;
        this.page = page;
        this.prompt = prompt;
    }

    private void go() {
        Keys.Provider v = Keys.active(a);
        String address = Keys.url(a, v), model = Keys.model(a, v), key = Keys.key(a, v);
        if (!address.startsWith("https://")) { a.toast("Adres https:// ile başlamalı"); finish(); return; }
        int mine = ++run;
        paused = false;
        waiting = true;
        changed = false;
        a.editor.frozen = true;
        a.editor.selected = null;
        cursor(page.w * .82f, page.h * .9f);
        working();
        int w = page.w, h = page.h;
        String rules = "You design " + w + "x" + h + " compositions. Answer with JSON only, no prose: "
                + "{\"bg\":[\"#RRGGBB\",\"#RRGGBB\"],\"layers\":[{\"name\":\"short Turkish name\",\"type\":\"text|square|circle|triangle|star|heart|hexagon\","
                + "\"cx\":0,\"cy\":0,\"w\":400,\"h\":200,\"size\":80,\"text\":\"...\",\"color\":\"#RRGGBB\",\"color2\":\"#RRGGBB\","
                + "\"angle\":0,\"radius\":0,\"opacity\":100,\"bold\":true}]}. cx,cy are centres in pixels. For text give size, not w or h. "
                + "Layers are listed bottom first. Keep everything inside the canvas with good contrast. At most 25 layers.";
        long begun = android.os.SystemClock.elapsedRealtime();
        a.editor.postDelayed(new Runnable() {
            public void run() {
                if (mine != AiLive.this.run || !waiting) return;
                status.setText(v.name + " tasarlıyor… " + (android.os.SystemClock.elapsedRealtime() - begun) / 1000 + " sn");
                a.editor.postDelayed(this, 500);
            }
        }, 0);
        new Thread(() -> {
            try {
                Page p = AiScreen.read(AiScreen.ask(address, model, key, prompt, rules), w, h);
                a.runOnUiThread(() -> {
                    if (mine != run || a.isDestroyed()) return;
                    waiting = false;
                    if (p.layers.isEmpty()) { a.toast("Tasarım boş geldi"); finish(); return; }
                    page.snapshot();
                    changed = true;
                    if (p.bg != null) page.bg = p.bg;
                    made = p.layers;
                    place(0, mine, slow ? 1 : .4f);
                });
            } catch (Exception e) {
                a.runOnUiThread(() -> {
                    if (mine != run || a.isDestroyed()) return;
                    a.toast("Olmadı: " + e.getMessage());
                    finish();
                });
            }
        }).start();
    }

    // ---------- the cursor ----------

    private interface Step { void at(float t); }

    /** Time stops while paused. */
    private void tween(int ms, int mine, Step step, Runnable then) {
        float[] done = {0};
        long[] seen = {android.os.SystemClock.uptimeMillis()};
        a.editor.postOnAnimation(new Runnable() {
            public void run() {
                if (mine != AiLive.this.run) return;
                long t = android.os.SystemClock.uptimeMillis();
                if (!paused) done[0] += t - seen[0];
                seen[0] = t;
                float k = Math.min(1, done[0] / Math.max(1, ms));
                step.at(k < .5f ? 2 * k * k : 1 - (-2 * k + 2) * (-2 * k + 2) / 2);
                a.editor.invalidate();
                if (k < 1) a.editor.postOnAnimation(this);
                else then.run();
            }
        });
    }

    private void cursor(float x, float y) {
        a.editor.cursor = new float[]{x, y};
        a.editor.invalidate();
    }

    private void place(int i, int mine, float pace) {
        if (i >= made.size()) { replaying = false; result("Hazır: kabul edebilir ya da vazgeçebilirsin"); return; }
        Layer l = made.get(i);
        String name = l.name.isEmpty() ? (l.shape.equals("text") ? l.text : "Şekil " + (i + 1)) : l.name;
        if (status != null) status.setText("Yapılıyor: " + name + "  ·  Katman " + i + "/" + made.size());
        float x0 = Math.max(0, l.cx - l.w / 2), y0 = Math.max(0, l.cy - l.h / 2);
        float x1 = Math.min(page.w, l.cx + l.w / 2), y1 = Math.min(page.h, l.cy + l.h / 2);
        float fromX = a.editor.cursor[0], fromY = a.editor.cursor[1];
        tween((int) (1300 * pace), mine, t -> cursor(fromX + (x0 - fromX) * t, fromY + (y0 - fromY) * t), () ->
                tween((int) (250 * pace), mine, t -> {}, () ->
                        tween((int) (1100 * pace), mine, t -> {
                            cursor(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t);
                            a.editor.box = new float[]{x0, y0, a.editor.cursor[0], a.editor.cursor[1]};
                        }, () -> {
                            a.editor.box = null;
                            page.layers.add(l);
                            a.redraw();
                            tween((int) (450 * pace), mine, t -> {}, () -> place(i + 1, mine, pace));
                        })));
    }

    // ---------- the panel under the canvas ----------

    private TextView button(String s, boolean main, View.OnClickListener click) {
        TextView t = Ui.text(a, s, 13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
        t.setBackground(Ui.round(a, main ? Ui.ACCENT : Ui.CHIP, 16));
        if (main) t.setTextColor(Ui.ON);
        t.setOnClickListener(click);
        return t;
    }

    private void line(LinearLayout into, View... views) {
        LinearLayout r = Ui.row(a);
        for (View v : views) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            r.addView(v, p);
        }
        into.addView(r);
    }

    private LinearLayout head(LinearLayout into) {
        LinearLayout h = Ui.row(a);
        h.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 4), Ui.dp(a, 4));
        LinearLayout words = Ui.column(a);
        TextView t = Ui.text(a, "DesignLab AI", 15);
        t.setTextColor(Ui.GREEN);
        words.addView(t);
        status = Ui.text(a, "", 11);
        words.addView(status);
        h.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        into.addView(h);
        return h;
    }

    private void working() {
        LinearLayout panel = a.stagePanel();
        LinearLayout h = head(panel);
        TextView speed = button(slow ? "Yavaş" : "Hızlı", false, null);
        speed.setOnClickListener(v -> { slow = !slow; speed.setText(slow ? "Yavaş" : "Hızlı"); });
        h.addView(speed);
        TextView pause = button("❚❚", false, null);
        pause.setOnClickListener(v -> { paused = !paused; pause.setText(paused ? "▶" : "❚❚"); });
        h.addView(pause);
        h.addView(button("✕", false, v -> stop()));
        for (int i = 1; i < h.getChildCount(); i++) ((LinearLayout.LayoutParams) h.getChildAt(i).getLayoutParams()).leftMargin = Ui.dp(a, 8);
        LinearLayout r = Ui.row(a);
        EditText other = new EditText(a);
        other.setHint("Fikrin mi değişti? Buraya yaz");
        other.setTextSize(13);
        other.setTextColor(Ui.INK);
        other.setHintTextColor(Ui.EDGE);
        other.setSingleLine();
        r.addView(other, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(button("➤", true, v -> {
            String s = other.getText().toString().trim();
            if (s.isEmpty()) return;
            takeBack();
            prompt = prompt + "\nDeğişiklik: " + s;
            go();
        }));
        panel.addView(r);
    }

    private void result(String say) {
        run++;
        a.editor.cursor = null;
        a.editor.box = null;
        LinearLayout panel = a.stagePanel();
        head(panel);
        status.setText(say + "  ·  " + page.layers.size() + " katman");
        line(panel, button("Kabul et", true, v -> finish()),
                button("Vazgeç", false, v -> { takeBack(); finish(); }),
                button("Yeniden üret", false, v -> { takeBack(); go(); }));
        line(panel, button("Yeni renkler", false, v -> recolour()),
                button("Hepsini canlandır", false, v -> replay()),
                button("Toparla", false, v -> tidy()));
        a.redraw();
    }

    private void stop() {
        if (replaying) {                                  // nothing is lost by stopping a replay
            for (Layer l : made) if (!page.layers.contains(l)) page.layers.add(l);
            replaying = false;
        }
        if (page.layers.isEmpty() || !changed) {
            takeBack();
            finish();
        } else result("Durduruldu");
    }

    private void takeBack() {
        run++;
        replaying = false;
        waiting = false;
        a.editor.box = null;
        if (changed) page.undo();
        changed = false;
        a.redraw();
    }

    private void finish() {
        run++;
        waiting = false;
        a.editor.cursor = null;
        a.editor.box = null;
        a.editor.frozen = false;
        now = null;
        a.closeStage();
        a.redraw();
    }

    private static int turned(int c) {
        float[] h = new float[3];
        Color.colorToHSV(c, h);
        h[0] = (h[0] + 70) % 360;
        return Color.HSVToColor(Color.alpha(c), h);
    }

    private void recolour() {
        if (page.bg != null) {
            page.bg = page.bg.clone();
            for (int i = 0; i < Math.min(2, page.bg.length); i++) page.bg[i] = turned(page.bg[i]);
        }
        for (Layer l : page.layers) {
            l.fill = l.fill.clone();
            for (int i = 0; i < Math.min(2, l.fill.length); i++) l.fill[i] = turned(l.fill[i]);
        }
        a.redraw();
    }

    /** The same layers placed again, quickly. */
    private void replay() {
        made = new ArrayList<>(page.layers);
        page.layers.clear();
        int mine = ++run;
        replaying = true;
        cursor(page.w * .82f, page.h * .9f);
        working();
        place(0, mine, .3f);
    }

    /** What is nearly in the middle goes exactly there. */
    private void tidy() {
        for (Layer l : page.layers) if (Math.abs(l.cx - page.w / 2f) < page.w * .05f) l.cx = page.w / 2f;
        a.redraw();
    }
}
