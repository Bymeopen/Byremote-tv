package id.byremote.tv.driver.bthid

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

sealed interface InputResult {
    /** [dropped]: karakter non-ASCII yang dibuang (UI memperingatkan "tidak didukung via Bluetooth"). */
    data class Sent(val dropped: List<Char> = emptyList()) : InputResult
    data object NotConnected : InputResult
}

/** Mengirim report ke TV yang terhubung. Setiap tombol yang ditekan selalu dilepas di blok `finally` (tanpa bisa dibatalkan). */
class HidInput(
    private val platform: HidPlatform,
    private val connectedAddress: () -> String?,
    private val keyGapMs: Long = DEFAULT_KEY_GAP_MS,
) {
    suspend fun typeText(text: String): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        val plan = HidKeyboardText.plan(text)
        for (stroke in plan.strokes) {
            try {
                platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardReport(stroke.modifier, stroke.keyCode))
                if (keyGapMs > 0) delay(keyGapMs)
            } finally {
                withContext(NonCancellable) { platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
            }
        }
        return InputResult.Sent(plan.dropped)
    }

    /** Menekan satu tombol keyboard (mis. panah) lalu melepasnya; pelepasan selalu terkirim. */
    suspend fun pressKeyboardKey(keyCode: Int): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        try {
            platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardReport(0, keyCode))
            delay(DEFAULT_TAP_MS)
        } finally {
            withContext(NonCancellable) { platform.sendReport(address, ReportId.KEYBOARD, HidDescriptors.keyboardRelease()) }
        }
        return InputResult.Sent()
    }

    suspend fun pressConsumer(usage: Int, holdMs: Long = DEFAULT_TAP_MS): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        try {
            platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(usage))
            delay(holdMs)
        } finally {
            withContext(NonCancellable) { platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(0)) }
        }
        return InputResult.Sent()
    }

    /** Menahan tombol consumer selama [whileHeld]; usage selalu dilepas di `finally`. */
    suspend fun holdConsumer(usage: Int, whileHeld: suspend () -> Unit): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        try {
            platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(usage))
            whileHeld()
        } finally {
            withContext(NonCancellable) { platform.sendReport(address, ReportId.CONSUMER, HidDescriptors.consumerReport(0)) }
        }
        return InputResult.Sent()
    }

    /** Gerak relatif; selisih besar dipecah menjadi beberapa report (-127..127 per sumbu). */
    fun moveMouse(dx: Int, dy: Int, buttons: Int = 0): InputResult {
        val address = connectedAddress() ?: return InputResult.NotConnected
        var rx = dx
        var ry = dy
        do {
            val sx = rx.coerceIn(-MAX_DELTA, MAX_DELTA)
            val sy = ry.coerceIn(-MAX_DELTA, MAX_DELTA)
            platform.sendReport(address, ReportId.MOUSE, HidDescriptors.mouseReport(buttons, sx, sy))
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
