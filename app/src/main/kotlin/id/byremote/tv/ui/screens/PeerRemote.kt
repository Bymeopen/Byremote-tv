package id.byremote.tv.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowLeftIcon
import id.byremote.tv.ui.components.ArrowRightIcon
import id.byremote.tv.ui.components.ArrowUpIcon
import id.byremote.tv.ui.components.BackIcon
import id.byremote.tv.ui.components.BackspaceIcon
import id.byremote.tv.ui.components.EnterIcon
import id.byremote.tv.ui.components.HomeIcon
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.MenuIcon
import id.byremote.tv.ui.components.NextIcon
import id.byremote.tv.ui.components.PlayIcon
import id.byremote.tv.ui.components.PrevIcon

/**
 * Tata letak layar utama untuk perangkat Bluetooth BUKAN TV (ponsel, komputer): mouse selalu di tengah layar (tanpa tombol pindah mode),
 * di bawahnya tombol arah + OK, baris Back/Beranda/Menu, bilah Ketik (keyboard HP, terkirim langsung), volume, dan media bila ruang cukup.
 * [head] = bilah atas, info, dan baris status (dipakai bersama tata letak TV). Gamepad dan Pusat Input lewat tombol "Pusat Input" di baris status.
 */
@Composable
internal fun PeerRemoteLayout(
    twoPane: Boolean, width: Dp, maxHeight: Dp, state: RemoteUiState, settings: Settings, actions: RemoteActions,
    head: @Composable ColumnScope.() -> Unit,
) {
    val gap = Arrangement.spacedBy(Spacing.S.dp)
    if (twoPane) {
        // Lanskap: kolom kiri = bilah + touchpad besar; kolom kanan = kontrol (digulir bila tidak muat).
        Row(Modifier.widthIn(max = width).fillMaxSize().padding(horizontal = Spacing.L.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.L.dp)) {
            // Layar lanskap pendek: bilah atas + touchpad minimum tidak muat, jadi kolom kiri digulir dan touchpad bertinggi tetap.
            val leftFits = maxHeight >= LAND_LEFT_FIT_DP.dp
            Column(Modifier.weight(1f).fillMaxHeight().then(if (leftFits) Modifier else Modifier.verticalScroll(rememberScrollState())), verticalArrangement = gap) {
                head()
                PeerPad(state, settings, actions, (if (leftFits) Modifier.weight(1f).heightIn(min = PAD_MIN_DP.dp) else Modifier.height(PAD_COMPACT_DP.dp)).fillMaxWidth())
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = gap) {
                PeerControls(state, settings, actions, showMedia = true)
            }
        }
    } else {
        val compact = maxHeight < (PEER_FIXED_DP + PAD_MIN_DP).dp || LocalDensity.current.fontScale >= COMPACT_FONT_SCALE_PEER
        val showMedia = !compact && maxHeight >= (PEER_FIXED_DP + PEER_MEDIA_DP + PAD_COMFY_DP).dp
        val scroll = if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(Modifier.widthIn(max = width).fillMaxWidth().fillMaxHeight().then(scroll).padding(horizontal = Spacing.L.dp), verticalArrangement = gap) {
            head()
            // Touchpad fleksibel mengisi sisa tinggi (minimal 160 dp); layar sangat pendek/font besar: tinggi tetap dan kolom digulir.
            PeerPad(state, settings, actions, (if (compact) Modifier.height(PAD_COMPACT_DP.dp) else Modifier.weight(1f).heightIn(min = PAD_MIN_DP.dp)).fillMaxWidth())
            PeerControls(state, settings, actions, showMedia)
        }
    }
}

/** Touchpad mouse HID di layar utama; mati (dengan alasan saat diketuk) bila kemampuan MOUSE tidak tersedia. */
@Composable
internal fun PeerPad(state: RemoteUiState, settings: Settings, actions: RemoteActions, modifier: Modifier) {
    val mouse = state.cap(Cap.MOUSE)
    val input = (actions as? InputActions) ?: remember(actions) { RemoteMouseAdapter(actions) }
    MousePad(settings, input, mouse.enabled, false, stringResource(R.string.peer_pad_hint), modifier, onDisabledTap = { mouse.reason?.let(actions::showReason) })
}

/** Semua kontrol di bawah touchpad: arah + OK, Back/Beranda/Menu, bilah Ketik, volume, (media). */
@Composable
private fun ColumnScope.PeerControls(state: RemoteUiState, settings: Settings, actions: RemoteActions, showMedia: Boolean) {
    PeerCross(state, settings, actions)
    PeerSystemRow(state, settings, actions)
    PeerTypeBar(state, actions, settings.haptics)
    VolumeRow(state, settings, actions, settings.keyHeightDp().dp)
    if (showMedia) PeerMediaRow(state, settings, actions)
}

/** Tombol arah berbentuk salib: atas, (kiri OK kanan), bawah; di tengah layar. Aksi lewat press (dirutekan ke BT_HID oleh ViewModel). */
@Composable
private fun PeerCross(state: RemoteUiState, settings: Settings, actions: RemoteActions) {
    val group = stringResource(R.string.peer_dpad_group)
    @Composable fun Arrow(k: RemoteKey, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String) {
        val s = state.key(k)
        KeyButton(null, desc, icon, s.enabled, { actions.press(k) }, { s.reason?.let(actions::showReason) }, Modifier.width(ARROW_W_DP.dp), Sizes.MIN_TOUCH.dp, settings.haptics,
            onHoldStart = if (settings.holdToRepeat) ({ actions.holdStart(k) }) else null, onHoldEnd = if (settings.holdToRepeat) actions::holdEnd else null)
    }
    Column(Modifier.fillMaxWidth().semantics { contentDescription = group }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
        Arrow(RemoteKey.UP, ArrowUpIcon, stringResource(R.string.cd_up))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
            Arrow(RemoteKey.LEFT, ArrowLeftIcon, stringResource(R.string.cd_left))
            val ok = state.key(RemoteKey.OK)
            KeyButton(stringResource(R.string.label_ok), stringResource(R.string.cd_ok), null, ok.enabled, { actions.press(RemoteKey.OK) }, { ok.reason?.let(actions::showReason) }, Modifier.width(ARROW_W_DP.dp), Sizes.MIN_TOUCH.dp, settings.haptics)
            Arrow(RemoteKey.RIGHT, ArrowRightIcon, stringResource(R.string.cd_right))
        }
        Arrow(RemoteKey.DOWN, ArrowDownIcon, stringResource(R.string.cd_down))
    }
}

@Composable
private fun PeerSystemRow(state: RemoteUiState, settings: Settings, actions: RemoteActions) {
    val h = settings.keyHeightDp().dp
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
        val back = state.key(RemoteKey.BACK); val home = state.key(RemoteKey.HOME); val menu = state.key(RemoteKey.MENU)
        KeyButton(stringResource(R.string.cd_back), stringResource(R.string.cd_back), BackIcon, back.enabled, { actions.press(RemoteKey.BACK) }, { back.reason?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, stacked = true)
        KeyButton(stringResource(R.string.cd_home), stringResource(R.string.cd_home), HomeIcon, home.enabled, { actions.press(RemoteKey.HOME) }, { home.reason?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, stacked = true)
        KeyButton(stringResource(R.string.cd_menu), stringResource(R.string.cd_menu), MenuIcon, menu.enabled, { actions.press(RemoteKey.MENU) }, { menu.reason?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, stacked = true)
    }
}

@Composable
private fun PeerMediaRow(state: RemoteUiState, settings: Settings, actions: RemoteActions) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
        for ((k, icon, label) in listOf(Triple(RemoteKey.PREVIOUS, PrevIcon, R.string.cd_prev), Triple(RemoteKey.PLAY_PAUSE, PlayIcon, R.string.cd_play_pause), Triple(RemoteKey.NEXT, NextIcon, R.string.cd_next))) {
            val s = state.key(k)
            KeyButton(null, stringResource(label), icon, s.enabled, { actions.press(k) }, { s.reason?.let(actions::showReason) }, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
        }
    }
}

/**
 * Bilah Ketik: mengetuk kolom membuka keyboard HP; tiap perubahan teks langsung dikirim (huruf, spasi), penghapusan jadi Backspace.
 * Backspace dan Enter juga tersedia sebagai tombol (kolom kosong tidak memicu perubahan teks saat Backspace ditekan di keyboard HP).
 * Memakai jalur typeKeys yang sama dengan papan ketik aplikasi: antrean berurutan, isi ketikan tidak dicatat.
 */
@Composable
private fun PeerTypeBar(state: RemoteUiState, actions: RemoteActions, haptics: Boolean) {
    val text = state.cap(Cap.TEXT); val bs = state.key(RemoteKey.BACKSPACE)
    var buffer by rememberSaveable { mutableStateOf("") }
    fun enter() { actions.typeKeys("\n"); buffer = "" }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedTextField(
                buffer,
                { new ->
                    var p = 0
                    while (p < buffer.length && p < new.length && buffer[p] == new[p]) p++
                    repeat(buffer.length - p) { actions.typeKeys("\b") }
                    if (new.length > p) actions.typeKeys(new.substring(p))
                    buffer = if (new.length > BUFFER_MAX) "" else new
                },
                Modifier.fillMaxWidth(), enabled = text.enabled, singleLine = true, label = { Text(stringResource(R.string.peer_type_label), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { enter() }),
            )
            // Kolom nonaktif tidak menerima ketukan: lapisan ini menjelaskan alasannya.
            if (!text.enabled) Box(Modifier.matchParentSize().clickable { text.reason?.let(actions::showReason) })
        }
        KeyButton(null, stringResource(R.string.cd_backspace), BackspaceIcon, bs.enabled, { actions.typeKeys("\b") }, { bs.reason?.let(actions::showReason) }, Modifier.width(PEER_BAR_KEY_DP.dp), PEER_BAR_KEY_DP.dp, haptics)
        KeyButton(null, stringResource(R.string.cd_enter), EnterIcon, text.enabled, { enter() }, { text.reason?.let(actions::showReason) }, Modifier.width(PEER_BAR_KEY_DP.dp), PEER_BAR_KEY_DP.dp, haptics)
    }
}

private const val PAD_MIN_DP = 160
private const val LAND_LEFT_FIT_DP = 400
private const val PAD_COMPACT_DP = 200
private const val PAD_COMFY_DP = 200
/** Perkiraan tinggi semua bagian tetap (bilah atas, info, status, salib, Back/Beranda/Menu, bilah Ketik, volume, jarak) di layar satu panel. */
private const val PEER_FIXED_DP = 520
private const val PEER_MEDIA_DP = 56
private const val COMPACT_FONT_SCALE_PEER = 1.5f
private const val ARROW_W_DP = 80
private const val PEER_BAR_KEY_DP = 56
private const val BUFFER_MAX = 200
