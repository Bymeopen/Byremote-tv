package id.byremote.tv

import id.byremote.tv.controller.LogLevel
import id.byremote.tv.driver.atv.TlsConnector
import id.byremote.tv.driver.vendor.LgLink
import id.byremote.tv.driver.vendor.SamsungLink
import id.byremote.tv.driver.vendor.VendorLink
import id.byremote.tv.driver.vendor.VendorOpen
import id.byremote.tv.driver.vendor.VendorTvDriver
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.Dispatch
import id.byremote.tv.controller.DriverFlags
import id.byremote.tv.controller.RemoteController
import id.byremote.tv.controller.ServiceIdlePolicy
import id.byremote.tv.service.ConnectionService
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
    /** Naik tiap deactivate: percobaan/loop lama yang baru selesai membatalkan diri tidak boleh menimpa status UI milik loop baru. */
    @Volatile private var generation = 0L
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
    /** Parameter TV non-Android yang dikontrol lewat jaringan: merek ("samsung"/"lg"), alamat, dan token/client-key tersimpan (null = belum pernah dipasangkan). */
    data class VendorParams(val brand: String, val host: String, val secret: String?, val pin: String? = null)

    // @Synchronized: watchdog layanan (thread lain) dan UI bisa memanggil activate/deactivate hampir bersamaan; tanpa ini referensi loop baru bisa tertimpa.
    /**
     * @param startHid false = saluran BT_HID tetap dipasang sebagai driver tetapi HID TIDAK dinyalakan (sakelar "HID selalu aktif" mati
     * dan aplikasi baru dibuka dari awal); dinyalakan kemudian lewat [resumeHid].
     */
    @Synchronized fun activate(tv: TvEntity, irAssetPath: String?, hidAddress: String?, vendor: VendorParams? = null, startHid: Boolean = true) {
        deactivate(releaseHid = false)
        savedHidAddress = hidAddress
        hidRequested = hidAddress != null && startHid
        val myGen = generation // HID diputus/dipindah di bawah sesuai alamat baru, supaya koneksi yang sama tidak putus-sambung
        activeTvId = tv.id
        c.log.log("tv_activate", mapOf("tv" to tv.id, "paired" to (tv.certFingerprint != null), "ir" to (irAssetPath != null), "hid" to (hidAddress != null)))
        if (tv.mdnsId == DemoTv.MDNS_ID) {
            // Mode demo (juga di rilis, untuk reviewer toko dan pengguna tanpa TV): tanpa jaringan/Bluetooth/IR sungguhan.
            c.hidManager.disconnect() // TV asli sebelumnya tidak boleh tetap tersambung/menyambung ulang di belakang demo
            c.hidManager.stop() // dan iklan/pendaftaran HID dilepas, bukan dibiarkan yatim
            mutableController.value = RemoteController(c.demo.drivers.values.toList(), c.log, { flags }, clock = SystemClock::elapsedRealtime)
            return
        }
        val atv = AtvTvDriver(c.scope, c.log)
        val hid = HidTvDriver(c.hidManager, c.hidInput, c.scope)
        val ir = irAssetPath?.let(::loadIr)
        hidDriver = hid
        mutableAtv.value = atv
        val vendorDriver = vendor?.let { VendorTvDriver(if (it.brand == "lg") LgLink.BUTTONS.keys + RemoteKey.POWER else SamsungLink.KEYS.keys) }
        vendorDriverRef = vendorDriver
        mutableController.value = RemoteController(listOfNotNull(if (usesWifiChannel(vendorDriver != null, tv.certFingerprint, hidAddress)) atv else null, vendorDriver, hid, ir), c.log, { flags }, clock = SystemClock::elapsedRealtime)
        // Entri tanpa BT_HID (atau HID tidak dinyalakan): putus DAN lepas pendaftaran/iklan, bukan hanya UserDisconnect (iklan BLE yatim tanpa layanan latar).
        if (hidAddress == null || !startHid) { c.hidManager.disconnect(); c.hidManager.stop() }
        if (hidAddress != null && startHid) {
            c.hidManager.start()
            c.hidManager.onBluetoothStateChanged(c.hidAdapter.isBluetoothEnabled()) // tanpa ini, Bluetooth yang sudah mati dilaporkan sebagai "profil tidak tersedia"
            c.hidManager.connect(hidAddress)
        }
        if (vendor != null && vendorDriver != null) {
            val r = Reconnector(now = SystemClock::elapsedRealtime, log = c.log, maxWaitMs = { if (c.uiVisible) UI_MAX_WAIT_MS else Long.MAX_VALUE },
                onWait = { n, ms -> mutableReconnect.value = ReconnectInfo(n, SystemClock.elapsedRealtime() + ms) })
            reconnector = r
            loop = c.scope.launch { try { var secret = vendor.secret; var pin = vendor.pin; r.run { attemptVendor(tv, vendorDriver, vendor.copy(secret = secret, pin = pin)) { s2, p2 -> if (s2 != null) secret = s2; if (p2 != null) pin = p2 } } } finally { if (generation == myGen) mutableReconnect.value = null } }
        } else if (tv.certFingerprint != null) {
            val r = Reconnector(now = SystemClock::elapsedRealtime, log = c.log, maxWaitMs = { if (c.uiVisible) UI_MAX_WAIT_MS else Long.MAX_VALUE },
                onWait = { n, ms -> mutableReconnect.value = ReconnectInfo(n, SystemClock.elapsedRealtime() + ms) })
            reconnector = r
            loop = c.scope.launch { try { val cause = r.run { attempt(tv, atv) }; if (cause == CloseCause.PAIRING_REJECTED && generation == myGen) mutablePairingLost.value = tv.id } finally { if (generation == myGen) mutableReconnect.value = null } }
        }
    }

    @Volatile private var reconnector: Reconnector? = null

    /** true selama HID Bluetooth sengaja dinyalakan (entri BT_HID aktif atau panduan pairing); dibaca kebijakan idle layanan latar. */
    private val mutableHidRequested = MutableStateFlow(false)
    var hidRequested: Boolean
        get() = mutableHidRequested.value
        set(v) { mutableHidRequested.value = v }
    /** Perubahan [hidRequested]: layanan latar memperbarui notifikasi (tombol "Matikan HID") mengikutinya. */
    val hidRequestedFlow: StateFlow<Boolean> get() = mutableHidRequested
    @Volatile private var savedHidAddress: String? = null

    /** Menyalakan HID untuk entri aktif tanpa mengganti layar (sakelar "HID selalu aktif" dinyalakan lagi). */
    @Synchronized fun resumeHid() {
        val address = savedHidAddress ?: return
        if (hidRequested) return
        hidRequested = true
        c.log.log("hid_resume")
        c.hidManager.start()
        c.hidManager.onBluetoothStateChanged(c.hidAdapter.isBluetoothEnabled())
        c.hidManager.connect(address)
    }

    /** Mematikan HID secara eksplisit (tombol notifikasi / sakelar); entri dan saluran lain tidak disentuh. */
    @Synchronized fun stopHid() {
        hidRequested = false
        c.log.log("hid_stopped_explicit")
        c.hidManager.stop()
    }

    /**
     * Bluetooth menyala lagi: bila HID diinginkan (sakelar menyala dan diminta) dan ada alamat entri aktif, HID dipulihkan dan layanan latar dipastikan hidup
     * (layanan tidak berhenti karena idle selama Bluetooth mati, lihat ServiceIdlePolicy.hidIntended). Pembacaan preferensi di thread latar.
     */
    fun onBluetoothOn() {
        c.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val alwaysOn = SettingsStore(c.context).load().hidAlwaysOn
            synchronized(this@TvSessionManager) {
                val address = savedHidAddress
                if (address == null || !ServiceIdlePolicy.shouldRecoverOnBluetoothOn(alwaysOn, hidRequested, true)) return@launch
                c.log.log("hid_recover_bt_on")
                c.hidManager.start()
                c.hidManager.onBluetoothStateChanged(true)
                c.hidManager.connect(address)
            }
            ConnectionService.start(c.context)
        }
    }

    /**
     * Dipanggil watchdog layanan: berhenti hanya bila SEKARANG (di bawah kunci yang sama dengan activate/deactivate) memang masih idle. Memeriksa ulang UI terlihat,
     * tautan hidup, dan niat HID sehingga UI yang baru dibuka atau sesi yang baru diaktifkan tidak ikut dibongkar oleh keputusan yang sudah basi.
     */
    @Synchronized fun deactivateIfIdle(idleMs: Long, hidAlwaysOn: Boolean): Boolean {
        val link = controller.value?.statuses()?.any { it.type != id.byremote.tv.controller.ChannelType.IR && it.connected } == true
        if (!ServiceIdlePolicy.shouldStop(idleMs, ServiceIdlePolicy.hidIntended(hidAlwaysOn, hidRequested), link, c.uiVisible)) return false
        deactivate()
        return true
    }

    /** TV yang menolak sertifikat HP berulang kali (pairing hilang); UI menawarkan pasang ulang lalu [clearPairingLost]. */
    private val mutablePairingLost = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)
    val pairingLost: kotlinx.coroutines.flow.StateFlow<Long?> get() = mutablePairingLost
    fun clearPairingLost() { mutablePairingLost.value = null }
    @Volatile private var vendorDriverRef: VendorTvDriver? = null

    /** Percobaan sambung berikutnya sekarang juga (jeda dipotong). Aman dipanggil kapan saja. */
    fun nudgeReconnect() { reconnector?.nudge() }

    /** Percobaan sambung ulang yang sedang menunggu: nomor dan kapan (elapsedRealtime) percobaan berikutnya. Null bila tersambung. */
    data class ReconnectInfo(val attempt: Int, val nextAtMs: Long)
    private val mutableReconnect = kotlinx.coroutines.flow.MutableStateFlow<ReconnectInfo?>(null)
    val reconnectInfo: kotlinx.coroutines.flow.StateFlow<ReconnectInfo?> get() = mutableReconnect

    /** Satu percobaan sambung ke TV merek lain: buka, simpan rahasia baru, lalu tunggu putus. Penolakan izin di TV dihentikan (tidak mengulang popup). */
    private suspend fun attemptVendor(tv: TvEntity, driver: VendorTvDriver, p: VendorParams, onSaved: (secret: String?, pin: String?) -> Unit): Attempt {
        val g = generation
        mutableConnecting.value = true
        try {
            val bind: (java.net.Socket) -> Unit = { s -> TlsConnector.socketBinder?.invoke(s) }
            val link: VendorLink = when (p.brand) {
                // Token hanya dikirim ke TV yang sertifikatnya sudah dipin; pin hilang (berkas rusak) = pasangkan ulang lewat izin di layar TV, bukan kirim token ke sertifikat tak dikenal.
                "samsung" -> SamsungLink(p.host, p.secret.takeIf { p.pin != null }, p.pin, prepareSocket = bind)
                "lg" -> LgLink(p.host, p.secret, p.pin, prepareSocket = bind)
                else -> return Attempt.Failed(CloseCause.PROTOCOL_ERROR)
            }
            driver.attach(link)
            c.log.log("vendor_open_start", mapOf("brand" to p.brand, "same_subnet" to c.wifiBinding.sameSubnet(p.host), "returning" to (p.secret != null)) + c.wifiBinding.signal(), LogLevel.INFO)
            val opened = withTimeoutOrNull(VENDOR_OPEN_DEADLINE_MS) { link.open() } ?: VendorOpen.Failed("batas waktu sambung") // pembatalan menutup soket (blockingCancellable)
            return when (val r = opened) {
                is VendorOpen.Ready -> {
                    val s = r.secret?.takeIf { it != p.secret }
                    val pinNew = r.fingerprint?.takeIf { p.pin == null }
                    try { s?.let { c.credentials.saveSecret(tv.id, it) }; pinNew?.let { c.credentials.saveSecret(tv.id, it, "pin") }; onSaved(s, pinNew) }
                    catch (e: java.security.GeneralSecurityException) { c.log.log("keystore_failed", mapOf("type" to e::class.simpleName)) }
                    catch (e: java.io.IOException) { c.log.log("secret_save_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) }
                    driver.markReady(); mutableReconnect.value = null
                    c.log.log("vendor_ready", mapOf("brand" to p.brand), LogLevel.INFO)
                    Attempt.Connected { link.awaitClose(); driver.markDown(); CloseCause.PEER_CLOSED }
                }
                VendorOpen.Rejected -> { driver.markDown(); c.log.log("vendor_rejected", mapOf("brand" to p.brand), LogLevel.WARN); Attempt.Failed(CloseCause.LOCAL_CLOSE) } // terminal: tidak memunculkan popup berulang
                is VendorOpen.Failed -> { driver.markDown(); c.log.log("vendor_open_failed", mapOf("brand" to p.brand), LogLevel.WARN); Attempt.Failed(CloseCause.IO_ERROR) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Kontrak sama dengan attempt() Android TV: galat tak terduga tidak boleh mematikan loop sambung ulang.
            c.log.log("vendor_attempt_error", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            driver.markDown()
            return Attempt.Failed(CloseCause.IO_ERROR)
        } finally { if (generation == g) mutableConnecting.value = false }
    }

    private val freshIp = java.util.concurrent.ConcurrentHashMap<Long, String>()
    private val mutableConnecting = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** true selama satu percobaan sambung berjalan (UI menampilkan "Menyambung…" alih-alih banner terputus). */
    val connecting: kotlinx.coroutines.flow.StateFlow<Boolean> get() = mutableConnecting

    @Synchronized fun deactivate(releaseHid: Boolean = true) {
        generation++
        mutableConnecting.value = false
        mutableReconnect.value = null
        activeTvId?.let { c.log.log("tv_deactivate", mapOf("tv" to it)) }
        loop?.cancel(); loop = null
        hidDriver?.close(); hidDriver = null
        vendorDriverRef?.detach(); vendorDriverRef = null // menutup soket TV merek lain (jangan jadi sambungan zombie)
        // Tanpa ini link Bluetooth dan reconnect otomatis tetap hidup untuk TV yang sudah dilepas (perintah bisa nyasar ke TV lama).
        // disconnect() saja hanya UserDisconnect: stop() melepas server GATT/iklan BLE dan pendaftaran HID klasik supaya tidak ada iklan yatim tanpa layanan latar.
        if (releaseHid) { hidRequested = false; c.hidManager.disconnect(); c.hidManager.stop() }
        mutableAtv.value?.detach(closeSession = false) // hentikan pengamat status; sesi ditutup di bawah
        // close() pada SSLSocket bisa menulis ke jaringan: jangan di thread utama (deactivate dipanggil dari UI dan layanan).
        currentSession?.let { s -> c.scope.launch(kotlinx.coroutines.Dispatchers.IO) { s.close() } }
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
        val g = generation
        mutableConnecting.value = true
        try {
            return attemptInner(tv, driver)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Eksepsi tak terduga (mDNS, Keystore) tidak boleh mematikan loop sambung ulang selamanya.
            c.log.log("link_attempt_error", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            return Attempt.Failed(CloseCause.IO_ERROR)
        } finally { if (generation == g) mutableConnecting.value = false }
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
            currentCoroutineContext().ensureActive() // deactivate() di tengah jalan: jangan buat/pasang sesi baru
            val s = ControlSession.forApp(c.scope, c.log)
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

    companion object {
        const val DISCOVERY_WAIT_MS = 5_000L
        /** Selama layar remote terlihat, jeda sambung ulang tidak lebih dari ini (bawaan sampai 30 dtk membuat pemulihan terasa lama). */
        const val UI_MAX_WAIT_MS = 4_000L
        /** Batas total membuka sambungan merek lain (termasuk menunggu izin di TV); melewatinya menutup soket dan dihitung gagal biasa. */
        const val VENDOR_OPEN_DEADLINE_MS = 75_000L
    }
}

/**
 * Saluran Android TV (Wi-Fi) tidak ikut pada entri yang hanya Bluetooth (belum pernah dipasangkan lewat Wi-Fi): tanpa ini
 * tombol khusus Wi-Fi menjelaskan "Belum terhubung" padahal sambungan Bluetooth hidup, bukan "Hanya lewat Wi-Fi".
 */
internal fun usesWifiChannel(isVendorTv: Boolean, certFingerprint: String?, hidAddress: String?): Boolean =
    !isVendorTv && (certFingerprint != null || hidAddress == null)
