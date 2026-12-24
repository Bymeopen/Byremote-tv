package id.byremote.tv.ui

import android.Manifest
import id.byremote.tv.android.EnvSnapshot
import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.byremote.tv.AppContainer
import id.byremote.tv.ByremoteApp
import id.byremote.tv.R
import id.byremote.tv.SettingsStore
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.SttPolicy
import id.byremote.tv.controller.TypeFeedback
import id.byremote.tv.controller.TypeOutcome
import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.ServiceIdlePolicy
import id.byremote.tv.controller.SystemReport
import id.byremote.tv.BuildConfig
import id.byremote.tv.DemoTv
import id.byremote.tv.controller.SystemInfo
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.DriverFlags
import id.byremote.tv.controller.ForgetTv
import id.byremote.tv.controller.MouseMove
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.TvStore
import id.byremote.tv.controller.powerOnCommand
import id.byremote.tv.controller.ui.AppShortcut
import id.byremote.tv.controller.ui.BtDeviceItem
import id.byremote.tv.controller.ui.BtPickError
import id.byremote.tv.controller.ui.BtPicker
import id.byremote.tv.controller.ui.BtPeerIdentity
import id.byremote.tv.controller.ui.BtEntryPolicy
import id.byremote.tv.controller.ui.BtDeviceKinds
import id.byremote.tv.controller.ui.RemotePeer
import id.byremote.tv.controller.ui.BtPickerUi
import id.byremote.tv.controller.ui.DiscoveryPermissions
import id.byremote.tv.controller.ui.TvKind
import id.byremote.tv.controller.ui.OnboardingStep
import id.byremote.tv.controller.ui.OnboardingModel
import id.byremote.tv.controller.ui.AppShortcuts
import id.byremote.tv.controller.ui.ForgetFlow
import id.byremote.tv.controller.ui.PairingRecovery
import id.byremote.tv.controller.ui.SessionRecovery
import id.byremote.tv.controller.ui.ShortcutError
import id.byremote.tv.controller.ui.FixAction
import id.byremote.tv.controller.ui.HealthChecks
import id.byremote.tv.controller.ui.HealthInputs
import id.byremote.tv.controller.ui.HealthRow
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.PairingCodeModel
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.TvKindCard
import id.byremote.tv.controller.ui.VolumeLevel
import id.byremote.tv.data.ChannelEntity
import id.byremote.tv.data.RoomEntity
import id.byremote.tv.data.TvEntity
import id.byremote.tv.driver.atv.AtvKeyMap
import id.byremote.tv.driver.atv.DiscoveredTv
import id.byremote.tv.driver.atv.DiscoveryResults
import id.byremote.tv.driver.atv.LinkState
import id.byremote.tv.driver.atv.PairingOutcome
import id.byremote.tv.driver.bthid.HidKeyboardText
import id.byremote.tv.driver.bthid.HidState
import id.byremote.tv.driver.ir.SendResult
import id.byremote.tv.driver.atv.TvPresence
import id.byremote.tv.driver.atv.PairingSession
import id.byremote.tv.driver.atv.ProbeResult
import id.byremote.tv.driver.atv.RemoteServiceProbe
import id.byremote.tv.driver.atv.TcpProbe
import id.byremote.tv.driver.atv.VoiceSession
import id.byremote.tv.driver.atv.VoiceStart
import id.byremote.tv.driver.ir.CodeTrialWizard
import id.byremote.tv.driver.ir.FlipperIrParser
import id.byremote.tv.driver.ir.IrCandidates
import id.byremote.tv.protocol.PairingFailure
import id.byremote.tv.protocol.RemoteEvent
import id.byremote.tv.protocol.TvPorts
import id.byremote.tv.service.ConnectionService
import id.byremote.tv.ui.screens.FoundTv
import id.byremote.tv.ui.screens.HidProblem
import id.byremote.tv.ui.screens.IrWizardUi
import id.byremote.tv.ui.screens.AcPhase
import id.byremote.tv.ui.screens.AcUi
import id.byremote.tv.ui.screens.PickerRoom
import id.byremote.tv.ui.screens.PickerTv
import id.byremote.tv.ui.screens.ProbeUi
import id.byremote.tv.ui.screens.RemoteActions
import id.byremote.tv.ui.screens.reasonRes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Seluruh keadaan dan aksi UI. Layar sendiri stateless; ViewModel inilah yang menyambung ke orkestrator, driver, Room, dan sistem. */
class AppViewModel(application: Application) : AndroidViewModel(application), RemoteActions, id.byremote.tv.ui.screens.InputActions {
    private val container: AppContainer get() = (getApplication<ByremoteApp>()).container
    private val ctx get() = getApplication<ByremoteApp>()
    private val store = SettingsStore(application)

    private val mutableSettings = MutableStateFlow(store.load())
    val settings: StateFlow<Settings> = mutableSettings.asStateFlow()
    private val mutableFlags = MutableStateFlow(store.loadFlags())
    val flags: StateFlow<DriverFlags> = mutableFlags.asStateFlow()

    private val mutableStack = MutableStateFlow<List<Screen>>(listOf(Screen.Remote))
    val stack: StateFlow<List<Screen>> = mutableStack.asStateFlow()
    val screen: Screen get() = mutableStack.value.last()

    private val mutableNav = MutableStateFlow(mutableSettings.value.defaultNav)
    val nav: StateFlow<NavMode> = mutableNav.asStateFlow()

    private val mutableEvents = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<UiEvent> = mutableEvents

    private val mutableRemoteUi = MutableStateFlow<RemoteUiState?>(null)
    val remoteUi: StateFlow<RemoteUiState?> = mutableRemoteUi.asStateFlow()
    private val mutableTvName = MutableStateFlow("")
    val tvName: StateFlow<String> = mutableTvName.asStateFlow()
    private val mutableImeTick = MutableStateFlow(0)
    val imeRequestTick: StateFlow<Int> = mutableImeTick.asStateFlow()
    private val mutableFieldRequested = MutableStateFlow(false)
    val networkFieldRequested: StateFlow<Boolean> = mutableFieldRequested.asStateFlow()
    private val mutableMicDisclosure = MutableStateFlow(false)
    /** True: tampilkan penjelasan mikrofon sebelum dialog izin sistem (Android best practice: jelaskan sebelum meminta). */
    val micDisclosure: StateFlow<Boolean> = mutableMicDisclosure.asStateFlow()
    fun confirmMicDisclosure() { store.setMicDisclosed(); mutableMicDisclosure.value = false; mutableEvents.tryEmit(UiEvent.RequestPermission(Manifest.permission.RECORD_AUDIO)) }
    fun dismissMicDisclosure() { mutableMicDisclosure.value = false }
    private val mutableIdentityChanged = MutableStateFlow<TvEntity?>(null)
    val identityChanged: StateFlow<TvEntity?> = mutableIdentityChanged.asStateFlow()
    private val mutablePairingLost = MutableStateFlow<TvEntity?>(null)
    val pairingLost: StateFlow<TvEntity?> = mutablePairingLost.asStateFlow()
    private val mutableHasTv = MutableStateFlow<Boolean?>(null)
    val hasTv: StateFlow<Boolean?> = mutableHasTv.asStateFlow()

    private var activeTv: TvEntity? = null
    private var holdJob: Job? = null
    private var suppressNextPress = false

    // Harus dideklarasikan SEBELUM blok init di bawah: init meluncurkan restoreLastTv() di Main.immediate yang langsung memakainya (crash NPE di log 15 Des).
    private val statePrefs by lazy { ctx.getSharedPreferences("byremote_state", android.content.Context.MODE_PRIVATE) }

    init {
        container.sessions.flags = mutableFlags.value
        viewModelScope.launch { container.settingsPatches.collect { mutableSettings.value = it } } // mis. "Matikan HID" dari notifikasi
        container.log.minLevel = if (mutableSettings.value.verboseLog) LogLevel.DEBUG else LogLevel.INFO
        // Status kontrol diturunkan dari kesehatan driver; polling ringan lebih sederhana daripada menggabung banyak StateFlow.
        flow { while (true) { emit(snapshot()); delay(UI_POLL_MS) } }.distinctUntilChanged().onEach { mutableRemoteUi.value = it }.launchIn(viewModelScope)
        startBtAutoEntry()
        viewModelScope.launch {
            splitMixedTvsOnce()
            restoreLastTv()
        }
        viewModelScope.launch {
            container.sessions.pairingLost.collect { id ->
                if (id != null) {
                    container.sessions.clearPairingLost()
                    val tv = activeTv?.takeIf { it.id == id } ?: container.database.tvs().get(id)
                    container.log.log("pairing_lost_prompt", mapOf("tv" to id), LogLevel.WARN)
                    mutablePairingLost.value = tv
                }
            }
        }
    }

    private fun snapshot(): RemoteUiState? {
        val controller = container.sessions.controller.value ?: return null
        val session = container.sessions.session
        val remote = session?.remote?.value
        val volume = remote?.volume?.let { VolumeLevel(it.level, it.max, it.muted) }
        val statuses = controller.statuses()
        return RemoteUiState.from(statuses, controller.activeChannel(Cap.NAV), volume, remote?.currentApp?.takeIf { it.isNotEmpty() }, connecting = container.sessions.connecting.value,
            reconnectAttempt = container.sessions.reconnectInfo.value?.attempt ?: 0, retryAtElapsedMs = container.sessions.reconnectInfo.value?.nextAtMs, phoneOnWifi = container.wifiBinding.hasWifi(), bleTransport = mutableSettings.value.btTransport == "BLE")
    }

    /** Sekali per pemasangan: TV lama yang memuat Wi-Fi dan Bluetooth bersamaan dipisah menjadi dua entri (lihat [id.byremote.tv.data.MixedTvSplitter]). */
    private suspend fun splitMixedTvsOnce() {
        val done = withContext(Dispatchers.IO) { statePrefs.getBoolean("mixed_tv_split_done", false) }
        if (done) return
        val n = runCatching { id.byremote.tv.data.MixedTvSplitter(container.database).split(ctx.getString(R.string.chip_bluetooth)) }.getOrElse { -1 }
        container.log.log("tv_split_mixed", mapOf("count" to n), if (n < 0) LogLevel.WARN else LogLevel.INFO)
        if (n >= 0) withContext(Dispatchers.IO) { statePrefs.edit().putBoolean("mixed_tv_split_done", true).apply() }
    }

    private suspend fun restoreLastTv() {
        // TV yang terakhir DIBUKA, bukan yang waktu pakainya paling baru: "Pindah ke atas" dan impor mengubah lastUsedAt tetapi tidak boleh mengganti TV yang tersambung saat aplikasi dimulai.
        val lastId = withContext(Dispatchers.IO) { statePrefs.getLong("last_tv", -1L) } // SharedPreferences pertama kali membaca disk: jangan di main thread (StrictMode DiskReadViolation di log)
        val tv = (if (lastId >= 0) container.database.tvs().get(lastId) else null) ?: container.database.tvs().mostRecentlyUsed()
        mutableHasTv.value = tv != null
        if (tv == null) { mutableStack.value = listOf(Screen.Kind); return }
        // Mulai dingin: HID dipulihkan hanya bila sakelar "HID selalu aktif" menyala (mati = pengguna sudah mematikannya eksplisit).
        activate(tv)
    }

    // ---------------- navigasi ----------------
    fun go(s: Screen) { if (mutableStack.value.last() == s) return; if (mutableStack.value.last() == Screen.AcRemote) acScanJob?.cancel(); if (s != Screen.BluetoothGuide) btAttachTvId = null; container.log.log("screen_open", mapOf("screen" to s::class.simpleName)); mutableStack.value = mutableStack.value + s }
    fun goBack(): Boolean {
        val st = mutableStack.value
        if (st.size <= 1) return false
        if (screen == Screen.Discovery) stopDiscovery()
        if (screen == Screen.Pairing) cancelPairing()
        if (screen == Screen.VendorPair) vendorPairCancel() // juga untuk Kembali lewat gestur sistem: sambungan yang menunggu izin tidak boleh jalan terus
        if (screen == Screen.BluetoothGuide) btAttachTvId = null
        if (screen == Screen.AcRemote) acScanJob?.cancel() // pindai IR tidak boleh berlanjut di latar belakang
        container.log.log("screen_back", mapOf("from" to screen::class.simpleName, "to" to st[st.size - 2]::class.simpleName), LogLevel.DEBUG)
        mutableStack.value = st.dropLast(1)
        return true
    }
    private fun resetTo(s: Screen) { mutableStack.value = listOf(s) }
    /** Pesan dengan tombol aksi (mis. "Coba lagi"). */
    private fun messageWithAction(@androidx.annotation.StringRes res: Int, @androidx.annotation.StringRes actionRes: Int, action: () -> Unit) {
        container.log.log("ui_message", mapOf("res" to (try { container.context.resources.getResourceEntryName(res) } catch (_: android.content.res.Resources.NotFoundException) { "?" }), "action" to true), LogLevel.DEBUG)
        mutableEvents.tryEmit(UiEvent.Message(res, emptyList(), actionRes, action))
    }

    private fun message(@androidx.annotation.StringRes res: Int, vararg args: Any) {
        // Hanya nama sumber daya (mis. msg_send_failed), bukan teks tampilan yang bisa memuat nama TV atau karakter ketikan.
        container.log.log("ui_message", mapOf("res" to (try { container.context.resources.getResourceEntryName(res) } catch (_: android.content.res.Resources.NotFoundException) { "?" })), LogLevel.DEBUG)
        mutableEvents.tryEmit(UiEvent.Message(res, args.toList()))
    }

    // ---------------- pengaturan ----------------
    private var autoBleFallbackDone = false

    /**
     * Log 19 Des (POCO F4 GT, Android 17): HID klasik tidak pernah dijawab sistem meski diulang 3 kali. HP yang dipakai sebagai remote uji tidak boleh
     * buntu: sekali per proses, transport dialihkan ke BLE (HID-over-GATT, tidak memakai profil HID Device) dan pengguna diberi tahu.
     */
    private fun autoBleFallback() {
        val s = mutableSettings.value
        if (autoBleFallbackDone || s.btTransport == "BLE") return
        autoBleFallbackDone = true
        container.log.log("bt_auto_fallback_ble", mapOf("reason" to "register_unanswered"), LogLevel.WARN)
        message(R.string.bt_auto_ble)
        updateSettings(s.copy(btTransport = "BLE"))
    }

    fun updateSettings(s: Settings) {
        val changed = s.changedFrom(mutableSettings.value)
        if (changed.isNotEmpty()) container.log.log("settings_changed", mapOf("names" to changed.joinToString(",")))
        if ("hidAlwaysOn" in changed && s.hidAlwaysOn) container.sessions.resumeHid() // dinyalakan lagi: HID entri aktif hidup kembali tanpa pindah layar
        if ("btCompat" in changed || "btSubclass" in changed || "btTransport" in changed) {
            val newProfile = id.byremote.tv.hidProfileFor(s.btSubclass, s.btTransport)
            // Report Map berubah sementara HID sudah dipakai: host menyimpan cache GATT dari pemasangan lama.
            if (newProfile != container.hidManager.profile && container.hidManager.state.value != HidState.Idle) message(R.string.msg_hid_profile_changed)
            container.hidAdapter.compat = s.btCompat; container.hidAdapter.subclass = s.btSubclass; container.hidManager.profile = id.byremote.tv.hidProfileFor(s.btSubclass, s.btTransport)
            // Daftar ulang hanya bila Bluetooth HID sedang dipakai; jangan menyalakan HID (atau memutus TV) bila pengguna tidak memakainya.
            container.hidSwitch.useBle = s.btTransport == "BLE" // juga saat manager Idle: berlaku pada bind berikutnya (Switchable mengunci pilihan saat bind)
            // Pengaturan baru belum tersimpan di sini: periksa izin terhadap transport yang BARU, dan jangan mendaftar ulang tanpa izin.
            val permissionNeeded = if ("btTransport" in changed && s.btTransport == "BLE") missingBluetoothPermission(s.btTransport) else null
            permissionNeeded?.let { mutableEvents.tryEmit(UiEvent.RequestPermission(it)) }
            if (permissionNeeded == null && container.hidManager.state.value != HidState.Idle) { container.hidManager.restart(); container.hidManager.onBluetoothStateChanged(container.hidAdapter.isBluetoothEnabled()) } } // daftar ulang dengan konfigurasi baru
        container.log.minLevel = if (s.verboseLog) LogLevel.DEBUG else LogLevel.INFO
        val navDefaultChanged = s.defaultNav != mutableSettings.value.defaultNav // pilihan sementara di Remote hanya diganti bila default-nya diubah
        mutableSettings.value = s; store.save(s)
        if (navDefaultChanged) mutableNav.value = s.defaultNav
    }

    /** Sakelar "HID Bluetooth selalu aktif" di Pengaturan Bluetooth. */
    fun setHidAlwaysOn(on: Boolean) = updateSettings(mutableSettings.value.copy(hidAlwaysOn = on))

    /** Matikan HID Bluetooth sekarang juga dan jangan dipulihkan otomatis (sakelar menjadi mati). */
    fun turnOffHid() { container.sessions.stopHid(); updateSettings(mutableSettings.value.copy(hidAlwaysOn = false)) }

    fun setChannelEnabled(type: ChannelType, enabled: Boolean) = updateFlags(mutableFlags.value.withChannel(type, enabled))
    private fun updateFlags(f: DriverFlags) { container.log.log("flags_changed", mapOf("channels" to f.enabledChannels.size, "experimental" to f.experimental.size)); mutableFlags.value = f; store.saveFlags(f); container.sessions.flags = f }
    fun forgetAll() = viewModelScope.launch {
        val db = container.database
        val rooms = db.rooms().all()
        container.sessions.deactivate()
        for (room in rooms) for (tv in db.tvs().byRoom(room.id)) forgetSafely(tv.id)
        activeTv = null; mutableTvName.value = ""; mutableHasTv.value = false
        resetTo(Screen.Kind)
    }

    // ---------------- TV aktif ----------------
    // ---- TV Samsung/LG (kontrol jaringan, percobaan)
    private val mutableVendorPair = MutableStateFlow(id.byremote.tv.controller.ui.VendorPairUi())
    val vendorPair: StateFlow<id.byremote.tv.controller.ui.VendorPairUi> = mutableVendorPair.asStateFlow()
    private var vendorPairJob: Job? = null

    /** Membuka sambungan ke TV di [hostRaw], menunggu izin di layar TV, lalu menyimpan TV dan membuka Remote. [brand]: "samsung" atau "lg". */
    fun vendorPair(brand: String, hostRaw: String) {
        val host = hostRaw.trim()
        if (!id.byremote.tv.protocol.LanAddress.isLan(host)) { mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi(error = id.byremote.tv.controller.ui.VendorPairError.BAD_ADDRESS); return }
        vendorPairJob?.cancel()
        mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi(busy = true)
        container.log.log("vendor_pair_start", mapOf("brand" to brand))
        vendorPairJob = viewModelScope.launch {
            val bind: (java.net.Socket) -> Unit = { s -> id.byremote.tv.driver.atv.TlsConnector.socketBinder?.invoke(s) }
            val link = if (brand == "lg") id.byremote.tv.driver.vendor.LgLink(host, null, prepareSocket = bind) else id.byremote.tv.driver.vendor.SamsungLink(host, null, prepareSocket = bind)
            try {
                val opened = withTimeoutOrNull(id.byremote.tv.TvSessionManager.VENDOR_OPEN_DEADLINE_MS) { link.open() } ?: id.byremote.tv.driver.vendor.VendorOpen.Failed("batas waktu sambung")
                when (val r = opened) {
                    is id.byremote.tv.driver.vendor.VendorOpen.Ready -> {
                        val label = ctx.getString(if (brand == "lg") R.string.vendor_name_lg else R.string.vendor_name_samsung)
                        val tvId = saveVendorTv(brand, host, label)
                        r.fingerprint?.let { try { container.credentials.saveSecret(tvId, it, "pin") } catch (e: java.security.GeneralSecurityException) { container.log.log("keystore_failed", mapOf("type" to e::class.simpleName)) } catch (e: java.io.IOException) { container.log.log("secret_save_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) } }
                        r.secret?.let { try { container.credentials.saveSecret(tvId, it) } catch (e: java.security.GeneralSecurityException) { container.log.log("keystore_failed", mapOf("type" to e::class.simpleName)) } catch (e: java.io.IOException) { container.log.log("secret_save_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) } }
                        container.log.log("vendor_pair_done", mapOf("brand" to brand, "returning" to (r.secret != null)))
                        pendingTvId = tvId
                        mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi()
                        finishOnboarding()
                    }
                    id.byremote.tv.driver.vendor.VendorOpen.Rejected -> mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi(error = id.byremote.tv.controller.ui.VendorPairError.REJECTED)
                    is id.byremote.tv.driver.vendor.VendorOpen.Failed -> { container.log.log("vendor_pair_failed", mapOf("brand" to brand), LogLevel.WARN); mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi(error = id.byremote.tv.controller.ui.VendorPairError.FAILED) }
                }
            } finally { withContext(NonCancellable + Dispatchers.IO) { link.close() } } // close menulis ke soket: jangan di thread utama
        }
    }

    /** Menyimpan TV Samsung/LG yang baru dipasangkan; mengembalikan id entrinya. */
    internal suspend fun saveVendorTv(brand: String, host: String, label: String): Long {
        val db = container.database
        val config = "brand=$brand;host=$host"
        // Merek dan alamat sama = TV yang sama: pakai entri lama (nama dan ruangnya tetap).
        val existing = db.rooms().all().flatMap { db.tvs().byRoom(it.id) }
            .firstOrNull { tv -> db.channels().forTv(tv.id).any { it.type == ChannelType.VENDOR_LAN.name && it.config == config } }
        val tvId = existing?.id ?: db.tvs().insert(TvEntity(roomId = defaultRoomId(), name = label, brand = label, os = if (brand == "lg") "webOS" else "Tizen", lastIp = host, macWifi = null, macLan = null, mdnsId = null, certFingerprint = null))
        db.channels().upsert(ChannelEntity(tvId, ChannelType.VENDOR_LAN.name, 0, true, null, 0, config))
        return tvId
    }

    // ---- pindai jaringan: mengenali TV (Android/Samsung/LG, dan merek yang belum didukung) tanpa mengetik IP
    private val mutableScan = MutableStateFlow(id.byremote.tv.controller.ui.ScanUi())
    val scan: StateFlow<id.byremote.tv.controller.ui.ScanUi> = mutableScan.asStateFlow()
    private var scanJob: Job? = null

    fun scanNetwork() {
        if (scanJob?.isActive == true) return
        val sub = container.wifiBinding.localSubnet()
        val hosts = sub?.let { id.byremote.tv.driver.vendor.LanScanner.hostsIn(it.first, it.second) }.orEmpty()
        if (hosts.isEmpty()) { mutableScan.value = id.byremote.tv.controller.ui.ScanUi(done = true, noNetwork = true); return }
        mutableScan.value = id.byremote.tv.controller.ui.ScanUi(running = true)
        container.log.log("lan_scan_start", mapOf("hosts" to hosts.size))
        scanJob = viewModelScope.launch {
            val bind: (java.net.Socket) -> Unit = { s -> id.byremote.tv.driver.atv.TlsConnector.socketBinder?.invoke(s) }
            val scanner = id.byremote.tv.driver.vendor.LanScanner(id.byremote.tv.driver.vendor.LanScanner.tcpProbe(prepare = bind), id.byremote.tv.driver.vendor.LanScanner.httpGet(prepare = bind))
            val found = try { withTimeoutOrNull(SCAN_DEADLINE_MS) { scanner.scan(hosts) { d, t -> mutableScan.value = id.byremote.tv.controller.ui.ScanUi(running = true, progress = d, total = t) } } ?: emptyList() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { container.log.log("lan_scan_error", mapOf("type" to e::class.simpleName), LogLevel.WARN); emptyList() } // state tidak boleh macet di "mencari"
            container.log.log("lan_scan_done", mapOf("hosts" to hosts.size, "found" to found.size, "android" to found.count { it.platform == id.byremote.tv.driver.vendor.TvPlatform.ANDROID_TV },
                "samsung" to found.count { it.platform == id.byremote.tv.driver.vendor.TvPlatform.SAMSUNG_TIZEN }, "lg" to found.count { it.platform == id.byremote.tv.driver.vendor.TvPlatform.LG_WEBOS }, "other" to found.count { !it.supported }))
            mutableScan.value = id.byremote.tv.controller.ui.ScanUi(done = true, results = found.map { id.byremote.tv.controller.ui.ScanResult(it.host, it.platform.name, it.certain, it.supported) })
        }
    }

    fun vendorPairCancel() { scanJob?.cancel(); mutableScan.value = id.byremote.tv.controller.ui.ScanUi(); vendorPairJob?.cancel(); mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi() }

    /**
     * Satu-satunya keputusan "apakah HID dinyalakan" (kebijakan di [ServiceIdlePolicy.shouldStartHid]): [manualPick] true bila pengguna sendiri memilih/menyelesaikan entri
     * (niat menyalakan HID); false untuk pemulihan otomatis (aplikasi dibuka ulang, sambung ulang, entri pengganti, demo) yang menghormati sakelar "HID selalu aktif".
     */
    private suspend fun activate(tv: TvEntity, manualPick: Boolean = false) {
        val startHid = ServiceIdlePolicy.shouldStartHid(manualPick, mutableSettings.value.hidAlwaysOn, container.sessions.hidRequested)
        mutableLatency.value = null // hasil uji koneksi milik TV sebelumnya
        statePrefs.edit().putLong("last_tv", tv.id).apply()
        activeTv = tv
        mutableTvName.value = tv.name
        val channels = container.database.channels().forTv(tv.id)
        val ir = channels.firstOrNull { it.type == ChannelType.IR.name }?.config?.removePrefix("ir=")
        val hid = channels.firstOrNull { it.type == ChannelType.BT_HID.name }?.config?.removePrefix("mac=")
        val vendor = channels.firstOrNull { it.type == ChannelType.VENDOR_LAN.name }?.config?.let { cfg ->
            val parts = cfg.split(';').mapNotNull { it.split('=', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
            val brand = parts["brand"]; val host = parts["host"]
            if (brand != null && host != null) {
                val (secret, pin) = try { container.credentials.loadSecret(tv.id) to container.credentials.loadSecret(tv.id, "pin") }
                    catch (e: java.security.GeneralSecurityException) { container.log.log("keystore_failed", mapOf("type" to e::class.simpleName)); null to null }
                id.byremote.tv.TvSessionManager.VendorParams(brand, host, secret, pin)
            } else null
        }
        while (typeQueue.tryReceive().isSuccess) { /* ketikan tertunda dari TV sebelumnya dibuang */ }
        container.sessions.activate(tv, ir, hid, vendor, startHid)
        // Izin Bluetooth kurang saat HID akan dinyalakan: tampilkan masalahnya alih-alih gagal diam-diam (hidManager.start tanpa izin hanya tercatat di log).
        if (hid != null && startHid && missingBluetoothPermission() != null) { mutableHidProblem.value = HidProblem.PERMISSION_MISSING; container.log.log("hid_permission_missing", level = LogLevel.WARN) }
        container.database.tvs().touch(tv.id, System.currentTimeMillis())
        observeTvEvents()
        // Izin tepat waktu (FR-ONB-002): notifikasi diminta saat sesi pertama dimulai.
        if (Build.VERSION.SDK_INT >= 33 && !hasPermission(Manifest.permission.POST_NOTIFICATIONS)) mutableEvents.tryEmit(UiEvent.RequestPermission(Manifest.permission.POST_NOTIFICATIONS))
        ConnectionService.start(ctx)
        mutableHasTv.value = true
        resetTo(Screen.Remote)
    }

    private var eventsJob: Job? = null
    private fun observeTvEvents() {
        eventsJob?.cancel()
        mutableFieldRequested.value = false
        eventsJob = viewModelScope.launch {
            // Sesi Remote v2 berganti tiap reconnect; ikuti sesi yang sedang aktif.
            var observed: id.byremote.tv.driver.atv.ControlSession? = null
            var inner: Job? = null
            while (isActive) {
                val s = container.sessions.session
                if (s != null && s !== observed) {
                    observed = s; inner?.cancel()
                    inner = launch {
                        launch { s.events.collect { e -> if (e == RemoteEvent.ImeShowRequested) { mutableImeTick.value += 1; mutableFieldRequested.value = true } } }
                        launch { s.link.collect { st -> if (st is LinkState.Closed && st.cause == id.byremote.tv.driver.atv.CloseCause.IDENTITY_CHANGED) mutableIdentityChanged.value = activeTv } }
                    }
                }
                delay(UI_POLL_MS)
            }
        }
    }

    fun repairIdentity() {
        val tv = mutableIdentityChanged.value ?: return
        mutableIdentityChanged.value = null
        viewModelScope.launch {
            if (forgetSafely(tv.id) && activeTv?.id == tv.id) {
                // TV yang dihapus tidak boleh diaktifkan lagi oleh Sambungkan ulang atau kembalinya aplikasi ke depan.
                activeTv = null; mutableTvName.value = ""
                mutableHasTv.value = container.database.tvs().mostRecentlyUsed() != null
            }
            startAddFlow()
        }
    }

    /** Urutan aman (lihat [ForgetFlow]): sesi TV aktif dihentikan dulu; kegagalan dilaporkan, bukan crash. */
    private suspend fun forgetSafely(id: Long): Boolean = ForgetFlow.forgetSafely(id, isActive = container.sessions.activeTvId == id,
        deactivate = { container.sessions.deactivate() }, forget = ::forget,
        onFailure = { e -> container.log.log("forget_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.msg_forget_failed) })
    fun dismissIdentityChanged() { mutableIdentityChanged.value = null }
    fun dismissPairingLost() { mutablePairingLost.value = null }
    /** TV menolak pairing: hapus entri lama dan mulai tambah TV (alur sama dengan sertifikat berubah). */
    fun repairPairingLost() { mutablePairingLost.value?.let { mutableIdentityChanged.value = it }; mutablePairingLost.value = null; repairIdentity() }

    fun selectTv(id: Long) = viewModelScope.launch { container.database.tvs().get(id)?.let { activate(it, manualPick = true) } }

    /** Ekspor daftar TV ke [uri] (dokumen yang dipilih pengguna). Isi tidak dicatat di log; hanya jumlah. */
    fun exportTvs(uri: android.net.Uri) = viewModelScope.launch {
        try {
            val (json, count) = id.byremote.tv.data.TvBackup.export(container.database)
            withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("stream null") }
            container.log.log("tv_export", mapOf("count" to count), LogLevel.INFO)
            message(R.string.tv_export_done, count)
        } catch (e: java.io.IOException) { container.log.log("tv_export_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.tv_export_failed) }
        catch (e: SecurityException) { container.log.log("tv_export_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.tv_export_failed) }
        catch (e: android.database.SQLException) { container.log.log("tv_export_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.tv_export_failed) } // basis data gagal dibaca: jangan menjatuhkan aplikasi
    }

    /** Membaca paling banyak [max] byte; readNBytes baru ada di API 33 sedangkan minSdk 28. */
    private fun readAtMost(s: java.io.InputStream, max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
        while (out.size() < max) { val n = s.read(buf, 0, minOf(buf.size, max - out.size())); if (n < 0) break; out.write(buf, 0, n) }
        return out.toByteArray()
    }

    fun importTvs(uri: android.net.Uri) = viewModelScope.launch {
        try {
            val text = withContext(kotlinx.coroutines.Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)?.use { s -> readAtMost(s, id.byremote.tv.data.TvBackup.MAX_BYTES + 1).toString(Charsets.UTF_8) } ?: throw java.io.IOException("stream null")
            }
            val r = id.byremote.tv.data.TvBackup.import(container.database, text)
            container.log.log("tv_import", mapOf("added" to r.added, "skipped" to r.skipped), LogLevel.INFO)
            message(R.string.tv_import_done, r.added, r.skipped)
        } catch (e: id.byremote.tv.data.TvBackup.InvalidBackup) { container.log.log("tv_import_rejected", mapOf("reason" to "format"), LogLevel.WARN); message(R.string.tv_import_failed) }
        catch (e: java.io.IOException) { container.log.log("tv_import_rejected", mapOf("reason" to "io"), LogLevel.WARN); message(R.string.tv_import_failed) }
        catch (e: SecurityException) { container.log.log("tv_import_rejected", mapOf("reason" to "izin"), LogLevel.WARN); message(R.string.tv_import_failed) }
        catch (e: android.database.SQLException) { container.log.log("tv_import_rejected", mapOf("reason" to "db"), LogLevel.WARN); message(R.string.tv_import_failed) } // tulis ke basis data gagal (mis. penyimpanan penuh): jangan menjatuhkan aplikasi
    }

    /** Memindahkan TV ke urutan teratas daftar (hanya mengubah waktu pakai; tidak menghapus atau mengubah data lain). */
    fun moveTvToTop(id: Long) = viewModelScope.launch {
        container.database.tvs().touch(id, System.currentTimeMillis())
        container.log.log("tv_moved_top", mapOf("tv" to id), LogLevel.INFO)
    }

    fun renameTv(id: Long, name: String) = viewModelScope.launch {
        val tv = container.database.tvs().get(id) ?: return@launch
        container.log.log("tv_renamed", mapOf("tv" to id), LogLevel.INFO)
        container.database.tvs().update(tv.copy(name = name))
        if (activeTv?.id == id) { mutableTvName.value = name; activeTv = tv.copy(name = name) } // entitas aktif ikut diperbarui, kalau tidak activate() mengembalikan nama lama
    }

    fun forgetTv(id: Long) = viewModelScope.launch {
        container.log.log("tv_forget_requested", mapOf("tv" to id, "saved" to container.database.tvs().count()), LogLevel.WARN)
        val wasActive = activeTv?.id == id
        if (!forgetSafely(id)) return@launch // gagal: TV tetap ada, pengguna diberi tahu
        if (wasActive) {
            activeTv = null
            val next = container.database.tvs().mostRecentlyUsed()
            if (next != null) activate(next) else { mutableHasTv.value = false; resetTo(Screen.Kind) }
        }
    }

    private suspend fun forget(id: Long) {
        val db = container.database
        withContext(Dispatchers.IO) { // Keystore menyentuh disk: jangan di main thread (StrictMode)
        ForgetTv(container.credentials, object : TvStore { override suspend fun delete(tvId: Long) = db.tvs().delete(tvId) }, container.log).forget(id)
        }
    }

    /** Jenis perangkat untuk entri Bluetooth-saja (tanpa REMOTE_V2): tebakan nama/kelas, pilihan pengguna mengalahkan; null bila bukan entri Bluetooth. */
    private suspend fun btKindOf(channels: List<ChannelEntity>): id.byremote.tv.controller.ui.BtDeviceKind? {
        if (channels.none { it.type == ChannelType.BT_HID.name } || channels.any { it.type == ChannelType.REMOTE_V2.name }) return null
        val mac = channels.firstOrNull { it.type == ChannelType.BT_HID.name }?.config?.let { BtEntryPolicy.macOf(it) } ?: return null
        val item = withContext(Dispatchers.IO) { container.btDevices.itemOf(mac) } ?: return id.byremote.tv.controller.ui.BtDeviceKind.OTHER
        return item.kind
    }

    /**
     * Perangkat Bluetooth entri aktif untuk layar Remote (parameter `peer` pada RemoteScreen): null bila entri aktif punya saluran REMOTE_V2 atau tidak punya BT_HID.
     * Diperbarui berkala (sama seperti [pickerRooms]) dan mengikuti status HID.
     */
    val activePeer: StateFlow<RemotePeer?> = run {
        val state = MutableStateFlow<RemotePeer?>(null)
        flow {
            while (true) {
                val tv = activeTv
                val channels = if (tv != null) container.database.channels().forTv(tv.id) else emptyList()
                val mac = channels.firstOrNull { it.type == ChannelType.BT_HID.name }?.config?.let { BtEntryPolicy.macOf(it) }
                val item = if (mac != null) withContext(Dispatchers.IO) { container.btDevices.itemOf(mac) } else null
                val kind = item?.kind ?: BtDeviceKinds.guess(tv?.name, null, null)
                val connected = (container.hidManager.state.value as? HidState.Connected)?.address
                emit(if (tv == null) null else BtEntryPolicy.peerFor(tv.name, item?.name, kind, channels.map { it.type }, mac, connected))
                delay(UI_POLL_MS)
            }
        }.distinctUntilChanged().onEach { state.value = it }.launchIn(viewModelScope)
        state.asStateFlow()
    }

    val pickerRooms: StateFlow<List<PickerRoom>> = flow {
        while (true) {
            val db = container.database
            val rooms = db.rooms().all()
            emit(rooms.map { r ->
                PickerRoom(r.name, db.tvs().byRoomRecent(r.id).map { tv ->
                    val channels = db.channels().forTv(tv.id)
                    PickerTv(tv.id, tv.name, channels.mapNotNull { c -> ChannelType.entries.firstOrNull { it.name == c.type } }, null, tv.id == activeTv?.id, kind = btKindOf(channels))
                })
            }.filter { it.tvs.isNotEmpty() })
            delay(UI_POLL_MS)
        }
    }.distinctUntilChanged().let { f ->
        val state = MutableStateFlow<List<PickerRoom>>(emptyList()); f.onEach { state.value = it }.launchIn(viewModelScope); state.asStateFlow()
    }

    // ---------------- RemoteActions ----------------
    /** Satu antrean untuk semua tekan tombol: urutan terjaga dan tombol yang menunggu lebih lama dari [PRESS_STALE_MS] dibuang (tidak dikirim terlambat ke layar yang sudah berganti). */
    private val pressQueue = kotlinx.coroutines.channels.Channel<Pair<RemoteKey, Long>>(PRESS_QUEUE_DEPTH, BufferOverflow.DROP_OLDEST)
    init { viewModelScope.launch { for ((k, at) in pressQueue) deliverPress(k, at) } }

    override fun press(key: RemoteKey) {
        if (suppressNextPress) { suppressNextPress = false; return }
        gridCursor = null // tombol lain menggeser fokus TV: kursor kisi tidak lagi diketahui
        pressQueue.trySend(key to android.os.SystemClock.elapsedRealtime())
    }

    private suspend fun deliverPress(key: RemoteKey, queuedAt: Long) {
        if (android.os.SystemClock.elapsedRealtime() - queuedAt > PRESS_STALE_MS) { container.log.log("key_stale", level = LogLevel.INFO); return }
        run {
            val waitedMs = android.os.SystemClock.elapsedRealtime() - queuedAt
            val d = container.sessions.press(key)
            container.log.log("key_press", mapOf("button" to (if (key.name.startsWith("DIGIT")) "DIGIT" else key.name), "channel" to d?.channel, "queued_ms" to waitedMs, "total_ms" to (android.os.SystemClock.elapsedRealtime() - queuedAt), "result" to (d?.result?.let { it::class.simpleName } ?: "NoController")), LogLevel.DEBUG)
            if (d != null && d.result is CommandResult.Failed) message(R.string.msg_send_failed)
        }
    }

    private val gridMutex = kotlinx.coroutines.sync.Mutex()
    private var gridCursor: id.byremote.tv.controller.ui.PinGrid.Cell? = null

    override fun resetGrid() { viewModelScope.launch { gridMutex.withLock { gridCursor = null } } } // menunggu rencana yang sedang berjalan agar tidak ditimpa

    /** Tekan berurutan dan antre (ketukan cepat tidak boleh saling menyela). Berhenti dan lupakan posisi bila satu tombol gagal. */
    override fun pressGrid(key: RemoteKey) {
        val digit = key.name.removePrefix("DIGIT_").toIntOrNull()
        if (digit == null && key != RemoteKey.BACKSPACE) { press(key); return } // Panduan/Info/CH: tombol biasa, bukan bagian kisi
        viewModelScope.launch {
            gridMutex.withLock {
                val plan = if (key == RemoteKey.BACKSPACE) id.byremote.tv.controller.ui.PinGrid.planBackspace(gridCursor)
                    else digit?.let { id.byremote.tv.controller.ui.PinGrid.planDigit(gridCursor, it) } ?: return@withLock
                container.log.log("grid_plan", mapOf("steps" to plan.keys.size, "synced" to (gridCursor == null)), LogLevel.DEBUG)
                for (k in plan.keys) {
                    val d = container.sessions.press(k)
                    if (d == null || d.result !is CommandResult.Ok) { gridCursor = null; message(R.string.msg_send_failed); return@withLock }
                    delay(GRID_STEP_MS)
                }
                gridCursor = plan.endsAt
            }
        }
    }

    override fun holdStart(key: RemoteKey) {
        holdJob?.cancel()
        suppressNextPress = false
        holdJob = viewModelScope.launch {
            delay(HOLD_START_MS)
            suppressNextPress = true // ketukan yang menyusul saat dilepas tidak boleh menambah satu kirim lagi
            val session = container.sessions.session
            val v2 = session?.takeIf { it.link.value == LinkState.Ready && container.sessions.controller.value?.activeChannel(Cap.NAV) == ChannelType.REMOTE_V2 }
            if (v2 != null) v2.holdKey(AtvKeyMap.codeFor(key)) { awaitCancellation() } // START_LONG, END_LONG di finally (FR-NET-002)
            else while (isActive) { container.sessions.press(key); delay(HOLD_REPEAT_MS) }
        }
    }

    override fun holdEnd() {
        holdJob?.cancel(); holdJob = null
        // Bila jari keluar dari tombol, tidak ada ketukan susulan yang memakai penanda ini; tanpa reset, ketukan BERIKUTNYA tertelan.
        if (suppressNextPress) viewModelScope.launch { delay(SUPPRESS_WINDOW_MS); suppressNextPress = false }
    }

    override fun powerFire() {
        viewModelScope.launch {
            val on = container.sessions.session?.remote?.value?.isOn
            container.log.log("ui_power_fire", mapOf("tv_on" to (on == true), "tv_state_known" to (on != null)), LogLevel.INFO)
            // Hanya Bluetooth: tidak ada saluran "nyalakan" khusus, jadi pakai tombol daya biasa (toggle) alih-alih diam tanpa efek.
            val noDedicatedOn = container.sessions.controller.value?.activeChannel(Cap.POWER_ON) == null
            val d = if (on == true || noDedicatedOn) container.sessions.send(RemoteKey.POWER.command()) else container.sessions.send(powerOnCommand())
            if (d == null || d.result is CommandResult.Failed || d.result is CommandResult.Unsupported) message(R.string.msg_send_failed)
        }
    }

    override fun powerShortTap() { container.log.log("ui_power_short_tap", level = LogLevel.DEBUG); message(R.string.msg_power_hold) }

    /** Dipanggil MainActivity.onStart: layanan latar bisa menonaktifkan sesi saat UI tidak terlihat; aktifkan lagi bila ada TV dikenal. */
    fun onAppStarted() {
        if (btWaitingPermission && screen == Screen.BluetoothGuide) startBluetoothPairing()
        if (mutableSettings.value.hidAlwaysOn && container.sessions.hidRequested && missingBluetoothPermission() != null) mutableHidProblem.value = HidProblem.PERMISSION_MISSING // izin dicabut saat aplikasi di latar
        container.sessions.nudgeReconnect() // aplikasi dibuka lagi: jangan menunggu sisa jeda sambung ulang
        if (!SessionRecovery.shouldReactivate(container.sessions.activeTvId, hasKnownTv = activeTv != null)) return
        activeTv?.let { tv -> container.log.log("session_reactivated"); viewModelScope.launch { activate(tv) } }
    }

    private var lastReconnectMs = 0L

    override fun reconnect() {
        // Ketukan beruntun pada "Sambungkan ulang" mengulang penyambungan dari nol tiap kali (log nyata: 4 kali dalam 7 dtk, sambungan baru jadi setelah timeout).
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastReconnectMs < RECONNECT_DEBOUNCE_MS) { container.log.log("reconnect_ignored", mapOf("since_ms" to now - lastReconnectMs)); return }
        lastReconnectMs = now
        updateFlags(DriverFlags(ChannelType.entries.toSet(), mutableFlags.value.experimental))
        activeTv?.let { tv -> viewModelScope.launch { activate(tv) } }
    }

    override fun makeDiscoverable() {
        container.log.log("ui_make_discoverable")
        container.hidManager.start() // daftarkan HP sebagai perangkat HID (dan iklan BLE bila transport LE)
        container.hidManager.onBluetoothStateChanged(container.hidAdapter.isBluetoothEnabled())
        requestDiscoverable()
    }

    /** "Pakai IR": mematikan sementara saluran lain sampai "Sambungkan ulang". */
    override fun useIr() = updateFlags(mutableFlags.value.withChannel(ChannelType.REMOTE_V2, false).withChannel(ChannelType.BT_HID, false))

    override fun showReason(reason: DisabledReason) = message(reasonRes(reason))

    /** Satu ketikan di antrean: [command] "live" (per tombol/huruf) atau "type" (teks utuh dari kolom/dikte). */
    private class TypeItem(val text: String, val at: Long, val command: String)

    /** @return true bila teks diterima antrean (BUKAN berarti sudah terkirim); false bila ditolak, dan pesannya sudah ditampilkan. */
    override fun sendText(text: String): Boolean {
        // Penjaga kedua (UI sudah mengunci): jangan kirim bila tidak ada saluran teks aktif, mis. TV terputus.
        val channel = container.sessions.controller.value?.activeChannel(Cap.TEXT)
        if (channel == null) { container.log.log("ui_text_blocked", mapOf("chars" to text.length), LogLevel.INFO); message(R.string.msg_type_blocked); return false }
        container.log.log("ui_text_sent", mapOf("chars" to text.length, "channel" to channel), LogLevel.INFO) // isi ketikan tidak pernah dicatat
        // Antrean yang sama dengan typeKeys: urutan terhadap ketukan huruf terjaga.
        typeQueue.trySend(TypeItem(text, android.os.SystemClock.elapsedRealtime(), "type"))
        return true
    }

    /** Antrean ketikan: satu per satu sesuai urutan ketuk (papan ketik aplikasi mengirim tiap ketukan; tanpa antrean urutan huruf bisa tertukar). */
    private val typeQueue = kotlinx.coroutines.channels.Channel<TypeItem>(TYPE_QUEUE_DEPTH, BufferOverflow.DROP_OLDEST)
    private var lastTypeFailureAt = 0L
    private var lastTypeStaleAt = 0L
    init {
        viewModelScope.launch {
            for (item in typeQueue) {
                val live = item.command == "live"
                if (android.os.SystemClock.elapsedRealtime() - item.at > (if (live) TYPE_STALE_MS else TYPE_SEND_STALE_MS)) {
                    container.log.log("type_stale", level = LogLevel.INFO) // jangan mengetik terlambat ke layar/TV yang sudah berganti
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastTypeStaleAt > TYPE_FAILURE_MSG_GAP_MS) { lastTypeStaleAt = now; message(R.string.msg_type_stale) } // satu pesan per rentetan
                    continue
                }
                // "\b" = Backspace dari papan ketik aplikasi: lewat antrean yang sama supaya urutan terhadap huruf terjaga.
                val d = if (live && item.text == BACKSPACE_TOKEN) container.sessions.press(RemoteKey.BACKSPACE) else container.sessions.send(Command(Cap.TEXT, item.command, item.text))
                val outcome = TypeFeedback.classify(d?.result)
                if (outcome == TypeOutcome.OK) {
                    // Karakter yang benar-benar dibuang driver HID: rencana yang sama dengan yang dipakai driver (sesudah dipetakan ke ASCII).
                    val dropped = if (d?.channel == ChannelType.BT_HID && !(live && item.text == BACKSPACE_TOKEN)) HidKeyboardText.plan(item.text).dropped else emptyList()
                    if (dropped.isNotEmpty()) message(R.string.msg_type_dropped, dropped.size, dropped.distinct().take(TYPE_DROPPED_SHOWN).joinToString(" "))
                } else if (outcome != TypeOutcome.UNSUPPORTED) {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastTypeFailureAt > TYPE_FAILURE_MSG_GAP_MS) { // satu pesan, bukan satu per huruf
                        lastTypeFailureAt = now
                        message(when (outcome) {
                            TypeOutcome.NOT_CONNECTED -> R.string.msg_type_not_connected
                            TypeOutcome.REPORT_REJECTED -> R.string.msg_type_rejected
                            else -> R.string.msg_send_failed
                        })
                    }
                }
            }
        }
    }

    override fun typeKeys(text: String) {
        container.log.log("ui_text_keys", mapOf("chars" to text.length), LogLevel.DEBUG) // isi tidak dicatat
        typeQueue.trySend(TypeItem(text, android.os.SystemClock.elapsedRealtime(), "live"))
    }

    override fun launchApp(link: String) { viewModelScope.launch { launchAndReport(link) } }

    /** true bila perintah buka [link] terkirim dan tidak ditolak TV; kegagalan sudah diberitahukan di sini. */
    private suspend fun launchAndReport(link: String): Boolean = kotlinx.coroutines.coroutineScope {
        // TV tidak membalas "sukses", tetapi menolak dengan RemoteError (lalu memutus). Berlangganan SEBELUM kirim agar tidak terlewat.
        val rejected = container.sessions.session?.let { s ->
            async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(LAUNCH_REJECT_MS) { s.events.filterIsInstance<id.byremote.tv.protocol.RemoteEvent.TvError>().first(); true } == true
            }
        }
        val d = container.sessions.send(Command(Cap.APP_LAUNCH, "launch", link))
        container.log.log("app_launch", mapOf("result" to (d?.result?.let { it::class.simpleName } ?: "NoController")), LogLevel.DEBUG)
        // Unsupported (tidak ada saluran Wi-Fi) dan Timeout juga gagal: perintahnya tidak sampai ke TV.
        if (d == null || d.result != CommandResult.Ok) { message(R.string.msg_app_launch_failed); rejected?.cancel(); return@coroutineScope false }
        if (rejected?.await() == true) {
            val next = AppShortcuts.nextAlternative(link)
            container.log.log("app_launch_rejected", mapOf("has_alternative" to (next != null)), LogLevel.WARN)
            if (next != null) messageWithAction(R.string.msg_app_launch_rejected, R.string.action_try_other_link) { launchApp(next) } else message(R.string.msg_app_launch_rejected)
            return@coroutineScope false
        } else if (AppShortcuts.isStorePage(link)) {
            // OK sengaja TIDAK ditekan otomatis: bila aplikasi belum terpasang, tombol yang terfokus adalah Instal atau Beli.
            message(R.string.msg_app_store_page)
        }
        true
    }

    // ---------------- pintasan aplikasi (FR-NET-004) ----------------
    private val mutableShortcuts = MutableStateFlow(store.loadShortcuts())
    val shortcuts: StateFlow<List<AppShortcut>> = mutableShortcuts.asStateFlow()
    override fun openShortcuts() = go(Screen.Shortcuts)
    override fun openSendFile() = go(Screen.SendFile)


    // ---------------- Log sistem TV lewat ADB (HP → TV) ----------------
    private val mutableAdb = MutableStateFlow(id.byremote.tv.ui.screens.AdbUi())
    val adbUi: StateFlow<id.byremote.tv.ui.screens.AdbUi> = mutableAdb.asStateFlow()
    private var adbLines: List<String> = emptyList()
    private var adbHeader: String = ""
    private var adbJob: kotlinx.coroutines.Job? = null

    fun openAdbLog() {
        // Pengambilan yang masih berjalan tetap tampil; mengosongkannya membuat "Ambil log" tampak tidak berefek.
        if (adbJob?.isActive != true) { mutableAdb.value = id.byremote.tv.ui.screens.AdbUi(host = activeTv?.lastIp.orEmpty()); adbLines = emptyList() }
        go(Screen.AdbLog)
    }
    fun adbHost(h: String) { mutableAdb.value = mutableAdb.value.copy(host = h, hostError = false) }
    fun adbFilter(f: id.byremote.tv.ui.screens.AdbFilter) { mutableAdb.value = mutableAdb.value.copy(filter = f) }

    /** Kunci ADB perangkat ini: dibuat sekali, disimpan terenkripsi (AES-GCM dengan kunci Keystore) bersama rahasia lain. */
    private fun adbKey(): id.byremote.tv.driver.atv.adb.AdbKey {
        val store = container.credentials
        store.loadSecret(ADB_KEY_OWNER, ADB_KEY_NAME)?.let { s -> runCatching { return id.byremote.tv.driver.atv.adb.AdbKey.fromPkcs8(java.util.Base64.getDecoder().decode(s)) } }
        val k = id.byremote.tv.driver.atv.adb.AdbKey.generate()
        store.saveSecret(ADB_KEY_OWNER, java.util.Base64.getEncoder().encodeToString(k.pkcs8()), ADB_KEY_NAME)
        return k
    }

    fun adbFetch() {
        val ui = mutableAdb.value
        val target = id.byremote.tv.ui.screens.TvLogFilter.parseHost(ui.host) ?: run { mutableAdb.value = ui.copy(hostError = true); return }
        if (adbJob?.isActive == true) return
        container.log.log("adb_fetch_start", level = LogLevel.INFO)
        mutableAdb.value = ui.copy(phase = id.byremote.tv.ui.screens.AdbPhase.CONNECTING, hostError = false, lines = 0, detail = "")
        adbJob = viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    id.byremote.tv.driver.atv.adb.AdbClient(adbKey(), socketFactory = { java.net.Socket().also { container.wifiBinding.bind(it) } })
                        .run(target.first, target.second, listOf("getprop ro.product.model", "getprop ro.build.version.release", "logcat -d -v threadtime -t 8000")) { st ->
                            val phase = when (st) {
                                id.byremote.tv.driver.atv.adb.AdbState.Connecting -> id.byremote.tv.ui.screens.AdbPhase.CONNECTING
                                id.byremote.tv.driver.atv.adb.AdbState.Authenticating -> id.byremote.tv.ui.screens.AdbPhase.AUTHENTICATING
                                id.byremote.tv.driver.atv.adb.AdbState.WaitingForApproval -> id.byremote.tv.ui.screens.AdbPhase.WAITING
                                id.byremote.tv.driver.atv.adb.AdbState.Running -> id.byremote.tv.ui.screens.AdbPhase.RUNNING
                            }
                            mutableAdb.value = mutableAdb.value.copy(phase = phase)
                        }
                }.getOrElse { id.byremote.tv.driver.atv.adb.AdbResult.ProtocolError(it.message ?: it::class.java.simpleName) }
            }
            when (r) {
                is id.byremote.tv.driver.atv.adb.AdbResult.Output -> {
                    val model = r.outputs.getOrElse(0) { "" }.trim(); val android = r.outputs.getOrElse(1) { "" }.trim()
                    adbLines = r.outputs.getOrElse(2) { "" }.lines().filter { it.isNotBlank() }
                    adbHeader = "# TV: $model, Android $android, ${adbLines.size} baris${if (r.truncated) " (dipotong)" else ""}"
                    container.log.log("adb_fetch_done", mapOf("lines" to adbLines.size, "truncated" to r.truncated), LogLevel.INFO)
                    mutableAdb.value = mutableAdb.value.copy(phase = id.byremote.tv.ui.screens.AdbPhase.DONE, model = model, android = android, lines = adbLines.size, truncated = r.truncated,
                        filterCounts = id.byremote.tv.ui.screens.TvLogFilter.counts(adbLines))
                }
                id.byremote.tv.driver.atv.adb.AdbResult.ConnectFailed -> { container.log.log("adb_fetch_failed", mapOf("kind" to "connect"), LogLevel.WARN); mutableAdb.value = mutableAdb.value.copy(phase = id.byremote.tv.ui.screens.AdbPhase.FAILED_CONNECT) }
                id.byremote.tv.driver.atv.adb.AdbResult.NotApproved -> { container.log.log("adb_fetch_failed", mapOf("kind" to "not_approved"), LogLevel.WARN); mutableAdb.value = mutableAdb.value.copy(phase = id.byremote.tv.ui.screens.AdbPhase.FAILED_APPROVAL) }
                is id.byremote.tv.driver.atv.adb.AdbResult.ProtocolError -> { container.log.log("adb_fetch_failed", mapOf("kind" to "protocol"), LogLevel.WARN); mutableAdb.value = mutableAdb.value.copy(phase = id.byremote.tv.ui.screens.AdbPhase.FAILED_PROTOCOL, detail = r.reason.take(120)) }
            }
        }
    }

    /** Bagikan log TV (disaring sesuai pilihan) sebagai berkas teks lewat penyedia berkas log. */
    fun adbShare() {
        val filter = mutableAdb.value.filter
        val lines = adbLines
        if (lines.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val text = adbHeader + "\n# saringan: ${filter.name}\n" + id.byremote.tv.ui.screens.TvLogFilter.apply(filter, lines).joinToString("\n", transform = id.byremote.tv.ui.screens.TvLogFilter::redact) + "\n"
                val dir = java.io.File(ctx.cacheDir, "logs").apply { mkdirs() }
                val file = java.io.File(dir, "tv-logcat.txt").apply { writeText(text) }
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.logs", file)
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = android.content.ClipData.newRawUri("log", uri)
                container.log.log("adb_log_shared", mapOf("lines" to lines.size), LogLevel.INFO)
                mutableEvents.tryEmit(UiEvent.Launch(Intent.createChooser(send, ctx.getString(R.string.log_share_title))))
            } catch (e: java.io.IOException) {
                container.log.log("log_share_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.log_share_failed)
            }
        }
    }

    // ---------------- Remote AC lewat IR (percobaan, basis data SmartIR) ----------------
    private val acCatalog by lazy { id.byremote.tv.ac.AcCatalog(ctx.assets) }
    private val mutableAc = MutableStateFlow(AcUi())
    val acUi: StateFlow<AcUi> = mutableAc.asStateFlow()
    private var acBrands: Map<String, List<String>> = emptyMap()
    private var acCandidates: List<id.byremote.tv.ac.AcModel> = emptyList()
    private var acIndex = 0
    private var acScanJob: kotlinx.coroutines.Job? = null
    private var acModel: id.byremote.tv.ac.AcModel? = null
    private var acState: id.byremote.tv.ac.AcState? = null

    override fun openAcRemote() {
        viewModelScope.launch {
            if (!container.irTransmitter.hasEmitter) { mutableAc.value = AcUi(phase = AcPhase.NO_EMITTER); go(Screen.AcRemote); return@launch }
            withContext(Dispatchers.IO) {
                acBrands = acCatalog.brands()
                val saved = statePrefs.getString("ac_model", null)
                val m = saved?.let { acCatalog.load(it) }
                if (m != null) {
                    acModel = m
                    acState = id.byremote.tv.ac.AcState(statePrefs.getString("ac_mode", "") ?: "", statePrefs.getString("ac_fan", "") ?: "", statePrefs.getInt("ac_temp", -1).takeIf { it >= 0 }).normalize(m)
                }
            }
            if (acModel != null) publishAcControl() else publishAcBrands()
            go(Screen.AcRemote)
        }
    }

    private fun publishAcBrands() { acScanJob?.cancel(); mutableAc.value = AcUi(phase = AcPhase.BRANDS, brands = acBrands.map { it.key.replace('_', ' ') to it.value.size }) }

    private fun publishAcScan(scanning: Boolean = acScanJob?.isActive == true) {
        val m = acCandidates.getOrNull(acIndex)
        mutableAc.value = AcUi(phase = AcPhase.SCAN, scanTotal = acCandidates.size, scanIndex = acIndex, scanLabel = m?.let { "${it.brand} ${it.models}".trim().take(60) }.orEmpty(), scanning = scanning)
    }

    private fun publishAcControl() {
        val m = acModel ?: return publishAcBrands(); val s = acState ?: return publishAcBrands()
        mutableAc.value = AcUi(phase = AcPhase.CONTROL, modelLabel = "${m.brand} ${m.models}".trim().take(60), modes = m.modes, mode = s.mode, fans = m.fans(s.mode), fan = s.fan,
            temp = s.temp, tempUnit = if (m.fahrenheit) "°F" else "°C", canTemp = m.temps(s.mode, s.fan).isNotEmpty())
    }

    fun acPickBrand(brand: String?) {
        viewModelScope.launch {
            val paths = withContext(Dispatchers.IO) {
                val chosen = if (brand == null) acBrands.values.flatten() else acBrands.entries.firstOrNull { it.key.replace('_', ' ') == brand }?.value.orEmpty()
                acCandidates = acCatalog.candidates(chosen); acCandidates.size
            }
            container.log.log("ac_scan_start", mapOf("brand" to (brand != null), "candidates" to paths), LogLevel.INFO)
            acIndex = 0; publishAcScan(false)
        }
    }

    private fun sendAcCode(code: String?, event: String) {
        val pattern = code?.let(id.byremote.tv.driver.ir.BroadlinkIr::pattern) ?: run { message(R.string.msg_ir_send_failed); return }
        viewModelScope.launch {
            val r = container.irSender.send(pattern)
            if (event == "trial") container.log.log("ac_trial_send", mapOf("result" to r::class.simpleName, "index" to acIndex), if (r == SendResult.Sent) LogLevel.INFO else LogLevel.WARN)
            else container.log.log("ac_button_send", mapOf("result" to r::class.simpleName), if (r == SendResult.Sent) LogLevel.INFO else LogLevel.WARN)
            if (r != SendResult.Sent) message(R.string.msg_ir_send_failed)
        }
    }

    fun acSendTrial() = sendAcCode(acCandidates.getOrNull(acIndex)?.trialCode(), "trial")
    fun acStep(delta: Int) {
        if (acCandidates.isEmpty()) return
        acIndex = ((acIndex + delta) % acCandidates.size + acCandidates.size) % acCandidates.size
        container.log.log("ac_trial_next", mapOf("index" to acIndex), LogLevel.DEBUG); publishAcScan()
    }
    /** Pindai otomatis: kirim kode uji tiap [AC_SCAN_INTERVAL_MS] sambil maju; pengguna menekan "berhenti" saat AC merespons. */
    fun acToggleScan() {
        if (acScanJob?.isActive == true) { acScanJob?.cancel(); container.log.log("ac_scan_stop", mapOf("index" to acIndex), LogLevel.INFO); publishAcScan(false); return }
        acScanJob = viewModelScope.launch {
            while (true) {
                acSendTrial(); publishAcScan(true)
                delay(AC_SCAN_INTERVAL_MS)
                if (acCandidates.isEmpty()) break
                if (acIndex + 1 >= acCandidates.size) { // satu putaran penuh tanpa respons: berhenti, jangan menembak IR tanpa henti
                    container.log.log("ac_scan_exhausted", mapOf("total" to acCandidates.size), LogLevel.INFO)
                    message(R.string.msg_ac_scan_done); break
                }
                acIndex++
            }
            publishAcScan(false)
        }
        publishAcScan(true)
    }
    fun acBackToBrands() { publishAcBrands() }
    fun acWorked() {
        acScanJob?.cancel()
        val m = acCandidates.getOrNull(acIndex) ?: return
        acModel = m; acState = id.byremote.tv.ac.AcState.initial(m)
        statePrefs.edit().putString("ac_model", m.path).apply()
        persistAcState()
        container.log.log("ac_found", mapOf("index" to acIndex, "total" to acCandidates.size), LogLevel.INFO)
        publishAcControl()
    }
    private fun persistAcState() { acState?.let { statePrefs.edit().putString("ac_mode", it.mode).putString("ac_fan", it.fan).putInt("ac_temp", it.temp ?: -1).apply() } }
    private fun acApply(newState: id.byremote.tv.ac.AcState) {
        val m = acModel ?: return
        acState = newState; persistAcState(); publishAcControl()
        sendAcCode(newState.command(m), "button")
    }
    fun acMode(mode: String) { val m = acModel ?: return; acState?.let { acApply(it.withMode(m, mode)) } }
    fun acFan(fan: String) { val m = acModel ?: return; acState?.let { acApply(it.withFan(m, fan)) } }
    fun acTemp(up: Boolean) { val m = acModel ?: return; acState?.let { acApply(it.stepTemp(m, up)) } }
    /** Kirim ulang keadaan sekarang (menyalakan AC) atau matikan. */
    fun acSendState() { val m = acModel ?: return; sendAcCode(acState?.command(m), "button") }
    fun acOff() { val m = acModel ?: return; sendAcCode(m.off(), "button") }
    fun acReset() { statePrefs.edit().remove("ac_model").apply(); container.log.log("ac_reset", level = LogLevel.INFO); acModel = null; acState = null; publishAcBrands() }

    // ---------------- kirim berkas ke TV ----------------
    private var shareServer: id.byremote.tv.share.FileShareServer? = null
    private val mutableFileShareActive = MutableStateFlow(false)
    val fileShareActive: StateFlow<Boolean> = mutableFileShareActive.asStateFlow()

    private fun describe(uri: android.net.Uri): Triple<String, String, Long>? {
        val cr = ctx.contentResolver
        val mime = cr.getType(uri) ?: "application/octet-stream"
        cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getString(0)?.takeIf { it.isNotBlank() } ?: "berkas"
                val size = if (c.isNull(1)) -1L else c.getLong(1)
                return Triple(name.map { ch -> if (ch in "\\/\"\r\n") '_' else ch }.joinToString(""), mime, size)
            }
        }
        return null
    }

    /** Wi-Fi: sajikan berkas lewat server HTTP sementara (hanya TV aktif yang boleh mengambil), lalu minta TV membuka tautannya. */
    fun sendFileWifi(uri: android.net.Uri) {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { describe(uri) }
            val sub = container.wifiBinding.localSubnet()
            if (info == null || info.third < 0) { container.log.log("file_share_failed", mapOf("reason" to "unreadable"), LogLevel.WARN); message(R.string.msg_share_failed); return@launch }
            if (sub == null) { container.log.log("file_share_failed", mapOf("reason" to "no_wifi"), LogLevel.WARN); message(R.string.msg_share_no_wifi); return@launch }
            val tvIp = activeTv?.lastIp
            val (name, mime, size) = info
            shareServer?.stop()
            val server = id.byremote.tv.share.FileShareServer(
                id.byremote.tv.share.SharedFile(name, mime, size) { ctx.contentResolver.openInputStream(uri) ?: throw java.io.IOException("open") },
                allowPeer = { peer -> tvIp == null || peer.hostAddress == tvIp },
                onEvent = { e, f ->
                    when (e) {
                        "share_served" -> container.log.log("share_served", f, LogLevel.INFO)
                        "share_peer_rejected" -> container.log.log("share_peer_rejected", f, LogLevel.WARN)
                        else -> { container.log.log("share_idle_stop", f, LogLevel.INFO); mutableFileShareActive.value = false }
                    }
                },
            )
            val port = withContext(Dispatchers.IO) { runCatching { server.start() }.getOrNull() }
            if (port == null) { message(R.string.msg_share_failed); return@launch }
            shareServer = server; mutableFileShareActive.value = true
            val url = server.urlFor(java.net.InetAddress.getByAddress(sub.first).hostAddress ?: return@launch)
            container.log.log("file_share_start", mapOf("bytes" to size, "mime" to mime, "restricted_to_tv" to (tvIp != null)), LogLevel.INFO)
            if (launchAndReport(url)) message(R.string.msg_share_sent) else stopFileShare() // tautan tidak sampai ke TV: jangan biarkan berkas tetap disajikan
        }
    }

    fun stopFileShare() { shareServer?.stop(); shareServer = null; mutableFileShareActive.value = false; container.log.log("file_share_stop", level = LogLevel.INFO) }

    /** Bluetooth: menu Bagikan sistem. Berhasil hanya bila TV menerima berkas Bluetooth (OPP); aplikasi tidak bisa memastikannya. */
    fun sendFileBluetooth(uri: android.net.Uri) = viewModelScope.launch {
        val info = withContext(Dispatchers.IO) { describe(uri) }
        if (info == null) { message(R.string.msg_share_failed); return@launch }
        val send = Intent(Intent.ACTION_SEND).setType(info.second).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        container.log.log("file_share_bt", mapOf("bytes" to info.third, "mime" to info.second), LogLevel.INFO)
        mutableEvents.tryEmit(UiEvent.Launch(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
    }

    /** @return null bila tersimpan, atau alasan penolakan. */
    fun saveShortcut(index: Int?, name: String, link: String): ShortcutError? {
        val (next, error) = AppShortcuts.upsert(mutableShortcuts.value, index, name, link)
        if (error == null) { mutableShortcuts.value = next; store.saveShortcuts(next); container.log.log("shortcut_saved", mapOf("count" to next.size)) }
        return error
    }
    fun deleteShortcut(index: Int) { val next = AppShortcuts.remove(mutableShortcuts.value, index); mutableShortcuts.value = next; store.saveShortcuts(next) }
    fun moveShortcut(index: Int, delta: Int) { val next = AppShortcuts.move(mutableShortcuts.value, index, delta); if (next !== mutableShortcuts.value) { mutableShortcuts.value = next; store.saveShortcuts(next) } }
    fun resetShortcuts() { store.resetShortcuts(); mutableShortcuts.value = AppShortcuts.DEFAULTS }
    override fun openTvPicker() = go(Screen.Picker)
    override fun openHealth() = go(Screen.Health)
    override fun openSettings() = go(Screen.Settings)
    override fun openTouchpad() = go(Screen.Touchpad)
    override fun openInputCenter() = go(Screen.InputCenter)

    // ---- Pusat Input: laporan HID langsung. Tiap aksi dijalankan berurutan oleh kunci per Report ID di HidInput.
    /** Saluran teks aktif: BT_HID memakai laporan HID penuh; REMOTE_V2 (Wi-Fi) hanya tombol tunggal tanpa pengubah. */
    /** Satu per satu: ketikan Wi-Fi yang tumpang tindih membuat urutan huruf dan Backspace tertukar. */
    private val wifiInputLock = kotlinx.coroutines.sync.Mutex()

    private fun inputViaWifi(): Boolean = container.sessions.controller.value?.activeChannel(Cap.TEXT) == ChannelType.REMOTE_V2

    override fun inputChord(modifier: Int, keys: List<Int>) {
        if (inputViaWifi()) {
            if (modifier != 0) { message(R.string.ic_wifi_no_modifier); return }
            viewModelScope.launch { wifiInputLock.withLock { for (k in keys) container.sessions.send(Command(Cap.TEXT, "hidkey", k)) } }
            return
        }
        viewModelScope.launch { container.hidInput.tapChord(modifier, keys) }
    }
    override fun inputText(text: String, modifier: Int) {
        if (inputViaWifi()) {
            if (modifier != 0) { message(R.string.ic_wifi_no_modifier); return }
            viewModelScope.launch { wifiInputLock.withLock { container.sessions.send(Command(Cap.TEXT, "keys", text)) } }
            return
        }
        viewModelScope.launch {
            if (modifier == 0) { container.hidInput.typeText(text); return@launch }
            for (ch in text) {
                val stroke = id.byremote.tv.driver.bthid.HidKeyboardText.strokeFor(ch) ?: continue
                container.hidInput.tapChord(modifier or stroke.modifier, listOf(stroke.keyCode))
            }
        }
    }
    override fun inputConsumer(usage: Int) { viewModelScope.launch { container.hidInput.pressConsumer(usage) } }
    override fun inputMouseMove(dx: Int, dy: Int) { viewModelScope.launch { container.hidInput.moveMouse(dx, dy) } }
    override fun inputMouseButtons(buttons: Int) { viewModelScope.launch { container.hidInput.setMouseButtons(buttons) } }
    override fun inputMouseClick(buttons: Int) { viewModelScope.launch { container.hidInput.clickMouse(buttons) } }
    override fun inputScroll(wheel: Int, pan: Int) { viewModelScope.launch { container.hidInput.scroll(wheel, pan) } }
    override fun inputGamepad(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) { viewModelScope.launch { container.hidInput.gamepadState(buttons, hat, lx, ly, rx, ry) } }
    override fun setNavMode(mode: NavMode) { mutableNav.value = mode }

    override fun mouseMove(dx: Int, dy: Int) { viewModelScope.launch { container.sessions.send(Command(Cap.MOUSE, "move", MouseMove(dx, dy))) } }
    override fun openBluetoothSettings() = btOpenSettings()
    override fun mouseRightClick() {
        viewModelScope.launch { container.sessions.send(Command(Cap.MOUSE, "click", MouseMove(0, 0, 2))) }
    }
    override fun mouseClick() {
        // Satu perintah: tekan dan lepas dijamin utuh di driver (tidak ada tombol tersangkut bila layar berpindah / link putus).
        viewModelScope.launch { container.sessions.send(Command(Cap.MOUSE, "click", MouseMove(0, 0, 1))) }
    }

    // ---------------- suara (FR-VOI) ----------------
    private var recordJob: Job? = null
    private var voice: VoiceSession? = null
    private var recognizer: SpeechRecognizer? = null

    private fun hasPermission(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    override fun micDown() {
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            // Jelaskan dulu (sekali) apa yang dilakukan mikrofon, termasuk pemrosesan ucapan di luar aplikasi pada jalur Bluetooth/IR, baru minta izin sistem.
            if (!store.micDisclosed()) { mutableMicDisclosure.value = true; return }
            mutableEvents.tryEmit(UiEvent.RequestPermission(Manifest.permission.RECORD_AUDIO)); message(R.string.msg_mic_permission); return
        }
        if (sttLatched || (micLatched && (recognizer != null || sttPending))) { sttStopLatched(); return } // dikte di HP: ketukan kedua berhenti mendengarkan dan hasil ditunggu
        if (micLatched) { micStop(); return } // ketukan kedua mengakhiri rekaman yang dikunci
        sttStopPress = false
        val previous = recordJob // sesi lama masih menutup (ekor hening): tunggu agar tidak "Busy"
        micStop()
        micPressedAt = android.os.SystemClock.elapsedRealtime()
        recordJob = viewModelScope.launch {
            previous?.join()
            val session = container.sessions.session
            val v2 = session?.takeIf { s -> s.link.value == LinkState.Ready && container.sessions.controller.value?.statuses()?.any { it.type == ChannelType.REMOTE_V2 && it.connected } == true }
            // "Suara lewat HP": ucapan diubah jadi teks di HP walau TV tersambung lewat Wi-Fi.
            if (v2 != null && !mutableSettings.value.voicePhone) streamToTv(v2) else requestSpeechDialog()
        }
    }

    private suspend fun streamToTv(session: id.byremote.tv.driver.atv.ControlSession) {
        when (val start = session.startVoice()) {
            VoiceStart.Busy -> message(R.string.msg_voice_busy)
            // TV tidak menjawab sesi suara (tanpa asisten/mikrofon): ucapan diubah jadi teks di HP lalu diketik ke TV lewat IME.
            VoiceStart.NoAssistant -> { container.log.log("voice_fallback_stt", level = LogLevel.INFO); message(R.string.msg_voice_to_text); requestSpeechDialog() }
            VoiceStart.NotConnected -> message(R.string.msg_voice_unavailable)
            is VoiceStart.Started -> {
                voice = start.session
                val startedAt = android.os.SystemClock.elapsedRealtime()
                // TV selesai mendengarkan (sinyal akhir dari TV): berhenti merekam otomatis supaya tidak terus mengirim dan sesi ditutup rapi.
                val tvDone = viewModelScope.launch {
                    session.events.filterIsInstance<id.byremote.tv.protocol.RemoteEvent.VoiceTvSignal>().first { it.sessionId == start.session.id }
                    container.log.log("voice_tv_done", mapOf("since_ms" to (android.os.SystemClock.elapsedRealtime() - startedAt)), LogLevel.INFO)
                    kotlinx.coroutines.delay(VOICE_AFTER_TV_MS)
                    micStop()
                }
                var rec: AudioRecord? = null
                val acc = ByteArray(VOICE_SEND_CHUNK); var fill = 0; var failed = false; var seq = 0
                // Pembuatan dan start AudioRecord berada di dalam try: mikrofon yang sedang dipakai aplikasi lain melempar IllegalStateException,
                // dan sesi suara yang sudah Started di TV harus tetap diakhiri (sebelumnya yatim dan proses crash).
                try {
                    val bufSize = maxOf(AudioRecord.getMinBufferSize(VOICE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), VOICE_CHUNK)
                    @Suppress("MissingPermission") // izin diperiksa di micDown()
                    val created = AudioRecord(MediaRecorder.AudioSource.MIC, VOICE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize)
                    rec = created
                    check(created.state == AudioRecord.STATE_INITIALIZED) { "mikrofon tidak siap" }
                    created.startRecording()
                    container.log.log("voice_mic_open", mapOf("rate" to VOICE_RATE, "buffer" to bufSize, "state" to created.state, "recording" to created.recordingState, "source" to "MIC"), LogLevel.DEBUG)
                    withContext(Dispatchers.IO) {
                        // Kumpulkan sampai 20 KiB per pesan: pada kasus terlaporkan (androidtvremote2 #49, TV Sharp) pesan 8 KiB membuat TV mendeteksi akhir ucapan tetapi hasilnya kosong, 20 KiB dikenali.
                        val buf = ByteArray(VOICE_CHUNK)
                        while (isActive) {
                            val n = created.read(buf, 0, buf.size)
                            if (n < 0) break
                            var off = 0
                            while (off < n) {
                                val take = minOf(n - off, acc.size - fill)
                                System.arraycopy(buf, off, acc, fill, take); fill += take; off += take
                                if (fill == acc.size) {
                                    val ok = start.session.sendPcm(acc.copyOf()); fill = 0
                                    container.log.log("voice_chunk", mapOf("seq" to ++seq, "bytes" to acc.size, "ok" to ok, "since_ms" to (android.os.SystemClock.elapsedRealtime() - startedAt)), LogLevel.DEBUG)
                                }
                            }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: IllegalStateException) {
                    container.log.log("voice_mic_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.msg_voice_unavailable); failed = true
                } catch (e: IllegalArgumentException) {
                    container.log.log("voice_mic_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.msg_voice_unavailable); failed = true
                } catch (e: SecurityException) {
                    container.log.log("voice_mic_denied", level = LogLevel.WARN); message(R.string.msg_mic_permission); failed = true
                } finally {
                    tvDone.cancel()
                    withContext(NonCancellable) {
                        rec?.let { r -> try { r.stop() } catch (_: IllegalStateException) { /* belum sempat start */ }; r.release() }
                        // Sisa ucapan (dilengkapi hening sampai 20 KiB) lalu satu pesan hening dan jeda: menutup sesi tepat setelah ucapan membatalkan pengenalan di TV (kasus yang sama).
                        if (rec != null) {
                            if (fill > 0) start.session.sendPcm(acc.copyOf())
                            start.session.sendPcm(ByteArray(VOICE_SEND_CHUNK))
                            kotlinx.coroutines.delay(VOICE_TAIL_MS)
                        }
                        start.session.end(); voice = null
                    }
                    // TV tidak melaporkan hasil pengenalan ke aplikasi: yang bisa dipastikan hanya audio terkirim.
                    val secs = ((android.os.SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
                    if (!failed && secs > 0) message(R.string.msg_voice_sent, secs)
                }
            }
        }
    }

    private var sttGen = 0
    private var sttPending = false
    private var sttReady = false
    private var sttAttempt = 0 // percobaan otomatis dalam satu tekanan (0 = pertama)
    private var sttExplicitGoogleTried = false
    private var sttFailStreak = 0 // kegagalan berturut-turut antar tekanan; dikte berhasil atau cadangan keyboard mereset
    private var sttLatched = false // ketukan singkat: tetap mendengarkan sampai ketukan kedua
    private var sttStopPress = false // tekanan kedua yang menghentikan: lepasannya tidak boleh mengunci lagi
    private var sttLatchJob: Job? = null
    private val mutablePhoneKeyboardTick = MutableStateFlow(0)
    /** Naik saat dikte gagal dan keyboard HP harus dibuka sebagai cadangan (ikon mikrofon pada keyboard). */
    val phoneKeyboardRequestTick: StateFlow<Int> = mutablePhoneKeyboardTick.asStateFlow()

    /** Layanan pengenal Google terpasang, ditemukan lewat sistem (nama komponen tidak ditebak); null bila tidak ada. */
    private fun googleRecognitionService(): android.content.ComponentName? = try {
        ctx.packageManager.queryIntentServices(Intent(android.speech.RecognitionService.SERVICE_INTERFACE), 0)
            .firstOrNull { it.serviceInfo?.packageName == SttPolicy.GOOGLE_PACKAGE }?.serviceInfo?.let { android.content.ComponentName(it.packageName, it.name) }
    } catch (_: Exception) { null }

    /** Waktu dialog diminta; 0 = tidak ada. Permintaan yang hilang (Activity sedang ditutup) tidak boleh mematikan tombol selamanya. */
    private var speechDialogAt = 0L

    /**
     * Dikte lewat dialog pengenal bawaan Android: pengenal tanpa tampilan di POCO F4 GT berulang gagal dengan kode 7 (log nyata),
     * sedangkan dialog sistem menampilkan sendiri kapan mendengarkan. Tanpa dialog, kembali ke [startSpeechToText].
     */
    private fun requestSpeechDialog() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (speechDialogAt != 0L && now - speechDialogAt < SPEECH_DIALOG_GUARD_MS) return
        speechDialogAt = now
        val tag = java.util.Locale.getDefault().toLanguageTag()
        container.log.log("stt_dialog_open", mapOf("locale" to tag), LogLevel.INFO)
        mutableEvents.tryEmit(UiEvent.RecognizeSpeech(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)))
    }

    /** Hasil dialog dikte; [text] null bila dibatalkan atau tidak ada yang dikenali (dialog sudah menjelaskannya). */
    fun onSpeechDialogResult(text: String?) {
        speechDialogAt = 0L
        container.log.log("stt_dialog_result", mapOf("chars" to (text?.length ?: 0)), LogLevel.INFO)
        if (!text.isNullOrBlank()) { message(R.string.msg_voice_heard, text); sendText(text) }
    }

    fun onSpeechDialogUnavailable() {
        speechDialogAt = 0L
        container.log.log("stt_dialog_unavailable", level = LogLevel.WARN)
        startSpeechToText()
    }

    /** HID/IR tanpa asisten TV, atau mode "suara lewat HP" (FR-VOI-002): ucapan jadi teks di HP lalu diketik ke TV. */
    private fun startSpeechToText(isRetry: Boolean = false, explicitGoogle: Boolean = false) {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { message(R.string.msg_voice_stt_unavailable); return }
        if (!isRetry) { sttAttempt = 0; sttExplicitGoogleTried = false }
        // Diagnostik (log 19 Des: dua percobaan gagal seketika dengan error 7 tanpa `ready`, satu lagi `speech_begin` lalu error 7): layanan pengenal yang dipakai dan bahasa yang didukung.
        var svc = ""
        try {
            svc = android.provider.Settings.Secure.getString(ctx.contentResolver, "voice_recognition_service").orEmpty()
            container.log.log("stt_service", mapOf("component" to svc.take(80), "locale" to java.util.Locale.getDefault().toLanguageTag(), "retry" to isRetry, "explicit_google" to explicitGoogle), LogLevel.INFO)
        } catch (_: Exception) { /* kolom tidak terbaca di ROM ini */ }
        val googleService = googleRecognitionService()
        val gen = ++sttGen
        sttPending = true
        sttReady = false
        val t0 = android.os.SystemClock.elapsedRealtime()
        var rmsMax = -100f
        var lastPartial: String? = null
        fun ev(type: String, extra: Map<String, Any?> = emptyMap()) = container.log.log("stt_event", mapOf("type" to type, "since_ms" to (android.os.SystemClock.elapsedRealtime() - t0)) + extra, LogLevel.DEBUG)
        Handler(Looper.getMainLooper()).post {
            sttPending = false
            if (gen != sttGen) return@post // dibatalkan sebelum sempat dibuat: jangan mendengarkan tanpa ada yang bisa menghentikan
            destroyRecognizer()
            val r = (if (explicitGoogle && googleService != null) SpeechRecognizer.createSpeechRecognizer(ctx, googleService) else SpeechRecognizer.createSpeechRecognizer(ctx)).also { recognizer = it }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: android.os.Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ev("results", mapOf("count" to (results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.size ?: 0), "chars" to (text?.length ?: 0), "rms_max_db" to rmsMax))
                    val heard = text?.takeIf { it.isNotBlank() } ?: lastPartial?.takeIf { it.isNotBlank() }
                    if (gen == sttGen) {
                        if (heard != null) { sttFailStreak = 0; message(R.string.msg_voice_heard, heard); sendText(heard) }
                        else message(R.string.msg_voice_stt_failed) // hasil kosong dulu diam saja: tampak seperti tombol rusak
                    }
                    sttEnd(r)
                }
                override fun onError(error: Int) {
                    val elapsed = android.os.SystemClock.elapsedRealtime() - t0
                    if (gen != sttGen) { destroyRecognizer(r); return } // callback basi: sudah dibatalkan atau diganti
                    val explicitAvailable = !explicitGoogle && !sttExplicitGoogleTried && googleService != null && !SttPolicy.isGoogleService(svc)
                    val failure = SttPolicy.Failure(error, sttReady, elapsed, lastPartial, sttAttempt, sttFailStreak + 1, explicitAvailable)
                    val decision = SttPolicy.decide(failure)
                    container.log.log("voice_stt_error", mapOf("stt_error" to error, "since_ms" to elapsed, "rms_max_db" to rmsMax, "ready" to sttReady, "attempt" to sttAttempt, "decision" to decision::class.simpleName), LogLevel.INFO)
                    when (decision) {
                        is SttPolicy.Decision.UsePartial -> { // hasil akhir kosong tetapi sudah ada teks sementara: pakai itu daripada membuang ucapan
                            container.log.log("stt_partial_used", mapOf("chars" to decision.text.length, "rms_max_db" to rmsMax), LogLevel.INFO)
                            sttFailStreak = 0; message(R.string.msg_voice_heard, decision.text); sendText(decision.text); sttEnd(r)
                        }
                        is SttPolicy.Decision.Retry -> {
                            // Gagal seketika tanpa pernah siap (layanan masih sibuk/baru bangun): coba lagi; percobaan terakhir lewat layanan Google eksplisit bila ada.
                            sttAttempt++
                            if (decision.explicitGoogle) { sttExplicitGoogleTried = true; container.log.log("stt_explicit_google", level = LogLevel.INFO) }
                            container.log.log("stt_retry", mapOf("since_ms" to elapsed, "attempt" to sttAttempt), LogLevel.INFO)
                            destroyRecognizer(r)
                            sttPending = true // masa tunggu dihitung "sedang dibuat": lepas tombol tidak membatalkan, ketuk kedua masih bisa menghentikan
                            Handler(Looper.getMainLooper()).postDelayed({ if (gen == sttGen) startSpeechToText(isRetry = true, explicitGoogle = decision.explicitGoogle) }, 600)
                        }
                        is SttPolicy.Decision.Show -> {
                            if (decision.message != SttPolicy.Message.PERMISSION) sttFailStreak++
                            message(sttMessageRes(decision.message))
                            sttEnd(r)
                        }
                        SttPolicy.Decision.FallbackKeyboard -> {
                            sttEnd(r)
                            if (container.sessions.controller.value?.activeChannel(Cap.TEXT) != null) {
                                // Cadangan nyata: keyboard HP terbuka dengan kolom terfokus; ikon mikrofon keyboard mendikte, lalu terkirim lewat jalur ketik.
                                sttFailStreak = 0
                                container.log.log("stt_fallback_keyboard", mapOf("stt_error" to error), LogLevel.INFO)
                                message(R.string.msg_voice_fallback_keyboard)
                                mutablePhoneKeyboardTick.value += 1
                            } else {
                                sttFailStreak++
                                message(sttMessageRes(SttPolicy.messageWithoutFallback(failure)))
                            }
                        }
                    }
                }
                override fun onReadyForSpeech(params: android.os.Bundle?) { sttReady = true; ev("ready"); message(R.string.msg_voice_listening) }
                override fun onBeginningOfSpeech() { ev("speech_begin") }
                override fun onRmsChanged(rmsdB: Float) { if (rmsdB > rmsMax) rmsMax = rmsdB }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { ev("speech_end") }
                override fun onPartialResults(partialResults: android.os.Bundle?) { lastPartial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: lastPartial }
                override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
            })
            val tag = java.util.Locale.getDefault().toLanguageTag()
            r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag).putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_500L))
        }
    }

    private fun sttMessageRes(m: SttPolicy.Message) = when (m) {
        SttPolicy.Message.PERMISSION -> R.string.msg_mic_permission
        SttPolicy.Message.NOT_RECOGNISED -> R.string.msg_voice_stt_failed
        SttPolicy.Message.UNAVAILABLE -> R.string.msg_voice_stt_unavailable
    }

    private fun destroyRecognizer(only: SpeechRecognizer? = null) {
        val r = recognizer ?: return
        if (only != null && r !== only) return // callback basi dari recognizer lama tidak boleh menghancurkan yang baru
        recognizer = null
        if (Looper.myLooper() == Looper.getMainLooper()) r.destroy() else Handler(Looper.getMainLooper()).post { r.destroy() }
    }

    /** Sesi dikte selesai (hasil atau kegagalan akhir): lepaskan kunci ketuk dan hancurkan pengenal. Jalur percobaan ulang TIDAK lewat sini supaya kunci bertahan. */
    private fun sttEnd(r: SpeechRecognizer) {
        sttLatched = false; sttLatchJob?.cancel(); sttLatchJob = null
        micLatched = false; latchJob?.cancel(); latchJob = null
        destroyRecognizer(r)
    }

    /** Tekan kedua pada dikte yang terkunci: berhenti mendengarkan dan tunggu hasil (bukan membatalkan). */
    private fun sttStopLatched() {
        sttLatched = false; sttLatchJob?.cancel(); sttLatchJob = null
        micLatched = false; latchJob?.cancel(); latchJob = null
        sttStopPress = true // lepasan tekanan ini tidak boleh mengunci lagi
        val r = recognizer
        if (r != null) r.stopListening() else micStop() // belum ada pengenal (masa tunggu percobaan ulang): batalkan
    }

    override fun micToggle() {
        if (recordJob?.isActive == true || recognizer != null || sttPending) { micStop(); return }
        micDown()
        // TalkBack/Switch Access tidak bisa menahan: rekaman dibatasi waktu supaya tidak berjalan tanpa akhir.
        if (recordJob?.isActive == true) { micLatched = true; latchJob = viewModelScope.launch { delay(MIC_LATCH_MAX_MS); micStop() } }
    }

    private var micPressedAt = 0L
    private var micLatched = false
    private var latchJob: Job? = null

    /**
     * Tombol dilepas. TV baru menjawab sesi suara ±0,9 dtk setelah KEYCODE_SEARCH (terukur di log nyata), jadi ketukan singkat
     * dilepas sebelum TV siap dan sebelumnya membatalkan semuanya. Lepas sebelum sesi mulai = rekaman dikunci sampai ketukan kedua (maks. [MIC_LATCH_MAX_MS]).
     * Pengenalan di HP: ketukan singkat atau lepas sebelum pengenal siap = tetap mendengarkan sampai ketukan kedua ([SttPolicy.onRelease]);
     * hanya tahan-bicara yang sungguhan (siap dan cukup lama) berhenti saat dilepas. Hasil tetap ditunggu (recognizer tidak dihancurkan di sini).
     */
    override fun micUp() {
        if (sttStopPress) { sttStopPress = false; return }
        if (sttPending || recognizer != null) {
            when (SttPolicy.onRelease(sttReady, android.os.SystemClock.elapsedRealtime() - micPressedAt)) {
                SttPolicy.Release.StopListening -> recognizer?.stopListening()
                SttPolicy.Release.Latch -> if (!sttLatched) {
                    sttLatched = true
                    container.log.log("stt_latched", mapOf("ready" to sttReady), LogLevel.DEBUG)
                    message(R.string.msg_voice_latched)
                    sttLatchJob = viewModelScope.launch { delay(MIC_LATCH_MAX_MS); sttLatched = false; sttLatchJob = null; if (recognizer != null) recognizer?.stopListening() else micStop() }
                }
            }
            return
        }
        val early = android.os.SystemClock.elapsedRealtime() - micPressedAt < MIC_LATCH_MS
        if (early && !micLatched && voice == null && recordJob?.isActive == true) {
            micLatched = true
            container.log.log("voice_latched", level = LogLevel.DEBUG)
            message(R.string.msg_voice_latched)
            latchJob = viewModelScope.launch { delay(MIC_LATCH_MAX_MS); micStop() }
            return
        }
        micStop()
    }

    private fun micStop() {
        micLatched = false; latchJob?.cancel(); latchJob = null
        sttLatched = false; sttLatchJob?.cancel(); sttLatchJob = null
        recordJob?.cancel(); recordJob = null
        sttGen++; sttPending = false
        destroyRecognizer()
    }

    /** FR-VOI-003: tidak merekam di latar; dipanggil saat Activity berhenti. */
    fun onAppStopped() { micStop(); holdEnd() }

    // ---------------- onboarding ----------------
    /** Kembali ke pilihan jenis TV (mis. dari panduan Bluetooth yang buntu): memangkas back stack sampai layar Kind. */
    fun backToKind() { if (Screen.Kind !in mutableStack.value) startAddFlow() else while (screen != Screen.Kind && goBack()) Unit }

    fun irRestart() { container.log.log("ir_wizard_restart"); loadBrands() }

    /** Saluran yang dikonfigurasi pada TV aktif (null bila belum ada kontrol): menentukan baris Kesehatan yang relevan. */
    /** Saluran sesi yang berjalan; bila sesi kosong, pakai saluran TV aktif yang tersimpan (TV Bluetooth-saja tidak menampilkan baris Wi-Fi). */
    fun activeChannelTypes(): Set<ChannelType>? =
        container.sessions.controller.value?.statuses()?.map { it.type }?.toSet()?.takeIf { it.isNotEmpty() } ?: storedChannelTypes

    fun hasIrEmitter(): Boolean = container.irTransmitter.hasEmitter
    fun kindCards() = OnboardingModel.cards(container.irTransmitter.hasEmitter, BluetoothAdapter.getDefaultAdapter() != null)

    fun startAddFlow() { mutableStack.value = mutableStack.value.filter { it == Screen.Remote }.ifEmpty { listOf(Screen.Remote) } + Screen.Kind }

    private var chosenKind: TvKind = TvKind.GOOGLE_TV

    /** "Langkah n dari N" untuk layar onboarding berdasarkan jenis TV yang dipilih (UXR-123). */
    fun stepOf(screen: OnboardingStep): Pair<Int, Int> = OnboardingModel.stepOf(chosenKind, screen)

    fun chooseKind(card: TvKindCard) {
        chosenKind = card.kind
        when (OnboardingModel.nextAfterKind(card)) {
            OnboardingStep.DISCOVERY -> { go(Screen.Discovery); startDiscovery() }
            OnboardingStep.IR_WIZARD -> { loadBrands(); go(Screen.IrWizard) }
            OnboardingStep.BLUETOOTH_GUIDE -> { btAttachTvId = null; go(Screen.BluetoothGuide) }
            OnboardingStep.VENDOR_PAIR -> { mutableVendorPair.value = id.byremote.tv.controller.ui.VendorPairUi(); go(Screen.VendorPair) }
            else -> Unit
        }
    }

    private val results = DiscoveryResults()
    private val mutableFound = MutableStateFlow<List<FoundTv>>(emptyList())
    val found: StateFlow<List<FoundTv>> = mutableFound.asStateFlow()
    private val mutableScanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = mutableScanning.asStateFlow()
    private val mutableTimedOut = MutableStateFlow(false)
    val timedOut: StateFlow<Boolean> = mutableTimedOut.asStateFlow()
    private val mutablePorts = MutableStateFlow<String?>(null)
    /** Ringkasan port yang terbuka di TV yang baru diperiksa (alamat IP manual), untuk diagnosis; null bila belum diperiksa. */
    val probePorts: StateFlow<String?> = mutablePorts.asStateFlow()
    private val mutableProbe = MutableStateFlow<ProbeUi?>(null)
    val probe: StateFlow<ProbeUi?> = mutableProbe.asStateFlow()
    private var discoveryJob: Job? = null
    private val discoveredByName = HashMap<String, DiscoveredTv>()

    fun wifiConnected(): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        return caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    @Suppress("DEPRECATION")
    fun ssid(): String? = ctx.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid?.trim('"')?.takeIf { it != "<unknown ssid>" }

    private val mutableDiscoveryPermissionMissing = MutableStateFlow(false)
    /** true bila izin jaringan lokal wajib tetapi belum diberikan (layar Discovery menampilkan pesan + tombol minta izin). */
    val discoveryPermissionMissing: StateFlow<Boolean> = mutableDiscoveryPermissionMissing.asStateFlow()

    private fun missingDiscoveryPermissions(): List<String> =
        DiscoveryPermissions.required(Build.VERSION.SDK_INT, ctx.applicationInfo.targetSdkVersion).filterNot { hasPermission(it) }

    fun grantDiscoveryPermission() {
        missingDiscoveryPermissions().firstOrNull()?.let { mutableEvents.tryEmit(UiEvent.RequestPermission(it)) }
    }

    fun startDiscovery() {
        discoveryJob?.cancel()
        mutableDiscoveryPermissionMissing.value = missingDiscoveryPermissions().isNotEmpty()
        if (mutableDiscoveryPermissionMissing.value) { mutableScanning.value = false; container.log.log("discovery_permission_missing", level = LogLevel.WARN); return }
        mutableTimedOut.value = false; mutableScanning.value = true; mutableProbe.value = null
        discoveryJob = viewModelScope.launch {
            val db = container.database
            val pairedTvs = db.rooms().all().flatMap { r -> db.tvs().byRoom(r.id) }
            val pairedIds = pairedTvs.mapNotNull { it.mdnsId }.toSet()
            val pairedHosts = pairedTvs.filter { it.certFingerprint != null }.mapNotNull { it.lastIp }.toSet()
            launch { delay(DISCOVERY_TIMEOUT_MS); if (mutableFound.value.isEmpty()) { mutableTimedOut.value = true; container.log.log("discovery_timeout", mapOf("seconds" to DISCOVERY_TIMEOUT_MS / 1000), LogLevel.WARN) } }
            try {
                container.log.log("discovery_start")
                container.discovery.discover(diagnose = true).collect { tv ->
                    if (discoveredByName.put(tv.instanceName, tv) == null) container.log.log("discovery_found", mapOf("total" to discoveredByName.size))
                    results.upsert(tv)
                    mutableFound.value = results.listing(pairedIds, pairedHosts).map { FoundTv(it.tv.instanceName, it.tv.displayName, maskHost(it.tv.host), it.alreadyPaired) }
                }
            } catch (e: IllegalArgumentException) { container.log.log("discovery_failed", level = LogLevel.WARN) } catch (e: SecurityException) { container.log.log("discovery_failed", level = LogLevel.WARN) }
            container.log.log("discovery_end", mapOf("total" to discoveredByName.size))
            mutableScanning.value = false
        }
    }

    private fun stopDiscovery() { discoveryJob?.cancel(); mutableScanning.value = false }
    private fun maskHost(h: String) = h.substringBeforeLast('.', h).let { if (h.contains('.')) "$it.x" else h }

    fun probeIp(ip: String) = viewModelScope.launch {
        if (!id.byremote.tv.protocol.LanAddress.isLan(ip)) { mutableProbe.value = ProbeUi.NOT_LAN; return@launch } // izin INTERNET hanya untuk LAN
        mutablePorts.value = null
        // Satu alamat LAN yang diketik pengguna, beberapa port terkenal: untuk melihat layanan apa yang benar-benar ada di TV.
        val open = DIAG_PORTS.map { (port, _) -> async { port to TcpProbe.isOpen(ip, port) } }.awaitAll().filter { it.second }.map { it.first }
        mutablePorts.value = if (open.isEmpty()) "-" else DIAG_PORTS.filter { it.first in open }.joinToString(", ") { "${it.first} (${it.second})" }
        container.log.log("ip_probe_ports", mapOf("open" to open.joinToString(",").ifEmpty { "none" }), LogLevel.INFO)
        if (TvPorts.PAIRING in open) {
            // Beberapa variasi jabat tangan TLS ke TV ini, hasil tiap variasi masuk log (tls_probe). Kunci sementara dihapus lagi.
            try {
                val identity = withContext(Dispatchers.IO) { container.credentials.identityFor(DIAG_TV_ID) }
                try { id.byremote.tv.driver.atv.TlsConnector.diagnose(ip, TvPorts.PAIRING, identity, container.log) }
                finally { withContext(NonCancellable + Dispatchers.IO) { container.credentials.deleteAll(DIAG_TV_ID) } }
            } catch (e: java.security.GeneralSecurityException) { container.log.log("tls_probe_keystore_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN) }
        }
        val r = RemoteServiceProbe.probe { TcpProbe.isOpen(ip, it) }
        mutableProbe.value = when (r) { ProbeResult.Reachable -> ProbeUi.REACHABLE; ProbeResult.SleepingViaWakePort -> ProbeUi.SLEEPING; ProbeResult.NoRemoteService -> ProbeUi.NO_REMOTE_SERVICE; ProbeResult.Unreachable -> ProbeUi.UNREACHABLE }
        if (r == ProbeResult.Reachable) { discoveredByName["manual:$ip"] = DiscoveredTv("manual:$ip", ip, ip, TvPorts.CONTROL, null); pickFound(FoundTv("manual:$ip", ip, maskHost(ip), false)) }
    }

    // ---- pairing
    val pairingModel = PairingCodeModel()
    private val mutablePairing = MutableStateFlow(PairingUi("", null, false, false, ""))
    val pairing: StateFlow<PairingUi> = mutablePairing.asStateFlow()
    private var pairingJob: Job? = null
    private var codeRequest: CompletableDeferred<String?>? = null
    private var pendingTvId: Long? = null

    class PairingUi(val code: String, val error: PairingFailure?, val connectionLost: Boolean, val busy: Boolean, val tvName: String, val retryable: Boolean = false, val lostCause: id.byremote.tv.driver.atv.LostCause? = null)

    private fun publishPairing(lost: Boolean = false, busy: Boolean = false, name: String = mutablePairing.value.tvName, retryable: Boolean = false, cause: id.byremote.tv.driver.atv.LostCause? = null) {
        mutablePairing.value = PairingUi(pairingModel.code, pairingModel.error, lost, busy, name, retryable, cause)
    }

    private var pairTarget: DiscoveredTv? = null
    private var codeWasSubmitted = false

    fun pickFound(tv: FoundTv) {
        val d = discoveredByName[tv.id] ?: return
        stopDiscovery()
        pairingJob?.cancel() // ketuk ganda tidak boleh membuat dua sesi/baris TV
        pairingModel.clear(); publishPairing(name = d.displayName)
        go(Screen.Pairing)
        startPairing(d)
    }

    /** Tombol "Coba lagi" di layar Pairing (koneksi hilang, atau TV menolak sebelum ada kode). */
    fun retryPairing() {
        val d = pairTarget ?: return
        pairingJob?.cancel()
        pairingModel.clear(); publishPairing(name = d.displayName)
        startPairing(d)
    }

    private fun startPairing(d: DiscoveredTv) {
        pairTarget = d
        codeWasSubmitted = false
        pairingJob = viewModelScope.launch {
            val roomId = defaultRoomId()
            val tvId = container.database.tvs().insert(TvEntity(roomId = roomId, name = d.displayName, brand = "", os = "Android TV", lastIp = d.host, macWifi = null, macLan = null, mdnsId = d.instanceName.takeUnless { it.startsWith("manual:") || it == DemoTv.MDNS_ID }, certFingerprint = null))
            pendingTvId = tvId
            val identity = try { withContext(Dispatchers.IO) { container.credentials.identityFor(tvId) } } catch (e: java.security.GeneralSecurityException) { container.log.log("keystore_failed"); abortPairing(tvId); return@launch }
            val outcome = PairingRecovery.cleanupIfCancelled({ forget(tvId) }) { // dibatalkan (Kembali/ketuk ganda/Coba lagi): baris TV setengah jadi tidak boleh tertinggal
                PairingSession("Byremote", container.log).pair(d.host, identity) { rejection ->
                    rejection?.let { pairingModel.onRejected(it); publishPairing() }
                    val deferred = CompletableDeferred<String?>().also { codeRequest = it }
                    deferred.await()
                }
            }
            when (outcome) {
                is PairingOutcome.Paired -> {
                    container.log.log("pairing_paired")
                    val db = container.database
                    db.tvs().get(tvId)?.let { db.tvs().update(it.copy(certFingerprint = outcome.serverFingerprint)) }
                    db.channels().upsert(ChannelEntity(tvId, ChannelType.REMOTE_V2.name, 0, true, System.currentTimeMillis(), 0, null))
                    pendingTvId = tvId
                    finishOnboarding()
                }
                is PairingOutcome.Failed -> {
                    container.log.log("pairing_failed", mapOf("reason" to outcome.reason), LogLevel.WARN)
                    pairingModel.onRejected(outcome.reason)
                    abortPairing(tvId, keepScreen = true)
                    // Sesi pairing sudah selesai: tanpa sesi baru, keypad tampak aktif tetapi tombol Pasangkan tidak berbuat apa-apa.
                    when (PairingRecovery.afterTvRejected(codeWasSubmitted)) {
                        PairingRecovery.Action.RESTART_SESSION -> { publishPairing(); startPairing(d) }
                        PairingRecovery.Action.OFFER_RETRY -> publishPairing(retryable = true)
                    }
                }
                is PairingOutcome.ConnectionLost -> { container.log.log("pairing_connection_lost", mapOf("cause" to outcome.cause), LogLevel.WARN); abortPairing(tvId, keepScreen = true); publishPairing(lost = true, retryable = true, cause = outcome.cause) }
                PairingOutcome.Cancelled -> { container.log.log("pairing_cancelled"); abortPairing(tvId) }
            }
        }
    }

    private suspend fun abortPairing(tvId: Long, keepScreen: Boolean = false) {
        withContext(NonCancellable) { runCatching { forget(tvId) } }
        pendingTvId = null
        if (!keepScreen) { mutableStack.value = mutableStack.value.filter { it != Screen.Pairing } }
    }

    fun pairingKey(c: Char) { if (pairingModel.append(c)) publishPairing() }
    fun pairingBackspace() { pairingModel.backspace(); publishPairing() }
    fun pairingSubmit() {
        if (!pairingModel.canSubmit) return
        val code = pairingModel.code
        val pending = codeRequest ?: return // tidak ada sesi yang menunggu kode: jangan tampil sibuk selamanya
        codeWasSubmitted = true
        publishPairing(busy = true)
        pending.complete(code); codeRequest = null
    }
    private fun cancelPairing() { codeRequest?.complete(null); codeRequest = null; pairingJob?.cancel() }

    private suspend fun defaultRoomId(): Long {
        val db = container.database
        val rooms = db.rooms().all()
        return rooms.firstOrNull()?.id ?: db.rooms().insert(RoomEntity(name = ctx.getString(R.string.room_hint)))
    }

    /** Akhir onboarding: TV yang baru dipasangkan langsung diaktifkan (layar Remote). Ruangan memakai nama bawaan; tidak ada layar tambahan (FR-ONB-001 ≤3 langkah). */
    private suspend fun finishOnboarding() {
        val id = pendingTvId ?: return
        pendingTvId = null
        container.database.tvs().get(id)?.let { activate(it, manualPick = true) } // pengguna baru menyelesaikan pairing: niat menyalakan HID
    }

    // ---- Mode uji (hanya debug)
    val demoEnabled: Boolean get() = BuildConfig.DEBUG
    val demoChannels: StateFlow<Map<ChannelType, Boolean>> get() = container.demo.channelsUp
    val demoFailSends: StateFlow<Boolean> get() = container.demo.failSends

    fun startDemo() = viewModelScope.launch {
        val db = container.database; val room = defaultRoomId()
        val existing = db.tvs().byRoom(room).firstOrNull { it.mdnsId == DemoTv.MDNS_ID }
        val tv = existing ?: TvEntity(roomId = room, name = ctx.getString(R.string.demo_tv_name), brand = "", os = "", lastIp = null, macWifi = null, macLan = null, mdnsId = DemoTv.MDNS_ID, certFingerprint = null)
            .let { it.copy(id = db.tvs().insert(it)) }
        container.log.log("demo_start", level = LogLevel.INFO)
        activate(tv)
    }
    fun demoSetChannel(type: ChannelType, up: Boolean) = container.demo.setChannelUp(type, up)
    fun demoSetFailSends(on: Boolean) { container.demo.failSends.value = on; container.log.log("demo_fail_sends", mapOf("on" to on)) }
    fun demoImeRequest() { mutableImeTick.value += 1; mutableFieldRequested.value = true; container.log.log("demo_ime_request") }

    // ---- Bluetooth
    private val mutableHidProblem = MutableStateFlow<HidProblem?>(null)
    val hidProblem: StateFlow<HidProblem?> = mutableHidProblem.asStateFlow()

    @SuppressLint("MissingPermission")
    private fun isDiscoverableNow(): Boolean = try { ctx.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE } catch (e: SecurityException) { false }

    fun requestDiscoverable() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) { mutableHidProblem.value = HidProblem.PERMISSION_MISSING; return }
        mutableHidProblem.value = null
        container.log.log("bt_discoverable_requested")
        mutableEvents.tryEmit(UiEvent.Launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)))
    }

    /** Izin Bluetooth runtime yang masih kurang (API 31+): CONNECT selalu, ADVERTISE hanya untuk percobaan transport LE. Null bila lengkap. */
    private fun missingBluetoothPermission(transport: String = mutableSettings.value.btTransport): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) return Manifest.permission.BLUETOOTH_CONNECT
        if (transport == "BLE" && !hasPermission(Manifest.permission.BLUETOOTH_ADVERTISE)) return Manifest.permission.BLUETOOTH_ADVERTISE
        return null
    }

    fun grantBluetooth() {
        // Izin Bluetooth runtime baru ada di API 31; di bawahnya izin manifest sudah cukup.
        val missing = missingBluetoothPermission()
        if (missing == null) mutableHidProblem.value = null else mutableEvents.tryEmit(UiEvent.RequestPermission(missing))
    }
    fun onBluetoothPermissionResult(granted: Boolean) {
        val next = if (granted) missingBluetoothPermission() else null
        if (next != null) { mutableEvents.tryEmit(UiEvent.RequestPermission(next)); return } // izin berikutnya (ADVERTISE) setelah CONNECT
        mutableHidProblem.value = if (granted) null else HidProblem.PERMISSION_MISSING
        if (granted && container.sessions.hidRequested) { container.hidManager.start(); container.hidManager.onBluetoothStateChanged(container.hidAdapter.isBluetoothEnabled()) } // HID yang tertunda karena izin dilanjutkan
        if (granted && btPairingJob != null) { btPairingJob?.cancel(); btPairingJob = null; startBluetoothPairing() }
    }

    private var btPairingJob: Job? = null
    private var btWaitingPermission = false

    /**
     * Dipanggil saat panduan Bluetooth terbuka: HP didaftarkan sebagai keyboard/remote HID SEKARANG (bukan baru setelah
     * onboarding), supaya TV yang memasangkan dari sisinya langsung terhubung. Alamat TV diambil dari koneksi masuk itu,
     * jadi pengguna tidak perlu mengetik MAC. Masalah (profil tidak ada, bentrok, izin) dipetakan ke [HidProblem].
     */
    /**
     * HP tanpa profil HID klasik (log nyata: getProfileProxy "started=true" tetapi layanan tidak pernah menjawab): beralih ke transport
     * Bluetooth LE (HOGP), yang tidak memakai profil itu, lalu mengulang pemasangan. Meminta izin iklan bila perlu.
     */
    fun tryBluetoothLe() {
        container.log.log("bt_try_le")
        stopBluetoothPairing()
        container.hidManager.stop()
        mutableHidProblem.value = null
        updateSettings(mutableSettings.value.copy(btTransport = "BLE"))
        startBluetoothPairing()
    }

    fun startBluetoothPairing() {
        if (btWaitingPermission && missingBluetoothPermission() == null) { btPairingJob?.cancel(); btPairingJob = null; btWaitingPermission = false } // izin diberikan lewat Pengaturan sistem
        if (btPairingJob?.isActive == true) return
        if (missingBluetoothPermission() != null) {
            btPairingJob = Job() // penanda: lanjutkan otomatis setelah izin diberikan
            btWaitingPermission = true
            mutableHidProblem.value = HidProblem.PERMISSION_MISSING
            return
        }
        mutableHidProblem.value = null
        container.log.log("bt_pairing_start")
        container.sessions.hidRequested = true // HID dinyalakan pengguna: layanan latar tidak berhenti karena idle selama sakelar menyala
        if (mutableSettings.value.hidAlwaysOn) ConnectionService.start(ctx)
        if (mutableSettings.value.btTransport == "BLE") message(R.string.msg_ble_advertising)
        container.hidManager.start()
        container.hidManager.onBluetoothStateChanged(container.hidAdapter.isBluetoothEnabled())
        // Klasik: TV yang sedang "Mencari aksesori" hanya melihat perangkat yang terlihat (discoverable). LE memakai iklan, tidak butuh ini.
        if (mutableSettings.value.btTransport != "BLE" && !isDiscoverableNow()) requestDiscoverable()
        btPairingJob = viewModelScope.launch {
            container.hidManager.state.collect { s ->
                when (s) {
                    is HidState.Connected -> {
                        // TV yang dipilih pengguna: sambungan dari perangkat lain tidak boleh disimpan sebagai TV ini.
                        val expected = mutableBtPicker.value.busyAddress
                        if (expected != null && !expected.equals(s.address, ignoreCase = true)) {
                            container.log.log("bt_pairing_wrong_peer", level = LogLevel.WARN)
                            return@collect
                        }
                        // BLE: HID host Android memutus lalu menyambung ulang beberapa detik setelah berlangganan (log: lived_ms=1564), jadi tidak ada
                        // tunggu stabil dan tidak ada disconnect. Klasik: TV bisa menerima lalu langsung memutus (8-46 ms), jadi harus bertahan dulu.
                        val transport = mutableSettings.value.btTransport
                        val dropped = if (BtEntryPolicy.requiresStableLink(transport)) withTimeoutOrNull(BT_STABLE_MS) { container.hidManager.state.first { it !is HidState.Connected } } else null
                        if (dropped != null) {
                            container.log.log("bt_pairing_unstable", mapOf("to" to dropped::class.simpleName), LogLevel.WARN)
                            container.hidManager.disconnect() // hentikan sambung-ulang tanpa akhir
                            mutableBtPicker.value = mutableBtPicker.value.copy(busyAddress = null, error = BtPickError.PEER_DROPPED)
                        } else {
                            container.log.log("bt_pairing_connected", mapOf("transport" to transport)); val job = btPairingJob; btPairingJob = null; connectBluetooth(s.address); job?.cancel()
                        }
                    }
                    HidState.ProfileUnavailable -> mutableHidProblem.value = HidProblem.PROFILE_UNAVAILABLE
                    HidState.RegisterConflict -> { mutableHidProblem.value = HidProblem.REGISTER_CONFLICT; autoBleFallback() }
                    HidState.Registered, HidState.Registering -> if (mutableHidProblem.value != HidProblem.PERMISSION_MISSING) mutableHidProblem.value = null
                    else -> Unit
                }
            }
        }
    }

    fun stopBluetoothPairing() { btPairingJob?.cancel(); btPairingJob = null; btScanJob?.cancel(); btScanJob = null; btPickJob?.cancel(); btPickJob = null }

    // ---- pemilih TV Bluetooth: cari, pasangkan, sambungkan (HP yang memulai, seperti aplikasi remote Bluetooth lain)
    private val mutableBtPicker = MutableStateFlow(BtPickerUi())
    val btPicker: StateFlow<BtPickerUi> = mutableBtPicker.asStateFlow()
    private var btScanJob: Job? = null
    private var btPickJob: Job? = null

    /** Dipanggil saat panduan terbuka: perangkat yang sudah dipasangkan langsung tampil; pencarian menyusul bila diizinkan. */
    fun btRefresh() {
        val old = mutableBtPicker.value
        val busy = btPickJob?.isActive == true // pemilihan yang berjalan (mis. setelah rotasi layar) tidak boleh kehilangan statusnya
        mutableBtPicker.value = BtPickerUi(devices = BtPicker.arrange(container.btDevices.bonded()), needsScanPermission = container.btDevices.scanSupported() && !container.btDevices.canScan(), scanAvailable = container.btDevices.scanSupported(),
            busyAddress = if (busy) old.busyAddress else null, waitingForTv = busy && old.waitingForTv, error = if (busy) old.error else null)
    }

    /** Membuka Pengaturan Bluetooth sistem: tempat "Lepas pemasangan" untuk pairing lama yang rusak. */
    /** Penerima LE yang baru terpasang (bond): panduan LE menawarkan membuka remote walau penerima belum menyambung sebagai perangkat input. */
    val lePeer: StateFlow<String?> get() = container.btEvents.lastBonded
    private val mutableHidSupport = MutableStateFlow<id.byremote.tv.controller.HidSupportUi>(id.byremote.tv.controller.HidSupportUi.Idle)
    val hidSupport: StateFlow<id.byremote.tv.controller.HidSupportUi> = mutableHidSupport.asStateFlow()
    private var hidSupportJob: Job? = null

    /**
     * Cek dukungan Bluetooth HID. Bila sesi Bluetooth aplikasi sudah punya hasil (terdaftar, atau gagal), hasil itu dipakai langsung
     * karena probe kedua akan berebut profil dengan sesi itu; selain itu probe terpisah dijalankan.
     */
    fun checkHidSupport() {
        if (hidSupportJob?.isActive == true) return
        mutableHidSupport.value = id.byremote.tv.controller.HidSupportUi.Running
        hidSupportJob = viewModelScope.launch {
            try {
                val hid = container.hidManager
                val live: id.byremote.tv.controller.HidSupportVerdict? = when (hid.state.value) {
                    HidState.Registered, is HidState.Connecting, is HidState.Connected, is HidState.Disconnecting -> id.byremote.tv.controller.HidSupportVerdict.SUPPORTED
                    HidState.ProxyBinding, HidState.Registering -> id.byremote.tv.controller.HidSupportVerdict.SESSION_BUSY
                    // Kegagalan sesi lama bukan vonis dukungan HP (aplikasi lain bisa memegang profil, atau Bluetooth lambat): sesi dihentikan dan probe dijalankan.
                    HidState.ProfileUnavailable, HidState.RegisterConflict -> { hid.stop(); null }
                    else -> null
                }
                val verdict = live ?: probeWithSessionGuard()
                container.log.log("hid_support_checked", mapOf("verdict" to verdict.name, "live" to (live != null)))
                mutableHidSupport.value = id.byremote.tv.controller.HidSupportUi.Done(id.byremote.tv.controller.HidSupportReport(verdict, Build.VERSION.SDK_INT, "${Build.MANUFACTURER} ${Build.MODEL}", fromLiveSession = live != null))
            } finally {
                // Dibatalkan (layar ditutup/di-reset): jangan tertinggal di "Menguji" selamanya.
                if (mutableHidSupport.value == id.byremote.tv.controller.HidSupportUi.Running) mutableHidSupport.value = id.byremote.tv.controller.HidSupportUi.Idle
            }
        }
    }

    /** Probe dibatalkan bila sesi Bluetooth aplikasi mulai di tengah jalan, supaya keduanya tidak berebut profil HID. */
    private suspend fun probeWithSessionGuard(): id.byremote.tv.controller.HidSupportVerdict = kotlinx.coroutines.coroutineScope {
        val probe = async { container.hidSupportProbe.run() }
        val guard = launch { container.hidManager.state.first { it != HidState.Idle && it != HidState.BluetoothOff }; probe.cancel() }
        try { probe.await() } catch (e: kotlinx.coroutines.CancellationException) {
            if (!isActive) throw e // pembatalan dari luar diteruskan; hanya pembatalan oleh guard yang menjadi SESSION_BUSY
            id.byremote.tv.controller.HidSupportVerdict.SESSION_BUSY
        } finally { guard.cancel() }
    }
    // ---- Mode root (percobaan; hanya build debug, rilis memakai pengganti kosong)
    data class RootUi(val busy: Boolean = false, val lines: List<String> = emptyList())
    private val mutableRoot = MutableStateFlow(RootUi())
    val rootUi: StateFlow<RootUi> = mutableRoot.asStateFlow()
    val rootSupported: Boolean get() = container.rootAssistant.supported

    private fun runRoot(step: String, block: suspend () -> id.byremote.tv.root.RootResult) {
        if (mutableRoot.value.busy) return
        container.log.log("root_step", mapOf("step" to step))
        mutableRoot.value = RootUi(busy = true, lines = listOf("$step ..."))
        viewModelScope.launch {
            try { mutableRoot.value = RootUi(busy = true, lines = block().lines) } finally { mutableRoot.value = mutableRoot.value.copy(busy = false) }
        }
    }
    fun rootDiagnose() = runRoot("diagnosis") { container.rootAssistant.diagnose() }
    fun rootEnable() = runRoot("aktifkan HID Device") {
        container.hidManager.stop() // sesi HID aplikasi dilepas dulu: Bluetooth akan dimulai ulang
        val r = container.rootAssistant.enableHidDevice()
        if (!r.ok) r else id.byremote.tv.root.RootResult(true, r.lines + "cek dukungan HID setelahnya: ${container.hidSupportProbe.run().name}")
    }
    fun rootRestore() = runRoot("kembalikan HID Device") { container.hidManager.stop(); container.rootAssistant.restoreHidDevice() }

    fun resetHidSupport() { hidSupportJob?.cancel(); mutableHidSupport.value = id.byremote.tv.controller.HidSupportUi.Idle }
    fun requestHidSupportPermission() { mutableEvents.tryEmit(UiEvent.RequestPermission(Manifest.permission.BLUETOOTH_CONNECT)) }

    /** Pilihan pengguna: perangkat ini dianggap TV/kotak TV/host/ponsel/audio (null = otomatis); daftar langsung disegarkan. */
    fun btSetKind(address: String, kind: id.byremote.tv.controller.ui.BtDeviceKind?) { container.btDevices.setKind(address, kind); btRefresh() }

    fun btOpenSettings() { mutableEvents.tryEmit(UiEvent.Launch(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))) }

    fun btScan() {
        if (!container.btDevices.scanSupported()) return
        if (!container.btDevices.canScan()) { mutableEvents.tryEmit(UiEvent.RequestPermission(Manifest.permission.BLUETOOTH_SCAN)); return }
        btScanJob?.cancel()
        mutableBtPicker.value = mutableBtPicker.value.copy(scanning = true, needsScanPermission = false, error = null)
        btScanJob = viewModelScope.launch {
            val found = ArrayList<BtDeviceItem>()
            try {
                withTimeoutOrNull(BT_SCAN_MS) {
                    container.btDevices.scan().collect {
                        found += it
                        mutableBtPicker.value = mutableBtPicker.value.copy(devices = BtPicker.arrange(mutableBtPicker.value.devices + it))
                    }
                }
            } finally {
                container.log.log("bt_scan_done", mapOf("found" to found.size))
                mutableBtPicker.value = mutableBtPicker.value.copy(scanning = false)
            }
        }
    }

    fun onBluetoothScanResult(granted: Boolean) {
        mutableBtPicker.value = mutableBtPicker.value.copy(needsScanPermission = !granted)
        if (granted) btScan()
    }

    /** Memasangkan (bila perlu) lalu menyambung sebagai remote HID ke perangkat yang dipilih; berhasil = layar Remote. */
    fun btPick(address: String) {
        if (mutableBtPicker.value.busyAddress != null) return
        btScanJob?.cancel()
        mutableBtPicker.value = mutableBtPicker.value.copy(busyAddress = address, scanning = false, error = null)
        btPickJob = viewModelScope.launch {
            val bonded = container.btDevices.pair(address).first()
            if (bonded != id.byremote.tv.android.BondResult.BONDED) {
                container.log.log("bt_pick_pair_failed", level = LogLevel.WARN)
                mutableBtPicker.value = mutableBtPicker.value.copy(busyAddress = null, error = BtPickError.PAIR_FAILED)
                return@launch
            }
            val hostConnect = mutableSettings.value.btHostConnect
            if (hostConnect) {
                container.log.log("bt_pick_wait_tv")
                mutableBtPicker.value = mutableBtPicker.value.copy(waitingForTv = true)
            } else {
                container.log.log("bt_pick_connect")
                container.hidManager.connect(address)
            }
            // Berhasil = collector startBluetoothPairing melihat Connected dan membuka layar Remote; di sini hanya batas waktu.
            val connected = withTimeoutOrNull(if (hostConnect) BT_WAIT_TV_MS else BT_CONNECT_MS) { container.hidManager.state.first { it is HidState.Connected && it.address.equals(address, ignoreCase = true) } }
            if (connected == null) {
                container.log.log("bt_pick_connect_failed", mapOf("state" to container.hidManager.state.value::class.simpleName), LogLevel.WARN)
                mutableBtPicker.value = mutableBtPicker.value.copy(busyAddress = null, waitingForTv = false, error = BtPickError.CONNECT_FAILED)
            }
        }
    }

    private fun btEntryName() = TvNaming.bluetoothEntry(activeTv?.name, ctx.getString(R.string.chip_bluetooth))

    /** TV yang sedang dipakai (mis. sudah dipasangkan lewat Wi-Fi) mendapat saluran Bluetooth HID, bukan TV baru bernama "Bluetooth". */
    var btAttachTvId: Long? = null

    fun startBluetoothForActiveTv() {
        btAttachTvId = null // entri Bluetooth terpisah dari TV Wi-Fi
        container.hidManager.stop() // sambungan HID lama (TV lain) tidak boleh dianggap hasil pemasangan ini
        container.sessions.hidRequested = false
        container.log.log("bt_setup_for_active", mapOf("attach" to (btAttachTvId != null)))
        go(Screen.BluetoothGuide)
    }

    fun connectBluetooth(mac: String) = viewModelScope.launch {
        val db = container.database
        // Satu TV = satu entri: tanpa pilihan eksplisit, Bluetooth ditaruh di bawah TV aktif yang sudah punya saluran Wi-Fi/vendor/IR (nama sama), bukan entri baru "Bluetooth".
        val attach = btAttachTvId // Wi-Fi dan Bluetooth sengaja entri TERPISAH (permintaan pengguna 16 Des: digabung memicu galat); hanya penempelan eksplisit yang menggabung
        btAttachTvId = null
        if (attach != null && db.tvs().get(attach) != null) {
            db.channels().upsert(ChannelEntity(attach, ChannelType.BT_HID.name, 1, true, null, 0, "mac=$mac"))
            container.log.log("bt_channel_attached")
            pendingTvId = attach
            finishOnboarding()
            openTouchpadIfTouchpadType()
            return@launch
        }
        val (tvId, _) = ensureBtEntry(mac)
        pendingTvId = tvId
        finishOnboarding()
        openTouchpadIfTouchpadType()
    }

    /** Mencegah dua jalur (pairing dan entri otomatis) membuat entri ganda untuk perangkat yang sama. */
    private val btEntryMutex = kotlinx.coroutines.sync.Mutex()

    /**
     * Entri Bluetooth-saja untuk perangkat [mac]: dipakai ulang bila alamat atau nama perangkat cocok ([BtPeerIdentity]), selain itu entri BARU
     * bernama perangkat itu (bukan menumpang entri TV lain). Mengembalikan id entri dan apakah baru dibuat. Saluran BT_HID diperbarui ke [mac].
     */
    private suspend fun ensureBtEntry(mac: String): Pair<Long, Boolean> = btEntryMutex.withLock {
        val db = container.database
        val label = ctx.getString(R.string.chip_bluetooth)
        val peerName = withContext(Dispatchers.IO) { container.btDevices.nameOf(mac) }
        val candidates = db.tvs().bluetoothOnly().map { tv ->
            BtPeerIdentity.Candidate(tv.id, tv.name, db.channels().forTv(tv.id).filter { it.type == ChannelType.BT_HID.name }.mapNotNull { BtEntryPolicy.macOf(it.config) }.toSet())
        }
        val found = BtPeerIdentity.find(candidates, mac, peerName, " ($label)")
        val channel = { id: Long -> ChannelEntity(id, ChannelType.BT_HID.name, 1, true, null, 0, "mac=$mac") }
        if (found != null) {
            db.channels().upsert(channel(found))
            container.log.log("bt_entry_reused", mapOf("tv" to found))
            return@withLock found to false
        }
        val name = if (peerName != null) TvNaming.bluetoothEntry(peerName, label) else btEntryName()
        val id = db.tvs().insert(TvEntity(roomId = defaultRoomId(), name = name, brand = "", os = "", lastIp = null, macWifi = null, macLan = null, mdnsId = null, certFingerprint = null))
        db.channels().upsert(channel(id))
        container.log.log("bt_entry_created", mapOf("tv" to id, "named" to (peerName != null)))
        id to true
    }

    /**
     * Perangkat BLE yang tersambung di luar alur pairing (mis. HP lain memasangkan dari sisi mereka) otomatis mendapat entri sendiri.
     * Entri baru diaktifkan hanya bila layar sekarang Remote atau panduan Bluetooth; entri yang sudah ada tidak pernah memindahkan layar.
     */
    private fun startBtAutoEntry() = viewModelScope.launch {
        kotlinx.coroutines.yield() // properti di bawah blok init sudah terisi saat kolektor mulai
        container.hidManager.state.collect { s ->
            if (s !is HidState.Connected || mutableSettings.value.btTransport != "BLE") return@collect
            if (btPairingJob?.isActive == true) return@collect // alur pairing yang membuat entri
            // Hanya saat HID memang diminta dan host sudah terpasang (bond): perangkat BLE sembarang yang menyambung ke iklan terbuka tidak mendapat entri.
            val bonded = withContext(Dispatchers.IO) { container.btDevices.itemOf(s.address)?.bonded == true }
            if (!ServiceIdlePolicy.mayAutoCreateEntry(container.sessions.hidRequested, bonded)) { container.log.log("bt_auto_entry_skipped", mapOf("requested" to container.sessions.hidRequested, "bonded" to bonded), LogLevel.DEBUG); return@collect }
            val (id, created) = ensureBtEntry(s.address)
            if (!created) return@collect
            container.log.log("bt_auto_entry", mapOf("tv" to id))
            val name = container.database.tvs().get(id)?.name.orEmpty()
            message(R.string.msg_bt_device_added, name)
            if (screen == Screen.Remote || screen == Screen.BluetoothGuide) { pendingTvId = id; finishOnboarding() }
        }
    }

    /** Jenis perangkat Touchpad: setelah tersambung layar touchpad langsung dibuka (mode kursor), karena tidak ada tombol lain. */
    private fun openTouchpadIfTouchpadType() { if (mutableSettings.value.btSubclass == "TOUCHPAD") go(Screen.Touchpad) }

    // ---- wizard IR
    private val mutableIr = MutableStateFlow<IrWizardUi>(IrWizardUi.PickBrand(emptyList()))
    val irWizard: StateFlow<IrWizardUi> = mutableIr.asStateFlow()
    private var wizard: CodeTrialWizard? = null
    private var foundCandidateLabel: String? = null

    /** Jalan keluar dari pencarian kosong: pindah ke pemasangan IR tanpa mundur ke awal. */
    fun useIrInstead() { stopDiscovery(); container.log.log("ui_use_ir_instead"); loadBrands(); go(Screen.IrWizard) }

    private fun loadBrands() {
        if (!container.irTransmitter.hasEmitter) { mutableIr.value = IrWizardUi.NoEmitter; return }
        val brands = ctx.assets.list("tv")?.sorted().orEmpty()
        mutableIr.value = IrWizardUi.PickBrand(brands)
    }

    /**
     * Merek tidak ada di basis data (mis. Polytron): uji SEMUA kode bawaan. Banyak pabrik TV memakai protokol dan alamat yang
     * sama, jadi kode merek lain kadang cocok; pengguna yang menilai kode mana yang membuat TV bereaksi. Pasangan pola
     * identik hanya diuji sekali (IrCandidates), jadi daftar jauh lebih pendek daripada jumlah berkas.
     */
    fun irAllBrands() {
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                ctx.assets.list("tv").orEmpty().sorted().flatMap { brand ->
                    ctx.assets.list("tv/$brand").orEmpty().filter { it.endsWith(".ir") }.map { f ->
                        val path = "tv/$brand/$f"
                        path to FlipperIrParser.parse(ctx.assets.open(path).bufferedReader().use { it.readText() })
                    }
                }
            }
            val w = CodeTrialWizard(IrCandidates.from(files))
            wizard = w
            publishWizard(w)
            container.log.log("ir_wizard_all_brands", mapOf("files" to files.size, "emitter" to container.irTransmitter.hasEmitter))
        }
    }

    fun irBrand(brand: String) {
        val files = ctx.assets.list("tv/$brand").orEmpty().filter { it.endsWith(".ir") }.map { f ->
            val path = "tv/$brand/$f"
            path to FlipperIrParser.parse(ctx.assets.open(path).bufferedReader().use { it.readText() })
        }
        wizard = CodeTrialWizard(IrCandidates.from(files)).also { publishWizard(it); container.log.log("ir_wizard_brand", mapOf("brand" to brand, "files" to files.size, "emitter" to container.irTransmitter.hasEmitter)) }
    }

    private fun publishWizard(w: CodeTrialWizard) {
        mutableIr.value = when (val s = w.state) {
            is CodeTrialWizard.State.Testing -> IrWizardUi.Testing(s.candidateIndex, s.total, s.step == CodeTrialWizard.Step.VOL_UP)
            is CodeTrialWizard.State.Found -> { foundCandidateLabel = s.candidate.label; IrWizardUi.Found }
            CodeTrialWizard.State.Exhausted -> IrWizardUi.Exhausted
        }
    }

    fun irSend() {
        val p = wizard?.currentPattern() ?: return
        viewModelScope.launch {
            val r = container.irSender.send(p)
            // Hasil pengiriman dulu dibuang: tanpa emitter atau pola ditolak, pengguna menekan "Kirim" tanpa umpan balik apa pun.
            container.log.log("ir_wizard_send", mapOf("result" to r::class.simpleName), if (r == SendResult.Sent) LogLevel.INFO else LogLevel.WARN)
            if (r != SendResult.Sent) message(R.string.msg_ir_send_failed)
        }
    }
    fun irWorked() { wizard?.let { container.log.log("ir_wizard_answer", mapOf("worked" to true)); it.answer(true); publishWizard(it) } }
    fun irNext() { wizard?.let { container.log.log("ir_wizard_answer", mapOf("worked" to false)); it.answer(false); publishWizard(it) } }

    private var irFinishing = false
    fun irFinish() = viewModelScope.launch {
        if (irFinishing) return@launch // ketuk ganda tidak boleh menyimpan dua TV IR
        irFinishing = true
        try { irFinishInner() } finally { irFinishing = false }
    }

    private suspend fun irFinishInner() {
        val label = foundCandidateLabel ?: return
        val db = container.database
        val tvId = db.tvs().insert(TvEntity(roomId = defaultRoomId(), name = ctx.getString(R.string.chip_ir), brand = label.split('/').getOrElse(1) { "" }, os = "", lastIp = null, macWifi = null, macLan = null, mdnsId = null, certFingerprint = null))
        db.channels().upsert(ChannelEntity(tvId, ChannelType.IR.name, 2, true, null, 0, "ir=$label"))
        pendingTvId = tvId
        finishOnboarding()
    }

    // ---------------- kesehatan ----------------
    private val mutableHealth = MutableStateFlow<List<HealthRow>>(emptyList())
    val health: StateFlow<List<HealthRow>> = mutableHealth.asStateFlow()
    private val mutableLatency = MutableStateFlow<String?>(null)
    val latency: StateFlow<String?> = mutableLatency.asStateFlow()
    private val mutableTestRunning = MutableStateFlow(false)
    val testRunning: StateFlow<Boolean> = mutableTestRunning.asStateFlow()

    private var healthJob: Job? = null
    @Volatile private var storedChannelTypes: Set<ChannelType>? = null

    fun refreshHealth() { healthJob?.cancel(); healthJob = viewModelScope.launch { computeHealth() } }

    private suspend fun computeHealth() {
        val bt = BluetoothAdapter.getDefaultAdapter()
        val pm = ctx.getSystemService(PowerManager::class.java)
        val hidState = container.hidManager.state.value
        val tv = activeTv
        storedChannelTypes = tv?.let { t -> container.database.channels().forTv(t.id).mapNotNull { c -> ChannelType.entries.firstOrNull { it.name == c.type } }.toSet().takeIf { it.isNotEmpty() } }
        val inputs = HealthInputs(
            wifiConnected = wifiConnected(), phoneIp = phoneIp(), tvIp = tv?.lastIp, tvFoundByDiscovery = null,
            notificationsGranted = Build.VERSION.SDK_INT < 33 || hasPermission(Manifest.permission.POST_NOTIFICATIONS),
            bluetoothPermissionGranted = Build.VERSION.SDK_INT < 31 || hasPermission(Manifest.permission.BLUETOOTH_CONNECT),
            microphoneGranted = hasPermission(Manifest.permission.RECORD_AUDIO),
            bluetoothEnabled = bt?.isEnabled == true,
            hidProfileAvailable = when (hidState) { id.byremote.tv.driver.bthid.HidState.ProfileUnavailable -> false; id.byremote.tv.driver.bthid.HidState.Idle, id.byremote.tv.driver.bthid.HidState.ProxyBinding -> null; else -> true },
            hidRegisterConflict = hidState == id.byremote.tv.driver.bthid.HidState.RegisterConflict,
            irEmitterPresent = container.irTransmitter.hasEmitter,
            batteryOptimizationIgnored = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true,
            powerSaveActive = pm?.isPowerSaveMode == true,
            networkChecksApply = activeChannelTypes().let { it == null || ChannelType.REMOTE_V2 in it },
        )
        mutableHealth.value = HealthChecks.evaluate(inputs)
        // Baris "TV ditemukan" membutuhkan discovery beberapa detik: tampil dulu sebagai tidak diketahui, lalu diperbarui.
        if (tv != null && inputs.wifiConnected && inputs.networkChecksApply) {
            val found = try { TvPresence.isVisible(tv.mdnsId, tv.lastIp, container.discovery.discover()) } catch (e: SecurityException) { null } catch (e: IllegalArgumentException) { null }
            mutableHealth.value = HealthChecks.evaluate(inputs.copy(tvFoundByDiscovery = found))
        }
    }

    @Suppress("DEPRECATION")
    private fun phoneIp(): String? {
        val ip = ctx.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ipAddress ?: return null
        if (ip == 0) return null
        return "${ip and 0xFF}.${ip shr 8 and 0xFF}.${ip shr 16 and 0xFF}.${ip shr 24 and 0xFF}"
    }

    fun fix(row: HealthRow) {
        val intent = when (row.fix) {
            FixAction.OPEN_WIFI_SETTINGS -> Intent(AndroidSettings.ACTION_WIFI_SETTINGS)
            FixAction.OPEN_BLUETOOTH_SETTINGS -> Intent(AndroidSettings.ACTION_BLUETOOTH_SETTINGS)
            FixAction.OPEN_BATTERY_SETTINGS -> Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            FixAction.OPEN_POWER_SAVE_SETTINGS -> Intent(AndroidSettings.ACTION_BATTERY_SAVER_SETTINGS)
            FixAction.OPEN_APP_SETTINGS -> Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
            FixAction.REQUEST_PERMISSION -> { requestPermissionFor(row); return }
            FixAction.RUN_DISCOVERY -> { go(Screen.Discovery); startDiscovery(); return }
            FixAction.NONE -> return
        }
        mutableEvents.tryEmit(UiEvent.Launch(intent))
    }

    private fun requestPermissionFor(row: HealthRow) {
        val p = when (row.item) {
            id.byremote.tv.controller.ui.HealthItem.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else return
            id.byremote.tv.controller.ui.HealthItem.BLUETOOTH_PERMISSION -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else return
            id.byremote.tv.controller.ui.HealthItem.MICROPHONE -> Manifest.permission.RECORD_AUDIO
            else -> return
        }
        mutableEvents.tryEmit(UiEvent.RequestPermission(p))
    }

    /** Latensi didekati dengan waktu sambung TCP ke port kontrol (20 percobaan); bukan ping protokol [Opini]. */
    fun testConnection() = viewModelScope.launch {
        if (mutableTestRunning.value) return@launch
        val tv = activeTv?.let { container.database.tvs().get(it.id) ?: it } // IP bisa diperbarui sesi tanpa memperbarui activeTv
        val host = tv?.lastIp
        if (host == null) { mutableLatency.value = ctx.getString(R.string.health_latency_none); return@launch }
        mutableTestRunning.value = true
        try {
            val samples = ArrayList<id.byremote.tv.controller.ui.ProbeSample>()
            repeat(DIAG_SAMPLES) { samples += id.byremote.tv.driver.atv.tcpSample(host, TvPorts.CONTROL, DIAG_TIMEOUT_MS); kotlinx.coroutines.delay(DIAG_GAP_MS) }
            val mdns = try { TvPresence.isVisible(tv.mdnsId, tv.lastIp, container.discovery.discover(), DIAG_MDNS_MS) } catch (e: SecurityException) { null } catch (e: IllegalArgumentException) { null }
            val sameSubnet = container.wifiBinding.sameSubnet(host)
            val d = id.byremote.tv.controller.ui.ConnectionDiagnosis.analyze(samples, mdns, sameSubnet)
            container.log.log("conn_diag", mapOf("verdict" to d.verdict.name, "ok" to d.ok, "total" to d.total, "min_ms" to d.minMs, "median_ms" to d.medianMs, "max_ms" to d.maxMs,
                "top_error" to d.topError, "mdns" to mdns, "same_subnet" to sameSubnet), LogLevel.INFO)
            val verdictText = ctx.getString(when (d.verdict) {
                id.byremote.tv.controller.ui.ConnVerdict.HEALTHY -> R.string.diag_healthy
                id.byremote.tv.controller.ui.ConnVerdict.SLOW -> R.string.diag_slow
                id.byremote.tv.controller.ui.ConnVerdict.INTERMITTENT -> R.string.diag_intermittent
                id.byremote.tv.controller.ui.ConnVerdict.TV_SILENT -> R.string.diag_tv_silent
                id.byremote.tv.controller.ui.ConnVerdict.SERVICE_DOWN -> R.string.diag_service_down
                id.byremote.tv.controller.ui.ConnVerdict.TV_NOT_FOUND -> R.string.diag_tv_not_found
                id.byremote.tv.controller.ui.ConnVerdict.DIFFERENT_SUBNET -> R.string.diag_different_subnet
                id.byremote.tv.controller.ui.ConnVerdict.NO_DATA -> R.string.health_latency_none
            })
            val detail = if (d.total == 0) "" else "\n" + ctx.getString(R.string.diag_detail, d.ok, d.total, d.minMs, d.medianMs, d.maxMs, d.topError ?: "-")
            mutableLatency.value = verdictText + detail
        } finally { mutableTestRunning.value = false }
    }

    // ---------------- log sistem ----------------
    /** Baris log pada level ≥ [min], berurutan waktu. */
    fun logLines(min: LogLevel): List<String> = container.log.lines(min)

    private fun systemInfo(): SystemInfo {
        val bt = try { BluetoothAdapter.getDefaultAdapter()?.isEnabled } catch (_: SecurityException) { null }
        val s = mutableSettings.value
        return SystemInfo(
            appVersion = BuildConfig.VERSION_NAME, buildId = "${BuildConfig.GIT_ID} (${if (BuildConfig.DEBUG) "debug" else "release"})", versionCode = BuildConfig.VERSION_CODE, sdk = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER, model = Build.MODEL, locale = java.util.Locale.getDefault().toLanguageTag(),
            permissions = buildMap {
                put("RECORD_AUDIO", hasPermission(Manifest.permission.RECORD_AUDIO))
                if (Build.VERSION.SDK_INT >= 31) put("BLUETOOTH_CONNECT", hasPermission(Manifest.permission.BLUETOOTH_CONNECT))
                if (Build.VERSION.SDK_INT >= 33) put("POST_NOTIFICATIONS", hasPermission(Manifest.permission.POST_NOTIFICATIONS))
            },
            wifiConnected = wifiConnected(), bluetoothOn = bt, hasIrEmitter = container.irTransmitter.hasEmitter,
            channels = container.sessions.controller.value?.statuses().orEmpty(),
            settings = mapOf("theme" to s.theme.name, "buttonSize" to s.buttonSize.name, "defaultNav" to s.defaultNav.name, "physicalVolumeKeys" to "${s.physicalVolumeKeys}",
                "notificationActions" to "${s.notificationActions}", "verboseLog" to "${s.verboseLog}", "btCompat" to "${s.btCompat}", "btSubclass" to s.btSubclass, "btHostConnect" to "${s.btHostConnect}", "btTransport" to s.btTransport, "voicePhone" to "${s.voicePhone}",
                "touchpadSensitivity" to "${s.touchpadSensitivity}", "swipeThresholdDp" to "${s.swipeThresholdDp}", "highContrast" to "${s.highContrast}"),
            flags = mutableFlags.value.toString(),
            environment = EnvSnapshot.flat(container.context),
            tv = activeTvSummary(),
        )
    }

    /** Ringkasan sesi TV aktif untuk laporan: dari status mesin Remote v2 dan orkestrator; tidak memuat aplikasi yang sedang diputar. */
    private fun activeTvSummary(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val tvId = container.sessions.activeTvId ?: return out
        out["tv_id"] = tvId.toString()
        val session = container.sessions.session
        out["remote_v2_link"] = session?.link?.value?.let { it::class.simpleName ?: "?" } ?: "none"
        session?.remote?.value?.let { r ->
            r.deviceInfo?.let { out["tv_vendor"] = it.vendor; out["tv_model"] = it.model; out["remote_service_version"] = it.appVersion }
            out["features_active"] = r.activeFeatures.toString()
            out["tv_started"] = r.started.toString(); out["tv_on"] = r.isOn.toString()
            r.volume?.let { out["tv_volume"] = "${it.level}/${it.max} muted=${it.muted}" }
        }
        container.sessions.controller.value?.let { c ->
            for (cap in Cap.entries) c.activeChannel(cap)?.let { out["channel_${cap.name.lowercase()}"] = it.name }
        }
        return out
    }

    private fun report(): String = SystemReport.render(systemInfo(), System.currentTimeMillis(), container.log.lines())

    /** Papan klip dibatasi (transaksi Binder ±1 MB): hanya awal laporan (header + log terbaru); berkas bagikan memuat semuanya. */
    fun copyReport() { mutableEvents.tryEmit(UiEvent.CopyToClipboard(report().take(CLIPBOARD_MAX_CHARS))); message(R.string.log_copied) }

    fun shareLog() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val text = report()
            try {
                val dir = java.io.File(ctx.cacheDir, "logs").apply { mkdirs() }
                val file = java.io.File(dir, "byremote-log.txt").apply { writeText(text) }
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.logs", file)
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = android.content.ClipData.newRawUri("log", uri)
                container.log.log("log_shared", mapOf("lines" to container.log.lines().size))
                mutableEvents.tryEmit(UiEvent.Launch(Intent.createChooser(send, ctx.getString(R.string.log_share_title))))
            } catch (e: java.io.IOException) {
                container.log.log("log_share_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.log_share_failed)
            }
        }
    }

    /** Simpan seluruh laporan ke berkas pilihan pengguna (pemilih berkas sistem, tanpa izin penyimpanan). */
    fun saveLog() {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
        mutableEvents.tryEmit(UiEvent.SaveFile("byremote-log-$stamp.txt"))
    }

    fun writeLogTo(uri: android.net.Uri?) {
        if (uri == null) return // pengguna membatalkan pemilih berkas
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val text = report()
                ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: throw java.io.IOException("stream null")
                container.log.log("log_saved", mapOf("lines" to container.log.lines().size, "bytes" to text.length))
                message(R.string.log_saved)
            } catch (e: Exception) {
                container.log.log("log_save_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN); message(R.string.log_save_failed)
            }
        }
    }

    fun clearLog() {
        container.clearLog()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { java.io.File(ctx.cacheDir, "logs/byremote-log.txt").delete() } // disk di luar thread utama
        message(R.string.log_cleared)
    }

    fun onPermissionResult(permission: String, granted: Boolean) {
        container.log.log("permission_result", mapOf("permission" to permission.substringAfterLast('.'), "granted" to granted), if (granted) LogLevel.INFO else LogLevel.WARN)
        if (granted && permission in DiscoveryPermissions.required(Build.VERSION.SDK_INT, ctx.applicationInfo.targetSdkVersion) && screen == Screen.Discovery) startDiscovery() // izin baru diberikan: cari lagi
    }

    override fun onCleared() { shareServer?.stop(); micStop() }

    private companion object {
        const val UI_POLL_MS = 500L
        private const val ADB_KEY_OWNER = 0L
        private const val ADB_KEY_NAME = "adbkey"
        const val AC_SCAN_INTERVAL_MS = 3_000L
        const val RECONNECT_DEBOUNCE_MS = 3_000L
        const val CLIPBOARD_MAX_CHARS = 200_000
        const val HOLD_START_MS = 400L
        const val SCAN_DEADLINE_MS = 60_000L
        const val TYPE_STALE_MS = 5_000L
        const val TYPE_SEND_STALE_MS = 30_000L // teks utuh (kolom/dikte) sengaja ditunggu lebih lama daripada ketukan huruf
        const val TYPE_DROPPED_SHOWN = 8
        const val BACKSPACE_TOKEN = "\b"
        const val TYPE_QUEUE_DEPTH = 64
        const val TYPE_FAILURE_MSG_GAP_MS = 3_000L
        const val BT_WAIT_TV_MS = 120_000L
        const val PRESS_STALE_MS = 1_500L
        const val PRESS_QUEUE_DEPTH = 16
        const val MIC_LATCH_MS = 1500L
        private const val SPEECH_DIALOG_GUARD_MS = 60_000L
        const val MIC_LATCH_MAX_MS = 12_000L
        const val GRID_STEP_MS = 90L // jeda antar panah: UI TV (mis. Netflix) menjatuhkan tombol yang datang terlalu rapat
        const val SUPPRESS_WINDOW_MS = 250L
        const val BT_SCAN_MS = 15_000L
        const val BT_CONNECT_MS = 20_000L
        const val BT_STABLE_MS = 3_000L
        const val LAUNCH_REJECT_MS = 2_500L
        /** ID TV sintetis untuk kunci sementara diagnosis TLS; tidak pernah dipakai TV sungguhan (ID Room positif). */
        const val DIAG_TV_ID = -1L
        /** Port yang diperiksa pada alamat IP manual: kontrol dan pairing Remote v2, wake, ADB, Cast, protokol Remote lama. */
        val DIAG_PORTS = listOf(6466 to "kontrol v2", 6467 to "pairing v2", 6465 to "wake", 5555 to "ADB", 8009 to "Cast", 9551 to "Remote lama")
        const val HOLD_REPEAT_MS = 120L
        const val DISCOVERY_TIMEOUT_MS = 15_000L
        const val VOICE_RATE = 8_000
        const val VOICE_CHUNK = 4 * 1024
        const val VOICE_SEND_CHUNK = 20 * 1024
        const val VOICE_TAIL_MS = 1_500L
        const val VOICE_AFTER_TV_MS = 600L
        const val DIAG_SAMPLES = 8
        const val DIAG_TIMEOUT_MS = 1_500
        const val DIAG_GAP_MS = 200L
        const val DIAG_MDNS_MS = 3_000L
    }
}
