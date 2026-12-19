package id.byremote.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.hcBorder
import kotlin.math.abs

private val MOUSE_SENS = floatArrayOf(1f, 1.8f, 3f)
private const val TAP_MAX_MS = 250L
private const val DOUBLE_TAP_MS = 300L
private const val TAP_SLOP_DP = 10f
private const val SCROLL_STEP_DP = 18f

/**
 * Permukaan mouse HID: satu jari = gerak kursor, ketuk = klik kiri, ketuk dua jari = klik kanan, tiga jari = klik tengah,
 * geser dua jari = gulir, ketuk lalu sentuh-geser = seret. Dipakai Pusat Input dan layar utama perangkat Bluetooth bukan TV.
 * TalkBack tidak bisa memakai gesture, jadi klik kiri/kanan dan gulir tersedia sebagai aksi kustom.
 * [usable] false: gesture mati, ketukan memanggil [onDisabledTap] (alasan nonaktif).
 */
@Composable
fun MousePad(
    settings: Settings, input: InputActions, usable: Boolean, locked: Boolean, hint: String, modifier: Modifier = Modifier,
    onDisabledTap: () -> Unit = {},
) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val sens = MOUSE_SENS[(settings.touchpadSensitivity - 1).coerceIn(0, 2)]
    val shape = RoundedCornerShape(Radius.XL.dp)
    val left = stringResource(R.string.pad_click_left); val right = stringResource(R.string.pad_click_right)
    val up = stringResource(R.string.ic_scroll_up); val down = stringResource(R.string.ic_scroll_down)
    Box(
        modifier.background(MaterialTheme.colorScheme.surface, shape).hcBorder(shape)
            .semantics {
                contentDescription = hint
                if (usable) customActions = listOf(
                    CustomAccessibilityAction(left) { input.inputMouseClick(1); true }, CustomAccessibilityAction(right) { input.inputMouseClick(2); true },
                    CustomAccessibilityAction(up) { input.inputScroll(1, 0); true }, CustomAccessibilityAction(down) { input.inputScroll(-1, 0); true },
                )
            }
            .pointerInput(usable, sens, locked) {
                if (!usable) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false); do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed }); onDisabledTap() }
                    return@pointerInput
                }
                var lastTapEnd = -2 * DOUBLE_TAP_MS // negatif: jam awal uji (uptime kecil) tidak dianggap ketukan ganda
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startMs = down.uptimeMillis
                    val dragMode = !locked && startMs - lastTapEnd in 1..DOUBLE_TAP_MS // ketuk lalu sentuh-geser = seret
                    if (dragMode) input.inputMouseButtons(1)
                    val motion = PointerMotion(sens); val wheel = PointerAccumulator(SCROLL_STEP_DP * density); val pan = PointerAccumulator(SCROLL_STEP_DP * density)
                    var maxPointers = 1; var travel = 0f; var endMs = startMs
                    do {
                        val event = awaitPointerEvent()
                        endMs = event.changes.maxOf { it.uptimeMillis }
                        val pressed = event.changes.filter { it.pressed }
                        maxPointers = maxOf(maxPointers, pressed.size)
                        if (pressed.size >= 2) {
                            // Dua jari: gulir ala "natural" (jari turun = isi turun = roda naik).
                            val dx = pressed.map { it.positionChange().x }.average().toFloat(); val dy = pressed.map { it.positionChange().y }.average().toFloat()
                            travel += abs(dx) + abs(dy)
                            val w = wheel.add(dy); val p = pan.add(-dx)
                            if (w != 0 || p != 0) input.inputScroll(w, p)
                        } else if (pressed.size == 1) {
                            val c = pressed[0].positionChange()
                            travel += abs(c.x) + abs(c.y)
                            val st = motion.move(c.x / density, c.y / density, pressed[0].uptimeMillis - pressed[0].previousUptimeMillis)
                            if (st.dx != 0 || st.dy != 0) input.inputMouseMove(st.dx, st.dy)
                        }
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    val duration = endMs - startMs
                    if (dragMode) input.inputMouseButtons(if (locked) 1 else 0)
                    else if (duration <= TAP_MAX_MS && travel <= TAP_SLOP_DP * density) {
                        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        input.inputMouseClick(when (maxPointers) { 1 -> 1; 2 -> 2; else -> 4 })
                        lastTapEnd = endMs
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) { Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.L.dp)) }
}

/**
 * Pengganti [InputActions] bila [RemoteActions] bukan juga implementasi [InputActions] (mis. aksi palsu di tes): hanya gerak dan klik
 * kiri/kanan yang tersedia lewat RemoteActions; sisanya diabaikan.
 */
class RemoteMouseAdapter(private val actions: RemoteActions) : InputActions {
    override fun inputChord(modifier: Int, keys: List<Int>) {}
    override fun inputText(text: String, modifier: Int) { if (modifier == 0) actions.typeKeys(text) }
    override fun inputConsumer(usage: Int) {}
    override fun inputMouseMove(dx: Int, dy: Int) = actions.mouseMove(dx, dy)
    override fun inputMouseButtons(buttons: Int) {}
    override fun inputMouseClick(buttons: Int) { when (buttons) { 1 -> actions.mouseClick(); 2 -> actions.mouseRightClick() } }
    override fun inputScroll(wheel: Int, pan: Int) {}
    override fun inputGamepad(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) {}
}
