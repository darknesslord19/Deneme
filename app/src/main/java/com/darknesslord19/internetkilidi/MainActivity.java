package com.darknesslord19.internetkilidi;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Icon;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class MainActivity extends Activity {
    private static final int REQ_VPN = 10, REQ_GATE = 20, REQ_SETUP = 21, REQ_VERIFY = 22;

    private static final class App {
        String name, pkg;
        Drawable icon;
        boolean system, internet, launchable;
    }

    private final List<App> all = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private Set<String> blocked;
    private Switch master, lockSwitch;
    private TextView status, summary, empty;
    private EditText search;
    private RadioGroup filters;
    private Adapter adapter;
    private boolean loading, updating, gating;
    private boolean lockTab;
    private String draftSource, draftDecoy;
    private String shortcutSource, shortcutTarget;
    private Runnable afterVerify;

    private final BroadcastReceiver state = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refreshHeader(); }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_main);
        blocked = Prefs.blocked(this);
        master = findViewById(R.id.master);
        lockSwitch = findViewById(R.id.lockSwitch);
        lockSwitch.setOnCheckedChangeListener((v, checked) -> {
            if (!updating) toggleLock(checked);
        });
        status = findViewById(R.id.status);
        summary = findViewById(R.id.summary);
        empty = findViewById(R.id.empty);
        search = findViewById(R.id.search);
        filters = findViewById(R.id.filters);
        ListView list = findViewById(R.id.list);
        adapter = new Adapter();
        list.setEmptyView(empty);
        list.setAdapter(adapter);

        // Dokunma ve kaydırmayı yakalar; kodla yapılan güncellemeler "updating" ile atlanır
        master.setOnCheckedChangeListener((v, checked) -> {
            if (updating) return;
            if (checked) requestStart();
            else BlockerService.send(this, BlockerService.ACTION_STOP);
        });
        filters.setOnCheckedChangeListener((g, id) -> filter());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        findViewById(R.id.navNet).setOnClickListener(v -> showTab(false));
        findViewById(R.id.navLock).setOnClickListener(v -> showTab(true));
        findViewById(R.id.settings).setOnClickListener(v -> securitySheet());
        findViewById(R.id.slotSource).setOnClickListener(v -> pickApp("Korunacak uygulama", sourceOptions(null), a -> {
            draftSource = a.pkg;
            if (a.pkg.equals(draftDecoy)) draftDecoy = null;
            renderLock();
        }));
        findViewById(R.id.slotDecoy).setOnClickListener(v -> pickApp("Yerine ne açılsın?", pairOptions(draftSource), a -> {
            draftDecoy = a.pkg;
            renderLock();
        }));
        findViewById(R.id.savePair).setOnClickListener(v -> savePair());
        findViewById(R.id.editCrash).setOnClickListener(v -> crashEditor());
        findViewById(R.id.cutSource).setOnClickListener(v ->
                pickApp("Kısayol hangi uygulama gibi görünsün?", launchableExcept(shortcutTarget), a -> {
                    shortcutSource = a.pkg;
                    renderLock();
                }));
        findViewById(R.id.cutTarget).setOnClickListener(v ->
                pickApp("Kısayol hangi uygulamayı açsın?", decoyOptions(shortcutSource), a -> {
                    shortcutTarget = a.pkg;
                    renderLock();
                }));
        findViewById(R.id.makeShortcut).setOnClickListener(v -> makeShortcut());
        findViewById(R.id.diag).setOnClickListener(v -> diagSheet());
        findViewById(R.id.popupPermission).setOnClickListener(v -> new Sheet(this, "Seçilen uygulama açılmıyorsa",
                "Açılan izin ekranında \"Arka planda çalışırken açılır pencere göster\" iznini açın "
                        + "(adı telefona göre biraz farklı olabilir). Ardından Erişilebilirlik hizmetini kapatıp yeniden açın.")
                .button("Telefon izinlerini aç", true, this::openPhonePermissions)
                .button("Erişilebilirlik ayarları", false, () ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .show(false));
        findViewById(R.id.unlockNow).setOnClickListener(v -> {
            if (!Lock.hasPin(this)) {
                setupPin();
            } else if (Lock.gate(this)) {
                // Uygulamaya girerken PIN zaten doğrulandı
                Lock.unlockTemporarily();
                toast("Kilit 1 dakika açık");
            } else {
                startActivity(new Intent(this, AuthActivity.class).setAction(AuthActivity.UNLOCK));
            }
        });
        findViewById(R.id.lockNow).setOnClickListener(v -> {
            RedirectService.lockNow();
            toast("Kilitlendi");
        });
        findViewById(R.id.clear).setOnClickListener(v -> new Sheet(this, "Engelleri kaldır",
                "Tüm uygulamaların internet engeli kaldırılsın mı?")
                .button("Kaldır", true, () -> {
                    blocked.clear();
                    save();
                    filter();
                })
                .button("Vazgeç", false, null)
                .show(false));
        if (saved != null) lockTab = saved.getBoolean("lockTab");
        showTab(lockTab);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 11);
        }
    }

    // 33 altında bayrak yok; alıcı yalnızca başlığı yeniler
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(BlockerService.ACTION_STATE);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(state, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(state, f);
        // İşlem sonlandırılmış ama koruma açık kalmalıysa geri getir
        if (!BlockerService.running && Prefs.enabled(this)) {
            if (VpnService.prepare(this) == null) BlockerService.send(this, BlockerService.ACTION_START);
            else Prefs.setEnabled(this, false);
        }
        refreshHeader();
        load();
    }

    @Override protected void onStart() {
        super.onStart();
        // PIN varsa içerik doğrulanana kadar gizli kalır
        boolean locked = Lock.gate(this) && !Lock.appAuthed;
        findViewById(R.id.root).setVisibility(locked ? View.INVISIBLE : View.VISIBLE);
        if (locked && !gating) {
            gating = true;
            startActivityForResult(new Intent(this, AuthActivity.class).setAction(AuthActivity.GATE), REQ_GATE);
        }
    }

    @Override protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) Lock.appAuthed = false;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("lockTab", lockTab);
    }

    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }

    private void showTab(boolean lock) {
        lockTab = lock;
        findViewById(R.id.netPage).setVisibility(lock ? View.GONE : View.VISIBLE);
        findViewById(R.id.lockPage).setVisibility(lock ? View.VISIBLE : View.GONE);
        findViewById(R.id.navNet).setSelected(!lock);
        findViewById(R.id.navLock).setSelected(lock);
        ((TextView) findViewById(R.id.pageTitle)).setText(lock ? R.string.tab_lock : R.string.app_name);
        refreshHeader();
        renderLock();
    }

    private void setupPin() {
        startActivityForResult(new Intent(this, AuthActivity.class).setAction(AuthActivity.SETUP), REQ_SETUP);
    }

    /** Açılış şifresi kapalıyken güvenlik ayarı değiştirmek için eski PIN istenir. */
    private void verified(Runnable action) {
        if (!Lock.hasPin(this) || Lock.gate(this)) {
            action.run();
            return;
        }
        afterVerify = action;
        startActivityForResult(new Intent(this, AuthActivity.class).setAction(AuthActivity.GATE), REQ_VERIFY);
    }

    private void securitySheet() {
        boolean gate = Lock.gate(this);
        Sheet sheet = new Sheet(this, "Güvenlik", !Lock.hasPin(this)
                ? "Henüz PIN yok. Açılış şifresi ve uygulama kilidi için PIN belirleyin."
                : gate ? "Uygulama açılışında şifre isteniyor."
                : "Açılışta şifre istenmiyor. Telefonu kullanan herkes ayarları değiştirebilir.");
        Switch s = new Switch(this);
        s.setText("Açılışta şifre iste");
        s.setTextSize(16);
        s.setTextColor(getColor(R.color.text));
        s.setMinHeight(sheet.dp(56));
        s.setChecked(gate);
        s.setOnCheckedChangeListener((v, on) -> {
            sheet.dialog.dismiss();
            if (on && !Lock.hasPin(this)) {
                Lock.setGate(this, true);
                setupPin();
                return;
            }
            verified(() -> {
                Lock.setGate(this, on);
                Lock.appAuthed = true;
                if (BlockerService.running) BlockerService.send(this, BlockerService.ACTION_RELOAD);
                toast(on ? "Açılış şifresi açık" : "Açılış şifresi kapalı");
            });
        });
        sheet.body.addView(s);
        sheet.button(Lock.hasPin(this) ? "PIN değiştir" : "PIN belirle", true, () -> verified(this::setupPin));
        sheet.show(false);
    }

    private void toggleLock(boolean on) {
        if (on && !Lock.hasPin(this)) {
            refreshHeader();
            setupPin();
            return;
        }
        Lock.setEnabled(this, on);
        TileHelper.refresh(this);
        if (!on) RedirectService.lockNow();
        RedirectService.refresh();
        refreshHeader();
        if (on && !Lock.serviceOn(this)) askService();
    }

    /** Xiaomi'nin izin ekranını açar; başka telefonlarda uygulama bilgisine gider. */
    private void openPhonePermissions() {
        Intent miui = new Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity")
                .putExtra("extra_pkgname", getPackageName());
        try {
            startActivity(miui);
        } catch (ActivityNotFoundException | SecurityException e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private void diagSheet() {
        String report = Diag.report(this);
        new Sheet(this, "Tanı raporu", report)
                .button("Raporu kopyala", true, () -> {
                    getSystemService(ClipboardManager.class)
                            .setPrimaryClip(ClipData.newPlainText("Tanı raporu", report));
                    toast("Rapor kopyalandı");
                })
                .button("Kapat", false, null)
                .show(false);
    }

    private List<App> launchableExcept(String other) {
        List<App> out = new ArrayList<>();
        for (App a : all) if (a.launchable && !a.pkg.equals(other)) out.add(a);
        return out;
    }

    private void makeShortcut() {
        App look = shortcutSource == null ? null : find(shortcutSource);
        App open = shortcutTarget == null ? null : find(shortcutTarget);
        if (look == null || open == null) {
            toast("İki + kutusundan da uygulama seçin");
            return;
        }
        publishShortcut(look, open);
    }

    /** Yeni kısayol ister; ana ekranda zaten varsa hedefini günceller. */
    private void publishShortcut(App look, App open) {
        ShortcutManager manager = getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) {
            toast("Ana ekran uygulamanız kısayol eklemeyi desteklemiyor");
            return;
        }
        int size = Math.max(manager.getIconMaxWidth(), 144);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        // Listedeki ikonun boyutunu bozmamak için kopyası çizilir
        Drawable icon = look.icon.getConstantState() == null ? look.icon
                : look.icon.getConstantState().newDrawable().mutate();
        icon.setBounds(0, 0, size, size);
        icon.draw(new Canvas(bitmap));
        String id = Shortcuts.id(look.pkg);
        ShortcutInfo info = new ShortcutInfo.Builder(this, id)
                .setShortLabel(look.name)
                .setIcon(Icon.createWithBitmap(bitmap))
                .setIntent(new Intent(this, ShortcutActivity.class)
                        .setAction(Intent.ACTION_VIEW)
                        .putExtra(ShortcutActivity.EXTRA_TARGET, open.pkg))
                .build();
        try {
            // Daha önce listeden silinmiş kısayol yeniden kullanılabilsin
            manager.enableShortcuts(Collections.singletonList(id));
            for (ShortcutInfo old : manager.getPinnedShortcuts()) {
                if (old.getId().equals(id)) {
                    manager.updateShortcuts(Collections.singletonList(info));
                    Shortcuts.save(this, look.pkg, open.pkg);
                    renderLock();
                    showShortcutHelp("Kısayol güncellendi",
                            "Ana ekrandaki " + look.name + " kısayolu artık " + open.name + " uygulamasını açacak.");
                    return;
                }
            }
            if (!manager.requestPinShortcut(info, null)) {
                toast("Kısayol oluşturulamadı: ana ekran isteği kabul etmedi");
                return;
            }
            Shortcuts.save(this, look.pkg, open.pkg);
            renderLock();
            showShortcutHelp("Kısayol isteği gönderildi",
                    "Onay penceresi çıkarsa onaylayın. Ana ekranda görünmüyorsa telefon izinlerinden "
                            + "\"Ana ekran kısayolları\" iznini açıp yeniden deneyin.");
        } catch (RuntimeException e) {
            Diag.note(this, "kısayol oluşturulamadı: " + e);
            toast("Kısayol oluşturulamadı");
        }
    }

    private void renderShortcuts() {
        Map<String, ShortcutInfo> pinned = Shortcuts.pinned(this);
        Map<String, String> items = Shortcuts.all(this, pinned);
        ((TextView) findViewById(R.id.shortcutsTitle)).setText("KISAYOLLAR (" + items.size() + ")");
        LinearLayout box = findViewById(R.id.shortcuts);
        box.removeAllViews();
        if (items.isEmpty()) box.addView(emptyRow("Henüz kısayol yok."));
        for (Map.Entry<String, String> e : items.entrySet()) {
            String look = e.getKey(), target = e.getValue();
            View row = getLayoutInflater().inflate(R.layout.row_pair, box, false);
            bind(R.id.fromIcon, R.id.fromName, row, look, true);
            bind(R.id.toIcon, R.id.toName, row, target, true);
            row.findViewById(R.id.from).setOnClickListener(v -> republish(look, target));
            row.findViewById(R.id.to).setOnClickListener(v ->
                    pickApp("Kısayol hangi uygulamayı açsın?", decoyOptions(look), a -> {
                        App source = find(look);
                        if (source != null) publishShortcut(source, a);
                    }));
            View remove = row.findViewById(R.id.remove);
            remove.setContentDescription("Kısayolu sil");
            remove.setOnClickListener(v -> new Sheet(this, "Kısayolu sil",
                    "Kısayol devre dışı bırakılır ve listeden kaldırılır. Android, uygulamanın ana ekrandaki "
                            + "simgeyi silmesine izin vermez; simge kalırsa elle kaldırın.")
                    .button("Sil", true, () -> {
                        ShortcutManager manager = getSystemService(ShortcutManager.class);
                        if (manager != null) {
                            manager.disableShortcuts(Collections.singletonList(Shortcuts.id(look)),
                                    "Bu kısayol silindi");
                        }
                        Shortcuts.forget(this, look);
                        renderLock();
                    })
                    .button("Vazgeç", false, null)
                    .show(false));
            LinearLayout group = new LinearLayout(this);
            group.setOrientation(LinearLayout.VERTICAL);
            group.addView(row);
            box.addView(group);
            if (!pinned.containsKey(look)) {
                TextView note = new TextView(this);
                note.setText("Ana ekranda görünmüyor · yeniden eklemek için soldaki ikona dokunun");
                note.setTextColor(getColor(R.color.muted));
                note.setTextSize(12);
                note.setPadding(0, 0, 0, 12);
                group.addView(note);
            }
        }
    }

    private TextView emptyRow(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(getColor(R.color.muted));
        view.setTextSize(12.5f);
        view.setGravity(Gravity.CENTER);
        int pad = Math.round(18 * getResources().getDisplayMetrics().density);
        view.setPadding(0, pad, 0, pad);
        return view;
    }

    private void republish(String look, String target) {
        App source = find(look), open = find(target);
        if (source == null || open == null) toast("Uygulama bulunamadı");
        else publishShortcut(source, open);
    }

    private void showShortcutHelp(String title, String message) {
        new Sheet(this, title, message)
                .button("Tamam", true, null)
                .button("Telefon izinlerini aç", false, this::openPhonePermissions)
                .show(false);
    }

    private EditText field(Sheet sheet, String label, String value, int maxLength) {
        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(getColor(R.color.muted));
        name.setPadding(sheet.dp(4), sheet.dp(10), 0, sheet.dp(4));
        sheet.body.addView(name);
        EditText input = new EditText(this);
        input.setText(value);
        input.setTextColor(getColor(R.color.text));
        input.setTextSize(15);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        input.setBackgroundResource(R.drawable.field_bg);
        input.setPadding(sheet.dp(14), sheet.dp(12), sheet.dp(14), sheet.dp(12));
        sheet.body.addView(input);
        return input;
    }

    private void crashEditor() {
        Sheet sheet = new Sheet(this, "Çökme ekranı",
                "{uygulama} yazdığınız yere korunan uygulamanın adı gelir. Mesaj boş kalabilir. "
                        + "Düğmeye belirlediğiniz süre kadar basılı tutunca PIN ekranı açılır.");
        EditText title = field(sheet, "Başlık", Lock.crashTitle(this), 80);
        EditText message = field(sheet, "Mesaj (isteğe bağlı)", Lock.crashMessage(this), 160);
        EditText button = field(sheet, "Düğme yazısı", Lock.crashButton(this), 40);
        final int[] seconds = {Lock.holdSeconds(this)};
        TextView holdLabel = new TextView(this);
        holdLabel.setTextColor(getColor(R.color.text));
        holdLabel.setPadding(sheet.dp(4), sheet.dp(14), 0, 0);
        holdLabel.setText("Basılı tutma süresi: " + seconds[0] + " saniye");
        sheet.body.addView(holdLabel);
        SeekBar bar = new SeekBar(this);
        bar.setMin(1);
        bar.setMax(10);
        bar.setProgress(seconds[0]);
        bar.setMinimumHeight(sheet.dp(48));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                seconds[0] = value;
                holdLabel.setText("Basılı tutma süresi: " + value + " saniye");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        sheet.body.addView(bar);
        Runnable store = () -> Lock.setCrashScreen(this, title.getText().toString(),
                message.getText().toString(), button.getText().toString(), seconds[0]);
        sheet.button("Kaydet", true, () -> {
            store.run();
            if (!Lock.hasPin(this)) setupPin();
            else toast("Kaydedildi");
        });
        sheet.button("Kaydet ve önizle", false, () -> {
            store.run();
            if (RedirectService.connected()) RedirectService.preview();
            else toast("Önizleme için önce uygulama kilidi servisini açın");
        });
        sheet.button("Varsayılana dön", false, () -> {
            Lock.setCrashScreen(this, "", "", "", 3);
            toast("Varsayılan yazılar geri yüklendi");
        });
        sheet.show(false);
    }

    private void askService() {
        new Sheet(this, "Erişilebilirlik izni gerekli",
                "Korunan uygulamanın açıldığını anlamak için gereklidir. Ekran içeriği okunmaz.\n\n"
                        + "1) Listede \"İnternet Kilidi – Uygulama Kilidi\" hizmetini açın.\n\n"
                        + "2) \"Kısıtlanmış ayar\" uyarısı çıkarsa: Uygulama bilgisi > sağ üst menü > Kısıtlanmış ayarlara izin ver.\n\n"
                        + "3) Xiaomi telefonlarda \"Arka planda açılır pencere göster\" ve \"Otomatik başlatma\" izinlerini açın; pil kısıtlamasını kaldırın.")
                .button("Erişilebilirlik ayarları", true, () ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .button("Uygulama bilgisi", false, () ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null))))
                .button("Sonra", false, null)
                .show(false);
    }

    private App fakeCrash() {
        App a = new App();
        a.pkg = Lock.FAKE_CRASH;
        a.name = "Sahte çökme uyarısı";
        a.icon = getDrawable(R.drawable.ic_crash);
        return a;
    }

    private List<App> pairOptions(String source) {
        List<App> out = decoyOptions(source);
        out.add(0, fakeCrash());
        return out;
    }

    private App find(String pkg) {
        if (Lock.FAKE_CRASH.equals(pkg)) return fakeCrash();
        for (App a : all) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    /** Korunabilecekler: başka bir eşleşmede kullanılmayan uygulamalar. */
    private List<App> sourceOptions(String current) {
        Map<String, String> locks = Lock.all(this);
        List<App> out = new ArrayList<>();
        for (App a : all) {
            if (a.launchable && !locks.containsValue(a.pkg)
                    && (!locks.containsKey(a.pkg) || a.pkg.equals(current))) out.add(a);
        }
        return out;
    }

    /** Açılabilecekler: korunan uygulamalar hariç (döngü olmasın). */
    private List<App> decoyOptions(String source) {
        Map<String, String> locks = Lock.all(this);
        List<App> out = new ArrayList<>();
        for (App a : all) {
            if (a.launchable && !locks.containsKey(a.pkg) && !a.pkg.equals(source)) out.add(a);
        }
        return out;
    }

    private interface Picked { void accept(App a); }

    /** İkonlu ve aramalı uygulama seçme penceresi. */
    private void pickApp(String title, List<App> options, Picked picked) {
        if (all.isEmpty()) {
            toast("Uygulamalar yükleniyor, biraz bekleyin");
            return;
        }
        Locale tr = new Locale("tr", "TR");
        List<App> visible = new ArrayList<>(options);
        BaseAdapter picks = new BaseAdapter() {
            @Override public int getCount() { return visible.size(); }
            @Override public Object getItem(int i) { return visible.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup parent) {
                if (v == null) v = getLayoutInflater().inflate(R.layout.row_pick, parent, false);
                ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(visible.get(i).icon);
                ((TextView) v.findViewById(R.id.name)).setText(visible.get(i).name);
                return v;
            }
        };
        Sheet sheet = new Sheet(this, title, null);
        EditText query = new EditText(this);
        query.setHint(R.string.search);
        query.setSingleLine(true);
        query.setBackgroundResource(R.drawable.slot_bg);
        query.setPadding(sheet.dp(16), 0, sheet.dp(16), 0);
        query.setTextColor(getColor(R.color.text));
        query.setHintTextColor(getColor(R.color.muted));
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setAdapter(picks);
        sheet.body.addView(query, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sheet.dp(48)));
        sheet.body.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        sheet.body.setLayoutParams(fill);
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                String q = s.toString().trim().toLowerCase(tr);
                visible.clear();
                for (App x : options) if (x.name.toLowerCase(tr).contains(q)) visible.add(x);
                picks.notifyDataSetChanged();
            }
        });
        list.setOnItemClickListener((parent, view, i, id) -> {
            App chosen = visible.get(i);
            sheet.dialog.dismiss();
            picked.accept(chosen);
        });
        sheet.show(true);
    }

    private void savePair() {
        if (draftSource == null || draftDecoy == null) {
            toast("İki + kutusundan da uygulama seçin");
            return;
        }
        Map<String, String> locks = Lock.all(this);
        if (locks.containsKey(draftDecoy) || locks.containsValue(draftSource)) {
            toast("Bu seçim mevcut bir eşleşmeyle çakışıyor");
            return;
        }
        Lock.put(this, draftSource, draftDecoy);
        draftSource = draftDecoy = null;
        renderLock();
        // Eşleşme tek başına yetmez: kilidi aç, gerekiyorsa PIN ve izin iste
        if (!Lock.enabled(this) || !Lock.hasPin(this)) {
            toggleLock(true);
        } else {
            refreshHeader();
            if (!Lock.serviceOn(this)) askService();
        }
    }

    private void bind(int iconId, int nameId, View root, String pkg, boolean plus) {
        ImageView icon = root.findViewById(iconId);
        TextView name = root.findViewById(nameId);
        App a = pkg == null ? null : find(pkg);
        if (a != null) {
            icon.setBackground(null);
            icon.setPadding(0, 0, 0, 0);
            icon.setImageTintList(null);
            icon.setImageDrawable(a.icon);
            name.setText(a.name);
        } else {
            int pad = Math.round(9 * getResources().getDisplayMetrics().density);
            icon.setBackgroundResource(R.drawable.plus_circle);
            icon.setPadding(pad, pad, pad, pad);
            icon.setImageResource(R.drawable.ic_plus);
            icon.setImageTintList(plus ? getColorStateList(R.color.accent) : null);
            name.setText(pkg == null ? "" : loading ? "…" : "Bulunamadı");
        }
    }

    private void renderLock() {
        View root = findViewById(R.id.root);
        bind(R.id.slotSourceIcon, R.id.slotSourceName, root, draftSource, true);
        bind(R.id.slotDecoyIcon, R.id.slotDecoyName, root, draftDecoy, true);
        findViewById(R.id.savePair).setEnabled(draftSource != null && draftDecoy != null);
        bind(R.id.cutSourceIcon, R.id.cutSourceName, root, shortcutSource, true);
        bind(R.id.cutTargetIcon, R.id.cutTargetName, root, shortcutTarget, true);
        findViewById(R.id.makeShortcut).setEnabled(shortcutSource != null && shortcutTarget != null);

        renderShortcuts();

        Map<String, String> locks = new TreeMap<>(Lock.all(this));
        ((TextView) findViewById(R.id.pairsTitle)).setText("EŞLEŞMELER (" + locks.size() + ")");
        LinearLayout box = findViewById(R.id.pairs);
        box.removeAllViews();
        if (locks.isEmpty()) box.addView(emptyRow("Henüz eşleşme yok. Yukarıdan yeni bir eşleşme ekleyin."));
        refreshLockCard();
        for (Map.Entry<String, String> e : locks.entrySet()) {
            String source = e.getKey(), decoy = e.getValue();
            View row = getLayoutInflater().inflate(R.layout.row_pair, box, false);
            bind(R.id.fromIcon, R.id.fromName, row, source, true);
            bind(R.id.toIcon, R.id.toName, row, decoy, true);
            row.findViewById(R.id.from).setOnClickListener(v ->
                    pickApp("Korunacak uygulama", sourceOptions(source), a -> {
                        if (a.pkg.equals(decoy)) {
                            toast("İki uygulama aynı olamaz");
                            return;
                        }
                        Lock.remove(this, source);
                        Lock.put(this, a.pkg, decoy);
                        renderLock();
                    }));
            row.findViewById(R.id.to).setOnClickListener(v ->
                    pickApp("Yerine ne açılsın?", pairOptions(source), a -> {
                        Lock.put(this, source, a.pkg);
                        renderLock();
                    }));
            row.findViewById(R.id.remove).setOnClickListener(v -> new Sheet(this, "Eşleşmeyi sil",
                    "Bu uygulama artık korunmayacak.")
                    .button("Sil", true, () -> {
                        Lock.remove(this, source);
                        renderLock();
                        refreshHeader();
                    })
                    .button("Vazgeç", false, null)
                    .show(false));
            box.addView(row);
        }
    }

    @Override protected void onPause() {
        unregisterReceiver(state);
        super.onPause();
    }

    private void requestStart() {
        Intent consent = VpnService.prepare(this);
        if (consent != null) startActivityForResult(consent, REQ_VPN);
        else BlockerService.send(this, BlockerService.ACTION_START);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_VERIFY) {
            Runnable next = afterVerify;
            afterVerify = null;
            if (result == RESULT_OK && next != null) next.run();
            return;
        }
        if (req == REQ_GATE) {
            gating = false;
            if (result != RESULT_OK) finish();
            return;
        }
        if (req == REQ_SETUP) {
            if (result == RESULT_OK) {
                Toast.makeText(this, "PIN kaydedildi", Toast.LENGTH_SHORT).show();
                // Engelleme bildirimindeki PIN'siz "Durdur" düğmesi kalksın
                if (BlockerService.running) BlockerService.send(this, BlockerService.ACTION_RELOAD);
                if (lockTab && !Lock.enabled(this)) toggleLock(true);
                refreshHeader();
            }
            return;
        }
        if (req != REQ_VPN) return;
        if (result == RESULT_OK) {
            BlockerService.send(this, BlockerService.ACTION_START);
        } else {
            master.setChecked(false);
            Toast.makeText(this, "VPN izni verilmeden engelleme yapılamaz", Toast.LENGTH_LONG).show();
        }
    }

    private void load() {
        if (loading) return;
        loading = true;
        if (all.isEmpty()) empty.setText("Uygulamalar yükleniyor…");
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<App> result = new ArrayList<>();
            for (PackageInfo p : pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
                if (p.packageName.equals(getPackageName()) || p.applicationInfo == null) continue;
                boolean internet = usesInternet(p.requestedPermissions);
                boolean launchable = pm.getLaunchIntentForPackage(p.packageName) != null;
                if (!internet && !launchable) continue;
                App a = new App();
                a.internet = internet;
                a.launchable = launchable;
                a.pkg = p.packageName;
                a.name = p.applicationInfo.loadLabel(pm).toString();
                a.icon = p.applicationInfo.loadIcon(pm);
                a.system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        && !launchable;
                result.add(a);
            }
            Collator tr = Collator.getInstance(new Locale("tr", "TR"));
            Set<String> first = Prefs.blocked(this);
            result.sort((x, y) -> {
                boolean bx = first.contains(x.pkg), by = first.contains(y.pkg);
                return bx != by ? (bx ? -1 : 1) : tr.compare(x.name, y.name);
            });
            runOnUiThread(() -> {
                loading = false;
                all.clear();
                all.addAll(result);
                empty.setText("Eşleşen uygulama yok");
                filter();
                renderLock();
            });
        }).start();
    }

    private static boolean usesInternet(String[] perms) {
        if (perms == null) return false;
        for (String p : perms) if (Manifest.permission.INTERNET.equals(p)) return true;
        return false;
    }

    private void filter() {
        Locale tr = new Locale("tr", "TR");
        String q = search.getText().toString().trim().toLowerCase(tr);
        int mode = filters.getCheckedRadioButtonId();
        shown.clear();
        for (App a : all) {
            if (!a.internet) continue;
            if (mode == R.id.f_user && a.system) continue;
            if (mode == R.id.f_system && !a.system) continue;
            if (mode == R.id.f_blocked && !blocked.contains(a.pkg)) continue;
            if (!q.isEmpty() && !a.name.toLowerCase(tr).contains(q) && !a.pkg.contains(q)) continue;
            shown.add(a);
        }
        adapter.notifyDataSetChanged();
        refreshHeader();
    }

    private void save() {
        Prefs.setBlocked(this, blocked);
        if (BlockerService.running) BlockerService.send(this, BlockerService.ACTION_RELOAD);
        refreshHeader();
    }

    /** "HH:mm:ss paket: olay" kaydını uygulama adlarıyla okunur hale getirir. */
    private String readableEvent() {
        String event = Lock.lastEvent(this);
        if (event == null) return "Son olay · henüz algılanmadı";
        int space = event.indexOf(' ');
        String time = space >= 5 ? event.substring(0, 5) : "";
        String text = event.substring(space + 1);
        for (String part : text.split("[\\s,:]+")) {
            if (part.indexOf('.') < 1) continue;
            App a = find(part);
            if (a != null) text = text.replace(part, a.name);
        }
        return "Son olay · " + time + " · " + text;
    }

    private void refreshLockCard() {
        boolean enabled = Lock.enabled(this), service = Lock.serviceOn(this);
        boolean working = enabled && service && RedirectService.connected();
        updating = true;
        lockSwitch.setChecked(enabled);
        updating = false;
        ((TextView) findViewById(R.id.lockStatus)).setText(!enabled ? "Kilit kapalı"
                : !service ? "İzin gerekli" : working ? "Kilit açık" : "Servis çalışmıyor");
        ((TextView) findViewById(R.id.lockInfo)).setText(
                enabled && !service ? "Kapatıp açarak erişilebilirlik iznini verin"
                        : enabled && !working ? "Erişilebilirlik hizmetini kapatıp yeniden açın"
                        : Lock.all(this).size() + (working ? " uygulama korunuyor" : " uygulama seçili"));
        ((TextView) findViewById(R.id.lockEvent)).setText(readableEvent());
        findViewById(R.id.lockCard).setBackgroundResource(working ? R.drawable.status_on : R.drawable.panel);
        ImageView badge = findViewById(R.id.lockBadge);
        badge.setBackgroundResource(working ? R.drawable.badge_on : R.drawable.badge_off);
        badge.setImageTintList(getColorStateList(working ? R.color.ink : R.color.muted));
    }

    private void refreshHeader() {
        refreshLockCard();
        boolean on = BlockerService.running;
        updating = true;
        master.setChecked(on);
        updating = false;
        status.setText(on ? "Koruma açık" : "Koruma kapalı");
        status.setTextColor(getColor(on ? R.color.accent : R.color.text));
        int n = blocked.size();
        summary.setText(n == 0 ? "Engellemek istediğiniz uygulamaları seçin"
                : on ? n + " uygulamanın interneti kesik"
                : n + " uygulama seçili · engellemek için korumayı açın");
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View v, ViewGroup parent) {
            if (v == null) v = getLayoutInflater().inflate(R.layout.row_app, parent, false);
            App a = shown.get(i);
            ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(a.icon);
            ((TextView) v.findViewById(R.id.name)).setText(a.name);
            ((TextView) v.findViewById(R.id.pkg)).setText(a.system ? "Sistem · " + a.pkg : a.pkg);
            Switch s = v.findViewById(R.id.toggle);
            s.setOnCheckedChangeListener(null); // geri dönüştürülen satır
            s.setChecked(blocked.contains(a.pkg));
            s.setContentDescription(a.name + " internetini kes");
            s.setOnCheckedChangeListener((x, checked) -> set(a, checked));
            v.setOnClickListener(x -> s.toggle());
            return v;
        }

        private void set(App a, boolean block) {
            if (block) blocked.add(a.pkg); else blocked.remove(a.pkg);
            save();
            // Liste, switch olayı bittikten sonra yenilenir
            if (filters.getCheckedRadioButtonId() == R.id.f_blocked) {
                findViewById(R.id.list).post(MainActivity.this::filter);
            }
        }
    }
}
