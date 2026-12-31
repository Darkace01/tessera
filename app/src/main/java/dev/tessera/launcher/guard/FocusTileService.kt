package dev.tessera.launcher.guard

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusTileService : TileService() {
    override fun onStartListening() {
        graph.scope.launch(Dispatchers.Main) { show(graph.store.current().focus) }
    }

    override fun onClick() {
        graph.scope.launch(Dispatchers.Main) {
            val now = System.currentTimeMillis()
            val next = graph.store.updateNow { state ->
                val focus = state.focus
                state.copy(focus = if (focus.isActive(now)) focus.stop(now) else focus.start(now, Long.MAX_VALUE, focus.modeId))
            }
            show(next.focus)
        }
    }

    private fun show(focus: FocusState) {
        val tile = qsTile ?: return
        val now = System.currentTimeMillis()
        val active = focus.isActive(now)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = if (active) focus.modeAt(now).name else "Off"
        tile.updateTile()
    }
}
