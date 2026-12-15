package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import id.byremote.tv.R
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction

/** Kirim berkas ke TV. Pemilih berkas sistem (SAF) dibuka oleh pemanggil; layar ini hanya memicu. */
@Composable
fun SendFileScreen(sharing: Boolean, onPickWifi: () -> Unit, onPickBluetooth: () -> Unit, onStop: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.send_file_title), onBack) {
        Hint(stringResource(R.string.send_file_hint_wifi))
        PrimaryAction(stringResource(R.string.send_file_wifi), onPickWifi, Modifier.fillMaxWidth())
        if (sharing) { Hint(stringResource(R.string.send_file_active)); SecondaryAction(stringResource(R.string.send_file_stop), onStop, Modifier.fillMaxWidth()) }
        Hint(stringResource(R.string.send_file_hint_bt))
        SecondaryAction(stringResource(R.string.send_file_bt), onPickBluetooth, Modifier.fillMaxWidth())
    }
}
