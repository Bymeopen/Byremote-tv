package id.byremote.tv.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import id.byremote.tv.MainActivity

/** Tile Quick Settings: membuka remote TV default (FR-QS-002). */
class RemoteTileService : TileService() {
    @Suppress("DEPRECATION") // startActivityAndCollapse(Intent) hanya dipakai di bawah API 34
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
