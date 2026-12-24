package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Batas waktu per state (§9.3 PRD) dan kebijakan reconnect (FR-BT-003). */
class HidTimings(
    val proxyBindingMs: Long = 5_000,
    val registeringMs: Long = 5_000,
    val connectingMs: Long = 15_000,
    val disconnectingMs: Long = 5_000,
    /** Backoff minimum 2 detik karena Google TV bisa me-restart aplikasi saat `Configuration.keyboard` berubah [Komunitas]. */
    val reconnectBackoffMs: List<Long> = listOf(2_000, 4_000, 8_000),
    /**
     * Setelah sekian kegagalan berturut-turut berhenti mencoba agresif (FR-BT-003). Penundaan dipilih per episode sambung ulang:
     * setelah putus dari Connected = 2, 4, 8 s lalu menyerah pada kegagalan ke-3; sambung awal oleh pengguna = percobaan langsung, lalu 2, 4 s dan menyerah pada kegagalan ke-3.
     */
    val maxConsecutiveFailures: Int = 3,
    /** Registrasi yang tidak pernah dijawab sistem (tanpa onAppStatusChanged) diulang sekian kali sebelum dinyatakan konflik. */
    val maxRegisterRetries: Int = 2,
)

/**
 * State machine HID (FR-BT-001..005). Semua input diproses serial oleh satu coroutine; status berubah hanya karena callback
 * platform, perintah pengguna, atau timeout. Setiap callback membawa token generasi; yang basi diabaikan.
 * Generasi naik pada [start], re-register, [stop], dan setiap pengikatan ulang proxy (BT mati hanya melepas proxy; generasi naik saat BT menyala lagi).
 */
class BtHidManager(
    private val platform: HidPlatform,
    private val scope: CoroutineScope,
    private val timings: HidTimings = HidTimings(),
    profile: HidProfile = HidProfile.FULL,
    private val log: DiagLog? = null,
    /** Jam monoton (ms); disuntik agar tes memakai waktu virtual. */
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    /** Profil yang dipakai pada pendaftaran berikutnya; ubah sebelum [start] (atau [stop] lalu [start]). */
    @Volatile var profile: HidProfile = profile

    private sealed interface Input {
        data class ProxyReady(val gen: Long) : Input
        data class AppStatus(val gen: Long, val registered: Boolean) : Input
        data class Link(val gen: Long, val address: String, val event: LinkEvent) : Input
        data class BluetoothEnabled(val enabled: Boolean) : Input
        data class Timeout(val seq: Long) : Input
        data class Reconnect(val seq: Long) : Input
        data class ProxyLost(val gen: Long) : Input
        data class UserConnect(val address: String) : Input
        data object UserDisconnect : Input
        data object Start : Input
        data object Stop : Input
        data object Restart : Input
    }

    private val inbox = Channel<Input>(Channel.UNLIMITED)
    private val mutableState = MutableStateFlow<HidState>(HidState.Idle)
    private val mutableNotices = MutableSharedFlow<HidNotice>(extraBufferCapacity = NOTICE_BUFFER)

    val state: StateFlow<HidState> get() = mutableState
    val notices: SharedFlow<HidNotice> get() = mutableNotices

    // Hanya disentuh dari coroutine pemroses.
    private var generation = 0L

    /** Generasi pengikatan proxy terakhir. Terpisah dari [generation] karena re-register menaikkan generasi tanpa mengikat ulang proxy. */
    private var bindGen = 0L

    /** Indeks penundaan berikutnya pada episode sambung ulang ini; direset oleh koneksi sukses atau perintah pengguna. */
    private var retryIndex = 0
    private var seq = 0L
    private var timer: Job? = null
    private var wantedAddress: String? = null
    private var consecutiveFailures = 0
    private var connectedAtMs = 0L
    private var started = false
    private var proxyHeld = false
    /** Pengikatan profil dicoba ulang SEKALI sebelum dinyatakan tidak tersedia: layanan Bluetooth bisa lambat menjawab saat pertama dipanggil. */
    private var bindRetried = false
    private var registerRetries = 0
    /** Host LE yang sedang tersambung. Periferal LE menerima beberapa sekaligus, dan host yang sudah tersambung tidak melapor ulang. */
    private val lePeers = LinkedHashSet<String>()

    init {
        scope.launch {
            for (input in inbox) {
                // Satu eksepsi tak terduga dari platform tidak boleh mematikan mesin status (UI akan membeku).
                try { process(input) } catch (e: CancellationException) { throw e } catch (e: Exception) { log?.log("hid_process_error", mapOf("error" to e.javaClass.simpleName), LogLevel.WARN) }
            }
        }
    }

    fun start() = post(Input.Start)
    fun stop() = post(Input.Stop)
    /** Daftar ulang dengan konfigurasi baru (mis. profil atau jenis perangkat berubah) sambil mempertahankan TV tujuan, sehingga sambungan dipulihkan sendiri. Tanpa efek bila belum start. */
    fun restart() = post(Input.Restart)
    fun connect(address: String) = post(Input.UserConnect(address))
    fun disconnect() = post(Input.UserDisconnect)

    // Callback dari adaptor platform:
    fun onProxyReady(generation: Long) = post(Input.ProxyReady(generation))
    fun onAppStatusChanged(generation: Long, registered: Boolean) = post(Input.AppStatus(generation, registered))
    fun onConnectionStateChanged(generation: Long, address: String, event: LinkEvent) = post(Input.Link(generation, address, event))
    fun onBluetoothStateChanged(enabled: Boolean) = post(Input.BluetoothEnabled(enabled))
    /** Layanan profil HID mati di bawah kita (mis. proses Bluetooth restart): ikat ulang. */
    fun onProxyLost(generation: Long) = post(Input.ProxyLost(generation))

    private fun post(input: Input) { inbox.trySend(input) }

    private fun emitNotice(n: HidNotice) {
        log?.log("hid_notice", mapOf("type" to n::class.simpleName), if (n is HidNotice.ReRegistered) LogLevel.INFO else LogLevel.WARN)
        mutableNotices.tryEmit(n)
    }

    /** Callback dengan token generasi/urutan basi dibuang; dicatat supaya "tidak terjadi apa-apa" bisa dijelaskan. */
    private fun stale(input: Input) { log?.log("hid_stale_ignored", mapOf("type" to input::class.simpleName), LogLevel.DEBUG) }

    private fun process(input: Input) {
        log?.log("hid_input", mapOf("type" to input::class.simpleName, "state" to state.value::class.simpleName), LogLevel.DEBUG)
        when (input) {
            Input.Start -> if (!started) { started = true; bindRetried = false; registerRetries = 0; beginBinding() } else if (isStuck()) { bindRetried = false; registerRetries = 0; beginBinding() } // start() ulang = coba lagi
            is Input.ProxyLost -> if (input.gen == bindGen && started && state.value != HidState.BluetoothOff) beginBinding()
            Input.Stop -> shutdown()
            Input.Restart -> restartSession()
            is Input.BluetoothEnabled -> onBluetooth(input.enabled)
            is Input.ProxyReady -> if (input.gen == generation) onProxyReady() else stale(input)
            is Input.AppStatus -> if (input.gen == generation) onAppStatus(input.registered) else stale(input)
            is Input.Link -> if (input.gen == generation) onLink(input.address, input.event) else stale(input)
            is Input.Timeout -> if (input.seq == seq) onTimeout() else stale(input)
            is Input.Reconnect -> if (input.seq == seq) attemptConnect() else stale(input)
            is Input.UserConnect -> onUserConnect(input.address)
            Input.UserDisconnect -> onUserDisconnect()
        }
    }

    private fun transition(next: HidState, timeoutMs: Long? = null) {
        log?.log("hid_state", mapOf("from" to mutableState.value::class.simpleName, "to" to next::class.simpleName, "timeout_ms" to timeoutMs, "generation" to generation))
        seq++
        timer?.cancel()
        timer = null
        mutableState.value = next
        if (timeoutMs != null) {
            val mine = seq
            timer = scope.launch { delay(timeoutMs); inbox.send(Input.Timeout(mine)) }
        }
    }

    private fun isStuck() = state.value == HidState.ProfileUnavailable || state.value == HidState.RegisterConflict

    private fun beginBinding() {
        if (proxyHeld) platform.release() // proxy lama harus dilepas sebelum mengikat ulang (hindari kebocoran)
        proxyHeld = true
        lePeers.clear()
        generation++
        bindGen = generation
        transition(HidState.ProxyBinding, timings.proxyBindingMs)
        platform.bindProfile(generation)
    }

    private fun beginRegistering() {
        transition(HidState.Registering, timings.registeringMs)
        platform.registerAttempt = registerRetries
        platform.register(generation, HidDescriptors.descriptor(profile))
    }

    private fun onProxyReady() {
        bindRetried = false
        if (state.value == HidState.ProxyBinding || state.value == HidState.ProfileUnavailable) beginRegistering()
    }

    private fun onAppStatus(registered: Boolean) {
        val s = state.value
        when {
            registered && (s == HidState.Registering || s == HidState.RegisterConflict) -> {
                registerRetries = 0
                transition(HidState.Registered)
                wantedAddress?.let { attemptConnect() }
                adoptLinkedPeer()
            }
            !registered && (s == HidState.Registering) -> conflict()
            !registered && (s == HidState.Registered || s is HidState.Connecting || s is HidState.Connected || s is HidState.Disconnecting) -> {
                // FR-BT-002: dilepas sistem tanpa diminta (mis. tidak di foreground / Bluetooth berkedip) → daftar ulang.
                generation++
                lePeers.clear()
                beginRegistering()
                emitNotice(HidNotice.ReRegistered)
            }
        }
    }

    /** LE: host yang sudah menyambung selagi masih mendaftar (sambungan bertahan saat server GATT dibuka ulang) tidak melapor lagi. */
    private fun adoptLinkedPeer() {
        if (platform.peerAddressStable || state.value != HidState.Registered) return
        val address = lePeers.firstOrNull() ?: return
        if (wantedAddress == null) wantedAddress = address
        connectedAtMs = clockMs()
        transition(HidState.Connected(address))
    }

    private fun conflict() {
        transition(HidState.RegisterConflict)
        emitNotice(HidNotice.RegisterConflict)
    }

    private fun attemptConnect() {
        val address = wantedAddress ?: return
        if (state.value != HidState.Registered) return
        if (!platform.peerAddressStable && address in lePeers) { // sudah tersambung: tidak perlu menunggu TV
            connectedAtMs = clockMs()
            transition(HidState.Connected(address))
            return
        }
        if (platform.peerAddressStable && isStaleLeAddress(address)) {
            // Menyambung keluar ke alamat acak LE lewat Bluetooth klasik tidak pernah berhasil (3× timeout di log); tunggu TV yang menyambung.
            log?.log("hid_connect_skipped", mapOf("reason" to "stale_le_address"), LogLevel.INFO)
            return
        }
        if (!platform.peerAddressStable) {
            // BLE (peripheral): alamat TV acak dan TV-lah yang menyambung. Log 15 Des: tiap upaya sambung dari HP timeout 15 dtk dan tidak pernah berhasil;
            // sambungan baru jadi saat TV memulai. Jangan berpura-pura "Menyambung" lalu menyerah; tetap beriklan dan tunggu TV.
            log?.log("hid_connect_skipped", mapOf("reason" to "ble_peripheral_waits_for_tv"), LogLevel.INFO)
            return
        }
        transition(HidState.Connecting(address), timings.connectingMs)
        if (!platform.connect(address)) onConnectFailed()
    }

    /** Alamat acak statis LE (dua bit teratas oktet pertama = 11). Alamat Bluetooth klasik (BR/EDR) selalu publik, jadi ini pasti sisa pairing BLE. */
    private fun isStaleLeAddress(a: String): Boolean = a.take(2).toIntOrNull(16)?.let { (it and 0xC0) == 0xC0 } == true

    private fun onConnectFailed() {
        consecutiveFailures++
        log?.log("hid_connect_failed", mapOf("failures" to consecutiveFailures, "max" to timings.maxConsecutiveFailures), LogLevel.WARN)
        transition(HidState.Registered)
        if (consecutiveFailures >= timings.maxConsecutiveFailures) {
            wantedAddress = null // berhenti agresif; koneksi dari sisi TV tetap diterima (FR-BT-003)
            emitNotice(HidNotice.ReconnectGaveUp)
        } else scheduleReconnect()
    }

    private fun scheduleReconnect() {
        val wait = timings.reconnectBackoffMs[retryIndex.coerceAtMost(timings.reconnectBackoffMs.lastIndex)]
        log?.log("hid_reconnect_wait", mapOf("ms" to wait, "index" to retryIndex, "failures" to consecutiveFailures))
        retryIndex++
        val mine = seq
        timer = scope.launch { delay(wait); inbox.send(Input.Reconnect(mine)) }
    }

    private fun onLink(address: String, event: LinkEvent) {
        val s = state.value
        if (!platform.peerAddressStable) { if (event == LinkEvent.CONNECTED) lePeers += address else lePeers -= address }
        when (event) {
            // Ada TV tujuan: sambungan masuk dari perangkat lain (laptop, mobil, headset yang pernah dipasangkan) ditolak, bukan dijadikan TV.
            LinkEvent.CONNECTED -> if (platform.peerAddressStable && wantedAddress?.let { w -> isStaleLeAddress(w) && !address.equals(w, ignoreCase = true) } == true) {
                // Log 16 Des (build 99): alamat tersimpan FF:DD:4D… adalah alamat ACAK LE (sisa pairing BLE), tidak mungkin alamat Bluetooth klasik. TV sebenarnya
                // (44:A9:72…, terpasang) menyambung sendiri tetapi ditolak 4× sebagai "peer asing". Alamat acak yang kedaluwarsa diganti peer yang menyambung.
                log?.log("hid_peer_adopted", mapOf("reason" to "stale_le_address"), LogLevel.INFO)
                wantedAddress = address
                connectedAtMs = clockMs(); retryIndex = 0
                if (s is HidState.Connecting || s == HidState.Registered) transition(HidState.Connected(address))
            } else if (platform.peerAddressStable && wantedAddress != null && !address.equals(wantedAddress, ignoreCase = true)) {
                log?.log("hid_foreign_peer_rejected", level = LogLevel.WARN)
                platform.disconnect(address)
            } else if (s is HidState.Connecting || s == HidState.Registered) {
                // Kegagalan BELUM direset di sini: TV bisa menerima lalu langsung memutus (uji nyata: 8-46 ms, berulang tiap 2 dtk,
                // 142 kali). Direset hanya bila sambungan bertahan [UNSTABLE_MS] (lihat DISCONNECTED).
                connectedAtMs = clockMs()
                retryIndex = 0
                if (wantedAddress == null) wantedAddress = address // TV tersimpan: putus berikutnya memicu reconnect (FR-BT-003)
                transition(HidState.Connected(address))
            }
            LinkEvent.DISCONNECTED -> when {
                s is HidState.Connected && s.address == address && lePeers.isNotEmpty() -> {
                    connectedAtMs = clockMs()
                    transition(HidState.Connected(lePeers.first()))
                }
                s is HidState.Connected && s.address == address -> {
                    val lived = clockMs() - connectedAtMs
                    if (lived >= UNSTABLE_MS) {
                        consecutiveFailures = 0
                        transition(HidState.Registered)
                        if (wantedAddress != null) scheduleReconnect()
                    } else {
                        // Putus segera setelah tersambung = TV menolak, bukan gangguan sesaat: hitung sebagai kegagalan supaya berhenti.
                        log?.log("hid_dropped_immediately", mapOf("lived_ms" to lived), LogLevel.WARN)
                        onConnectFailed()
                    }
                }
                s is HidState.Connecting && s.address == address -> onConnectFailed()
                s is HidState.Disconnecting && s.address == address -> {
                    transition(HidState.Registered)
                    if (wantedAddress != null) attemptConnect() // pergantian TV: sambungkan tujuan baru
                }
            }
        }
    }

    private fun onUserConnect(address: String) {
        wantedAddress = address
        consecutiveFailures = 0
        retryIndex = 0
        when (val s = state.value) {
            HidState.Registered -> attemptConnect()
            is HidState.Connecting -> if (s.address != address) beginDisconnect(s.address)
            is HidState.Connected -> if (s.address != address) beginDisconnect(s.address)
            else -> Unit // dilanjutkan otomatis saat REGISTERED (onAppStatus / transisi dari Disconnecting)
        }
    }

    private fun onUserDisconnect() {
        wantedAddress = null
        consecutiveFailures = 0
        retryIndex = 0
        when (val s = state.value) {
            is HidState.Connected -> beginDisconnect(s.address)
            is HidState.Connecting -> beginDisconnect(s.address)
            else -> Unit
        }
    }

    private fun beginDisconnect(address: String) {
        transition(HidState.Disconnecting(address), timings.disconnectingMs)
        platform.disconnect(address)
    }

    private fun onTimeout() {
        log?.log("hid_timeout", mapOf("state" to state.value::class.simpleName), LogLevel.WARN)
        when (state.value) {
            HidState.ProxyBinding -> {
                if (!bindRetried) {
                    bindRetried = true
                    log?.log("hid_bind_retry", level = LogLevel.WARN)
                    beginBinding() // melepas proxy lama dulu, lalu mengikat ulang
                } else {
                    bindRetried = false
                    transition(HidState.ProfileUnavailable)
                    emitNotice(HidNotice.ProfileUnavailable)
                }
            }
            HidState.Registering -> {
                // Log 19 Des (Android 17): registerApp diterima tetapi onAppStatusChanged tidak pernah datang, jadi tidak ada rekaman SDP HID (0x1124)
                // dan host melihat HP ini hanya sebagai ponsel. Ulangi: lepas registrasi, daftar lagi (QoS dibuang dari percobaan ke-2), lalu ikat ulang proxy.
                if (registerRetries < timings.maxRegisterRetries) {
                    registerRetries++
                    log?.log("hid_register_retry", mapOf("attempt" to registerRetries, "max" to timings.maxRegisterRetries), LogLevel.WARN)
                    platform.unregister()
                    if (registerRetries >= timings.maxRegisterRetries) beginBinding() else { generation++; beginRegistering() }
                } else { registerRetries = 0; conflict() }
            }
            is HidState.Connecting -> onConnectFailed()
            is HidState.Disconnecting -> {
                platform.unregister() // paksa lepas; beginBinding() juga melepas proxy lama sebelum mengikat ulang
                beginBinding()
            }
            else -> Unit
        }
    }

    private fun onBluetooth(enabled: Boolean) {
        if (!enabled) {
            if (!started) return
            platform.release()
            proxyHeld = false
            lePeers.clear()
            transition(HidState.BluetoothOff)
        } else if (started && (state.value == HidState.BluetoothOff || isStuck())) { bindRetried = false; beginBinding() }
    }

    private fun restartSession() {
        if (!started) return
        val keep = wantedAddress
        shutdown()
        wantedAddress = keep
        started = true
        bindRetried = false
        beginBinding()
    }

    private fun shutdown() {
        started = false
        generation++
        wantedAddress = null
        consecutiveFailures = 0
        platform.unregister()
        platform.release()
        proxyHeld = false
        lePeers.clear()
        transition(HidState.Idle)
    }

    companion object {
        /** Sambungan yang bertahan lebih singkat dari ini dihitung gagal. */
        const val UNSTABLE_MS = 3_000L

        private const val NOTICE_BUFFER = 16
    }
}
