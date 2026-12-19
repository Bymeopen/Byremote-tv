package id.byremote.tv.android

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.driver.bthid.BtHidManager
import id.byremote.tv.driver.bthid.HidPlatform
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.LinkEvent
import java.util.concurrent.Executor

/**
 * Adaptor tipis `BluetoothHidDevice`. Tidak ada logika keputusan di sini: setiap hasil diteruskan ke [BtHidManager]
 * bersama token generasi. Tanpa izin BLUETOOTH_CONNECT (API 31+) panggilan melempar SecurityException; adaptor mencatatnya
 * dan tidak mengirim callback, sehingga mesin keadaan berakhir di timeout yang sesuai (bukan crash).
 */
@SuppressLint("MissingPermission")
class HidPlatformAdapter(
    private val context: Context,
    private val executor: Executor,
    private val log: DiagLog,
) : HidPlatform {
    lateinit var manager: BtHidManager

    @Volatile private var hid: BluetoothHidDevice? = null
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    @Volatile private var bindGeneration = 0L

    /** Mode kompatibel (Pengaturan > Bluetooth): meniru konfigurasi aplikasi remote Bluetooth yang terbukti jalan (Atharok BtRemote). */
    /** REMOTE | COMBO | KEYBOARD | UNCATEGORIZED: subclass di catatan SDP (bukan kelas perangkat HP). */
    @Volatile var subclass: String = "REMOTE"
    @Volatile var compat: Boolean = true

    override fun bindProfile(generation: Long) {
        val bt = adapter ?: run { log.log("hid_no_adapter"); return }
        bindGeneration = generation
        log.log("hid_bind_start", mapOf("generation" to generation, "bt_enabled" to guarded("isEnabled") { bt.isEnabled }))
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile != BluetoothProfile.HID_DEVICE) return
                if (generation != bindGeneration) {
                    // Callback dari pengikatan lama: lepaskan proxy-nya, jangan menimpa proxy yang sekarang.
                    guarded("closeStaleProxy") { bt.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) }
                    return
                }
                hid = proxy as BluetoothHidDevice
                log.log("hid_proxy_ready", mapOf("generation" to generation))
                manager.onProxyReady(generation)
            }

            override fun onServiceDisconnected(profile: Int) {
                if (profile != BluetoothProfile.HID_DEVICE || generation != bindGeneration) return
                hid = null
                manager.onProxyLost(generation)
            }
        }
        val started = guarded("getProfileProxy") { bt.getProfileProxy(context, listener, BluetoothProfile.HID_DEVICE) }
        // started=false: sistem menolak mengikat (profil HID Device tidak ada); started=true tanpa hid_proxy_ready: layanan tidak menjawab.
        log.log("hid_bind_result", mapOf("started" to started), if (started == true) LogLevel.INFO else LogLevel.WARN)
        if (started != true) log.log("hid_bind_refused") // tanpa callback; mesin keadaan berakhir di timeout "profil tidak tersedia"
    }

    /** Nomor percobaan registrasi dari manager; percobaan ulang membuang QoS (diduga membuat sebagian ROM tidak menjawab). */
    override var registerAttempt: Int = 0

    override fun register(generation: Long, descriptor: ByteArray) {
        val proxy = hid ?: return
        val compat = compat
        val withQos = compat && registerAttempt == 0
        // Percobaan ke-3 (setelah bind ulang) memakai subclass tak terkategori: satu variasi lagi sebelum dinyatakan gagal; dicatat di hid_register_profile.
        val subclassByte = if (registerAttempt >= 2) BluetoothHidDevice.SUBCLASS2_UNCATEGORIZED else when (subclass) {
            "COMBO", "ALL" -> BluetoothHidDevice.SUBCLASS1_COMBO
            "KEYBOARD" -> BluetoothHidDevice.SUBCLASS1_KEYBOARD
            "GAMEPAD" -> BluetoothHidDevice.SUBCLASS2_GAMEPAD
            "TOUCHPAD" -> BluetoothHidDevice.SUBCLASS1_MOUSE
            "UNCATEGORIZED" -> BluetoothHidDevice.SUBCLASS2_UNCATEGORIZED
            else -> BluetoothHidDevice.SUBCLASS2_REMOTE_CONTROL
        }
        // Kompatibel: subclass tak terkategori + QoS best-effort + tanpa membalas GET/SET report (TV memutus sambungan 8-46 ms setelah
        // Connected pada konfigurasi COMBO; perbedaan ini dari pembacaan kode aplikasi pembanding yang berhasil, belum terbukti di TV ini).
        val sdp = BluetoothHidDeviceAppSdpSettings(APP_NAME, if (compat) "Bluetooth HID Device" else APP_DESCRIPTION, APP_PROVIDER,
            subclassByte, descriptor)
        val outQos = if (withQos) android.bluetooth.BluetoothHidDeviceAppQosSettings(android.bluetooth.BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT, 800, 9, 0, 10_000, android.bluetooth.BluetoothHidDeviceAppQosSettings.MAX) else null
        val callback = object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) =
                run { log.log("hid_cb_app_status", mapOf("registered" to registered, "plugged" to (pluggedDevice != null)), LogLevel.DEBUG); manager.onAppStatusChanged(generation, registered) }

            override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
                log.log("hid_cb_connection", mapOf("state" to when (state) {
                    BluetoothProfile.STATE_CONNECTED -> "CONNECTED"; BluetoothProfile.STATE_CONNECTING -> "CONNECTING"
                    BluetoothProfile.STATE_DISCONNECTED -> "DISCONNECTED"; BluetoothProfile.STATE_DISCONNECTING -> "DISCONNECTING"; else -> "UNKNOWN_$state" }), LogLevel.DEBUG)
                if (state == BluetoothProfile.STATE_CONNECTED || state == BluetoothProfile.STATE_DISCONNECTED) log.log("hid_peer", mapOf("event" to (if (state == BluetoothProfile.STATE_CONNECTED) "connected" else "disconnected")) + BluetoothEventLogger.describe(device))
                val event = when (state) {
                    BluetoothProfile.STATE_CONNECTED -> LinkEvent.CONNECTED
                    BluetoothProfile.STATE_DISCONNECTED -> LinkEvent.DISCONNECTED
                    else -> return // CONNECTING/DISCONNECTING bukan keadaan terminal
                }
                manager.onConnectionStateChanged(generation, device.address, event)
            }

            // Dokumentasi BluetoothHidDevice: GET_REPORT/SET_REPORT dari host WAJIB dibalas, kalau tidak host bisa timeout atau
            // memutus. Kita hanya mengirim input, jadi GET_REPORT dijawab nol (keadaan "tidak ada tombol ditekan").
            override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
                log.log("hid_cb_get_report", mapOf("type" to type.toInt(), "report_id" to (id.toInt() and 0xFF), "buffer" to bufferSize, "replied" to !compat), LogLevel.DEBUG)
                if (compat) return
                val size = HidDescriptors.reportSize(id.toInt() and 0xFF)
                if (size == null) { guarded("reportError") { proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID) }; return }
                guarded("replyReport") { proxy.replyReport(device, type, id, ByteArray(maxOf(size, 0))) }
            }

            override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
                log.log("hid_cb_set_report", mapOf("type" to type.toInt(), "report_id" to (id.toInt() and 0xFF), "bytes" to data.size, "replied" to !compat), LogLevel.DEBUG)
                if (compat) return
                // Mis. LED NumLock/CapsLock dari host: tidak dipakai, tapi dijawab sukses agar host tidak menganggap perangkat rusak.
                guarded("reportError") { proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS) }
            }

            override fun onSetProtocol(device: BluetoothDevice, protocol: Byte) {
                log.log("hid_set_protocol", mapOf("boot" to (protocol == BluetoothHidDevice.PROTOCOL_BOOT_MODE)))
            }

            override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray) {
                log.log("hid_cb_interrupt_data", mapOf("report_id" to (reportId.toInt() and 0xFF), "bytes" to data.size), LogLevel.DEBUG)
            }

            override fun onVirtualCableUnplug(device: BluetoothDevice) {
                log.log("hid_virtual_cable_unplug", level = LogLevel.WARN)
                manager.onConnectionStateChanged(generation, device.address, LinkEvent.DISCONNECTED)
            }
        }
        log.log("hid_register_profile", mapOf("profile" to manager.profile.name, "compat" to compat, "subclass" to (if (registerAttempt >= 2) "UNCATEGORIZED(retry)" else subclass), "qos" to (if (withQos) "best_effort" else "none"), "attempt" to registerAttempt, "descriptor_bytes" to descriptor.size))
        // Diagnostik registrasi yang tak dijawab: perangkat yang sudah terhubung/terpasang lewat profil ini menunjukkan apakah layanan HID Device hidup.
        val held = guarded("connectedDevices") { proxy.connectedDevices.size }
        log.log("hid_register_context", mapOf("connected_devices" to held, "attempt" to registerAttempt), LogLevel.DEBUG)
        val accepted = guarded("registerApp") { proxy.registerApp(sdp, null, outQos, executor, callback) }
        log.log("hid_register_result", mapOf("accepted" to accepted), if (accepted == true) LogLevel.INFO else LogLevel.WARN)
    }

    override fun unregister() { val ok = guarded("unregisterApp") { hid?.unregisterApp() }; log.log("hid_unregister_result", mapOf("result" to ok), LogLevel.DEBUG) }

    override fun connect(address: String): Boolean = guarded("connect") { hid?.connect(remote(address)) } ?: false
    override fun disconnect(address: String): Boolean = guarded("disconnect") { hid?.disconnect(remote(address)) } ?: false

    override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean =
        guarded("sendReport") { hid?.sendReport(remote(address), reportId, data) } ?: false

    override fun release() {
        val proxy = hid ?: return
        hid = null
        guarded("closeProfileProxy") { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) }
    }

    private fun remote(address: String): BluetoothDevice =
        checkNotNull(adapter) { "Bluetooth tidak tersedia" }.getRemoteDevice(address)

    private fun <T> guarded(op: String, block: () -> T): T? = try {
        block()
    } catch (e: SecurityException) {
        log.log("hid_permission_denied", mapOf("op" to op))
        null
    } catch (e: IllegalArgumentException) {
        log.log("hid_bad_argument", mapOf("op" to op)) // mis. alamat MAC tidak valid
        null
    } catch (e: IllegalStateException) {
        log.log("hid_unavailable", mapOf("op" to op), LogLevel.WARN) // adapter null (tanpa Bluetooth) atau berubah di tengah operasi
        null
    }

    /** Status awal adaptor Bluetooth; manager hanya mendapat perubahan lewat broadcast, jadi nilai awal harus diberikan saat start. */
    fun isBluetoothEnabled(): Boolean = try { adapter?.isEnabled == true } catch (_: SecurityException) { false }

    private companion object {
        const val APP_NAME = "Byremote TV"
        const val APP_DESCRIPTION = "Remote TV"
        const val APP_PROVIDER = "Byremote"
    }
}
