package com.talkdim.screenreader

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.N)
class CurtainTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (ScreenReaderService.instance != null) {
            sendBroadcast(Intent(ScreenReaderService.ACTION_TOGGLE_CURTAIN).setPackage(packageName))
            updateTileState()
        }
    }

    private fun updateTileState() {
        val active = PrefsManager.isCurtainEnabled(this)
        qsTile?.apply {
            state = when {
                ScreenReaderService.instance == null -> Tile.STATE_UNAVAILABLE
                active -> Tile.STATE_ACTIVE
                else -> Tile.STATE_INACTIVE
            }
            updateTile()
        }
    }
}
