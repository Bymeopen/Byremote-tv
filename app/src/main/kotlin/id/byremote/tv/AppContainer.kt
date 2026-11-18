package id.byremote.tv

import android.content.Context
import androidx.room.Room
import id.byremote.tv.android.AndroidCredentialStore
import id.byremote.tv.android.HidPlatformAdapter
import id.byremote.tv.android.IrTransmitterAdapter
import id.byremote.tv.android.NsdDiscovery
import id.byremote.tv.controller.CrashFormat
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.data.AppDatabase
import id.byremote.tv.driver.bthid.BtHidManager
import id.byremote.tv.driver.bthid.HidInput
import id.byremote.tv.driver.bthid.HidState
import id.byremote.tv.driver.ir.IrSender
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Injeksi dependensi manual (ADR 0001): satu graf objek untuk seluruh proses. */
class AppContainer(val context: Context, private val appLog: AppLog) {
    val log = appLog.log
    fun flushLog() = appLog.flush()
    fun clearLog() = appLog.clear()

    /** Pengecualian tak tertangani di coroutine latar dicatat (tipe + frame, tanpa isi pesan) dan tidak mematikan proses. */
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> log.log("uncaught_in_background", CrashFormat.fields(e), LogLevel.ERROR) },
    )
    val database: AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "byremote.db").build()
    val credentials = AndroidCredentialStore()
    val discovery = NsdDiscovery(context, log)

    val hidAdapter = HidPlatformAdapter(context, context.mainExecutor, log)
    val hidManager = BtHidManager(hidAdapter, scope).also { hidAdapter.manager = it }
    val hidInput = HidInput(hidAdapter, { (hidManager.state.value as? HidState.Connected)?.address })

    val irTransmitter = IrTransmitterAdapter(context)
    val irSender = IrSender(irTransmitter)

    val sessions = TvSessionManager(this)

    init {
        // Bluetooth mati/nyala harus sampai ke mesin keadaan HID (FR-BT-002, H-09).
        context.registerReceiver(object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, intent: android.content.Intent) {
                when (intent.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, android.bluetooth.BluetoothAdapter.ERROR)) {
                    android.bluetooth.BluetoothAdapter.STATE_ON -> { log.log("bluetooth_state", mapOf("on" to true)); hidManager.onBluetoothStateChanged(true) }
                    android.bluetooth.BluetoothAdapter.STATE_OFF -> { log.log("bluetooth_state", mapOf("on" to false)); hidManager.onBluetoothStateChanged(false) }
                }
            }
        }, android.content.IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED))
    }

    private var lastTransport: String? = null

    /** Perubahan jaringan bawaan (Wi-Fi/seluler/ethernet): sebab umum "TV tidak ditemukan", jadi layak tercatat. */
    private fun watchNetwork() {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return
        try {
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(n: android.net.Network, caps: android.net.NetworkCapabilities) {
                    val t = when {
                        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
                        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
                        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
                        else -> "OTHER"
                    }
                    if (t != lastTransport) { lastTransport = t; log.log("net_changed", mapOf("transport" to t)) }
                }
                override fun onLost(n: android.net.Network) { lastTransport = null; log.log("net_lost", level = LogLevel.WARN) }
            })
        } catch (e: SecurityException) { log.log("net_watch_denied", level = LogLevel.WARN) } catch (e: RuntimeException) { log.log("net_watch_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) }
    }

    init {
        log.log("app_start", mapOf("version" to BuildConfig.VERSION_NAME, "build" to BuildConfig.GIT_ID, "sdk" to android.os.Build.VERSION.SDK_INT))
        watchNetwork()
    }

    /** Diatur MainActivity; layanan latar berhenti sendiri bila UI tidak terlihat ≥5 menit. */
    @Volatile var uiVisible: Boolean = false
}
