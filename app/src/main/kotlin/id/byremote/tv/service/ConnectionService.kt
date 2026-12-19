package id.byremote.tv.service

import id.byremote.tv.controller.LogLevel
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import id.byremote.tv.ByremoteApp
import id.byremote.tv.MainActivity
import id.byremote.tv.R
import id.byremote.tv.SettingsStore
import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.Job
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ServiceIdlePolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground service `connectedDevice` (FR-SVC-001, FR-QS-001). Prasyarat tipe pada Android 14+ dipenuhi oleh izin normal
 * CHANGE_WIFI_MULTICAST_STATE dan TRANSMIT_IR yang diberikan saat instal, sehingga penolakan izin Bluetooth tidak menghalangi.
 * Kegagalan memulai foreground ditangani tanpa crash. Berhenti sendiri bila UI tidak terlihat ≥ [IDLE_STOP_MS] [Opini], KECUALI HID Bluetooth sengaja dinyalakan (lihat [ServiceIdlePolicy]).
 */
class ConnectionService : Service() {
    private var watchdog: Job? = null
    private var notifWatch: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as ByremoteApp).container
        container.log.log("svc_command", mapOf("action" to (intent?.action?.substringAfterLast('.') ?: "start"), "start_id" to startId, "redelivery" to (flags and START_FLAG_REDELIVERY != 0)))
        when (intent?.action) {
            ACTION_STOP -> { container.sessions.deactivate(); stopSelf(); return START_NOT_STICKY }
            ACTION_HID_OFF -> {
                val stopService = turnOffHid(container)
                android.widget.Toast.makeText(this, R.string.msg_hid_turned_off, android.widget.Toast.LENGTH_SHORT).show() // onStartCommand berjalan di thread utama
                if (stopService) { stopSelf(); return START_NOT_STICKY }
            }
            ACTION_VOL_UP -> press(RemoteKey.VOL_UP)
            ACTION_VOL_DOWN -> press(RemoteKey.VOL_DOWN)
            ACTION_PLAY_PAUSE -> press(RemoteKey.PLAY_PAUSE)
        }
        if (!startForegroundSafely()) { stopSelf(); return START_NOT_STICKY }
        // Tombol "Matikan HID" mengikuti hidRequested yang berubah setelah layanan hidup (resumeHid/stopHid/turnOffHid/activate).
        notifWatch?.cancel()
        notifWatch = container.scope.launch {
            var first = true
            container.sessions.hidRequestedFlow.collect {
                if (first) { first = false; return@collect } // notifikasi awal sudah dibangun oleh startForeground
                try { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification()) } catch (e: SecurityException) { container.log.log("notif_update_denied", level = LogLevel.DEBUG) }
            }
        }
        watchdog?.cancel()
        watchdog = container.scope.launch {
            var idleMs = 0L
            while (true) {
                delay(CHECK_MS)
                // Sambungan hidup (Bluetooth/Wi-Fi) tidak diputus hanya karena layar tidak terlihat: log 3-4 Des menunjukkan svc_idle_stop memutus HID yang sedang Connected setelah 5 menit.
                // HID yang dinyalakan pengguna (sakelar hidAlwaysOn) juga tidak berhenti walau belum ada tautan: iklan/pendaftaran harus tetap hidup (log 19 Des: svc_idle_stop -> UserDisconnect).
                val linkAlive = container.sessions.controller.value?.statuses()?.any { it.type != ChannelType.IR && it.connected } == true
                // Niat HID tidak bergantung pada status Bluetooth: Bluetooth mati sementara tidak menambah idle (pemulihan saat menyala: TvSessionManager.onBluetoothOn).
                val alwaysOn = SettingsStore(this@ConnectionService).load().hidAlwaysOn
                val hidWanted = ServiceIdlePolicy.hidIntended(alwaysOn, container.sessions.hidRequested)
                idleMs = ServiceIdlePolicy.nextIdleMs(idleMs, CHECK_MS, container.uiVisible, linkAlive, hidWanted)
                if (ServiceIdlePolicy.shouldStop(idleMs, hidWanted, linkAlive, container.uiVisible)) {
                    // Periksa ulang di dalam blok sinkron: UI bisa terlihat lagi atau sesi diaktifkan sejak pemeriksaan di atas.
                    if (container.sessions.deactivateIfIdle(idleMs, alwaysOn)) { container.log.log("svc_idle_stop", mapOf("idle_ms" to idleMs), LogLevel.WARN); stopSelf(); return@launch }
                    idleMs = 0L
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        (application as ByremoteApp).container.log.log("svc_destroyed", level = LogLevel.DEBUG)
        watchdog?.cancel()
        notifWatch?.cancel()
        super.onDestroy()
    }

    /**
     * Tombol notifikasi "Matikan HID": mematikan HID secara eksplisit dan menyimpan hidAlwaysOn=false supaya tidak dipulihkan otomatis.
     * Mengembalikan true bila tidak ada lagi alasan layanan hidup (UI tidak terlihat dan tidak ada tautan non-HID yang hidup).
     */
    private fun turnOffHid(container: id.byremote.tv.AppContainer): Boolean {
        val store = SettingsStore(this)
        val off = store.load().copy(hidAlwaysOn = false)
        store.save(off)
        container.settingsPatches.tryEmit(off)
        container.sessions.stopHid()
        val otherLink = container.sessions.controller.value?.statuses()?.any { it.type != ChannelType.IR && it.type != ChannelType.BT_HID && it.connected } == true
        container.log.log("hid_off_from_notification", mapOf("other_link" to otherLink))
        if (otherLink || container.uiVisible) return false
        container.sessions.deactivate()
        return true
    }

    private fun press(key: RemoteKey) {
        val container = (application as ByremoteApp).container
        container.scope.launch { container.sessions.press(key) }
    }

    private fun startForegroundSafely(): Boolean = try {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_LOW))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, buildNotification()) // tipe FGS baru ada di API 29; API 28 tidak mengenalnya
        }
        (application as ByremoteApp).container.log.log("svc_foreground", mapOf("sdk" to Build.VERSION.SDK_INT, "actions" to SettingsStore(this).load().notificationActions), LogLevel.DEBUG)
        true
    } catch (e: SecurityException) {
        (application as ByremoteApp).container.log.log("fgs_denied", mapOf("type" to e::class.simpleName))
        false
    } catch (e: IllegalStateException) { // mis. ForegroundServiceStartNotAllowedException (turunan IllegalStateException)
        (application as ByremoteApp).container.log.log("fgs_not_allowed", mapOf("type" to e::class.simpleName))
        false
    }

    private fun action(icon: Int, label: Int, action: String, code: Int): Notification.Action =
        Notification.Action.Builder(
            android.graphics.drawable.Icon.createWithResource(this, icon), getString(label), servicePending(action, code),
        ).build()

    private fun servicePending(action: String, code: Int) =
        PendingIntent.getService(this, code, Intent(this, ConnectionService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun buildNotification(): Notification =
        Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_remote)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .apply {
                // Keputusan pemilik (ADR 0006): tombol Vol±/Play mati default; "Putuskan" selalu ada.
                if (SettingsStore(this@ConnectionService).load().notificationActions) {
                    addAction(action(R.drawable.ic_action_vol_down, R.string.action_vol_down, ACTION_VOL_DOWN, 1))
                    addAction(action(R.drawable.ic_action_vol_up, R.string.action_vol_up, ACTION_VOL_UP, 2))
                    addAction(action(R.drawable.ic_action_play_pause, R.string.action_play_pause, ACTION_PLAY_PAUSE, 3))
                }
                if ((application as ByremoteApp).container.sessions.hidRequested) addAction(action(R.drawable.ic_action_disconnect, R.string.action_hid_off, ACTION_HID_OFF, 5))
                addAction(action(R.drawable.ic_action_disconnect, R.string.action_disconnect, ACTION_STOP, 4))
            }
            .build()

    companion object {
        const val ACTION_STOP = "id.byremote.tv.action.STOP"
        const val ACTION_HID_OFF = "id.byremote.tv.action.HID_OFF"
        const val ACTION_VOL_UP = "id.byremote.tv.action.VOL_UP"
        const val ACTION_VOL_DOWN = "id.byremote.tv.action.VOL_DOWN"
        const val ACTION_PLAY_PAUSE = "id.byremote.tv.action.PLAY_PAUSE"
        private const val CHANNEL_ID = "session"
        private const val NOTIFICATION_ID = 1
        private const val CHECK_MS = 30_000L
        const val IDLE_STOP_MS = ServiceIdlePolicy.IDLE_STOP_MS

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, ConnectionService::class.java))
            } catch (e: IllegalStateException) {
                (context.applicationContext as ByremoteApp).container.log.log("fgs_start_refused", mapOf("type" to e::class.simpleName))
            }
        }
    }
}
