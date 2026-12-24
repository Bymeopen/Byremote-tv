package id.byremote.tv.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.ui.Spacing
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import id.byremote.tv.R
import id.byremote.tv.controller.ui.AppShortcut
import id.byremote.tv.controller.ui.ShortcutError
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.ListRow
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction

@Composable
private fun errorText(e: ShortcutError) = stringResource(when (e) {
    ShortcutError.NAME_EMPTY -> R.string.shortcuts_err_name_empty
    ShortcutError.NAME_TOO_LONG -> R.string.shortcuts_err_name_long
    ShortcutError.LINK_EMPTY -> R.string.shortcuts_err_link_empty
    ShortcutError.LINK_INVALID -> R.string.shortcuts_err_link_invalid
    ShortcutError.DUPLICATE_NAME -> R.string.shortcuts_err_duplicate
    ShortcutError.TOO_MANY -> R.string.shortcuts_err_too_many
})

/** Sunting pintasan aplikasi: tambah, ubah (ketuk baris), hapus, kembalikan bawaan. [onSave] mengembalikan alasan penolakan atau null bila tersimpan. */
@Composable
fun ShortcutsScreen(shortcuts: List<AppShortcut>, onSave: (Int?, String, String) -> ShortcutError?, onDelete: (Int) -> Unit, onReset: () -> Unit, onBack: () -> Unit, onMove: (Int, Int) -> Unit = { _, _ -> }) {
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<ShortcutError?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    fun clear() { editing = null; name = ""; link = ""; error = null }

    val formBring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    androidx.compose.runtime.LaunchedEffect(editing) { if (editing != null) formBring.bringIntoView() } // ketuk baris: formulir di bawah daftar ikut terlihat

    ScreenScaffold(stringResource(R.string.shortcuts_title), onBack) {
        // Daftar dahulu, formulir di bawahnya (UXR-128); baris yang sedang disunting ditandai dengan nada latar.
        for ((i, s) in shortcuts.withIndex()) {
            val rowShape = androidx.compose.foundation.shape.RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp)
            val mark = if (editing == i) Modifier.clip(rowShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = Spacing.S.dp) else Modifier
            ListRow(s.name, modifier = mark, subtitle = s.link.removePrefix("https://").removePrefix("www."), subtitleMaxLines = 1, onClick = { editing = i; name = s.name; link = s.link; error = null }, stackOnLargeFont = true, trailing = {
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton({ if (editing == i) editing = i - 1 else if (editing == i - 1) editing = i; onMove(i, -1) }, enabled = i > 0) { androidx.compose.material3.Icon(id.byremote.tv.ui.components.ArrowUpIcon, stringResource(R.string.shortcuts_move_up, s.name)) }
                    androidx.compose.material3.IconButton({ if (editing == i) editing = i + 1 else if (editing == i + 1) editing = i; onMove(i, 1) }, enabled = i < shortcuts.lastIndex) { androidx.compose.material3.Icon(id.byremote.tv.ui.components.ArrowDownIcon, stringResource(R.string.shortcuts_move_down, s.name)) }
                    SecondaryAction(stringResource(R.string.action_delete), { confirmDelete = i })
                }
            })
        }
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(formBring), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            OutlinedTextField(name, { name = it; error = null }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.shortcuts_name)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                isError = error == ShortcutError.NAME_EMPTY || error == ShortcutError.NAME_TOO_LONG || error == ShortcutError.DUPLICATE_NAME)
            OutlinedTextField(link, { link = it; error = null }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.shortcuts_link)) },
                supportingText = { Text(stringResource(R.string.shortcuts_link_example)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                isError = error == ShortcutError.LINK_EMPTY || error == ShortcutError.LINK_INVALID)
            error?.let { Hint(errorText(it), error = true) }
            PrimaryAction(stringResource(if (editing == null) R.string.shortcuts_add else R.string.shortcuts_save), { error = onSave(editing, name, link); if (error == null) clear() })
            if (editing != null) SecondaryAction(stringResource(R.string.shortcuts_cancel_edit), ::clear, Modifier.fillMaxWidth())
        }
        SecondaryAction(stringResource(R.string.shortcuts_reset), { confirmReset = true }, Modifier.fillMaxWidth())
    }
    confirmDelete?.let { i ->
        val target = shortcuts.getOrNull(i)
        if (target == null) confirmDelete = null
        else androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.shortcuts_delete_title, target.name)) }, text = { Text(stringResource(R.string.shortcuts_delete_body)) },
            confirmButton = { androidx.compose.material3.TextButton({ confirmDelete = null; onDelete(i); if (editing == i) clear() else editing?.let { e -> if (e > i) editing = e - 1 } }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { androidx.compose.material3.TextButton({ confirmDelete = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmReset) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(stringResource(R.string.shortcuts_reset)) }, text = { Text(stringResource(R.string.shortcuts_reset_body)) },
        confirmButton = { androidx.compose.material3.TextButton({ confirmReset = false; onReset(); clear() }) { Text(stringResource(R.string.shortcuts_reset), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirmReset = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}
