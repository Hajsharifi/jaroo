package ir.jaroo.widget

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import ir.jaroo.service.ScanService

/** Quick-settings tile that starts the same foreground scan as the dashboard. */
class ScanTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "اسکن جارو"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        ScanService.start(this)
        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            updateTile()
        }
    }
}
