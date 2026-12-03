package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface InputResult {
    /** [dropped]: karakter non-ASCII yang dibuang (UI memperingatkan "tidak didukung via Bluetooth"). */
    data class Sent(val dropped: List<String> = emptyList()) : InputResult
    data object NotConnected : InputResult
    /** Platform menolak report (layanan HID mati, izin dicabut): jangan dilaporkan sukses. */
    data object SendFailed : InputResult
}

/** Mengirim report ke TV yang terhubung. Setiap tombol yang ditekan selalu dilepas di blok `finally` (tanpa bisa dibatalkan). */
class HidInput(
    private val platform: HidPlatform,
    private val connectedAddress: () -> String?,
    private val keyGapMs: Long = DEFAULT_KEY_GAP_MS,
    private val log: DiagLog? = null,
) {
    // Satu pengirim per Report ID: report "lepas" (nol) milik satu operasi tidak boleh melepas tombol operasi lain.
    private val keyboardLock = Mutex()
    private val consumerLock = Mutex()
    private val mouseLock = Mutex()
    private val gamepadLock = Mutex()

    suspend fun typeText(text: String): InputResult = keyboardLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected.also { log?.log("hid_text", mapOf("result" to "NotConnected", "chars" to text.length), LogLevel.WARN) }
        val plan = HidKeyboardText.plan(text)
        val t0 = System.nanoTime()
        for (stroke in plan.strokes) {
            var pressed = false
            try {
                pressed = platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardReport(stroke.modifier, stroke.keyCode))
                if (pressed && keyGapMs > 0) delay(keyGapMs)
            } finally {
                withContext(NonCancellable) { release(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
            }
            if (!pressed) return@withLock InputResult.SendFailed.also { log?.log("hid_text", mapOf("result" to "SendFailed", "chars" to text.length, "strokes" to plan.strokes.size), LogLevel.WARN) }
            if (keyGapMs > 0) delay(keyGapMs) // jeda setelah lepas: huruf ganda ("ll") tidak ditelan TV lambat
        }
        // Hanya jumlah: teks yang diketik tidak pernah dicatat.
        log?.log("hid_text", mapOf("result" to "Sent", "chars" to text.length, "strokes" to plan.strokes.size, "dropped" to plan.dropped.size, "ms" to (System.nanoTime() - t0) / 1_000_000))
        InputResult.Sent(plan.dropped)
    }

    /** Menekan satu tombol keyboard (mis. panah) lalu melepasnya; pelepasan selalu terkirim. */
    suspend fun pressKeyboardKey(keyCode: Int): InputResult = keyboardLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        // Kode digit disamarkan: urutan angka bisa berupa PIN.
        log?.log("hid_keyboard_key", mapOf("scan" to if (keyCode in 0x1E..0x27) "DIGIT" else "0x%02X".format(keyCode)), LogLevel.DEBUG)
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardReport(0, keyCode))
            if (pressed) delay(DEFAULT_TAP_MS)
        } finally {
            withContext(NonCancellable) { release(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    suspend fun pressConsumer(usage: Int, holdMs: Long = DEFAULT_TAP_MS): InputResult = consumerLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        log?.log("hid_consumer", mapOf("usage" to "0x%03X".format(usage), "hold_ms" to holdMs), LogLevel.DEBUG)
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(usage))
            if (pressed) delay(holdMs)
        } finally {
            withContext(NonCancellable) { release(address, ReportId.CONSUMER, HidDescriptors.consumerReport(0)) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    /** Menahan tombol consumer selama [whileHeld]; usage selalu dilepas di `finally`. */
    suspend fun holdConsumer(usage: Int, whileHeld: suspend () -> Unit): InputResult = consumerLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(usage))
            if (pressed) whileHeld()
        } finally {
            withContext(NonCancellable) { release(address, ReportId.CONSUMER, HidDescriptors.consumerReport(0)) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    /**
     * Mengirim report "lepas" dan mencobanya lagi bila gagal sesaat (buffer BT penuh, link berkedip): tombol yang gagal
     * dilepas membuat TV mengulang tombol itu terus. Gagal terus tercatat WARN.
     */
    private suspend fun release(address: String, id: Int, report: ByteArray) {
        repeat(RELEASE_ATTEMPTS) { attempt ->
            if (platform.sendReport(address, id, report)) return
            if (attempt < RELEASE_ATTEMPTS - 1) delay(RELEASE_RETRY_MS)
        }
        log?.log("hid_release_failed", mapOf("report_id" to id), LogLevel.WARN)
    }

    /** Menekan tombol gamepad dan/atau arah hat sebentar lalu melepasnya; pelepasan selalu terkirim. */
    suspend fun pressGamepad(buttons: Int, hat: Int = HidDescriptors.HAT_NEUTRAL): InputResult = gamepadLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        log?.log("hid_gamepad", mapOf("buttons" to buttons, "hat" to hat), LogLevel.DEBUG)
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.GAMEPAD, HidDescriptors.gamepadReport(buttons, hat))
            if (pressed) delay(DEFAULT_TAP_MS)
        } finally {
            withContext(NonCancellable) { release(address, ReportId.GAMEPAD, HidDescriptors.gamepadRelease()) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    /** Klik kiri: tekan lalu lepas; pelepasan selalu terkirim walau dibatalkan, dan tidak berselang-seling dengan gerak. */
    /** [buttons]: 1 = kiri, 2 = kanan, 4 = tengah (bit tombol HID). */
    suspend fun clickMouse(buttons: Int = 1): InputResult = mouseLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        log?.log("hid_mouse_click", mapOf("buttons" to buttons), LogLevel.DEBUG)
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.MOUSE, HidDescriptors.mouseReport(buttons, 0, 0))
            if (pressed) delay(DEFAULT_TAP_MS)
        } finally {
            withContext(NonCancellable) { release(address, ReportId.MOUSE, HidDescriptors.mouseReport(0, 0, 0)) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    private var heldButtons = 0

    /**
     * Menahan atau melepas tombol mouse (seret/drag). Gerak berikutnya ikut membawa tombol yang ditahan. Mengirim report tanpa gerak
     * agar host melihat perubahan tombol segera.
     */
    suspend fun setMouseButtons(buttons: Int): InputResult = mouseLock.withLock {
        val address = connectedAddress() ?: run { heldButtons = 0; return@withLock InputResult.NotConnected }
        heldButtons = buttons and 0x1F
        log?.log("hid_mouse_buttons", mapOf("buttons" to heldButtons), LogLevel.DEBUG)
        if (platform.sendReport(address, ReportId.MOUSE, HidDescriptors.mouseReport(heldButtons, 0, 0))) InputResult.Sent() else InputResult.SendFailed
    }

    /** Menggulir: [wheel] vertikal (+ = naik), [pan] horizontal (+ = kanan); satuan "klik" roda, bukan piksel. */
    suspend fun scroll(wheel: Int, pan: Int = 0): InputResult = mouseLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        if (platform.sendReport(address, ReportId.MOUSE, HidDescriptors.mouseReport(heldButtons, 0, 0, wheel, pan))) InputResult.Sent() else InputResult.SendFailed
    }

    /** Menekan kombinasi (mis. Ctrl+C, Alt+Tab) sebentar lalu melepasnya; pelepasan selalu terkirim. */
    suspend fun tapChord(modifier: Int, keyCodes: List<Int>, holdMs: Long = DEFAULT_TAP_MS): InputResult = keyboardLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        log?.log("hid_chord", mapOf("modifier" to modifier, "count" to keyCodes.size), LogLevel.DEBUG) // hanya jumlah: tombol bisa berupa isi kata sandi
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardChord(modifier, keyCodes))
            if (pressed) delay(holdMs)
        } finally {
            withContext(NonCancellable) { release(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    /** Status gamepad lengkap (tombol, hat, dua stik); tidak dilepas otomatis: pemanggil mengirim status netral saat jari diangkat. */
    suspend fun gamepadState(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int): InputResult = gamepadLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        if (platform.sendReport(address, ReportId.GAMEPAD, HidDescriptors.gamepadReport(buttons, hat, lx, ly, rx, ry))) InputResult.Sent() else InputResult.SendFailed
    }

    /** Gerak relatif; selisih besar dipecah menjadi beberapa report (-127..127 per sumbu). */
    fun moveMouse(dx: Int, dy: Int, buttons: Int = 0): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        var rx = dx
        var ry = dy
        do {
            val sx = rx.coerceIn(-MAX_DELTA, MAX_DELTA)
            val sy = ry.coerceIn(-MAX_DELTA, MAX_DELTA)
            if (!platform.sendReport(address, ReportId.MOUSE, HidDescriptors.mouseReport(buttons or heldButtons, sx, sy))) {
                log?.log("hid_mouse_move_failed", mapOf("dx" to sx, "dy" to sy), LogLevel.WARN)
                return InputResult.SendFailed
            }
            rx -= sx
            ry -= sy
        } while (rx != 0 || ry != 0)
        // Tiap gerak dicatat terlalu ramai: hanya gerak pertama dan tiap ke-25 (cukup untuk membuktikan gerak sampai ke pengirim).
        if (moveCount++ % MOVE_LOG_EVERY == 0) log?.log("hid_mouse_move", mapOf("dx" to dx, "dy" to dy, "count" to moveCount), LogLevel.DEBUG)
        return InputResult.Sent()
    }

    private var moveCount = 0

    companion object {
        private const val MOVE_LOG_EVERY = 25
        const val DEFAULT_KEY_GAP_MS: Long = 10
        const val DEFAULT_TAP_MS: Long = 40
        private const val MAX_DELTA = 127
        private const val RELEASE_ATTEMPTS = 3
        private const val RELEASE_RETRY_MS = 20L
    }
}
