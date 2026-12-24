package id.byremote.tv.ui.screens

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import id.byremote.tv.controller.ui.Motion
import id.byremote.tv.controller.ui.Radius
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import id.byremote.tv.controller.ui.Layout
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.ChipKind
import id.byremote.tv.controller.ui.KeyboardSheetModel
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.SheetPosition
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.components.KeyboardIcon
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowLeftIcon
import id.byremote.tv.ui.components.ArrowRightIcon
import id.byremote.tv.ui.components.ArrowUpIcon
import id.byremote.tv.ui.components.BackIcon
import id.byremote.tv.ui.components.DpadRing
import id.byremote.tv.ui.components.DpadZone
import id.byremote.tv.ui.components.DropDownIcon
import id.byremote.tv.ui.components.ExpandIcon
import id.byremote.tv.ui.components.HomeIcon
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.RockerKey
import id.byremote.tv.ui.components.RockerSegment
import id.byremote.tv.ui.components.MenuIcon
import id.byremote.tv.ui.components.MicIcon
import id.byremote.tv.ui.components.MuteIcon
import id.byremote.tv.ui.components.PowerHoldButton
import id.byremote.tv.ui.components.SecondaryAction
import id.byremote.tv.ui.components.SettingsIcon
import id.byremote.tv.ui.components.StatusChip
import id.byremote.tv.ui.components.DpadIcon
import id.byremote.tv.ui.components.TouchpadIcon
import id.byremote.tv.ui.components.VolumeDownIcon
import id.byremote.tv.ui.components.VolumeUpIcon
import id.byremote.tv.ui.components.PrimaryAction

@Composable
fun chipText(kind: ChipKind): String = stringResource(
    when (kind) { ChipKind.WIFI -> R.string.chip_wifi; ChipKind.BLUETOOTH -> R.string.chip_bluetooth; ChipKind.IR -> R.string.chip_ir; ChipKind.CONNECTING -> R.string.chip_connecting; ChipKind.DISCONNECTED -> R.string.chip_disconnected },
)

/**
 * Layar Remote (atas → bawah): bilah (TV ▾ · chip saluran · Power) → info aplikasi → area navigasi → Back/Home/Mic → volume → panel.
 * Edge-to-edge: inset sistem dan IME ditangani di sini. Kontrol tak tersedia tetap tampak (nonaktif) dan menjelaskan alasannya saat diketuk.
 */
@Composable
fun RemoteScreen(
    tvName: String,
    state: RemoteUiState,
    settings: Settings,
    nav: NavMode,
    networkFieldRequested: Boolean,
    imeRequestTick: Int,
    actions: RemoteActions,
    modifier: Modifier = Modifier,
    sheetModel: KeyboardSheetModel = rememberKeyboardSheetModel(),
    shortcuts: List<id.byremote.tv.controller.ui.AppShortcut> = id.byremote.tv.controller.ui.AppShortcuts.DEFAULTS,
    /** Perangkat Bluetooth aktif. Bukan TV (ponsel/komputer/lainnya): bahasa netral, tanpa "Tampil di TV", dan Pusat Input ditonjolkan. null = perilaku lama. */
    peer: id.byremote.tv.controller.ui.RemotePeer? = null,
    /** Naik saat dikte suara gagal: panel Keyboard terbuka dengan keyboard HP. */
    phoneKeyboardTick: Int = 0,
) {
    val nonTv = peer != null && !peer.isTv
    androidx.compose.runtime.CompositionLocalProvider(LocalPeerNeutral provides nonTv) {
    val keyH = settings.keyHeightDp().dp
    LaunchedEffect(imeRequestTick) { if (imeRequestTick > 0) sheetModel.onImeShowRequest() }
    BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
        // twoPane dari ukuran jendela, bukan area setelah IME: dua panel tidak berganti struktur saat papan ketik terbuka.
        // (Satu panel: saat IME terbuka tinggi turun, sehingga `compact` aktif dan D-pad diberi tinggi tetap; itu disengaja saat mengetik.)
        val config = androidx.compose.ui.platform.LocalConfiguration.current
        val twoPane = Layout.twoPane(config.screenWidthDp.toFloat(), config.screenHeightDp.toFloat())
        val width = if (twoPane) Layout.REMOTE_TWO_PANE_MAX_DP.dp else Layout.REMOTE_COLUMN_MAX_DP.dp
        // Panel bawah maksimal separuh layar, tetapi D-pad dipertahankan di ukuran standar: panel yang menyempit (isinya digulir), bukan D-pad yang mengecil.
        val maxSheet = if (twoPane) maxHeight else (maxHeight - REMOTE_FIXED_ROWS_DP.dp - DPAD_STANDARD_DP.dp).coerceAtLeast(SHEET_MIN_DP.dp).coerceAtMost(maxHeight * 0.5f)
        // Layar pendek (lanskap ponsel) atau font sangat besar: semua kontrol punya tinggi tetap, jadi seluruh kolom digulir dan area D-pad diberi tinggi tetap.
        // Tanpa ini D-pad (minimal 192 dp) menimpa baris di bawahnya.
        // Satu panel: kompak (gulir) bila baris tetap + D-pad minimum + panel minimum tidak muat. Dua panel: bila kolom kontrol kiri tidak muat.
        val compact = maxHeight < (if (twoPane) COMPACT_HEIGHT_DP else REMOTE_FIXED_ROWS_DP + DPAD_MIN_DP + SHEET_MIN_DP).dp || LocalDensity.current.fontScale >= COMPACT_FONT_SCALE
        // Saat terputus (banner) D-pad tampil nonaktif dan tombol navigasi disembunyikan: paksa D-pad supaya touchpad tidak tertinggal tanpa jalan kembali.
        // Perangkat bukan TV: layar utama = touchpad (mouse) dengan tombol arah di tepi, tanpa pindah-pindah mode (permintaan pengguna 19 Des).
        val navShown = if (state.banner != null) NavMode.DPAD else if (nonTv) NavMode.TOUCHPAD else nav
        val mouseCap = state.cap(Cap.MOUSE)
        var mouseSwitch by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(nonTv) }
        val mouseOn = mouseSwitch && mouseCap.enabled // mode kursor hanya bila Bluetooth HID terhubung dan punya report mouse
        val lower: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            SystemRow(state, settings, actions, keyH)
            VolumeRow(state, settings, actions, keyH)
        }
        val statusRow: @Composable () -> Unit = {
            // Satu baris berukuran tetap (48 dp): info/banner di kiri, tombol navigasi di kanan, sejajar dengan Power dan Pengaturan di atasnya.
            // Tinggi tetap sehingga D-pad tidak bergeser saat koneksi naik-turun (UXR-134). Saat terputus, banner memakai seluruh lebar (D-pad nonaktif, tombol navigasi disembunyikan).
            Row(Modifier.fillMaxWidth().heightIn(min = Sizes.MIN_TOUCH.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                val banner = state.banner
                if (banner != null) {
                    // Satu baris (UXR-134) bila muat; layar sempit (<360 dp) atau font >=1,3x: teks di atas, aksi di bawah, supaya teks tidak menyempit sampai nol.
                    val stack = bannerStacked(peer)
                    // Penghitung mundur sambung ulang: berdetak tiap detik hanya selama banner tampil dan ada jadwal percobaan berikutnya.
                    val retryAt = banner.retryAtElapsedMs
                    val nowMs by androidx.compose.runtime.produceState(android.os.SystemClock.elapsedRealtime(), retryAt) {
                        while (retryAt != null) { value = android.os.SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(1_000) }
                    }
                    val bannerText = if (nonTv && !banner.bleWaiting) stringResource(R.string.banner_peer_disconnected, peer?.name.orEmpty()) else if (banner.bleWaiting) stringResource(R.string.banner_ble_waiting) else if (banner.phoneOffWifi) stringResource(R.string.banner_no_wifi) else if (banner.attempt >= 2 && retryAt != null) stringResource(R.string.banner_retrying, banner.attempt, ((retryAt - nowMs).coerceAtLeast(0) + 999) / 1000) else stringResource(R.string.banner_disconnected)
                    val message: @Composable (Modifier) -> Unit = { m -> Text(bannerText, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, maxLines = if (nonTv) 3 else 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = m) }
                    val actionsRow: @Composable () -> Unit = {
                        if (banner.bleWaiting) SecondaryAction(stringResource(R.string.bt_open_settings), actions::openBluetoothSettings)
                        else SecondaryAction(stringResource(R.string.banner_reconnect), actions::reconnect)
                        if (banner.btDiscoverable && !banner.bleWaiting && !nonTv) androidx.compose.material3.TextButton(actions::makeDiscoverable, Modifier.heightIn(min = Sizes.MIN_TOUCH.dp)) { Text(stringResource(R.string.banner_show_to_tv), style = MaterialTheme.typography.labelLarge) }
                        if (banner.irAlternative && !nonTv) androidx.compose.material3.TextButton(actions::useIr, Modifier.heightIn(min = Sizes.MIN_TOUCH.dp)) { Text(stringResource(R.string.banner_use_ir), style = MaterialTheme.typography.labelLarge) }
                    }
                    // Tersusun: chip status pindah dari bilah atas ke sini, supaya nama TV di bilah atas tidak terpotong jadi "10…".
                    if (stack) Column(Modifier.fillMaxWidth()) {
                        message(Modifier.fillMaxWidth())
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
                            if (peer == null) StatusChip(state.chip, chipText(state.chip), onClick = actions::openHealth)
                            actionsRow()
                        }
                    }
                    else { message(Modifier.weight(1f)); actionsRow() }
                } else {
                    // Chip koneksi di baris ini (bukan di bilah atas): nama TV mendapat sisa lebar dan tidak terpotong jadi "1…" di layar 360 dp.
                    StatusChip(state.chip, chipText(state.chip), onClick = actions::openHealth)
                    val info = when {
                        state.chip == ChipKind.IR -> stringResource(R.string.info_ir_oneway)
                        // Tiga tombol di baris ini (mode touchpad): hanya nama aplikasi, supaya tidak terpotong jadi "YouT…".
                        state.currentApp != null && nav == NavMode.TOUCHPAD -> id.byremote.tv.ui.TvAppNames.friendly(state.currentApp) ?: state.currentApp
                        state.currentApp != null -> stringResource(R.string.info_current_app, id.byremote.tv.ui.TvAppNames.friendly(state.currentApp) ?: state.currentApp.orEmpty())
                        else -> null
                    }
                    // Perangkat bukan TV: nama perangkat yang tersambung menggantikan info aplikasi TV.
                    // Nama ada di baris tersendiri di atas (lihat di bawah): baris ini terlalu sempit untuk teks panjang di samping chip dan tombol berlabel.
                    val shownInfo = if (nonTv) null else info
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        // Tanpa spasi (nama aplikasi saja) satu baris yang mengecil: "YouTub/e" tidak boleh dipecah di tengah kata.
                        val oneWord = shownInfo != null && ' ' !in shownInfo
                        if (shownInfo != null) Text(shownInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (oneWord) 1 else 2, softWrap = !oneWord, autoSize = if (oneWord) androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.bodySmall.fontSize, stepSize = 0.5.sp) else null, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    // Touchpad layar penuh (dan mode mouse HID) hanya terjangkau dari sini; tanpa tombol ini layar itu tidak punya pintu masuk.
                    if (nonTv) SecondaryAction(stringResource(R.string.peer_input_center), actions::openInputCenter)
                    else KeyButton(null, stringResource(R.string.ic_open), KeyboardIcon, true, actions::openInputCenter, {}, height = Sizes.MIN_TOUCH.dp)
                    if (nonTv || nav == NavMode.TOUCHPAD) KeyButton(null, stringResource(R.string.cd_touchpad_fullscreen), ExpandIcon, true, actions::openTouchpad, {}, height = Sizes.MIN_TOUCH.dp)
                    if (!nonTv) KeyButton(
                        null, stringResource(if (nav == NavMode.DPAD) R.string.cd_nav_to_touchpad else R.string.cd_nav_to_dpad), if (nav == NavMode.DPAD) TouchpadIcon else DpadIcon, true,
                        { actions.setNavMode(if (nav == NavMode.DPAD) NavMode.TOUCHPAD else NavMode.DPAD) }, {}, height = Sizes.MIN_TOUCH.dp,
                    )
                }
            }
        }
        val controls: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            TopBar(tvName, state, settings, actions, if (nonTv) peer else null)
            if (nonTv && peer != null && state.banner == null) Text(stringResource(R.string.info_peer_connected, peer.name), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.XS.dp))
            statusRow()
            // Sakelar mode mouse (Bluetooth HID) di layar utama: kursor bergerak dari pad, tombol arah di tepi tetap panah; HID tetap hidup di latar.
            // Tetap tampil saat HID belum tersambung (nonaktif, dengan alasannya), bukan menghilang tanpa penjelasan.
            if (navShown == NavMode.TOUCHPAD) MouseModeRow(mouseOn, mouseCap.enabled, if (mouseCap.enabled) null else reasonText(mouseCap.reason ?: id.byremote.tv.controller.DisabledReason.NEEDS_BLUETOOTH)) { mouseSwitch = it }
            Box((if (compact) Modifier.height(DPAD_AREA_COMPACT_DP.dp) else Modifier.weight(1f).heightIn(min = DPAD_MIN_DP.dp)).fillMaxWidth()) {
                if (navShown == NavMode.DPAD) Dpad(state, settings, actions, Modifier.fillMaxSize()) else { TouchpadSurface(settings, mouseMode = mouseOn, actions = actions, modifier = Modifier.fillMaxSize()); EdgeArrows(state, settings, actions) }
            }
            // Dua panel (lanskap): Kembali/Beranda/Menu/Suara dan Volume pindah ke panel kanan supaya terjangkau tanpa menggulir kolom D-pad.
            if (!twoPane) lower()
        }
        val sheet: @Composable (Modifier) -> Unit = { m ->
            KeyboardSheet(sheetModel, state, actions, settings.haptics, networkFieldRequested, maxSheet, m.fillMaxWidth(), positionTick = imeRequestTick, phoneKeyboardTick = phoneKeyboardTick, shortcuts = shortcuts)
        }
        val scrolling = Modifier.fillMaxHeight().let { if (compact) it.verticalScroll(rememberScrollState()) else it }
        if (twoPane) {
            Row(Modifier.widthIn(max = width).fillMaxSize().padding(horizontal = Spacing.L.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.L.dp)) {
                Column(scrolling.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp), content = controls)
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) { lower(); sheet(Modifier) }
            }
        } else {
            Column(scrolling.widthIn(max = width).fillMaxWidth().padding(horizontal = Spacing.L.dp), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                controls()
                sheet(Modifier)
            }
        }
    }
    }
}

/**
 * Baris sakelar "Mode mouse (Bluetooth HID)". Sakelar dibaca TalkBack sebagai sakelar bernilai nyala/mati (toggleable + Role.Switch), bukan tombol;
 * saat nonaktif, [subtitle] menjelaskan alasannya.
 */
@Composable
internal fun MouseModeRow(on: Boolean, enabled: Boolean, subtitle: String?, onChange: (Boolean) -> Unit) {
    id.byremote.tv.ui.components.ListRow(
        stringResource(R.string.pad_mouse_mode), subtitle = subtitle,
        modifier = Modifier.toggleable(on && enabled, enabled = enabled, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange),
        trailing = { androidx.compose.material3.Switch(on && enabled, null, enabled = enabled) },
    )
}

/** Benar bila perangkat aktif bukan TV: teks alasan panel bawah memakai bahasa netral. */
val LocalPeerNeutral = androidx.compose.runtime.compositionLocalOf { false }

/** Banner terputus disusun dua baris (chip + aksi di bawah teks) pada layar sempit (<400 dp) atau font >=1,3x; perangkat bukan TV hanya pada <360 dp/font besar. */
@Composable
private fun bannerStacked(peer: id.byremote.tv.controller.ui.RemotePeer?): Boolean =
    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < (if (peer == null) 400 else 360) || LocalDensity.current.fontScale >= 1.3f

@Composable
internal fun TopBar(tvName: String, state: RemoteUiState, settings: Settings, actions: RemoteActions, peer: id.byremote.tv.controller.ui.RemotePeer? = null) {
    val pick = if (peer != null) stringResource(R.string.cd_peer_picker, tvName) else stringResource(R.string.cd_tv_picker, tvName)
    Row(Modifier.fillMaxWidth().heightIn(min = Sizes.TOP_BAR.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp)) { // 12 dp: Power tidak berdempet dengan Pengaturan (UXR-132)
        val pill = RoundedCornerShape(Radius.FULL.dp)
        Row(
            Modifier.weight(1f).heightIn(min = Sizes.MIN_TOUCH.dp).clip(pill).background(MaterialTheme.colorScheme.surface)
                .semantics { role = Role.Button; contentDescription = pick }.clickable(onClick = actions::openTvPicker).padding(horizontal = Spacing.M.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (peer != null) androidx.compose.material3.Icon(btKindIcon(peer.kind), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(end = Spacing.S.dp).size(20.dp))
            Text(tvName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            androidx.compose.material3.Icon(DropDownIcon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        if (state.banner != null && peer == null && !bannerStacked(peer)) StatusChip(state.chip, chipText(state.chip), onClick = actions::openHealth) // terputus: banner memakai seluruh baris info, chip tetap di bilah atas
        val power = state.key(RemoteKey.POWER); val powerOn = state.cap(Cap.POWER_ON)
        val enabled = power.enabled || powerOn.enabled
        PowerHoldButton(
            description = stringResource(R.string.cd_power), sendActionLabel = stringResource(R.string.action_send_power), enabled = enabled,
            onFire = actions::powerFire, onDisabledTap = { (power.reason ?: powerOn.reason)?.let(actions::showReason) }, onShortTap = actions::powerShortTap,
        )
        KeyButton(null, stringResource(R.string.cd_settings), SettingsIcon, true, actions::openSettings, {}, height = Sizes.MIN_TOUCH.dp, haptics = settings.haptics)
    }
}

@Composable
private fun Dpad(state: RemoteUiState, settings: Settings, actions: RemoteActions, modifier: Modifier) {
    fun zone(k: RemoteKey, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String) = DpadZone(k, icon, desc, state.key(k).enabled)
    DpadRing(
        zone(RemoteKey.UP, ArrowUpIcon, stringResource(R.string.cd_up)), zone(RemoteKey.DOWN, ArrowDownIcon, stringResource(R.string.cd_down)),
        zone(RemoteKey.LEFT, ArrowLeftIcon, stringResource(R.string.cd_left)), zone(RemoteKey.RIGHT, ArrowRightIcon, stringResource(R.string.cd_right)),
        DpadZone(RemoteKey.OK, id.byremote.tv.ui.components.CheckIcon, stringResource(R.string.cd_ok), state.key(RemoteKey.OK).enabled, label = stringResource(R.string.label_ok)),
        onTap = actions::press, onDisabledTap = { k -> state.key(k).reason?.let(actions::showReason) },
        onHoldStart = { if (settings.holdToRepeat) actions.holdStart(it) }, onHoldEnd = { if (settings.holdToRepeat) actions.holdEnd() },
        modifier = modifier, haptics = settings.haptics,
    )
}

@Composable
private fun SystemRow(state: RemoteUiState, settings: Settings, actions: RemoteActions, h: androidx.compose.ui.unit.Dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
        val back = state.key(RemoteKey.BACK); val home = state.key(RemoteKey.HOME); val menu = state.key(RemoteKey.MENU)
        KeyButton(stringResource(R.string.cd_back), stringResource(R.string.cd_back), BackIcon, back.enabled, { actions.press(RemoteKey.BACK) }, { back.reason?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, stacked = true)
        KeyButton(stringResource(R.string.cd_home), stringResource(R.string.cd_home), HomeIcon, home.enabled, { actions.press(RemoteKey.HOME) }, { home.reason?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, stacked = true)
        KeyButton(stringResource(R.string.cd_menu), stringResource(R.string.cd_menu), MenuIcon, menu.enabled, { actions.press(RemoteKey.MENU) }, { menu.reason?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, stacked = true)
        val voice = state.cap(Cap.VOICE); val text = state.cap(Cap.TEXT)
        val micEnabled = voice.enabled || text.enabled
        KeyButton(stringResource(R.string.label_mic), stringResource(R.string.cd_mic), MicIcon, micEnabled, {}, { (voice.reason ?: text.reason)?.let(actions::showReason) }, Modifier.weight(1f), h, settings.haptics, a11yOnClick = actions::micToggle, stacked = true, onHoldStart = actions::micDown, onHoldEnd = actions::micUp)
    }
}

@Composable
internal fun VolumeRow(state: RemoteUiState, settings: Settings, actions: RemoteActions, h: androidx.compose.ui.unit.Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
        val down = state.key(RemoteKey.VOL_DOWN); val mute = state.key(RemoteKey.MUTE); val up = state.key(RemoteKey.VOL_UP)
        RockerKey(
            listOf(
                RockerSegment(stringResource(R.string.cd_vol_down), down.enabled, { actions.press(RemoteKey.VOL_DOWN) }, { down.reason?.let(actions::showReason) }, glyph = "\u2212",
                    onHoldStart = if (settings.holdToRepeat) ({ actions.holdStart(RemoteKey.VOL_DOWN) }) else null, onHoldEnd = if (settings.holdToRepeat) actions::holdEnd else null),
                RockerSegment(stringResource(R.string.cd_mute), mute.enabled, { actions.press(RemoteKey.MUTE) }, { mute.reason?.let(actions::showReason) }, icon = MuteIcon),
                RockerSegment(stringResource(R.string.cd_vol_up), up.enabled, { actions.press(RemoteKey.VOL_UP) }, { up.reason?.let(actions::showReason) }, glyph = "+",
                    onHoldStart = if (settings.holdToRepeat) ({ actions.holdStart(RemoteKey.VOL_UP) }) else null, onHoldEnd = if (settings.holdToRepeat) actions::holdEnd else null),
            ),
            haptics = settings.haptics,
        )
        state.volume?.let { v ->
            val target = if (v.max > 0) v.level.toFloat() / v.max else 0f
            val volDesc = stringResource(R.string.vol_desc, v.level, v.max)
            val progress by androidx.compose.animation.core.animateFloatAsState(target, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.MEDIUM_MS), label = "volume")
            LinearProgressIndicator(progress = { progress }, gapSize = 0.dp, drawStopIndicator = {}, modifier = Modifier.fillMaxWidth().semantics { contentDescription = volDesc }, color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.primaryContainer)
            Text(stringResource(R.string.vol_label, v.level), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End))
        }
    }
}

private const val COMPACT_HEIGHT_DP = 560
private const val COMPACT_FONT_SCALE = 1.5f
private const val DPAD_AREA_COMPACT_DP = 240
/** Tinggi area D-pad standar yang dipertahankan saat panel angka/media terbuka. */
private const val DPAD_STANDARD_DP = 232
/** Perkiraan tinggi baris tetap di atas dan di bawah D-pad (bilah atas, slot info, sistem, volume, jarak). */
private const val REMOTE_FIXED_ROWS_DP = 300
private const val SHEET_MIN_DP = 200
/**
 * D-pad tidak lebih kecil dari ukuran standar di layar satu panel: bila tinggi tidak cukup untuk baris tetap + D-pad standar + panel minimum, seluruh kolom digulir
 * (compact). Diukur (Robolectric, panel PEEK): cincin = tinggi − 495 dp, jadi tanpa ini cincin turun di bawah 232 dp pada tinggi < ±727 dp.
 */
private const val DPAD_MIN_DP = DPAD_STANDARD_DP

/** Posisi panel keyboard bertahan saat layar diputar (sebelumnya kembali ke Peek). */
@Composable
fun rememberKeyboardSheetModel(): KeyboardSheetModel = androidx.compose.runtime.saveable.rememberSaveable(
    saver = androidx.compose.runtime.saveable.Saver(
        save = { it.position.name },
        restore = { name -> KeyboardSheetModel(id.byremote.tv.controller.ui.SheetPosition.entries.firstOrNull { it.name == name } ?: id.byremote.tv.controller.ui.SheetPosition.PEEK) },
    ),
) { KeyboardSheetModel() }
