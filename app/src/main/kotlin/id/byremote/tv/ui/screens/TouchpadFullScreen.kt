package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowLeftIcon
import id.byremote.tv.ui.components.ArrowRightIcon
import id.byremote.tv.ui.components.ArrowUpIcon
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.ListRow

private val ARROW_SIZE = 56.dp

/**
 * Touchpad layar penuh (FR-TP-001/002). Sakelar mouse aktif hanya bila Bluetooth HID terhubung; bila tidak, alasannya ditampilkan.
 * Tombol panah di empat sisi (atas, bawah, kiri, kanan) dan tombol klik kiri/kanan di bawah; semuanya mengikuti kemampuan saluran
 * (jenis perangkat Mouse/touchpad tidak punya report keyboard, jadi panah nonaktif dengan alasannya).
 */
@Composable
fun TouchpadFullScreen(state: RemoteUiState, settings: Settings, actions: RemoteActions, onBack: () -> Unit) {
    var mouse by rememberSaveable { mutableStateOf(settings.btSubclass == "TOUCHPAD") } // jenis Touchpad: langsung mode kursor
    val mouseState = state.cap(Cap.MOUSE)
    ScreenScaffold(stringResource(R.string.nav_touchpad), onBack, scroll = false) {
        // Mode kursor hanya bila Bluetooth HID terhubung; selain itu touchpad bekerja sebagai panah lewat Wi-Fi dan itu dijelaskan
        // (dulu mengetuk baris ini menampilkan "tidak terhubung" padahal Wi-Fi sehat dan touchpad panah berfungsi).
        ListRow(stringResource(R.string.pad_mouse_mode), onClick = if (mouseState.enabled) ({ mouse = !mouse }) else null, trailing = { Switch(mouse && mouseState.enabled, null, enabled = mouseState.enabled) })
        if (!mouseState.enabled) Hint(stringResource(R.string.pad_dpad_mode_hint))
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                TouchpadSurface(settings, mouseMode = mouse && mouseState.enabled, actions = actions, modifier = Modifier.fillMaxSize())
                EdgeArrows(state, settings, actions)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                val left = stringResource(R.string.pad_click_left); val right = stringResource(R.string.pad_click_right)
                KeyButton(left, left, null, mouseState.enabled, actions::mouseClick, { mouseState.reason?.let(actions::showReason) }, Modifier.weight(1f), Sizes.KEY_HEIGHT.dp, settings.haptics)
                KeyButton(right, right, null, mouseState.enabled, actions::mouseRightClick, { mouseState.reason?.let(actions::showReason) }, Modifier.weight(1f), Sizes.KEY_HEIGHT.dp, settings.haptics)
            }
        }
    }
}

/** Panah atas/bawah/kiri/kanan di tepi bidang touchpad; dipakai juga oleh touchpad di layar Remote. */
@Composable
internal fun BoxScope.EdgeArrows(state: RemoteUiState, settings: Settings, actions: RemoteActions) {
    EdgeArrow(RemoteKey.UP, ArrowUpIcon, R.string.cd_up, state, settings, actions, Modifier.align(Alignment.TopCenter))
    EdgeArrow(RemoteKey.DOWN, ArrowDownIcon, R.string.cd_down, state, settings, actions, Modifier.align(Alignment.BottomCenter))
    EdgeArrow(RemoteKey.LEFT, ArrowLeftIcon, R.string.cd_left, state, settings, actions, Modifier.align(Alignment.CenterStart))
    EdgeArrow(RemoteKey.RIGHT, ArrowRightIcon, R.string.cd_right, state, settings, actions, Modifier.align(Alignment.CenterEnd))
}

@Composable
private fun EdgeArrow(key: RemoteKey, icon: ImageVector, description: Int, state: RemoteUiState, settings: Settings, actions: RemoteActions, modifier: Modifier) {
    val k = state.key(key)
    val desc = stringResource(description)
    Box(modifier.padding(Spacing.S.dp).size(ARROW_SIZE)) {
        KeyButton(
            null, desc, icon, k.enabled, { actions.press(key) }, { k.reason?.let(actions::showReason) }, Modifier.fillMaxSize(), ARROW_SIZE, settings.haptics,
            onHoldStart = { if (settings.holdToRepeat) actions.holdStart(key) }, onHoldEnd = { if (settings.holdToRepeat) actions.holdEnd() },
        )
    }
}
