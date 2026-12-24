package com.myvoice.app.shortcut

import android.annotation.SuppressLint
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** The Quick Settings tile that starts listening. */
class ListenTileService : TileService() {
    override fun onStartListening() {
        // Without this some phones draw the tile greyed out, as if it could not be tapped.
        qsTile?.run {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated") // The replacement only exists from Android 14.
    override fun onClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(ListenActivity.pendingIntent(this))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(ListenActivity.intent(this))
        }
    }
}
