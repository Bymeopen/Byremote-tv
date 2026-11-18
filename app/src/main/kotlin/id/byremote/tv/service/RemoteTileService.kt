package id.byremote.tv.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import id.byremote.tv.MainActivity
import id.byremote.tv.controller.LogLevel

/** Tile Quick Settings: membuka remote TV default (FR-QS-002). */
class RemoteTileService : TileService() {
    override fun onStartListening() { diag.log("tile_listening", level = LogLevel.DEBUG) }
    override fun onStopListening() { diag.log("tile_stopped", level = LogLevel.DEBUG) }

    private val diag get() = (application as id.byremote.tv.ByremoteApp).container.log

    @Suppress("DEPRECATION") // startActivityAndCollapse(Intent) hanya dipakai di bawah API 34
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        diag.log("tile_click", level = LogLevel.DEBUG)
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
