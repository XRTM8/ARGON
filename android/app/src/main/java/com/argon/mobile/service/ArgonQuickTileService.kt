package com.argon.mobile.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.argon.mobile.EngineHolder

class ArgonQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val currentlyEnabled = EngineHolder.uiState.value.flowEnabled
        EngineHolder.toggleFlow(!currentlyEnabled)
        updateTile(!currentlyEnabled)
    }

    private fun syncTileState() {
        val enabled = EngineHolder.uiState.value.flowEnabled
        updateTile(enabled)
    }

    private fun updateTile(enabled: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (enabled) "ARGON Flow On" else "ARGON Flow"
        tile.updateTile()
    }
}
