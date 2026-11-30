package com.darknesslord19.internetkilidi;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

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
    private View crash;
    private final Runnable dismissCrash = this::hideCrash;
    private Runnable hold;
    /** PIN ile onaylanan, açılması beklenen uygulama. */
    private String granted;
    private long grantedUntil;
    private boolean receiverOn;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                session = null;
                granted = null;
                Lock.relock();
                hideCrash();
            } else {
                showNotification();
            }
        }
    };

    static boolean connected() { return instance != null; }

    static void refresh() {
        if (instance != null) instance.showNotification();
    }

    static void grant(String pkg) {
        if (instance == null) return;
        instance.granted = pkg;
        instance.grantedUntil = SystemClock.elapsedRealtime() + 15_000;
    }

    static void preview() {
        if (instance != null) instance.showCrash(instance.getPackageName());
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
        if (pkg.equals(granted) && SystemClock.elapsedRealtime() < grantedUntil) {
            granted = null;
            session = pkg;
            Lock.log(this, pkg + ": PIN ile açıldı");
            return;
        }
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
        if (Lock.FAKE_CRASH.equals(decoy)) {
            expected = null;
            hideCover();
            Lock.log(this, locked + ": algılandı, sahte çökme uyarısı gösteriliyor");
            showCrash(locked);
            return;
        }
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
                    }
                };
                handler.postDelayed(check, 1500);
                return;
            } catch (RuntimeException e) {
                Log.w("InternetKilidi", "Yönlendirme başarısız", e);
            }
        }
        Lock.log(this, locked + ": seçilen uygulama başlatılamadı, ana ekrana dönüldü");
        performGlobalAction(GLOBAL_ACTION_HOME);
        hideCover();
    }

    /** Uygulama çökmüş gibi görünür: arka plana atılır ve uyarı penceresi gösterilir. */
    private void showCrash(String locked) {
        if (crash != null) return;
        String name = locked;
        try {
            PackageManager pm = getPackageManager();
            name = pm.getApplicationLabel(pm.getApplicationInfo(locked, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            Diag.note(this, "sahte çökme: uygulama adı bulunamadı");
        }
        float dp = getResources().getDisplayMetrics().density;
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        int surface = night ? 0xFF242428 : 0xFFFFFFFF;
        int textColor = night ? 0xFFF4F4F6 : 0xFF111114;
        int muted = night ? 0xFFA9A9B2 : 0xFF66666E;
        int buttonColor = night ? 0xFF3A3A40 : 0xFFEFEFF2;

        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0x8C000000);
        dim.setOnClickListener(v -> closeCrash());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClickable(true);
        box.setPadding((int) (24 * dp), (int) (26 * dp), (int) (24 * dp), (int) (20 * dp));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(surface);
        shape.setCornerRadius(30 * dp);
        box.setBackground(shape);

        TextView title = new TextView(this);
        title.setText(Lock.crashTitle(this).replace("{uygulama}", name));
        title.setTextColor(textColor);
        title.setTextSize(19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        box.addView(title);

        if (!Lock.crashMessage(this).isEmpty()) {
            TextView message = new TextView(this);
            message.setText(Lock.crashMessage(this).replace("{uygulama}", name));
            message.setTextColor(muted);
            message.setTextSize(15);
            message.setGravity(Gravity.CENTER);
            message.setPadding(0, (int) (10 * dp), 0, 0);
            box.addView(message);
        }

        TextView close = new TextView(this);
        close.setText(Lock.crashButton(this).replace("{uygulama}", name));
        close.setTextColor(textColor);
        close.setTextSize(16);
        close.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        close.setGravity(Gravity.CENTER);
        close.setPadding((int) (16 * dp), (int) (8 * dp), (int) (16 * dp), (int) (8 * dp));
        close.setMinHeight((int) (52 * dp));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(buttonColor);
        pill.setCornerRadius(18 * dp);
        close.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888), pill, null));
        attachHold(close, locked);
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        row.topMargin = (int) (22 * dp);
        box.addView(close, row);

        FrameLayout.LayoutParams bottom = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bottom.leftMargin = bottom.rightMargin = (int) (14 * dp);
        bottom.bottomMargin = (int) (60 * dp);
        dim.addView(box, bottom);
        box.setAlpha(0f);
        box.setTranslationY(40 * dp);
        box.animate().alpha(1f).translationY(0f).setDuration(180);

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        try {
            getSystemService(WindowManager.class).addView(dim, p);
            crash = dim;
            // Pencere takılı kalmasın
            handler.postDelayed(dismissCrash, 15_000);
        } catch (RuntimeException e) {
            Diag.note(this, "sahte çökme penceresi gösterilemedi: " + e.getClass().getSimpleName());
        }
        performGlobalAction(GLOBAL_ACTION_HOME);
    }

    /** Kısa dokunuş kapatır; ayarlanan süre kadar basılı tutmak şifre ekranını açar. */
    @SuppressLint("ClickableViewAccessibility")
    private void attachHold(View button, String locked) {
        button.setClickable(true);
        button.setOnClickListener(v -> closeCrash());
        button.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    handler.removeCallbacks(dismissCrash);
                    v.setPressed(true);
                    hold = () -> {
                        hold = null;
                        if (!Lock.hasPin(this)) return;
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        hideCrash();
                        askPin(locked);
                    };
                    handler.postDelayed(hold, Lock.holdSeconds(this) * 1000L);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (e.getX() < 0 || e.getY() < 0 || e.getX() > v.getWidth() || e.getY() > v.getHeight()) {
                        cancelHold();
                        v.setPressed(false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    v.setPressed(false);
                    // Süre dolmadan bırakıldıysa normal dokunuş
                    if (hold != null) {
                        cancelHold();
                        v.performClick();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    cancelHold();
                    handler.postDelayed(dismissCrash, 15_000);
                    return true;
                default:
                    return false;
            }
        });
    }

    private void cancelHold() {
        if (hold != null) handler.removeCallbacks(hold);
        hold = null;
    }

    private void askPin(String locked) {
        try {
            startActivity(new Intent(this, AuthActivity.class)
                    .setAction(AuthActivity.OPEN)
                    .putExtra(AuthActivity.EXTRA_PACKAGE, locked)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (RuntimeException e) {
            Diag.note(this, "şifre ekranı açılamadı: " + e);
        }
    }

    private void closeCrash() {
        hideCrash();
        performGlobalAction(GLOBAL_ACTION_HOME);
    }

    private void hideCrash() {
        handler.removeCallbacks(dismissCrash);
        cancelHold();
        if (crash == null) return;
        getSystemService(WindowManager.class).removeView(crash);
        crash = null;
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
        hideCrash();
        if (receiverOn) unregisterReceiver(screen);
        receiverOn = false;
        instance = null;
        session = null;
        getSystemService(NotificationManager.class).cancel(2);
    }
}
