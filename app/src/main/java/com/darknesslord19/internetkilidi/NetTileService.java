package com.darknesslord19.internetkilidi;

import android.content.Intent;
import android.net.VpnService;
import android.service.quicksettings.TileService;

public class NetTileService extends TileService {
    @Override public void onStartListening() { update(); }

    private void update() {
        int n = Prefs.blocked(this).size();
        TileHelper.set(getQsTile(), BlockerService.running, n + " uygulama");
    }

    @Override public void onClick() {
        if (BlockerService.running) {
            if (Lock.gate(this)) {
                TileHelper.askPin(this, AuthActivity.WHAT_NET);
            } else {
                BlockerService.send(this, BlockerService.ACTION_STOP);
                TileHelper.set(getQsTile(), false, Prefs.blocked(this).size() + " uygulama");
            }
            return;
        }
        // Liste boşsa veya VPN izni yoksa uygulamada tamamlanır
        if (Prefs.blocked(this).isEmpty() || VpnService.prepare(this) != null) {
            TileHelper.open(this, new Intent(this, MainActivity.class));
            return;
        }
        BlockerService.send(this, BlockerService.ACTION_START);
        TileHelper.set(getQsTile(), true, Prefs.blocked(this).size() + " uygulama");
    }
}
