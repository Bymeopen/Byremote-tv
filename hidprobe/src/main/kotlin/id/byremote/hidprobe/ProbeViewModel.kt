package id.byremote.hidprobe

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

data class InputInfo(val id: Int, val name: String, val vendor: Int, val product: Int, val sources: String, val virtual: Boolean, val origin: Origin, val remoteLike: Boolean) {
    /** Perangkat yang dianggap masuk lewat Bluetooth (bukan bawaan HP). */
    val bluetooth: Boolean get() = origin == Origin.BLUETOOTH && !virtual
}

/**
 * Menampung log lengkap dan keadaan semua sisi penerima: event input sistem (HID klasik dan LE yang sudah terpasang), pemindai BLE, pemindai klasik,
 * dan peristiwa Bluetooth tingkat sistem. Semua baris bertanda waktu, disimpan di memori (20.000 baris) dan ke berkas (dengan rotasi) supaya tidak hilang
 * saat aplikasi ditutup.
 */
class ProbeViewModel(app: Application) : AndroidViewModel(app) {
    val store = LogStore()
    val logFile = LogFile(File(app.filesDir, "logs/hidprobe-log.txt"))
    val inputEvents = MutableStateFlow<List<String>>(emptyList())
    val devices = MutableStateFlow<List<InputInfo>>(emptyList())
    /** true = catat setiap event gerak; false = paling sering tiap [MOTION_THROTTLE_MS] (gerak kursor/stik bisa ratusan event per detik). */
    val logAllMotion = MutableStateFlow(true) // bawaan aktif: semua event gerak tercatat (bukan hanya tiap 100 ms)
    private val coverageTracker = InputCoverage()
    /** Kemampuan input yang sudah terlihat (daftar uji di tab Input). */
    val coverage = MutableStateFlow<Set<Feature>>(emptySet())
    fun resetCoverage() { coverageTracker.reset(); coverage.value = emptySet(); addLog("Daftar uji dikosongkan") }
    private fun noteCoverage(fresh: List<Feature>, from: String) {
        if (fresh.isEmpty()) return
        coverage.value = coverageTracker.observed
        fresh.forEach { addLog("TERLIHAT: ${it.group} - ${it.label} dari: $from") }
    }

    /** Ringkasan sesi untuk header laporan. */
    val stats = SessionStats()
    /** Jendela Probe sedang fokus? Tanpa fokus Android tidak mengirim event input ke aplikasi ini. */
    val focused = MutableStateFlow(false)
    val lastEventMs = MutableStateFlow(0L)
    val pointerCaptured = MutableStateFlow(false)
    private var markCount = 0
    /** Perangkat terpasang (bond): nama dan alamat; dimuat ulang setiap ada perubahan bond/ACL/izin. */
    val bonded = MutableStateFlow<List<String>>(emptyList())
    private var bondedNames = emptySet<String>()
    private var bondedAddresses = emptySet<String>()
    private val aclConnected = java.util.concurrent.ConcurrentHashMap<String, String>() // alamat -> nama, hanya yang sedang tersambung

    fun onWindowFocus(has: Boolean) { focused.value = has; addLog("Jendela: fokus=${has}${if (has) "" else " (event input TIDAK direkam saat Probe tidak di depan)"}") }
    fun onLifecycle(name: String) { addLog("Siklus: $name") }

    /** Baris tanda sinkron dengan log Byremote (epoch ms yang sama). */
    fun mark() { markCount++; val now = System.currentTimeMillis(); addLog(markLine(markCount, clock.format(Date(now)), now)) }

    /** Peringatan bila Inspeksi ke [address] akan membuka koneksi GATT kedua ke perangkat yang sedang tersambung; null = aman. */
    fun inspectWarningFor(address: String): String? = inspectWarning(address, bondedAddresses, aclConnected.keys.toSet())

    /** Inspeksi dengan catatan di log bahwa "TIDAK DIJAWAB" pada karakteristik HID adalah perilaku Android, bukan cacat pengirim. */
    fun inspect(address: String, tryHid: Boolean) {
        if (tryHid) addLog("Inspeksi $address: membaca karakteristik HID dinyalakan. Baris TIDAK DIJAWAB untuk karakteristik HID adalah perilaku Android (aplikasi biasa diblokir membaca HID GATT), BUKAN cacat pengirim Byremote.")
        ble.inspect(address, tryHid)
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun refreshBonded() {
        val list = try { getApplication<Application>().getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty().toList() } catch (e: SecurityException) { emptyList() }
        bondedNames = list.mapNotNull { it.name }.toSet(); bondedAddresses = list.map { it.address }.toSet()
        bonded.value = list.map { "${it.name}[${it.address}]" }
    }

    private fun btNames(): Set<String> = bondedNames + aclConnected.values

    /** InputDevice.isExternal tidak publik di semua versi SDK: dibaca lewat refleksi, null bila tidak tersedia. */
    private fun externalOf(d: InputDevice): Boolean? = try { InputDevice::class.java.getMethod("isExternal").invoke(d) as? Boolean } catch (e: Exception) { null }
    private fun originOf(d: InputDevice?): Origin = if (d == null) Origin.UNKNOWN else InputOrigin.classify(d.name, d.isVirtual, externalOf(d), btNames())
    private fun fromText(d: InputDevice?, o: Origin) = (d?.name ?: "?") + " [" + "%04X:%04X".format(d?.vendorId ?: 0, d?.productId ?: 0) + "] (${o.label})"

    private val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "hidprobe-log-writer").apply { isDaemon = true } }
    private var lastMotionLogMs = 0L
    private val addedAtMs = HashMap<Int, Long>()

    val ble = BleInspector(app) { addLog(it) }
    val classic = ClassicScanner(app) { addLog(it) }
    private val inputManager = app.getSystemService(InputManager::class.java)

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) { addedAtMs[deviceId] = System.currentTimeMillis(); describeInput("Input: perangkat DITAMBAH", deviceId); refreshDevices() }
        override fun onInputDeviceRemoved(deviceId: Int) {
            val since = addedAtMs.remove(deviceId)?.let { " setelah ${"%.1f".format((System.currentTimeMillis() - it) / 1000.0)} dtk" }.orEmpty()
            addLog("Input: perangkat DILEPAS (id $deviceId)$since"); refreshDevices()
        }
        override fun onInputDeviceChanged(deviceId: Int) { addLog("Input: perangkat berubah (id $deviceId)"); refreshDevices() }
    }

    private val diagHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** 15 dtk setelah bond: ada perangkat input baru atau tidak, dan apa yang harus dilakukan bila tidak (HID host Android tidak mulai sendiri setelah pasangan baru). */
    private fun scheduleHidDiagnosis(address: String) {
        diagHandler.postDelayed({
            refreshDevices()
            val pads = devices.value.filter { it.bluetooth }
            val unsure = devices.value.filter { it.origin == Origin.UNKNOWN && it.remoteLike && !it.virtual }
            if (pads.isEmpty()) addLog("DIAGNOSA $address: 15 dtk setelah bond BELUM ada perangkat input yang cocok dengan perangkat Bluetooth (perangkat bawaan HP tidak dihitung)${if (unsure.isEmpty()) "" else "; asal tidak pasti: ${unsure.joinToString { it.name }}"}. Buka Pengaturan Bluetooth > perangkat itu > nyalakan 'Perangkat input' (atau ketuk namanya untuk menyambung); lalu cek tab Input.")
            else addLog("DIAGNOSA $address: perangkat input Bluetooth muncul: ${pads.joinToString { "${it.name} [%04X:%04X]".format(it.vendor, it.product) }}")
        }, 15_000L)
    }

    private val btReceiver = object : BroadcastReceiver() {
        @android.annotation.SuppressLint("MissingPermission")
        override fun onReceive(c: Context, i: Intent) {
            val dev = deviceOf(i)
            when (i.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> addLog("BT: adaptor ${stateName(i.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_STATE, -1))} -> ${stateName(i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1))}")
                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> addLog("BT: mode terlihat ${scanModeName(i.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_SCAN_MODE, -1))} -> ${scanModeName(i.getIntExtra(BluetoothAdapter.EXTRA_SCAN_MODE, -1))}")
                BluetoothDevice.ACTION_ACL_CONNECTED -> { if (dev != null) { aclConnected[dev.address] = dev.name ?: ""; stats.onAcl(dev.address, true) }; addLog("BT: ACL TERSAMBUNG ${describe(dev)}"); refreshBonded() }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> { if (dev != null) { aclConnected.remove(dev.address); stats.onAcl(dev.address, false) }; addLog("BT: ACL TERPUTUS ${describe(dev)}"); refreshBonded() }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val now = i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
                    addLog("BT: bond ${bondName(i.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, -1))} -> ${bondName(now)} ${describe(dev)}"); refreshBonded()
                    // Setelah bond selesai sistem belum tahu layanan apa yang ditawarkan (uuid=-): tanpa UUID HID, HID host sistem tidak menyambung otomatis.
                    if (now == BluetoothDevice.BOND_BONDED && dev != null) addLog("BT: bond selesai, meminta sistem mengenali layanan perangkat (fetchUuidsWithSdp=${dev.fetchUuidsWithSdp()})")
                    if (now == BluetoothDevice.BOND_BONDED && dev != null) scheduleHidDiagnosis(dev.address)
                }
                BluetoothDevice.ACTION_UUID -> addLog("BT: UUID SDP ${describe(dev)}")
                BluetoothDevice.ACTION_NAME_CHANGED -> addLog("BT: nama berubah ${describe(dev)}")
            }
        }
    }

    init {
        addLog("=== Byremote HID Probe ${BuildInfo.VERSION} dimulai ===")
        logEnvironment()
        val f = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED); addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED); addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED); addAction(BluetoothDevice.ACTION_UUID); addAction(BluetoothDevice.ACTION_NAME_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(btReceiver, f, Context.RECEIVER_EXPORTED) else app.registerReceiver(btReceiver, f)
        inputManager.registerInputDeviceListener(listener, null)
        InputDevice.getDeviceIds().forEach { addedAtMs[it] = System.currentTimeMillis() }
        refreshBonded()
        refreshDevices()
    }

    private fun stamp() = clock.format(Date())

    fun addLog(s: String) {
        val line = "${stamp()} $s"
        store.add(line)
        writer.execute { logFile.append(line) }
    }

    private fun addEvent(s: String) { val l = "${stamp()} $s"; inputEvents.update { (listOf(l) + it).take(MAX_EVENT_LINES) }; addLog(s) }
    fun clearEvents() { inputEvents.value = emptyList() }
    /** Laporan lengkap untuk disalin: header lingkungan + ringkasan peristiwa teratas + seluruh log (tertua ke terbaru). */
    fun fullReport(): String {
        val lines = store.snapshot()
        val top = lines.mapNotNull { Regex("^\\S+ (\\w+):").find(it)?.groupValues?.get(1) }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(12).joinToString(" ") { "${it.key}=${it.value}" }
        val ctx = getApplication<Application>()
        return buildString {
            appendLine("HID Probe ${BuildInfo.VERSION} - laporan")
            appendLine("perangkat=${Build.MANUFACTURER} ${Build.MODEL} android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT} app=${ctx.packageName}")
            appendLine("ringkasan: baris=${lines.size} peristiwa_teratas: $top")
            appendLine("--- ringkasan sesi ---")
            appendLine(stats.summary())
            appendLine("--- log (tertua di atas) ---")
            append(store.text())
        }
    }

    fun clearLog() { store.clear(); writer.execute { logFile.clear() }; addLog("=== log dibersihkan ===") }

    /** Header lingkungan: dicatat saat mulai dan lagi setelah izin diberikan (nama adaptor baru terbaca dengan izin). */
    fun logEnvironment() {
        val ctx = getApplication<Application>()
        val bt = ctx.getSystemService(BluetoothManager::class.java)?.adapter
        fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        val granted = if (Build.VERSION.SDK_INT >= 31) "SCAN=${has(android.Manifest.permission.BLUETOOTH_SCAN)} CONNECT=${has(android.Manifest.permission.BLUETOOTH_CONNECT)}" else "LOKASI=${has(android.Manifest.permission.ACCESS_FINE_LOCATION)}"
        val connectOk = Build.VERSION.SDK_INT < 31 || has(android.Manifest.permission.BLUETOOTH_CONNECT)
        addLog("SYS: perangkat=${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}) android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT} build=${Build.DISPLAY}")
        addLog("SYS: izin $granted; Bluetooth ${if (bt == null) "TIDAK ADA" else if (connectOk) "${stateName(bt.state)} nama=${bt.name} scanMode=${scanModeName(bt.scanMode)}" else "(nama butuh izin)"}; LE=${ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)}")
        if (connectOk && bt != null) {
            fun <T> safe(b: () -> T): String = try { b().toString() } catch (e: Exception) { "?(${e.javaClass.simpleName})" }
            addLog("SYS: kemampuan BLE: pemindai=${safe { bt.bluetoothLeScanner != null }} pengiklan=${safe { bt.bluetoothLeAdvertiser != null }} iklan_ganda=${safe { bt.isMultipleAdvertisementSupported }} iklan_diperluas=${safe { bt.isLeExtendedAdvertisingSupported }} phy_2m=${safe { bt.isLe2MPhySupported }}; HID_DEVICE state=${safe { bt.getProfileConnectionState(19) }} HID_HOST state=${safe { bt.getProfileConnectionState(4) }}")
        }
        if (connectOk && bt != null) addLog("SYS: terpasang (bonded) ${bt.bondedDevices.orEmpty().size} perangkat: " + bt.bondedDevices.orEmpty().joinToString { "${it.name}[${it.address}]" })
    }

    fun refreshDevices() {
        devices.value = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }.map {
            InputInfo(it.id, it.name, it.vendorId, it.productId, InputSources.describe(it.sources), it.isVirtual, originOf(it), InputSources.isRemoteLike(it.sources))
        }.sortedByDescending { it.bluetooth }
    }

    private fun describeInput(prefix: String, id: Int) {
        val d = InputDevice.getDevice(id) ?: run { addLog("$prefix (id $id, perangkat sudah hilang)"); return }
        val axes = d.motionRanges.joinToString(",") { "${MotionEvent.axisToString(it.axis).removePrefix("AXIS_")}[${"%.0f".format(it.min)}..${"%.0f".format(it.max)}]" }
        val o = originOf(d)
        addLog("$prefix id=${d.id} nama=${d.name} vid:pid=%04X:%04X sumber=${InputSources.describe(d.sources)} (0x%X) asal=${o.label} keyboardType=${d.keyboardType} virtual=${d.isVirtual} sumbu=[$axes] descriptor=${d.descriptor.take(8)}…".format(d.vendorId, d.productId, d.sources))
        stats.onDeviceAppeared(fromText(d, o))
    }

    fun onKey(e: KeyEvent) {
        val dev = e.device
        val o = originOf(dev)
        lastEventMs.value = System.currentTimeMillis()
        stats.onEvent(fromText(dev, o), "KEY")
        // Tombol fisik HP Probe sendiri (volume/back/power) tidak boleh dihitung sebagai bukti perangkat Bluetooth.
        if (o.counts) noteCoverage(coverageTracker.onKey(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.metaState, (e.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD), fromText(dev, o))
        addEvent("KEY ${if (e.action == KeyEvent.ACTION_DOWN) "tekan" else "lepas"} ${KeyEvent.keyCodeToString(e.keyCode)} scan=${e.scanCode} ulang=${e.repeatCount} meta=0x%X flags=0x%X dev=${dev?.name ?: "?"}(${e.deviceId}) asal=${o.label} src=${InputSources.describe(e.source)}".format(e.metaState, e.flags))
    }

    /** Jalur sentuh: klik/seret mouse datang sebagai ACTION_DOWN/MOVE; layar sentuh HP sendiri diabaikan. */
    fun onTouch(e: MotionEvent) { if (!InputOrigin.isPureTouchscreen(e.source)) onMotion(e, "SENTUH") }

    fun onMotion(e: MotionEvent, kind: String = "GERAK") {
        if (InputOrigin.isPureTouchscreen(e.source)) return
        val dev = e.device
        val o = originOf(dev)
        lastEventMs.value = System.currentTimeMillis()
        stats.onEvent(fromText(dev, o), kind)
        if (o.counts) noteCoverage(coverageTracker.onMotion(
            e.actionMasked, e.buttonState, (e.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK,
            e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_Y), e.getAxisValue(MotionEvent.AXIS_Z), e.getAxisValue(MotionEvent.AXIS_RZ),
            e.getAxisValue(MotionEvent.AXIS_HAT_X), e.getAxisValue(MotionEvent.AXIS_HAT_Y), e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            e.getAxisValue(MotionEvent.AXIS_VSCROLL), e.getAxisValue(MotionEvent.AXIS_HSCROLL),
            relative = (e.source and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE,
        ), fromText(dev, o))
        val move = e.actionMasked == MotionEvent.ACTION_HOVER_MOVE || e.actionMasked == MotionEvent.ACTION_MOVE
        val now = System.currentTimeMillis()
        if (move && !logAllMotion.value && now - lastMotionLogMs < MOTION_THROTTLE_MS) return
        if (move) lastMotionLogMs = now
        val axes = listOf("X" to MotionEvent.AXIS_X, "Y" to MotionEvent.AXIS_Y, "Z" to MotionEvent.AXIS_Z, "RZ" to MotionEvent.AXIS_RZ, "HAT_X" to MotionEvent.AXIS_HAT_X,
            "HAT_Y" to MotionEvent.AXIS_HAT_Y, "LT" to MotionEvent.AXIS_LTRIGGER, "RT" to MotionEvent.AXIS_RTRIGGER, "SCROLL" to MotionEvent.AXIS_VSCROLL, "HSCROLL" to MotionEvent.AXIS_HSCROLL)
            .map { (n, a) -> n to e.getAxisValue(a) }.filter { it.second != 0f }
        addEvent("$kind ${MotionEvent.actionToString(e.actionMasked)} ${axes.joinToString(" ") { "${it.first}=%.2f".format(it.second) }} tombol=${e.buttonState} alat=${e.getToolType(0)} dev=${dev?.name ?: "?"}(${e.deviceId}) asal=${o.label} src=${InputSources.describe(e.source)}")
    }

    override fun onCleared() {
        inputManager.unregisterInputDeviceListener(listener)
        try { getApplication<Application>().unregisterReceiver(btReceiver) } catch (e: IllegalArgumentException) { /* sudah dilepas */ }
        ble.stopScan(); ble.close(); classic.stop()
        writer.shutdown()
    }

    @Suppress("DEPRECATION")
    private fun deviceOf(i: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) else i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    @android.annotation.SuppressLint("MissingPermission")
    private fun describe(d: BluetoothDevice?): String = if (d == null) "(perangkat tidak diketahui)" else try {
        "${d.name ?: "(tanpa nama)"}[${d.address}] bond=${bondName(d.bondState)} tipe=${when (d.type) { BluetoothDevice.DEVICE_TYPE_CLASSIC -> "klasik"; BluetoothDevice.DEVICE_TYPE_LE -> "LE"; BluetoothDevice.DEVICE_TYPE_DUAL -> "dual"; else -> "?" }} " +
            "kelas=${d.bluetoothClass?.let { "0x%04X".format(it.deviceClass) } ?: "-"} uuid=${d.uuids?.joinToString { GattNames.name(it.uuid) } ?: "-"} hid_sdp=${d.uuids?.let { u -> if (GattNames.offersHid(u.map { it.uuid })) "ADA" else "TIDAK" } ?: "?"}"
    } catch (e: SecurityException) { "${d.address} (izin kurang)" }

    private fun bondName(s: Int) = when (s) { BluetoothDevice.BOND_BONDED -> "TERPASANG"; BluetoothDevice.BOND_BONDING -> "MEMASANGKAN"; BluetoothDevice.BOND_NONE -> "BELUM"; else -> "?$s" }
    private fun stateName(s: Int) = when (s) { BluetoothAdapter.STATE_ON -> "ON"; BluetoothAdapter.STATE_OFF -> "OFF"; BluetoothAdapter.STATE_TURNING_ON -> "MENYALA"; BluetoothAdapter.STATE_TURNING_OFF -> "MEMATI"; else -> "?$s" }
    private fun scanModeName(s: Int) = when (s) { BluetoothAdapter.SCAN_MODE_NONE -> "TAK TERLIHAT"; BluetoothAdapter.SCAN_MODE_CONNECTABLE -> "BISA DISAMBUNG"; BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE -> "TERLIHAT"; else -> "?$s" }

    private companion object { const val MAX_EVENT_LINES = 500; const val MOTION_THROTTLE_MS = 100L }
}
