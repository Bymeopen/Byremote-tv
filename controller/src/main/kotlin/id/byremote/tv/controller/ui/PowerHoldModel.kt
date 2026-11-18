package id.byremote.tv.controller.ui

/**
 * Power harus ditahan [holdMs] (keputusan pemilik, ADR 0006). Tap singkat tidak mengirim apa pun. Terpicu tepat sekali per tekanan
 * ketika ambang tercapai (umpan balik langsung), tanpa menunggu tombol dilepas.
 */
class PowerHoldModel(private val holdMs: Long = Motion.POWER_HOLD_MS) {
    private var pressedAt: Long? = null
    private var fired = false

    val isPressed: Boolean get() = pressedAt != null

    /** True bila tekanan ini sudah mengirim; dipakai agar lepas setelah terkirim tidak dianggap tap singkat. */
    val hasFired: Boolean get() = fired

    fun press(nowMs: Long) { pressedAt = nowMs; fired = false }

    /** 0..1 untuk indikator progres. */
    fun progress(nowMs: Long): Float = pressedAt?.let { ((nowMs - it).toFloat() / holdMs).coerceIn(0f, 1f) } ?: 0f

    /** @return true tepat sekali, saat ambang pertama kali terlewati. */
    fun tick(nowMs: Long): Boolean {
        val start = pressedAt ?: return false
        if (fired || nowMs - start < holdMs) return false
        fired = true
        return true
    }

    /** Dilepas atau dibatalkan (jari keluar tombol): reset tanpa mengirim. */
    fun release() { pressedAt = null; fired = false }
}
