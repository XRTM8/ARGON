package com.argon.mobile.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.argon.mobile.EngineHolder
import com.argon.mobile.ui.AppLang

class ArgonQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        EngineHolder.init(applicationContext)
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        EngineHolder.init(applicationContext)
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
        val isAr = EngineHolder.uiState.value.lang == AppLang.AR
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = when {
            enabled && isAr -> "Flow مفعّل"
            enabled -> "ARGON Flow On"
            isAr -> "مشاركة Flow"
            else -> "ARGON Flow"
        }
        tile.updateTile()
    }
}
