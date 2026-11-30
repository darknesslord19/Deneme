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
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQ_VPN = 10;

    private static final class App {
        String name, pkg;
        Drawable icon;
        boolean system;
    }

    private final List<App> all = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private Set<String> blocked;
    private Switch master;
    private TextView status, summary, empty;
    private EditText search;
    private RadioGroup filters;
    private Adapter adapter;
    private boolean loading, updating;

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
            if (checked) requestStart();
            else BlockerService.send(this, BlockerService.ACTION_STOP);
        });
        filters.setOnCheckedChangeListener((g, id) -> filter());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        findViewById(R.id.clear).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Tüm uygulamaların engeli kaldırılsın mı?")
                .setPositiveButton("Kaldır", (d, w) -> {
                    blocked.clear();
                    save();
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
                if (!usesInternet(p.requestedPermissions)) continue;
                App a = new App();
                a.pkg = p.packageName;
                a.name = p.applicationInfo.loadLabel(pm).toString();
                a.icon = p.applicationInfo.loadIcon(pm);
                a.system = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                        && pm.getLaunchIntentForPackage(p.packageName) == null;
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
        for (App a : all) {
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
