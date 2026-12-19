package id.byremote.tv.ui.screens

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.InAppKeyboardLayout
import id.byremote.tv.controller.ui.KbKey
import id.byremote.tv.controller.ui.KbLayer
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.BackspaceIcon
import id.byremote.tv.ui.components.EnterIcon
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.SecondaryAction

/**
 * Papan ketik di dalam aplikasi (bukan keyboard HP): tiap ketukan langsung dikirim ke TV sebagai tombol, jadi tidak perlu menunggu TV meminta
 * keyboard dan tidak memunculkan keyboard sistem. Hanya huruf kecil, angka, dan beberapa simbol (Remote v2 tidak membawa Shift).
 */
@Composable
fun InAppKeyboard(state: RemoteUiState, actions: RemoteActions, haptics: Boolean, onUsePhoneKeyboard: () -> Unit) {
    var layer by rememberSaveable { mutableStateOf(KbLayer.LETTERS) }
    val text = state.cap(Cap.TEXT)
    val bs = state.key(RemoteKey.BACKSPACE)
    text.reason?.let { if (!text.enabled) Hint(reasonText(it)) }
    for (row in InAppKeyboardLayout.rows(layer)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS.dp), modifier = Modifier.fillMaxWidth()) {
            for (k in row) {
                val m = Modifier.weight(if (k is KbKey.Space) SPACE_WEIGHT else if (k is KbKey.Layer || k is KbKey.Enter || k is KbKey.Backspace) WIDE_WEIGHT else 1f)
                when (k) {
                    is KbKey.Char -> KeyButton(k.label, stringResource(R.string.kb_key_char, k.label), null, text.enabled, { actions.typeKeys(k.ch.toString()) }, { text.reason?.let(actions::showReason) }, m, monoCaps = false, haptics = haptics, height = KEY_HEIGHT)
                    KbKey.Space -> KeyButton(stringResource(R.string.kb_space), stringResource(R.string.kb_space), null, text.enabled, { actions.typeKeys(" ") }, { text.reason?.let(actions::showReason) }, m, monoCaps = false, haptics = haptics, height = KEY_HEIGHT)
                    KbKey.Enter -> EnterOrDownKey(text.enabled, { text.reason?.let(actions::showReason) }, actions, m, haptics, KEY_HEIGHT) { actions.typeKeys("\n") }
                    KbKey.Backspace -> KeyButton(null, stringResource(R.string.cd_backspace), BackspaceIcon, bs.enabled, { actions.typeKeys("\b") }, { bs.reason?.let(actions::showReason) }, m, haptics = haptics, height = KEY_HEIGHT)
                    is KbKey.Layer -> KeyButton(stringResource(if (k.to == KbLayer.SYMBOLS) R.string.kb_layer_symbols else R.string.kb_layer_letters), stringResource(if (k.to == KbLayer.SYMBOLS) R.string.kb_layer_symbols else R.string.kb_layer_letters), null, true, { layer = k.to }, {}, m, monoCaps = false, haptics = haptics, height = KEY_HEIGHT)
                }
            }
        }
    }
    Hint(stringResource(R.string.kb_inapp_hint))
    SecondaryAction(stringResource(R.string.kb_use_phone), onUsePhoneKeyboard, Modifier.fillMaxWidth())
}

private val KEY_HEIGHT = 48.dp
private const val WIDE_WEIGHT = 1.5f
private const val SPACE_WEIGHT = 4f

/**
 * Tombol Enter dua fungsi (permintaan pengguna): ketukan singkat = Enter, DITAHAN = panah Bawah berulang (pindah ke bawah, mis. ke saran atau baris berikutnya).
 * Ketukan dibedakan dari tahan lewat lamanya sentuhan ([HOLD_INDICATOR_MS], sama dengan ambang pengulangan tombol arah); setelah ditahan, Enter TIDAK ikut terkirim.
 */
@Composable
internal fun EnterOrDownKey(
    enabled: Boolean, onDisabledTap: () -> Unit, actions: RemoteActions, modifier: Modifier, haptics: Boolean, height: androidx.compose.ui.unit.Dp,
    onEnter: () -> Unit,
) {
    // "Sudah ditahan" ditentukan oleh penghitung waktu di coroutine komposisi (bukan jam dinding), jadi konsisten dengan jam uji dan pengulangan tombol.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val downLabel = stringResource(R.string.cd_enter_action_down)
    var held by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var timer by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<kotlinx.coroutines.Job?>(null) }
    KeyButton(
        null, stringResource(R.string.cd_enter_hold), EnterIcon, enabled,
        { if (!held) onEnter() },
        // TalkBack tidak bisa menahan: ketuk ganda = Enter, dan "Panah bawah" tersedia sebagai aksi kustom (menu aksi TalkBack).
        onDisabledTap, modifier.semantics { customActions = listOf(CustomAccessibilityAction(downLabel) { if (enabled) actions.press(RemoteKey.DOWN) else onDisabledTap(); true }) }, haptics = haptics, height = height,
        onHoldStart = {
            held = false; timer?.cancel()
            timer = scope.launch { kotlinx.coroutines.delay(id.byremote.tv.ui.components.HOLD_INDICATOR_MS); held = true }
            actions.holdStart(RemoteKey.DOWN)
        },
        onHoldEnd = { actions.holdEnd() }, // pewaktu tidak dibatalkan di sini: onClick dipanggil sesudahnya dan membaca `held`
        a11yOnClick = onEnter,
    )
}
