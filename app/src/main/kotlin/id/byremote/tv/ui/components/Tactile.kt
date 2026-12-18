package id.byremote.tv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull
import id.byremote.tv.controller.ui.Motion
import id.byremote.tv.ui.theme.LocalTactile

/** Tebal tepi bawah (bibir) permukaan taktil; hilang saat ditekan (UXR-113). */
val TACTILE_DEPTH: Dp = 3.dp

private fun Long.c() = Color(this)

/**
 * Permukaan taktil Konsep A: gradien tipis atas→bawah, bibir bawah ([edge]), highlight tepi atas, bayangan lembut. [pressed] (0..1) dibaca di fase gambar
 * sehingga animasi tekan tidak memicu rekomposisi. Mode [flat] atau palet tidak `raised` (kontras tinggi): isi datar + garis tegas, tanpa bayangan sebagai pembeda.
 * Gradien dibuat sekali per ukuran (drawWithCache), bukan per frame.
 */
@Composable
fun Modifier.tactileSurface(
    shape: Shape, top: Long, bottom: Long, edge: Long,
    pressed: () -> Float = { 0f }, flat: Boolean = false, depth: Dp = TACTILE_DEPTH,
): Modifier {
    val t = LocalTactile.current
    val raised = t.raised && !flat
    val base = if (raised) this.shadow(5.dp, shape, clip = false, ambientColor = t.shadow.c(), spotColor = t.shadow.c()) else this
    val topC = top.c(); val bottomC = bottom.c(); val edgeC = edge.c(); val highlight = t.highlight.c()
    return base.drawWithCache {
        val d = if (raised) depth.toPx() else 0f
        val body = shape.createOutline(Size(size.width, size.height - d), layoutDirection, this)
        val brush = if (raised) Brush.verticalGradient(listOf(topC, bottomC), 0f, size.height - d) else Brush.verticalGradient(listOf(topC, topC))
        val stroke = Stroke(1.5.dp.toPx())
        onDrawBehind {
            if (!raised) {
                drawOutline(body, brush)
                if (!flat) drawOutline(body, edgeC, style = Stroke(2.dp.toPx()))
            } else {
                val p = pressed().coerceIn(0f, 1f)
                translate(0f, d) { drawOutline(body, edgeC) } // bibir bawah
                translate(0f, d * p) {
                    drawOutline(body, brush)
                    clipRect(bottom = size.height * 0.4f) { drawOutline(body, highlight, style = stroke) }
                }
            }
        }
    }
}

/** Nilai animasi tekan 0..1 (ease-out, token Motion); dibaca lewat lambda di fase gambar. */
@Composable
fun animatedPress(pressed: Boolean): State<Float> = animateFloatAsState(if (pressed) 1f else 0f, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.SHORT_MS), label = "tactilePress")

/**
 * Gestur tekan bersama (tombol, tuas, cincin): umpan haptic saat lepas, hold-repeat lewat [onHoldStart]/[onHoldEnd], tombol nonaktif tetap bisa diketuk untuk alasan.
 * Logika sama dengan KeyButton sebelumnya; dipindah agar tidak digandakan.
 */
fun Modifier.pressGesture(
    enabled: Boolean, haptic: HapticFeedback, haptics: Boolean,
    onPressedChange: (Boolean) -> Unit, onClick: () -> Unit, onDisabledTap: () -> Unit,
    onHoldStart: (() -> Unit)? = null, onHoldEnd: (() -> Unit)? = null,
    /** true saat tahan melewati [HOLD_INDICATOR_MS] (pengulangan mulai): tombol menampilkan penanda "mengulang" dan memberi satu getar ringan (UXR-131). */
    onRepeatingChange: ((Boolean) -> Unit)? = null,
): Modifier = pointerInput(enabled, onHoldStart, onHoldEnd) {
    awaitEachGesture {
        awaitFirstDown()
        onPressedChange(true)
        try {
            if (!enabled) {
                if (waitForUpOrCancellation() != null) onDisabledTap()
            } else {
                onHoldStart?.invoke()
                var up: androidx.compose.ui.input.pointer.PointerInputChange?
                if (onHoldStart != null) {
                    var returned = false
                    up = withTimeoutOrNull(HOLD_INDICATOR_MS) { waitForUpOrCancellation().also { returned = true } }
                    if (!returned) { // masih ditahan: pengulangan dimulai
                        onRepeatingChange?.invoke(true)
                        if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        up = waitForUpOrCancellation()
                        onRepeatingChange?.invoke(false)
                    }
                } else up = waitForUpOrCancellation()
                onHoldEnd?.invoke()
                if (up != null) {
                    if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onClick()
                }
            }
        } finally { onPressedChange(false); onRepeatingChange?.invoke(false) }
    }
}

/** Ambang tahan sebelum penanda pengulangan muncul; sejajar dengan penundaan hold di AppViewModel (400 ms). */
const val HOLD_INDICATOR_MS = 400L

/** Bantu: keadaan tekan lokal. */
@Composable
fun rememberPressState() = remember { mutableStateOf(false) }

/** Batas hanya untuk mode kontras tinggi (palet datar): pada palet biasa kedalaman datang dari nada permukaan, bukan garis (UXR-101). */
@Composable
fun Modifier.hcBorder(shape: Shape): Modifier {
    val t = LocalTactile.current
    return if (t.raised) this else this.then(Modifier.border(2.dp, Color(t.keyEdge), shape))
}
