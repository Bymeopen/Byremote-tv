package id.byremote.tv.android

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel

/**
 * Mencatat peristiwa Bluetooth tingkat sistem yang tidak terlihat dari callback HID: status adaptor, mode terlihat, ACL tersambung/terputus,
 * perubahan bond, dan UUID SDP peer. Berguna untuk mencocokkan putus-sambung HID dengan apa yang dilihat sisi penerima.
 * Alamat dimasukkan apa adanya; DiagLog yang menyamarkannya. Tanpa izin BLUETOOTH_CONNECT rincian perangkat dikosongkan.
 */
@SuppressLint("MissingPermission")
class BluetoothEventLogger(private val context: Context, private val log: DiagLog) {
    private var started = false
    /** Alamat calon penerima yang terakhir selesai dipasangkan (bond; headset, jam, dan periferal diabaikan); dipakai panduan LE untuk membuka remote walau penerima belum menyambung sebagai perangkat input. */
    val lastBonded = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val dev = deviceOf(i)
            when (i.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> log.log("bt_adapter_state", mapOf("state" to stateName(i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)), "prev" to stateName(i.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_STATE, -1))))
                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> log.log("bt_scan_mode", mapOf("mode" to scanModeName(i.getIntExtra(BluetoothAdapter.EXTRA_SCAN_MODE, -1)), "prev" to scanModeName(i.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_SCAN_MODE, -1))))
                BluetoothDevice.ACTION_ACL_CONNECTED -> log.log("bt_acl", mapOf("event" to "connected") + describe(dev))
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> log.log("bt_acl", mapOf("event" to "disconnected") + describe(dev), LogLevel.WARN)
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    when (i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)) {
                        BluetoothDevice.BOND_BONDED -> if (dev != null && mayBeReceiver(dev)) lastBonded.value = dev.address
                        BluetoothDevice.BOND_NONE -> if (lastBonded.value == dev?.address) lastBonded.value = null // dilupakan: jangan tawarkan lagi
                    }
                    log.log("bt_bond_state", mapOf("state" to bondName(i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)), "prev" to bondName(i.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, -1))) + describe(dev)) }
                BluetoothDevice.ACTION_UUID -> log.log("bt_uuids", describe(dev))
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        val f = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED); addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED); addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED); addAction(BluetoothDevice.ACTION_UUID)
        }
        // Siaran sistem dari proses Bluetooth: harus bisa diterima lintas proses.
        ContextCompat.registerReceiver(context, receiver, f, ContextCompat.RECEIVER_EXPORTED)
    }

    /** Kelas tak diketahui (tanpa izin, atau penerima LE) tetap dianggap calon penerima; hanya kelas yang jelas bukan penerima yang ditolak. */
    private fun mayBeReceiver(d: BluetoothDevice): Boolean {
        val cls = try { d.bluetoothClass } catch (e: SecurityException) { log.log("bt_class_unreadable", level = LogLevel.DEBUG); null } ?: return true
        return when (cls.majorDeviceClass) {
            BluetoothClass.Device.Major.PERIPHERAL, BluetoothClass.Device.Major.WEARABLE, BluetoothClass.Device.Major.HEALTH, BluetoothClass.Device.Major.TOY -> false
            BluetoothClass.Device.Major.AUDIO_VIDEO -> cls.deviceClass !in AUDIO_ACCESSORIES
            else -> true
        }
    }

    @Suppress("DEPRECATION")
    private fun deviceOf(i: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) else i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    companion object {
        private const val HID_UUID_PREFIX = "00001124" // profil HID klasik (SDP)
        private val AUDIO_ACCESSORIES = setOf(
            BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET, BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE, BluetoothClass.Device.AUDIO_VIDEO_MICROPHONE, BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
            BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES, BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO, BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO, BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
        )

        fun bondName(s: Int) = when (s) { BluetoothDevice.BOND_BONDED -> "BONDED"; BluetoothDevice.BOND_BONDING -> "BONDING"; BluetoothDevice.BOND_NONE -> "NONE"; else -> "UNKNOWN_$s" }
        fun stateName(s: Int) = when (s) { BluetoothAdapter.STATE_ON -> "ON"; BluetoothAdapter.STATE_OFF -> "OFF"; BluetoothAdapter.STATE_TURNING_ON -> "TURNING_ON"; BluetoothAdapter.STATE_TURNING_OFF -> "TURNING_OFF"; else -> "UNKNOWN_$s" }
        fun scanModeName(s: Int) = when (s) {
            BluetoothAdapter.SCAN_MODE_NONE -> "NONE"; BluetoothAdapter.SCAN_MODE_CONNECTABLE -> "CONNECTABLE"
            BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE -> "CONNECTABLE_DISCOVERABLE"; else -> "UNKNOWN_$s"
        }
        private fun typeName(t: Int) = when (t) { BluetoothDevice.DEVICE_TYPE_CLASSIC -> "classic"; BluetoothDevice.DEVICE_TYPE_LE -> "le"; BluetoothDevice.DEVICE_TYPE_DUAL -> "dual"; else -> "unknown" }

        /** Rincian peer untuk log: alamat, bond, jenis, kelas perangkat (heksadesimal), dan apakah SDP-nya memuat UUID HID. Tanpa nama perangkat. */
        fun describe(d: BluetoothDevice?): Map<String, Any?> = if (d == null) emptyMap() else try {
            mapOf(
                "address" to d.address, "bond" to bondName(d.bondState), "link_type" to typeName(d.type),
                "device_class" to (d.bluetoothClass?.let { "0x%04X".format(it.deviceClass) } ?: "none"),
                "sdp_uuids" to (d.uuids?.size ?: -1), "sdp_hid" to (d.uuids?.any { it.toString().startsWith(HID_UUID_PREFIX) } ?: false),
            )
        } catch (e: SecurityException) { mapOf("address" to d.address, "detail" to "no_permission") }
    }
}
