package id.byremote.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
class DpadZone(val key: RemoteKey, val icon: ImageVector, val description: String, val enabled: Boolean)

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
            Canvas(Modifier.size(side)) {
                drawCircle(ringColor, radius = size.minDimension / 2)
                drawCircle(outline, radius = size.minDimension / 2, style = Stroke(width = 2.dp.toPx()))
            }
            @Composable
            fun zone(z: DpadZone, size: Dp, dx: Dp, dy: Dp, isCenter: Boolean) {
                Box(
                    Modifier
                        .offset(dx, dy)
                        .size(size)
                        .let { if (isCenter) it.clip(CircleShape).background(MaterialTheme.colorScheme.primary) else it }
                        .alpha(if (z.enabled) 1f else DISABLED_ALPHA)
                        .semantics(mergeDescendants = true) {
                            contentDescription = z.description; role = Role.Button
                            onClick(label = z.description) { if (z.enabled) onTap(z.key) else onDisabledTap(z.key); true }
                            if (!z.enabled) disabled()
                        }
                        .pointerInput(z.enabled, z.key) {
                            awaitEachGesture {
                                awaitFirstDown()
                                if (!z.enabled) { if (waitForUpOrCancellation() != null) onDisabledTap(z.key); return@awaitEachGesture }
                                onHoldStart(z.key)
                                val up = waitForUpOrCancellation()
                                onHoldEnd()
                                if (up != null) { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); onTap(z.key) }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(z.icon, null, tint = if (isCenter) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp)) }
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
