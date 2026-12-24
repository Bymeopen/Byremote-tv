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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import id.byremote.tv.ui.components.ArrowRightIcon
import id.byremote.tv.ui.components.ArrowLeftIcon
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowUpIcon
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
    // Gestur hidup lintas komposisi: aksi dan haptik dibaca lewat state terbaru, bukan tangkapan lama.
    val act by androidx.compose.runtime.rememberUpdatedState(actions)
    val hapticsOn by androidx.compose.runtime.rememberUpdatedState(settings.haptics)
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.XL.dp)
    val labels = mapOf(
        RemoteKey.UP to stringResource(R.string.cd_up), RemoteKey.DOWN to stringResource(R.string.cd_down), RemoteKey.LEFT to stringResource(R.string.cd_left),
        RemoteKey.RIGHT to stringResource(R.string.cd_right), RemoteKey.OK to stringResource(R.string.cd_ok),
    )
    val description = stringResource(if (mouseMode) R.string.pad_hint_mouse else R.string.pad_hint)
    // Kilat arah singkat (UXR-131): arah yang terdeteksi terlihat sebentar di sisi bidang; OK di tengah.
    var flash by remember { androidx.compose.runtime.mutableStateOf<RemoteKey?>(null) }
    var flashTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(flashTick) { if (flashTick > 0) { kotlinx.coroutines.delay(FLASH_MS); flash = null } }
    fun doFlash(k: RemoteKey) { flash = k; flashTick++ }
    Box(
        modifier.background(MaterialTheme.colorScheme.surface, shape).hcBorder(shape)
            .semantics { contentDescription = description; customActions = labels.map { (k, l) -> CustomAccessibilityAction(l) { act.press(k); true } } }
            .pointerInput(mouseMode, settings.touchpadSensitivity, settings.swipeThresholdDp) {
                var dx = 0f; var dy = 0f
                val motion = PointerMotion(SENSITIVITY[(settings.touchpadSensitivity - 1).coerceIn(0, 2)])
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f; motion.reset() },
                    onDrag = { change, drag ->
                        change.consume()
                        if (mouseMode) {
                            val st = motion.move(drag.x / density, drag.y / density, change.uptimeMillis - change.previousUptimeMillis)
                            if (st.dx != 0 || st.dy != 0) act.mouseMove(st.dx, st.dy)
                        } else {
                            // Kontinu seperti remote touchpad Google TV: tiap melewati ambang saat jari MASIH bergerak satu panah terkirim
                            // (dulu hanya satu panah setelah jari diangkat, jadi menggulir daftar panjang terasa lambat).
                            val s = TouchpadGestureModel.steps(dx + drag.x / density, dy + drag.y / density, settings.swipeThresholdDp)
                            dx = s.remainderDx; dy = s.remainderDy
                            for (key in s.keys) {
                                if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                doFlash(key); act.press(key)
                            }
                        }
                    },
                    onDragEnd = {},
                )
            }
            .pointerInput(mouseMode) {
                detectTapGestures(onTap = { if (mouseMode) act.mouseClick() else { if (hapticsOn) haptic.performHapticFeedback(HapticFeedbackType.Confirm); doFlash(model.tap()); act.press(model.tap()) } })
            },
        contentAlignment = Alignment.Center,
    ) {
        // Padding horizontal selebar tombol panah tepi (±84 dp) supaya petunjuk tidak terpotong di balik tombol kiri/kanan (terlihat di layar pengguna).
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 76.dp, vertical = Spacing.L.dp))
        flash?.let { k ->
            val icon = when (k) { RemoteKey.UP -> ArrowUpIcon; RemoteKey.DOWN -> ArrowDownIcon; RemoteKey.LEFT -> ArrowLeftIcon; RemoteKey.RIGHT -> ArrowRightIcon; else -> id.byremote.tv.ui.components.CheckIcon }
            val at = when (k) { RemoteKey.UP -> Alignment.TopCenter; RemoteKey.DOWN -> Alignment.BottomCenter; RemoteKey.LEFT -> Alignment.CenterStart; RemoteKey.RIGHT -> Alignment.CenterEnd; else -> Alignment.Center }
            androidx.compose.material3.Icon(icon, null, tint = androidx.compose.ui.graphics.Color(id.byremote.tv.ui.theme.LocalTactile.current.led), modifier = Modifier.align(at).padding(Spacing.L.dp).size(40.dp))
        }
    }
}

private const val FLASH_MS = 180L
