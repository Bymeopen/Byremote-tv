package id.byremote.tv.android

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.driver.bthid.BtHidManager
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidPlatform
import id.byremote.tv.driver.bthid.LinkEvent
import id.byremote.tv.driver.bthid.ReportId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor

/**
 * PERCOBAAN: transport HID over GATT (HOGP, Bluetooth LE) sebagai pengganti BluetoothHidDevice klasik, yang diputus TV Polytron 28-311 ms
 * setelah tersambung. HP menjadi periferal LE (GATT server) dengan layanan HID 0x1812 + Baterai + Info Perangkat dan mengiklankan UUID 0x1812;
 * TV (central) yang memasangkan dan menyambung. BELUM terbukti bahwa TV menerimanya: tidak ada sumber yang menyebut Android TV memindai atau
 * memasangkan perangkat LE HID dari ponsel. Appearance GAP tidak bisa diatur dari aplikasi.
 *
 * Laporan memakai peta laporan yang sama dengan jalur klasik; karakteristik Report tidak memuat byte id (id ada di Report Reference).
 */
@SuppressLint("MissingPermission")
class BleHidPlatform(
    private val context: Context,
    private val executor: Executor,
    private val log: DiagLog,
) : HidPlatform {
    lateinit var manager: BtHidManager

    private val btManager get() = context.getSystemService(BluetoothManager::class.java)
    private val adapter get() = btManager?.adapter

    @Volatile private var gen = 0L
    private var server: BluetoothGattServer? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    @Volatile private var advertising = false
    @Volatile private var registered = false
    private var reportMap: ByteArray = ByteArray(0)
    private val reportChars = ConcurrentHashMap<Int, BluetoothGattCharacteristic>()
    private val subscribed = ConcurrentHashMap.newKeySet<String>() // "alamat/idLaporan"
    private val connectedDevices = ConcurrentHashMap<String, BluetoothDevice>()
    private val pendingServices = java.util.concurrent.ConcurrentLinkedQueue<BluetoothGattService>()
    /** Identitas server yang sedang hidup: callback dari server lama (sudah ditutup) diabaikan. */
    @Volatile private var token: Any? = null
    @Volatile private var pendingDevice: BluetoothDevice? = null
    private val reportedConnected = ConcurrentHashMap.newKeySet<String>()
    /**
     * Host yang pernah mengaktifkan notifikasi (CCCD) dan terpasang (bond). Log 19 Des: host menyambung ulang ke perangkat terpasang TANPA menulis CCCD lagi
     * (CCCD perangkat terpasang dianggap tetap tersimpan), sehingga aplikasi menampilkan "terputus" dan menolak mengirim laporan padahal Pengaturan Bluetooth
     * menandainya "Terhubung". Untuk host seperti ini langganan dipulihkan saat menyambung. Disimpan di preferensi (dimuat di thread latar) agar bertahan setelah proses dimulai ulang.
     */
    private val knownHosts = ConcurrentHashMap.newKeySet<String>()
    private val hostPrefs by lazy { context.getSharedPreferences("ble_hid_hosts", Context.MODE_PRIVATE) }
    private fun loadKnownHosts() { executor.execute { knownHosts.addAll(hostPrefs.getStringSet("addresses", emptySet()).orEmpty()) } }
    private fun forgetHost(address: String) { if (knownHosts.remove(address)) { log.log("ble_host_forgotten", mapOf("reason" to "not_bonded"), LogLevel.INFO); executor.execute { hostPrefs.edit().putStringSet("addresses", HashSet(knownHosts)).apply() } } }
    private fun rememberHost(address: String) { if (knownHosts.add(address)) executor.execute { hostPrefs.edit().putStringSet("addresses", HashSet(knownHosts)).apply() } }
    /** Alamat yang sudah membaca layanan HID pada sambungan ini; sambungan terpasang yang diam dipancing menyambung ulang (lihat [scheduleIdleKick]). */
    private val readSeen = ConcurrentHashMap.newKeySet<String>()
    private val kickHandler = android.os.Handler(android.os.Looper.getMainLooper())
    /** Stempel sambungan per alamat: pemicu dari sambungan lama (putus lalu menyambung lagi) tidak boleh memutus sambungan yang baru. */
    private val connectStamp = ConcurrentHashMap<String, Long>()

    /**
     * Bukti log (3 dan 4 Des): setelah pasangan baru, host menyambung dan terpasang tetapi tidak pernah membaca layanan HID; yang berhasil adalah host
     * yang menyambung ulang ke perangkat terpasang. Bila sambungan sudah terpasang, belum ada pembacaan dan belum ada langganan setelah [IDLE_KICK_MS],
     * sambungan diputus sekali supaya host menyambung ulang sebagai perangkat terpasang. Hanya percobaan, dicatat sebagai ble_idle_kick.
     */
    private fun scheduleIdleKick(dev: BluetoothDevice, tok: Any) {
        val stamp = System.nanoTime(); connectStamp[dev.address] = stamp
        kickHandler.postDelayed({
            if (token !== tok) return@postDelayed
            val addr = dev.address
            if (connectStamp[addr] != stamp) return@postDelayed
            val idle = connectedDevices.containsKey(addr) && addr !in readSeen && !reportedConnected.contains(addr)
            val bonded = try { dev.bondState == BluetoothDevice.BOND_BONDED } catch (e: SecurityException) { false }
            log.log("ble_idle_check", mapOf("idle" to idle, "bonded" to bonded), LogLevel.DEBUG)
            if (idle && bonded) {
                log.log("ble_idle_kick", level = LogLevel.WARN)
                guarded("cancelConnection") { server?.cancelConnection(dev) }
            }
        }, IDLE_KICK_MS)
    }
    private val notifyGate = java.util.concurrent.Semaphore(1)
    // Gerak mouse yang datang saat notifikasi sebelumnya belum selesai digabung (bukan dibuang) lalu dikirim begitu giliran kosong.
    private val mouseLock = Any()
    private val mouseMerger = id.byremote.tv.driver.bthid.MouseReportMerger()
    private var mouseDevice: BluetoothDevice? = null
    private var mouseChar: BluetoothGattCharacteristic? = null

    override fun bindProfile(generation: Long) {
        gen = generation
        val ad = adapter?.bluetoothLeAdvertiser
        val ok = ad != null && adapter?.isEnabled == true
        log.log("ble_bind", mapOf("generation" to generation, "advertiser" to (ad != null), "enabled" to (adapter?.isEnabled == true)))
        if (ok) { advertiser = ad; executor.execute { manager.onProxyReady(generation) } } // tanpa advertiser: timeout -> "profil tidak tersedia"
    }

    override fun register(generation: Long, descriptor: ByteArray) {
        unregister() // daftar ulang tanpa unregister membocorkan GattServer lama dan membuat callback basi hidup
        loadKnownHosts()
        gen = generation
        reportMap = descriptor
        val tok = Any()
        token = tok
        val srv = guarded("openGattServer") { btManager?.openGattServer(context, makeCallback(tok)) }
        if (srv == null) { log.log("ble_open_failed", level = LogLevel.WARN); manager.onAppStatusChanged(generation, false); return }
        server = srv
        pendingServices.clear()
        pendingServices += hidService(); pendingServices += batteryService(); pendingServices += deviceInfoService()
        addNextService(tok)
    }

    private fun addNextService(tok: Any) {
        if (token !== tok) return
        val s = pendingServices.poll()
        if (s == null) { startAdvertising(restart = false); return }
        val queued = guarded("addService") { server?.addService(s) } ?: false
        if (!queued) { log.log("ble_add_service_refused", mapOf("service" to shortUuid(s.uuid)), LogLevel.WARN); manager.onAppStatusChanged(gen, false) }
    }

    private fun hidService(): BluetoothGattService {
        val svc = BluetoothGattService(u(0x1812), BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val enc = BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4A), BluetoothGattCharacteristic.PROPERTY_READ, enc)) // HID Information
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4B), BluetoothGattCharacteristic.PROPERTY_READ, enc)) // Report Map
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4C), BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED)) // Control Point
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4E), BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, enc or BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED)) // Protocol Mode
        reportChars.clear()
        for (id in HidDescriptors.reportIds(reportMap)) { // hanya report yang ada di Report Map (profil gamepad/touchpad tidak punya ID 1..3)
            val c = BluetoothGattCharacteristic(u(0x2A4D), BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY, enc)
            c.addDescriptor(BluetoothGattDescriptor(u(0x2908), BluetoothGattDescriptor.PERMISSION_READ_ENCRYPTED)) // Report Reference
            c.addDescriptor(BluetoothGattDescriptor(u(0x2902), BluetoothGattDescriptor.PERMISSION_READ_ENCRYPTED or BluetoothGattDescriptor.PERMISSION_WRITE_ENCRYPTED)) // CCCD
            reportChars[id] = c
            svc.addCharacteristic(c)
        }
        return svc
    }

    private fun batteryService(): BluetoothGattService {
        val svc = BluetoothGattService(u(0x180F), BluetoothGattService.SERVICE_TYPE_PRIMARY)
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A19), BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ))
        return svc
    }

    private fun deviceInfoService(): BluetoothGattService {
        val svc = BluetoothGattService(u(0x180A), BluetoothGattService.SERVICE_TYPE_PRIMARY)
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A29), BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ)) // Manufacturer
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A50), BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ)) // PnP ID
        return svc
    }

    private fun startAdvertising(restart: Boolean) {
        advertisingRestart = restart
        val ad = advertiser ?: adapter?.bluetoothLeAdvertiser ?: run { log.log("ble_adv_no_advertiser", level = LogLevel.WARN); return }
        advertiser = ad
        val settings = AdvertiseSettings.Builder().setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM).setConnectable(true).setTimeout(0).build()
        val data = AdvertiseData.Builder().setIncludeDeviceName(false).addServiceUuid(ParcelUuid(u(0x1812))).build()
        val scanResponse = AdvertiseData.Builder().setIncludeDeviceName(true).build()
        // Log 15 Des: setelah TV memutus, startAdvertising dengan callback LAMA selalu gagal ADVERTISE_FAILED_ALREADY_STARTED (error=3), iklan tidak berjalan,
        // dan TV baru menyambung >100 dtk kemudian; sambungan langsung jadi (<1 dtk) hanya setelah pendaftaran baru dengan iklan baru. Jadi: hentikan yang lama,
        // lalu mulai dengan callback BARU, dan ulangi sekali bila gagal.
        advCb?.let { old -> guarded("stopAdvertising") { ad.stopAdvertising(old) } }
        val cb = newAdvCallback(); advCb = cb
        guarded("startAdvertising") { ad.startAdvertising(settings, data, scanResponse, cb) }
    }

    @Volatile private var advCb: AdvertiseCallback? = null
    @Volatile private var advRetried = false

    @Volatile private var advertisingRestart = false
    private val ADV_RETRY_MS = 1_000L

    private fun newAdvCallback(): AdvertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            advertising = true; advRetried = false
            log.log("ble_adv_started", mapOf("mode" to settingsInEffect.mode, "connectable" to settingsInEffect.isConnectable))
            if (!registered) { registered = true; manager.onAppStatusChanged(gen, true) }
        }
        override fun onStartFailure(errorCode: Int) {
            advertising = false
            log.log("ble_adv_failed", mapOf("error" to errorCode), LogLevel.WARN) // 1 terlalu besar, 2 terlalu banyak pengiklan, 3 sudah berjalan, 4 internal, 5 fitur tidak didukung
            // Kegagalan memulai ulang iklan setelah putus tidak membatalkan pendaftaran (server GATT masih sehat): cukup dicatat, dicoba lagi pada putus berikutnya.
            if (!advertisingRestart && errorCode != AdvertiseCallback.ADVERTISE_FAILED_ALREADY_STARTED) manager.onAppStatusChanged(gen, false)
            else if (registered && !advRetried) { // mulai ulang gagal: satu percobaan lagi (hentikan lalu mulai) sebelum menyerah sampai putus berikutnya
                advRetried = true
                val tok = token
                kickHandler.postDelayed({ if (token === tok && registered && !advertising) { log.log("ble_adv_retry", level = LogLevel.INFO); startAdvertising(restart = true) } }, ADV_RETRY_MS)
            }
        }
    }

    private fun makeCallback(tok: Any): BluetoothGattServerCallback = object : BluetoothGattServerCallback() {
        private fun alive() = token === tok
        /** Callback dari server yang sudah diganti dibuang; dicatat supaya "permintaan baca tidak pernah dijawab" bisa dibedakan dari "permintaan tidak pernah datang". */
        private fun stale(cb: String): Boolean { val dead = !alive(); if (dead) log.log("ble_stale_callback", mapOf("cb" to cb), LogLevel.WARN); return dead }

        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            if (stale("service_added")) return
            log.log("ble_service_added", mapOf("service" to shortUuid(service.uuid), "status" to status), if (status == BluetoothGatt.GATT_SUCCESS) LogLevel.DEBUG else LogLevel.WARN)
            if (status == BluetoothGatt.GATT_SUCCESS) addNextService(tok) else manager.onAppStatusChanged(gen, false)
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (stale("connection")) return
            try {
                log.log("ble_conn", mapOf("state" to newState, "status" to status, "bond" to device.bondState), LogLevel.INFO)
                when (newState) {
                    // CONNECTED dilaporkan ke manager baru setelah TV mengaktifkan notifikasi (CCCD): sebelum itu laporan tidak bisa dikirim dan
                    // perangkat BLE lain yang sekadar menyambung ke iklan terbuka tidak dianggap TV.
                    BluetoothProfile.STATE_CONNECTED -> {
                        connectedDevices[device.address] = device; pendingDevice = null; readSeen.remove(device.address); scheduleIdleKick(device, tok)
                        // Host terpasang yang pernah berlangganan: pulihkan langganan dan laporkan tersambung tanpa menunggu CCCD yang tidak akan ditulis ulang.
                        // Spesifikasi: nilai CCCD hanya tetap bagi perangkat TERPASANG; ikatan yang sudah dihapus berarti langganan lama tidak berlaku lagi.
                        if (device.address in knownHosts && device.bondState == BluetoothDevice.BOND_NONE) forgetHost(device.address)
                        if (device.address in knownHosts && device.bondState == BluetoothDevice.BOND_BONDED) {
                            for (id in reportChars.keys) subscribed.add("${device.address}/$id")
                            log.log("ble_cccd_restored", mapOf("reports" to reportChars.size), LogLevel.INFO)
                            if (reportedConnected.add(device.address)) manager.onConnectionStateChanged(gen, device.address, LinkEvent.CONNECTED)
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        connectedDevices.remove(device.address); readSeen.remove(device.address); connectStamp.remove(device.address); subscribed.removeAll { it.startsWith(device.address) }
                        synchronized(mouseLock) { mouseMerger.clear() }; notifyGate.drainPermits(); notifyGate.release() // callback onNotificationSent yang hilang saat putus tidak boleh mengunci notifikasi untuk sambungan berikutnya
                        if (pendingDevice?.address == device.address) pendingDevice = null
                        if (reportedConnected.remove(device.address)) manager.onConnectionStateChanged(gen, device.address, LinkEvent.DISCONNECTED)
                        if (registered) startAdvertising(restart = true) // iklan berhenti saat tersambung; mulai lagi agar TV bisa menyambung ulang
                    }
                }
            } catch (e: SecurityException) { log.log("ble_permission_denied", mapOf("op" to "connection_callback")) }
        }

        override fun onCharacteristicReadRequest(device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic) {
            if (stale("read")) return
            readSeen.add(device.address)
            val full = when (shortUuid(characteristic.uuid)) {
                "2A4A" -> byteArrayOf(0x11, 0x01, 0x00, 0x02) // bcdHID 1.11, tanpa kode negara, normally connectable
                "2A4B" -> reportMap
                "2A4E" -> byteArrayOf(0x01) // Report Protocol
                "2A4D" -> ByteArray(reportChars.entries.firstOrNull { it.value === characteristic }?.key?.let { HidDescriptors.reportSize(it) } ?: 1)
                "2A19" -> byteArrayOf(100)
                "2A29" -> "Byremote".toByteArray()
                "2A50" -> byteArrayOf(0x02, 0xFE.toByte(), 0xFF.toByte(), 0x01, 0x00, 0x01, 0x00) // sumber ID 0x02 (USB-IF), vendor 0xFFFE, produk 1, versi 1
                else -> ByteArray(0)
            }
            log.log("ble_read", mapOf("char" to shortUuid(characteristic.uuid), "offset" to offset, "size" to full.size), LogLevel.DEBUG)
            val part = if (offset >= full.size) ByteArray(0) else full.copyOfRange(offset, full.size)
            val sent = guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, part) }
            log.log("ble_read_response", mapOf("char" to shortUuid(characteristic.uuid), "sent" to sent, "bytes" to part.size), LogLevel.DEBUG)
        }

        override fun onDescriptorReadRequest(device: BluetoothDevice, requestId: Int, offset: Int, descriptor: BluetoothGattDescriptor) {
            if (stale("descriptor_read")) return
            val id = reportChars.entries.firstOrNull { it.value === descriptor.characteristic }?.key ?: 0
            val v = when (shortUuid(descriptor.uuid)) {
                "2908" -> byteArrayOf(id.toByte(), 0x01) // id laporan, tipe Input
                "2902" -> if (subscribed.contains("${device.address}/$id")) byteArrayOf(0x01, 0x00) else byteArrayOf(0x00, 0x00)
                else -> ByteArray(0)
            }
            guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, if (offset >= v.size) ByteArray(0) else v.copyOfRange(offset, v.size)) }
        }

        override fun onDescriptorWriteRequest(device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor, preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray) {
            if (stale("descriptor_write")) return
            if (shortUuid(descriptor.uuid) == "2902") {
                val id = reportChars.entries.firstOrNull { it.value === descriptor.characteristic }?.key ?: 0
                val on = value.isNotEmpty() && (value[0].toInt() and 0x01) != 0
                if (on) subscribed.add("${device.address}/$id") else subscribed.remove("${device.address}/$id")
                log.log("ble_cccd", mapOf("report_id" to id, "enabled" to on), LogLevel.INFO)
                if (on && device.bondState == BluetoothDevice.BOND_BONDED) rememberHost(device.address)
                if (on && reportedConnected.add(device.address)) manager.onConnectionStateChanged(gen, device.address, LinkEvent.CONNECTED)
            }
            if (responseNeeded) guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value) }
        }

        override fun onCharacteristicWriteRequest(device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic, preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray) {
            log.log("ble_write", mapOf("char" to shortUuid(characteristic.uuid), "bytes" to value.size), LogLevel.DEBUG)
            if (responseNeeded) guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value) }
        }

        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) { log.log("ble_mtu", mapOf("mtu" to mtu), LogLevel.DEBUG) }
        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            // Gerak yang menumpuk selama notifikasi tadi dikirim sekarang, dengan izin giliran yang sama (urutan terjaga); kosong = giliran dibebaskan.
            val next = synchronized(mouseLock) { mouseMerger.take()?.let { Triple(mouseDevice, mouseChar, it) } }
            val d = next?.first; val ch = next?.second
            if (next != null && d != null && ch != null && notifyNow(d, ch, next.third)) { /* izin dipegang sampai notifikasi ini selesai */ } else notifyGate.release()
            if (status != BluetoothGatt.GATT_SUCCESS) log.log("ble_notify_status", mapOf("status" to status), LogLevel.WARN)
        }
    }

    override fun unregister() {
        kickHandler.removeCallbacksAndMessages(null); readSeen.clear(); connectStamp.clear()
        token = null // callback server lama berhenti berlaku sebelum server ditutup
        registered = false
        guarded("stopAdvertising") { advCb?.let { advertiser?.stopAdvertising(it) } }; advCb = null
        advertising = false
        guarded("closeGattServer") { server?.close() }
        server = null; connectedDevices.clear(); subscribed.clear(); pendingServices.clear(); reportedConnected.clear(); pendingDevice = null
        synchronized(mouseLock) { mouseMerger.clear() }; notifyGate.drainPermits(); notifyGate.release()
        log.log("ble_unregistered", level = LogLevel.DEBUG)
    }

    override fun connect(address: String): Boolean {
        val dev = connectedDevices[address] ?: guarded("getRemoteDevice") { adapter?.getRemoteDevice(address) } ?: return false
        pendingDevice = dev
        return guarded("serverConnect") { server?.connect(dev, false) } ?: false // periferal: TV (central) yang biasanya menyambung; ini hanya menawarkan penyambungan balik
    }

    override fun disconnect(address: String): Boolean {
        val dev = connectedDevices[address] ?: pendingDevice?.takeIf { it.address == address } ?: return false // juga membatalkan sambungan yang masih tertunda
        guarded("cancelConnection") { server?.cancelConnection(dev) }
        pendingDevice = null
        return true
    }

    @Synchronized
    override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean {
        val dev = connectedDevices[address] ?: return false
        val c = reportChars[reportId] ?: return false
        if (!subscribed.contains("$address/$reportId")) return false
        // Satu notifikasi sekali jalan: dokumentasi GATT meminta menunggu onNotificationSent; karakteristik juga dipakai bersama (API < 33 lewat c.value).
        var acquired = false
        if (reportId == ReportId.MOUSE) synchronized(mouseLock) {
            acquired = notifyGate.tryAcquire()
            if (!acquired && mouseMerger.canMerge(data)) { mouseMerger.add(data); mouseDevice = dev; mouseChar = c; return true }
        }
        if (!acquired && !notifyGate.tryAcquire(NOTIFY_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) { log.log("ble_notify_busy", level = LogLevel.WARN); return false }
        val ok = notifyNow(dev, c, data)
        if (!ok) { notifyGate.release(); log.log("ble_notify_failed", mapOf("report_id" to reportId), LogLevel.WARN) }
        return ok
    }

    private fun notifyNow(dev: BluetoothDevice, c: BluetoothGattCharacteristic, data: ByteArray): Boolean = guarded("notify") {
        if (Build.VERSION.SDK_INT >= 33) server?.notifyCharacteristicChanged(dev, c, false, data) == android.bluetooth.BluetoothStatusCodes.SUCCESS
        else { @Suppress("DEPRECATION") c.value = data; @Suppress("DEPRECATION") server?.notifyCharacteristicChanged(dev, c, false) == true }
    } ?: false

    override val peerAddressStable: Boolean get() = false

    override fun release() { unregister(); advertiser = null }

    private fun <T> guarded(op: String, block: () -> T?): T? = try { block() } catch (e: SecurityException) {
        log.log("ble_permission_denied", mapOf("op" to op)); null
    } catch (e: IllegalArgumentException) {
        log.log("ble_bad_argument", mapOf("op" to op)); null
    } catch (e: IllegalStateException) {
        log.log("ble_unavailable", mapOf("op" to op), LogLevel.WARN); null
    }

    private companion object {
        const val IDLE_KICK_MS = 12_000L
        const val NOTIFY_WAIT_MS = 200L
        fun u(short: Int): UUID = UUID.fromString(String.format("%08x-0000-1000-8000-00805f9b34fb", short))
        fun shortUuid(u: UUID): String = String.format("%04X", (u.mostSignificantBits ushr 32).toInt() and 0xFFFF)
    }
}
