package com.darknesslord19.internetkilidi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.IOException;

/**
 * Yalnızca engellenen uygulamalar VPN'e alınır. Arayüzden hiç paket okunmaz ve
 * hiçbir yere iletilmez; böylece bu uygulamaların internet erişimi kesilir.
 */
public class BlockerService extends VpnService {
    static final String ACTION_START = "kilit.START";
    static final String ACTION_STOP = "kilit.STOP";
    static final String ACTION_RELOAD = "kilit.RELOAD";
    static final String ACTION_STATE = "com.darknesslord19.internetkilidi.STATE";
    private static final String TAG = "InternetKilidi";
    private static final String CHANNEL = "durum";

    static volatile boolean running;

    private ParcelFileDescriptor tunnel;
    private boolean receiverOn;

    /** Engelli bir uygulama yeniden kurulursa UID değişir; kurallar yenilenir. */
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (running) apply();
        }
    };

    static void send(Context c, String action) {
        Intent i = new Intent(c, BlockerService.class).setAction(action);
        if (ACTION_START.equals(action)) c.startForegroundService(i);
        else c.startService(i);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            shutdown();
            return START_NOT_STICKY;
        }
        // Sistem yeniden başlatması: kullanıcı kapattıysa geri açma.
        if (intent == null && !Prefs.enabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_RELOAD.equals(action) && !running) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            foreground(Prefs.blocked(this).size());
        } catch (RuntimeException e) {
            Log.e(TAG, "Ön plan servisi başlatılamadı", e);
            Diag.error(this, "İnternet kilidi başlatılamadı", Log.getStackTraceString(e));
            shutdown();
            return START_NOT_STICKY;
        }
        running = true;
        Prefs.setEnabled(this, true);
        if (!receiverOn) {
            IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
            f.addAction(Intent.ACTION_PACKAGE_REMOVED);
            f.addDataScheme("package");
            registerReceiver(packages, f);
            receiverOn = true;
        }
        apply();
        return START_STICKY;
    }

    private void apply() {
        Builder b = new Builder()
                .setSession(getString(R.string.app_name))
                .addAddress("10.111.222.1", 32)
                .addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .setConfigureIntent(openApp());
        if (Build.VERSION.SDK_INT >= 29) b.setMetered(false);

        int count = 0;
        for (String pkg : Prefs.blocked(this)) {
            if (pkg.equals(getPackageName())) continue;
            try {
                b.addAllowedApplication(pkg); // "VPN'e dahil et" demektir
                count++;
            } catch (PackageManager.NameNotFoundException ignored) {
                // Kaldırılmış uygulama
            }
        }

        // DİKKAT: liste boşken VPN kurulursa TÜM uygulamalar kesilir. Kurma.
        if (count == 0) {
            closeTunnel();
        } else {
            ParcelFileDescriptor next = null;
            try {
                next = b.establish();
            } catch (RuntimeException e) {
                Log.e(TAG, "VPN kurulamadı", e);
                Diag.note(this, "VPN hatası: " + e);
            }
            if (next == null) {
                Diag.error(this, "İnternet kilidi kurulamadı",
                        "VPN açılamadı. VPN iznini ve başka bir VPN'in açık olup olmadığını kontrol edin.");
                shutdown();
                return;
            }
            closeTunnel(); // yeni arayüz hazır olduktan sonra eskisini kapat
            tunnel = next;
        }
        getSystemService(NotificationManager.class).notify(1, notification(count));
        publish();
    }

    private PendingIntent openApp() {
        return PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification notification(int count) {
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, BlockerService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle("Koruma açık")
                .setContentText(count + " uygulamanın interneti kesik")
                .setContentIntent(openApp())
                .setOngoing(true);
        if (!Lock.gate(this)) {
            n.addAction(new Notification.Action.Builder(null, "Durdur", stop).build());
        }
        return n.build();
    }

    private void foreground(int count) {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Koruma durumu", NotificationManager.IMPORTANCE_LOW));
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification(count),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED);
        } else {
            startForeground(1, notification(count));
        }
    }

    private void closeTunnel() {
        if (tunnel == null) return;
        try {
            tunnel.close();
        } catch (IOException e) {
            Log.w(TAG, "Arayüz kapatılamadı", e);
        }
        tunnel = null;
    }

    private void publish() {
        sendBroadcast(new Intent(ACTION_STATE).setPackage(getPackageName()));
    }

    private void shutdown() {
        running = false;
        Prefs.setEnabled(this, false);
        closeTunnel();
        stopForeground(STOP_FOREGROUND_REMOVE);
        publish();
        stopSelf();
    }

    /** Başka bir VPN açıldı veya izin geri alındı. */
    @Override public void onRevoke() {
        shutdown();
    }

    @Override public void onDestroy() {
        running = false;
        closeTunnel();
        if (receiverOn) unregisterReceiver(packages);
        receiverOn = false;
        publish();
        super.onDestroy();
    }
}
