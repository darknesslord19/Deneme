package com.darknesslord19.internetkilidi;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

/** PIN belirleme (SETUP), uygulamaya giriş (GATE) ve korunan uygulamaları geçici açma (UNLOCK). */
public class AuthActivity extends Activity {
    static final String SETUP = "kilit.SETUP";
    static final String GATE = "kilit.GATE";
    static final String UNLOCK = "kilit.UNLOCK";
    /** Uyarı ekranından gizli giriş: yalnızca istenen uygulama açılır. */
    static final String OPEN = "kilit.OPEN";
    /** Kontrol merkezi karosundan kapatma onayı. */
    static final String TILE = "kilit.TILE";
    static final String WHAT_NET = "net", WHAT_LOCK = "kilit";
    static final String EXTRA_PACKAGE = "paket";

    private String mode, first;
    private TextView title, info, dots, ok;
    private final StringBuilder pin = new StringBuilder();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_auth);
        mode = getIntent().getAction();
        title = findViewById(R.id.title);
        info = findViewById(R.id.info);
        dots = findViewById(R.id.dots);
        ok = findViewById(R.id.ok);
        int[] digits = {R.id.k0, R.id.k1, R.id.k2, R.id.k3, R.id.k4, R.id.k5, R.id.k6, R.id.k7, R.id.k8, R.id.k9};
        for (int i = 0; i < digits.length; i++) {
            final int digit = i;
            findViewById(digits[i]).setOnClickListener(v -> {
                if (pin.length() < 8) pin.append(digit);
                showDots();
            });
        }
        View erase = findViewById(R.id.erase);
        erase.setOnClickListener(v -> {
            if (pin.length() > 0) pin.setLength(pin.length() - 1);
            showDots();
        });
        erase.setOnLongClickListener(v -> {
            pin.setLength(0);
            showDots();
            return true;
        });
        if (!SETUP.equals(mode) && !Lock.hasPin(this)) {
            finish();
            return;
        }
        if (SETUP.equals(mode)) {
            title.setText("Yeni PIN belirleyin");
            info.setText("4–8 rakam. PIN'i unutursanız uygulamanın verilerini silmeniz gerekir.");
        } else {
            title.setText("PIN girin");
            info.setText(UNLOCK.equals(mode) ? "Korunan uygulamalar 1 dakika açılabilir" : "İnternet Kilidi");
        }
        ok.setOnClickListener(v -> submit());
        showDots();
        View finger = findViewById(R.id.finger);
        if (!SETUP.equals(mode) && biometricReady()) {
            finger.setVisibility(View.VISIBLE);
            finger.setOnClickListener(v -> fingerprint());
        }
    }

    private void showDots() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.max(4, pin.length()); i++) s.append(i < pin.length() ? '●' : '○');
        dots.setText(s);
        dots.setContentDescription(pin.length() + " rakam girildi");
        ok.setAlpha(pin.length() >= 4 ? 1f : 0.4f);
    }

    private void submit() {
        if (pin.length() < 4) {
            info.setText("PIN en az 4 rakam olmalı");
            return;
        }
        String value = pin.toString();
        pin.setLength(0);
        showDots();
        if (SETUP.equals(mode)) {
            if (first == null) {
                first = value;
                title.setText("PIN'i tekrar girin");
            } else if (first.equals(value)) {
                Lock.setPin(this, value);
                success();
            } else {
                first = null;
                title.setText("Yeni PIN belirleyin");
                info.setText("PIN'ler eşleşmedi, yeniden deneyin");
            }
            return;
        }
        if (Lock.checkPin(this, value)) {
            success();
        } else {
            long wait = Lock.waitMs(this);
            info.setText(wait > 0 ? "Çok fazla deneme. " + (wait + 999) / 1000 + " sn bekleyin" : "Yanlış PIN");
        }
    }

    private void success() {
        if (OPEN.equals(mode)) {
            // İnternet Kilidi'nin kendi ayarlarına giriş izni VERİLMEZ
            openTarget(getIntent().getStringExtra(EXTRA_PACKAGE));
        } else if (TILE.equals(mode)) {
            if (WHAT_NET.equals(getIntent().getStringExtra(EXTRA_PACKAGE))) {
                BlockerService.send(this, BlockerService.ACTION_STOP);
            } else {
                Lock.setEnabled(this, false);
                RedirectService.lockNow();
                RedirectService.refresh();
            }
            TileHelper.refresh(this);
            Toast.makeText(this, "Kapatıldı", Toast.LENGTH_SHORT).show();
        } else if (UNLOCK.equals(mode)) {
            Lock.unlockTemporarily();
            Toast.makeText(this, "Kilit 1 dakika açık", Toast.LENGTH_SHORT).show();
        } else {
            Lock.appAuthed = true;
        }
        setResult(RESULT_OK);
        finish();
    }

    private void openTarget(String pkg) {
        Intent open = pkg == null ? null : getPackageManager().getLaunchIntentForPackage(pkg);
        if (open == null) {
            Toast.makeText(this, "Uygulama açılamadı", Toast.LENGTH_SHORT).show();
            return;
        }
        RedirectService.grant(pkg);
        startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    @SuppressWarnings("deprecation")
    private boolean biometricReady() {
        if (Build.VERSION.SDK_INT < 29) return false;
        BiometricManager m = getSystemService(BiometricManager.class);
        return m != null && m.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS;
    }

    @TargetApi(29)
    private void fingerprint() {
        if (Build.VERSION.SDK_INT < 29) return;
        new BiometricPrompt.Builder(this)
                .setTitle("Parmak izi ile aç")
                .setNegativeButton("PIN kullan", getMainExecutor(), (d, w) -> {})
                .build()
                .authenticate(new CancellationSignal(), getMainExecutor(),
                        new BiometricPrompt.AuthenticationCallback() {
                            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                                success();
                            }
                        });
    }
}
