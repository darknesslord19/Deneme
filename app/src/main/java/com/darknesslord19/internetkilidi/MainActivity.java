package com.darknesslord19.internetkilidi;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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
import android.view.LayoutInflater;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQ_VPN = 10, REQ_GATE = 20, REQ_SETUP = 21;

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
    private RadioGroup tabs;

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
        tabs = findViewById(R.id.tabs);
        ListView list = findViewById(R.id.list);
        adapter = new Adapter();
        list.setEmptyView(empty);
        list.setAdapter(adapter);

        // Dokunma ve kaydırmayı yakalar; kodla yapılan güncellemeler "updating" ile atlanır
        master.setOnCheckedChangeListener((v, checked) -> {
            if (updating) return;
            if (lockMode()) toggleLock(checked);
            else if (checked) requestStart();
            else BlockerService.send(this, BlockerService.ACTION_STOP);
        });
        filters.setOnCheckedChangeListener((g, id) -> filter());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        tabs.setOnCheckedChangeListener((g, id) -> {
            boolean lock = lockMode();
            findViewById(R.id.lockActions).setVisibility(lock ? View.VISIBLE : View.GONE);
            ((TextView) findViewById(R.id.clear)).setText(lock ? "Tüm kilitleri kaldır" : "Tüm engelleri kaldır");
            ((TextView) findViewById(R.id.f_blocked)).setText(lock ? "Korunan" : "Engelli");
            filter();
        });
        findViewById(R.id.unlockNow).setOnClickListener(v -> {
            if (!Lock.hasPin(this)) {
                setupPin();
                return;
            }
            // Uygulamaya girerken PIN zaten doğrulandı
            Lock.unlockTemporarily();
            Toast.makeText(this, "Kilit 1 dakika açık", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.lockNow).setOnClickListener(v -> {
            RedirectService.lockNow();
            Toast.makeText(this, "Kilitlendi", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.changePin).setOnClickListener(v -> setupPin());
        findViewById(R.id.clear).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(lockMode() ? "Tüm uygulama kilitleri kaldırılsın mı?"
                        : "Tüm uygulamaların engeli kaldırılsın mı?")
                .setPositiveButton("Kaldır", (d, w) -> {
                    if (lockMode()) {
                        Lock.clear(this);
                    } else {
                        blocked.clear();
                        save();
                    }
                    filter();
                })
                .setNegativeButton("Vazgeç", null)
                .show());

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
        boolean locked = Lock.hasPin(this) && !Lock.appAuthed;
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

    private boolean lockMode() { return tabs.getCheckedRadioButtonId() == R.id.tab_lock; }

    private void setupPin() {
        startActivityForResult(new Intent(this, AuthActivity.class).setAction(AuthActivity.SETUP), REQ_SETUP);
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

    private void askService() {
        new AlertDialog.Builder(this)
                .setTitle("Erişilebilirlik izni gerekli")
                .setMessage("Korunan uygulamanın açıldığını anlamak için bu izin gerekir. Ekran içeriği okunmaz.\n\n"
                        + "1) Açılan listede \"İnternet Kilidi – Uygulama Kilidi\" hizmetini açın.\n\n"
                        + "2) \"Kısıtlanmış ayar\" uyarısı çıkarsa: Uygulama bilgisi > sağ üst menü > Kısıtlanmış ayarlara izin ver.\n\n"
                        + "3) Xiaomi telefonlarda uygulama izinlerinden \"Arka planda açılır pencere göster\" ve \"Otomatik başlatma\" izinlerini de açın; pil kısıtlamasını kaldırın.")
                .setPositiveButton("Ayarları aç", (d, w) ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNeutralButton("Uygulama bilgisi", (d, w) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null))))
                .setNegativeButton("Sonra", null)
                .show();
    }

    private App find(String pkg) {
        for (App a : all) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    /** Korunan uygulama yerine açılacak uygulamayı ikonlu listeden seçtirir. */
    private void pickDecoy(App target) {
        Map<String, String> locks = Lock.all(this);
        if (locks.containsValue(target.pkg)) {
            Toast.makeText(this, target.name + " başka bir kilitte açılan uygulama olarak seçili",
                    Toast.LENGTH_LONG).show();
            adapter.notifyDataSetChanged();
            return;
        }
        Locale tr = new Locale("tr", "TR");
        List<App> options = new ArrayList<>();
        for (App a : all) {
            if (a.launchable && !a.pkg.equals(target.pkg) && !locks.containsKey(a.pkg)) options.add(a);
        }
        List<App> visible = new ArrayList<>(options);
        BaseAdapter picks = new BaseAdapter() {
            @Override public int getCount() { return visible.size(); }
            @Override public Object getItem(int i) { return visible.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup parent) {
                if (v == null) v = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_pick, parent, false);
                ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(visible.get(i).icon);
                ((TextView) v.findViewById(R.id.name)).setText(visible.get(i).name);
                return v;
            }
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        EditText find = new EditText(this);
        find.setHint(R.string.search);
        find.setSingleLine(true);
        ListView list = new ListView(this);
        list.setAdapter(picks);
        box.addView(find);
        box.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(target.name + " yerine ne açılsın?")
                .setView(box)
                .setNegativeButton("Vazgeç", null)
                .create();
        find.addTextChangedListener(new TextWatcher() {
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
            Lock.put(this, target.pkg, visible.get(i).pkg);
            dialog.dismiss();
            // Seçim tek başına yetmez: kilidi aç, gerekiyorsa PIN ve izin iste
            if (!Lock.enabled(this) || !Lock.hasPin(this)) toggleLock(true);
            else if (!Lock.serviceOn(this)) askService();
        });
        // Vazgeçilirse switch eski durumuna döner
        dialog.setOnDismissListener(d -> filter());
        dialog.show();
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
                if (lockMode() && !Lock.enabled(this)) toggleLock(true);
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
        boolean lock = lockMode();
        Map<String, String> locks = Lock.all(this);
        for (App a : all) {
            if (lock ? !a.launchable : !a.internet) continue;
            if (mode == R.id.f_user && a.system) continue;
            if (mode == R.id.f_system && !a.system) continue;
            if (mode == R.id.f_blocked
                    && !(lock ? locks.containsKey(a.pkg) : blocked.contains(a.pkg))) continue;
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
        if (lockMode()) {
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
            boolean lock = lockMode();
            String decoyPkg = lock ? Lock.target(MainActivity.this, a.pkg) : null;
            View chip = v.findViewById(R.id.decoy);
            chip.setVisibility(decoyPkg != null ? View.VISIBLE : View.GONE);
            chip.setOnClickListener(x -> pickDecoy(a));
            if (decoyPkg != null) {
                App d = find(decoyPkg);
                ((ImageView) v.findViewById(R.id.decoyIcon)).setImageDrawable(d == null ? null : d.icon);
                ((TextView) v.findViewById(R.id.decoyName)).setText(
                        d == null ? "Bulunamadı · değiştir" : "Açılan: " + d.name);
            }
            s.setChecked(lock ? decoyPkg != null : blocked.contains(a.pkg));
            s.setContentDescription(a.name + (lock ? " uygulamasını koru" : " internetini kes"));
            s.setOnCheckedChangeListener((x, checked) -> {
                if (!lock) {
                    set(a, checked);
                } else if (checked) {
                    pickDecoy(a);
                } else {
                    Lock.remove(MainActivity.this, a.pkg);
                    findViewById(R.id.list).post(MainActivity.this::filter);
                }
            });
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
