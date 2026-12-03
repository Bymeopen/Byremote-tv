package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.ListRow

/** Touchpad layar penuh (FR-TP-001/002). Sakelar mouse aktif hanya bila Bluetooth HID terhubung; bila tidak, alasannya ditampilkan. */
@Composable
fun TouchpadFullScreen(state: RemoteUiState, settings: Settings, actions: RemoteActions, onBack: () -> Unit) {
    var mouse by rememberSaveable { mutableStateOf(settings.btSubclass == "TOUCHPAD") } // jenis Touchpad: langsung mode kursor
    val mouseState = state.cap(Cap.MOUSE)
    ScreenScaffold(stringResource(R.string.nav_touchpad), onBack, scroll = false) {
        // Mode kursor hanya bila Bluetooth HID terhubung; selain itu touchpad bekerja sebagai panah lewat Wi-Fi dan itu dijelaskan
        // (dulu mengetuk baris ini menampilkan "tidak terhubung" padahal Wi-Fi sehat dan touchpad panah berfungsi).
        ListRow(stringResource(R.string.pad_mouse_mode), onClick = if (mouseState.enabled) ({ mouse = !mouse }) else null, trailing = { Switch(mouse && mouseState.enabled, null, enabled = mouseState.enabled) })
        if (!mouseState.enabled) Hint(stringResource(R.string.pad_dpad_mode_hint))
        TouchpadSurface(settings, mouseMode = mouse && mouseState.enabled, actions = actions, modifier = Modifier.fillMaxSize())
    }
}
