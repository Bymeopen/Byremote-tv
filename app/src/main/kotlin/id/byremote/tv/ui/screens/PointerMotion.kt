package id.byremote.tv.ui.screens

import kotlin.math.hypot

/** Selisih kursor bulat hasil satu gerakan jari. */
data class PointerStep(val dx: Int, val dy: Int)

/**
 * Gerak jari (dp) → gerak kursor (piksel logis) dengan DUA perbaikan atas pemotongan `toInt()` per-peristiwa:
 *  1. sisa pecahan disimpan (gerak lambat tidak lagi hilang jadi dx=0 dy=0),
 *  2. akselerasi berbasis kecepatan jari: pelan ≈ 1×, cepat sampai [MAX_GAIN]× — kursor menempuh layar penuh dengan sapuan pendek tetapi tetap presisi saat pelan.
 */
class PointerMotion(private val sensitivity: Float) {
    private val x = PointerAccumulator(1f)
    private val y = PointerAccumulator(1f)

    fun move(dxDp: Float, dyDp: Float, dtMs: Long): PointerStep {
        val speed = hypot(dxDp, dyDp) / dtMs.coerceAtLeast(1L) // dp per ms
        val gain = 1f + (speed * ACCEL_PER_DP_MS).coerceAtMost(MAX_GAIN - 1f)
        return PointerStep(x.add(dxDp * sensitivity * gain), y.add(dyDp * sensitivity * gain))
    }

    fun reset() { x.reset(); y.reset() }

    companion object {
        const val MAX_GAIN = 3f
        const val ACCEL_PER_DP_MS = 0.8f
    }
}
