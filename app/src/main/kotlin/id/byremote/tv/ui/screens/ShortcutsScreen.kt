package id.byremote.tv.ui.screens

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
fun ShortcutsScreen(shortcuts: List<AppShortcut>, onSave: (Int?, String, String) -> ShortcutError?, onDelete: (Int) -> Unit, onReset: () -> Unit, onBack: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<ShortcutError?>(null) }
    fun clear() { editing = null; name = ""; link = ""; error = null }

    ScreenScaffold(stringResource(R.string.shortcuts_title), onBack) {
        OutlinedTextField(name, { name = it; error = null }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.shortcuts_name)) },
            isError = error == ShortcutError.NAME_EMPTY || error == ShortcutError.NAME_TOO_LONG || error == ShortcutError.DUPLICATE_NAME)
        OutlinedTextField(link, { link = it; error = null }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.shortcuts_link)) },
            isError = error == ShortcutError.LINK_EMPTY || error == ShortcutError.LINK_INVALID)
        error?.let { Hint(errorText(it), error = true) }
        PrimaryAction(stringResource(if (editing == null) R.string.shortcuts_add else R.string.shortcuts_save), { error = onSave(editing, name, link); if (error == null) clear() })
        if (editing != null) SecondaryAction(stringResource(R.string.shortcuts_cancel_edit), ::clear, Modifier.fillMaxWidth())
        for ((i, s) in shortcuts.withIndex()) {
            ListRow(s.name, subtitle = s.link, onClick = { editing = i; name = s.name; link = s.link; error = null }, trailing = {
                SecondaryAction(stringResource(R.string.action_delete), { onDelete(i); if (editing == i) clear() })
            })
        }
        SecondaryAction(stringResource(R.string.shortcuts_reset), { onReset(); clear() }, Modifier.fillMaxWidth())
    }
}
