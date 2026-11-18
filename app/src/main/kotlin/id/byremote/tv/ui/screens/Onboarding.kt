package id.byremote.tv.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.CardNote
import id.byremote.tv.controller.ui.PairingCodeModel
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.controller.ui.TvKind
import id.byremote.tv.controller.ui.TvKindCard
import id.byremote.tv.protocol.PairingFailure
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction

@Composable
private fun kindTitle(k: TvKind) = stringResource(when (k) { TvKind.GOOGLE_TV -> R.string.card_google_tv; TvKind.SAMSUNG_LG -> R.string.card_samsung_lg; TvKind.NON_SMART -> R.string.card_non_smart; TvKind.UNKNOWN -> R.string.card_unknown })

@Composable
private fun kindSub(k: TvKind) = stringResource(when (k) { TvKind.GOOGLE_TV -> R.string.card_google_tv_sub; TvKind.SAMSUNG_LG -> R.string.card_samsung_lg_sub; TvKind.NON_SMART -> R.string.card_non_smart_sub; TvKind.UNKNOWN -> R.string.card_unknown_sub })

@Composable
private fun noteText(n: CardNote): String? = when (n) {
    CardNote.NONE -> null
    CardNote.WIFI_NOT_SUPPORTED_YET -> stringResource(R.string.note_wifi_later)
    CardNote.NO_IR_EMITTER -> stringResource(R.string.note_no_ir)
    CardNote.NO_USABLE_CHANNEL -> stringResource(R.string.note_no_channel)
}

/** Langkah 1: jenis TV. Kartu ≥72 dp; kartu tanpa saluran tetap bisa diketuk untuk melihat alasannya. */
@Composable
fun KindScreen(cards: List<TvKindCard>, onChoose: (TvKindCard) -> Unit, onBack: (() -> Unit)?) {
    ScreenScaffold(stringResource(R.string.onb_title_kind), onBack) {
        for (c in cards) {
            val shape = RoundedCornerShape(16.dp)
            val title = kindTitle(c.kind)
            Column(
                Modifier.fillMaxWidth().heightIn(min = Sizes.TV_CARD_MIN.dp).border(1.dp, MaterialTheme.colorScheme.outline, shape).clickable(role = Role.Button) { onChoose(c) }.padding(Spacing.L.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(kindSub(c.kind), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                noteText(c.note)?.let { Hint(it, error = c.note == CardNote.NO_USABLE_CHANNEL) }
            }
        }
    }
}

class FoundTv(val id: String, val name: String, val maskedHost: String, val alreadyPaired: Boolean)

enum class ProbeUi { REACHABLE, SLEEPING, NO_REMOTE_SERVICE, UNREACHABLE, NOT_LAN }

/** Langkah 2: penemuan. Satu entri per perangkat; galat ditampilkan inline dengan aksi perbaikan. */
@Composable
fun DiscoveryScreen(
    found: List<FoundTv>, scanning: Boolean, ssid: String?, noWifi: Boolean, permissionMissing: Boolean, timedOut: Boolean, probe: ProbeUi?,
    onPick: (FoundTv) -> Unit, onGrant: () -> Unit, onRetry: () -> Unit, onProbeIp: (String) -> Unit, onBluetooth: () -> Unit, onBack: () -> Unit,
) {
    var ipDialog by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.disc_title), onBack) {
        when {
            noWifi -> Hint(stringResource(R.string.disc_no_wifi), error = true)
            permissionMissing -> { Hint(stringResource(R.string.disc_permission), error = true); PrimaryAction(stringResource(R.string.disc_grant), onGrant) }
            scanning && found.isEmpty() -> Hint(stringResource(R.string.disc_scanning, ssid ?: ""))
            timedOut && found.isEmpty() -> { Hint(stringResource(R.string.disc_none), error = true); SecondaryAction(stringResource(R.string.action_retry), onRetry) }
        }
        for (tv in found) {
            val paired = stringResource(R.string.disc_paired_badge)
            Row(
                Modifier.fillMaxWidth().heightIn(min = Sizes.TV_CARD_MIN.dp).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onPick(tv) }.padding(Spacing.L.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tv.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(tv.maskedHost, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (tv.alreadyPaired) Text(paired, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        probe?.let {
            Hint(stringResource(when (it) { ProbeUi.REACHABLE -> R.string.disc_probe_reachable; ProbeUi.SLEEPING -> R.string.disc_probe_sleeping; ProbeUi.NO_REMOTE_SERVICE -> R.string.disc_probe_adb; ProbeUi.UNREACHABLE -> R.string.disc_probe_unreachable; ProbeUi.NOT_LAN -> R.string.disc_probe_not_lan }), error = it != ProbeUi.REACHABLE)
        }
        SecondaryAction(stringResource(R.string.disc_manual_ip), { ipDialog = true }, Modifier.fillMaxWidth())
        SecondaryAction(stringResource(R.string.disc_use_bluetooth), onBluetooth, Modifier.fillMaxWidth())
    }
    if (ipDialog) {
        var ip by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { ipDialog = false },
            title = { Text(stringResource(R.string.disc_manual_ip)) },
            text = { OutlinedTextField(ip, { ip = it.trim() }, singleLine = true, label = { Text(stringResource(R.string.disc_ip_hint)) }) },
            confirmButton = { TextButton({ onProbeIp(ip); ipDialog = false }, enabled = ip.isNotBlank()) { Text(stringResource(R.string.action_check)) } },
            dismissButton = { TextButton({ ipDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun pairError(f: PairingFailure) = stringResource(
    when (f) {
        PairingFailure.BAD_SECRET -> R.string.pair_wrong
        PairingFailure.MALFORMED_CODE -> R.string.pair_malformed
        PairingFailure.TV_REJECTED -> R.string.pair_rejected
        PairingFailure.UNEXPECTED_MESSAGE -> R.string.pair_unexpected
    },
)

/** Langkah 3: keypad heksadesimal besar; hanya 0-9/A-F tersedia. Kode salah ditolak lokal sebelum dikirim. */
@Composable
fun PairingScreen(tvName: String, code: String, error: PairingFailure?, connectionLost: Boolean, busy: Boolean, onKey: (Char) -> Unit, onBackspace: () -> Unit, onSubmit: () -> Unit, onCancel: () -> Unit, retryable: Boolean = false, onRetry: () -> Unit = {}) {
    ScreenScaffold(stringResource(R.string.pair_title), onCancel) {
        Text(tvName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Hint(stringResource(R.string.pair_instruction))
        val codeDescription = stringResource(R.string.cd_pair_code, code.ifEmpty { "-" }.toCharArray().joinToString(" "))
        Row(Modifier.fillMaxWidth().semantics { contentDescription = codeDescription }, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            for (i in 0 until 6) Box(
                Modifier.weight(1f).heightIn(min = Sizes.TV_CARD_MIN.dp).border(2.dp, if (i == code.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(code.getOrNull(i)?.toString() ?: "", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface) }
        }
        error?.let { Hint(pairError(it), error = true) }
        if (connectionLost) Hint(stringResource(R.string.pair_timeout), error = true)
        if (retryable) { PrimaryAction(stringResource(R.string.action_retry), onRetry); return@ScreenScaffold } // sesi sudah berakhir: keypad tidak berguna sampai dicoba lagi
        for (row in PairingCodeModel.KEYS.chunked(4)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            for (k in row) KeyButton(k.toString(), stringResource(R.string.cd_hex_key, k.toString()), null, !busy && code.length < 6, { onKey(k) }, {}, Modifier.weight(1f), height = Sizes.DPAD_SEGMENT_MIN.dp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            SecondaryAction(stringResource(R.string.action_delete), onBackspace, Modifier.weight(1f), enabled = !busy && code.isNotEmpty())
            PrimaryAction(stringResource(if (busy) R.string.pair_connecting else R.string.action_pair), onSubmit, Modifier.weight(2f), enabled = !busy && code.length == 6)
        }
    }
}

/** Langkah terakhir: nama ruangan (opsional; bawaan "Ruang Tamu"). */
@Composable
fun RoomNameScreen(defaultName: String, onDone: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(defaultName) }
    ScreenScaffold(stringResource(R.string.room_title), null) {
        OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.room_hint)) })
        PrimaryAction(stringResource(R.string.action_done), { onDone(name.trim().ifEmpty { defaultName }) })
    }
}

private val MAC = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

enum class HidProblem { PROFILE_UNAVAILABLE, REGISTER_CONFLICT, PERMISSION_MISSING }

/** Pairing Bluetooth HID terpandu (FR-DISC-004): tiga langkah; alamat MAC sebagai jalur cadangan. */
@Composable
fun BluetoothGuideScreen(problem: HidProblem?, onDiscoverable: () -> Unit, onGrant: () -> Unit, onConnect: (String) -> Unit, onBack: () -> Unit) {
    var mac by rememberSaveable { mutableStateOf("") }
    ScreenScaffold(stringResource(R.string.bt_guide_title), onBack) {
        when (problem) {
            HidProblem.PROFILE_UNAVAILABLE -> Hint(stringResource(R.string.err_hid_profile), error = true)
            HidProblem.REGISTER_CONFLICT -> Hint(stringResource(R.string.err_hid_conflict), error = true)
            HidProblem.PERMISSION_MISSING -> { Hint(stringResource(R.string.perm_bluetooth_rationale), error = true); PrimaryAction(stringResource(R.string.disc_grant), onGrant) }
            null -> Unit
        }
        for (s in listOf(R.string.bt_step1, R.string.bt_step2, R.string.bt_step3)) Hint(stringResource(s))
        PrimaryAction(stringResource(R.string.bt_make_discoverable), onDiscoverable)
        OutlinedTextField(mac, { mac = it.trim().uppercase() }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.bt_mac_hint)) }, isError = mac.isNotEmpty() && !MAC.matches(mac))
        SecondaryAction(stringResource(R.string.bt_connect), { onConnect(mac) }, Modifier.fillMaxWidth(), enabled = MAC.matches(mac))
    }
}

/** FR-SEC-002: sertifikat TV berubah → tidak ada koneksi otomatis; tanya pair ulang. */
@Composable
fun IdentityChangedDialog(tvName: String, onRepair: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.identity_changed_title)) },
        text = { Text(stringResource(R.string.identity_changed_body, tvName)) },
        confirmButton = { TextButton(onRepair) { Text(stringResource(R.string.action_repair)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
