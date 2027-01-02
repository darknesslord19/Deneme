package app.darknes.designlab;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.opengl.EGL14;
import android.opengl.GLES20;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** The menu, "Ayarlar" and its pages: appearance, AI models, AI keys, saving, lock and drawing. */
final class Settings {
    private static int dark() { return Theme.tint(0xFF2F4A2A); }
    private static int grey() { return Theme.tint(0xFF5B6356); }

    static SharedPreferences box(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    // ---------- the menu ----------

    static void menu(MainActivity a, View anchor, String[] names, String[] icons, Runnable[] runs) {
        LinearLayout list = column(a);
        list.setPadding(0, dp(a, 8), 0, dp(a, 8));
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        PopupWindow popup = new PopupWindow(sv, dp(a, 268), -2, true);
        for (int i = 0; i < names.length; i++) {
            LinearLayout r = row(a);
            r.setPadding(dp(a, 16), 0, dp(a, 12), 0);
            r.addView(Icons.view(a, icons[i], Ui.INK), dp(a, 22), dp(a, 22));
            TextView t = text(a, names[i], 15, Ui.INK);
            t.setPadding(dp(a, 14), 0, 0, 0);
            r.addView(t);
            Press.press(r, 0);
            Runnable run = runs[i];
            r.setOnClickListener(v -> { popup.dismiss(); run.run(); });
            list.addView(r, -1, dp(a, 48));
        }
        popup.setBackgroundDrawable(Ui.round(a, Ui.CARD, 22));
        popup.setElevation(dp(a, 10));
        sv.setClipToOutline(true);
        sv.setBackground(Ui.round(a, Ui.CARD, 22));
        popup.showAsDropDown(anchor, 0, dp(a, 6), Gravity.END);
    }

    // ---------- the main page ----------

    static void open(MainActivity a) {
        Sheet s = new Sheet(a, "Ayarlar");
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            LinearLayout in = s.in;
            in.removeAllViews();
            LinearLayout head = row(a);
            head.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14));
            head.setBackground(Ui.round(a, Theme.deep(0xFF2F4A2A), 22));
            head.addView(Icons.view(a, "creation", Ui.ACCENT), dp(a, 32), dp(a, 32));
            LinearLayout names = column(a);
            names.setPadding(dp(a, 14), 0, 0, 0);
            names.addView(bold(a, "DesignLab v3.61", 17, Color.WHITE));
            names.addView(text(a, "DarknesLord", 13, Theme.deep(0xFFD5E3CF)));
            head.addView(names);
            in.addView(head);

            LinearLayout look = group(a, in, "Görünüm");
            item(a, look, "palette-outline", "Tema ve renk", new String[]{"Sistem", "Açık", "Koyu", "AMOLED"}[Theme.mode(a)] + " · " + Theme.NAMES[Theme.chosen(a)], v -> Appearance.open(a, s.dialog::dismiss));
            item(a, look, "image-outline", "Uygulama simgesi", AppIcon.NAMES[AppIcon.chosen(a)], v -> icons(a, fill[0]));
            item(a, look, "translate", "Dil", languageName(a), v -> Appearance.open(a, s.dialog::dismiss));
            item(a, look, "star-outline", "Tanıtımı tekrar göster", "Özellikleri yeniden gez", v -> Cinema.tour(a));

            LinearLayout ai = group(a, in, "AI");
            item(a, ai, "chip", "AI modelleri", "Arka plan silme modelini indir, sil, seç", v -> models(a));
            item(a, ai, "key-variant", "AI anahtarları", "\"AI ile tasarla\" için kendi anahtarın", v -> keys(a));

            LinearLayout files = group(a, in, "Kayıt ve dosyalar");
            item(a, files, "folder-outline", "DesignLab klasörü",
                    Home.ready(a) ? "Seçili · değiştirmek için dokun" : "Henüz seçilmedi", v -> { s.dialog.dismiss(); a.chooseHome(); });
            Switch auto = toggle(a, files, "content-save-outline", "Otomatik kayıt", "Uygulamadan çıkınca çalışman saklanır",
                    box(a).getBoolean("autosave", true));
            auto.setOnCheckedChangeListener((v, on) -> {
                if (on) { box(a).edit().putBoolean("autosave", true).apply(); return; }
                new Ask(a).setTitle("Otomatik kayıt kapatılsın mı?")
                        .setMessage("Kapalıyken uygulamadan çıkınca yaptığın son değişiklikler saklanmaz. Kaydetmek istediğini \"Kaydet / Paylaş\" ile kaydetmelisin.")
                        .setPositiveButton("Kapat", (d, w) -> {
                            Store.save(a, a.pages());
                            box(a).edit().putBoolean("autosave", false).apply();
                        })
                        .setNegativeButton("Vazgeç", (d, w) -> fill[0].run())
                        .setOnCancelListener(d -> fill[0].run()).show();
            });
            item(a, files, "file-image-outline", "Varsayılan kayıt biçimi", Export.NAMES[format(a)], v ->
                    new Ask(a).setTitle("Varsayılan kayıt biçimi")
                            .setSingleChoiceItems(Export.NAMES, format(a), (d, k) -> {
                                box(a).edit().putInt("format", k).apply();
                                d.dismiss();
                                fill[0].run();
                            }).show());

            LinearLayout safe = group(a, in, "Güvenlik");
            Switch lock = toggle(a, safe, "fingerprint", "Ekran kilidi", "Parmak izi, yüz veya PIN ile aç", box(a).getBoolean("lock", false));
            lock.setOnCheckedChangeListener((v, on) -> {
                boolean was = box(a).getBoolean("lock", false);
                if (on == was) return;
                if (on && !a.getSystemService(KeyguardManager.class).isDeviceSecure()) {
                    a.toast("Önce telefonda ekran kilidi kurmalısın");
                    lock.setChecked(false);
                    return;
                }
                lock.setChecked(was);                    // changes only after the owner is recognised
                ask(a, () -> { box(a).edit().putBoolean("lock", on).apply(); fill[0].run(); });
            });

            LinearLayout draw = group(a, in, "Grafik");
            LinearLayout pad = column(a);
            pad.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14));
            pad.addView(Ui.segmented(a, new String[]{"Otomatik", "GPU", "Güvenli"}, null,
                    box(a).getInt("graphics", 0), k -> {
                        box(a).edit().putInt("graphics", k).putBoolean("fell", false).apply();
                        a.applyGraphics();
                    }));
            TextView why = text(a, "Çizim yüzünden çökme olursa Otomatik seçiliyken uygulama Güvenli moda geçer."
                    + (box(a).getBoolean("fell", false) ? " Şu an Güvenli mod kullanılıyor." : ""), 12, grey());
            why.setPadding(0, dp(a, 10), 0, 0);
            pad.addView(why);
            TextView device = text(a, device(a), 12, grey());
            device.setPadding(0, dp(a, 8), 0, 0);
            pad.addView(device);
            draw.addView(pad);

            LinearLayout about = group(a, in, "Hakkında");
            item(a, about, "information-outline", "Lisanslar", "İkonlar, kütüphaneler ve modeller", v ->
                    new Ask(a).setTitle("Lisanslar").setMessage(
                            "Material Design Icons (Pictogrammers) — Apache 2.0\n\n"
                            + "ONNX Runtime (Microsoft) — MIT\n\n"
                            + "BiRefNet — MIT\n\nMODNet — Apache 2.0\n\nU²-Net — Apache 2.0\n\n"
                            + "ZXing — Apache 2.0\n\nGoogle ML Kit — Google ML Kit koşulları")
                            .setPositiveButton("Kapat", null).show());
        };
        s.refresh = fill[0];
        fill[0].run();
        s.dialog.show();
    }

    static int format(Context c) { return Math.max(0, Math.min(Export.NAMES.length - 1, box(c).getInt("format", 0))); }

    // ---------- appearance and language ----------

    private static final String[] LANGUAGES = {"Sistem dili", "Türkçe", "English"};

    private static String languageName(Context c) { return LANGUAGES[box(c).getInt("language", 1)]; }

    static void language(Context c) {
        int k = box(c).getInt("language", 1);
        T.english = k == 2 || k == 0 && !java.util.Locale.getDefault().getLanguage().equals("tr");
    }

    // ---------- AI models ----------

    static void models(MainActivity a) {
        Sheet s = new Sheet(a, "AI modelleri");
        ProgressBar[] bar = new ProgressBar[1];
        TextView[] percent = new TextView[1];
        Models.Model[] shown = new Models.Model[1];
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            LinearLayout in = s.in;
            in.removeAllViews();
            bar[0] = null;
            shown[0] = null;
            int count = 0;
            long used = 0;
            for (Models.Model m : Models.ALL) if (Models.has(a, m)) { count++; used += m.size; }
            for (Models.Model m : Models.TOOLS) if (Models.has(a, m)) { count++; used += m.size; }
            LinearLayout head = column(a);
            head.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14));
            head.setBackground(Ui.round(a, Theme.deep(0xFF2F4A2A), 22));
            head.addView(bold(a, "Cihaz üzerinde AI", 17, Color.WHITE));
            head.addView(text(a, "Fotoğrafların telefondan çıkmadan işlenir", 12, Theme.deep(0xFFD5E3CF)));
            LinearLayout counts = row(a);
            counts.setPadding(0, dp(a, 12), 0, 0);
            String[][] stats = {{"2", "Yerleşik"}, {String.valueOf(count), "İndirilen"}, {size(used), "Kullanılan alan"}};
            for (String[] st : stats) {
                LinearLayout c = column(a);
                c.addView(bold(a, st[0], 19, Ui.ACCENT));
                c.addView(text(a, st[1], 11, Theme.deep(0xFFD5E3CF)));
                counts.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
            }
            head.addView(counts);
            in.addView(head);

            in.addView(label(a, "Arka plan silme"));
            Models.Model active = Models.active(a);
            LinearLayout google = card(a, in, active == null);
            title(a, google, "auto-fix", "Google konu ayırma", "Hızlı, günlük kullanım", "Yerleşik");
            google.addView(text(a, "İlk kullanımda Google Play kurar", 12, grey()));
            buttons(a, google, active == null ? "✓ Seçili" : null, null, active == null ? null : "Kullan",
                    () -> { Models.use(a, null); fill[0].run(); });
            for (Models.Model m : Models.ALL) {
                boolean have = Models.has(a, m), on = active == m, busy = Models.loading(m);
                LinearLayout c = card(a, in, on);
                title(a, c, m.icon.equals("face") ? "account-outline" : m.icon.equals("magic") ? "creation" : "feather",
                        m.name, m.about, m.tag);
                meter(a, c, "Kalite", m.quality);
                meter(a, c, "Hız", m.speed);
                c.addView(text(a, size(m.size) + " · " + m.license + (m.side > 512 ? " · güçlü telefon gerekir" : ""), 12, grey()));
                if (busy) {
                    ProgressBar p = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
                    p.setMax(1000);
                    p.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.GREEN));
                    c.addView(p, -1, dp(a, 18));
                    percent[0] = text(a, "", 12, Ui.GREEN);
                    c.addView(percent[0]);
                    bar[0] = p;
                    shown[0] = m;
                    buttons(a, c, null, null, "İptal", Models::cancel);
                } else if (!have) {
                    buttons(a, c, null, null, "İndir", () -> Models.download(a, m));
                } else {
                    buttons(a, c, on ? "✓ Seçili" : null, () -> new Ask(a)
                                    .setMessage(m.name + " silinsin mi?")
                                    .setPositiveButton("Sil", (d, w) -> { Models.remove(a, m); fill[0].run(); })
                                    .setNegativeButton("Vazgeç", null).show(),
                            on ? null : "Kullan", () -> { Models.use(a, m); fill[0].run(); });
                }
            }

            in.addView(label(a, "Fotoğraf araçları"));
            for (Models.Model m : Models.TOOLS) {
                boolean have = Models.has(a, m), busy = Models.loading(m);
                LinearLayout c = card(a, in, false);
                title(a, c, m.icon.equals("face") ? "account-outline" : "creation", m.name, m.about, m.tag);
                c.addView(text(a, size(m.size) + " · " + m.license, 12, grey()));
                if (busy) {
                    ProgressBar p = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
                    p.setMax(1000);
                    p.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.GREEN));
                    c.addView(p, -1, dp(a, 18));
                    percent[0] = text(a, "", 12, Ui.GREEN);
                    c.addView(percent[0]);
                    bar[0] = p;
                    shown[0] = m;
                    buttons(a, c, null, null, "İptal", Models::cancel);
                } else if (!have) {
                    buttons(a, c, null, null, "İndir", () -> Models.download(a, m));
                } else {
                    buttons(a, c, "✓ Hazır", () -> new Ask(a)
                            .setMessage(m.name + " silinsin mi?")
                            .setPositiveButton("Sil", (d, w) -> { Models.remove(a, m); fill[0].run(); })
                            .setNegativeButton("Vazgeç", null).show(), null, null);
                }
            }

            in.addView(label(a, "Metin okuma"));
            LinearLayout read = card(a, in, true);
            title(a, read, "text-recognition", "Latin metin okuyucu", "Resimdeki yazıyı okur", "Yerleşik");
            buttons(a, read, "✓ Seçili", null, null, null);
            if (bar[0] != null) progress(bar[0], percent[0], shown[0]);
        };
        Models.changed = () -> {
            if (bar[0] != null && shown[0] != null && Models.loading(shown[0])) progress(bar[0], percent[0], shown[0]);
            else fill[0].run();
        };
        s.dialog.setOnDismissListener(d -> Models.changed = null);
        fill[0].run();
        s.dialog.show();
    }

    private static void progress(ProgressBar bar, TextView text, Models.Model m) {
        long got = Models.received();
        bar.setProgress((int) (got * 1000 / m.size));
        text.setText("%" + got * 100 / m.size + " · " + size(got) + " / " + size(m.size));
    }

    private static String size(long bytes) {
        if (bytes == 0) return "0 MB";
        return String.format(java.util.Locale.getDefault(), bytes < 10_000_000 ? "%.1f MB" : "%.0f MB", bytes / 1e6);
    }

    private static void title(Context a, LinearLayout card, String icon, String name, String about, String tag) {
        LinearLayout r = row(a);
        r.addView(Icons.view(a, icon, Ui.GREEN), dp(a, 28), dp(a, 28));
        LinearLayout names = column(a);
        names.setPadding(dp(a, 12), 0, dp(a, 8), 0);
        names.addView(bold(a, name, 15, Ui.INK));
        names.addView(text(a, about, 12, grey()));
        r.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        TextView t = text(a, tag, 11, Ui.INK);
        t.setPadding(dp(a, 9), dp(a, 3), dp(a, 9), dp(a, 3));
        t.setBackground(Ui.round(a, Ui.LIGHT, 12));
        r.addView(t);
        card.addView(r);
    }

    private static void meter(Context a, LinearLayout card, String name, int value) {
        LinearLayout r = row(a);
        r.setPadding(0, dp(a, 6), 0, 0);
        r.addView(text(a, name, 12, grey()), dp(a, 56), -2);
        FrameLayout track = new FrameLayout(a);
        track.setBackground(Ui.round(a, Ui.CHIP, 4));
        LinearLayout split = row(a);
        View filled = new View(a);
        filled.setBackground(Ui.round(a, Ui.GREEN, 4));
        split.addView(filled, new LinearLayout.LayoutParams(0, -1, value));
        split.addView(new View(a), new LinearLayout.LayoutParams(0, -1, 100 - value));
        track.addView(split, -1, -1);
        r.addView(track, new LinearLayout.LayoutParams(0, dp(a, 7), 1));
        card.addView(r);
    }

    /** The row under a card: a mark or a delete button on the left, the main action on the right. */
    private static void buttons(Context a, LinearLayout card, String mark, Runnable delete, String action, Runnable run) {
        LinearLayout r = row(a);
        r.setPadding(0, dp(a, 8), 0, 0);
        if (mark != null) r.addView(bold(a, mark, 13, Ui.GREEN));
        r.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        if (delete != null) {
            TextView t = chip(a, "Sil", false);
            t.setOnClickListener(v -> delete.run());
            r.addView(t, dp(a, 76), dp(a, 38));
        }
        if (action != null) {
            TextView t = chip(a, action, false);
            t.setTextColor(Ui.ON);
            t.setBackground(Ui.round(a, Ui.GREEN, 20));
            t.setOnClickListener(v -> run.run());
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(a, 100), dp(a, 38));
            p.leftMargin = dp(a, 8);
            r.addView(t, p);
        }
        card.addView(r);
    }

    private static LinearLayout card(Context a, LinearLayout in, boolean on) {
        LinearLayout c = column(a);
        c.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 12));
        GradientDrawable g = Ui.round(a, Ui.CARD, 20);
        if (on) g.setStroke(dp(a, 2), Ui.GREEN);
        c.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(a, 10);
        in.addView(c, p);
        return c;
    }

    // ---------- AI keys ----------

    static void keys(MainActivity a) {
        Sheet s = new Sheet(a, "AI anahtarları");
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            LinearLayout in = s.in;
            in.removeAllViews();
            Keys.Provider active = Keys.active(a);
            String key = Keys.key(a, active);
            boolean set = !key.isEmpty();
            LinearLayout head = column(a);
            head.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14));
            head.setBackground(Ui.round(a, Theme.deep(0xFF2F4A2A), 22));
            head.addView(text(a, set ? "Etkin" : "Henüz anahtar eklenmedi", 12, Ui.ACCENT));
            head.addView(bold(a, set ? active.name : "Aşağıdan bir sağlayıcı seç", 18, Color.WHITE));
            if (set) {
                LinearLayout r = row(a);
                r.addView(text(a, mask(key) + " · " + Keys.model(a, active), 12, Theme.deep(0xFFD5E3CF)), new LinearLayout.LayoutParams(0, -2, 1));
                TextView edit = chip(a, "Düzenle", false);
                edit.setOnClickListener(v -> edit(a, active, fill[0]));
                r.addView(edit, dp(a, 96), dp(a, 38));
                head.addView(r);
            }
            in.addView(head);
            in.addView(label(a, set ? "Diğer sağlayıcılar" : "Sağlayıcılar"));
            LinearLayout list = column(a);
            list.setBackground(Ui.round(a, Ui.CARD, 20));
            for (Keys.Provider v : Keys.ALL) {
                if (set && v == active) continue;
                boolean has = !Keys.key(a, v).isEmpty();
                LinearLayout r = row(a);
                r.setPadding(dp(a, 14), dp(a, 10), dp(a, 12), dp(a, 10));
                TextView letter = bold(a, v.name.substring(0, 1), 15, Ui.INK);
                letter.setGravity(Gravity.CENTER);
                letter.setBackground(Ui.round(a, Ui.LIGHT, 20));
                r.addView(letter, dp(a, 36), dp(a, 36));
                LinearLayout names = column(a);
                names.setPadding(dp(a, 12), 0, 0, 0);
                names.addView(text(a, v.name, 15, Ui.INK));
                names.addView(text(a, has ? "Anahtar kayıtlı" : v.company, 12, grey()));
                r.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
                TextView go = chip(a, has ? "Kullan" : "Ekle", false);
                go.setOnClickListener(x -> {
                    if (has) { Keys.use(a, v); fill[0].run(); }
                    else edit(a, v, fill[0]);
                });
                r.addView(go, dp(a, 84), dp(a, 36));
                if (has) r.setOnClickListener(x -> edit(a, v, fill[0]));
                list.addView(r);
            }
            in.addView(list);
            TextView note = text(a, "Anahtar yalnızca bu telefonda saklanır ve sadece ait olduğu şirkete gönderilir.", 12, grey());
            note.setPadding(dp(a, 4), dp(a, 12), dp(a, 4), 0);
            in.addView(note);
        };
        fill[0].run();
        s.dialog.show();
    }

    private static String mask(String key) {
        return "•••• " + (key.length() > 8 ? key.substring(key.length() - 4) : "");
    }

    private static void edit(MainActivity a, Keys.Provider v, Runnable after) {
        LinearLayout in = column(a);
        String old = Keys.key(a, v);
        EditText key = field(a, in, old.isEmpty() ? "Anahtar" : "Kayıtlı " + mask(old) + " · değiştirmek için yaz", "");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText model = field(a, in, "Model adı", Keys.model(a, v));
        EditText url = v.id.equals("custom") ? field(a, in, "https://… adresi (OpenAI uyumlu)", Keys.url(a, v)) : null;
        // the list of models and a live check, so that it is clear whether the key works
        TextView state = text(a, old.isEmpty() ? "Anahtarı yazıp bağlantıyı test edebilirsin" : "Kayıtlı anahtar var · test edebilirsin", 12, grey());
        state.setPadding(0, dp(a, 8), 0, dp(a, 4));
        LinearLayout tools = row(a);
        TextView list = chip(a, "Modelleri getir", false), test = chip(a, "Bağlantıyı test et", false);
        tools.addView(list, new LinearLayout.LayoutParams(0, dp(a, 40), 1));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, dp(a, 40), 1);
        tp.leftMargin = dp(a, 8);
        tools.addView(test, tp);
        in.addView(tools);
        in.addView(state);
        View.OnClickListener check = x -> {
            boolean wantList = x == list;
            String typed = key.getText().toString().trim();
            String k = typed.isEmpty() ? old : typed;
            String address = url == null ? v.url : url.getText().toString().trim();
            String name = model.getText().toString().trim();
            if (name.isEmpty()) name = v.model;
            if (k.isEmpty() || !address.startsWith("https://")) { state.setText(k.isEmpty() ? "Önce anahtarı yaz" : "Adres https:// ile başlamalı"); return; }
            state.setTextColor(grey());
            state.setText(wantList ? "Modeller alınıyor…" : name + " deneniyor…");
            list.setEnabled(false);
            test.setEnabled(false);
            String chosen = name;
            new Thread(() -> {
                java.util.List<String> found = null;
                Exception problem = null;
                long begun = SystemClock.elapsedRealtime();
                try {
                    if (wantList) found = AiScreen.models(address, k);
                    else AiScreen.ask(address, chosen, k, "Reply with the word OK.", "Reply with the word OK.");
                } catch (Exception e) {
                    problem = e;
                }
                java.util.List<String> names = found;
                Exception failed = problem;
                long took = SystemClock.elapsedRealtime() - begun;
                a.runOnUiThread(() -> {
                    if (a.isDestroyed()) return;
                    list.setEnabled(true);
                    test.setEnabled(true);
                    if (failed != null) {
                        state.setTextColor(0xFFE0706A);
                        state.setText("✗ Çalışmıyor: " + AiScreen.explain(failed));
                    } else if (names == null) {
                        state.setTextColor(0xFF6FBF73);
                        state.setText("✓ Çalışıyor: " + chosen + " (" + String.format(java.util.Locale.ROOT, "%.1f", took / 1000f) + " sn). Kaydet'e bas.");
                    } else if (names.isEmpty()) state.setText("Bu anahtarla kullanılabilir model bulunamadı");
                    else {
                        state.setTextColor(0xFF6FBF73);
                        state.setText("✓ Anahtar geçerli · " + names.size() + " model");
                        String[] items = names.toArray(new String[0]);
                        new Ask(a).setTitle("Model seç").setItems(items, (d, i) -> model.setText(items[i])).show();
                    }
                });
            }).start();
        };
        list.setOnClickListener(check);
        test.setOnClickListener(check);
        AlertDialog.Builder b = new Ask(a).setTitle(v.name).setView(Ui.form(in))
                .setPositiveButton("Kaydet", (d, w) -> {
                    String typed = key.getText().toString().trim(), name = model.getText().toString().trim();
                    String address = url == null ? "" : url.getText().toString().trim();
                    if (typed.isEmpty()) typed = old;
                    if (typed.isEmpty()) a.toast("Anahtar boş");
                    else if (url != null && (!address.startsWith("https://") || name.isEmpty())) a.toast("Adres https:// ile başlamalı ve model adı yazılmalı");
                    else if (!Keys.save(a, v, typed, name, address)) a.toast("Kaydedilemedi");
                    after.run();
                })
                .setNegativeButton("Vazgeç", null);
        if (!old.isEmpty()) b.setNeutralButton("Sil", (d, w) -> { Keys.remove(a, v); after.run(); });
        b.show();
    }

    private static EditText field(Context a, LinearLayout in, String hint, String value) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setText(value);
        e.setSingleLine();
        in.addView(e);
        return e;
    }

    // ---------- screen lock ----------

    private static Dialog cover;
    private static long left;
    private static boolean open;

    static void stopped() { if (open) left = SystemClock.elapsedRealtime(); }

    static void gone() {
        if (cover != null) cover.dismiss();
        cover = null;
    }

    /** Covers the app until the owner is recognised. Coming back within a minute does not ask again. */
    static void guard(MainActivity a) {
        if (!box(a).getBoolean("lock", false) || !a.getSystemService(KeyguardManager.class).isDeviceSecure()) { open = true; return; }
        if (cover != null && cover.isShowing()) return;
        if (open && SystemClock.elapsedRealtime() - left < 60_000) return;
        open = false;
        cover = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar_Fullscreen : android.R.style.Theme_Material_Light_NoActionBar_Fullscreen));
        cover.setCancelable(false);
        LinearLayout v = column(a);
        v.setGravity(Gravity.CENTER);
        v.setBackgroundColor(Ui.BG);
        v.addView(Icons.view(a, "lock-outline", Ui.GREEN), dp(a, 56), dp(a, 56));
        TextView t = bold(a, "DesignLab kilitli", 18, Ui.INK);
        t.setPadding(0, dp(a, 14), 0, dp(a, 18));
        v.addView(t);
        Runnable unlock = () -> ask(a, () -> { open = true; left = SystemClock.elapsedRealtime(); cover.dismiss(); });
        TextView b = chip(a, "Kilidi aç", false);
        b.setTextColor(Ui.ON);
        b.setBackground(Ui.round(a, Ui.GREEN, 24));
        b.setOnClickListener(x -> unlock.run());
        v.addView(b, dp(a, 160), dp(a, 48));
        cover.setContentView(v);
        Press.watch(cover.getWindow());
        cover.setOnKeyListener((d, code, event) -> {
            if (code == android.view.KeyEvent.KEYCODE_BACK) { a.moveTaskToBack(true); return true; }
            return false;
        });
        cover.show();
        unlock.run();
    }

    @SuppressWarnings("deprecation")
    private static void ask(MainActivity a, Runnable ok) {
        BiometricPrompt.Builder b = new BiometricPrompt.Builder(a).setTitle("DesignLab").setSubtitle("Kimliğini doğrula");
        if (Build.VERSION.SDK_INT >= 30)
            b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        else b.setDeviceCredentialAllowed(true);
        b.build().authenticate(new CancellationSignal(), a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) { ok.run(); }
        });
    }

    // ---------- this phone ----------

    private static String gpu;

    private static String device(Context c) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        if (gpu == null) gpu = gpu();
        return "Bu cihaz: " + Build.MODEL + " · " + gpu + "\nUygulama belleği " + Runtime.getRuntime().maxMemory() / 1048576
                + " MB · RAM " + String.format(java.util.Locale.getDefault(), "%.1f GB", m.totalMem / 1073741824.0);
    }

    /** The graphics chip names itself only to a live context, so a tiny one is made for a moment. */
    private static String gpu() {
        try {
            android.opengl.EGLDisplay d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] version = new int[2], count = new int[1];
            EGL14.eglInitialize(d, version, 0, version, 1);
            android.opengl.EGLConfig[] config = new android.opengl.EGLConfig[1];
            EGL14.eglChooseConfig(d, new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE,
                    EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE}, 0, config, 0, 1, count, 0);
            android.opengl.EGLContext context = EGL14.eglCreateContext(d, config[0], EGL14.EGL_NO_CONTEXT,
                    new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
            android.opengl.EGLSurface surface = EGL14.eglCreatePbufferSurface(d, config[0],
                    new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
            EGL14.eglMakeCurrent(d, surface, surface, context);
            String name = GLES20.glGetString(GLES20.GL_RENDERER);
            EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            EGL14.eglDestroySurface(d, surface);
            EGL14.eglDestroyContext(d, context);
            return name == null ? "GPU bilinmiyor" : name;
        } catch (RuntimeException e) {
            return "GPU bilinmiyor";
        }
    }

    // ---------- building blocks ----------

    /** A full screen page with a back button and a scrolling column. */
    // ---------- the app's icon ----------

    private static void icons(MainActivity a, Runnable back) {
        Sheet s = new Sheet(a, "Uygulama simgesi");
        int[] page = {0};                       // 0: the home screen, 1: the opening screen
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            s.in.removeAllViews();
            s.in.addView(Ui.segmented(a, new String[]{"Ana ekran", "Açılış ekranı"}, new String[]{"phone", "image"}, page[0],
                    i -> { page[0] = i; fill[0].run(); }), -1, -2);
            boolean opening = page[0] == 1;
            int now = opening ? AppIcon.openingChoice(a) : AppIcon.chosen(a);
            if (opening) {
                TextView same = text(a, "Uygulama simgesiyle aynı", 14, Ui.INK);
                same.setGravity(Gravity.CENTER);
                same.setBackground(now < 0 ? Ui.round(a, Ui.LIGHT, 16) : Ui.border(a, Ui.BAR, 16));
                same.setOnClickListener(v -> { AppIcon.chooseOpening(a, -1); fill[0].run(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(a, 46));
                p.topMargin = dp(a, 12);
                s.in.addView(same, p);
            }
            LinearLayout line = null;
            for (int i = 0; i < AppIcon.KEYS.length; i++) {
                if (i % 3 == 0) {
                    line = row(a);
                    line.setGravity(Gravity.TOP);
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                    p.topMargin = dp(a, 12);
                    s.in.addView(line, p);
                }
                final int k = i;
                LinearLayout cell = column(a);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, dp(a, 10), 0, dp(a, 8));
                cell.setBackground(i == now ? Ui.round(a, Ui.LIGHT, 20) : Ui.border(a, Ui.BG, 20));
                android.widget.ImageView art = new android.widget.ImageView(a);
                art.setImageDrawable(AppIcon.art(a, i));
                cell.addView(art, dp(a, 72), dp(a, 72));
                TextView name = text(a, AppIcon.NAMES[i], 12, Ui.INK);
                name.setGravity(Gravity.CENTER);
                name.setPadding(0, dp(a, 6), 0, 0);
                cell.addView(name);
                cell.setOnClickListener(v -> {
                    if (opening) AppIcon.chooseOpening(a, k);
                    else if (k != AppIcon.chosen(a)) {
                        AppIcon.choose(a, k);
                        a.toast("Simge değişti. Ana ekranda görünmesi birkaç saniye sürebilir");
                        back.run();
                    }
                    fill[0].run();
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
                p.setMargins(dp(a, 4), 0, dp(a, 4), 0);
                line.addView(cell, p);
            }
            for (int i = AppIcon.KEYS.length; i % 3 != 0; i++) line.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        };
        fill[0].run();
        s.dialog.show();
    }

    private static final class Sheet {
        final Dialog dialog;
        final LinearLayout in;
        Runnable refresh;

        Sheet(MainActivity a, String name) {
            dialog = new Dialog(a, (Theme.night ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar));
            LinearLayout root = column(a);
            root.setBackgroundColor(Ui.BG);
            LinearLayout head = row(a);
            head.setPadding(dp(a, 12), dp(a, 10), dp(a, 14), dp(a, 10));
            head.setBackground(Ui.sheet(a, true));
            View back = Icons.view(a, "arrow-left", Ui.INK);
            FrameLayout round = new FrameLayout(a);
            round.setBackground(Ui.round(a, Ui.LIGHT, 22));
            round.addView(back, new FrameLayout.LayoutParams(dp(a, 22), dp(a, 22), Gravity.CENTER));
            round.setOnClickListener(v -> dialog.dismiss());
            head.addView(round, dp(a, 42), dp(a, 42));
            TextView t = bold(a, name, 19, Ui.INK);
            t.setPadding(dp(a, 12), 0, 0, 0);
            head.addView(t);
            root.addView(head);
            in = column(a);
            in.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 24));
            ScrollView sv = new ScrollView(a);
            sv.addView(in);
            root.addView(sv, -1, -1);
            dialog.setContentView(root);
            Press.watch(dialog.getWindow());
            Window w = dialog.getWindow();
            w.setStatusBarColor(Ui.BAR);
            w.setNavigationBarColor(Ui.BG);
            w.getDecorView().setSystemUiVisibility(Theme.night ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    private static LinearLayout group(Context a, LinearLayout in, String name) {
        in.addView(label(a, name));
        LinearLayout g = column(a);
        g.setBackground(Ui.round(a, Ui.CARD, 20));
        in.addView(g);
        return g;
    }

    private static LinearLayout line(Context a, LinearLayout group, String icon, String name, String about) {
        LinearLayout r = row(a);
        r.setPadding(dp(a, 14), dp(a, 11), dp(a, 12), dp(a, 11));
        r.addView(Icons.view(a, icon, Ui.GREEN), dp(a, 24), dp(a, 24));
        LinearLayout names = column(a);
        names.setPadding(dp(a, 14), 0, dp(a, 8), 0);
        names.addView(text(a, name, 15, Ui.INK));
        names.addView(text(a, about, 12, grey()));
        r.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        group.addView(r);
        return r;
    }

    private static void item(Context a, LinearLayout group, String icon, String name, String about, View.OnClickListener l) {
        LinearLayout r = line(a, group, icon, name, about);
        r.addView(Icons.view(a, "chevron-right", grey()), dp(a, 22), dp(a, 22));
        r.setOnClickListener(l);
    }

    private static Switch toggle(Context a, LinearLayout group, String icon, String name, String about, boolean on) {
        LinearLayout r = line(a, group, icon, name, about);
        Switch s = new Switch(a);
        s.setChecked(on);
        r.addView(s);
        r.setOnClickListener(v -> s.toggle());
        return s;
    }

    private static TextView label(Context a, String s) {
        TextView t = bold(a, s, 13, Ui.GREEN);
        t.setPadding(dp(a, 6), dp(a, 16), 0, dp(a, 8));
        return t;
    }

    private static TextView chip(Context a, String s, boolean on) {
        TextView t = text(a, s, 14, Ui.INK);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(a, on ? Ui.LIGHT : Ui.CHIP, 20));
        return t;
    }

    private static TextView text(Context a, String s, int sp, int color) {
        TextView t = Ui.text(a, s, sp);
        t.setTextColor(color);
        return t;
    }

    private static TextView bold(Context a, String s, int sp, int color) {
        TextView t = text(a, s, sp, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static int dp(Context c, float v) { return Ui.dp(c, v); }
    private static LinearLayout column(Context c) { LinearLayout v = new LinearLayout(c); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private static LinearLayout row(Context c) { LinearLayout v = new LinearLayout(c); v.setGravity(Gravity.CENTER_VERTICAL); v.setBaselineAligned(false); return v; }
}
