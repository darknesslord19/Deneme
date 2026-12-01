package com.darkness.sahtekonum;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import java.util.function.Consumer;

/**
 * Telefonun gercek konumunu bir kez bulur. Google ve Android kaynaklari ayni anda sorulur.
 * Yalnizca sahte yayin kapaliyken ve ana is parcaciginda kullanilir.
 */
final class RealLocation implements LocationListener {
    private static final float GOOD_METERS = 25;
    private static final long SETTLE_MS = 5000, TIMEOUT_MS = 20000;

    interface Result {
        /** location null ise bulunamadi. stale: guncel degil, son bilinen konum. */
        void done(Location location, boolean stale);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final CancellationTokenSource cancel = new CancellationTokenSource();
    private final LocationManager lm;
    private final FusedLocationProviderClient google;
    private final Result result;
    private Location best, last;
    private boolean finished;

    private final Runnable settle = () -> { if (best != null) finish(best, false); };
    private final Runnable timeout = () -> finish(best != null ? best : last, best == null);

    private RealLocation(Context c, Result result) {
        this.result = result;
        lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        google = LocationServices.getFusedLocationProviderClient(c);
    }

    static RealLocation find(Context c, boolean precise, Result result) {
        RealLocation r = new RealLocation(c.getApplicationContext(), result);
        r.start(precise);
        return r;
    }

    /** Uygulama aniden kapatildiysa geride kalabilen sahte saglayicilari kaldirir. */
    @SuppressLint("MissingPermission")
    static void clearLeftovers(Context c) {
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        for (String name : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused"}) {
            try {
                lm.removeTestProvider(name);
            } catch (SecurityException | IllegalArgumentException ignored) { }
        }
        try {
            LocationServices.getFusedLocationProviderClient(c).setMockMode(false)
                    .addOnFailureListener(e -> { });
        } catch (SecurityException ignored) { }
    }

    @SuppressWarnings("deprecation")
    private static boolean isMock(Location l) {
        return Build.VERSION.SDK_INT >= 31 ? l.isMock() : l.isFromMockProvider();
    }

    @SuppressLint("MissingPermission")
    private void start(boolean precise) {
        handler.postDelayed(timeout, TIMEOUT_MS);
        try {
            google.getCurrentLocation(precise ? Priority.PRIORITY_HIGH_ACCURACY
                            : Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancel.getToken())
                    .addOnSuccessListener(l -> { if (l != null) offer(l); });
            google.getLastLocation().addOnSuccessListener(l -> { if (l != null) remember(l); });
        } catch (SecurityException ignored) { }
        for (String provider : new String[]{"fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            try {
                if (!lm.getAllProviders().contains(provider)) continue;
                Location known = lm.getLastKnownLocation(provider);
                if (known != null) remember(known);
                if (lm.isProviderEnabled(provider)) {
                    lm.requestLocationUpdates(provider, 500, 0, this, Looper.getMainLooper());
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
                // Yaklasik izinle GPS kullanilamaz; diger kaynaklar devam eder
            }
        }
    }

    /** Onceden kalan sahte kayitlar gercek konum sayilmaz. */
    private void remember(Location l) {
        if (!isMock(l) && (last == null || l.getElapsedRealtimeNanos() > last.getElapsedRealtimeNanos())) last = l;
    }

    private void offer(Location l) {
        if (finished || isMock(l)) return;
        long ageMs = (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1000000;
        if (ageMs > 30000) {
            remember(l);
            return;
        }
        if (best == null) handler.postDelayed(settle, SETTLE_MS);
        if (best == null || l.getAccuracy() < best.getAccuracy()) best = l;
        if (best.getAccuracy() <= GOOD_METERS) finish(best, false);
    }

    private void finish(Location l, boolean stale) {
        if (finished) return;
        stop();
        result.done(l, stale);
    }

    void stop() {
        finished = true;
        cancel.cancel();
        handler.removeCallbacksAndMessages(null);
        lm.removeUpdates(this);
    }

    @Override public void onLocationChanged(Location l) { offer(l); }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onProviderDisabled(String provider) { }
}
