package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction

/** Keadaan layar Remote AC (IR). [total] = jumlah kandidat; [buttons] terisi bila kode sudah cocok. */
data class AcUi(val noEmitter: Boolean = false, val total: Int = 0, val index: Int = 0, val label: String = "", val found: Boolean = false, val buttons: List<String> = emptyList())

/** Wizard coba-kode AC lalu papan tombol dari berkas terpilih. Percobaan: AC hanya merespons bila kodenya cocok dengan merek/model AC. */
@Composable
fun AcRemoteScreen(ui: AcUi, onSendTrial: () -> Unit, onWorked: () -> Unit, onNext: () -> Unit, onButton: (String) -> Unit, onReset: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.ac_title), onBack) {
        when {
            ui.noEmitter -> Hint(stringResource(R.string.ac_no_emitter), error = true)
            ui.total == 0 -> Hint(stringResource(R.string.ac_empty), error = true)
            ui.found -> {
                Hint(stringResource(R.string.ac_found, ui.label))
                for (row in ui.buttons.chunked(3)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (b in row) SecondaryAction(b.replace('_', ' '), { onButton(b) }, Modifier.weight(1f))
                    repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                }
                SecondaryAction(stringResource(R.string.ac_reset), onReset, Modifier.fillMaxWidth())
            }
            else -> {
                Hint(stringResource(R.string.ac_trial_hint))
                Text(stringResource(R.string.ac_trial_progress, ui.index + 1, ui.total, ui.label), style = MaterialTheme.typography.bodyLarge)
                PrimaryAction(stringResource(R.string.ac_send_trial), onSendTrial, Modifier.fillMaxWidth())
                SecondaryAction(stringResource(R.string.ac_worked), onWorked, Modifier.fillMaxWidth())
                SecondaryAction(stringResource(R.string.ac_next), onNext, Modifier.fillMaxWidth())
            }
        }
    }
}
