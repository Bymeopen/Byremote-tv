package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction

enum class AdbPhase { IDLE, CONNECTING, AUTHENTICATING, WAITING, RUNNING, DONE, FAILED_CONNECT, FAILED_APPROVAL, FAILED_PROTOCOL }
enum class AdbFilter { ALL, BLUETOOTH, REMOTE, WIFI }

/** [filterCounts]: jumlah baris cocok per saringan (setelah selesai). */
data class AdbUi(
    val phase: AdbPhase = AdbPhase.IDLE, val host: String = "", val hostError: Boolean = false, val model: String = "", val android: String = "",
    val lines: Int = 0, val truncated: Boolean = false, val filter: AdbFilter = AdbFilter.ALL, val filterCounts: Map<AdbFilter, Int> = emptyMap(), val detail: String = "",
)

@Composable
fun AdbLogScreen(ui: AdbUi, onHost: (String) -> Unit, onFetch: () -> Unit, onFilter: (AdbFilter) -> Unit, onShare: () -> Unit, onBack: () -> Unit) {
    val busy = ui.phase in setOf(AdbPhase.CONNECTING, AdbPhase.AUTHENTICATING, AdbPhase.WAITING, AdbPhase.RUNNING)
    ScreenScaffold(stringResource(R.string.adb_title), onBack) {
        androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in listOf(R.string.adb_step1, R.string.adb_step2, R.string.adb_step3, R.string.adb_step4)) Text(stringResource(r))
            id.byremote.tv.ui.components.LongHint(stringResource(R.string.adb_limit))
        }
        OutlinedTextField(ui.host, onHost, label = { Text(stringResource(R.string.adb_host)) }, singleLine = true, isError = ui.hostError, enabled = !busy, modifier = Modifier.fillMaxWidth())
        if (ui.hostError) Hint(stringResource(R.string.adb_invalid_host), error = true)
        PrimaryAction(stringResource(R.string.adb_fetch), onFetch, Modifier.fillMaxWidth(), enabled = !busy)
        if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        when (ui.phase) {
            AdbPhase.IDLE -> Unit
            AdbPhase.CONNECTING -> Hint(stringResource(R.string.adb_state_connecting))
            AdbPhase.AUTHENTICATING -> Hint(stringResource(R.string.adb_state_auth))
            AdbPhase.WAITING -> Hint(stringResource(R.string.adb_state_waiting))
            AdbPhase.RUNNING -> Hint(stringResource(R.string.adb_state_running))
            AdbPhase.FAILED_CONNECT -> Hint(stringResource(R.string.adb_err_connect), error = true)
            AdbPhase.FAILED_APPROVAL -> Hint(stringResource(R.string.adb_err_not_approved), error = true)
            AdbPhase.FAILED_PROTOCOL -> Hint(stringResource(R.string.adb_err_protocol, ui.detail), error = true)
            AdbPhase.DONE -> {
                Text(stringResource(R.string.adb_done, ui.model.ifBlank { "?" }, ui.android.ifBlank { "?" }, ui.lines))
                if (ui.truncated) Hint(stringResource(R.string.adb_truncated))
                Text(stringResource(R.string.adb_filter_title))
                for (row in AdbFilter.entries.chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in row) {
                        val label = stringResource(when (f) { AdbFilter.ALL -> R.string.adb_filter_all; AdbFilter.BLUETOOTH -> R.string.adb_filter_bt; AdbFilter.REMOTE -> R.string.adb_filter_remote; AdbFilter.WIFI -> R.string.adb_filter_wifi }) + " (${ui.filterCounts[f] ?: 0})"
                        if (f == ui.filter) PrimaryAction(label, { onFilter(f) }, Modifier.weight(1f)) else SecondaryAction(label, { onFilter(f) }, Modifier.weight(1f))
                    }
                }
                PrimaryAction(stringResource(R.string.adb_share), onShare, Modifier.fillMaxWidth())
            }
        }
    }
}
