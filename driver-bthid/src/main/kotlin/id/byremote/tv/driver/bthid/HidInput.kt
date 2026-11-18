package id.byremote.tv.driver.bthid

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface InputResult {
    /** [dropped]: karakter non-ASCII yang dibuang (UI memperingatkan "tidak didukung via Bluetooth"). */
    data class Sent(val dropped: List<Char> = emptyList()) : InputResult
    data object NotConnected : InputResult
    /** Platform menolak report (layanan HID mati, izin dicabut): jangan dilaporkan sukses. */
    data object SendFailed : InputResult
}

/** Mengirim report ke TV yang terhubung. Setiap tombol yang ditekan selalu dilepas di blok `finally` (tanpa bisa dibatalkan). */
class HidInput(
    private val platform: HidPlatform,
    private val connectedAddress: () -> String?,
    private val keyGapMs: Long = DEFAULT_KEY_GAP_MS,
) {
    // Satu pengirim per Report ID: report "lepas" (nol) milik satu operasi tidak boleh melepas tombol operasi lain.
    private val keyboardLock = Mutex()
    private val consumerLock = Mutex()

    suspend fun typeText(text: String): InputResult = keyboardLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        val plan = HidKeyboardText.plan(text)
        for (stroke in plan.strokes) {
            var pressed = false
            try {
                pressed = platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardReport(stroke.modifier, stroke.keyCode))
                if (pressed && keyGapMs > 0) delay(keyGapMs)
            } finally {
                withContext(NonCancellable) { platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
            }
            if (!pressed) return@withLock InputResult.SendFailed
            if (keyGapMs > 0) delay(keyGapMs) // jeda setelah lepas: huruf ganda ("ll") tidak ditelan TV lambat
        }
        InputResult.Sent(plan.dropped)
    }

    /** Menekan satu tombol keyboard (mis. panah) lalu melepasnya; pelepasan selalu terkirim. */
    suspend fun pressKeyboardKey(keyCode: Int): InputResult = keyboardLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardReport(0, keyCode))
            if (pressed) delay(DEFAULT_TAP_MS)
        } finally {
            withContext(NonCancellable) { platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    suspend fun pressConsumer(usage: Int, holdMs: Long = DEFAULT_TAP_MS): InputResult = consumerLock.withLock {
        val address = connectedAddress() ?: return@withLock InputResult.NotConnected
        var pressed = false
        try {
            pressed = platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(usage))
            if (pressed) delay(holdMs)
        } finally {
            withContext(NonCancellable) { platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(0)) }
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
            withContext(NonCancellable) { platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(0)) }
        }
        if (pressed) InputResult.Sent() else InputResult.SendFailed
    }

    /** Gerak relatif; selisih besar dipecah menjadi beberapa report (-127..127 per sumbu). */
    fun moveMouse(dx: Int, dy: Int, buttons: Int = 0): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        var rx = dx
        var ry = dy
        do {
            val sx = rx.coerceIn(-MAX_DELTA, MAX_DELTA)
            val sy = ry.coerceIn(-MAX_DELTA, MAX_DELTA)
            if (!platform.sendReport(address, ReportId.MOUSE, HidDescriptors.mouseReport(buttons, sx, sy))) return InputResult.SendFailed
            rx -= sx
            ry -= sy
        } while (rx != 0 || ry != 0)
        return InputResult.Sent()
    }

    companion object {
        const val DEFAULT_KEY_GAP_MS: Long = 10
        const val DEFAULT_TAP_MS: Long = 40
        private const val MAX_DELTA = 127
    }
}
