package com.darknesslord19.internetkilidi;

import android.annotation.TargetApi;
import android.app.Activity;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

/** PIN belirleme (SETUP), uygulamaya giriş (GATE) ve korunan uygulamaları geçici açma (UNLOCK). */
public class AuthActivity extends Activity {
    static final String SETUP = "kilit.SETUP";
    static final String GATE = "kilit.GATE";
    static final String UNLOCK = "kilit.UNLOCK";

    private String mode, first;
    private TextView title, info;
    private EditText pin;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_auth);
        mode = getIntent().getAction();
        title = findViewById(R.id.title);
        info = findViewById(R.id.info);
        pin = findViewById(R.id.pin);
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
        findViewById(R.id.ok).setOnClickListener(v -> submit());
        pin.setOnEditorActionListener((v, a, e) -> {
            submit();
            return true;
        });
        Button finger = findViewById(R.id.finger);
        if (!SETUP.equals(mode) && biometricReady()) {
            finger.setVisibility(View.VISIBLE);
            finger.setOnClickListener(v -> fingerprint());
        }
    }

    private void submit() {
        String value = pin.getText().toString();
        pin.setText("");
        if (SETUP.equals(mode)) {
            if (value.length() < 4) {
                info.setText("PIN en az 4 rakam olmalı");
            } else if (first == null) {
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
        if (UNLOCK.equals(mode)) {
            Lock.unlockTemporarily();
            Toast.makeText(this, "Kilit 1 dakika açık", Toast.LENGTH_SHORT).show();
        } else {
            Lock.appAuthed = true;
        }
        setResult(RESULT_OK);
        finish();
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
