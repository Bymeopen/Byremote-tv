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

    companion object {
        const val DEFAULT_THRESHOLD_DP = 24f; const val MAX_REPEATS = 8
        /** Paling banyak panah per kejadian geser: lonjakan besar tidak menumpuk perintah. */
        const val MAX_STEPS_PER_EVENT = 3

        /** Hasil geser kontinu: panah yang harus dikirim SEKARANG dan sisa jarak (dp) yang dibawa ke kejadian berikutnya. */
        class Steps(val keys: List<RemoteKey>, val remainderDx: Float, val remainderDy: Float)

        /**
         * Geser kontinu (gaya touchpad Google TV): tiap jarak kumulatif pada sumbu dominan melewati [thresholdDp] satu panah
         * dikirim lalu ambang itu dikurangkan; sisa dibawa. Di bawah ambang tidak ada yang terkirim.
         */
        fun steps(dxDp: Float, dyDp: Float, thresholdDp: Float): Steps {
            var dx = dxDp; var dy = dyDp
            val keys = ArrayList<RemoteKey>()
            val th = thresholdDp.coerceAtLeast(1f)
            while (keys.size < MAX_STEPS_PER_EVENT && maxOf(abs(dx), abs(dy)) >= th) {
                if (abs(dx) >= abs(dy)) { keys += if (dx > 0) RemoteKey.RIGHT else RemoteKey.LEFT; dx -= if (dx > 0) th else -th; dy = 0f } // sumbu minor dikuras: drift kecil tidak boleh menumpuk jadi panah tak diminta
                else { keys += if (dy > 0) RemoteKey.DOWN else RemoteKey.UP; dy -= if (dy > 0) th else -th; dx = 0f }
            }
            return Steps(keys, dx, dy)
        }
    }
}
