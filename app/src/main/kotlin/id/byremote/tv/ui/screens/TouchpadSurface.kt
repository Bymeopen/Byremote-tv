package id.byremote.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import id.byremote.tv.ui.components.hcBorder
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.controller.ui.TouchpadGestureModel

private val SENSITIVITY = floatArrayOf(1f, 1.8f, 3f)

/**
 * Permukaan touchpad. Mode D-pad: sapuan ≥ ambang = arah (panjang = ulang), tap = OK. Mode mouse (HID): gerak relatif.
 * Gesture tidak dapat dipakai TalkBack, jadi ada aksi kustom Atas/Bawah/Kiri/Kanan/OK di semantik.
 */
@Composable
fun TouchpadSurface(settings: Settings, mouseMode: Boolean, actions: RemoteActions, modifier: Modifier = Modifier) {
    val model = remember(settings.swipeThresholdDp) { TouchpadGestureModel(settings.swipeThresholdDp) }
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.XL.dp)
    val labels = mapOf(
        RemoteKey.UP to stringResource(R.string.cd_up), RemoteKey.DOWN to stringResource(R.string.cd_down), RemoteKey.LEFT to stringResource(R.string.cd_left),
        RemoteKey.RIGHT to stringResource(R.string.cd_right), RemoteKey.OK to stringResource(R.string.cd_ok),
    )
    val description = stringResource(if (mouseMode) R.string.pad_hint_mouse else R.string.pad_hint)
    Box(
        modifier.background(MaterialTheme.colorScheme.surface, shape).hcBorder(shape)
            .semantics { contentDescription = description; customActions = labels.map { (k, l) -> CustomAccessibilityAction(l) { actions.press(k); true } } }
            .pointerInput(mouseMode, settings.touchpadSensitivity) {
                var dx = 0f; var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDrag = { change, drag ->
                        change.consume()
                        if (mouseMode) actions.mouseMove((drag.x * SENSITIVITY[settings.touchpadSensitivity - 1] / density).toInt(), (drag.y * SENSITIVITY[settings.touchpadSensitivity - 1] / density).toInt())
                        else { dx += drag.x / density; dy += drag.y / density }
                    },
                    onDragEnd = {
                        if (!mouseMode) model.swipe(dx, dy)?.let { key ->
                            if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            actions.press(key)
                            if (settings.holdToRepeat) repeat(model.repeats(dx, dy)) { actions.press(key) }
                        }
                    },
                )
            }
            .pointerInput(mouseMode) {
                detectTapGestures(onTap = { if (mouseMode) actions.mouseClick() else { if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); actions.press(model.tap()) } })
            },
        contentAlignment = Alignment.Center,
    ) { Text(description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.L.dp)) }
}
