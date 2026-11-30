package com.darkness.sahtekonum;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Toast;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Android'in resmi test saglayicisi uzerinden konum yayinlar. Tum erisim ana is parcaciginda. */
public class MockService extends Service {
    static final String ACTION_STOP = "stop";
    private static final long TICK_MS = 500;
    static MockService instance;

    // Arayuzden ayarlanan degerler
    static double speedKmh = 5;
    static boolean jitter = true;

    double[] pos;
    float bearing;
    boolean paused;
    RouteWalker walker;
    private float joyBearing, joyPower;
    private double currentSpeed;
    private long lastTick;

    private LocationManager lm;
    private final List<String> providers = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private JoystickView overlay;
    private FusedLocationProviderClient google;
    private PowerManager.WakeLock wakeLock;
    /** Google konum servisi sahte konumu kabul ediyor mu? */
    boolean googleReady;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.elapsedRealtime();
            double dt = Math.min((now - lastTick) / 1000.0, 5);
            lastTick = now;
            step(dt);
            if (!publish()) { stopSelf(); return; }
            handler.postDelayed(this, TICK_MS);
        }
    };

    private void step(double dt) {
        currentSpeed = 0;
        double ms = speedKmh / 3.6;
        if (joyPower > 0.05f) {
            walker = null; // kol hareketi rotayi iptal eder
            bearing = joyBearing;
            currentSpeed = ms * joyPower;
            pos = Geo.move(pos, bearing, currentSpeed * dt);
        } else if (walker != null && !paused && !walker.finished) {
            // Yuruyus hissi icin hizda +-%10 degisim
            currentSpeed = jitter ? ms * (0.9 + random.nextDouble() * 0.2) : ms;
            walker.advance(currentSpeed * dt);
            pos = walker.pos.clone();
            bearing = walker.bearing;
        }
    }

    private boolean publish() {
        double[] p = pos;
        if (jitter) p = Geo.move(pos, random.nextDouble() * 360, Math.abs(random.nextGaussian()) * 0.7);
        try {
            for (String name : providers) {
                Location l = new Location(name);
                l.setLatitude(p[0]);
                l.setLongitude(p[1]);
                l.setAltitude(40);
                l.setAccuracy(jitter ? 3f + random.nextFloat() * 3f : 3f);
                l.setSpeed((float) currentSpeed);
                l.setBearing(bearing);
                l.setTime(System.currentTimeMillis());
                l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
                if (Build.VERSION.SDK_INT >= 26) {
                    l.setVerticalAccuracyMeters(3f);
                    l.setSpeedAccuracyMetersPerSecond(0.5f);
                    l.setBearingAccuracyDegrees(5f);
                }
                lm.setTestProviderLocation(name, l);
                if (googleReady && name.equals(LocationManager.GPS_PROVIDER)) sendToGoogle(l);
            }
            return true;
        } catch (SecurityException | IllegalArgumentException e) {
            toast("Sahte konum yayini durdu. Gelistirici seceneklerini kontrol edin.");
            return false;
        }
    }

    /** Bircok uygulama konumu Google Play hizmetlerinden okur; onun icin ayri resmi API gerekir. */
    @SuppressLint("MissingPermission")
    private void startGoogleMock() {
        if (google != null) return;
        google = LocationServices.getFusedLocationProviderClient(this);
        google.setMockMode(true)
                .addOnSuccessListener(unused -> googleReady = google != null)
                .addOnFailureListener(e -> {
                    if (google != null) toast("Google konum servisine sahte konum verilemedi");
                });
    }

    @SuppressLint("MissingPermission")
    private void sendToGoogle(Location source) {
        Location l = new Location(source);
        l.setProvider("fused");
        google.setMockLocation(l).addOnFailureListener(e -> googleReady = false);
    }

    @SuppressLint("MissingPermission")
    private void stopGoogleMock() {
        googleReady = false;
        if (google == null) return;
        google.setMockMode(false);
        google = null;
    }

    @SuppressWarnings("deprecation")
    private boolean addProviders() {
        List<String> names = new ArrayList<>();
        names.add(LocationManager.GPS_PROVIDER);
        names.add(LocationManager.NETWORK_PROVIDER);
        if (Build.VERSION.SDK_INT >= 31) names.add(LocationManager.FUSED_PROVIDER);
        for (String name : names) {
            try {
                try { lm.removeTestProvider(name); } catch (IllegalArgumentException ignored) { }
                lm.addTestProvider(name, false, false, false, false, true, true, true,
                        Criteria.POWER_LOW, Criteria.ACCURACY_FINE);
                lm.setTestProviderEnabled(name, true);
                providers.add(name);
            } catch (SecurityException e) {
                return false;
            } catch (IllegalArgumentException ignored) {
                // Cihaz bu saglayiciyi desteklemiyor
            }
        }
        return !providers.isEmpty();
    }

    @Override public void onCreate() {
        super.onCreate();
        Ui.loadColor(this);
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        wakeLock = ((PowerManager) getSystemService(POWER_SERVICE))
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SahteKonum:yayin");
        wakeLock.setReferenceCounted(false);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            } else {
                startForeground(1, notification());
            }
        } catch (RuntimeException e) {
            toast("Servis baslatilamadi: konum iznini verin.");
            stopSelf();
            return START_NOT_STICKY;
        }
        if (providers.isEmpty() && !addProviders()) {
            toast("Gelistirici secenekleri > Sahte konum uygulamasi > Sahte Konum secin.");
            stopSelf();
            return START_NOT_STICKY;
        }
        pos = new double[]{intent.getDoubleExtra("lat", 0), intent.getDoubleExtra("lng", 0)};
        walker = null;
        paused = false;
        instance = this;
        // Ekran kapaliyken de hareket surer; DURDUR ile birakilir
        wakeLock.acquire();
        startGoogleMock();
        lastTick = SystemClock.elapsedRealtime();
        handler.removeCallbacks(tick);
        handler.post(tick);
        return START_NOT_STICKY;
    }

    private Notification notification() {
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(
                    new NotificationChannel("mock", "Sahte konum", NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, MockService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "mock") : new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_pin)
                .setContentTitle(AppName.current(this) + " aktif")
                .setContentText("Acmak icin dokunun")
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "DURDUR", stop).build())
                .build();
    }

    void setJoystick(float b, float power) {
        joyBearing = b;
        joyPower = power;
    }

    boolean overlayShown() { return overlay != null; }

    /** Diger uygulamalarin ustunde yuzen kol. */
    void toggleOverlay() {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (overlay != null) {
            wm.removeView(overlay);
            overlay = null;
            joyPower = 0;
            return;
        }
        if (!Settings.canDrawOverlays(this)) return;
        int size = (int) (130 * getResources().getDisplayMetrics().density);
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(size, size, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.START;
        lp.x = 24;
        lp.y = 200;
        overlay = new JoystickView(this);
        overlay.setListener(this::setJoystick);
        wm.addView(overlay, lp);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        stopGoogleMock();
        if (wakeLock.isHeld()) wakeLock.release();
        if (overlay != null) toggleOverlay();
        for (String name : providers) {
            try { lm.removeTestProvider(name); } catch (SecurityException | IllegalArgumentException ignored) { }
        }
        providers.clear();
        instance = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
