package id.byremote.hidprobe

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Sisi penerima BLE: memindai perangkat yang mengiklankan HID (0x1812), lalu menyambung sebagai klien GATT dan memeriksa apa yang ditawarkan
 * (layanan, Report Map, Report Reference, PnP ID) sambil mengaktifkan notifikasi report. Ini yang dilakukan TV pada remote Bluetooth LE.
 */
@SuppressLint("MissingPermission")
class BleInspector(private val context: Context, private val log: (String) -> Unit) {
    data class Found(val address: String, val name: String?, val rssi: Int, val services: List<String>, val hid: Boolean, val lastSeenMs: Long = System.currentTimeMillis())

    val found = MutableStateFlow<List<Found>>(emptyList())
    val scanning = MutableStateFlow(false)
    /** Hasil inspeksi GATT, satu baris per temuan. */
    val report = MutableStateFlow<List<String>>(emptyList())
    val inspecting = MutableStateFlow<String?>(null)

    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var scanCallback: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private val ops = ArrayDeque<Pair<String, () -> Boolean>>()
    private var timeouts = 0
    private val reportIdByInstance = HashMap<Int, String>()

    private val handler = Handler(Looper.getMainLooper())
    private companion object { const val OP_TIMEOUT_MS = 8_000L }
    private val noResultNote = Runnable {
        if (scanning.value && found.value.isEmpty()) log("BLE: 12 dtk tanpa satu pun hasil. Matikan filter HID dan pindai lagi; bila tetap kosong, HP pengirim belum mengiklankan (di log Byremote cari ble_adv_started atau ble_adv_failed)")
    }
    private val loggedAddresses = HashSet<String>()

    private val byremote: Map<String, ByteArray> = mapOf(
        "FULL (keyboard+media+mouse)" to HidDescriptors.descriptor(HidProfile.FULL),
        "GAMEPAD (gamepad+media)" to HidDescriptors.descriptor(HidProfile.GAMEPAD),
        "CONSUMER_ONLY (media saja)" to HidDescriptors.descriptor(HidProfile.CONSUMER_ONLY),
    )

    private fun line(s: String) { report.update { it + s }; log("BLE: $s") }

    fun startScan(hidOnly: Boolean) {
        val scanner = adapter?.bluetoothLeScanner ?: run { log("BLE: pemindai tidak tersedia (Bluetooth mati atau izin kurang)"); return }
        stopScan()
        found.value = emptyList(); loggedAddresses.clear()
        handler.removeCallbacks(noResultNote); handler.postDelayed(noResultNote, 12_000)
        val filters = if (hidOnly) listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(GattNames.uuid16(GattNames.HID_SERVICE))).build()) else emptyList()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val uuids = result.scanRecord?.serviceUuids?.map { GattNames.name(it.uuid) }.orEmpty()
                val item = Found(result.device.address, result.scanRecord?.deviceName ?: result.device.name, result.rssi, uuids,
                    result.scanRecord?.serviceUuids?.any { GattNames.short16(it.uuid) == GattNames.HID_SERVICE } == true)
                found.update { list -> (list.filter { it.address != item.address } + item).sortedByDescending { it.rssi } }
                if (loggedAddresses.add(item.address)) {
                    val shownName = item.name ?: "(tanpa nama)"
                    log("BLE: ditemukan ${item.address} $shownName ${item.rssi} dBm ${if (item.hid) "HID" else ""} ${item.services.joinToString()}")
                    val rec = result.scanRecord
                    log("BLE:   iklan mentah=${rec?.bytes?.let { GattNames.hex(it, 64) } ?: "-"} connectable=${result.isConnectable} tx=${rec?.txPowerLevel} flags=${rec?.advertiseFlags}")
                }
            }
            override fun onScanFailed(errorCode: Int) { log("BLE: pemindaian gagal, kode $errorCode"); scanning.value = false }
        }
        scanCallback = cb
        try {
            scanner.startScan(filters, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb)
            scanning.value = true
            log("BLE: pemindaian dimulai (${if (hidOnly) "hanya HID 0x1812" else "semua perangkat"})")
        } catch (e: SecurityException) { log("BLE: izin pemindaian ditolak") }
    }

    fun stopScan() {
        handler.removeCallbacks(noResultNote)
        val cb = scanCallback ?: return
        scanCallback = null
        try { adapter?.bluetoothLeScanner?.stopScan(cb) } catch (e: SecurityException) { log("BLE: izin menghentikan pemindaian ditolak") } catch (e: IllegalStateException) { log("BLE: Bluetooth berubah saat menghentikan pemindaian") }
        scanning.value = false
    }

    /** Memasangkan (bond) lebih dulu: karakteristik HID meminta enkripsi, jadi tanpa ini pembacaan ditolak. */
    fun bond(address: String) {
        val dev = adapter?.getRemoteDevice(address) ?: return
        // Perangkat dual: createBond() biasa memilih BR/EDR (terbukti di log 4 Des: sistem lalu tidak melihat layanan HID LE). Paksa jalur LE bila tersedia (hanya API 37+; createBond(int) baru ada di sana menurut lint, di bawah itu tetap AUTO).
        val ok = if (android.os.Build.VERSION.SDK_INT >= 37) dev.createBond(BluetoothDevice.TRANSPORT_LE) else dev.createBond()
        log("BLE: createBond($address, transport=${if (android.os.Build.VERSION.SDK_INT >= 37) "LE" else "AUTO"}) -> $ok")
    }

    /** [tryHid]: coba juga membaca karakteristik HID. Di Android biasa ini diblokir untuk aplikasi non-sistem dan tidak pernah dijawab; nyalakan hanya di HP berizin khusus. */
    @Synchronized fun inspect(address: String, tryHid: Boolean = false) {
        stopScan(); close()
        report.value = emptyList(); timeouts = 0; readHid = tryHid
        val dev = adapter?.getRemoteDevice(address) ?: run { line("adaptor tidak tersedia"); return }
        inspecting.value = address
        line("menyambung ke $address (bond=${bondName(dev.bondState)})")
        gatt = dev.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    @Synchronized fun close() {
        handler.removeCallbacks(opTimeout); timeouts = 0; ops.clear(); reportIdByInstance.clear()
        try { gatt?.disconnect(); gatt?.close() } catch (e: SecurityException) { log("BLE: izin menutup GATT ditolak") }
        gatt = null; inspecting.value = null
    }

    private fun bondName(s: Int) = when (s) { BluetoothDevice.BOND_BONDED -> "terpasang"; BluetoothDevice.BOND_BONDING -> "memasangkan"; else -> "belum" }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) { line("tersambung (status=$status), bond=${bondName(g.device.bondState)}, mencari layanan"); g.discoverServices() }
            else if (newState == BluetoothProfile.STATE_DISCONNECTED) { line("terputus (status=${GattNames.status(status)})"); inspecting.value = null; try { g.close() } catch (e: SecurityException) { log("BLE: izin close ditolak") } }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) { line("pencarian layanan gagal, status=$status"); return }
            val hid = g.getService(GattNames.uuid16(GattNames.HID_SERVICE))
            line("layanan: " + g.services.joinToString { GattNames.name(it.uuid) })
            dumpServices(g)
            line(if (hid != null) "OK: layanan HID 0x1812 ada" else "TIDAK ADA layanan HID 0x1812: TV tidak akan menganggap ini remote HID")
            buildOps(g)
            pump()
        }

        // Android 13+ memakai varian dengan value; di bawahnya varian lama. Keduanya diteruskan ke satu penanganan.
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) = readDone(c, value, status)
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) { if (Build.VERSION.SDK_INT < 33) readDone(c, c.value ?: ByteArray(0), status) }
        override fun onDescriptorRead(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int, value: ByteArray) = descriptorDone(d, value, status)
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onDescriptorRead(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) { if (Build.VERSION.SDK_INT < 33) descriptorDone(d, d.value ?: ByteArray(0), status) }
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) = notified(c, value)
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) { if (Build.VERSION.SDK_INT < 33) notified(c, c.value ?: ByteArray(0)) }
        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            line("notifikasi ${reportIdByInstance[d.characteristic.instanceId] ?: "report"}: " + if (status == BluetoothGatt.GATT_SUCCESS) "aktif" else "gagal, status=$status")
            pump()
        }
    }

    private fun props(p: Int): String = listOf(
        BluetoothGattCharacteristic.PROPERTY_READ to "READ", BluetoothGattCharacteristic.PROPERTY_WRITE to "WRITE", BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE to "WRITE_NR",
        BluetoothGattCharacteristic.PROPERTY_NOTIFY to "NOTIFY", BluetoothGattCharacteristic.PROPERTY_INDICATE to "INDICATE",
    ).filter { p and it.first != 0 }.joinToString(",") { it.second }

    /** Seluruh pohon GATT (layanan, karakteristik beserta properti, deskriptor), supaya yang ditawarkan perangkat terlihat utuh di log. */
    private fun dumpServices(g: BluetoothGatt) {
        for (s in g.services) {
            line("  layanan ${GattNames.name(s.uuid)} instance=${s.instanceId}")
            for (c in s.characteristics) {
                line("    karakteristik ${GattNames.name(c.uuid)} instance=${c.instanceId} properti=[${props(c.properties)}]")
                for (d in c.descriptors) line("      deskriptor ${GattNames.name(d.uuid)}")
            }
        }
    }

    private fun buildOps(g: BluetoothGatt) {
        ops.clear(); reportIdByInstance.clear()
        val hid = g.getService(GattNames.uuid16(GattNames.HID_SERVICE))
        if (hid != null && !readHid) {
            ops.clear()
            line("HID: pembacaan Report Map/Report/HID Information DILEWATI. Android memblokir aplikasi biasa membaca layanan HID lewat GATT (butuh izin sistem BLUETOOTH_PRIVILEGED), dan permintaannya dijatuhkan tanpa jawaban. Hasil nyata HID ada di tab Input, setelah HP ini disambungkan lewat Pengaturan Bluetooth sebagai perangkat input")
        }
        if (hid != null && readHid) {
            for (u in listOf(GattNames.HID_INFORMATION, GattNames.REPORT_MAP, GattNames.PROTOCOL_MODE)) hid.getCharacteristic(GattNames.uuid16(u))?.let { c -> ops += "baca ${GattNames.name(c.uuid)}" to { g.readCharacteristic(c) } }
            val reports = hid.characteristics.filter { GattNames.short16(it.uuid) == GattNames.REPORT }
            for (c in reports) c.getDescriptor(GattNames.uuid16(GattNames.REPORT_REFERENCE))?.let { d -> ops += "baca Report Reference" to { g.readDescriptor(d) } }
            for (c in reports) if (c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) ops += "aktifkan notifikasi report" to { enableNotify(g, c) }
        }
        g.getService(GattNames.uuid16(0x180A))?.let { info ->
            for (u in listOf(GattNames.PNP_ID, GattNames.MANUFACTURER, GattNames.MODEL_NUMBER)) info.getCharacteristic(GattNames.uuid16(u))?.let { c -> ops += "baca ${GattNames.name(c.uuid)}" to { g.readCharacteristic(c) } }
        }
    }

    private fun enableNotify(g: BluetoothGatt, c: BluetoothGattCharacteristic): Boolean {
        val cccd = c.getDescriptor(GattNames.uuid16(GattNames.CCCD)) ?: return false
        if (!g.setCharacteristicNotification(c, true)) return false
        return if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == android.bluetooth.BluetoothStatusCodes.SUCCESS
        else @Suppress("DEPRECATION") run { cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE; g.writeDescriptor(cccd) }
    }

    private val opTimeout = Runnable {
        timeouts++
        line("TIDAK DIJAWAB dalam ${OP_TIMEOUT_MS / 1000} dtk: ${currentOp ?: "?"} (bond=${gatt?.device?.let { bondName(it.bondState) } ?: "?"}). Kemungkinan: perangkat tidak membalas, atau enkripsi/bond tidak cocok di salah satu sisi")
        if (timeouts >= 2) { line("dua operasi berturut-turut tidak dijawab: inspeksi dihentikan. Kirim juga log HP pengirim (cari ble_read, ble_conn, ble_stale_callback)"); ops.clear(); currentOp = null } else pump()
    }
    @Volatile private var currentOp: String? = null
    @Volatile private var readHid = false

    /** Menjalankan operasi berikutnya; operasi yang ditolak dilaporkan lalu dilewati, dan operasi yang tidak dijawab dibatasi waktunya. */
    @Synchronized private fun pump() {
        handler.removeCallbacks(opTimeout)
        while (true) {
            val (label, op) = ops.removeFirstOrNull() ?: run { currentOp = null; line("inspeksi selesai; tekan tombol perangkat pengirim untuk melihat notifikasi report"); return }
            currentOp = label
            if (op()) { handler.postDelayed(opTimeout, OP_TIMEOUT_MS); return }
            line("operasi GATT ditolak sistem, dilewati: $label")
        }
    }

    private fun failHint(status: Int) = when (status) {
        5, 15 -> " (butuh pairing/enkripsi: tekan Pasangkan, lalu Inspeksi lagi)"
        else -> ""
    }

    private fun readDone(c: BluetoothGattCharacteristic, v: ByteArray, status: Int) {
        val name = GattNames.name(c.uuid)
        if (status != BluetoothGatt.GATT_SUCCESS) { line("baca $name gagal, status=$status${failHint(status)}"); pump(); return }
        when (GattNames.short16(c.uuid)) {
            GattNames.REPORT_MAP -> {
                val info = HidReportMap.parse(v)
                line("Report Map ${v.size} byte: ${GattNames.hex(v, 24)}")
                line("  aplikasi: ${info.applications.joinToString().ifEmpty { "(tidak ada)" }}; koleksi seimbang: ${info.balanced}")
                info.reportLines().forEach { line("  input report $it") }
                val match = HidReportMap.matchName(v, byremote)
                line(if (match != null) "  SAMA PERSIS dengan deskriptor Byremote $match" else "  tidak sama dengan deskriptor Byremote mana pun")
            }
            GattNames.HID_INFORMATION -> line("HID Information: ${GattNames.hex(v)} (bcdHID, negara, flags)")
            GattNames.PNP_ID -> line("PnP ID: ${GattNames.pnpId(v)}")
            GattNames.PROTOCOL_MODE -> line("Protocol Mode: ${GattNames.hex(v)} (${if (v.firstOrNull()?.toInt() == 1) "Report" else "Boot"})")
            else -> line("$name: ${String(v, Charsets.UTF_8).filter { it.code >= 32 }}")
        }
        pump()
    }

    private fun descriptorDone(d: BluetoothGattDescriptor, v: ByteArray, status: Int) {
        if (status != BluetoothGatt.GATT_SUCCESS) { line("baca Report Reference gagal, status=$status${failHint(status)}"); pump(); return }
        val text = GattNames.reportReference(v)
        reportIdByInstance[d.characteristic.instanceId] = text
        line("Report: $text")
        pump()
    }

    private fun notified(c: BluetoothGattCharacteristic, v: ByteArray) {
        line("NOTIFIKASI ${reportIdByInstance[c.instanceId] ?: GattNames.name(c.uuid)}: ${GattNames.hex(v)}")
    }
}
