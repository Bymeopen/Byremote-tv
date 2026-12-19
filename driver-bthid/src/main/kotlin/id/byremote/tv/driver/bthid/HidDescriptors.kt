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
    const val STOP = 0x00B7
    const val FAST_FORWARD = 0x00B3
    const val REWIND = 0x00B4
    const val BRIGHTNESS_UP = 0x006F
    const val BRIGHTNESS_DOWN = 0x0070
    const val CALCULATOR = 0x0192
    const val BROWSER = 0x0196
    const val SEARCH = 0x0221 // AC Search
    const val REFRESH = 0x0227 // AC Refresh
}

/** ALL: keyboard + consumer + mouse + gamepad dalam satu perangkat (laptop/PC/HP). FULL: keyboard + consumer + mouse. CONSUMER_ONLY: hanya consumer. GAMEPAD (percobaan): gamepad + consumer. MOUSE: hanya mouse/touchpad (satu aplikasi HID, paling mudah diterima host). */
enum class HidProfile { FULL, CONSUMER_ONLY, GAMEPAD, MOUSE, ALL }

/**
 * Pemetaan jenis perangkat HID (Settings.btSubclass) + transport ke profil deskriptor. Pilihan eksplisit GAMEPAD, TOUCHPAD, ALL tetap.
 * Pairing BLE bawaan (COMBO) memakai ALL (keyboard + consumer + mouse + gamepad) supaya semua mode terhubung di host; klasik COMBO tetap FULL.
 * Mengganti Report Map menuntut host melupakan pemasangan lama (cache GATT).
 */
object HidProfiles {
    fun forSubclass(subclass: String, transport: String = "CLASSIC"): HidProfile = when (subclass) {
        "GAMEPAD" -> HidProfile.GAMEPAD
        "TOUCHPAD" -> HidProfile.MOUSE
        "ALL" -> HidProfile.ALL
        "COMBO" -> if (transport == "BLE") HidProfile.ALL else HidProfile.FULL
        else -> HidProfile.FULL
    }
}

/**
 * Descriptor HID dan pembangun report. Ukuran report (tanpa Report ID): keyboard 8 byte, consumer 2 byte, mouse 5 byte.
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

    /** Mouse: 5 tombol (kiri, kanan, tengah, mundur, maju), X, Y, roda vertikal (Generic Desktop Wheel) dan roda horizontal (Consumer AC Pan), semuanya relatif 8 bit. */
    private val MOUSE_DESCRIPTOR = intArrayOf(
        0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, // Generic Desktop / Mouse / Application
        0x85, ReportId.MOUSE,
        0x09, 0x01, 0xA1, 0x00, // Pointer / Physical
        0x05, 0x09, 0x19, 0x01, 0x29, 0x05, 0x15, 0x00, 0x25, 0x01, 0x95, 0x05, 0x75, 0x01, 0x81, 0x02, // 5 tombol
        0x95, 0x01, 0x75, 0x03, 0x81, 0x01, // pengisi 3 bit
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06, // X, Y, roda relatif
        0x05, 0x0C, 0x0A, 0x38, 0x02, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x01, 0x81, 0x06, // AC Pan relatif
        0xC0, 0xC0,
    )

    fun descriptor(profile: HidProfile): ByteArray = when (profile) {
        HidProfile.FULL -> KEYBOARD_DESCRIPTOR + CONSUMER_DESCRIPTOR + MOUSE_DESCRIPTOR
        HidProfile.CONSUMER_ONLY -> CONSUMER_DESCRIPTOR
        HidProfile.GAMEPAD -> GAMEPAD_DESCRIPTOR + CONSUMER_DESCRIPTOR
        HidProfile.MOUSE -> MOUSE_DESCRIPTOR
        HidProfile.ALL -> KEYBOARD_DESCRIPTOR + CONSUMER_DESCRIPTOR + MOUSE_DESCRIPTOR + GAMEPAD_DESCRIPTOR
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
    const val MOUSE_REPORT_BYTES = 5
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
        ReportId.MOUSE -> MOUSE_REPORT_BYTES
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

    /** [buttons]: bit 0 kiri, 1 kanan, 2 tengah, 3 mundur, 4 maju; [wheel] vertikal (+ = gulir naik), [pan] horizontal (+ = kanan). */
    fun mouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int = 0, pan: Int = 0): ByteArray =
        byteArrayOf((buttons and 0x1F).toByte(), dx.coerceIn(-127, 127).toByte(), dy.coerceIn(-127, 127).toByte(), wheel.coerceIn(-127, 127).toByte(), pan.coerceIn(-127, 127).toByte())

    /** Report keyboard dengan hingga 6 tombol sekaligus (6KRO). */
    fun keyboardChord(modifier: Int, keyCodes: List<Int>): ByteArray =
        ByteArray(KEYBOARD_REPORT_BYTES).also { r -> r[0] = modifier.toByte(); keyCodes.take(6).forEachIndexed { i, k -> r[2 + i] = k.toByte() } }
}

/** Kode tombol keyboard (HID Usage Tables, halaman 0x07) dan bit pengubah. */
object HidKeys {
    const val CTRL = 0x01; const val SHIFT = 0x02; const val ALT = 0x04; const val GUI = 0x08
    const val RIGHT_CTRL = 0x10; const val RIGHT_SHIFT = 0x20; const val ALT_GR = 0x40; const val RIGHT_GUI = 0x80
    const val A = 0x04; const val C = 0x06; const val D = 0x07; const val F = 0x09; const val L = 0x0F; const val R = 0x15
    const val S = 0x16; const val T = 0x17; const val V = 0x19; const val W = 0x1A; const val X = 0x1B; const val Y = 0x1C; const val Z = 0x1D
    const val ENTER = 0x28; const val ESC = 0x29; const val BACKSPACE = 0x2A; const val TAB = 0x2B; const val SPACE = 0x2C
    const val CAPS_LOCK = 0x39
    const val F1 = 0x3A // F1..F12 = 0x3A..0x45
    const val PRINT_SCREEN = 0x46; const val SCROLL_LOCK = 0x47; const val PAUSE = 0x48
    const val INSERT = 0x49; const val HOME = 0x4A; const val PAGE_UP = 0x4B; const val DELETE = 0x4C; const val END = 0x4D; const val PAGE_DOWN = 0x4E
    const val RIGHT = 0x4F; const val LEFT = 0x50; const val DOWN = 0x51; const val UP = 0x52
    const val MENU = 0x65

    fun function(n: Int): Int = if (n in 1..12) F1 + n - 1 else error("F$n tidak ada")
}
