package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.byremote.tv.R
import id.byremote.tv.controller.LogCategory
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.ui.components.ButtonGroup
import id.byremote.tv.ui.components.DangerAction
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import id.byremote.tv.controller.ui.LogLineView
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction
import id.byremote.tv.ui.theme.LocalStatusColors

@Composable
private fun levelLabel(l: LogLevel) = stringResource(when (l) { LogLevel.DEBUG -> R.string.log_filter_all; LogLevel.INFO -> R.string.log_filter_info; LogLevel.WARN -> R.string.log_filter_warn; LogLevel.ERROR -> R.string.log_filter_error })

@Composable
private fun categoryLabel(c: LogCategory) = stringResource(when (c) {
    LogCategory.ALL -> R.string.log_cat_all; LogCategory.NETWORK -> R.string.log_cat_network; LogCategory.PAIRING -> R.string.log_cat_pairing
    LogCategory.SESSION -> R.string.log_cat_session; LogCategory.HID -> R.string.log_cat_hid; LogCategory.IR -> R.string.log_cat_ir
    LogCategory.ORCHESTRATOR -> R.string.log_cat_orchestrator; LogCategory.UI -> R.string.log_cat_ui; LogCategory.SYSTEM -> R.string.log_cat_system
})

/**
 * Layar log sistem. [lines] sudah terbaru-di-atas dan dibatasi; [total] jumlah baris pada filter ini (berkas bagikan memuat semuanya).
 * Tingkat ditandai dengan teks (INFO/WARN/ERROR) selain warna, supaya terbaca tanpa membedakan warna.
 */
@Composable
fun LogScreen(lines: List<LogLineView>, total: Int, filter: LogLevel, onFilter: (LogLevel) -> Unit, onCopy: () -> Unit, onShare: () -> Unit, onClear: () -> Unit, onBack: () -> Unit,
    category: LogCategory = LogCategory.ALL, onCategory: (LogCategory) -> Unit = {}, query: String = "", onQuery: (String) -> Unit = {}) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.log_title), onBack, scroll = false) {
        // Kepala (filter, pencarian, aksi) ikut menggulir bersama daftar: pada font besar atau layar pendek daftar tidak tergencet kontrol.
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Hint(stringResource(R.string.log_privacy))
            ButtonGroup(LogLevel.entries.map { l ->
                { m: Modifier -> if (l == filter) PrimaryAction(levelLabel(l), { onFilter(l) }, m, capsule = false) else SecondaryAction(levelLabel(l), { onFilter(l) }, m) }
            })
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                for (c in LogCategory.entries) FilterChip(selected = c == category, onClick = { onCategory(c) }, label = { Text(categoryLabel(c)) })
            }
            OutlinedTextField(
                value = query, onValueChange = onQuery, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.log_search_hint)) },
                trailingIcon = if (query.isNotEmpty()) { { TextButton({ onQuery("") }) { Text(stringResource(R.string.log_search_clear)) } } } else null,
            )
            val actions = stringResource(R.string.log_copy) to stringResource(R.string.log_share)
            ButtonGroup(listOf<@Composable (Modifier) -> Unit>(
                { m -> SecondaryAction(actions.first, onCopy, m, enabled = total > 0) },
                { m -> SecondaryAction(actions.second, onShare, m, enabled = total > 0) },
                { m -> DangerAction(stringResource(R.string.log_clear), { confirm = true }, m, enabled = total > 0) },
            ))
            Text(stringResource(R.string.log_count, total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (lines.isEmpty()) item { Hint(stringResource(R.string.log_empty)) }
            else items(lines) { LogRow(it) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.log_clear_title)) }, text = { Text(stringResource(R.string.log_clear_body)) },
        confirmButton = { TextButton({ confirm = false; onClear() }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun LogRow(line: LogLineView) {
    val color: Color = when (line.level) {
        LogLevel.ERROR -> MaterialTheme.colorScheme.error
        LogLevel.WARN -> LocalStatusColors.current.warning
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(Modifier.fillMaxWidth()) {
        if (line.level != null) Text("${line.time}  ${line.level}", style = MaterialTheme.typography.labelSmall, color = color)
        Text(line.body, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp), color = color)
    }
}
