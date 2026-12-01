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
    private val pendingServices = ArrayDeque<BluetoothGattService>()

    override fun bindProfile(generation: Long) {
        gen = generation
        val ad = adapter?.bluetoothLeAdvertiser
        val ok = ad != null && adapter?.isEnabled == true
        log.log("ble_bind", mapOf("generation" to generation, "advertiser" to (ad != null), "enabled" to (adapter?.isEnabled == true)))
        if (ok) { advertiser = ad; executor.execute { manager.onProxyReady(generation) } } // tanpa advertiser: timeout -> "profil tidak tersedia"
    }

    override fun register(generation: Long, descriptor: ByteArray) {
        gen = generation
        reportMap = descriptor
        val srv = guarded("openGattServer") { btManager?.openGattServer(context, callback) }
        if (srv == null) { log.log("ble_open_failed", level = LogLevel.WARN); return }
        server = srv
        pendingServices.clear()
        pendingServices += hidService(); pendingServices += batteryService(); pendingServices += deviceInfoService()
        addNextService()
    }

    private fun addNextService() {
        val s = pendingServices.removeFirstOrNull()
        if (s == null) { startAdvertising(); return }
        val queued = guarded("addService") { server?.addService(s) } ?: false
        if (!queued) { log.log("ble_add_service_refused", mapOf("service" to shortUuid(s.uuid)), LogLevel.WARN) }
    }

    private fun hidService(): BluetoothGattService {
        val svc = BluetoothGattService(u(0x1812), BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val enc = BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4A), BluetoothGattCharacteristic.PROPERTY_READ, enc)) // HID Information
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4B), BluetoothGattCharacteristic.PROPERTY_READ, enc)) // Report Map
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4C), BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED)) // Control Point
        svc.addCharacteristic(BluetoothGattCharacteristic(u(0x2A4E), BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, enc or BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED)) // Protocol Mode
        reportChars.clear()
        for (id in listOf(ReportId.KEYBOARD, ReportId.CONSUMER, ReportId.MOUSE)) {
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

    private fun startAdvertising() {
        val ad = advertiser ?: adapter?.bluetoothLeAdvertiser ?: run { log.log("ble_adv_no_advertiser", level = LogLevel.WARN); return }
        advertiser = ad
        val settings = AdvertiseSettings.Builder().setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM).setConnectable(true).setTimeout(0).build()
        val data = AdvertiseData.Builder().setIncludeDeviceName(false).addServiceUuid(ParcelUuid(u(0x1812))).build()
        val scanResponse = AdvertiseData.Builder().setIncludeDeviceName(true).build()
        guarded("startAdvertising") { ad.startAdvertising(settings, data, scanResponse, advCallback) }
    }

    private val advCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            advertising = true
            log.log("ble_adv_started", mapOf("mode" to settingsInEffect.mode, "connectable" to settingsInEffect.isConnectable))
            if (!registered) { registered = true; manager.onAppStatusChanged(gen, true) }
        }
        override fun onStartFailure(errorCode: Int) {
            advertising = false
            log.log("ble_adv_failed", mapOf("error" to errorCode), LogLevel.WARN) // 1 terlalu besar, 2 terlalu banyak pengiklan, 3 sudah berjalan, 4 internal, 5 fitur tidak didukung
            if (errorCode != AdvertiseCallback.ADVERTISE_FAILED_ALREADY_STARTED) manager.onAppStatusChanged(gen, false)
        }
    }

    private val callback = object : BluetoothGattServerCallback() {
        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            log.log("ble_service_added", mapOf("service" to shortUuid(service.uuid), "status" to status), if (status == BluetoothGatt.GATT_SUCCESS) LogLevel.DEBUG else LogLevel.WARN)
            if (status == BluetoothGatt.GATT_SUCCESS) addNextService() else manager.onAppStatusChanged(gen, false)
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            log.log("ble_conn", mapOf("state" to newState, "status" to status, "bond" to device.bondState), LogLevel.INFO)
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> { connectedDevices[device.address] = device; manager.onConnectionStateChanged(gen, device.address, LinkEvent.CONNECTED) }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectedDevices.remove(device.address); subscribed.removeAll { it.startsWith(device.address) }
                    manager.onConnectionStateChanged(gen, device.address, LinkEvent.DISCONNECTED)
                    if (registered) startAdvertising() // iklan berhenti saat tersambung; mulai lagi agar TV bisa menyambung ulang
                }
            }
        }

        override fun onCharacteristicReadRequest(device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic) {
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
            guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, part) }
        }

        override fun onDescriptorReadRequest(device: BluetoothDevice, requestId: Int, offset: Int, descriptor: BluetoothGattDescriptor) {
            val id = reportChars.entries.firstOrNull { it.value === descriptor.characteristic }?.key ?: 0
            val v = when (shortUuid(descriptor.uuid)) {
                "2908" -> byteArrayOf(id.toByte(), 0x01) // id laporan, tipe Input
                "2902" -> if (subscribed.contains("${device.address}/$id")) byteArrayOf(0x01, 0x00) else byteArrayOf(0x00, 0x00)
                else -> ByteArray(0)
            }
            guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, if (offset >= v.size) ByteArray(0) else v.copyOfRange(offset, v.size)) }
        }

        override fun onDescriptorWriteRequest(device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor, preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray) {
            if (shortUuid(descriptor.uuid) == "2902") {
                val id = reportChars.entries.firstOrNull { it.value === descriptor.characteristic }?.key ?: 0
                val on = value.isNotEmpty() && (value[0].toInt() and 0x01) != 0
                if (on) subscribed.add("${device.address}/$id") else subscribed.remove("${device.address}/$id")
                log.log("ble_cccd", mapOf("report_id" to id, "enabled" to on), LogLevel.INFO)
            }
            if (responseNeeded) guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value) }
        }

        override fun onCharacteristicWriteRequest(device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic, preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray) {
            log.log("ble_write", mapOf("char" to shortUuid(characteristic.uuid), "bytes" to value.size), LogLevel.DEBUG)
            if (responseNeeded) guarded("sendResponse") { server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value) }
        }

        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) { log.log("ble_mtu", mapOf("mtu" to mtu), LogLevel.DEBUG) }
        override fun onNotificationSent(device: BluetoothDevice, status: Int) { if (status != BluetoothGatt.GATT_SUCCESS) log.log("ble_notify_status", mapOf("status" to status), LogLevel.WARN) }
    }

    override fun unregister() {
        registered = false
        guarded("stopAdvertising") { advertiser?.stopAdvertising(advCallback) }
        advertising = false
        guarded("closeGattServer") { server?.close() }
        server = null; connectedDevices.clear(); subscribed.clear(); pendingServices.clear()
        log.log("ble_unregistered", level = LogLevel.DEBUG)
    }

    override fun connect(address: String): Boolean {
        val dev = connectedDevices[address] ?: guarded("getRemoteDevice") { adapter?.getRemoteDevice(address) } ?: return false
        return guarded("serverConnect") { server?.connect(dev, false) } ?: false // periferal: TV (central) yang biasanya menyambung; ini hanya menawarkan penyambungan balik
    }

    override fun disconnect(address: String): Boolean {
        val dev = connectedDevices[address] ?: return false
        guarded("cancelConnection") { server?.cancelConnection(dev) }
        return true
    }

    override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean {
        val dev = connectedDevices[address] ?: return false
        val c = reportChars[reportId] ?: return false
        if (!subscribed.contains("$address/$reportId")) return false
        val ok = guarded("notify") {
            if (Build.VERSION.SDK_INT >= 33) server?.notifyCharacteristicChanged(dev, c, false, data) == android.bluetooth.BluetoothStatusCodes.SUCCESS
            else { @Suppress("DEPRECATION") c.value = data; @Suppress("DEPRECATION") server?.notifyCharacteristicChanged(dev, c, false) == true }
        } ?: false
        if (!ok) log.log("ble_notify_failed", mapOf("report_id" to reportId), LogLevel.WARN)
        return ok
    }

    override fun release() { unregister(); advertiser = null }

    private fun <T> guarded(op: String, block: () -> T?): T? = try { block() } catch (e: SecurityException) {
        log.log("ble_permission_denied", mapOf("op" to op)); null
    } catch (e: IllegalArgumentException) {
        log.log("ble_bad_argument", mapOf("op" to op)); null
    } catch (e: IllegalStateException) {
        log.log("ble_unavailable", mapOf("op" to op), LogLevel.WARN); null
    }

    private companion object {
        fun u(short: Int): UUID = UUID.fromString(String.format("%08x-0000-1000-8000-00805f9b34fb", short))
        fun shortUuid(u: UUID): String = String.format("%04X", (u.mostSignificantBits ushr 32).toInt() and 0xFFFF)
    }
}
