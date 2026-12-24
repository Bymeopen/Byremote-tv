package id.byremote.tv.ui.screens

import androidx.compose.animation.animateContentSize
import id.byremote.tv.ui.theme.staggerIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import id.byremote.tv.ui.theme.LocalTactile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.KeyboardSheetModel
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.SheetPosition
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.AppsIcon
import id.byremote.tv.ui.components.BackspaceIcon
import id.byremote.tv.ui.components.EnterIcon
import id.byremote.tv.ui.components.SendIcon
import id.byremote.tv.ui.components.FastForwardIcon
import id.byremote.tv.ui.components.GuideIcon
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.SecondaryAction
import id.byremote.tv.ui.components.InfoIcon
import id.byremote.tv.ui.components.InputIcon
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.appLogoKind
import id.byremote.tv.ui.components.KeyboardIcon
import id.byremote.tv.ui.components.NextIcon
import id.byremote.tv.ui.components.NumbersIcon
import id.byremote.tv.ui.components.PauseIcon
import id.byremote.tv.ui.components.PlayIcon
import id.byremote.tv.ui.components.PrevIcon
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.RewindIcon
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowUpIcon

private const val FOCUS_DELAY_MS = 150L

enum class SheetTab { KEYBOARD, NUMBERS, MEDIA, APPS }

/**
 * Panel persisten non-modal dengan tiga posisi (FR-KBD-001). Hanya handle yang dapat diseret; ketukan handle memutar posisi;
 * tombol eksplisit untuk TalkBack. Isi mengikuti kemampuan saluran: kontrol tak tersedia nonaktif dengan alasan.
 */
@Composable
fun KeyboardSheet(
    model: KeyboardSheetModel,
    state: RemoteUiState,
    actions: RemoteActions,
    haptics: Boolean,
    networkFieldRequested: Boolean,
    maxExpandedHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    positionTick: Int = 0,
    /** Naik saat dikte suara gagal: buka keyboard HP dengan kolom terfokus sebagai cadangan. */
    phoneKeyboardTick: Int = 0,
    shortcuts: List<id.byremote.tv.controller.ui.AppShortcut> = id.byremote.tv.controller.ui.AppShortcuts.DEFAULTS,
) {
    var tab by rememberSaveable { mutableIntStateOf(SheetTab.KEYBOARD.ordinal) }
    var draft by rememberSaveable { mutableStateOf("") }
    var phoneKeyboard by rememberSaveable { mutableStateOf(false) } // false = papan ketik aplikasi (bawaan)
    var drag by remember { mutableFloatStateOf(0f) }
    var recompose by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    @Suppress("UNUSED_EXPRESSION") positionTick; @Suppress("UNUSED_EXPRESSION") recompose
    val position = model.position
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // TV meminta papan ketik (FR-KBD-003): buka tab Keyboard, fokuskan kolom, lalu tampilkan keyboard HP. Kolom baru terpasang setelah panel naik, jadi tunggu sebentar.
    val firstTick = remember { positionTick } // nilai lama saat layar dibuka bukan permintaan baru: jangan memunculkan keyboard tiap kembali ke Remote
    androidx.compose.runtime.LaunchedEffect(positionTick) {
        // Saat mengisi angka (PIN/kata sandi) TV mengirim permintaan papan ketik setelah SETIAP angka: tetap di tab Angka dan jangan memunculkan keyboard HP.
        if (positionTick != firstTick) {
            model.onImeShowRequest(); recompose++ // posisi model bukan state Compose: tanpa recompose++ panel yang tersembunyi tidak muncul
            if (tab != SheetTab.NUMBERS.ordinal) {
                tab = SheetTab.KEYBOARD.ordinal
                if (phoneKeyboard) {
                    kotlinx.coroutines.delay(FOCUS_DELAY_MS)
                    try { focus.requestFocus(); keyboard?.show() } catch (_: IllegalStateException) { /* kolom nonaktif atau belum terpasang: tidak ada yang difokuskan */ }
                } else {
                    // Papan ketik aplikasi (bawaan): panel naik penuh dan keyboard HP TIDAK dimunculkan.
                    model.onKeyboardRequested(); recompose++
                }
            }
        }
    }

    val firstPhoneTick = remember { phoneKeyboardTick }
    androidx.compose.runtime.LaunchedEffect(phoneKeyboardTick) {
        if (phoneKeyboardTick != firstPhoneTick) {
            phoneKeyboard = true; tab = SheetTab.KEYBOARD.ordinal
            model.onKeyboardRequested(); recompose++
            kotlinx.coroutines.delay(FOCUS_DELAY_MS)
            try { focus.requestFocus(); keyboard?.show() } catch (_: IllegalStateException) { /* kolom belum terpasang */ }
        }
    }

    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = id.byremote.tv.controller.ui.Radius.LARGE.dp, topEnd = id.byremote.tv.controller.ui.Radius.LARGE.dp)).animateContentSize(id.byremote.tv.ui.theme.MotionSpec.enter(id.byremote.tv.controller.ui.Motion.MEDIUM_MS))) {
        val toggleLabel = stringResource(R.string.cd_sheet_toggle)
        val handleLabel = stringResource(R.string.cd_sheet_handle)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Spacer(Modifier.width(Sizes.MIN_TOUCH.dp)) // penyeimbang tombol di kanan: garis handle tepat di tengah panel
            // Handle: satu-satunya area seret. Role tombol + label (M3), ketukan memutar posisi.
            Box(
                Modifier.weight(1f).height(Sizes.MIN_TOUCH.dp)
                    .semantics { role = Role.Button; contentDescription = handleLabel; stateDescription = position.name }
                    .clickable { model.onHandleTap(); recompose++ }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { drag += it },
                        onDragStopped = { model.onHandleDragEnd(drag / density.density); drag = 0f; recompose++ },
                    ),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.width(40.dp).height(4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp))) }
            // Tombol eksplisit (TalkBack/switch access): tidak bergantung pada gesture.
            Box(
                Modifier.size(Sizes.MIN_TOUCH.dp).semantics { role = Role.Button; contentDescription = toggleLabel }.clickable { model.onAccessibilityToggle(); recompose++ },
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(KeyboardIcon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp)) }
        }
        if (position != SheetPosition.HIDDEN) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.M.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                val tabs = listOf(SheetTab.KEYBOARD to (KeyboardIcon to R.string.tab_keyboard), SheetTab.NUMBERS to (NumbersIcon to R.string.tab_numbers), SheetTab.MEDIA to (PlayIcon to R.string.tab_media), SheetTab.APPS to (AppsIcon to R.string.tab_apps))
                for ((t, v) in tabs) {
                    val label = stringResource(v.second)
                    val shortLabel = when (t) { SheetTab.NUMBERS -> stringResource(R.string.tab_numbers_short); SheetTab.KEYBOARD -> stringResource(R.string.tab_keyboard_short); SheetTab.APPS -> stringResource(R.string.tab_apps_short); else -> label }
                    // Font sangat besar: label kapital mono tak muat di empat tab sebaris (terpotong 'NUMBE'), jadi hanya ikon; nama tetap lewat contentDescription.
                    KeyButton(label = if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= TAB_ICON_ONLY_FONT_SCALE) null else shortLabel, description = label, icon = v.first, enabled = true, stacked = true, onClick = { tab = t.ordinal; if (t != SheetTab.KEYBOARD) { model.onNonKeyboardTabSelected(); recompose++ } }, onDisabledTap = {}, modifier = Modifier.weight(1f), height = Sizes.MIN_TOUCH.dp, haptics = haptics)
                }
            }
            val current = SheetTab.entries[tab]
            if (position == SheetPosition.PEEK) {
                if (current == SheetTab.KEYBOARD) {
                    if (phoneKeyboard) Box(Modifier.padding(Spacing.M.dp)) { TextEntry(draft, { draft = it }, state, actions, networkFieldRequested, compact = true, focus = focus) }
                    else Column(Modifier.fillMaxWidth().padding(Spacing.M.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                        // Bawaan: papan ketik aplikasi. Kolom teks (yang memunculkan keyboard HP) hanya bila dipilih sendiri.
                        val textCap = state.cap(Cap.TEXT)
                        textCap.reason?.let { if (!textCap.enabled) Hint(reasonText(it)) } // alasan teks tidak tersedia (mis. hanya IR) tetap terlihat saat mengintip
                        PrimaryAction(stringResource(R.string.kb_open_inapp), { model.onHandleTap(); recompose++ }, Modifier.fillMaxWidth())
                        androidx.compose.material3.TextButton({ phoneKeyboard = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.kb_use_phone), style = MaterialTheme.typography.labelLarge) }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().heightIn(max = maxExpandedHeight).verticalScroll(rememberScrollState()).padding(Spacing.M.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                    when (current) {
                        SheetTab.KEYBOARD -> if (phoneKeyboard) {
                            TextEntry(draft, { draft = it }, state, actions, networkFieldRequested, compact = false, focus = focus)
                            SecondaryAction(stringResource(R.string.kb_use_inapp), { phoneKeyboard = false }, Modifier.fillMaxWidth())
                        } else InAppKeyboard(state, actions, haptics) { phoneKeyboard = true }
                        SheetTab.NUMBERS -> NumbersPanel(state, actions, haptics)
                        SheetTab.MEDIA -> MediaPanel(state, actions, haptics)
                        SheetTab.APPS -> AppsPanel(state, actions, shortcuts)
                    }
                }
            }
        }
    }
}

@Composable
private fun TextEntry(draft: String, onDraft: (String) -> Unit, state: RemoteUiState, actions: RemoteActions, networkFieldRequested: Boolean, compact: Boolean, focus: androidx.compose.ui.focus.FocusRequester) {
    val text = state.cap(Cap.TEXT)
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Satu jalur kirim: hanya bila kemampuan aktif dan draf tidak kosong; draf dikosongkan setelah terkirim supaya tidak terkirim ulang (mis. draf yang diketik saat terputus).
    fun send() { if (text.enabled && draft.isNotEmpty() && actions.sendText(draft)) onDraft("") } // ditolak = draf tetap supaya tidak hilang
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
        OutlinedTextField(
            // Kolom selalu aktif: keyboard HP bisa dilihat dan dicoba walau TV belum terhubung. Yang dikunci hanya PENGIRIMAN (tombol Kirim/Enter di IME), dengan alasan di bawah kolom.
            value = draft, onValueChange = onDraft, enabled = true, singleLine = compact,
            label = { Text(stringResource(R.string.kb_hint)) },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(id.byremote.tv.controller.ui.Radius.CHIP.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(LocalTactile.current.field), unfocusedContainerColor = Color(LocalTactile.current.field), disabledContainerColor = Color(LocalTactile.current.field),
                unfocusedBorderColor = Color.Transparent, disabledBorderColor = Color.Transparent, focusedBorderColor = MaterialTheme.colorScheme.primary, // outline gagal 3:1 terhadap kolom pada Krem/Zamrud
                focusedLabelColor = Color(LocalTactile.current.fieldText), unfocusedLabelColor = Color(LocalTactile.current.fieldText), disabledLabelColor = Color(LocalTactile.current.fieldText),
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { if (it.isFocused) keyboard?.show() },
            // Mode PEEK tidak punya tombol "Kirim": tanpa ini ketikan tidak punya jalan ke TV kecuali panel dibuka lebar.
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() }),
            trailingIcon = if (compact) ({ androidx.compose.material3.IconButton({ send() }, enabled = text.enabled && draft.isNotEmpty()) { androidx.compose.material3.Icon(SendIcon, stringResource(R.string.kb_send)) } }) else null,
        )
        val textReason = text.reason
        when {
            !text.enabled && textReason != null -> Hint(reasonText(textReason))
            text.via == ChannelType.REMOTE_V2 -> Hint(stringResource(R.string.kb_net_no_field)) // netral: protokol tidak mewajibkan menunggu TV meminta teks
            text.via == ChannelType.BT_HID -> Hint(stringResource(R.string.kb_hid_unconfirmed))
        }
        if (text.enabled && text.via == ChannelType.BT_HID) {
            val unsupported = id.byremote.tv.driver.bthid.HidKeyboardText.unsupported(draft)
            if (unsupported.isNotEmpty()) Hint(stringResource(R.string.kb_hid_unsupported, unsupported.joinToString(" ")), error = true)
        }
        if (!compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
                // Draf kosong: hapus karakter di TV (tombol DEL); ada draf: hapus di draf.
                val bs = state.key(RemoteKey.BACKSPACE)
                KeyButton(null, stringResource(R.string.cd_backspace), BackspaceIcon, draft.isNotEmpty() || bs.enabled, { if (draft.isNotEmpty()) onDraft(draft.dropLast(1)) else actions.press(RemoteKey.BACKSPACE) }, {}, Modifier.weight(1f))
                val ok = state.key(RemoteKey.OK)
                KeyButton(null, stringResource(R.string.cd_enter), EnterIcon, ok.enabled, { actions.press(RemoteKey.OK) }, { ok.reason?.let(actions::showReason) }, Modifier.weight(1f))
            }
            PrimaryAction(stringResource(R.string.kb_send), onClick = { send() }, enabled = text.enabled && draft.isNotEmpty())
            // Cadangan bila teks tidak muncul di TV: ketik huruf demi huruf (hanya Wi-Fi; huruf, angka, spasi, enter, titik, minus).
            if (text.via == ChannelType.REMOTE_V2) SecondaryAction(stringResource(R.string.kb_type_keys), { if (text.enabled && draft.isNotEmpty()) { actions.typeKeys(draft); onDraft("") } }, Modifier.fillMaxWidth(), enabled = text.enabled && draft.isNotEmpty())
        }
    }
}

@Composable
private fun KeyRow(state: RemoteUiState, actions: RemoteActions, haptics: Boolean, items: List<Triple<RemoteKey, androidx.compose.ui.graphics.vector.ImageVector, Int>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        for ((key, icon, desc) in items) {
            val s = state.key(key)
            KeyButton(null, stringResource(desc), icon, s.enabled, { actions.press(key) }, { s.reason?.let(actions::showReason) }, Modifier.weight(1f), haptics = haptics)
        }
    }
}

@Composable
private fun NumbersPanel(state: RemoteUiState, actions: RemoteActions, haptics: Boolean) {
    // Gema lokal: angka yang dikirim dari HP ini (bukan dibaca dari TV, yang tidak bisa dibaca aplikasi). Tidak disimpan dan tidak dicatat di log.
    var sent by remember { mutableStateOf("") }
    var grid by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val press: (RemoteKey) -> Unit = { k ->
        if (grid) actions.pressGrid(k) else actions.press(k)
        if (k == RemoteKey.BACKSPACE) sent = sent.dropLast(1)
        else k.name.removePrefix("DIGIT_").takeIf { it.length == 1 && it[0].isDigit() }?.let { sent = (sent + it).takeLast(12) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().toggleable(grid, role = Role.Switch, onValueChange = { grid = it; actions.resetGrid() })) {
        Text(stringResource(R.string.num_grid_mode), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(grid, null)
    }
    if (grid) Hint(stringResource(R.string.num_grid_hint))
    Text(if (sent.isEmpty()) stringResource(R.string.num_sent_none) else stringResource(R.string.num_sent, sent), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val digits = listOf(
        listOf(RemoteKey.DIGIT_1, RemoteKey.DIGIT_2, RemoteKey.DIGIT_3), listOf(RemoteKey.DIGIT_4, RemoteKey.DIGIT_5, RemoteKey.DIGIT_6),
        listOf(RemoteKey.DIGIT_7, RemoteKey.DIGIT_8, RemoteKey.DIGIT_9),
    )
    for (row in digits) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        for (k in row) DigitKey(k, state, actions, press, haptics, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        val chUp = state.key(RemoteKey.CHANNEL_UP); val chDown = state.key(RemoteKey.CHANNEL_DOWN)
        KeyButton(null, stringResource(R.string.cd_ch_down), ArrowDownIcon, chDown.enabled, { press(RemoteKey.CHANNEL_DOWN) }, { chDown.reason?.let(actions::showReason) }, Modifier.weight(1f), haptics = haptics)
        DigitKey(RemoteKey.DIGIT_0, state, actions, press, haptics, Modifier.weight(1f))
        KeyButton(null, stringResource(R.string.cd_ch_up), ArrowUpIcon, chUp.enabled, { press(RemoteKey.CHANNEL_UP) }, { chUp.reason?.let(actions::showReason) }, Modifier.weight(1f), haptics = haptics)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        for ((k, icon, desc) in listOf(Triple(RemoteKey.GUIDE, GuideIcon, R.string.cd_guide), Triple(RemoteKey.INFO, InfoIcon, R.string.cd_info), Triple(RemoteKey.BACKSPACE, BackspaceIcon, R.string.cd_backspace))) {
            val ks = state.key(k)
            KeyButton(null, stringResource(desc), icon, ks.enabled, { press(k) }, { ks.reason?.let(actions::showReason) }, Modifier.weight(1f), haptics = haptics)
        }
    }
}

@Composable
private fun DigitKey(key: RemoteKey, state: RemoteUiState, actions: RemoteActions, onPress: (RemoteKey) -> Unit, haptics: Boolean, modifier: Modifier) {
    val s = state.key(key)
    val label = key.name.removePrefix("DIGIT_")
    KeyButton(label, stringResource(R.string.cd_digit, label), null, s.enabled, { onPress(key) }, { s.reason?.let(actions::showReason) }, modifier, haptics = haptics, labelStyle = MaterialTheme.typography.titleLarge)
}

@Composable
private fun MediaPanel(state: RemoteUiState, actions: RemoteActions, haptics: Boolean) {
    KeyRow(state, actions, haptics, listOf(Triple(RemoteKey.PREVIOUS, PrevIcon, R.string.cd_prev), Triple(RemoteKey.REWIND, RewindIcon, R.string.cd_rewind), Triple(RemoteKey.PLAY_PAUSE, PlayIcon, R.string.cd_play_pause), Triple(RemoteKey.FAST_FORWARD, FastForwardIcon, R.string.cd_ff), Triple(RemoteKey.NEXT, NextIcon, R.string.cd_next)))
    KeyRow(state, actions, haptics, listOf(Triple(RemoteKey.INPUT, InputIcon, R.string.cd_input), Triple(RemoteKey.INFO, InfoIcon, R.string.cd_info), Triple(RemoteKey.GUIDE, GuideIcon, R.string.cd_guide)))
    // Tombol warna dan pengaturan/stop: teks, karena tombol di remote bawaan berupa titik warna dan label.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        for ((k, res) in listOf(RemoteKey.RED to R.string.key_red, RemoteKey.GREEN to R.string.key_green, RemoteKey.YELLOW to R.string.key_yellow, RemoteKey.BLUE to R.string.key_blue)) {
            val s = state.key(k); val label = stringResource(res)
            KeyButton(label, label, null, s.enabled, { actions.press(k) }, { s.reason?.let(actions::showReason) }, Modifier.weight(1f), monoCaps = false, haptics = haptics)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        for ((k, res) in listOf(RemoteKey.SETTINGS to R.string.key_settings, RemoteKey.STOP to R.string.key_stop)) {
            val s = state.key(k); val label = stringResource(res)
            KeyButton(label, label, null, s.enabled, { actions.press(k) }, { s.reason?.let(actions::showReason) }, Modifier.weight(1f), monoCaps = false, haptics = haptics)
        }
    }
}

@Composable
private fun AppsPanel(state: RemoteUiState, actions: RemoteActions, shortcuts: List<id.byremote.tv.controller.ui.AppShortcut>) {
    val apps = state.cap(Cap.APP_LAUNCH)
    apps.reason?.let { if (!apps.enabled) Hint(reasonText(it)) }
    if (shortcuts.isEmpty()) Hint(stringResource(R.string.shortcuts_empty))
    // Font besar: nama panjang ("Disney+ Hotstar") dipecah dua baris dan tombol ditinggikan agar logo + dua baris muat.
    val largeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
    for ((rowIdx, chunk) in shortcuts.chunked(3).withIndex()) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.fillMaxWidth()) {
        for ((colIdx, app) in chunk.withIndex()) KeyButton(app.name, app.name, null, apps.enabled, { actions.launchApp(app.link) }, { apps.reason?.let(actions::showReason) }, Modifier.weight(1f).staggerIn(rowIdx * 3 + colIdx), monoCaps = false,
            // Logo di atas nama (seperti ikon aplikasi): nama panjang ("Disney+ Hotstar") tidak terpotong oleh logo di sampingnya.
            height = if (largeFont) 112.dp else 84.dp, labelMaxLines = 2, stacked = appLogoKind(app.name, app.link) != null, labelStyle = MaterialTheme.typography.labelMedium,
            leading = appLogoKind(app.name, app.link)?.let { k -> { id.byremote.tv.ui.components.AppLogo(k, 28.dp) } })
        repeat(3 - chunk.size) { Box(Modifier.weight(1f)) }
    }
    if (apps.enabled) Hint(stringResource(R.string.shortcuts_sent_hint))
    SecondaryAction(stringResource(R.string.shortcuts_edit), actions::openShortcuts, Modifier.fillMaxWidth())
}

/** Pada skala font ini ke atas tab panel bawah hanya menampilkan ikon. */
private const val TAB_ICON_ONLY_FONT_SCALE = 1.5f
