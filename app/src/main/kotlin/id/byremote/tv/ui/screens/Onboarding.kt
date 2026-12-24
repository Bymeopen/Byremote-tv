package id.byremote.tv.ui.screens

import androidx.compose.foundation.border
import id.byremote.tv.controller.ui.Motion
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import id.byremote.tv.ui.theme.LocalStatusColors
import id.byremote.tv.ui.components.CloseIcon
import id.byremote.tv.ui.components.CheckIcon
import id.byremote.tv.controller.ui.OnboardingModel
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import id.byremote.tv.ui.components.BackIcon
import id.byremote.tv.controller.ui.Radius
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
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
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowUpIcon
import id.byremote.tv.ui.components.ListRow
import id.byremote.tv.ui.components.GroupCard
import id.byremote.tv.ui.components.hcBorder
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
private fun kindTitle(k: TvKind) = stringResource(when (k) { TvKind.GOOGLE_TV -> R.string.card_google_tv; TvKind.BLUETOOTH -> R.string.card_bluetooth; TvKind.SAMSUNG_LG -> R.string.card_samsung_lg; TvKind.NON_SMART -> R.string.card_non_smart; TvKind.UNKNOWN -> R.string.card_unknown })

@Composable
private fun kindSub(k: TvKind) = stringResource(when (k) { TvKind.GOOGLE_TV -> R.string.card_google_tv_sub; TvKind.BLUETOOTH -> R.string.card_bluetooth_sub; TvKind.SAMSUNG_LG -> R.string.card_samsung_lg_sub; TvKind.NON_SMART -> R.string.card_non_smart_sub; TvKind.UNKNOWN -> R.string.card_unknown_sub })

@Composable
private fun noteText(n: CardNote): String? = when (n) {
    CardNote.NONE -> null
    CardNote.EXPERIMENTAL -> stringResource(R.string.note_experimental)
    CardNote.NO_IR_EMITTER -> stringResource(R.string.note_no_ir)
    CardNote.NO_USABLE_CHANNEL -> stringResource(R.string.note_no_channel)
}

/** Judul langkah: "Langkah n dari N", pertanyaan/judul, dan keterangan singkat (mengikuti contoh desain pemilik). */
@Composable
private fun StepHeader(step: Int, total: Int, headline: String, sub: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
        Text(stringResource(R.string.step_of, step, total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(headline, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
        sub?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/**
 * Langkah 1: jenis TV. Satu kartu terpilih (radio) lalu tombol "Lanjut" di dasar; jumlah langkah mengikuti jalur kartu terpilih.
 * Baris kecil di bawah (Pengaturan, Log sistem, Tentang) menjaga log dan pengaturan terjangkau sebelum ada TV terpasang.
 * Kartu ≥72 dp; kartu tanpa saluran tetap bisa dipilih untuk melihat alasannya.
 */
@Composable
fun KindScreen(
    cards: List<TvKindCard>, irEmitter: Boolean, onChoose: (TvKindCard) -> Unit, onBack: (() -> Unit)?,
    onSettings: () -> Unit = {}, onLog: () -> Unit = {}, onAbout: () -> Unit = {}, onDemo: (() -> Unit)? = null,
) {
    var selected by rememberSaveable { mutableStateOf(0) }
    val current = cards.getOrNull(selected) ?: return
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = androidx.compose.ui.Alignment.TopCenter) { Column(Modifier.widthIn(max = id.byremote.tv.controller.ui.Layout.CONTENT_MAX_DP.dp).fillMaxSize().padding(horizontal = Spacing.L.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.M.dp)) {
            if (onBack != null) KeyButton(null, stringResource(R.string.cd_back), BackIcon, true, onBack, {}, height = Sizes.MIN_TOUCH.dp)
            else Spacer(Modifier.height(Spacing.XL.dp))
            StepHeader(1, OnboardingModel.totalSteps(current.kind), stringResource(R.string.kind_question), stringResource(R.string.kind_hint))
            Spacer(Modifier.height(Spacing.XS.dp))
            cards.forEachIndexed { i, c -> KindCard(c, i == selected) { selected = i } }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.padding(top = Spacing.S.dp)) {
                Icon(if (irEmitter) CheckIcon else CloseIcon, contentDescription = null, tint = if (irEmitter) LocalStatusColors.current.success else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Text(stringResource(if (irEmitter) R.string.kind_ir_yes else R.string.kind_ir_no), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PrimaryAction(stringResource(R.string.action_continue), { onChoose(current) }, Modifier.padding(top = Spacing.S.dp), enabled = current.channels.isNotEmpty())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            FooterLink(stringResource(R.string.settings_title), onSettings)
            FooterLink(stringResource(R.string.log_title), onLog)
            FooterLink(stringResource(R.string.kind_about_short), onAbout)
        }
        onDemo?.let { FooterLink(stringResource(if (id.byremote.tv.BuildConfig.DEBUG) R.string.demo_start else R.string.demo_try), it) } // rilis: "Coba tanpa TV" (demo tanpa jaringan)
    }
    }
}

@Composable
private fun KindCard(c: TvKindCard, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(Radius.LARGE.dp)
    // Pilihan terlihat dari nada latar (tanpa border): kartu terpilih memakai primaryContainer, lainnya surface; peralihan halus.
    val fill by animateColorAsState(if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.MEDIUM_MS), label = "kindFill")
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.TV_CARD_MIN.dp).clip(shape).background(fill)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect).padding(horizontal = Spacing.L.dp, vertical = Spacing.M.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
            Text(kindTitle(c.kind), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(kindSub(c.kind), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            noteText(c.note)?.let {
                Hint(it, error = c.note == CardNote.NO_USABLE_CHANNEL)
            }
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun FooterLink(label: String, onClick: () -> Unit) =
    TextButton(onClick, Modifier.heightIn(min = Sizes.MIN_TOUCH.dp)) { Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }

class FoundTv(val id: String, val name: String, val maskedHost: String, val alreadyPaired: Boolean)

enum class ProbeUi { REACHABLE, SLEEPING, NO_REMOTE_SERVICE, UNREACHABLE, NOT_LAN }

/** Langkah 2: penemuan. Satu entri per perangkat; galat ditampilkan inline dengan aksi perbaikan. */
@Composable
fun DiscoveryScreen(
    found: List<FoundTv>, scanning: Boolean, ssid: String?, noWifi: Boolean, permissionMissing: Boolean, timedOut: Boolean, probe: ProbeUi?,
    onPick: (FoundTv) -> Unit, onGrant: () -> Unit, onRetry: () -> Unit, onProbeIp: (String) -> Unit, onBluetooth: () -> Unit, onBack: () -> Unit,
    irAvailable: Boolean = false, onIr: () -> Unit = {}, step: Pair<Int, Int> = 2 to 3, probePorts: String? = null,
) {
    var ipDialog by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.disc_title), onBack) {
        Text(stringResource(R.string.step_of, step.first, step.second), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            noWifi -> Hint(stringResource(R.string.disc_no_wifi), error = true)
            permissionMissing -> { Hint(stringResource(R.string.disc_permission), error = true); PrimaryAction(stringResource(R.string.disc_grant), onGrant) }
            timedOut && found.isEmpty() -> {
                Hint(stringResource(R.string.disc_none), error = true)
                if (irAvailable) PrimaryAction(stringResource(R.string.disc_use_ir), onIr)
                SecondaryAction(stringResource(R.string.action_retry), onRetry)
            }
            scanning && found.isEmpty() -> Hint(stringResource(R.string.disc_scanning, ssid ?: ""))
        }
        for (tv in found) {
            val paired = stringResource(R.string.disc_paired_badge)
            Row(
                Modifier.fillMaxWidth().heightIn(min = Sizes.TV_CARD_MIN.dp).clip(RoundedCornerShape(Radius.LARGE.dp)).background(MaterialTheme.colorScheme.surface).hcBorder(RoundedCornerShape(Radius.LARGE.dp)).clickable(role = Role.Button) { onPick(tv) }.padding(Spacing.L.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tv.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(tv.maskedHost, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tv.alreadyPaired) Text(paired, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        probe?.let {
            Hint(stringResource(when (it) { ProbeUi.REACHABLE -> R.string.disc_probe_reachable; ProbeUi.SLEEPING -> R.string.disc_probe_sleeping; ProbeUi.NO_REMOTE_SERVICE -> R.string.disc_probe_adb; ProbeUi.UNREACHABLE -> R.string.disc_probe_unreachable; ProbeUi.NOT_LAN -> R.string.disc_probe_not_lan }), error = it != ProbeUi.REACHABLE)
        }
        // Port yang benar-benar terbuka di TV: dasar diagnosis ("-" = tidak ada satu pun).
        probePorts?.let { Hint(stringResource(R.string.disc_ports_open, if (it == "-") stringResource(R.string.disc_ports_none) else it)) }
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
fun PairingScreen(
    tvName: String, code: String, error: PairingFailure?, connectionLost: Boolean, busy: Boolean,
    onKey: (Char) -> Unit, onBackspace: () -> Unit, onSubmit: () -> Unit, onCancel: () -> Unit, retryable: Boolean = false, onRetry: () -> Unit = {},
    lostCause: id.byremote.tv.driver.atv.LostCause? = null,
) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = androidx.compose.ui.Alignment.TopCenter) { Column(Modifier.widthIn(max = id.byremote.tv.controller.ui.Layout.CONTENT_MAX_DP.dp).fillMaxSize().padding(horizontal = Spacing.L.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.M.dp)) {
            KeyButton(null, stringResource(R.string.cd_back), BackIcon, true, onCancel, {}, height = Sizes.MIN_TOUCH.dp)
            StepHeader(3, 3, stringResource(R.string.pair_headline), stringResource(R.string.pair_sub, tvName))
            val codeDescription = stringResource(R.string.cd_pair_code, code.ifEmpty { "-" }.toCharArray().joinToString(" "))
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = codeDescription }, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                for (i in 0 until 6) {
                    val shape = RoundedCornerShape(Radius.MEDIUM.dp)
                    val active = i == code.length
                    val borderColor by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.SHORT_MS), label = "codeBorder")
                    val borderWidth by animateDpAsState(if (active) 2.dp else 1.dp, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.SHORT_MS), label = "codeBorderWidth")
                    val ch = code.getOrNull(i)
                    // Karakter yang baru diketik muncul dengan sedikit membesar (pegas), bukan tiba-tiba.
                    val pop by animateFloatAsState(if (ch != null) 1f else 0.6f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "codePop")
                    Box(
                        Modifier.weight(1f).heightIn(min = Sizes.TV_CARD_MIN.dp).background(MaterialTheme.colorScheme.primaryContainer, shape).border(borderWidth, borderColor, shape), // border = penanda kotak kode aktif (fungsional)
                        contentAlignment = Alignment.Center,
                    ) { Text(ch?.toString() ?: "", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.graphicsLayer { scaleX = pop; scaleY = pop; alpha = if (ch != null) 1f else 0f }) }
                }
            }
            error?.let { Hint(pairError(it), error = true) }
            if (connectionLost) Hint(stringResource(when (lostCause) {
                id.byremote.tv.driver.atv.LostCause.CANNOT_CONNECT -> R.string.pair_lost_connect
                id.byremote.tv.driver.atv.LostCause.TLS_FAILED -> R.string.pair_lost_tls
                id.byremote.tv.driver.atv.LostCause.NO_REPLY -> R.string.pair_lost_no_reply
                id.byremote.tv.driver.atv.LostCause.CLOSED_BY_TV -> R.string.pair_lost_closed
                null -> R.string.pair_timeout
            }), error = true)
            if (!retryable) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.pair_charset_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onBackspace, Modifier.heightIn(min = Sizes.MIN_TOUCH.dp), enabled = !busy && code.isNotEmpty()) { Text(stringResource(R.string.action_delete), style = MaterialTheme.typography.labelLarge) }
                }
                for (row in PairingCodeModel.KEYS.chunked(4)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    for (k in row) KeyButton(k.toString(), stringResource(R.string.cd_hex_key, k.toString()), null, !busy && code.length < 6, { onKey(k) }, {}, Modifier.weight(1f), height = Sizes.DPAD_SEGMENT_MIN.dp,
                        labelStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace))
                }
            }
        }
        // Sesi berakhir (koneksi hilang / TV menolak sebelum ada kode): keypad tidak berguna, tawarkan "Coba lagi".
        if (retryable) PrimaryAction(stringResource(R.string.action_retry), onRetry, Modifier.padding(vertical = Spacing.S.dp))
        else PrimaryAction(stringResource(if (busy) R.string.pair_connecting else R.string.action_pair), onSubmit, Modifier.padding(vertical = Spacing.S.dp), enabled = !busy && code.length == 6)
    }
    }
}

private val MAC = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

enum class HidProblem { PROFILE_UNAVAILABLE, REGISTER_CONFLICT, PERMISSION_MISSING }

/** Pairing Bluetooth HID terpandu (FR-DISC-004): tiga langkah; alamat MAC sebagai jalur cadangan. */
@Composable
fun BluetoothGuideScreen(
    problem: HidProblem?, onDiscoverable: () -> Unit, onGrant: () -> Unit, onConnect: (String) -> Unit, onBack: () -> Unit, step: Pair<Int, Int>? = null,
    onPickOther: () -> Unit = {},
    picker: id.byremote.tv.controller.ui.BtPickerUi = id.byremote.tv.controller.ui.BtPickerUi(), onScan: () -> Unit = {}, onPick: (String) -> Unit = {}, onBtSettings: () -> Unit = {},
    deviceType: String? = null, onDeviceType: (String) -> Unit = {}, onTryLe: (() -> Unit)? = null,
    onKind: (String, id.byremote.tv.controller.ui.BtDeviceKind?) -> Unit = { _, _ -> },
    /** Transport Bluetooth LE: perangkat penerima yang menyambung ke HP ini, jadi daftar pilih-TV klasik tidak berlaku. */
    leMode: Boolean = false,
    /** Alamat penerima LE yang baru terpasang (bond), atau null. */
    lePeer: String? = null,
) {
    var mac by rememberSaveable { mutableStateOf("") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.bt_guide_title), onBack) {
        step?.let { Text(stringResource(R.string.step_of, it.first, it.second), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        when (problem) {
            // Jalan keluar nyata (UXR-122): HP tanpa profil HID diarahkan ke jenis TV lain, bukan buntu.
            HidProblem.PROFILE_UNAVAILABLE -> { Hint(stringResource(R.string.err_hid_profile), error = true); Hint(stringResource(R.string.bt_hid_unsupported_hint)); onTryLe?.let { Hint(stringResource(R.string.bt_try_le_hint)); PrimaryAction(stringResource(R.string.bt_try_le), it) }; PrimaryAction(stringResource(R.string.bt_other_kind), onPickOther) }
            HidProblem.REGISTER_CONFLICT -> { Hint(stringResource(R.string.err_hid_conflict), error = true); Hint(stringResource(R.string.err_hid_conflict_detail)); onTryLe?.let { Hint(stringResource(R.string.bt_try_le_hint)); PrimaryAction(stringResource(R.string.bt_try_le), it) } }
            HidProblem.PERMISSION_MISSING -> { Hint(stringResource(R.string.perm_bluetooth_rationale), error = true); PrimaryAction(stringResource(R.string.disc_grant), onGrant) }
            null -> Unit
        }
        // Jenis input yang dikenali TV sebelum dipasangkan: remote, keyboard, kombo (keyboard+mouse), atau gamepad (percobaan).
        if (deviceType != null) {
            Text(stringResource(R.string.bt_type_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            ChoiceRow(stringResource(R.string.set_bt_subclass), listOf("REMOTE" to stringResource(R.string.bt_sub_remote), "ALL" to stringResource(R.string.bt_sub_all), "KEYBOARD" to stringResource(R.string.bt_sub_keyboard), "COMBO" to stringResource(R.string.bt_sub_combo), "TOUCHPAD" to stringResource(R.string.bt_sub_touchpad), "GAMEPAD" to stringResource(R.string.bt_sub_gamepad)), deviceType, onDeviceType)
            Hint(stringResource(when (deviceType) { "GAMEPAD" -> R.string.set_bt_gamepad_sub; "TOUCHPAD" -> R.string.set_bt_touchpad_sub; else -> R.string.bt_type_hint }))
        }
        if (leMode && problem == null) {
            // Bluetooth LE (HOGP): HP ini hanya mengiklankan; penerima (TV atau HP lain) yang memasangkan lalu menyambung. Daftar pilih-TV klasik menyesatkan di sini.
            Text(stringResource(R.string.bt_le_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            GroupCard {
                ListRow(stringResource(R.string.bt_le_step1))
                ListRow(stringResource(R.string.bt_le_step2))
                ListRow(stringResource(R.string.bt_le_step3))
            }
            Hint(stringResource(R.string.bt_le_note))
            Hint(stringResource(R.string.bt_le_forget))
            if (lePeer != null) {
                Hint(stringResource(R.string.bt_le_paired))
                PrimaryAction(stringResource(R.string.bt_le_continue), { onConnect(lePeer) }, Modifier.fillMaxWidth())
            }
            SecondaryAction(stringResource(R.string.bt_open_settings), onBtSettings, Modifier.fillMaxWidth())
            return@ScreenScaffold
        }
        // Jalur utama: HP yang mencari dan memasangkan TV (seperti aplikasi remote Bluetooth lain); tiga langkah di bawah = cara lain dari sisi TV.
        if (problem != HidProblem.PROFILE_UNAVAILABLE && problem != HidProblem.PERMISSION_MISSING) BtDevicePicker(picker, onScan, onPick, onBtSettings, onKind)
        // Tiga langkah berurutan dalam satu kartu; tombol "Jadikan HP terlihat" tepat di bawah langkah 2.
        GroupCard {
            ListRow(stringResource(R.string.bt_step1))
            ListRow(stringResource(R.string.bt_step2))
            SecondaryAction(stringResource(R.string.bt_make_discoverable), onDiscoverable, Modifier.fillMaxWidth(), container = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            ListRow(stringResource(R.string.bt_step3))
        }
        // Alamat MAC hanya jalur cadangan: dilipat agar orang awam tidak mengira wajib mengisinya.
        ListRow(stringResource(R.string.bt_advanced), onClick = { advanced = !advanced }, trailing = { Icon(if (advanced) ArrowUpIcon else ArrowDownIcon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
        if (advanced) {
            OutlinedTextField(mac, { mac = it.trim().uppercase() }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.bt_mac_hint)) }, isError = mac.isNotEmpty() && !MAC.matches(mac))
            SecondaryAction(stringResource(R.string.bt_connect), { onConnect(mac) }, Modifier.fillMaxWidth(), enabled = MAC.matches(mac))
        }
    }
}

/** Daftar perangkat Bluetooth untuk dipilih sebagai TV: yang sudah dipasangkan langsung, lainnya lewat pencarian. */
@Composable
private fun BtDevicePicker(ui: id.byremote.tv.controller.ui.BtPickerUi, onScan: () -> Unit, onPick: (String) -> Unit, onBtSettings: () -> Unit, onKind: (String, id.byremote.tv.controller.ui.BtDeviceKind?) -> Unit) {
    Text(stringResource(R.string.bt_pick_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    Hint(stringResource(R.string.bt_pick_hint))
    ui.error?.let {
        Hint(stringResource(when (it) {
            id.byremote.tv.controller.ui.BtPickError.PAIR_FAILED -> R.string.bt_pair_failed
            id.byremote.tv.controller.ui.BtPickError.CONNECT_FAILED -> R.string.bt_connect_failed
            id.byremote.tv.controller.ui.BtPickError.PEER_DROPPED -> R.string.bt_peer_dropped
        }), error = true)
    }
    if (ui.needsScanPermission) Hint(stringResource(R.string.bt_scan_permission))
    if (ui.scanAvailable) PrimaryAction(stringResource(if (ui.scanning) R.string.bt_scanning else R.string.bt_scan), onScan, Modifier.fillMaxWidth(), enabled = !ui.scanning && ui.busyAddress == null)
    else Hint(stringResource(R.string.bt_scan_unavailable))
    // Selalu tersedia (bukan hanya saat gagal): memasangkan atau melepas perangkat lewat Pengaturan Bluetooth sistem, lalu daftar ini disegarkan saat kembali.
    SecondaryAction(stringResource(R.string.bt_open_settings), onBtSettings, Modifier.fillMaxWidth())
    if (ui.busyAddress != null) Hint(stringResource(if (ui.waitingForTv) R.string.bt_wait_tv else R.string.bt_pairing_busy))
    if (ui.devices.isEmpty() && ui.scanAvailable) Hint(stringResource(R.string.bt_no_devices))
    if (ui.devices.isNotEmpty()) GroupCard { // kartu kosong tampil sebagai batang kosong
        for (d in ui.devices) {
            val title = d.name ?: stringResource(R.string.bt_unnamed, id.byremote.tv.controller.ui.BtPicker.shortAddress(d.address))
            val kind = d.kind
            ListRow(
                title, subtitle = if (d.bonded) stringResource(R.string.bt_paired_badge) else null, onClick = if (ui.busyAddress == null) ({ onPick(d.address) }) else null,
                leading = { androidx.compose.material3.Icon(btKindIcon(kind), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailing = {
                    var menu by remember { mutableStateOf(false) }
                    androidx.compose.foundation.layout.Box {
                        androidx.compose.material3.IconButton({ menu = true }) { androidx.compose.material3.Icon(id.byremote.tv.ui.components.MoreIcon, stringResource(R.string.bt_kind_more)) }
                        androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                            Text(stringResource(R.string.bt_kind_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                            for ((k, label) in listOf(id.byremote.tv.controller.ui.BtDeviceKind.TV to R.string.bt_kind_tv, id.byremote.tv.controller.ui.BtDeviceKind.TV_BOX to R.string.bt_kind_box, id.byremote.tv.controller.ui.BtDeviceKind.HOST to R.string.bt_kind_host, id.byremote.tv.controller.ui.BtDeviceKind.PHONE to R.string.bt_kind_phone, id.byremote.tv.controller.ui.BtDeviceKind.AUDIO to R.string.bt_kind_audio)) {
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(label)) }, { menu = false; onKind(d.address, k) }, leadingIcon = { androidx.compose.material3.Icon(btKindIcon(k), null) })
                            }
                            androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.bt_kind_auto)) }, { menu = false; onKind(d.address, null) })
                        }
                    }
                },
            )
        }
    }
}

/** Ikon per jenis perangkat Bluetooth; jenis "lainnya" memakai lambang Bluetooth. */
internal fun btKindIcon(kind: id.byremote.tv.controller.ui.BtDeviceKind) = when (kind) {
    id.byremote.tv.controller.ui.BtDeviceKind.TV -> id.byremote.tv.ui.components.TvIcon
    id.byremote.tv.controller.ui.BtDeviceKind.TV_BOX -> id.byremote.tv.ui.components.SetTopBoxIcon
    id.byremote.tv.controller.ui.BtDeviceKind.HOST -> id.byremote.tv.ui.components.ComputerIcon
    id.byremote.tv.controller.ui.BtDeviceKind.PHONE -> id.byremote.tv.ui.components.PhoneIcon
    id.byremote.tv.controller.ui.BtDeviceKind.AUDIO -> id.byremote.tv.ui.components.HeadphonesIcon
    id.byremote.tv.controller.ui.BtDeviceKind.OTHER -> id.byremote.tv.ui.components.BluetoothDeviceIcon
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

/** TV memutus tepat setelah TLS berulang kali: pairing HP ini hilang di TV (mis. TV direset). Tawarkan pasang ulang. */
@Composable
fun PairingLostDialog(tvName: String, onRepair: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pairing_lost_title)) },
        text = { Text(stringResource(R.string.pairing_lost_body, tvName)) },
        confirmButton = { TextButton(onRepair) { Text(stringResource(R.string.action_repair)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Penjelasan mikrofon sebelum dialog izin sistem. */
@Composable
fun MicDisclosureDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mic_disclosure_title)) },
        text = { Text(stringResource(R.string.mic_disclosure_body)) },
        confirmButton = { TextButton(onContinue) { Text(stringResource(R.string.action_continue)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Pemasangan TV Samsung/LG lewat jaringan (percobaan): pilih merek, isi alamat IP, terima izin di layar TV. */
@Composable
fun VendorPairScreen(
    ui: id.byremote.tv.controller.ui.VendorPairUi, onConnect: (brand: String, host: String) -> Unit, onBack: () -> Unit,
    onUseIr: () -> Unit, onUseBluetooth: () -> Unit, step: Pair<Int, Int>? = null,
    scan: id.byremote.tv.controller.ui.ScanUi = id.byremote.tv.controller.ui.ScanUi(), onScan: () -> Unit = {}, onUseGoogleTv: () -> Unit = {},
) {
    var brand by rememberSaveable { mutableStateOf("samsung") }
    var host by rememberSaveable { mutableStateOf("") }
    ScreenScaffold(stringResource(R.string.vendor_title), onBack) {
        step?.let { Text(stringResource(R.string.step_of, it.first, it.second), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Hint(stringResource(R.string.vendor_experimental))
        GroupCard {
            ListRow(stringResource(R.string.vendor_name_samsung), onClick = { brand = "samsung" }, trailing = { RadioButton(selected = brand == "samsung", onClick = null) })
            ListRow(stringResource(R.string.vendor_name_lg), onClick = { brand = "lg" }, trailing = { RadioButton(selected = brand == "lg", onClick = null) })
        }
        // Pindai jaringan: mengenali TV (Android/Samsung/LG, dan merek yang belum didukung) tanpa menebak merek atau mengetik alamat.
        SecondaryAction(stringResource(if (scan.running) R.string.scan_running else R.string.scan_button), onScan, Modifier.fillMaxWidth(), enabled = !scan.running && !ui.busy)
        if (scan.running && scan.total > 0) androidx.compose.material3.LinearProgressIndicator(progress = { scan.progress.toFloat() / scan.total }, modifier = Modifier.fillMaxWidth())
        if (scan.noNetwork) Hint(stringResource(R.string.scan_no_network), error = true)
        if (scan.done && !scan.noNetwork && scan.results.isEmpty()) Hint(stringResource(R.string.scan_none))
        for (r in scan.results) {
            val name = stringResource(when (r.platform) {
                "ANDROID_TV" -> R.string.scan_android; "SAMSUNG_TIZEN" -> R.string.vendor_name_samsung; "LG_WEBOS" -> R.string.vendor_name_lg
                "ROKU" -> R.string.scan_roku; "VIZIO" -> R.string.scan_vizio; "PHILIPS" -> R.string.scan_philips; else -> R.string.scan_unknown })
            val sub = stringResource(when {
                r.platform == "ANDROID_TV" -> R.string.scan_use_google
                !r.supported -> R.string.scan_unsupported
                !r.certain -> R.string.scan_maybe
                else -> R.string.scan_tap_to_use
            }, r.host)
            ListRow(name, subtitle = sub, onClick = when {
                r.platform == "ANDROID_TV" -> onUseGoogleTv
                r.supported -> ({ brand = if (r.platform == "LG_WEBOS") "lg" else "samsung"; host = r.host })
                else -> null
            })
        }
        OutlinedTextField(host, { host = it.trim() }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !ui.busy,
            label = { Text(stringResource(R.string.vendor_ip_label)) }, supportingText = { Text(stringResource(R.string.vendor_ip_hint)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            isError = ui.error == id.byremote.tv.controller.ui.VendorPairError.BAD_ADDRESS)
        Hint(stringResource(if (brand == "lg") R.string.vendor_steps_lg else R.string.vendor_steps_samsung))
        when (ui.error) {
            id.byremote.tv.controller.ui.VendorPairError.BAD_ADDRESS -> Hint(stringResource(R.string.vendor_err_address), error = true)
            id.byremote.tv.controller.ui.VendorPairError.REJECTED -> Hint(stringResource(R.string.vendor_err_rejected), error = true)
            id.byremote.tv.controller.ui.VendorPairError.FAILED -> Hint(stringResource(R.string.vendor_err_failed), error = true)
            null -> Unit
        }
        PrimaryAction(stringResource(if (ui.busy) R.string.vendor_waiting else R.string.vendor_connect), { onConnect(brand, host) }, Modifier.fillMaxWidth(), enabled = !ui.busy && host.isNotEmpty())
        if (ui.busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        SecondaryAction(stringResource(R.string.vendor_use_ir), onUseIr, Modifier.fillMaxWidth())
        SecondaryAction(stringResource(R.string.vendor_use_bt), onUseBluetooth, Modifier.fillMaxWidth())
    }
}
