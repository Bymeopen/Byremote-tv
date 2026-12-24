package id.byremote.tv.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.drawscope.clipRect
import id.byremote.tv.ui.components.CheckIcon
import id.byremote.tv.ui.components.AppLogo
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.Themes
import id.byremote.tv.controller.ui.Palette
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import id.byremote.tv.ui.theme.staggerIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.SegmentedButton
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.ButtonSize
import id.byremote.tv.controller.ui.FixAction
import id.byremote.tv.controller.ui.HealthChecks
import id.byremote.tv.controller.ui.HealthItem
import id.byremote.tv.controller.ui.HealthRow
import id.byremote.tv.controller.ui.HealthStatus
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.controller.ui.ThemeMode
import id.byremote.tv.ui.components.ButtonGroup
import id.byremote.tv.ui.components.DangerAction
import id.byremote.tv.ui.components.Divider
import id.byremote.tv.controller.ui.Sizes
import androidx.compose.foundation.layout.heightIn
import id.byremote.tv.ui.components.NavRow
import id.byremote.tv.ui.components.GroupCard
import id.byremote.tv.ui.components.HealthDot
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.ListRow
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction
import id.byremote.tv.ui.components.SectionLabel

// ---------- Wizard kode IR (FR-IR-003) ----------

/** Keadaan wizard untuk UI; dipetakan dari `CodeTrialWizard.State`. */
sealed interface IrWizardUi {
    data object NoEmitter : IrWizardUi
    data class PickBrand(val brands: List<String>) : IrWizardUi
    data class Testing(val index: Int, val total: Int, val testingVolume: Boolean) : IrWizardUi
    data object Found : IrWizardUi
    data object Exhausted : IrWizardUi
}

@Composable
fun IrWizardScreen(state: IrWizardUi, onBrand: (String) -> Unit, onSend: () -> Unit, onWorked: () -> Unit, onNext: () -> Unit, onFinish: () -> Unit, onBack: () -> Unit, onRestart: () -> Unit = {}, onAllBrands: () -> Unit = {}, step: Pair<Int, Int>? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    ScreenScaffold(stringResource(R.string.ir_title), onBack) {
        step?.let { Text(stringResource(R.string.step_of, it.first, it.second), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        when (state) {
            IrWizardUi.NoEmitter -> Hint(stringResource(R.string.ir_no_emitter), error = true)
            is IrWizardUi.PickBrand -> {
                // Merek yang tidak ada di daftar (mis. Polytron) tidak boleh buntu: tawarkan uji semua kode.
                PrimaryAction(stringResource(R.string.ir_all_brands), onAllBrands)
                Hint(stringResource(R.string.ir_all_brands_hint))
                OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.ir_search_hint)) })
                for (b in state.brands.filter { it.contains(query, ignoreCase = true) }) ListRow(b, onClick = { onBrand(b) })
            }
            is IrWizardUi.Testing -> {
                Text(stringResource(R.string.ir_testing, state.index + 1, state.total), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                androidx.compose.material3.LinearProgressIndicator(progress = { (state.index + 1f) / state.total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth(), gapSize = 0.dp, drawStopIndicator = {})
                Hint(stringResource(if (state.testingVolume) R.string.ir_hint_volume else R.string.ir_hint_power))
                PrimaryAction(stringResource(if (state.testingVolume) R.string.ir_send_volume else R.string.ir_send_power), onSend)
                SecondaryAction(stringResource(R.string.ir_works), onWorked, Modifier.fillMaxWidth())
                SecondaryAction(stringResource(R.string.ir_next), onNext, Modifier.fillMaxWidth())
            }
            IrWizardUi.Found -> { Hint(stringResource(R.string.ir_found)); PrimaryAction(stringResource(R.string.action_done), onFinish) }
            IrWizardUi.Exhausted -> {
                Hint(stringResource(R.string.ir_exhausted), error = true)
                PrimaryAction(stringResource(R.string.ir_other_brand), onRestart)
                SecondaryAction(stringResource(R.string.ir_skip), onBack, Modifier.fillMaxWidth())
            }
        }
    }
}

// ---------- Kesehatan koneksi (FR-HLT) ----------

@Composable
private fun healthTitle(i: HealthItem) = stringResource(
    when (i) {
        HealthItem.WIFI -> R.string.health_wifi; HealthItem.SAME_SUBNET -> R.string.health_subnet; HealthItem.DISCOVERY -> R.string.health_discovery
        HealthItem.NOTIFICATIONS -> R.string.health_notifications; HealthItem.BLUETOOTH_PERMISSION -> R.string.health_bt_permission
        HealthItem.MICROPHONE -> R.string.health_microphone; HealthItem.BLUETOOTH_ENABLED -> R.string.health_bt_enabled
        HealthItem.HID_PROFILE -> R.string.health_hid_profile; HealthItem.HID_CONFLICT -> R.string.health_hid_conflict
        HealthItem.IR_EMITTER -> R.string.health_ir; HealthItem.BATTERY_OPTIMIZATION -> R.string.health_battery
        HealthItem.POWER_SAVE -> R.string.health_power_save
    },
)

@Composable
private fun fixLabel(f: FixAction): String? = when (f) {
    FixAction.NONE -> null
    FixAction.OPEN_WIFI_SETTINGS -> stringResource(R.string.fix_open_wifi)
    FixAction.REQUEST_PERMISSION -> stringResource(R.string.disc_grant)
    FixAction.OPEN_BLUETOOTH_SETTINGS -> stringResource(R.string.fix_open_bluetooth)
    FixAction.OPEN_BATTERY_SETTINGS -> stringResource(R.string.fix_open_battery)
    FixAction.RUN_DISCOVERY -> stringResource(R.string.fix_run_discovery)
    FixAction.OPEN_APP_SETTINGS -> stringResource(R.string.fix_open_app_settings)
    FixAction.OPEN_POWER_SAVE_SETTINGS -> stringResource(R.string.fix_open_power_save)
}

@Composable
private fun statusText(s: HealthStatus) = stringResource(when (s) { HealthStatus.OK -> R.string.status_ok; HealthStatus.WARNING -> R.string.status_warning; HealthStatus.PROBLEM -> R.string.status_problem })

@Composable
fun HealthScreen(rows: List<HealthRow>, testResult: String?, testRunning: Boolean, onFix: (HealthRow) -> Unit, onTest: () -> Unit, onCopy: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.health_title), onBack) {
        val summary = HealthChecks.summarize(rows)
        // Ringkasan dulu (UXR-125): orang awam tahu keadaan keseluruhan tanpa membaca tiap baris.
        Text(
            if (summary.allGood) stringResource(R.string.health_all_ok) else buildList {
                if (summary.problems > 0) add(stringResource(R.string.health_problems, summary.problems))
                if (summary.warnings > 0) add(stringResource(R.string.health_warnings, summary.warnings))
            }.joinToString(" · "),
            style = MaterialTheme.typography.titleMedium, color = if (summary.problems > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        for (r in rows) {
            val title = healthTitle(r.item)
            val status = statusText(r.status)
            // Pesan wajib PRD §10 untuk subnet berbeda; detail dari model berbentuk "192.168.1.x / 10.0.0.x".
            val detail = if (r.item == HealthItem.SAME_SUBNET && r.status == HealthStatus.PROBLEM) r.detail?.split(" / ")?.takeIf { it.size == 2 }?.let { stringResource(R.string.err_subnet_different, it[0], it[1]) } else r.detail
            val stacked = r.fix.let { fixLabel(it) != null } && androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
            Row(Modifier.fillMaxWidth().semantics { stateDescription = status }, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp), verticalAlignment = if (stacked) androidx.compose.ui.Alignment.Top else androidx.compose.ui.Alignment.CenterVertically) {
                if (stacked) androidx.compose.foundation.layout.Box(Modifier.padding(top = Spacing.L.dp)) { HealthDot(r.status) } else HealthDot(r.status)
                ListRow(title, Modifier.weight(1f), subtitle = detail ?: status, trailing = fixLabel(r.fix)?.let { l -> { SecondaryAction(l, { onFix(r) }) } }, stackOnLargeFont = true)
            }
            Divider()
        }
        testResult?.let { Hint(it) }
        PrimaryAction(stringResource(R.string.health_test), onTest, enabled = !testRunning)
        if (testRunning) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth()) // uji koneksi berjalan
        TextButton(onCopy, Modifier.fillMaxWidth()) { Text(stringResource(R.string.health_copy), style = MaterialTheme.typography.labelLarge) }
    }
}

// ---------- Pengaturan (FR-SET) ----------

class ChannelSwitch(val type: ChannelType, val enabled: Boolean)

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null) {
    ListRow(title, subtitle = subtitle, onClick = { onChange(!checked) }, trailing = { Switch(checked, null) })
}

/** Pilihan 2-3 opsi sebagai tombol segmen M3 (status terpilih terbaca TalkBack). Pada font besar ditumpuk penuh lebar agar teks tidak terpotong. */
@Composable
internal fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp), modifier = Modifier.padding(vertical = Spacing.XS.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (options.size > 3) {
            // Lima opsi atau lebih tidak muat dalam satu baris tombol segmen ("Mouse/touchpad" dan "Gamepad" terpotong di layar nyata): ditumpuk penuh lebar.
            Column {
                for ((v, label) in options) Row(
                    Modifier.fillMaxWidth().heightIn(min = Sizes.MIN_TOUCH.dp).selectable(selected = v == selected, role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(v) },
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp),
                ) {
                    androidx.compose.material3.RadioButton(selected = v == selected, onClick = null)
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        } else if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f) {
            ButtonGroup(options.map { (v, label) ->
                { m: Modifier -> if (v == selected) PrimaryAction(label, { onSelect(v) }, m, capsule = false) else SecondaryAction(label, { onSelect(v) }, m) }
            })
        } else {
            val colors = androidx.compose.material3.SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary, activeContentColor = MaterialTheme.colorScheme.onPrimary, activeBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                inactiveContainerColor = MaterialTheme.colorScheme.surface, inactiveContentColor = MaterialTheme.colorScheme.onSurface, inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
            )
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().heightIn(min = Sizes.MIN_TOUCH.dp)) {
                options.forEachIndexed { i, (v, label) ->
                    SegmentedButton(
                        selected = v == selected, onClick = { onSelect(v) }, colors = colors,
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, options.size),
                        icon = {}, label = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) },
                    )
                }
            }
        }
    }
}

/** Nama tema untuk pemilih dan label aksesibilitas. */
@Composable
private fun themeName(m: ThemeMode): String = stringResource(when (m) {
    ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark
    ThemeMode.BLUE_LIGHT -> R.string.theme_blue_light; ThemeMode.BLUE_DARK -> R.string.theme_blue_dark; ThemeMode.CREAM -> R.string.theme_cream
    ThemeMode.EMERALD -> R.string.theme_emerald; ThemeMode.DUSK -> R.string.theme_dusk
})

/** Pemilih tema: kotak dua kolom dengan pratinjau warna (latar, permukaan, aksen). Dipilih = garis tebal beraksen + tanda centang. */
@Composable
private fun ThemePicker(title: String, selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    // Layar sempit (<380 dp) atau font besar: satu kolom, supaya nama tema tidak pecah di tengah kata atau terpotong.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 380 || density.fontScale >= 1.3f
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.S.dp), modifier = Modifier.padding(vertical = Spacing.XS.dp).selectableGroup()) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        // Kisi 2 kolom dengan chip vertikal (swatch di atas nama): delapan tema = empat baris, bukan delapan. Font sangat besar: satu kolom.
        val largeFont = density.fontScale >= 1.3f
        for (group in ThemeMode.entries.chunked(if (largeFont) 1 else 2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
                for (m in group) ThemeChip(m, themeName(m), m == selected, onSelect, Modifier.weight(1f), vertical = !largeFont)
                if (group.size == 1 && !largeFont) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ThemeChip(mode: ThemeMode, name: String, selected: Boolean, onSelect: (ThemeMode) -> Unit, modifier: Modifier, vertical: Boolean = false) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.MEDIUM.dp)
    val accent = MaterialTheme.colorScheme.primary
    val frame = modifier.heightIn(min = Sizes.MIN_TOUCH.dp).clip(shape)
        .border(if (selected) 2.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant, shape)
        .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = { onSelect(mode) })
        .padding(horizontal = Spacing.S.dp, vertical = Spacing.S.dp)
    if (vertical) {
        androidx.compose.foundation.layout.Column(frame, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
            ThemeSwatch(mode)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (selected) androidx.compose.material3.Icon(CheckIcon, null, tint = accent, modifier = Modifier.size(16.dp))
            }
        }
    } else {
        Row(frame, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            ThemeSwatch(mode)
            Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, modifier = Modifier.weight(1f))
            if (selected) androidx.compose.material3.Icon(CheckIcon, null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

/** Tiga lingkaran bertumpuk (latar, permukaan, aksen) dengan batas tipis agar warna terang tetap terlihat; Sistem = setengah terang, setengah gelap. */
@Composable
private fun ThemeSwatch(mode: ThemeMode) {
    val edge = MaterialTheme.colorScheme.outline
    androidx.compose.foundation.Canvas(Modifier.size(width = 44.dp, height = 24.dp)) {
        val r = size.height / 2f; val step = r * 0.95f
        fun dot(i: Int, c: androidx.compose.ui.graphics.Color) {
            val cx = r + step * i
            drawCircle(c, r - 0.5.dp.toPx(), androidx.compose.ui.geometry.Offset(cx, r))
            drawCircle(edge.copy(alpha = 0.6f), r - 0.5.dp.toPx(), androidx.compose.ui.geometry.Offset(cx, r), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
        if (mode == ThemeMode.SYSTEM) {
            val l = androidx.compose.ui.graphics.Color(Palette.LIGHT.background); val d = androidx.compose.ui.graphics.Color(Palette.DARK.background)
            dot(0, l)
            clipRect(left = r, top = 0f, right = r * 2f, bottom = size.height) { drawCircle(d, r - 0.5.dp.toPx(), androidx.compose.ui.geometry.Offset(r, r)) }
            dot(1, androidx.compose.ui.graphics.Color(Palette.LIGHT.surface)); dot(2, androidx.compose.ui.graphics.Color(Palette.DARK.surface))
        } else {
            val (bg, surface, primary) = Themes.preview(mode)
            dot(0, androidx.compose.ui.graphics.Color(bg)); dot(1, androidx.compose.ui.graphics.Color(surface)); dot(2, androidx.compose.ui.graphics.Color(primary))
        }
    }
}

@Composable
fun SettingsScreen(settings: Settings, channels: List<ChannelSwitch>, onChange: (Settings) -> Unit, onChannel: (ChannelType, Boolean) -> Unit, onForgetAll: () -> Unit, onAbout: () -> Unit, onLog: () -> Unit, onBack: () -> Unit, onDemo: (() -> Unit)? = null, onBluetoothSetup: (() -> Unit)? = null, onHidSupport: (() -> Unit)? = null,
    onTvList: (() -> Unit)? = null, onInputCenter: (() -> Unit)? = null, onAc: (() -> Unit)? = null, onSendFile: (() -> Unit)? = null, onShortcuts: (() -> Unit)? = null, onBluetoothSettings: (() -> Unit)? = null, onAdbLog: (() -> Unit)? = null) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.settings_title), onBack) {
        // Menu fitur: tiap fitur punya halaman sendiri (tidak lagi ditumpuk di panel Remote).
        if (onTvList != null || onInputCenter != null || onAc != null || onSendFile != null || onShortcuts != null || onAdbLog != null) {
            SectionLabel(stringResource(R.string.set_menu))
            GroupCard {
                onTvList?.let { androidx.compose.foundation.layout.Box(Modifier.staggerIn(0)) { NavRow(stringResource(R.string.picker_title), it, stringResource(R.string.set_menu_tvs_sub)) } }
                onInputCenter?.let { androidx.compose.foundation.layout.Box(Modifier.staggerIn(1)) { NavRow(stringResource(R.string.ic_title), it, stringResource(R.string.set_menu_input_sub)) } }
                onAc?.let { androidx.compose.foundation.layout.Box(Modifier.staggerIn(2)) { NavRow(stringResource(R.string.send_ac_open), it, stringResource(R.string.set_menu_ac_sub)) } }
                onSendFile?.let { androidx.compose.foundation.layout.Box(Modifier.staggerIn(3)) { NavRow(stringResource(R.string.send_file_open), it, stringResource(R.string.set_menu_file_sub)) } }
                onShortcuts?.let { androidx.compose.foundation.layout.Box(Modifier.staggerIn(4)) { NavRow(stringResource(R.string.shortcuts_edit), it, stringResource(R.string.set_menu_shortcuts_sub)) } }
                onAdbLog?.let { androidx.compose.foundation.layout.Box(Modifier.staggerIn(5)) { NavRow(stringResource(R.string.adb_title), it, stringResource(R.string.adb_menu_sub)) } }
            }
        }
        SectionLabel(stringResource(R.string.set_remote))
        GroupCard {
            ChoiceRow(stringResource(R.string.set_nav_default), listOf(NavMode.DPAD to stringResource(R.string.nav_dpad), NavMode.TOUCHPAD to stringResource(R.string.nav_touchpad)), settings.defaultNav) { onChange(settings.copy(defaultNav = it)) }
            SwitchRow(stringResource(R.string.set_physical_volume), settings.physicalVolumeKeys, { onChange(settings.copy(physicalVolumeKeys = it)) }, stringResource(R.string.set_physical_volume_sub))
            SwitchRow(stringResource(R.string.set_haptics), settings.haptics, { onChange(settings.copy(haptics = it)) })
            SwitchRow(stringResource(R.string.set_hold_repeat), settings.holdToRepeat, { onChange(settings.copy(holdToRepeat = it)) })
            SwitchRow(stringResource(R.string.set_enter_ok), settings.enterAsOk, { onChange(settings.copy(enterAsOk = it)) }, stringResource(R.string.set_enter_ok_sub))
            ChoiceRow(stringResource(R.string.set_touchpad_sensitivity), (1..3).map { it to it.toString() }, settings.touchpadSensitivity) { onChange(settings.copy(touchpadSensitivity = it)) }
        }
        SectionLabel(stringResource(R.string.set_quick))
        GroupCard { SwitchRow(stringResource(R.string.set_notification_actions), settings.notificationActions, { onChange(settings.copy(notificationActions = it)) }, stringResource(R.string.set_notification_actions_sub)) }
        SectionLabel(stringResource(R.string.set_display))
        GroupCard {
            ThemePicker(stringResource(R.string.set_theme), settings.theme) { onChange(settings.copy(theme = it)) }
            ChoiceRow(stringResource(R.string.set_button_size), listOf(ButtonSize.STANDARD to stringResource(R.string.size_standard), ButtonSize.LARGE to stringResource(R.string.size_large)), settings.buttonSize) { onChange(settings.copy(buttonSize = it)) }
            SwitchRow(stringResource(R.string.set_high_contrast), settings.highContrast, { onChange(settings.copy(highContrast = it)) })
        }
        SectionLabel(stringResource(R.string.set_channels))
        GroupCard { for (c in channels) SwitchRow(stringResource(if (c.type == ChannelType.VENDOR_LAN) R.string.chan_vendor else channelName(c.type)), c.enabled, { onChannel(c.type, it) }) }
        SectionLabel(stringResource(R.string.set_voice))
        GroupCard { SwitchRow(stringResource(R.string.set_voice_phone), settings.voicePhone, { onChange(settings.copy(voicePhone = it)) }, stringResource(R.string.set_voice_phone_sub)) }
        if (onBluetoothSettings != null) { SectionLabel(stringResource(R.string.set_bluetooth)); GroupCard { NavRow(stringResource(R.string.set_bluetooth), onBluetoothSettings, stringResource(R.string.set_menu_bt_sub)) } }
        SectionLabel(stringResource(R.string.set_diagnostics))
        GroupCard {
            SwitchRow(stringResource(R.string.set_verbose_log), settings.verboseLog, { onChange(settings.copy(verboseLog = it)) }, stringResource(R.string.set_verbose_log_sub))
            NavRow(stringResource(R.string.log_title), onLog)
            onDemo?.let { NavRow(stringResource(R.string.demo_panel), it) }
        }
        SectionLabel(stringResource(R.string.set_more))
        GroupCard { NavRow(stringResource(R.string.about_title), onAbout) }
        Spacer(Modifier.height(Spacing.XL.dp))
        SectionLabel(stringResource(R.string.set_data))
        DangerAction(stringResource(R.string.set_forget_all), { confirm = true }, Modifier.fillMaxWidth())
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.set_forget_all)) }, text = { Text(stringResource(R.string.set_forget_all_body)) },
        confirmButton = { TextButton({ confirm = false; onForgetAll() }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun BluetoothSettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onBluetoothSetup: (() -> Unit)?, onHidSupport: (() -> Unit)?, onBack: () -> Unit, onHidAlwaysOn: ((Boolean) -> Unit)? = null) {
    ScreenScaffold(stringResource(R.string.set_bluetooth), onBack) {
        SectionLabel(stringResource(R.string.set_bt_sec_pair))
        if (onBluetoothSetup != null) id.byremote.tv.ui.components.SecondaryAction(stringResource(R.string.set_bt_setup), onBluetoothSetup, Modifier.fillMaxWidth())
        if (onHidSupport != null) id.byremote.tv.ui.components.SecondaryAction(stringResource(R.string.hidsup_title), onHidSupport, Modifier.fillMaxWidth())
        SectionLabel(stringResource(R.string.set_bt_sec_device))
        GroupCard { ChoiceRow(stringResource(R.string.set_bt_subclass), listOf("REMOTE" to stringResource(R.string.bt_sub_remote), "ALL" to stringResource(R.string.bt_sub_all), "COMBO" to stringResource(R.string.bt_sub_combo), "KEYBOARD" to stringResource(R.string.bt_sub_keyboard), "UNCATEGORIZED" to stringResource(R.string.bt_sub_none), "GAMEPAD" to stringResource(R.string.bt_sub_gamepad), "TOUCHPAD" to stringResource(R.string.bt_sub_touchpad)), settings.btSubclass) { onChange(settings.copy(btSubclass = it)) } }
        id.byremote.tv.ui.components.LongHint(stringResource(R.string.set_bt_subclass_sub))
        if (settings.btSubclass == "GAMEPAD") Hint(stringResource(R.string.set_bt_gamepad_sub))
        GroupCard { ChoiceRow(stringResource(R.string.set_bt_transport), listOf("CLASSIC" to stringResource(R.string.bt_tr_classic), "BLE" to stringResource(R.string.bt_tr_ble)), settings.btTransport) { onChange(settings.copy(btTransport = it)) } }
        id.byremote.tv.ui.components.LongHint(stringResource(R.string.set_bt_transport_sub))
        // HID permanen: layanan latar dan iklan/pendaftaran HID tetap hidup walau aplikasi di latar; dimatikan di sini atau lewat tombol notifikasi.
        GroupCard { SwitchRow(stringResource(R.string.set_hid_always_on), settings.hidAlwaysOn, { onHidAlwaysOn?.invoke(it) ?: onChange(settings.copy(hidAlwaysOn = it)) }, stringResource(R.string.set_hid_always_on_sub)) }
        SectionLabel(stringResource(R.string.set_bt_sec_adv))
        GroupCard { SwitchRow(stringResource(R.string.set_bt_host), settings.btHostConnect, { onChange(settings.copy(btHostConnect = it)) }, stringResource(R.string.set_bt_host_sub)) }
        GroupCard { SwitchRow(stringResource(R.string.set_bt_compat), settings.btCompat, { onChange(settings.copy(btCompat = it)) }, stringResource(R.string.set_bt_compat_sub)) }
    }
}

fun channelName(t: ChannelType): Int = when (t) { ChannelType.REMOTE_V2, ChannelType.VENDOR_LAN -> R.string.chip_wifi; ChannelType.BT_HID -> R.string.chip_bluetooth; ChannelType.IR -> R.string.chip_ir }

// ---------- Tentang / Lisensi (FR-ONB-003) ----------

@Composable
fun AboutScreen(versionName: String, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.about_title), onBack) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp)) {
            AppLogo(72.dp)
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(R.string.about_version, versionName), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SectionLabel(stringResource(R.string.about_sec_privacy))
        GroupCard {
            ListRow(stringResource(R.string.about_privacy))
            ListRow(stringResource(R.string.about_disclaimer))
        }
        SectionLabel(stringResource(R.string.about_sec_license))
        GroupCard {
            ListRow(stringResource(R.string.about_license))
            ListRow(stringResource(R.string.about_tp_atvremote2))
            ListRow(stringResource(R.string.about_tp_louis49))
            ListRow(stringResource(R.string.about_tp_irdb))
            ListRow(stringResource(R.string.about_third_party))
        }
        SectionLabel(stringResource(R.string.about_sec_source))
        GroupCard { ListRow(stringResource(R.string.about_source)) }
    }
}

// ---------- Pemilih TV / Ruangan (FR-ROOM) ----------

class PickerTv(val id: Long, val name: String, val chips: List<ChannelType>, val subtitle: String?, val selected: Boolean, /** Jenis perangkat Bluetooth (ikon di daftar); null = bukan entri Bluetooth. */ val kind: id.byremote.tv.controller.ui.BtDeviceKind? = null)
class PickerRoom(val name: String, val tvs: List<PickerTv>)

@Composable
fun TvPickerScreen(rooms: List<PickerRoom>, onSelect: (Long) -> Unit, onAdd: () -> Unit, onRename: (Long, String) -> Unit, onForget: (Long) -> Unit, onBack: () -> Unit, onMoveTop: (Long) -> Unit = {}, onExport: (() -> Unit)? = null, onImport: (() -> Unit)? = null) {
    var rename by rememberSaveable { mutableStateOf<Long?>(null) }
    var newName by rememberSaveable { mutableStateOf("") }
    var forget by rememberSaveable { mutableStateOf<Long?>(null) }
    ScreenScaffold(stringResource(R.string.picker_title), onBack) {
        if (rooms.all { it.tvs.isEmpty() }) Hint(stringResource(R.string.picker_empty))
        var rowIdx = 0
        for (room in rooms) {
            SectionLabel(room.name)
            for (tv in room.tvs) ListRow(
                tv.name, Modifier.staggerIn(rowIdx++), subtitle = (tv.chips.map { stringResource(channelName(it)) }.distinct() + listOfNotNull(tv.subtitle)).joinToString(" · ").ifEmpty { null }, onClick = { onSelect(tv.id) },
                leading = tv.kind?.let { k -> { androidx.compose.material3.Icon(btKindIcon(k), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)) } },
                trailing = {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        var menu by remember { mutableStateOf(false) }
                        // Ganti nama dan Hapus TV dilipat dalam satu menu (UXR-126): baris tidak lagi berdesakan, "Hapus" tidak berdampingan dengan target lain.
                        androidx.compose.foundation.layout.Box {
                            androidx.compose.material3.IconButton({ menu = true }) { androidx.compose.material3.Icon(id.byremote.tv.ui.components.MoreIcon, stringResource(R.string.cd_more)) }
                            androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.action_move_top)) }, { menu = false; onMoveTop(tv.id) })
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.action_rename)) }, { menu = false; rename = tv.id; newName = tv.name })
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.action_forget), color = MaterialTheme.colorScheme.error) }, { menu = false; forget = tv.id })
                            }
                        }
                    }
                },
            )
        }
        PrimaryAction(stringResource(R.string.picker_add), onAdd)
        if (onExport != null || onImport != null) {
            id.byremote.tv.ui.components.LongHint(stringResource(R.string.tv_backup_hint))
            onExport?.let { SecondaryAction(stringResource(R.string.tv_export), it, Modifier.fillMaxWidth()) }
            onImport?.let { SecondaryAction(stringResource(R.string.tv_import), it, Modifier.fillMaxWidth()) }
        }
    }
    rename?.let { id ->
        AlertDialog(
            onDismissRequest = { rename = null }, title = { Text(stringResource(R.string.action_rename)) },
            text = { OutlinedTextField(newName, { newName = it }, singleLine = true) },
            confirmButton = { TextButton({ onRename(id, newName.trim()); rename = null }, enabled = newName.isNotBlank()) { Text(stringResource(R.string.action_done)) } },
            dismissButton = { TextButton({ rename = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    forget?.let { id ->
        // Entri Bluetooth: pemasangan juga tersimpan di perangkat penerima, jadi dialog mengajak melupakannya di sana.
        val isBluetooth = rooms.asSequence().flatMap { it.tvs }.firstOrNull { it.id == id }?.let { it.kind != null || ChannelType.BT_HID in it.chips } == true
        AlertDialog(
            onDismissRequest = { forget = null }, title = { Text(stringResource(R.string.action_forget)) }, text = { Text(stringResource(if (isBluetooth) R.string.forget_body_bluetooth else R.string.forget_body)) },
            confirmButton = { TextButton({ onForget(id); forget = null }) { Text(stringResource(R.string.action_forget), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ forget = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

// ---------- Cek dukungan Bluetooth HID ----------

private fun hidSupportTitle(v: id.byremote.tv.controller.HidSupportVerdict): Int = when (v) {
    id.byremote.tv.controller.HidSupportVerdict.SUPPORTED -> R.string.hidsup_t_supported
    id.byremote.tv.controller.HidSupportVerdict.NO_BLUETOOTH -> R.string.hidsup_t_no_bt
    id.byremote.tv.controller.HidSupportVerdict.API_TOO_OLD -> R.string.hidsup_t_old
    id.byremote.tv.controller.HidSupportVerdict.BLUETOOTH_OFF -> R.string.hidsup_t_off
    id.byremote.tv.controller.HidSupportVerdict.PERMISSION_MISSING -> R.string.hidsup_t_perm
    id.byremote.tv.controller.HidSupportVerdict.PROFILE_REFUSED -> R.string.hidsup_t_refused
    id.byremote.tv.controller.HidSupportVerdict.PROXY_TIMEOUT -> R.string.hidsup_t_proxy
    id.byremote.tv.controller.HidSupportVerdict.REGISTER_REJECTED -> R.string.hidsup_t_reg_rejected
    id.byremote.tv.controller.HidSupportVerdict.REGISTER_TIMEOUT -> R.string.hidsup_t_reg_timeout
    id.byremote.tv.controller.HidSupportVerdict.SESSION_BUSY -> R.string.hidsup_t_busy
}

private fun hidSupportDetail(v: id.byremote.tv.controller.HidSupportVerdict): Int = when (v) {
    id.byremote.tv.controller.HidSupportVerdict.SUPPORTED -> R.string.hidsup_d_supported
    id.byremote.tv.controller.HidSupportVerdict.NO_BLUETOOTH -> R.string.hidsup_d_no_bt
    id.byremote.tv.controller.HidSupportVerdict.API_TOO_OLD -> R.string.hidsup_d_old
    id.byremote.tv.controller.HidSupportVerdict.BLUETOOTH_OFF -> R.string.hidsup_d_off
    id.byremote.tv.controller.HidSupportVerdict.PERMISSION_MISSING -> R.string.hidsup_d_perm
    id.byremote.tv.controller.HidSupportVerdict.PROFILE_REFUSED -> R.string.hidsup_d_refused
    id.byremote.tv.controller.HidSupportVerdict.PROXY_TIMEOUT -> R.string.hidsup_d_proxy
    id.byremote.tv.controller.HidSupportVerdict.REGISTER_REJECTED -> R.string.hidsup_d_reg_rejected
    id.byremote.tv.controller.HidSupportVerdict.REGISTER_TIMEOUT -> R.string.hidsup_d_reg_timeout
    id.byremote.tv.controller.HidSupportVerdict.SESSION_BUSY -> R.string.hidsup_d_busy
}

@Composable
fun HidSupportScreen(
    ui: id.byremote.tv.controller.HidSupportUi, onCheck: () -> Unit, onGrant: () -> Unit, onOpenBluetooth: () -> Unit, onBack: () -> Unit,
    root: id.byremote.tv.ui.AppViewModel.RootUi? = null, onRootDiagnose: () -> Unit = {}, onRootEnable: () -> Unit = {}, onRootRestore: () -> Unit = {},
) {
    ScreenScaffold(stringResource(R.string.hidsup_title), onBack) {
        Hint(stringResource(R.string.hidsup_intro))
        Text(stringResource(R.string.hidsup_device, android.os.Build.MANUFACTURER, android.os.Build.MODEL, android.os.Build.VERSION.RELEASE, android.os.Build.VERSION.SDK_INT), style = MaterialTheme.typography.bodyMedium)
        when (ui) {
            id.byremote.tv.controller.HidSupportUi.Idle -> PrimaryAction(stringResource(R.string.hidsup_run), onCheck)
            id.byremote.tv.controller.HidSupportUi.Running -> {
                Text(stringResource(R.string.hidsup_running), style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            is id.byremote.tv.controller.HidSupportUi.Done -> {
                val v = ui.report.verdict
                val ok = v == id.byremote.tv.controller.HidSupportVerdict.SUPPORTED
                Text(stringResource(hidSupportTitle(v)), style = MaterialTheme.typography.titleMedium, color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                Hint(stringResource(hidSupportDetail(v)))
                if (ui.report.fromLiveSession) Hint(stringResource(R.string.hidsup_live))
                when (v) {
                    id.byremote.tv.controller.HidSupportVerdict.PERMISSION_MISSING -> SecondaryAction(stringResource(R.string.hidsup_grant), onGrant, Modifier.fillMaxWidth())
                    id.byremote.tv.controller.HidSupportVerdict.BLUETOOTH_OFF -> SecondaryAction(stringResource(R.string.fix_open_bluetooth), onOpenBluetooth, Modifier.fillMaxWidth())
                    else -> Unit
                }
                PrimaryAction(stringResource(R.string.hidsup_rerun), onCheck)
            }
        }
        // Mode root: hanya ada di build debug (root == null di rilis). Percobaan bagi HP yang profil HID Device-nya dimatikan pabrikan.
        if (root != null) {
            SectionLabel(stringResource(R.string.root_title))
            Hint(stringResource(R.string.root_hint))
            SecondaryAction(stringResource(R.string.root_diagnose), onRootDiagnose, Modifier.fillMaxWidth(), enabled = !root.busy)
            SecondaryAction(stringResource(R.string.root_enable), onRootEnable, Modifier.fillMaxWidth(), enabled = !root.busy)
            SecondaryAction(stringResource(R.string.root_restore), onRootRestore, Modifier.fillMaxWidth(), enabled = !root.busy)
            if (root.busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            for (l in root.lines) Text(l, style = MaterialTheme.typography.bodySmall, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        }
    }
}
