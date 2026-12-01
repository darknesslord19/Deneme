package com.darkness.sahtekonum;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.inputmethod.InputMethodManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private WebView web;
    private TextView statusTitle, statusInfo, speedLabel, primaryLabel, appTitle, routeInfo;
    private LinearLayout primary, normalPanel, routePanel;
    private ImageView primaryIcon, followButton, pauseButton;
    private SeekBar speed;
    private final Ui.Tile[] presets = new Ui.Tile[4];
    private static final int[] PRESET_SPEEDS = {5, 10, 18, 50};
    private static final String[] LAYER_KEYS = {"street", "satellite", "hybrid", "terrain", "dark"};
    private static final String[] TYPES = {"fav", "home", "work", "school", "road"};
    private static final String[] TYPE_NAMES = {"Favori", "Ev", "İş", "Okul", "Yol"};
    private static final int[] TYPE_ICONS = {R.drawable.ic_star, R.drawable.ic_home, R.drawable.ic_work,
            R.drawable.ic_school, R.drawable.ic_route};
    private JoystickView joystick;
    private EditText searchField;
    private LinearLayout suggestionList;
    private ScrollView suggestionScroll;
    private Runnable pendingSuggest;
    private int searchSequence;
    private boolean settingText, resumed, routing;
    private List<double[]> navPoints;
    private Router.Result navPreview;
    private LinearLayout navPanel;
    private TextView navInfo;
    private int navSequence;
    private List<Places.Place> pois = new ArrayList<>();
    private int exploreSequence, addressSequence;
    /** Renk degisince ekran yeniden kurulurken harita durumu korunur. */
    private static Object[] carry;
    private Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<double[]> route = new ArrayList<>();
    private double[] selected = {41.0082, 28.9784};
    private boolean mapReady, routeEditing, follow = true;
    private int loopMode = RouteWalker.ONCE;
    private static final int REQUEST_LOCATE = 2;
    private RealLocation realSearch;
    private RoadLayer roads;
    private Consumer<Location> pendingLocation;
    private ImageView locateButton;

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
        roads = new RoadLayer(this::js, this::toast);
        Ui.loadColor(this);
        restoreCarry();

        LinearLayout root = column();
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        root.addView(buildMapArea(), new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(buildPanel(), new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        updateUi();
        if (routeEditing) drawRoute();
        showNavigationInfo();
        requestPermissionsIfNeeded();
    }

    // ---- Arayuz ----

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private View buildMapArea() {
        FrameLayout box = new FrameLayout(this);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setUserAgentString(web.getSettings().getUserAgentString() + " SahteKonum/2.2");
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            // Harita disindaki baglantilar uygulama icinde acilmaz
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
        });
        web.loadDataWithBaseURL("https://sahtekonum.app/", asset("map.html"), "text/html", "utf-8", null);
        box.addView(web, new FrameLayout.LayoutParams(-1, -1));

        // Ust kart: uygulama adi ve arama
        LinearLayout top = column();
        top.setBackground(Ui.shape(this, Ui.SURFACE, 22));
        top.setElevation(dp(8));
        top.setPadding(dp(16), dp(10), dp(8), dp(4));
        appTitle = Ui.text(this, AppName.current(this), 13, Ui.ACCENT, true);
        top.addView(appTitle);
        LinearLayout searchRow = row();
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText search = new EditText(this);
        searchField = search;
        search.setHint("Şehir, ilçe, mahalle, yer ara");
        search.setTextSize(15);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setBackground(null);
        search.setPadding(0, dp(8), 0, dp(10));
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, id, e) -> { search(search.getText().toString()); return true; });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView go = Ui.fab(this, R.drawable.ic_search, "Ara", v -> search(search.getText().toString()));
        go.setElevation(0);
        searchRow.addView(go, new LinearLayout.LayoutParams(dp(44), dp(44)));
        top.addView(searchRow);
        suggestionList = column();
        suggestionScroll = new ScrollView(this);
        suggestionScroll.addView(suggestionList);
        suggestionScroll.setVisibility(View.GONE);
        top.addView(suggestionScroll, new LinearLayout.LayoutParams(-1, -2));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence t, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable e) {
                if (!settingText) scheduleSuggest(e.toString().trim());
            }
        });
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tp.setMargins(dp(12), dp(10), dp(12), 0);
        box.addView(top, tp);

        // Sag taraftaki yuvarlak butonlar
        LinearLayout side = column();
        ImageView discover = Ui.fab(this, R.drawable.ic_explore, "Keşfet", v -> discover());
        discover.setImageTintList(ColorStateList.valueOf(Ui.ON_ACCENT));
        discover.setBackground(Ui.ripple(this, Ui.ACCENT, 24));
        addFab(side, discover);
        addFab(side, Ui.fab(this, R.drawable.ic_layers, "Harita türü", v -> layerMenu()));
        locateButton = Ui.fab(this, R.drawable.ic_gps, "Konumum", v -> showCurrent());
        addFab(side, locateButton);
        addFab(side, Ui.fab(this, R.drawable.ic_address, "Adres", v -> showAddress()));
        followButton = Ui.fab(this, R.drawable.ic_follow, "Takip", v -> {
            follow = !follow;
            toast(follow ? "Harita konumu takip ediyor" : "Takip kapalı");
            updateUi();
        });
        addFab(side, followButton);
        addFab(side, Ui.fab(this, R.drawable.ic_settings, "Ayarlar", v -> settingsMenu()));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL);
        sp.setMargins(0, dp(40), dp(12), 0);
        box.addView(side, sp);

        joystick = new JoystickView(this);
        joystick.setListener((b, p) -> {
            if (MockService.instance != null) MockService.instance.setJoystick(b, p);
        });
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(dp(120), dp(120), Gravity.BOTTOM | Gravity.START);
        jp.setMargins(dp(14), 0, 0, dp(22));
        box.addView(joystick, jp);
        return box;
    }

    private View buildPanel() {
        LinearLayout panel = column();
        panel.setBackgroundColor(Ui.SURFACE);
        panel.setPadding(dp(14), dp(10), dp(14), dp(12));

        // Durum ve kaydet
        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = column();
        statusTitle = Ui.text(this, "", 15, Ui.TEXT, true);
        statusInfo = Ui.text(this, "", 12, Ui.MUTED, false);
        texts.addView(statusTitle);
        texts.addView(statusInfo);
        texts.setOnClickListener(v -> {
            double[] p = activePosition();
            copy(p[0] + ", " + p[1]);
        });
        head.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView save = Ui.fab(this, R.drawable.ic_star, "Konumu kaydet", v -> savePlace());
        save.setBackground(Ui.ripple(this, Ui.CARD, 22));
        save.setElevation(0);
        head.addView(save, new LinearLayout.LayoutParams(dp(44), dp(44)));
        panel.addView(head);

        // Hiz secimi
        speedLabel = Ui.text(this, "", 12, Ui.ACCENT, true);
        speedLabel.setPadding(0, dp(6), 0, dp(4));
        panel.addView(speedLabel);
        LinearLayout presetRow = row();
        int[] icons = {R.drawable.ic_walk, R.drawable.ic_run, R.drawable.ic_bike, R.drawable.ic_car};
        String[] names = {"Yürüme", "Koşu", "Bisiklet", "Araç"};
        for (int i = 0; i < names.length; i++) {
            int value = PRESET_SPEEDS[i];
            presets[i] = new Ui.Tile(this, icons[i], names[i], v -> speed.setProgress(value - 1));
            addCell(presetRow, presets[i]);
        }
        panel.addView(presetRow);
        speed = new SeekBar(this);
        speed.setMax(199);
        speed.setPadding(dp(12), dp(10), dp(12), dp(10));
        speed.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        speed.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                MockService.speedKmh = p + 1;
                showSpeed();
                if (routeEditing) drawRoute();
                if (navInfo != null) showNavigationInfo();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        speed.setProgress((int) MockService.speedKmh - 1);
        showSpeed();
        panel.addView(speed);

        // Normal islemler
        normalPanel = row();
        addCell(normalPanel, new Ui.Tile(this, R.drawable.ic_bolt, "Işınlan", v -> teleport()));
        addCell(normalPanel, new Ui.Tile(this, R.drawable.ic_list, "Kayıtlar", v -> showSaved(Store.PLACES)));
        addCell(normalPanel, new Ui.Tile(this, R.drawable.ic_route, "Rota oluştur", v -> setRouteEditing(true)));
        addCell(normalPanel, new Ui.Tile(this, R.drawable.ic_map, "Rotalarım", v -> showSaved(Store.ROUTES)));
        addCell(normalPanel, new Ui.Tile(this, R.drawable.ic_directions, "Yol tarifi",
                v -> directionsTo(selected.clone(), "Seçili nokta")));
        panel.addView(normalPanel);

        // Yol tarifi onizlemesi
        navPanel = row();
        navPanel.setGravity(Gravity.CENTER_VERTICAL);
        navInfo = Ui.text(this, "", 13, Ui.TEXT, true);
        navPanel.addView(navInfo, new LinearLayout.LayoutParams(0, -2, 1));
        Ui.Tile cancel = new Ui.Tile(this, R.drawable.ic_close, "Vazgeç", v -> clearNavigation());
        navPanel.addView(cancel, new LinearLayout.LayoutParams(dp(76), -2));
        panel.addView(navPanel);

        // Rota duzenleme
        routePanel = column();
        routeInfo = Ui.text(this, "", 12, Ui.TEXT, false);
        routeInfo.setPadding(0, 0, 0, dp(6));
        routePanel.addView(routeInfo);
        LinearLayout tools = row();
        addCell(tools, new Ui.Tile(this, R.drawable.ic_undo, "Geri al", v -> {
            if (!route.isEmpty()) route.remove(route.size() - 1);
            drawRoute();
        }));
        addCell(tools, new Ui.Tile(this, R.drawable.ic_delete, "Temizle", v -> {
            route.clear();
            if (MockService.instance != null) MockService.instance.walker = null;
            drawRoute();
        }));
        addCell(tools, new Ui.Tile(this, R.drawable.ic_repeat, "Mod", v -> modeMenu()));
        addCell(tools, new Ui.Tile(this, R.drawable.ic_save, "Kaydet", v -> saveRoute()));
        addCell(tools, new Ui.Tile(this, R.drawable.ic_close, "Kapat", v -> setRouteEditing(false)));
        routePanel.addView(tools);
        panel.addView(routePanel);

        // Ana buton ve duraklat
        LinearLayout bottom = row();
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(0, dp(10), 0, 0);
        primary = row();
        primary.setGravity(Gravity.CENTER);
        primaryIcon = Ui.icon(this, R.drawable.ic_play, Ui.ON_ACCENT);
        primary.addView(primaryIcon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        primaryLabel = Ui.text(this, "", 15, Ui.ON_ACCENT, true);
        primaryLabel.setPadding(dp(8), 0, 0, 0);
        primary.addView(primaryLabel);
        primary.setOnClickListener(v -> {
            if (routeEditing) startWalk();
            else if (navPreview != null) startNavigation();
            else toggleMock();
        });
        bottom.addView(primary, new LinearLayout.LayoutParams(0, dp(52), 1));
        pauseButton = Ui.fab(this, R.drawable.ic_pause, "Duraklat", v -> {
            if (MockService.instance != null) MockService.instance.paused = !MockService.instance.paused;
            updateUi();
        });
        pauseButton.setBackground(Ui.ripple(this, Ui.CARD, 18));
        pauseButton.setElevation(0);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(52), dp(52));
        pp.leftMargin = dp(8);
        bottom.addView(pauseButton, pp);
        panel.addView(bottom);
        return panel;
    }

    private void addFab(LinearLayout column, View fab) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));
        lp.bottomMargin = dp(8);
        column.addView(fab, lp);
    }

    private void showSpeed() {
        int v = (int) MockService.speedKmh;
        speedLabel.setText("HIZ  " + v + " km/s");
        for (int i = 0; i < presets.length; i++) presets[i].setActive(v == PRESET_SPEEDS[i]);
    }

    private double[] activePosition() {
        MockService s = MockService.instance;
        return s != null && s.pos != null ? s.pos : selected;
    }

    private boolean roadOn(String key) {
        return getSharedPreferences("ui", MODE_PRIVATE).getBoolean(key, false);
    }

    private void toggleRoad(String key) {
        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean(key, !roadOn(key)).apply();
        roads.setEnabled(roadOn("lights"), roadOn("cameras"), true);
    }

    private String layer() { return getSharedPreferences("ui", MODE_PRIVATE).getString("layer", "street"); }

    private void layerMenu() {
        String[] names = {"Sokak", "Uydu", "Hibrit", "Arazi", "Gece"};
        String[] about = {"Yollar, sokak adları ve binalar", "Gerçek görüntü: evler, ağaçlar",
                "Uydu görüntüsü + yol ve yer adları", "Dağlar ve yükseklik", "Koyu renkli harita"};
        int[] icons = {R.drawable.ic_map, R.drawable.ic_satellite, R.drawable.ic_layers,
                R.drawable.ic_terrain, R.drawable.ic_moon};
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < names.length; i++) {
            String key = LAYER_KEYS[i];
            list.add(new Ui.Item(icons[i], names[i], about[i], key.equals(layer()), () -> {
                getSharedPreferences("ui", MODE_PRIVATE).edit().putString("layer", key).apply();
                js("setLayer('" + key + "')");
            }));
        }
        list.add(new Ui.Item(R.drawable.ic_traffic, "Trafik lambaları",
                roadOn("lights") ? "Açık • yakınlaştırınca görünür" : "Kapalı", roadOn("lights"),
                () -> toggleRoad("lights")));
        list.add(new Ui.Item(R.drawable.ic_camera, "Hız kameraları",
                roadOn("cameras") ? "Açık • yalnızca haritaya kayıtlı sabit kameralar" : "Kapalı", roadOn("cameras"),
                () -> toggleRoad("cameras")));
        Ui.sheet(this, "Harita görünümü", list);
    }

    private class Bridge {
        @JavascriptInterface public void onMapReady() {
            runOnUiThread(() -> {
                // Betik calisirken cagrilir; fonksiyonlar hazir olduktan sonra ciz
                web.post(() -> {
                    mapReady = true;
                    js("setAccent('" + String.format(Locale.US, "#%06x", Ui.ACCENT & 0xFFFFFF) + "')");
                    js("setLayer('" + layer() + "')");
                    select(selected[0], selected[1], true);
                    drawRoute();
                    drawNavigation(false);
                    drawPois(false);
                    roads.setEnabled(roadOn("lights"), roadOn("cameras"), false);
                    js("reportView()");
                });
            });
        }

        @JavascriptInterface public void onViewChanged(double s, double w, double n, double e, int zoom) {
            runOnUiThread(() -> {
                if (!isDestroyed()) roads.onView(s, w, n, e, zoom);
            });
        }

        @JavascriptInterface public void onPoiClick(int index) {
            runOnUiThread(() -> {
                if (index < 0 || index >= pois.size()) return;
                closeSuggestions();
                Places.Place p = pois.get(index);
                select(p.lat, p.lng, false);
                updateUi();
                placeMenu(p);
            });
        }

        @JavascriptInterface public void onMapClick(double lat, double lng) {
            runOnUiThread(() -> {
                closeSuggestions();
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

    private void drawRoute() {
        js("setRoute(" + Store.toJson(route) + ")");
        double meters = routeLength();
        routeInfo.setText(route.size() < 2
                ? "Haritaya dokunarak en az 2 nokta ekleyin (" + route.size() + ")"
                : String.format(Locale.US, "%d nokta • %.2f km • yaklaşık %.0f dk • %s", route.size(),
                        meters / 1000, meters / (MockService.speedKmh / 3.6) / 60, MODE_NAMES[loopMode]));
    }

    private static final String[] MODE_NAMES = {"Tek sefer", "Döngü", "Git-gel"};

    private double routeLength() {
        double m = 0;
        for (int k = 1; k < route.size(); k++) m += Geo.distance(route.get(k - 1), route.get(k));
        return m;
    }

    private void setRouteEditing(boolean on) {
        if (on) clearNavigation();
        routeEditing = on;
        drawRoute();
        updateUi();
    }

    private void copy(String text) { copy(text, "Koordinat kopyalandı"); }

    private void copy(String text, String message) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText("konum", text));
        toast(message);
    }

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
        if (MockService.instance != null) {
            clearNavigation();
            stopService(new Intent(this, MockService.class));
        } else startMock(selected);
    }

    private void teleport() {
        clearNavigation();
        MockService s = MockService.instance;
        if (s == null) { startMock(selected); return; }
        s.walker = null;
        s.pos = selected.clone();
        js("map.setView([" + selected[0] + "," + selected[1] + "])");
    }

    private void showCurrent() {
        closeSuggestions();
        hideKeyboard();
        if (MockService.instance != null && MockService.instance.pos != null) {
            List<Ui.Item> list = Ui.items();
            list.add(new Ui.Item(R.drawable.ic_follow, "Sahte konumu göster", "Yayın devam eder", false, () -> {
                MockService active = MockService.instance;
                if (active == null || active.pos == null) return;
                follow = true;
                select(active.pos[0], active.pos[1], true);
                updateUi();
            }));
            list.add(new Ui.Item(R.drawable.ic_gps, "Durdur ve gerçek konumumu bul",
                    "Diğer uygulamalar da gerçek konumunuza döner", false, () -> {
                clearNavigation();
                stopService(new Intent(this, MockService.class));
                // Servisin saglayicilari birakmasi icin kisa bekleme
                handler.postDelayed(this::findAndShow, 1200);
            }));
            Ui.sheet(this, "Sahte konum açık", list);
            return;
        }
        findAndShow();
    }

    private void findAndShow() {
        requestRealLocation(l -> {
            follow = false;
            select(l.getLatitude(), l.getLongitude(), true);
            js("setLive(" + l.getLatitude() + "," + l.getLongitude() + ",false)");
            updateUi();
        });
    }

    /** Sahte yayin kapaliyken telefonun gercek konumunu bir kez okur. */
    private void requestRealLocation(Consumer<Location> found) {
        boolean fine = hasLocationPermission();
        boolean coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) {
            pendingLocation = found;
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATE);
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        boolean enabled = Build.VERSION.SDK_INT >= 28 ? lm.isLocationEnabled()
                : lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        if (!enabled) {
            toast("Telefonun konum hizmeti kapalı. Açıp tekrar deneyin.");
            open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        stopRealUpdates();
        if (MockService.instance == null) RealLocation.clearLeftovers(this);
        setLocating(true);
        toast("Konum aranıyor...");
        realSearch = RealLocation.find(this, fine, (l, stale) -> {
            realSearch = null;
            setLocating(false);
            if (isDestroyed()) return;
            if (l == null) {
                toast("Konum alınamadı. Pencere kenarında veya açık havada tekrar deneyin.");
                return;
            }
            if (stale) {
                long minutes = Math.max(1,
                        (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 60000000000L);
                toast("Güncel konum alınamadı. " + minutes + " dk önceki son konum gösteriliyor.");
                // Eski konum yalnizca haritada gosterilir; yol tarifi gibi islemler baslatilmaz
                follow = false;
                select(l.getLatitude(), l.getLongitude(), true);
                updateUi();
                return;
            }
            toast(String.format(Locale.US, "Konum bulundu (±%.0f m)%s", l.getAccuracy(),
                    fine ? "" : ". Daha hassas sonuç için kesin konum izni verin."));
            found.accept(l);
        });
    }

    private void setLocating(boolean on) {
        locateButton.setImageTintList(ColorStateList.valueOf(on ? Ui.ACCENT : Ui.TEXT));
        locateButton.animate().cancel();
        locateButton.setAlpha(1f);
        if (on) pulse(true);
    }

    /** Arama surerken buton yanip soner. */
    private void pulse(boolean dim) {
        locateButton.animate().alpha(dim ? 0.4f : 1f).setDuration(500)
                .withEndAction(() -> { if (realSearch != null) pulse(!dim); else locateButton.setAlpha(1f); }).start();
    }

    private void stopRealUpdates() {
        if (realSearch == null) return;
        realSearch.stop();
        realSearch = null;
        setLocating(false);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != REQUEST_LOCATE) return;
        Consumer<Location> found = pendingLocation;
        pendingLocation = null;
        boolean granted = false;
        for (int r : results) granted |= r == PackageManager.PERMISSION_GRANTED;
        if (granted && found != null) {
            requestRealLocation(found);
        } else if (!granted && results.length > 0) {
            toast("Konum izni gerekli. İzinler > Konum bölümünden açın.");
            open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    // ---- Arama ve bolge kesfi ----

    /** Yazma durduktan kisa sure sonra oneri ister; her tusta istek gonderilmez. */
    private void scheduleSuggest(String q) {
        closeSuggestions();
        if (q.length() < 3 || parseCoords(q) != null) return;
        pendingSuggest = () -> fetchSuggestions(q, false);
        handler.postDelayed(pendingSuggest, 600);
    }

    private void closeSuggestions() {
        searchSequence++; // yoldaki eski yanitlar yok sayilir
        if (pendingSuggest != null) handler.removeCallbacks(pendingSuggest);
        pendingSuggest = null;
        suggestionList.removeAllViews();
        suggestionScroll.setVisibility(View.GONE);
    }

    private void search(String q) {
        q = q.trim();
        if (q.isEmpty()) return;
        closeSuggestions();
        double[] c = parseCoords(q);
        if (c != null) {
            hideKeyboard();
            follow = false;
            select(c[0], c[1], true);
            return;
        }
        fetchSuggestions(q, true);
    }

    private void fetchSuggestions(String q, boolean reportEmpty) {
        int sequence = ++searchSequence;
        double lat = selected[0], lng = selected[1];
        showSuggestionMessage("Aranıyor...");
        new Thread(() -> {
            List<Places.Place> found = null;
            try {
                found = Places.suggest(q, lat, lng);
            } catch (IOException | JSONException ignored) { }
            List<Places.Place> result = found;
            handler.post(() -> {
                if (sequence != searchSequence || isDestroyed()) return;
                if (result == null) showSuggestionMessage("Arama yapılamadı. İnternetinizi kontrol edin.");
                else if (result.isEmpty()) showSuggestionMessage("Sonuç bulunamadı");
                else showSuggestions(result);
                if (reportEmpty) hideKeyboard();
            });
        }).start();
    }

    private void showSuggestionMessage(String text) {
        suggestionList.removeAllViews();
        TextView t = Ui.text(this, text, 13, Ui.MUTED, false);
        t.setPadding(0, dp(8), 0, dp(10));
        suggestionList.addView(t);
        sizeSuggestions(-2);
    }

    private void sizeSuggestions(int height) {
        suggestionScroll.getLayoutParams().height = height;
        suggestionScroll.setVisibility(View.VISIBLE);
        suggestionScroll.requestLayout();
    }

    private void showSuggestions(List<Places.Place> places) {
        suggestionList.removeAllViews();
        for (Places.Place place : places) {
            LinearLayout line = row();
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, dp(8), dp(8), dp(8));
            line.setBackground(Ui.ripple(this, Ui.SURFACE, 12));
            line.addView(Ui.icon(this, place.explorable() ? R.drawable.ic_map : R.drawable.ic_pin, Ui.ACCENT),
                    new LinearLayout.LayoutParams(dp(22), dp(22)));
            LinearLayout texts = column();
            texts.setPadding(dp(12), 0, 0, 0);
            texts.addView(Ui.text(this, place.name, 14, Ui.TEXT, true));
            TextView info = Ui.text(this, place.info, 12, Ui.MUTED, false);
            info.setSingleLine(true);
            info.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(info);
            line.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            line.setOnClickListener(v -> {
                closeSuggestions();
                hideKeyboard();
                settingText = true;
                searchField.setText(place.name);
                settingText = false;
                showOnMap(place);
                if (place.explorable()) placeMenu(place);
            });
            suggestionList.addView(line);
        }
        sizeSuggestions(places.size() > 4 ? dp(232) : -2);
    }

    private void hideKeyboard() {
        searchField.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(searchField.getWindowToken(), 0);
    }

    private void showOnMap(Places.Place p) {
        follow = false;
        select(p.lat, p.lng, true);
        updateUi();
    }

    /** Secilen yer icin islemler ve bolge listeleri. */
    private void placeMenu(Places.Place place) {
        List<Ui.Item> list = Ui.items();
        list.add(new Ui.Item(R.drawable.ic_map, "Haritada göster", null, false, () -> showOnMap(place)));
        list.add(new Ui.Item(R.drawable.ic_bolt, "Buraya ışınlan", "Sahte konumu buraya taşır", false, () -> {
            select(place.lat, place.lng, true);
            teleport();
        }));
        list.add(new Ui.Item(R.drawable.ic_directions, "Yol tarifi", "Konumunuzdan buraya yol çizer", false,
                () -> directionsTo(new double[]{place.lat, place.lng}, place.name)));
        list.add(new Ui.Item(R.drawable.ic_route, "Rotaya ekle", null, false, () -> {
            route.add(new double[]{place.lat, place.lng});
            setRouteEditing(true);
        }));
        list.add(new Ui.Item(R.drawable.ic_star, "Kaydet", null, false, () ->
                ask("Konumu kaydet", place.name, name -> {
                    store.add(Store.PLACES, Store.place(name, place.lat, place.lng, "fav"));
                    toast("Kaydedildi");
                })));
        if (place.explorable()) {
            for (Places.Category category : Places.CATEGORIES) {
                // Ilce listesi yalnizca il duzeyinde anlamli
                if (category == Places.CATEGORIES[0] && !place.kind.matches("city|state|province|administrative")) {
                    continue;
                }
                list.add(new Ui.Item(category.icon, category.title, category.about, false,
                        () -> explore(place, category, new double[]{place.lat, place.lng})));
            }
        }
        Ui.sheet(this, place.name, list);
    }

    /** Menu hemen acilir; arama varsayilan olarak secili noktanin cevresinde yapilir. */
    private void discover() {
        closeSuggestions();
        hideKeyboard();
        double[] at = selected.clone();
        categoryMenu(nearbyArea(at, getSharedPreferences("ui", MODE_PRIVATE).getInt("radius", 5000)), at);
    }

    private Places.Place nearbyArea(double[] at, int meters) {
        Places.Place near = new Places.Place();
        near.name = "Çevre " + (meters / 1000) + " km";
        near.lat = at[0];
        near.lng = at[1];
        near.radius = meters;
        return near;
    }

    private void scopeMenu(double[] at) {
        List<Ui.Item> list = Ui.items();
        int[] radii = {2000, 5000, 10000};
        for (int meters : radii) {
            list.add(new Ui.Item(R.drawable.ic_gps, "Çevre " + (meters / 1000) + " km", "Hızlı arama", false, () -> {
                getSharedPreferences("ui", MODE_PRIVATE).edit().putInt("radius", meters).apply();
                categoryMenu(nearbyArea(at, meters), at);
            }));
        }
        list.add(new Ui.Item(R.drawable.ic_map, "İlçenin tamamı", "Daha yavaş", false,
                () -> lookupArea(at, "district")));
        list.add(new Ui.Item(R.drawable.ic_map, "İlin tamamı", "En yavaş", false,
                () -> lookupArea(at, "province")));
        Ui.sheet(this, "Arama alanı", list);
    }

    private void lookupArea(double[] at, String kind) {
        int sequence = ++exploreSequence;
        toast("Bölge sınırı alınıyor. Gelmezse çevre aramasını kullanın.");
        new Thread(() -> {
            List<Places.Place> found = null;
            try {
                found = Places.areasAt(at[0], at[1]);
            } catch (IOException | JSONException ignored) { }
            List<Places.Place> areas = found;
            handler.post(() -> {
                if (sequence != exploreSequence || isDestroyed() || !resumed) return;
                if (areas != null) {
                    for (Places.Place area : areas) {
                        if (area.kind.equals(kind)) { categoryMenu(area, at); return; }
                    }
                }
                toast("Bölge sınırı alınamadı. Çevre aramasını seçin.");
                scopeMenu(at);
            });
        }).start();
    }

    private void categoryMenu(Places.Place area, double[] origin) {
        List<Ui.Item> list = Ui.items();
        list.add(new Ui.Item(R.drawable.ic_gps, "Arama alanı: " + area.name, "Değiştirmek için dokunun", true,
                () -> scopeMenu(origin)));
        if (!pois.isEmpty()) {
            list.add(new Ui.Item(R.drawable.ic_delete, "Haritadaki işaretleri temizle", null, false, () -> {
                pois = new ArrayList<>();
                drawPois(false);
            }));
        }
        for (Places.Category category : Places.CATEGORIES) {
            if (category == Places.CATEGORIES[0] && !area.kind.equals("province")) continue;
            list.add(new Ui.Item(category.icon, category.title, category.about, false,
                    () -> explore(area, category, origin)));
        }
        Ui.sheet(this, "Ne arıyorsunuz?", list);
    }

    private void drawPois(boolean fit) {
        JSONArray a = new JSONArray();
        try {
            for (Places.Place p : pois) a.put(new JSONArray().put(p.lat).put(p.lng).put(p.name));
        } catch (JSONException ignored) { }
        js("setPois(" + a + "," + fit + ")");
    }

    private void showPlaceList(String title, int icon, List<Places.Place> places) {
        PlaceListDialog.show(this, title, icon, places, chosen -> {
            showOnMap(chosen);
            placeMenu(chosen);
        }, visible -> {
            // Harita yavaslamasin diye en yakin 300 isaret cizilir
            pois = new ArrayList<>(visible.subList(0, Math.min(visible.size(), 300)));
            follow = false;
            drawPois(true);
            updateUi();
            toast(pois.size() + " yer işaretlendi. Turuncu noktaya dokunun.");
        });
    }

    private static String distanceText(double meters) {
        return meters < 1000 ? Math.round(meters) + " m"
                : String.format(Locale.US, "%.1f km", meters / 1000);
    }

    private void explore(Places.Place area, Places.Category category, double[] origin) {
        // Yeni secim oncekinin yerine gecer; eski yanit yok sayilir
        int sequence = ++exploreSequence;
        toast(category.title + " aranıyor...");
        new Thread(() -> {
            List<Places.Place> found = null;
            String reason = "";
            try {
                found = Places.explore(area, category);
            } catch (IOException | JSONException e) {
                reason = String.valueOf(e.getMessage());
            }
            List<Places.Place> result = found;
            String error = reason.length() > 80 ? reason.substring(0, 80) : reason;
            handler.post(() -> {
                if (sequence != exploreSequence || isFinishing() || isDestroyed()) return;
                if (result == null) { toast("Liste alınamadı: " + error); return; }
                if (result.isEmpty()) { toast("Haritada bu türde kayıt bulunamadı"); return; }
                // Secili noktaya en yakindan uzaga
                Collections.sort(result, (x, y) -> Double.compare(
                        Geo.distance(origin, new double[]{x.lat, x.lng}),
                        Geo.distance(origin, new double[]{y.lat, y.lng})));
                for (Places.Place p : result) {
                    StringBuilder info = new StringBuilder(distanceText(Geo.distance(origin, new double[]{p.lat, p.lng})));
                    if (!p.owner.isEmpty()) info.append(" • ").append(p.owner);
                    if (!p.detail.isEmpty()) info.append(" • ").append(p.detail);
                    p.info = info.toString();
                }
                // Uygulama arka plandaysa pencere acilmaz
                if (!resumed) { toast("Liste hazır. Aynı seçeneğe tekrar dokunun."); return; }
                showPlaceList(area.name + " • " + category.title, category.icon, result);
            });
        }).start();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (suggestionScroll.getVisibility() == View.VISIBLE) closeSuggestions();
        else if (routeEditing) setRouteEditing(false);
        else if (navPreview != null) clearNavigation();
        else super.onBackPressed();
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
        double[] p = activePosition().clone();
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < TYPES.length; i++) {
            int t = i;
            list.add(new Ui.Item(TYPE_ICONS[i], TYPE_NAMES[i], null, false, () ->
                    ask("Konumu kaydet", TYPE_NAMES[t], name -> {
                        store.add(Store.PLACES, Store.place(name, p[0], p[1], TYPES[t]));
                        toast("Kaydedildi");
                    })));
        }
        Ui.sheet(this, "Ne olarak kaydedilsin?", list);
    }

    private static int typeIcon(String type) {
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(type)) return TYPE_ICONS[i];
        return R.drawable.ic_star;
    }

    private void showSaved(String key) {
        List<JSONObject> items = store.list(key);
        if (items.isEmpty()) {
            toast(key.equals(Store.PLACES) ? "Henüz konum yok. ★ ile kaydedin." : "Henüz kayıtlı rota yok");
            return;
        }
        boolean places = key.equals(Store.PLACES);
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < items.size(); i++) {
            JSONObject o = items.get(i);
            int index = i;
            String info = places
                    ? String.format(Locale.US, "%.5f, %.5f", o.optDouble("lat"), o.optDouble("lng"))
                    : Store.fromJson(o.optJSONArray("pts")).size() + " nokta";
            list.add(new Ui.Item(places ? typeIcon(o.optString("type")) : R.drawable.ic_route,
                    o.optString("name"), info, false, () -> itemMenu(key, index)));
        }
        Ui.sheet(this, places ? "Kayıtlı konumlar" : "Kayıtlı rotalar", list);
    }

    private void itemMenu(String key, int index) {
        List<JSONObject> items = store.list(key);
        JSONObject o = items.get(index);
        double lat = o.optDouble("lat"), lng = o.optDouble("lng");
        List<Ui.Item> list = Ui.items();
        if (key.equals(Store.PLACES)) {
            list.add(new Ui.Item(R.drawable.ic_map, "Haritada göster", null, false, () -> {
                follow = false;
                select(lat, lng, true);
            }));
            list.add(new Ui.Item(R.drawable.ic_bolt, "Buraya ışınlan", null, false, () -> {
                select(lat, lng, true);
                teleport();
            }));
            list.add(new Ui.Item(R.drawable.ic_directions, "Yol tarifi", "Konumunuzdan buraya yol çizer", false,
                    () -> directionsTo(new double[]{lat, lng}, o.optString("name"))));
            list.add(new Ui.Item(R.drawable.ic_route, "Rotaya ekle", null, false, () -> {
                route.add(new double[]{lat, lng});
                setRouteEditing(true);
            }));
            list.add(new Ui.Item(R.drawable.ic_copy, "Koordinatı kopyala", null, false,
                    () -> copy(lat + ", " + lng)));
        } else {
            list.add(new Ui.Item(R.drawable.ic_route, "Rotayı yükle", null, false, () -> {
                route.clear();
                route.addAll(Store.fromJson(o.optJSONArray("pts")));
                setRouteEditing(true);
                if (!route.isEmpty()) {
                    follow = false;
                    select(route.get(0)[0], route.get(0)[1], true);
                }
            }));
        }
        list.add(new Ui.Item(R.drawable.ic_edit, "Yeniden adlandır", null, false, () ->
                ask("Yeni ad", o.optString("name"), name -> {
                    try { o.put("name", name); } catch (org.json.JSONException ignored) { }
                    store.save(key, items);
                })));
        list.add(new Ui.Item(R.drawable.ic_delete, "Sil", null, false, () ->
                Ui.confirmDelete(this, "\"" + o.optString("name") + "\" kalıcı olarak silinecek.", () -> {
                    items.remove(index);
                    store.save(key, items);
                })));
        Ui.sheet(this, o.optString("name"), list);
    }

    // ---- Adres ----

    /** Sahte yayin aciksa onun, kapaliysa haritada secili noktanin adresi. */
    private void showAddress() {
        closeSuggestions();
        hideKeyboard();
        double[] at = activePosition().clone();
        boolean mock = MockService.instance != null && MockService.instance.pos != null;
        int sequence = ++addressSequence;
        toast("Adres alınıyor...");
        Context app = getApplicationContext();
        new Thread(() -> {
            String found = null;
            try {
                List<Address> result = new Geocoder(app, new Locale("tr", "TR")).getFromLocation(at[0], at[1], 1);
                if (result != null && !result.isEmpty()) found = result.get(0).getAddressLine(0);
            } catch (IOException | IllegalArgumentException ignored) { }
            if (found == null) {
                try {
                    found = Places.addressAt(at[0], at[1]);
                } catch (IOException | JSONException ignored) { }
            }
            String address = found;
            handler.post(() -> {
                if (sequence != addressSequence || isFinishing() || isDestroyed() || !resumed) return;
                addressMenu(address, at, mock ? "Sahte konumun adresi" : "Seçili noktanın adresi");
            });
        }).start();
    }

    private void addressMenu(String address, double[] at, String title) {
        String coords = String.format(Locale.US, "%.6f, %.6f", at[0], at[1]);
        String link = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", at[0], at[1]);
        String full = (address == null ? "" : address + "\n") + coords + "\n" + link;
        List<Ui.Item> list = Ui.items();
        if (address != null) {
            list.add(new Ui.Item(R.drawable.ic_address, address, "Adresi kopyalamak için dokunun", true,
                    () -> copy(address, "Adres kopyalandı")));
        } else {
            toast("Açık adres alınamadı; koordinatı kullanabilirsiniz");
        }
        list.add(new Ui.Item(R.drawable.ic_share, "Paylaş", "Adres, koordinat ve harita bağlantısı", false, () -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, full);
            open(Intent.createChooser(send, "Konumu paylaş"));
        }));
        list.add(new Ui.Item(R.drawable.ic_copy, "Tümünü kopyala", null, false,
                () -> copy(full, "Konum bilgisi kopyalandı")));
        list.add(new Ui.Item(R.drawable.ic_gps, "Koordinatı kopyala", coords, false, () -> copy(coords)));
        list.add(new Ui.Item(R.drawable.ic_map, "Harita bağlantısını kopyala", null, false,
                () -> copy(link, "Bağlantı kopyalandı")));
        Ui.sheet(this, title, list);
    }

    // ---- Yol tarifi ----

    /** Once ulasim turu sorulur; yol hesaplanir, yurutme ancak onayla baslar. */
    private void directionsTo(double[] target, String name) {
        MockService s = MockService.instance;
        if (s == null) toast("Haritada hedefi seçin. Başlangıç: gerçek konumunuz.");
        String[] titles = {"Yürüyerek", "Bisikletle", "Araçla"};
        String[] profiles = {"routed-foot", "routed-bike", "routed-car"};
        int[] icons = {R.drawable.ic_walk, R.drawable.ic_bike, R.drawable.ic_car};
        int[] speeds = {5, 18, 50};
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < titles.length; i++) {
            int m = i;
            list.add(new Ui.Item(icons[i], titles[i], speeds[i] + " km/s", false, () -> {
                MockService active = MockService.instance;
                int sequence = ++navSequence;
                if (active != null && active.pos != null) {
                    active.walker = null;
                    fetchRoute(sequence, profiles[m], speeds[m], active.pos.clone(), target);
                } else {
                    requestRealLocation(l -> {
                        if (sequence == navSequence) fetchRoute(sequence, profiles[m], speeds[m],
                                new double[]{l.getLatitude(), l.getLongitude()}, target);
                    });
                }
            }));
        }
        Ui.sheet(this, "Yol tarifi: " + name, list);
    }

    private void fetchRoute(int sequence, String profile, int kmh, double[] from, double[] target) {
        if (Geo.distance(from, target) < 15) {
            toast("Hedef, bulunduğunuz yerle aynı. Haritadan başka bir nokta seçin.");
            return;
        }
        if (routing) { toast("Önceki yol hâlâ hesaplanıyor"); return; }
        routing = true;
        toast("Yol hesaplanıyor...");
        new Thread(() -> {
            Router.Result result = null;
            boolean failed = false;
            try {
                result = Router.find(profile, from, target);
            } catch (IOException | JSONException e) {
                failed = true;
            }
            Router.Result found = result;
            boolean error = failed;
            handler.post(() -> {
                routing = false;
                if (sequence != navSequence || isDestroyed()) return;
                if (found == null) {
                    toast(error ? "Yol alınamadı. İnterneti kontrol edip tekrar deneyin."
                            : "Bu iki nokta arasında yol bulunamadı");
                    return;
                }
                speed.setProgress(kmh - 1);
                if (routeEditing) setRouteEditing(false);
                navPreview = found;
                navPoints = found.points;
                follow = false;
                drawNavigation(true);
                showNavigationInfo();
                updateUi();
            });
        }).start();
    }

    private void showNavigationInfo() {
        if (navPreview == null) return;
        navInfo.setText(String.format(Locale.US, "Yol hazır\n%.2f km • yaklaşık %.0f dk",
                navPreview.meters / 1000, navPreview.meters / (MockService.speedKmh / 3.6) / 60));
    }

    private void drawNavigation(boolean fit) {
        js("setNav(" + Store.toJson(navPoints == null ? new ArrayList<>() : navPoints) + "," + fit + ")");
    }

    private void startNavigation() {
        if (navPreview == null) return;
        List<double[]> points = navPreview.points;
        if (MockService.instance == null && !startMock(points.get(0))) return;
        RouteWalker walker = new RouteWalker(points, RouteWalker.ONCE);
        walker.navigation = true;
        navPreview = null; // cizgi haritada kalir
        follow = true;
        attachWalker(walker, 20);
        updateUi();
    }

    private void clearNavigation() {
        navSequence++; // bekleyen hesaplama sonucu yok sayilir
        navPreview = null;
        navPoints = null;
        drawNavigation(false);
        updateUi();
    }

    // ---- Rota ve yuruyus ----

    private void startWalk() {
        if (route.size() < 2) { toast("En az 2 noktalı bir rota çizin"); return; }
        if (MockService.instance == null && !startMock(route.get(0))) return;
        setRouteEditing(false);
        clearNavigation();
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

    private void modeMenu() {
        String[] about = {"Son noktada durur", "Son noktadan ilk noktaya döner", "Aynı yoldan ileri geri"};
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < MODE_NAMES.length; i++) {
            int m = i;
            list.add(new Ui.Item(R.drawable.ic_repeat, MODE_NAMES[i], about[i], loopMode == i, () -> {
                loopMode = m;
                drawRoute();
            }));
        }
        Ui.sheet(this, "Yürüyüş modu", list);
    }

    private void saveRoute() {
        if (route.size() < 2) { toast("En az 2 nokta gerekli"); return; }
        List<double[]> copy = new ArrayList<>(route);
        ask("Rotayı kaydet", "Rota " + (store.list(Store.ROUTES).size() + 1),
                name -> store.add(Store.ROUTES, Store.route(name, copy)));
    }

    private void settingsMenu() {
        List<Ui.Item> list = Ui.items();
        list.add(new Ui.Item(R.drawable.ic_wave, "Doğal hareket",
                MockService.jitter ? "Açık: hız değişimi ve hafif titreme" : "Kapalı", MockService.jitter,
                () -> MockService.jitter = !MockService.jitter));
        list.add(new Ui.Item(R.drawable.ic_joystick, "Yüzen joystick", "Diğer uygulamaların üstünde aç/kapat",
                MockService.instance != null && MockService.instance.overlayShown(), this::toggleOverlay));
        list.add(new Ui.Item(R.drawable.ic_palette, "Tema rengi", Ui.COLOR_NAMES[Ui.colorIndex(this)], false,
                this::colorMenu));
        list.add(new Ui.Item(R.drawable.ic_label, "Uygulama adı", AppName.current(this), false, this::nameMenu));
        list.add(new Ui.Item(R.drawable.ic_settings, "Geliştirici seçenekleri", "Sahte konum uygulamasını seçin",
                false, () -> open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))));
        list.add(new Ui.Item(R.drawable.ic_help, "Kurulum yardımı", null, false, () ->
                Ui.message(this, "Kurulum",
                        "1) Ayarlar > Telefon hakkında > Yapım numarasına 7 kez dokunun.\n\n"
                                + "2) Geliştirici seçenekleri > Sahte konum uygulaması seç > Sahte Konum.\n\n"
                                + "3) Konum iznini verin, haritadan nokta seçip BAŞLAT'a basın.")));
        Ui.sheet(this, "Ayarlar", list);
    }

    private void colorMenu() {
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < Ui.COLORS.length; i++) {
            int index = i;
            Ui.Item item = new Ui.Item(R.drawable.ic_dot, Ui.COLOR_NAMES[i], null, Ui.colorIndex(this) == i, () -> {
                getSharedPreferences("ui", MODE_PRIVATE).edit().putInt("color", index).apply();
                carry = new Object[]{selected, new ArrayList<>(route), routeEditing, navPoints, navPreview, pois,
                        loopMode, follow};
                recreate();
            });
            item.iconColor = Ui.COLORS[i];
            list.add(item);
        }
        Ui.sheet(this, "Tema rengi", list);
    }

    @SuppressWarnings("unchecked")
    private void restoreCarry() {
        if (carry == null) return;
        selected = (double[]) carry[0];
        route.addAll((List<double[]>) carry[1]);
        routeEditing = (Boolean) carry[2];
        navPoints = (List<double[]>) carry[3];
        navPreview = (Router.Result) carry[4];
        pois = (List<Places.Place>) carry[5];
        loopMode = (Integer) carry[6];
        follow = (Boolean) carry[7];
        carry = null;
    }

    private void nameMenu() {
        List<Ui.Item> list = Ui.items();
        for (int i = 0; i < AppName.NAMES.length; i++) {
            int n = i;
            list.add(new Ui.Item(R.drawable.ic_label, AppName.NAMES[i], null, AppName.index(this) == i, () -> {
                AppName.set(this, n);
                appTitle.setText(AppName.current(this));
                toast("Ad değişti. Ana ekranda görünmesi biraz sürebilir.");
            }));
        }
        Ui.sheet(this, "Uygulama adı", list);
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
        boolean walking = on && s.walker != null && !s.walker.finished;

        boolean preview = navPreview != null && !routeEditing;
        navPanel.setVisibility(preview ? View.VISIBLE : View.GONE);
        normalPanel.setVisibility(routeEditing || preview ? View.GONE : View.VISIBLE);
        routePanel.setVisibility(routeEditing ? View.VISIBLE : View.GONE);
        joystick.setVisibility(on && !routeEditing ? View.VISIBLE : View.GONE);
        followButton.setImageTintList(ColorStateList.valueOf(follow ? Ui.ACCENT : Ui.MUTED));

        boolean stopButton = !routeEditing && !preview && on;
        int color = stopButton ? Ui.DANGER : Ui.ACCENT;
        int textColor = stopButton ? Color.WHITE : Ui.ON_ACCENT;
        // Arka plan yalnizca renk degisince yenilenir; aksi halde dokunma efekti kesilir
        if (!Integer.valueOf(color).equals(primary.getTag())) {
            primary.setTag(color);
            primary.setBackground(Ui.ripple(this, color, 18));
        }
        primaryIcon.setImageResource(stopButton ? R.drawable.ic_stop : R.drawable.ic_play);
        primaryIcon.setImageTintList(ColorStateList.valueOf(textColor));
        primaryLabel.setTextColor(textColor);
        primaryLabel.setText(routeEditing ? "YÜRÜMEYE BAŞLA" : preview ? "NAVİGASYONU BAŞLAT" : on ? "DURDUR" : "SAHTE KONUMU BAŞLAT");

        pauseButton.setVisibility(walking && !routeEditing && !preview ? View.VISIBLE : View.GONE);
        pauseButton.setImageResource(walking && s.paused ? R.drawable.ic_play : R.drawable.ic_pause);

        double[] p = activePosition();
        String state = !on ? "○  Kapalı" : !walking ? "●  Sahte konum aktif"
                : s.paused ? "●  Duraklatıldı • " + s.walker.progress() : "●  Yürüyor • " + s.walker.progress();
        if (on && s.walker != null && s.walker.finished) state = s.walker.navigation ? "●  Hedefe varıldı" : "●  Rota tamamlandı";
        statusTitle.setText(state);
        statusTitle.setTextColor(on ? Ui.ACCENT : Ui.TEXT);
        String hint = !on ? "(kopyalamak için dokunun)" : s.googleReady ? "• Google konum: aktif" : "• Google konum: pasif";
        statusInfo.setText(String.format(Locale.US, "%.6f, %.6f  %s", p[0], p[1], hint));
        if (on) js("setLive(" + p[0] + "," + p[1] + "," + (follow && !routeEditing) + ")");
    }

    // ---- Yardimcilar ----

    private void ask(String title, String initial, Consumer<String> done) {
        Ui.input(this, R.drawable.ic_edit, title, initial, done);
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

    private void addCell(LinearLayout row, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (row.getChildCount() > 0) lp.leftMargin = dp(8);
        row.addView(v, lp);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        handler.post(refresh);
    }

    @Override protected void onPause() {
        resumed = false;
        handler.removeCallbacks(refresh);
        if (MockService.instance != null && !MockService.instance.overlayShown()) {
            MockService.instance.setJoystick(0, 0);
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopRealUpdates();
        roads.close();
        handler.removeCallbacksAndMessages(null);
        web.destroy();
        super.onDestroy();
    }
}
