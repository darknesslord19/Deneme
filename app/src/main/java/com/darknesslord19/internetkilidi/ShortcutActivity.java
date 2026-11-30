package com.darknesslord19.internetkilidi;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** Ana ekran kısayolu: ekran göstermeden seçilen uygulamayı açar. */
public class ShortcutActivity extends Activity {
    static final String EXTRA_TARGET = "hedef";

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        String target = getIntent().getStringExtra(EXTRA_TARGET);
        Intent open = target == null ? null : getPackageManager().getLaunchIntentForPackage(target);
        try {
            if (open == null) {
                fail("Kısayolun açacağı uygulama bulunamadı: " + target);
            } else {
                startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            }
        } catch (RuntimeException e) {
            fail(target + " açılamadı: " + e);
        }
        finish();
    }

    private void fail(String detail) {
        Diag.error(this, "Kısayol açılamadı", detail);
        Toast.makeText(this, "Kısayol açılamadı", Toast.LENGTH_LONG).show();
    }
}
