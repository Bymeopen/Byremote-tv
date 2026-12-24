package id.byremote.hidprobe

import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidProfile

/** Ringkasan Report Map HID: aplikasi tingkat atas (Keyboard, Consumer Control, ...), bit Input per Report ID, dan keseimbangan koleksi. */
data class ReportMapInfo(val applications: List<String>, val inputBitsByReport: Map<Int, Int>, val balanced: Boolean) {
    /** Satu baris per Report ID: "ID 4: 7 byte". Report ID 0 = report tanpa ID. */
    fun reportLines(): List<String> = inputBitsByReport.map { (id, bits) -> "ID $id: ${(bits + 7) / 8} byte (${bits} bit)" }
}

/** Pembaca item pendek HID, cukup untuk memeriksa apa yang diiklankan perangkat. Bukan implementasi HID penuh. */
object HidReportMap {
    fun parse(bytes: ByteArray): ReportMapInfo {
        val d = bytes.map { it.toInt() and 0xFF }
        var i = 0; var depth = 0; var balanced = true
        var page = 0; var usage = 0; var reportId = 0; var size = 0; var count = 0
        val apps = ArrayList<String>()
        val bits = LinkedHashMap<Int, Int>()
        while (i < d.size) {
            val prefix = d[i]
            if (prefix == 0xFE) { // item panjang: dilewati
                if (i + 1 >= d.size) { balanced = false; break }
                i += 3 + d[i + 1]; continue
            }
            val dataLen = if (prefix and 3 == 3) 4 else prefix and 3
            if (i + 1 + dataLen > d.size) { balanced = false; break } // item terpotong
            var value = 0
            for (k in 0 until dataLen) value = value or (d[i + 1 + k] shl (8 * k))
            val type = (prefix shr 2) and 3
            val tag = prefix shr 4
            when (type) {
                0 -> { // Main
                    when (tag) {
                        0xA -> { if (depth == 0 && value == 1) apps += applicationName(page, usage); depth++ }
                        0xC -> { depth--; if (depth < 0) { balanced = false; depth = 0 } }
                        0x8 -> bits.merge(reportId, size * count, Int::plus)
                    }
                    usage = 0 // item lokal dibersihkan setelah tiap item Main
                }
                1 -> when (tag) { // Global
                    0x0 -> page = value
                    0x7 -> size = value
                    0x9 -> count = value
                    0x8 -> reportId = value
                }
                2 -> if (tag == 0x0) usage = value // Local: Usage
            }
            i += 1 + dataLen
        }
        return ReportMapInfo(apps, bits, balanced && depth == 0)
    }

    fun applicationName(page: Int, usage: Int): String = when (page to usage) {
        0x01 to 0x06 -> "Keyboard"
        0x01 to 0x02 -> "Mouse"
        0x01 to 0x05 -> "Game Pad"
        0x01 to 0x04 -> "Joystick"
        0x0C to 0x01 -> "Consumer Control"
        else -> "Usage page 0x%02X, usage 0x%02X".format(page, usage)
    }

    /** Nama deskriptor yang sama persis dengan [map], atau null bila tidak ada yang cocok. */
    fun matchName(map: ByteArray, known: Map<String, ByteArray>): String? = known.entries.firstOrNull { it.value.contentEquals(map) }?.key
}

/** Deskriptor Byremote yang dibandingkan dengan Report Map hasil baca. */
fun byremoteDescriptors(): Map<String, ByteArray> = HidProfile.entries.associate { p ->
    val label = when (p) {
        HidProfile.FULL -> "FULL (keyboard+media+mouse)"
        HidProfile.GAMEPAD -> "GAMEPAD (gamepad+media)"
        HidProfile.CONSUMER_ONLY -> "CONSUMER_ONLY (media saja)"
        HidProfile.MOUSE -> "MOUSE (touchpad saja)"
        HidProfile.ALL -> "ALL (keyboard+media+mouse+gamepad)"
    }
    label to HidDescriptors.descriptor(p)
}
