package com.darkness.sahtekonum;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private WebView web;
    private TextView status;
    private Button startButton, routeButton, walkButton, pauseButton;
    private JoystickView joystick;
    private Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<double[]> route = new ArrayList<>();
    private double[] selected = {41.0082, 28.9784};
    private boolean mapReady, routeEditing, follow = true;
    private int loopMode = RouteWalker.ONCE;
    private LocationListener realListener;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            updateUi();
            handler.postDelayed(this, 500);
        }
    };

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);

        LinearLayout root = column();
        root.setBackgroundColor(0xFF12161C);
        root.setFitsSystemWindows(true);

        LinearLayout searchRow = row();
        EditText search = new EditText(this);
        search.setHint("Adres veya \"enlem, boylam\"");
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, id, e) -> { search(search.getText().toString()); return true; });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        Button go = button("ARA", v -> search(search.getText().toString()));
        searchRow.addView(go, new LinearLayout.LayoutParams(-2, -2));
        root.addView(searchRow);

        FrameLayout mapBox = new FrameLayout(this);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setUserAgentString(web.getSettings().getUserAgentString() + " SahteKonum/1.0");
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            // Harita disindaki baglantilar uygulama icinde acilmaz
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
        });
        web.loadDataWithBaseURL("https://sahtekonum.app/", asset("map.html"), "text/html", "utf-8", null);
        mapBox.addView(web, new FrameLayout.LayoutParams(-1, -1));

        joystick = new JoystickView(this);
        joystick.setListener((b, p) -> {
            if (MockService.instance != null) MockService.instance.setJoystick(b, p);
        });
        int js = dp(120);
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(js, js, Gravity.BOTTOM | Gravity.START);
        jp.setMargins(dp(12), 0, 0, dp(24));
        mapBox.addView(joystick, jp);
        root.addView(mapBox, new LinearLayout.LayoutParams(-1, 0, 1));

        status = new TextView(this);
        status.setTextColor(0xFFFFFFFF);
        status.setPadding(dp(12), dp(6), dp(12), dp(2));
        root.addView(status);

        TextView speedLabel = new TextView(this);
        speedLabel.setTextColor(0xFF00C896);
        speedLabel.setPadding(dp(12), 0, dp(12), 0);
        SeekBar speed = new SeekBar(this);
        speed.setMax(199);
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                MockService.speedKmh = p + 1;
                speedLabel.setText("Hız: " + (p + 1) + " km/s");
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        speed.setProgress((int) MockService.speedKmh - 1);
        speedLabel.setText("Hız: " + (int) MockService.speedKmh + " km/s");
        root.addView(speedLabel);
        root.addView(speed);

        LinearLayout presets = row();
        String[] names = {"Yürüme 5", "Koşu 10", "Bisiklet 18", "Araç 50"};
        int[] values = {5, 10, 18, 50};
        for (int i = 0; i < names.length; i++) {
            int v = values[i];
            addCell(presets, button(names[i], x -> speed.setProgress(v - 1)));
        }
        root.addView(presets);

        LinearLayout r1 = row();
        startButton = button("BAŞLAT", v -> toggleMock());
        addCell(r1, startButton);
        addCell(r1, button("BURAYA IŞINLAN", v -> teleport()));
        addCell(r1, button("KONUMUM", v -> showCurrent()));
        root.addView(r1);

        LinearLayout r2 = row();
        addCell(r2, button("KAYDET", v -> savePlace()));
        addCell(r2, button("KAYITLAR", v -> showSaved(Store.PLACES)));
        routeButton = button("ROTA ÇİZ", v -> toggleRouteEdit());
        addCell(r2, routeButton);
        root.addView(r2);

        LinearLayout r3 = row();
        walkButton = button("YÜRÜ", v -> startWalk());
        addCell(r3, walkButton);
        pauseButton = button("DURAKLAT", v -> {
            if (MockService.instance != null) MockService.instance.paused = !MockService.instance.paused;
        });
        addCell(r3, pauseButton);
        addCell(r3, button("ROTA MENÜ", v -> routeMenu()));
        addCell(r3, button("AYARLAR", v -> settingsMenu()));
        root.addView(r3);

        setContentView(root);
        requestPermissionsIfNeeded();
    }

    private class Bridge {
        @JavascriptInterface public void onMapReady() {
            runOnUiThread(() -> {
                // Betik calisirken cagrilir; fonksiyonlar hazir olduktan sonra ciz
                web.post(() -> {
                    mapReady = true;
                    select(selected[0], selected[1], true);
                    drawRoute();
                });
            });
        }

        @JavascriptInterface public void onMapClick(double lat, double lng) {
            runOnUiThread(() -> {
                if (routeEditing) {
                    route.add(new double[]{lat, lng});
                    drawRoute();
                } else {
                    select(lat, lng, false);
                }
            });
        }
    }

    // ---- Temel islemler ----

    private void select(double lat, double lng, boolean move) {
        selected = new double[]{lat, lng};
        js("setSelected(" + lat + "," + lng + "," + move + ")");
    }

    private void js(String code) {
        if (mapReady) web.evaluateJavascript(code, null);
    }

    private void drawRoute() { js("setRoute(" + Store.toJson(route) + ")"); }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermissionsIfNeeded() {
        List<String> need = new ArrayList<>();
        if (!hasLocationPermission()) {
            need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1);
    }

    private boolean startMock(double[] at) {
        if (!hasLocationPermission()) {
            requestPermissionsIfNeeded();
            toast("Önce konum izni verin");
            return false;
        }
        stopRealUpdates();
        Intent i = new Intent(this, MockService.class).putExtra("lat", at[0]).putExtra("lng", at[1]);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        follow = true;
        return true;
    }

    private void toggleMock() {
        if (MockService.instance != null) stopService(new Intent(this, MockService.class));
        else startMock(selected);
    }

    private void teleport() {
        MockService s = MockService.instance;
        if (s == null) { startMock(selected); return; }
        s.walker = null;
        s.pos = selected.clone();
        js("map.setView([" + selected[0] + "," + selected[1] + "])");
    }

    @SuppressLint("MissingPermission")
    private void showCurrent() {
        MockService s = MockService.instance;
        if (s != null && s.pos != null) {
            follow = true;
            select(s.pos[0], s.pos[1], true);
            toast("Sahte konum gösteriliyor. Gerçek konum için önce DURDUR.");
            return;
        }
        if (!hasLocationPermission()) { requestPermissionsIfNeeded(); return; }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        stopRealUpdates();
        realListener = new LocationListener() {
            @Override public void onLocationChanged(Location l) {
                select(l.getLatitude(), l.getLongitude(), true);
                js("setLive(" + l.getLatitude() + "," + l.getLongitude() + ",false)");
                toast(String.format(Locale.US, "Konum bulundu (±%.0f m)", l.getAccuracy()));
                stopRealUpdates();
            }
            @Override public void onStatusChanged(String p, int status, Bundle b) { }
            @Override public void onProviderEnabled(String p) { }
            @Override public void onProviderDisabled(String p) { }
        };
        boolean any = false;
        for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            if (lm.getAllProviders().contains(p) && lm.isProviderEnabled(p)) {
                lm.requestLocationUpdates(p, 0, 0, realListener, Looper.getMainLooper());
                any = true;
            }
        }
        toast(any ? "Konum aranıyor..." : "Telefonda konum hizmetini açın");
        LocationListener mine = realListener;
        handler.postDelayed(() -> {
            if (realListener == mine) { stopRealUpdates(); toast("Konum alınamadı"); }
        }, 30000);
    }

    private void stopRealUpdates() {
        if (realListener == null) return;
        ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(realListener);
        realListener = null;
    }

    @SuppressWarnings("deprecation")
    private void search(String q) {
        q = q.trim();
        if (q.isEmpty()) return;
        double[] c = parseCoords(q);
        if (c != null) { follow = false; select(c[0], c[1], true); return; }
        final String query = q;
        new Thread(() -> {
            List<Address> found = null;
            try {
                found = new Geocoder(this, new Locale("tr", "TR")).getFromLocationName(query, 5);
            } catch (IOException | IllegalArgumentException ignored) { }
            final List<Address> result = found;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (result == null || result.isEmpty()) { toast("Sonuç bulunamadı"); return; }
                String[] labels = new String[result.size()];
                for (int i = 0; i < labels.length; i++) labels[i] = String.valueOf(result.get(i).getAddressLine(0));
                new AlertDialog.Builder(this).setTitle("Sonuçlar").setItems(labels, (d, i) -> {
                    follow = false;
                    select(result.get(i).getLatitude(), result.get(i).getLongitude(), true);
                }).show();
            });
        }).start();
    }

    private static double[] parseCoords(String s) {
        String[] p = s.split("\\s*[,;]\\s*|\\s+");
        if (p.length != 2) return null;
        try {
            double a = Double.parseDouble(p[0]), b = Double.parseDouble(p[1]);
            return Geo.valid(a, b) ? new double[]{a, b} : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- Kayitlar ----

    private void savePlace() {
        double[] p = selected.clone();
        ask("Konumu kaydet", "Konum " + (store.list(Store.PLACES).size() + 1), name -> {
            store.add(Store.PLACES, Store.place(name, p[0], p[1]));
            toast("Kaydedildi");
        });
    }

    private void showSaved(String key) {
        List<JSONObject> items = store.list(key);
        if (items.isEmpty()) { toast("Henüz kayıt yok"); return; }
        boolean places = key.equals(Store.PLACES);
        String[] labels = new String[items.size()];
        for (int i = 0; i < labels.length; i++) {
            JSONObject o = items.get(i);
            labels[i] = o.optString("name") + "\n" + (places
                    ? String.format(Locale.US, "%.5f, %.5f", o.optDouble("lat"), o.optDouble("lng"))
                    : Store.fromJson(o.optJSONArray("pts")).size() + " nokta");
        }
        new AlertDialog.Builder(this)
                .setTitle(places ? "Kayıtlı konumlar" : "Kayıtlı rotalar")
                .setItems(labels, (d, i) -> itemMenu(key, i))
                .setNegativeButton("Kapat", null)
                .show();
    }

    private void itemMenu(String key, int index) {
        List<JSONObject> items = store.list(key);
        JSONObject o = items.get(index);
        boolean places = key.equals(Store.PLACES);
        String[] actions = places
                ? new String[]{"Haritada göster", "Buraya ışınlan", "Rotaya ekle", "Koordinatı kopyala", "Yeniden adlandır", "Sil"}
                : new String[]{"Rotayı yükle", "Yeniden adlandır", "Sil"};
        new AlertDialog.Builder(this).setTitle(o.optString("name")).setItems(actions, (d, i) -> {
            String a = actions[i];
            double lat = o.optDouble("lat"), lng = o.optDouble("lng");
            if (a.equals("Haritada göster")) {
                follow = false;
                select(lat, lng, true);
            } else if (a.equals("Buraya ışınlan")) {
                select(lat, lng, true);
                teleport();
            } else if (a.equals("Rotaya ekle")) {
                route.add(new double[]{lat, lng});
                drawRoute();
            } else if (a.equals("Koordinatı kopyala")) {
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                        .setPrimaryClip(ClipData.newPlainText("konum", lat + ", " + lng));
                toast("Kopyalandı");
            } else if (a.equals("Rotayı yükle")) {
                route.clear();
                route.addAll(Store.fromJson(o.optJSONArray("pts")));
                drawRoute();
                if (!route.isEmpty()) {
                    follow = false;
                    select(route.get(0)[0], route.get(0)[1], true);
                }
            } else if (a.equals("Yeniden adlandır")) {
                ask("Yeni ad", o.optString("name"), name -> {
                    try { o.put("name", name); } catch (org.json.JSONException ignored) { }
                    store.save(key, items);
                });
            } else {
                new AlertDialog.Builder(this).setMessage("\"" + o.optString("name") + "\" silinsin mi?")
                        .setPositiveButton("Sil", (x, y) -> { items.remove(index); store.save(key, items); })
                        .setNegativeButton("Vazgeç", null).show();
            }
        }).show();
    }

    // ---- Rota ve yuruyus ----

    private void toggleRouteEdit() {
        routeEditing = !routeEditing;
        routeButton.setText(routeEditing ? "ROTA BİTTİ" : "ROTA ÇİZ");
        if (routeEditing) toast("Haritaya dokunarak noktaları sırayla ekleyin");
    }

    private void startWalk() {
        if (route.size() < 2) { toast("En az 2 noktalı bir rota çizin"); return; }
        if (routeEditing) toggleRouteEdit();
        if (MockService.instance == null && !startMock(route.get(0))) return;
        attachWalker(new RouteWalker(route, loopMode), 20);
    }

    // Servis asenkron basladigi icin hazir olana kadar bekle
    private void attachWalker(RouteWalker w, int tries) {
        MockService s = MockService.instance;
        if (s != null) {
            s.pos = w.pos.clone();
            s.walker = w;
            s.paused = false;
            follow = true;
        } else if (tries > 0) {
            handler.postDelayed(() -> attachWalker(w, tries - 1), 200);
        }
    }

    private void routeMenu() {
        String[] modes = {"Tek sefer", "Döngü", "Git-gel"};
        String[] items = {"Yürüyüş modu: " + modes[loopMode], "Son noktayı sil", "Rotayı temizle",
                "Rotayı kaydet", "Kayıtlı rotalar", "Rota uzunluğu"};
        new AlertDialog.Builder(this).setTitle("Rota").setItems(items, (d, i) -> {
            if (i == 0) {
                new AlertDialog.Builder(this).setTitle("Mod (YÜRÜ ile uygulanır)")
                        .setSingleChoiceItems(modes, loopMode, (x, m) -> { loopMode = m; x.dismiss(); }).show();
            } else if (i == 1) {
                if (!route.isEmpty()) route.remove(route.size() - 1);
                drawRoute();
            } else if (i == 2) {
                route.clear();
                if (MockService.instance != null) MockService.instance.walker = null;
                drawRoute();
            } else if (i == 3) {
                if (route.size() < 2) { toast("Rota çok kısa"); return; }
                List<double[]> copy = new ArrayList<>(route);
                ask("Rotayı kaydet", "Rota " + (store.list(Store.ROUTES).size() + 1),
                        name -> store.add(Store.ROUTES, Store.route(name, copy)));
            } else if (i == 4) {
                showSaved(Store.ROUTES);
            } else {
                double m = 0;
                for (int k = 1; k < route.size(); k++) m += Geo.distance(route.get(k - 1), route.get(k));
                toast(String.format(Locale.US, "%.2f km, yaklaşık %.0f dk", m / 1000,
                        m / (MockService.speedKmh / 3.6) / 60));
            }
        }).show();
    }

    private void settingsMenu() {
        String[] items = {
                "Doğal hareket (titreme): " + (MockService.jitter ? "Açık" : "Kapalı"),
                "Yüzen joystick aç/kapat",
                "Haritada takip: " + (follow ? "Açık" : "Kapalı"),
                "Geliştirici seçeneklerini aç",
                "Kurulum yardımı"};
        new AlertDialog.Builder(this).setTitle("Ayarlar").setItems(items, (d, i) -> {
            if (i == 0) MockService.jitter = !MockService.jitter;
            else if (i == 1) toggleOverlay();
            else if (i == 2) follow = !follow;
            else if (i == 3) open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            else new AlertDialog.Builder(this).setTitle("Kurulum")
                    .setMessage("1) Ayarlar > Telefon hakkında > Yapım numarasına 7 kez dokunun.\n\n"
                            + "2) Geliştirici seçenekleri > Sahte konum uygulaması seç > Sahte Konum.\n\n"
                            + "3) Konum iznini verin, haritadan nokta seçip BAŞLAT'a basın.")
                    .setPositiveButton("Tamam", null).show();
        }).show();
    }

    private void toggleOverlay() {
        MockService s = MockService.instance;
        if (s == null) { toast("Önce BAŞLAT'a basın"); return; }
        if (!s.overlayShown() && !Settings.canDrawOverlays(this)) {
            toast("\"Diğer uygulamaların üzerinde göster\" iznini verip tekrar deneyin");
            open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        s.toggleOverlay();
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (android.content.ActivityNotFoundException e) { toast("Ayar ekranı açılamadı"); }
    }

    private void updateUi() {
        MockService s = MockService.instance;
        boolean on = s != null && s.pos != null;
        startButton.setText(on ? "DURDUR" : "BAŞLAT");
        joystick.setVisibility(on ? View.VISIBLE : View.GONE);
        boolean walking = on && s.walker != null && !s.walker.finished;
        pauseButton.setEnabled(walking);
        pauseButton.setText(walking && s.paused ? "DEVAM" : "DURAKLAT");
        if (on) {
            String extra = s.walker == null ? "" : s.walker.finished ? " • rota tamamlandı"
                    : " • " + s.walker.progress();
            status.setText(String.format(Locale.US, "● SAHTE KONUM AKTİF  %.6f, %.6f%s", s.pos[0], s.pos[1], extra));
            js("setLive(" + s.pos[0] + "," + s.pos[1] + "," + (follow && !routeEditing) + ")");
        } else {
            status.setText(String.format(Locale.US, "○ Kapalı • Seçili: %.6f, %.6f", selected[0], selected[1]));
        }
    }

    // ---- Yardimcilar ----

    private void ask(String title, String initial, Consumer<String> done) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(initial);
        input.selectAll();
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("Tamam", (d, w) -> {
                    String t = input.getText().toString().trim();
                    done.accept(t.isEmpty() ? initial : t);
                })
                .setNegativeButton("Vazgeç", null).show();
    }

    private String asset(String name) {
        try (InputStream in = getAssets().open(name);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() { return new LinearLayout(this); }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11);
        b.setOnClickListener(l);
        return b;
    }

    private void addCell(LinearLayout row, View v) {
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onResume() {
        super.onResume();
        handler.post(refresh);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(refresh);
        if (MockService.instance != null && !MockService.instance.overlayShown()) {
            MockService.instance.setJoystick(0, 0);
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopRealUpdates();
        handler.removeCallbacksAndMessages(null);
        web.destroy();
        super.onDestroy();
    }
}
