package id.byremote.tv.driver.bthid

/** Report ID pada descriptor default (FR-BT-006). */
object ReportId {
    const val KEYBOARD = 1
    const val CONSUMER = 2
    const val MOUSE = 3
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

enum class HidProfile { FULL, CONSUMER_ONLY }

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
    }.map { it.toByte() }.toByteArray()

    const val KEYBOARD_REPORT_BYTES = 8
    const val CONSUMER_REPORT_BYTES = 2
    const val MOUSE_REPORT_BYTES = 4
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
        else -> null
    }

    fun consumerReport(usage: Int): ByteArray = byteArrayOf((usage and 0xFF).toByte(), ((usage shr 8) and 0xFF).toByte())

    fun mouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int = 0): ByteArray =
        byteArrayOf((buttons and 0x07).toByte(), dx.coerceIn(-127, 127).toByte(), dy.coerceIn(-127, 127).toByte(), wheel.coerceIn(-127, 127).toByte())
}
