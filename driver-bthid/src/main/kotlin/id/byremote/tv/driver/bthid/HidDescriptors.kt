package id.byremote.tv.driver.bthid

/** Report ID pada descriptor default (FR-BT-006). */
object ReportId {
    const val KEYBOARD = 1
    const val CONSUMER = 2
    const val MOUSE = 3
    const val GAMEPAD = 4
}

/** Usage Consumer Control (HID Usage Tables, halaman 0x0C). */
object ConsumerUsage {
    const val POWER = 0x0030
    const val MENU = 0x0040
    const val PLAY_PAUSE = 0x00CD
    const val NEXT = 0x00B5
    const val PREVIOUS = 0x00B6
    const val MUTE = 0x00E2
    const val VOLUME_UP = 0x00E9
    const val VOLUME_DOWN = 0x00EA
    const val HOME = 0x0223 // AC Home
    const val BACK = 0x0224 // AC Back
}

/** FULL: keyboard + consumer + mouse. CONSUMER_ONLY: hanya consumer. GAMEPAD (percobaan): gamepad + consumer. MOUSE: hanya mouse/touchpad (satu aplikasi HID, paling mudah diterima host). */
enum class HidProfile { FULL, CONSUMER_ONLY, GAMEPAD, MOUSE }

/**
 * Descriptor HID dan pembangun report. Ukuran report (tanpa Report ID): keyboard 8 byte, consumer 2 byte, mouse 4 byte.
 * Disusun dari HID 1.11 dan HID Usage Tables; kecocokan dengan TV nyata = PENDING-DEVICE (S-05..S-09) [Perkiraan].
 */
object HidDescriptors {
    private val KEYBOARD_DESCRIPTOR = intArrayOf(
        0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, // Generic Desktop / Keyboard / Application
        0x85, ReportId.KEYBOARD,
        0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02, // 8 bit modifier
        0x95, 0x01, 0x75, 0x08, 0x81, 0x01, // 1 byte cadangan
        0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00, // 6 tombol
        0xC0,
    )

    private val CONSUMER_DESCRIPTOR = intArrayOf(
        0x05, 0x0C, 0x09, 0x01, 0xA1, 0x01, // Consumer / Consumer Control / Application
        0x85, ReportId.CONSUMER,
        0x15, 0x00, 0x26, 0xFF, 0x03, 0x19, 0x00, 0x2A, 0xFF, 0x03, 0x75, 0x10, 0x95, 0x01, 0x81, 0x00, // 1 usage 16 bit
        0xC0,
    )

    /**
     * Gamepad: 15 tombol (Button page 1..15) + 1 bit pengisi, hat switch 4 bit (0=atas, 2=kanan, 4=bawah, 6=kiri, di luar 0..7 = netral)
     * + 4 bit pengisi, lalu sumbu X, Y, Z, Rz 8 bit bertanda. Total 7 byte tanpa Report ID.
     * Nomor tombol mengikuti urutan BTN_GAMEPAD Linux (1=A, 2=B, 4=X, 5=Y); kecocokan dengan TV nyata belum terbukti [Perkiraan].
     */
    private val GAMEPAD_DESCRIPTOR = intArrayOf(
        0x05, 0x01, 0x09, 0x05, 0xA1, 0x01, // Generic Desktop / Game Pad / Application
        0x85, ReportId.GAMEPAD,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x0F, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x0F, 0x81, 0x02, // 15 tombol
        0x95, 0x01, 0x75, 0x01, 0x81, 0x01, // 1 bit pengisi
        0x05, 0x01, 0x09, 0x39, 0x15, 0x00, 0x25, 0x07, 0x35, 0x00, 0x46, 0x3B, 0x01, 0x65, 0x14, 0x75, 0x04, 0x95, 0x01, 0x81, 0x42, // hat, null state
        0x75, 0x04, 0x95, 0x01, 0x81, 0x01, // 4 bit pengisi
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x04, 0x81, 0x02, // X, Y, Z, Rz
        0xC0,
    )

    private val MOUSE_DESCRIPTOR = intArrayOf(
        0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, // Generic Desktop / Mouse / Application
        0x85, ReportId.MOUSE,
        0x09, 0x01, 0xA1, 0x00, // Pointer / Physical
        0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x95, 0x03, 0x75, 0x01, 0x81, 0x02, // 3 tombol
        0x95, 0x01, 0x75, 0x05, 0x81, 0x01, // pengisi 5 bit
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06, // X, Y, roda relatif
        0xC0, 0xC0,
    )

    fun descriptor(profile: HidProfile): ByteArray = when (profile) {
        HidProfile.FULL -> KEYBOARD_DESCRIPTOR + CONSUMER_DESCRIPTOR + MOUSE_DESCRIPTOR
        HidProfile.CONSUMER_ONLY -> CONSUMER_DESCRIPTOR
        HidProfile.GAMEPAD -> GAMEPAD_DESCRIPTOR + CONSUMER_DESCRIPTOR
        HidProfile.MOUSE -> MOUSE_DESCRIPTOR
    }.map { it.toByte() }.toByteArray()

    /** Report ID yang dideklarasikan descriptor, sesuai urutan kemunculan (tanpa duplikat). Dipakai agar GATT HOGP hanya memuat report yang benar-benar ada. */
    fun reportIds(descriptor: ByteArray): List<Int> {
        val d = descriptor.map { it.toInt() and 0xFF }
        val ids = LinkedHashSet<Int>()
        var i = 0
        while (i < d.size) {
            val prefix = d[i]
            if (prefix == 0xFE) { if (i + 1 >= d.size) break; i += 3 + d[i + 1]; continue }
            val len = if (prefix and 3 == 3) 4 else prefix and 3
            if (i + 1 + len > d.size) break
            if (((prefix shr 2) and 3) == 1 && (prefix shr 4) == 0x8) { var v = 0; for (k in 0 until len) v = v or (d[i + 1 + k] shl (8 * k)); ids += v }
            i += 1 + len
        }
        return ids.toList()
    }

    const val KEYBOARD_REPORT_BYTES = 8
    const val CONSUMER_REPORT_BYTES = 2
    const val MOUSE_REPORT_BYTES = 4
    const val GAMEPAD_REPORT_BYTES = 7
    /** Hat di luar 0..7 = tidak ada arah ditekan. */
    const val HAT_NEUTRAL = 8
    const val HAT_UP = 0
    const val HAT_RIGHT = 2
    const val HAT_DOWN = 4
    const val HAT_LEFT = 6
    /** Bit tombol A (Button 1). */
    const val GAMEPAD_BUTTON_A = 1
    const val SHIFT_MODIFIER = 0x02

    fun keyboardReport(modifier: Int, keyCode: Int): ByteArray =
        ByteArray(KEYBOARD_REPORT_BYTES).also { it[0] = modifier.toByte(); it[2] = keyCode.toByte() }

    fun keyboardRelease(): ByteArray = ByteArray(KEYBOARD_REPORT_BYTES)

    /** Usage 16 bit little-endian; usage 0 = lepas. */
    /** Panjang report (tanpa byte Report ID) untuk balasan GET_REPORT; null bila ID tidak dikenal. */
    fun reportSize(id: Int): Int? = when (id) {
        ReportId.KEYBOARD -> KEYBOARD_REPORT_BYTES
        ReportId.CONSUMER -> 2
        ReportId.MOUSE -> 4
        ReportId.GAMEPAD -> GAMEPAD_REPORT_BYTES
        else -> null
    }

    fun consumerReport(usage: Int): ByteArray = byteArrayOf((usage and 0xFF).toByte(), ((usage shr 8) and 0xFF).toByte())

    /** [buttons]: 15 bit (bit 0 = Button 1); [hat]: 0..7 atau [HAT_NEUTRAL]; sumbu 8 bit bertanda. */
    fun gamepadReport(buttons: Int, hat: Int, lx: Int = 0, ly: Int = 0, rx: Int = 0, ry: Int = 0): ByteArray = byteArrayOf(
        (buttons and 0xFF).toByte(), ((buttons shr 8) and 0x7F).toByte(), (hat and 0x0F).toByte(),
        lx.coerceIn(-127, 127).toByte(), ly.coerceIn(-127, 127).toByte(), rx.coerceIn(-127, 127).toByte(), ry.coerceIn(-127, 127).toByte(),
    )

    fun gamepadRelease(): ByteArray = gamepadReport(0, HAT_NEUTRAL)

    fun mouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int = 0): ByteArray =
        byteArrayOf((buttons and 0x07).toByte(), dx.coerceIn(-127, 127).toByte(), dy.coerceIn(-127, 127).toByte(), wheel.coerceIn(-127, 127).toByte())
}
