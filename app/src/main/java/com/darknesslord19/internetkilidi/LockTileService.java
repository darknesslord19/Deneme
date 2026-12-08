package com.darknesslord19.internetkilidi;

import android.content.Intent;
import android.service.quicksettings.TileService;

public class LockTileService extends TileService {
    @Override public void onStartListening() { update(); }

    private void update() {
        TileHelper.set(getQsTile(), Lock.enabled(this), Lock.all(this).size() + " eşleşme");
    }

    @Override public void onClick() {
        if (Lock.enabled(this)) {
            if (Lock.gate(this)) {
                TileHelper.askPin(this, AuthActivity.WHAT_LOCK);
                return;
            }
            Lock.setEnabled(this, false);
            RedirectService.lockNow();
            RedirectService.refresh();
            update();
            return;
        }
        // PIN veya erişilebilirlik izni yoksa uygulamada tamamlanır
        if (!Lock.hasPin(this) || !Lock.serviceOn(this)) {
            TileHelper.open(this, new Intent(this, MainActivity.class));
            return;
        }
        Lock.setEnabled(this, true);
        RedirectService.refresh();
        update();
    }
}
