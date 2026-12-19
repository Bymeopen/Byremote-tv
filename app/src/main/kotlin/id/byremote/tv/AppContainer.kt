package id.byremote.tv

import id.byremote.tv.android.EnvSnapshot
import id.byremote.tv.driver.bthid.LoggingHidPlatform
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
import kotlinx.coroutines.launch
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
    val credentials = AndroidCredentialStore(context)
    val discovery = NsdDiscovery(context, log)

    val wifiBinding = id.byremote.tv.android.WifiBinding(context, log).also { b -> id.byremote.tv.driver.atv.TlsConnector.socketBinder = { b.bind(it) } }
    val rootAssistant = id.byremote.tv.root.RootAssistantFactory.create(log)
    val btEvents = id.byremote.tv.android.BluetoothEventLogger(context, log).also { it.start() }
    val hidAdapter = HidPlatformAdapter(context, context.mainExecutor, log)
    val btDevices = id.byremote.tv.android.BtDevices(context, log)
    val bleHid = id.byremote.tv.android.BleHidPlatform(context, context.mainExecutor, log)
    val hidSupportProbe = id.byremote.tv.android.HidSupportProbe(context, context.mainExecutor, log)
    val hidSwitch = id.byremote.tv.android.SwitchableHidPlatform(hidAdapter, bleHid)
    private val hidPlatform = LoggingHidPlatform(hidSwitch, log)
    val hidManager = BtHidManager(hidPlatform, scope, log = log).also { hidAdapter.manager = it; bleHid.manager = it }
    init { val st = SettingsStore(context).load(); hidAdapter.compat = st.btCompat; hidAdapter.subclass = st.btSubclass; hidManager.profile = hidProfileFor(st.btSubclass, st.btTransport); hidSwitch.useBle = st.btTransport == "BLE" }
    val hidInput = HidInput(hidPlatform, { (hidManager.state.value as? HidState.Connected)?.address }, log = log)

    val irTransmitter = IrTransmitterAdapter(context)
    val irSender = IrSender(irTransmitter, log = log)

    /** Hanya dipakai pada build debug (lihat TvSessionManager.activate); di release tidak pernah dijangkau. */
    val demo = DemoTv(log)

    val sessions = TvSessionManager(this)

    init {
        // Bluetooth mati/nyala harus sampai ke mesin keadaan HID (FR-BT-002, H-09).
        context.registerReceiver(object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, intent: android.content.Intent) {
                when (intent.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, android.bluetooth.BluetoothAdapter.ERROR)) {
                    android.bluetooth.BluetoothAdapter.STATE_ON -> { log.log("bluetooth_state", mapOf("on" to true)); hidManager.onBluetoothStateChanged(true); sessions.onBluetoothOn() }
                    android.bluetooth.BluetoothAdapter.STATE_OFF -> { log.log("bluetooth_state", mapOf("on" to false)); hidManager.onBluetoothStateChanged(false) }
                }
            }
        }, android.content.IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED))
    }

    /** Potret lingkungan (tanpa SSID/IP/pengenal) per kelompok: mudah disaring di layar Log (kategori Sistem/Jaringan). */
    private val envDedup = id.byremote.tv.controller.EnvDedup()

    fun logEnvironment(reason: String) {
        try {
            val groups = EnvSnapshot.groups(context)
            val changed = envDedup.changedGroups(groups)
            if (changed.isEmpty()) { log.log("sys_env_unchanged", mapOf("reason" to reason), LogLevel.DEBUG); return }
            for ((group, fields) in groups) {
                if (group !in changed) continue
                if (group == "network") log.log("net_env", fields + ("reason" to reason), LogLevel.INFO)
                else log.log("sys_env", fields + mapOf("group" to group, "reason" to reason), LogLevel.INFO)
            }
        } catch (e: RuntimeException) { log.log("sys_env_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) }
    }

    private var lastTransport: String? = null
    private var lastCaps: String? = null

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
                    if (t != lastTransport) { lastTransport = t; log.log("net_changed", mapOf("transport" to t)); if (t == "WIFI") sessions.nudgeReconnect() }
                    val sig = "${caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)}/${caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)}/${!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)}"
                    if (sig != lastCaps) {
                        lastCaps = sig
                        log.log("net_caps", mapOf("transport" to t, "validated" to caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                            "vpn" to caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN), "metered" to !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                            "down_kbps" to caps.linkDownstreamBandwidthKbps), LogLevel.DEBUG)
                    }
                }
                override fun onLinkPropertiesChanged(n: android.net.Network, lp: android.net.LinkProperties) {
                    // Hanya bentuk, tanpa alamat: keluarga IP, panjang prefiks, jumlah DNS (sebab umum discovery mDNS gagal: subnet/IPv6-only).
                    val v4 = lp.linkAddresses.firstOrNull { it.address is java.net.Inet4Address }
                    log.log("net_link", mapOf("ipv4" to (v4 != null), "prefix_v4" to v4?.prefixLength, "ipv6" to lp.linkAddresses.any { it.address is java.net.Inet6Address },
                        "dns_count" to lp.dnsServers.size), LogLevel.DEBUG)
                }
                override fun onAvailable(n: android.net.Network) { log.log("net_available", level = LogLevel.DEBUG) }
                override fun onLost(n: android.net.Network) { lastTransport = null; lastCaps = null; log.log("net_lost", level = LogLevel.WARN) }
            })
        } catch (e: SecurityException) { log.log("net_watch_denied", level = LogLevel.WARN) } catch (e: RuntimeException) { log.log("net_watch_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) }
    }

    init {
        log.log("app_start", mapOf("version" to BuildConfig.VERSION_NAME, "build" to BuildConfig.GIT_ID, "sdk" to android.os.Build.VERSION.SDK_INT))
        logEnvironment("start")
        // SharedPreferences + ActivityManager membaca disk: jangan di main thread saat start (StrictMode DiskReadViolation).
        scope.launch(Dispatchers.IO) { id.byremote.tv.android.ExitReasons.logRecent(context, log) }
        watchNetwork()
    }

    /** Perubahan Settings yang dibuat di luar ViewModel (mis. tombol "Matikan HID" di notifikasi); ViewModel menerapkannya ke state UI. */
    val settingsPatches = kotlinx.coroutines.flow.MutableSharedFlow<id.byremote.tv.controller.ui.Settings>(extraBufferCapacity = 4)

    /** Diatur MainActivity; layanan latar berhenti sendiri bila UI tidak terlihat ≥5 menit. */
    @Volatile var uiVisible: Boolean = false
}

/** Profil deskriptor HID untuk jenis perangkat dan transport (lihat [id.byremote.tv.driver.bthid.HidProfiles]). */
fun hidProfileFor(subclass: String, transport: String = "CLASSIC"): id.byremote.tv.driver.bthid.HidProfile =
    id.byremote.tv.driver.bthid.HidProfiles.forSubclass(subclass, transport)
