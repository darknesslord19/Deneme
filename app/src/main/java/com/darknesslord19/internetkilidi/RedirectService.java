package com.darknesslord19.internetkilidi;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Yalnızca "hangi uygulama ekrana geldi" olayını izler; ekran içeriğini okumaz.
 * Korunan uygulama açılırsa seçilen uygulamayı öne getirir.
 */
public class RedirectService extends AccessibilityService {
    private static final String CHANNEL = "kilit";
    private static RedirectService instance;

    /** Geçici açma sırasında girilen uygulama; içinde kalındıkça açık kalır. */
    private String session;
    private String home;
    /** Ekrandaki son uygulama; yönlendirmenin gerçekleşip gerçekleşmediğini anlamak için. */
    private String front, expected;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable check;
    /** Korunan uygulamanın içeriği, seçilen uygulama gelene kadar bunun arkasında kalır. */
    private View cover;
    private final Runnable uncover = this::hideCover;
    private boolean receiverOn;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                session = null;
                Lock.relock();
            } else {
                showNotification();
            }
        }
    };

    static boolean connected() { return instance != null; }

    static void refresh() {
        if (instance != null) instance.showNotification();
    }

    static void lockNow() {
        Lock.relock();
        if (instance != null) instance.session = null;
    }

    @Override protected void onServiceConnected() {
        instance = this;
        Diag.note(this, "servis bağlandı");
        ResolveInfo launcher = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
        home = launcher == null ? null : launcher.activityInfo.packageName;
        if (!receiverOn) {
            IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(screen, f);
            receiverOn = true;
        }
        showNotification();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = event.getPackageName();
        CharSequence cls = event.getClassName();
        if (p == null || cls == null || !Lock.enabled(this)) return;
        String pkg = p.toString();
        // Ana ekran olayı etkinlik adı taşımasa da oturumu bitirir
        if (pkg.equals(home)) session = null;
        if (pkg.equals(expected)) {
            front = pkg;
            if (cover != null) {
                handler.removeCallbacks(uncover);
                handler.postDelayed(uncover, 250); // ilk kare çizilsin
            }
        }
        // Bildirim, klavye, açılır kutu gibi pencereleri atla: yalnızca gerçek ekranlar
        if (!isActivity(pkg, cls.toString())) return;
        front = pkg;

        String decoy = Lock.target(this, pkg);
        if (decoy == null) {
            // Kendi PIN ekranımız dışında başka bir uygulamaya geçildiyse oturum biter
            if (!pkg.equals(getPackageName())) session = null;
            return;
        }
        if (pkg.equals(session)) return;
        if (Lock.temporarilyUnlocked()) {
            Lock.log(this, pkg + ": kilit geçici açık, izin verildi");
            session = pkg;
            return;
        }
        session = null;
        redirect(pkg, decoy);
    }

    private boolean isActivity(String pkg, String cls) {
        try {
            getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Seçilen uygulama açılamazsa korunan uygulama açık kalmasın diye ana ekrana döner. */
    private void redirect(String locked, String decoy) {
        if (check != null) handler.removeCallbacks(check);
        expected = decoy;
        showCover(decoy);
        Intent i = Lock.target(this, decoy) == null
                ? getPackageManager().getLaunchIntentForPackage(decoy) : null;
        if (i != null) {
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION));
                Lock.log(this, locked + ": algılandı, " + decoy + " açılıyor");
                // Bazı telefonlar açmayı hata vermeden engeller
                check = () -> {
                    if (locked.equals(front)) {
                        Lock.log(this, locked + ": seçilen uygulama açılamadı, ana ekrana dönüldü. "
                                + "Arka planda açılır pencere iznini kontrol edin");
                        performGlobalAction(GLOBAL_ACTION_HOME);
                        Diag.error(this, "Seçilen uygulama açılamadı", decoy
                                + " ekrana gelmedi. Arka planda açılır pencere iznini kontrol edin.");
                    }
                };
                handler.postDelayed(check, 1500);
                return;
            } catch (RuntimeException e) {
                Log.w("InternetKilidi", "Yönlendirme başarısız", e);
            }
        }
        Lock.log(this, locked + ": seçilen uygulama başlatılamadı, ana ekrana dönüldü");
        Diag.error(this, "Seçilen uygulama başlatılamadı", decoy
                + " kaldırılmış, devre dışı veya korunan listede olabilir.");
        performGlobalAction(GLOBAL_ACTION_HOME);
        hideCover();
    }

    /** Seçilen uygulamanın açılış ekranı gibi görünür; en çok 1,2 saniye kalır. */
    private void showCover(String decoy) {
        handler.removeCallbacks(uncover);
        if (cover == null) {
            FrameLayout view = new FrameLayout(this);
            view.setBackgroundColor(getColor(R.color.bg));
            try {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(getPackageManager().getApplicationIcon(decoy));
                int size = Math.round(96 * getResources().getDisplayMetrics().density);
                view.addView(icon, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            } catch (PackageManager.NameNotFoundException e) {
                Diag.note(this, "geçiş ekranı: ikon bulunamadı");
            }
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.OPAQUE);
            try {
                getSystemService(WindowManager.class).addView(view, p);
                cover = view;
            } catch (RuntimeException e) {
                Diag.note(this, "geçiş ekranı gösterilemedi: " + e.getClass().getSimpleName());
            }
        }
        handler.postDelayed(uncover, 1200);
    }

    private void hideCover() {
        if (cover == null) return;
        getSystemService(WindowManager.class).removeView(cover);
        cover = null;
    }

    private void showNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (!Lock.enabled(this) || !Lock.hasPin(this)) {
            nm.cancel(2);
            return;
        }
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Kilit açma",
                NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 2,
                new Intent(this, AuthActivity.class).setAction(AuthActivity.UNLOCK)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE);
        nm.notify(2, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle("İnternet Kilidi")
                .setContentText("Kilidi açmak için dokunun")
                .setContentIntent(open)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .build());
    }

    @Override public void onInterrupt() { Diag.note(this, "servis kesildi"); }

    @Override public boolean onUnbind(Intent intent) {
        Diag.note(this, "sistem servisin bağlantısını kesti");
        cleanup();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        Diag.note(this, "servis kapatıldı");
        cleanup();
        super.onDestroy();
    }

    private void cleanup() {
        handler.removeCallbacksAndMessages(null);
        hideCover();
        if (receiverOn) unregisterReceiver(screen);
        receiverOn = false;
        instance = null;
        session = null;
        getSystemService(NotificationManager.class).cancel(2);
    }
}
