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
    var mouse by rememberSaveable { mutableStateOf(false) }
    val mouseState = state.cap(Cap.MOUSE)
    ScreenScaffold(stringResource(R.string.nav_touchpad), onBack, scroll = false) {
        ListRow(stringResource(R.string.pad_mouse_mode), onClick = { if (mouseState.enabled) mouse = !mouse else mouseState.reason?.let(actions::showReason) }, trailing = { Switch(mouse && mouseState.enabled, null, enabled = mouseState.enabled) })
        mouseState.reason?.let { if (!mouseState.enabled) Hint(reasonText(it)) }
        TouchpadSurface(settings, mouseMode = mouse && mouseState.enabled, actions = actions, modifier = Modifier.fillMaxSize())
    }
}
