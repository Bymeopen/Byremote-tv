package id.byremote.tv.controller.ui

import id.byremote.tv.controller.RemoteKey
import kotlin.math.abs

/** Gesture touchpad → tombol D-pad (FR-TP-001): sapuan ≥ ambang = arah; tap = OK; sapuan panjang = ulang. */
class TouchpadGestureModel(private val thresholdDp: Float = DEFAULT_THRESHOLD_DP, private val repeatEveryDp: Float = DEFAULT_THRESHOLD_DP) {
    /** Sumbu dominan menentukan arah. Null bila di bawah ambang. */
    fun swipe(dxDp: Float, dyDp: Float): RemoteKey? {
        if (maxOf(abs(dxDp), abs(dyDp)) < thresholdDp) return null
        return if (abs(dxDp) >= abs(dyDp)) { if (dxDp > 0) RemoteKey.RIGHT else RemoteKey.LEFT } else { if (dyDp > 0) RemoteKey.DOWN else RemoteKey.UP }
    }

    /** Jumlah pengulangan tambahan untuk sapuan panjang (tiap [repeatEveryDp] setelah ambang pertama). */
    fun repeats(dxDp: Float, dyDp: Float): Int {
        val d = maxOf(abs(dxDp), abs(dyDp))
        return if (d < thresholdDp) 0 else ((d - thresholdDp) / repeatEveryDp).toInt().coerceAtMost(MAX_REPEATS) // batas: sapuan panjang tidak menumpuk perintah setelah jari diangkat
    }

    fun tap(): RemoteKey = RemoteKey.OK

    companion object { const val DEFAULT_THRESHOLD_DP = 24f; const val MAX_REPEATS = 8 }
}
