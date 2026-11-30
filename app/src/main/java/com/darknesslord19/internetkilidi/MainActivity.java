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
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioGroup;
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
    private Switch master;
    private TextView status, summary, empty;
    private EditText search;
    private RadioGroup filters;
    private Adapter adapter;
    private boolean loading, updating, gating;
    private boolean lockTab;
    private String draftSource, draftDecoy;
    private String shortcutSource, shortcutTarget;
    private Sheet errorSheet;
    private final Runnable healthCheck = this::showProblems;
    private Runnable afterVerify;

    private final BroadcastReceiver state = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refreshHeader(); }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_main);
        blocked = Prefs.blocked(this);
        master = findViewById(R.id.master);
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
            if (lockTab) toggleLock(checked);
            else if (checked) requestStart();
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
        findViewById(R.id.slotDecoy).setOnClickListener(v -> pickApp("Yerine ne açılsın?", decoyOptions(draftSource), a -> {
            draftDecoy = a.pkg;
            renderLock();
        }));
        findViewById(R.id.savePair).setOnClickListener(v -> savePair());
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
        // Servisin yeniden bağlanmasına zaman tanı
        findViewById(R.id.root).postDelayed(healthCheck, 2500);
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
        ShortcutManager manager = getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) {
            showError("Kısayol desteklenmiyor", "Ana ekran uygulamanız kısayol eklemeye izin vermiyor.");
            return;
        }
        int size = Math.max(manager.getIconMaxWidth(), 144);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        // Listedeki ikonun boyutunu bozmamak için kopyası çizilir
        Drawable icon = look.icon.getConstantState() == null ? look.icon
                : look.icon.getConstantState().newDrawable().mutate();
        icon.setBounds(0, 0, size, size);
        icon.draw(new Canvas(bitmap));
        String id = "kisayol_" + look.pkg;
        ShortcutInfo info = new ShortcutInfo.Builder(this, id)
                .setShortLabel(look.name)
                .setIcon(Icon.createWithBitmap(bitmap))
                .setIntent(new Intent(this, ShortcutActivity.class)
                        .setAction(Intent.ACTION_VIEW)
                        .putExtra(ShortcutActivity.EXTRA_TARGET, open.pkg))
                .build();
        try {
            for (ShortcutInfo old : manager.getPinnedShortcuts()) {
                if (old.getId().equals(id)) {
                    manager.updateShortcuts(Collections.singletonList(info));
                    showShortcutHelp("Kısayol güncellendi",
                            "Ana ekrandaki " + look.name + " kısayolu artık " + open.name + " uygulamasını açacak.");
                    return;
                }
            }
            if (!manager.requestPinShortcut(info, null)) {
                showError("Kısayol oluşturulamadı", "Ana ekran isteği kabul etmedi.");
                return;
            }
            showShortcutHelp("Kısayol isteği gönderildi",
                    "Onay penceresi çıkarsa onaylayın. Ana ekranda görünmüyorsa telefon izinlerinden "
                            + "\"Ana ekran kısayolları\" iznini açıp yeniden deneyin.");
        } catch (RuntimeException e) {
            showError("Kısayol oluşturulamadı", e.toString());
        }
    }

    private void showShortcutHelp(String title, String message) {
        new Sheet(this, title, message)
                .button("Tamam", true, null)
                .button("Telefon izinlerini aç", false, this::openPhonePermissions)
                .show(false);
    }

    private void showError(String title, String detail) {
        if (errorSheet != null && errorSheet.dialog.isShowing()) return;
        String report = title + "\n" + detail + "\n\n" + Diag.report(this);
        errorSheet = new Sheet(this, "⚠ " + title, detail)
                .button("Raporu kopyala", true, () -> {
                    getSystemService(ClipboardManager.class)
                            .setPrimaryClip(ClipData.newPlainText("Hata raporu", report));
                    toast("Rapor kopyalandı");
                })
                .button("Kapat", false, null)
                .show(false);
    }

    /** Bekleyen hata/çökme ya da duran kilit servisi varsa pencere gösterir. */
    private void showProblems() {
        if (Lock.gate(this) && !Lock.appAuthed) return;
        String[] error = Diag.takeError(this);
        if (error != null) {
            showError(error[0], error[1]);
        } else if (Lock.enabled(this) && Lock.serviceOn(this) && !RedirectService.connected()) {
            showError("Kilit servisi çalışmıyor",
                    "Erişilebilirlik ayarında hizmeti kapatıp yeniden açın. Xiaomi'de otomatik başlatmayı "
                            + "açın ve pil kısıtlamasını kaldırın.");
        }
        refreshHeader();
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

    private App find(String pkg) {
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
            icon.setImageTintList(null);
            icon.setImageDrawable(a.icon);
            name.setText(a.name);
        } else {
            icon.setImageResource(R.drawable.ic_plus);
            icon.setImageTintList(plus ? getColorStateList(R.color.accent) : null);
            name.setText(pkg == null ? "" : loading ? "…" : "Bulunamadı");
        }
    }

    private void renderLock() {
        View root = findViewById(R.id.root);
        bind(R.id.slotSourceIcon, R.id.slotSourceName, root, draftSource, true);
        bind(R.id.slotDecoyIcon, R.id.slotDecoyName, root, draftDecoy, true);
        findViewById(R.id.savePair).setAlpha(draftSource != null && draftDecoy != null ? 1f : 0.4f);
        bind(R.id.cutSourceIcon, R.id.cutSourceName, root, shortcutSource, true);
        bind(R.id.cutTargetIcon, R.id.cutTargetName, root, shortcutTarget, true);
        findViewById(R.id.makeShortcut).setAlpha(shortcutSource != null && shortcutTarget != null ? 1f : 0.4f);

        Map<String, String> locks = new TreeMap<>(Lock.all(this));
        ((TextView) findViewById(R.id.pairsTitle)).setText(locks.isEmpty()
                ? "Henüz eşleşme yok. + kutularına dokunun." : "Eşleşmeler (" + locks.size() + ")");
        LinearLayout box = findViewById(R.id.pairs);
        box.removeAllViews();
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
                    pickApp("Yerine ne açılsın?", decoyOptions(source), a -> {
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
        findViewById(R.id.root).removeCallbacks(healthCheck);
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

    private void refreshHeader() {
        if (lockTab) {
            boolean enabled = Lock.enabled(this), service = Lock.serviceOn(this);
            updating = true;
            master.setChecked(enabled);
            updating = false;
            boolean working = enabled && service && RedirectService.connected();
            status.setText(!enabled ? "Kilit kapalı" : !service ? "İzin gerekli"
                    : working ? "Kilit açık" : "Servis çalışmıyor");
            status.setTextColor(getColor(working ? R.color.accent : R.color.text));
            String info = enabled && !service ? "Kapatıp açarak erişilebilirlik iznini verin"
                    : enabled && !working ? "Erişilebilirlik hizmetini kapatıp yeniden açın"
                    : Lock.all(this).size() + (working ? " uygulama korunuyor" : " uygulama seçili");
            String event = Lock.lastEvent(this);
            summary.setText(info + "\nSon olay: " + (event == null ? "henüz algılanmadı" : event));
            return;
        }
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
