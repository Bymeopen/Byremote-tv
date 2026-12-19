package id.byremote.hidprobe

import java.util.UUID

/** Nama UUID Bluetooth 16 bit yang relevan untuk HID-over-GATT; selain itu UUID ditampilkan apa adanya. */
object GattNames {
    const val HID_SERVICE = 0x1812
    const val HID_INFORMATION = 0x2A4A
    const val REPORT_MAP = 0x2A4B
    const val CONTROL_POINT = 0x2A4C
    const val REPORT = 0x2A4D
    const val PROTOCOL_MODE = 0x2A4E
    const val PNP_ID = 0x2A50
    const val MANUFACTURER = 0x2A29
    const val MODEL_NUMBER = 0x2A24
    const val BATTERY_LEVEL = 0x2A19
    const val CCCD = 0x2902
    const val REPORT_REFERENCE = 0x2908
    /** UUID SDP profil HID klasik. */
    const val CLASSIC_HID = 0x1124

    private const val BASE_SUFFIX = "-0000-1000-8000-00805f9b34fb"
    private val NAMES = mapOf(
        0x1800 to "Generic Access", 0x1801 to "Generic Attribute", 0x180A to "Device Information", 0x180F to "Battery", HID_SERVICE to "Human Interface Device",
        HID_INFORMATION to "HID Information", REPORT_MAP to "Report Map", CONTROL_POINT to "HID Control Point", REPORT to "Report", PROTOCOL_MODE to "Protocol Mode",
        0x2A22 to "Boot Keyboard Input", 0x2A32 to "Boot Keyboard Output", 0x2A33 to "Boot Mouse Input", PNP_ID to "PnP ID", MANUFACTURER to "Manufacturer Name",
        MODEL_NUMBER to "Model Number", BATTERY_LEVEL to "Battery Level", CCCD to "Client Characteristic Configuration", REPORT_REFERENCE to "Report Reference",
        CLASSIC_HID to "HID (klasik)", 0x1200 to "PnP Information (klasik)",
        // Layanan klasik yang lazim tampil pada HP (SDP); tanpa 0x1124 perangkat TIDAK menawarkan HID, apa pun status ikatannya.
        0x1105 to "OBEX Object Push", 0x110A to "Audio Source", 0x110B to "Audio Sink", 0x110C to "AVRCP Target", 0x110E to "AVRCP", 0x1112 to "Headset AG",
        0x1115 to "PANU", 0x1116 to "NAP", 0x111E to "Handsfree", 0x111F to "Handsfree AG", 0x112D to "SIM Access", 0x112F to "Phonebook Server", 0x1132 to "Message Server",
    )

    /** Apakah daftar UUID SDP/GATT memuat layanan HID (klasik 0x1124 atau LE 0x1812). */
    fun offersHid(uuids: List<UUID>): Boolean = uuids.any { short16(it) == CLASSIC_HID || short16(it) == HID_SERVICE }

    fun uuid16(v: Int): UUID = UUID.fromString("0000%04x$BASE_SUFFIX".format(v))

    /** Bentuk 16 bit bila UUID memakai basis Bluetooth, selain itu null. */
    fun short16(uuid: UUID): Int? {
        val s = uuid.toString().lowercase()
        return if (s.startsWith("0000") && s.endsWith(BASE_SUFFIX)) s.substring(4, 8).toInt(16) else null
    }

    fun name(uuid: UUID): String {
        val s = short16(uuid) ?: return uuid.toString()
        return NAMES[s]?.let { "$it (0x%04X)".format(s) } ?: "0x%04X".format(s)
    }

    /** Isi Report Reference: [reportId, tipe]. Tipe 1 = Input, 2 = Output, 3 = Feature. */
    fun reportReference(v: ByteArray): String {
        if (v.size < 2) return "tidak valid (${v.size} byte)"
        val type = when (v[1].toInt()) { 1 -> "Input"; 2 -> "Output"; 3 -> "Feature"; else -> "tipe ${v[1].toInt()}" }
        return "Report ID ${v[0].toInt() and 0xFF}, $type"
    }

    /** PnP ID: sumber vendor (1 byte), VID, PID, versi (masing-masing 16 bit little-endian). */
    fun pnpId(v: ByteArray): String {
        if (v.size < 7) return "tidak valid (${v.size} byte)"
        fun u16(o: Int) = (v[o].toInt() and 0xFF) or ((v[o + 1].toInt() and 0xFF) shl 8)
        val src = when (v[0].toInt()) { 1 -> "Bluetooth SIG"; 2 -> "USB-IF"; else -> "sumber ${v[0].toInt()}" }
        return "VID 0x%04X, PID 0x%04X, versi 0x%04X (%s)".format(u16(1), u16(3), u16(5), src)
    }

    /** Nama status GATT/HCI yang umum; yang tidak dikenal ditampilkan sebagai angka desimal dan heksadesimal. */
    fun status(s: Int): String = when (s) {
        0 -> "SUCCESS"; 5 -> "INSUFFICIENT_AUTHENTICATION"; 8 -> "CONN_TIMEOUT"; 15 -> "INSUFFICIENT_ENCRYPTION"; 19 -> "REMOTE_USER_TERMINATED"
        21 -> "REMOTE_POWER_OFF"; 22 -> "LOCAL_HOST_TERMINATED"; 133 -> "GATT_ERROR"; else -> "?"
    }.let { "$s (0x%X $it)".format(s) }

    fun hex(v: ByteArray, max: Int = 48): String = v.take(max).joinToString(" ") { "%02x".format(it) } + if (v.size > max) " … (${v.size} byte)" else ""
}
