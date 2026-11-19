package id.byremote.tv.ui.components

import androidx.compose.foundation.Canvas
import id.byremote.tv.controller.ui.Motion
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.Sizes

/** Satu zona D-pad: tombol logis, ikon, label aksesibilitas, dan apakah aktif. */
class DpadZone(val key: RemoteKey, val icon: ImageVector, val description: String, val enabled: Boolean, val label: String? = null)

/**
 * D-pad cincin (≥64 dp per segmen, OK ≥72 dp). Gambar di Canvas; tiap zona juga punya kotak semantik transparan supaya TalkBack
 * dapat memfokuskannya satu per satu. Tekan-tahan memanggil [onHoldStart]/[onHoldEnd] (ulang oleh pemanggil); tap memanggil [onTap].
 */
@Composable
fun DpadRing(
    up: DpadZone, down: DpadZone, left: DpadZone, right: DpadZone, ok: DpadZone,
    onTap: (RemoteKey) -> Unit, onDisabledTap: (RemoteKey) -> Unit,
    onHoldStart: (RemoteKey) -> Unit, onHoldEnd: () -> Unit,
    modifier: Modifier = Modifier, haptics: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val ringColor = MaterialTheme.colorScheme.primaryContainer
    val outline = MaterialTheme.colorScheme.outline
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side: Dp = minOf(maxWidth, maxHeight).coerceAtLeast((Sizes.DPAD_SEGMENT_MIN * 3).dp)
        val okSize = (side.value * 0.34f).coerceAtLeast(Sizes.DPAD_OK_MIN.toFloat()).dp
        val segment = ((side.value - okSize.value) / 2f).coerceAtLeast(Sizes.DPAD_SEGMENT_MIN.toFloat()).dp
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.size(side).pointerInput(up, down, left, right) {
                    // Sudut cincin (di luar kotak segmen) juga menekan arah terdekat: dihitung dari sudut sentuh terhadap pusat, kuadran 45°.
                    awaitEachGesture {
                        val down0 = awaitFirstDown()
                        val c = Offset(size.width / 2f, size.height / 2f); val v = down0.position - c
                        if (v.getDistance() > minOf(size.width, size.height) / 2f) return@awaitEachGesture
                        val z = if (kotlin.math.abs(v.x) > kotlin.math.abs(v.y)) (if (v.x > 0) right else left) else (if (v.y > 0) down else up)
                        if (!z.enabled) { if (waitForUpOrCancellation() != null) onDisabledTap(z.key); return@awaitEachGesture }
                        onHoldStart(z.key)
                        val up1 = waitForUpOrCancellation()
                        onHoldEnd()
                        if (up1 != null) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); onTap(z.key) }
                    }
                },
            ) {
                val r = size.minDimension / 2
                drawCircle(ringColor, radius = r)
                drawCircle(outline, radius = r, style = Stroke(width = 2.dp.toPx()))
                // Pemisah diagonal antar segmen (empat arah), dari tepi tombol OK ke tepi cincin.
                val inner = okSize.toPx() / 2 + 2.dp.toPx()
                for (deg in listOf(45f, 135f, 225f, 315f)) {
                    val rad = Math.toRadians(deg.toDouble()); val dx = Math.cos(rad).toFloat(); val dy = Math.sin(rad).toFloat()
                    drawLine(outline.copy(alpha = 0.6f), Offset(center.x + dx * inner, center.y + dy * inner), Offset(center.x + dx * (r - 2.dp.toPx()), center.y + dy * (r - 2.dp.toPx())), strokeWidth = 1.dp.toPx())
                }
            }
            @Composable
            fun zone(z: DpadZone, size: Dp, dx: Dp, dy: Dp, isCenter: Boolean) {
                var pressed by remember { mutableStateOf(false) }
                val glow by animateFloatAsState(if (pressed && z.enabled) 1f else 0f, tween(Motion.SHORT_MS), label = "dpadGlow")
                val press by animateFloatAsState(if (pressed && z.enabled) Motion.PRESS_SCALE else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "dpadScale")
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .offset(dx, dy)
                        .size(size)
                        .graphicsLayer { scaleX = press; scaleY = press }
                        .drawBehind { if (glow > 0f) drawCircle(accent.copy(alpha = (if (isCenter) 0.30f else 0.22f) * glow), radius = this.size.minDimension * (if (isCenter) 0.5f else 0.42f)) }
                        .let { if (isCenter) it.clip(CircleShape).background(MaterialTheme.colorScheme.surface).border(1.dp, outline, CircleShape) else it }
                        .alpha(if (z.enabled) 1f else DISABLED_ALPHA)
                        .semantics(mergeDescendants = true) {
                            contentDescription = z.description; role = Role.Button
                            onClick(label = z.description) { if (z.enabled) onTap(z.key) else onDisabledTap(z.key); true }
                            if (!z.enabled) disabled()
                        }
                        .pointerInput(z.enabled, z.key) {
                            awaitEachGesture {
                                awaitFirstDown()
                                pressed = true
                                try {
                                    if (!z.enabled) { if (waitForUpOrCancellation() != null) onDisabledTap(z.key); return@awaitEachGesture }
                                    onHoldStart(z.key)
                                    val up = waitForUpOrCancellation()
                                    onHoldEnd()
                                    if (up != null) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); onTap(z.key) }
                                } finally { pressed = false }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (z.label != null) Text(z.label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    else Icon(z.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
                }
            }
            val reach = (side.value / 2f - segment.value / 2f).dp
            zone(up, segment, 0.dp, -reach, false)
            zone(down, segment, 0.dp, reach, false)
            zone(left, segment, -reach, 0.dp, false)
            zone(right, segment, reach, 0.dp, false)
            zone(ok, okSize, 0.dp, 0.dp, true)
        }
    }
}
