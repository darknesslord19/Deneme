package com.darknesslord19.internetkilidi;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

final class TileHelper {
    /** Karoyu panel açıkken yeniden çizdirir. */
    static void refresh(Context c) {
        TileService.requestListeningState(c, new ComponentName(c, NetTileService.class));
        TileService.requestListeningState(c, new ComponentName(c, LockTileService.class));
    }

    static void set(Tile tile, boolean on, String subtitle) {
        if (tile == null) return;
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) tile.setSubtitle(subtitle);
        tile.updateTile();
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    static void open(TileService s, Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            s.startActivityAndCollapse(PendingIntent.getActivity(s, intent.hashCode(), intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            s.startActivityAndCollapse(intent);
        }
    }

    static void askPin(TileService s, String what) {
        open(s, new Intent(s, AuthActivity.class).setAction(AuthActivity.TILE)
                .putExtra(AuthActivity.EXTRA_PACKAGE, what));
    }
}
