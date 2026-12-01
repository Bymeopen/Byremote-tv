package id.byremote.tv

import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.Dispatch
import id.byremote.tv.controller.DriverFlags
import id.byremote.tv.controller.RemoteController
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.data.TvEntity
import id.byremote.tv.driver.atv.Attempt
import id.byremote.tv.driver.atv.AtvTvDriver
import id.byremote.tv.driver.atv.CloseCause
import id.byremote.tv.driver.atv.ControlSession
import id.byremote.tv.driver.atv.LinkState
import id.byremote.tv.driver.atv.Reconnector
import id.byremote.tv.driver.bthid.HidTvDriver
import id.byremote.tv.driver.ir.FlipperIrParser
import id.byremote.tv.driver.ir.IrKeyNames
import id.byremote.tv.driver.ir.IrTvDriver
import id.byremote.tv.protocol.TvPorts
import android.os.SystemClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Mengaktifkan satu TV: membangun driver, orkestrator, dan loop reconnect Remote v2 (FR-NET-006: IP terakhir dulu,
 * lalu discovery untuk memperbarui IP). Instance orkestrator baru dibuat per TV karena kode IR berbeda tiap TV.
 */
class TvSessionManager(private val c: AppContainer) {
    private val mutableController = MutableStateFlow<RemoteController?>(null)
    val controller: StateFlow<RemoteController?> get() = mutableController
    private val mutableAtv = MutableStateFlow<AtvTvDriver?>(null)
    val atvDriver: StateFlow<AtvTvDriver?> get() = mutableAtv
    @Volatile var flags: DriverFlags = DriverFlags.STABLE
    private var loop: Job? = null
    @Volatile private var currentSession: ControlSession? = null
    private var hidDriver: HidTvDriver? = null
    @Volatile var activeTvId: Long? = null
        private set

    /** Sesi Remote v2 aktif (untuk suara push-to-talk); null bila belum terhubung. */
    val session: ControlSession? get() = currentSession

    /**
     * @param hidAddress alamat Bluetooth TV untuk saluran HID (null = tidak dipakai).
     * @param irAssetPath berkas `.ir` di aset (null = tanpa IR).
     */
    fun activate(tv: TvEntity, irAssetPath: String?, hidAddress: String?) {
        deactivate(releaseHid = false) // HID diputus/dipindah di bawah sesuai alamat baru, supaya koneksi yang sama tidak putus-sambung
        activeTvId = tv.id
        c.log.log("tv_activate", mapOf("tv" to tv.id, "paired" to (tv.certFingerprint != null), "ir" to (irAssetPath != null), "hid" to (hidAddress != null)))
        if (BuildConfig.DEBUG && tv.mdnsId == DemoTv.MDNS_ID) {
            // Mode uji: tanpa jaringan/Bluetooth/IR sungguhan.
            mutableController.value = RemoteController(c.demo.drivers.values.toList(), c.log, { flags }, clock = SystemClock::elapsedRealtime)
            return
        }
        val atv = AtvTvDriver(c.scope, c.log)
        val hid = HidTvDriver(c.hidManager, c.hidInput, c.scope)
        val ir = irAssetPath?.let(::loadIr)
        hidDriver = hid
        mutableAtv.value = atv
        mutableController.value = RemoteController(listOfNotNull(atv, hid, ir), c.log, { flags }, clock = SystemClock::elapsedRealtime)
        if (hidAddress == null) c.hidManager.disconnect()
        if (hidAddress != null) {
            c.hidManager.start()
            c.hidManager.onBluetoothStateChanged(c.hidAdapter.isBluetoothEnabled()) // tanpa ini, Bluetooth yang sudah mati dilaporkan sebagai "profil tidak tersedia"
            c.hidManager.connect(hidAddress)
        }
        if (tv.certFingerprint != null) {
            val r = Reconnector(now = SystemClock::elapsedRealtime, log = c.log, maxWaitMs = { if (c.uiVisible) UI_MAX_WAIT_MS else Long.MAX_VALUE },
                onWait = { n, ms -> mutableReconnect.value = ReconnectInfo(n, SystemClock.elapsedRealtime() + ms) })
            reconnector = r
            loop = c.scope.launch { r.run { attempt(tv, atv) } }
        }
    }

    @Volatile private var reconnector: Reconnector? = null

    /** Percobaan sambung berikutnya sekarang juga (jeda dipotong). Aman dipanggil kapan saja. */
    fun nudgeReconnect() { reconnector?.nudge() }

    /** Percobaan sambung ulang yang sedang menunggu: nomor dan kapan (elapsedRealtime) percobaan berikutnya. Null bila tersambung. */
    data class ReconnectInfo(val attempt: Int, val nextAtMs: Long)
    private val mutableReconnect = kotlinx.coroutines.flow.MutableStateFlow<ReconnectInfo?>(null)
    val reconnectInfo: kotlinx.coroutines.flow.StateFlow<ReconnectInfo?> get() = mutableReconnect

    private val freshIp = java.util.concurrent.ConcurrentHashMap<Long, String>()
    private val mutableConnecting = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** true selama satu percobaan sambung berjalan (UI menampilkan "Menyambung…" alih-alih banner terputus). */
    val connecting: kotlinx.coroutines.flow.StateFlow<Boolean> get() = mutableConnecting

    fun deactivate(releaseHid: Boolean = true) {
        mutableConnecting.value = false
        mutableReconnect.value = null
        activeTvId?.let { c.log.log("tv_deactivate", mapOf("tv" to it)) }
        loop?.cancel(); loop = null
        hidDriver?.close(); hidDriver = null
        // Tanpa ini link Bluetooth dan reconnect otomatis tetap hidup untuk TV yang sudah dilepas (perintah bisa nyasar ke TV lama).
        if (releaseHid) c.hidManager.disconnect()
        currentSession?.close()
        currentSession = null
        activeTvId = null
        mutableAtv.value = null
        mutableController.value = null
    }

    suspend fun send(command: Command): Dispatch? = controller.value?.send(command)
    suspend fun press(key: RemoteKey): Dispatch? = send(key.command())

    private fun loadIr(assetPath: String): IrTvDriver? = try {
        val text = c.context.assets.open(assetPath).bufferedReader().use { it.readText() }
        IrTvDriver(c.irSender, { c.irTransmitter.hasEmitter }, IrKeyNames.mapSignals(FlipperIrParser.parse(text).signals), c.log)
            .also { c.log.log("ir_asset_loaded", mapOf("asset" to assetPath.substringAfterLast('/'), "bytes" to text.length)) }
    } catch (e: java.io.IOException) {
        c.log.log("ir_asset_unreadable", mapOf("type" to e::class.simpleName)) // TV tetap bisa dipakai tanpa IR
        null
    }

    private suspend fun attempt(tv: TvEntity, driver: AtvTvDriver): Attempt {
        mutableConnecting.value = true
        try {
            return attemptInner(tv, driver)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Eksepsi tak terduga (mDNS, Keystore) tidak boleh mematikan loop sambung ulang selamanya.
            c.log.log("link_attempt_error", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            return Attempt.Failed(CloseCause.IO_ERROR)
        } finally { mutableConnecting.value = false }
    }

    private suspend fun attemptInner(tv: TvEntity, driver: AtvTvDriver): Attempt {
        val pin = checkNotNull(tv.certFingerprint)
        val identity = try {
            c.credentials.identityFor(tv.id)
        } catch (e: java.security.GeneralSecurityException) {
            c.log.log("keystore_failed", mapOf("type" to e::class.simpleName))
            return Attempt.Failed(CloseCause.IO_ERROR)
        }
        var state: LinkState = LinkState.Closed(CloseCause.IO_ERROR)
        var session: ControlSession? = null
        suspend fun tryOpen(host: String, port: Int) {
            session?.close() // sesi gagal sebelumnya tidak boleh bocor
            val s = ControlSession.forApp(c.scope, c.log)
            currentCoroutineContext().ensureActive() // deactivate() di tengah jalan: jangan pasang sesi baru
            session = s
            driver.attach(s); currentSession = s
            c.log.log("atv_target", mapOf("source" to (if (host == tv.lastIp) "stored" else "mdns"), "family" to (if (host.contains(':')) "v6" else "v4"), "same_subnet" to c.wifiBinding.sameSubnet(host)) + c.wifiBinding.signal(), LogLevel.INFO)
            state = s.open(host, identity, pin, port)
        }
        val knownIp = freshIp[tv.id] ?: tv.lastIp // IP terbaru dari mDNS dipakai siklus berikutnya, bukan yang basi dari saat aktivasi
        knownIp?.let { tryOpen(it, TvPorts.CONTROL) }
        if (state !is LinkState.Ready && !(state is LinkState.Closed && (state as LinkState.Closed).cause == CloseCause.IDENTITY_CHANGED)) {
            // IP lama gagal: cari ulang lewat mDNS dan perbarui IP.
            val found = withTimeoutOrNull(DISCOVERY_WAIT_MS) { c.discovery.discover().first { it.instanceName == tv.mdnsId } }
            if (found != null) {
                c.database.tvs().updateIp(tv.id, found.host)
                freshIp[tv.id] = found.host
                tryOpen(found.host, found.port)
            }
        }
        val opened = session
        c.log.log("link_attempt", mapOf("state" to state::class.simpleName, "cause" to (state as? LinkState.Closed)?.cause), if (state is LinkState.Ready) LogLevel.INFO else LogLevel.WARN)
        return when (val st = state) {
            LinkState.Ready -> { mutableReconnect.value = null; Attempt.Connected { (checkNotNull(opened).link.first { it is LinkState.Closed } as LinkState.Closed).cause } }
            is LinkState.Closed -> { opened?.close(); Attempt.Failed(st.cause) }
            else -> Attempt.Failed(CloseCause.IO_ERROR)
        }
    }

    private companion object {
        const val DISCOVERY_WAIT_MS = 5_000L
        /** Selama layar remote terlihat, jeda sambung ulang tidak lebih dari ini (bawaan sampai 30 dtk membuat pemulihan terasa lama). */
        const val UI_MAX_WAIT_MS = 4_000L
    }
}
