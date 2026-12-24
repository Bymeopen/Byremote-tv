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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import id.byremote.tv.ui.components.CopyIcon
import id.byremote.tv.ui.components.ShareIcon
import id.byremote.tv.ui.components.MoreIcon
import id.byremote.tv.ui.components.ArrowUpIcon
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ListRow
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
private fun Boolean.toInt() = if (this) 1 else 0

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
    onSave: () -> Unit = {}, category: LogCategory = LogCategory.ALL, onCategory: (LogCategory) -> Unit = {}, query: String = "", onQuery: (String) -> Unit = {}) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    ScreenScaffold(
        stringResource(R.string.log_screen_title), onBack, scroll = false,
        // Salin dan Bagikan di bilah atas; Hapus (destruktif) disembunyikan dalam menu lanjutan dengan konfirmasi (UXR-129).
        actions = {
            IconButton(onCopy, enabled = total > 0) { Icon(CopyIcon, stringResource(R.string.cd_log_copy)) }
            IconButton(onShare, enabled = total > 0) { Icon(ShareIcon, stringResource(R.string.cd_log_share)) }
            Box {
                IconButton({ menuOpen = true }) { Icon(MoreIcon, stringResource(R.string.cd_log_more)) }
                DropdownMenu(menuOpen, { menuOpen = false }) {
                    DropdownMenuItem({ Text(stringResource(R.string.log_save)) }, { menuOpen = false; onSave() }, enabled = total > 0)
                    DropdownMenuItem({ Text(stringResource(R.string.log_clear), color = MaterialTheme.colorScheme.error) }, { menuOpen = false; confirm = true }, enabled = total > 0)
                }
            }
        },
    ) {
        // Kepala (pencarian, saring) ikut menggulir bersama daftar: pada font besar atau layar pendek daftar tidak tergencet kontrol.
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    OutlinedTextField(
                        value = query, onValueChange = onQuery, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.log_search_hint)) },
                        trailingIcon = if (query.isNotEmpty()) { { TextButton({ onQuery("") }) { Text(stringResource(R.string.log_search_clear)) } } } else null,
                    )
                    // Tingkat dan kategori dilipat dalam satu bagian "Saring"; label menunjukkan bila ada saring aktif.
                    val active = (filter != LogLevel.INFO).toInt() + (category != LogCategory.ALL).toInt()
                    ListRow(
                        stringResource(R.string.log_filter_toggle) + if (active > 0) " ($active)" else "", onClick = { filterOpen = !filterOpen },
                        trailing = { Icon(if (filterOpen) ArrowUpIcon else ArrowDownIcon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                    if (filterOpen) {
                        ButtonGroup(LogLevel.entries.map { l ->
                            { m: Modifier -> if (l == filter) PrimaryAction(levelLabel(l), { onFilter(l) }, m, capsule = false) else SecondaryAction(levelLabel(l), { onFilter(l) }, m) }
                        })
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                            for (c in LogCategory.entries) FilterChip(selected = c == category, onClick = { onCategory(c) }, label = { Text(categoryLabel(c)) })
                        }
                    }
                    Text(stringResource(R.string.log_count, total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Hint(stringResource(R.string.log_privacy)) // tepat sebelum daftar/aksi bagikan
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
