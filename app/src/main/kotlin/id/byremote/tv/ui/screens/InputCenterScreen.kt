package id.byremote.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.driver.bthid.ConsumerUsage
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidKeys
import id.byremote.tv.ui.components.ArrowDownIcon
import id.byremote.tv.ui.components.ArrowLeftIcon
import id.byremote.tv.ui.components.ArrowRightIcon
import id.byremote.tv.ui.components.ArrowUpIcon
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.KeyButton
import id.byremote.tv.ui.components.hcBorder
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Bagian-bagian Pusat Input; urutannya menjadi urutan tab. */
enum class InputTab { MOUSE, KEYBOARD, GAMEPAD, MEDIA }

/** Apa yang ada di deskriptor HID jenis perangkat [subclass]: dipakai untuk menonaktifkan tab yang tidak punya report-nya. */
object InputAvailability {
    fun has(tab: InputTab, subclass: String): Boolean = when (tab) {
        InputTab.MOUSE -> subclass != "GAMEPAD"
        InputTab.KEYBOARD -> subclass != "GAMEPAD" && subclass != "TOUCHPAD"
        InputTab.GAMEPAD -> subclass == "GAMEPAD" || subclass == "ALL"
        InputTab.MEDIA -> subclass != "TOUCHPAD"
    }
}

/**
 * Pusat Input: HP menjadi keyboard, mouse/touchpad, gamepad, dan tombol media untuk perangkat apa pun yang tersambung lewat Bluetooth HID
 * (laptop, TV, HP Android). Laporan HID dikirim langsung; tidak bergantung pada pemetaan tombol remote TV.
 */
@Composable
fun InputCenterScreen(state: RemoteUiState, settings: Settings, input: InputActions, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val connected = state.cap(Cap.MOUSE).enabled || state.cap(Cap.TEXT).enabled || state.cap(Cap.NAV).enabled && settings.btSubclass != "REMOTE"
    ScreenScaffold(stringResource(R.string.ic_title), onBack, scroll = false) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            InputTab.entries.forEachIndexed { i, t ->
                val label = stringResource(when (t) { InputTab.MOUSE -> R.string.ic_tab_mouse; InputTab.KEYBOARD -> R.string.ic_tab_keyboard; InputTab.GAMEPAD -> R.string.ic_tab_gamepad; InputTab.MEDIA -> R.string.ic_tab_media })
                KeyButton(if (i == tab) "● $label" else label, label, null, true, { tab = i }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics, labelStyle = MaterialTheme.typography.labelMedium)
            }
        }
        val current = InputTab.entries[tab]
        // Lewat Wi-Fi (Remote v2) hanya papan ketik yang tersedia: mouse, gamepad dan media butuh Bluetooth HID.
        val textCap = state.cap(Cap.TEXT)
        val wifi = textCap.enabled && textCap.via == id.byremote.tv.controller.ChannelType.REMOTE_V2
        val available = if (wifi) current == InputTab.KEYBOARD else InputAvailability.has(current, settings.btSubclass)
        if (!connected) Hint(stringResource(R.string.ic_need_connect))
        else if (wifi && !available) Hint(stringResource(R.string.ic_need_bt))
        else if (!available) Hint(stringResource(R.string.ic_not_in_type))
        val usable = connected && available
        Box(Modifier.fillMaxSize().padding(top = Spacing.S.dp)) {
            when (current) {
                InputTab.MOUSE -> MouseTab(settings, input, usable)
                InputTab.KEYBOARD -> KeyboardTab(settings, input, usable, wifi)
                InputTab.GAMEPAD -> GamepadTab(settings, input, usable)
                InputTab.MEDIA -> MediaTab(settings, input, usable)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ mouse

/** Gerak jari → satuan kursor/roda, dengan sisa pecahan disimpan agar gerak lambat tidak hilang. */
class PointerAccumulator(private val unit: Float) {
    private var rem = 0f
    fun add(v: Float): Int { rem += v; val steps = (rem / unit).toInt(); rem -= steps * unit; return steps }
    fun reset() { rem = 0f }
}

private val SENS = floatArrayOf(1f, 1.8f, 3f)
private const val TAP_MAX_MS = 250L
private const val DOUBLE_TAP_MS = 300L
private const val TAP_SLOP_DP = 10f
private const val SCROLL_STEP_DP = 18f

@Composable
private fun MouseTab(settings: Settings, input: InputActions, usable: Boolean) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    var locked by rememberSaveable { mutableStateOf(false) }
    val sens = SENS[(settings.touchpadSensitivity - 1).coerceIn(0, 2)]
    val hint = stringResource(R.string.ic_mouse_hint)
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    @Composable fun Pad(padMod: Modifier) {
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(id.byremote.tv.controller.ui.Radius.XL.dp)
        Box(
            padMod.background(MaterialTheme.colorScheme.surface, shape).hcBorder(shape)
                .semantics { contentDescription = hint }
                .pointerInput(usable, sens, locked) {
                    if (!usable) return@pointerInput
                    var lastTapEnd = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startMs = down.uptimeMillis
                        val dragMode = !locked && startMs - lastTapEnd in 1..DOUBLE_TAP_MS // ketuk lalu sentuh-geser = seret
                        if (dragMode) input.inputMouseButtons(1)
                        val motion = PointerMotion(sens); val wheel = PointerAccumulator(SCROLL_STEP_DP * density); val pan = PointerAccumulator(SCROLL_STEP_DP * density)
                        var maxPointers = 1; var travel = 0f; var endMs = startMs
                        do {
                            val event = awaitPointerEvent()
                            endMs = event.changes.maxOf { it.uptimeMillis }
                            val pressed = event.changes.filter { it.pressed }
                            maxPointers = maxOf(maxPointers, pressed.size)
                            if (pressed.size >= 2) {
                                // Dua jari: gulir ala "natural" (jari turun = isi turun = roda naik).
                                val dx = pressed.map { it.positionChange().x }.average().toFloat(); val dy = pressed.map { it.positionChange().y }.average().toFloat()
                                travel += abs(dx) + abs(dy)
                                val w = wheel.add(dy); val p = pan.add(-dx)
                                if (w != 0 || p != 0) input.inputScroll(w, p)
                            } else if (pressed.size == 1) {
                                val c = pressed[0].positionChange()
                                travel += abs(c.x) + abs(c.y)
                                val st = motion.move(c.x / density, c.y / density, pressed[0].uptimeMillis - pressed[0].previousUptimeMillis)
                                if (st.dx != 0 || st.dy != 0) input.inputMouseMove(st.dx, st.dy)
                            }
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                        val duration = endMs - startMs
                        if (dragMode) input.inputMouseButtons(if (locked) 1 else 0)
                        else if (duration <= TAP_MAX_MS && travel <= TAP_SLOP_DP * density) {
                            if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            input.inputMouseClick(when (maxPointers) { 1 -> 1; 2 -> 2; else -> 4 })
                            lastTapEnd = endMs
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.L.dp)) }
    }
    @Composable fun Buttons() {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val left = stringResource(R.string.pad_click_left); val mid = stringResource(R.string.ic_click_middle); val right = stringResource(R.string.pad_click_right)
            KeyButton(left, left, null, usable, { input.inputMouseClick(1) }, {}, Modifier.weight(1f), Sizes.KEY_HEIGHT.dp, settings.haptics)
            KeyButton(mid, mid, null, usable, { input.inputMouseClick(4) }, {}, Modifier.weight(1f), Sizes.KEY_HEIGHT.dp, settings.haptics)
            KeyButton(right, right, null, usable, { input.inputMouseClick(2) }, {}, Modifier.weight(1f), Sizes.KEY_HEIGHT.dp, settings.haptics)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val hold = stringResource(R.string.ic_hold_drag); val back = stringResource(R.string.ic_mouse_back); val fwd = stringResource(R.string.ic_mouse_forward)
            KeyButton(if (locked) "● $hold" else hold, hold, null, usable, { locked = !locked; input.inputMouseButtons(if (locked) 1 else 0) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
            KeyButton(back, back, null, usable, { input.inputMouseClick(8) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
            KeyButton(fwd, fwd, null, usable, { input.inputMouseClick(16) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val up = stringResource(R.string.ic_scroll_up); val down = stringResource(R.string.ic_scroll_down)
            KeyButton(null, up, ArrowUpIcon, usable, { input.inputScroll(1, 0) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
            KeyButton(null, down, ArrowDownIcon, usable, { input.inputScroll(-1, 0) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
            KeyButton(null, stringResource(R.string.ic_scroll_left), ArrowLeftIcon, usable, { input.inputScroll(0, -1) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
            KeyButton(null, stringResource(R.string.ic_scroll_right), ArrowRightIcon, usable, { input.inputScroll(0, 1) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, settings.haptics)
        }
    }
    if (landscape) {
        // Lanskap: touchpad di kiri, tombol di kanan, agar touchpad tidak tertekan jadi pita tipis.
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Pad(Modifier.weight(1.4f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) { Buttons() }
        }
    } else {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Pad(Modifier.weight(1f).fillMaxWidth())
            Buttons()
        }
    }
}

// ------------------------------------------------------------------------------------------------ keyboard

@Composable
private fun KeyboardTab(settings: Settings, input: InputActions, usable: Boolean, wifi: Boolean = false) {
    val modsOk = usable && !wifi // Remote v2 tidak membawa Ctrl/Alt/Shift/Win
    var ctrl by remember { mutableStateOf(false) }; var alt by remember { mutableStateOf(false) }
    var shift by remember { mutableStateOf(false) }; var gui by remember { mutableStateOf(false) }
    var buffer by remember { mutableStateOf("") }
    fun mod() = (if (ctrl) HidKeys.CTRL else 0) or (if (alt) HidKeys.ALT else 0) or (if (shift) HidKeys.SHIFT else 0) or (if (gui) HidKeys.GUI else 0)
    fun clearMods() { ctrl = false; alt = false; shift = false; gui = false }
    fun key(code: Int) { input.inputChord(mod(), listOf(code)); clearMods() }
    val h = settings.haptics
    @Composable fun K(label: String, code: Int, modifier: Modifier = Modifier) = KeyButton(label, label, null, usable, { key(code) }, {}, modifier, Sizes.MIN_TOUCH.dp, h, labelStyle = MaterialTheme.typography.labelMedium)
    @Composable fun Chord(label: String, mods: Int, code: Int, modifier: Modifier = Modifier) = KeyButton(label, label, null, modsOk, { input.inputChord(mods, if (code < 0) emptyList() else listOf(code)) }, {}, modifier, Sizes.MIN_TOUCH.dp, h, labelStyle = MaterialTheme.typography.labelMedium, monoCaps = false)
    @Composable fun Mod(label: String, on: Boolean, toggle: () -> Unit, modifier: Modifier = Modifier) = KeyButton(if (on) "● $label" else label, label, null, modsOk, toggle, {}, modifier, Sizes.MIN_TOUCH.dp, h, labelStyle = MaterialTheme.typography.labelMedium)
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val spacing = Arrangement.spacedBy(Spacing.S.dp)
    // Potret: satu kolom bergulir. Lanskap: dua kolom (ketik, pengubah, penyuntingan | panah, F1-F12, pintasan) supaya semua tombol terlihat tanpa menggulir jauh.
    if (!landscape) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = spacing) {
        OutlinedTextField(
            buffer,
            { new ->
                var p = 0
                while (p < buffer.length && p < new.length && buffer[p] == new[p]) p++
                repeat(buffer.length - p) { input.inputChord(0, listOf(HidKeys.BACKSPACE)) }
                if (new.length > p) { input.inputText(new.substring(p), mod()); clearMods() }
                buffer = new
            },
            Modifier.fillMaxWidth(), enabled = usable, label = { Text(stringResource(R.string.ic_type_here)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { input.inputChord(mod(), listOf(HidKeys.ENTER)); clearMods() }),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Mod("Ctrl", ctrl, { ctrl = !ctrl }, Modifier.weight(1f)); Mod("Alt", alt, { alt = !alt }, Modifier.weight(1f))
            Mod("Shift", shift, { shift = !shift }, Modifier.weight(1f)); Mod("Win", gui, { gui = !gui }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            K("Esc", HidKeys.ESC, Modifier.weight(1f)); K("Tab", HidKeys.TAB, Modifier.weight(1f)); K("Enter", HidKeys.ENTER, Modifier.weight(1f)); K("Bksp", HidKeys.BACKSPACE, Modifier.weight(1f)); K("Del", HidKeys.DELETE, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            K("Home", HidKeys.HOME, Modifier.weight(1f)); K("End", HidKeys.END, Modifier.weight(1f)); K("PgUp", HidKeys.PAGE_UP, Modifier.weight(1f)); K("PgDn", HidKeys.PAGE_DOWN, Modifier.weight(1f)); K("Ins", HidKeys.INSERT, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val l = stringResource(R.string.cd_left); val u = stringResource(R.string.cd_up); val d = stringResource(R.string.cd_down); val r = stringResource(R.string.cd_right)
            KeyButton(null, l, ArrowLeftIcon, usable, { key(HidKeys.LEFT) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
            KeyButton(null, u, ArrowUpIcon, usable, { key(HidKeys.UP) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
            KeyButton(null, d, ArrowDownIcon, usable, { key(HidKeys.DOWN) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
            KeyButton(null, r, ArrowRightIcon, usable, { key(HidKeys.RIGHT) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            for (n in 1..12) K("F$n", HidKeys.function(n), Modifier.size(width = 64.dp, height = Sizes.MIN_TOUCH.dp))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val w = Modifier.size(width = 104.dp, height = Sizes.MIN_TOUCH.dp)
            Chord(stringResource(R.string.ic_copy), HidKeys.CTRL, HidKeys.C, w); Chord(stringResource(R.string.ic_paste), HidKeys.CTRL, HidKeys.V, w)
            Chord(stringResource(R.string.ic_cut), HidKeys.CTRL, HidKeys.X, w); Chord(stringResource(R.string.ic_select_all), HidKeys.CTRL, HidKeys.A, w)
            Chord(stringResource(R.string.ic_undo), HidKeys.CTRL, HidKeys.Z, w); Chord(stringResource(R.string.ic_redo), HidKeys.CTRL, HidKeys.Y, w)
            Chord(stringResource(R.string.ic_find), HidKeys.CTRL, HidKeys.F, w); Chord(stringResource(R.string.ic_switch_window), HidKeys.ALT, HidKeys.TAB, w)
            Chord(stringResource(R.string.ic_show_desktop), HidKeys.GUI, HidKeys.D, w); Chord(stringResource(R.string.ic_win_key), HidKeys.GUI, -1, w)
            Chord(stringResource(R.string.ic_screenshot), 0, HidKeys.PRINT_SCREEN, w); Chord(stringResource(R.string.ic_close_window), HidKeys.ALT, HidKeys.function(4), w)
        }
    }
    } else {
    Row(Modifier.fillMaxSize(), horizontalArrangement = spacing) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = spacing) {
        OutlinedTextField(
            buffer,
            { new ->
                var p = 0
                while (p < buffer.length && p < new.length && buffer[p] == new[p]) p++
                repeat(buffer.length - p) { input.inputChord(0, listOf(HidKeys.BACKSPACE)) }
                if (new.length > p) { input.inputText(new.substring(p), mod()); clearMods() }
                buffer = new
            },
            Modifier.fillMaxWidth(), enabled = usable, label = { Text(stringResource(R.string.ic_type_here)) },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { input.inputChord(mod(), listOf(HidKeys.ENTER)); clearMods() }),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Mod("Ctrl", ctrl, { ctrl = !ctrl }, Modifier.weight(1f)); Mod("Alt", alt, { alt = !alt }, Modifier.weight(1f))
            Mod("Shift", shift, { shift = !shift }, Modifier.weight(1f)); Mod("Win", gui, { gui = !gui }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            K("Esc", HidKeys.ESC, Modifier.weight(1f)); K("Tab", HidKeys.TAB, Modifier.weight(1f)); K("Enter", HidKeys.ENTER, Modifier.weight(1f)); K("Bksp", HidKeys.BACKSPACE, Modifier.weight(1f)); K("Del", HidKeys.DELETE, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            K("Home", HidKeys.HOME, Modifier.weight(1f)); K("End", HidKeys.END, Modifier.weight(1f)); K("PgUp", HidKeys.PAGE_UP, Modifier.weight(1f)); K("PgDn", HidKeys.PAGE_DOWN, Modifier.weight(1f)); K("Ins", HidKeys.INSERT, Modifier.weight(1f))
        }

        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = spacing) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val l = stringResource(R.string.cd_left); val u = stringResource(R.string.cd_up); val d = stringResource(R.string.cd_down); val r = stringResource(R.string.cd_right)
            KeyButton(null, l, ArrowLeftIcon, usable, { key(HidKeys.LEFT) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
            KeyButton(null, u, ArrowUpIcon, usable, { key(HidKeys.UP) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
            KeyButton(null, d, ArrowDownIcon, usable, { key(HidKeys.DOWN) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
            KeyButton(null, r, ArrowRightIcon, usable, { key(HidKeys.RIGHT) }, {}, Modifier.weight(1f), Sizes.MIN_TOUCH.dp, h)
        }
        for (r in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            for (n in (r * 6 + 1)..(r * 6 + 6)) K("F$n", HidKeys.function(n), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            val w = Modifier.size(width = 104.dp, height = Sizes.MIN_TOUCH.dp)
            Chord(stringResource(R.string.ic_copy), HidKeys.CTRL, HidKeys.C, w); Chord(stringResource(R.string.ic_paste), HidKeys.CTRL, HidKeys.V, w)
            Chord(stringResource(R.string.ic_cut), HidKeys.CTRL, HidKeys.X, w); Chord(stringResource(R.string.ic_select_all), HidKeys.CTRL, HidKeys.A, w)
            Chord(stringResource(R.string.ic_undo), HidKeys.CTRL, HidKeys.Z, w); Chord(stringResource(R.string.ic_redo), HidKeys.CTRL, HidKeys.Y, w)
            Chord(stringResource(R.string.ic_find), HidKeys.CTRL, HidKeys.F, w); Chord(stringResource(R.string.ic_switch_window), HidKeys.ALT, HidKeys.TAB, w)
            Chord(stringResource(R.string.ic_show_desktop), HidKeys.GUI, HidKeys.D, w); Chord(stringResource(R.string.ic_win_key), HidKeys.GUI, -1, w)
            Chord(stringResource(R.string.ic_screenshot), 0, HidKeys.PRINT_SCREEN, w); Chord(stringResource(R.string.ic_close_window), HidKeys.ALT, HidKeys.function(4), w)
        }
        }
    }
    }
}

// ------------------------------------------------------------------------------------------------ gamepad

/** Nomor bit tombol pada report gamepad (urutan Linux BTN_GAMEPAD, lihat HidDescriptors). */
object PadButton {
    const val A = 1 shl 0; const val B = 1 shl 1; const val X = 1 shl 3; const val Y = 1 shl 4
    const val L1 = 1 shl 6; const val R1 = 1 shl 7; const val L2 = 1 shl 8; const val R2 = 1 shl 9
    const val SELECT = 1 shl 10; const val START = 1 shl 11; const val MODE = 1 shl 12; const val L3 = 1 shl 13; const val R3 = 1 shl 14

    /** Arah (bit 1 atas, 2 kanan, 4 bawah, 8 kiri) → nilai hat 0..7, atau netral. */
    fun hat(dirs: Int): Int = when (dirs) {
        1 -> HidDescriptors.HAT_UP; 3 -> 1; 2 -> HidDescriptors.HAT_RIGHT; 6 -> 3; 4 -> HidDescriptors.HAT_DOWN; 12 -> 5; 8 -> HidDescriptors.HAT_LEFT; 9 -> 7
        else -> HidDescriptors.HAT_NEUTRAL
    }
}

@Composable
private fun GamepadTab(settings: Settings, input: InputActions, usable: Boolean) {
    val state = remember { PadState() }
    fun push() = input.inputGamepad(state.buttons, PadButton.hat(state.dirs), state.lx, state.ly, state.rx, state.ry)
    fun button(mask: Int): (Boolean) -> Unit = { down -> state.buttons = if (down) state.buttons or mask else state.buttons and mask.inv(); push() }
    fun dir(bit: Int): (Boolean) -> Unit = { down -> state.dirs = if (down) state.dirs or bit else state.dirs and bit.inv(); push() }
    val h = settings.haptics
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.M.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            HoldKey("L2", usable, h, button(PadButton.L2), Modifier.weight(1f)); HoldKey("L1", usable, h, button(PadButton.L1), Modifier.weight(1f))
            HoldKey("Sel", usable, h, button(PadButton.SELECT), Modifier.weight(1f)); HoldKey("Start", usable, h, button(PadButton.START), Modifier.weight(1f))
            HoldKey("R1", usable, h, button(PadButton.R1), Modifier.weight(1f)); HoldKey("R2", usable, h, button(PadButton.R2), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
                HoldKey(null, usable, h, dir(1), Modifier.size(64.dp), ArrowUpIcon, stringResource(R.string.cd_up))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
                    HoldKey(null, usable, h, dir(8), Modifier.size(64.dp), ArrowLeftIcon, stringResource(R.string.cd_left))
                    HoldKey(null, usable, h, dir(2), Modifier.size(64.dp), ArrowRightIcon, stringResource(R.string.cd_right))
                }
                HoldKey(null, usable, h, dir(4), Modifier.size(64.dp), ArrowDownIcon, stringResource(R.string.cd_down))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
                HoldKey("Y", usable, h, button(PadButton.Y), Modifier.size(64.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XL.dp)) {
                    HoldKey("X", usable, h, button(PadButton.X), Modifier.size(64.dp)); HoldKey("B", usable, h, button(PadButton.B), Modifier.size(64.dp))
                }
                HoldKey("A", usable, h, button(PadButton.A), Modifier.size(64.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Stick(stringResource(R.string.ic_pad_left_stick), usable) { x, y -> state.lx = x; state.ly = y; push() }
            Stick(stringResource(R.string.ic_pad_right_stick), usable) { x, y -> state.rx = x; state.ry = y; push() }
        }
    }
}

private class PadState { var buttons = 0; var dirs = 0; var lx = 0; var ly = 0; var rx = 0; var ry = 0 }

/** Tombol yang ditahan selama disentuh (berbeda dengan ketukan): tombol gamepad harus terlihat "tertekan" oleh permainan. */
@Composable
private fun HoldKey(label: String?, enabled: Boolean, haptics: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, description: String = label.orEmpty()) {
    val haptic = LocalHapticFeedback.current
    var down by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.background(if (down) colors.primary else colors.surfaceVariant, CircleShape).hcBorder(CircleShape)
            .semantics { contentDescription = description; role = Role.Button }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onPress = {
                    down = true; if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm); onChange(true)
                    try { tryAwaitRelease() } finally { down = false; onChange(false) }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (down) colors.onPrimary else if (enabled) colors.onSurfaceVariant else colors.outline
        if (icon != null) androidx.compose.material3.Icon(icon, null, tint = tint) else Text(label.orEmpty(), color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

/** Stik analog: seret di dalam lingkaran; lepas = kembali ke tengah (0, 0). Nilai -127..127. */
@Composable
private fun Stick(description: String, enabled: Boolean, onChange: (Int, Int) -> Unit) {
    val size = 132.dp; val knob = 56.dp
    val density = LocalDensity.current.density
    val radiusPx = (size.value - knob.value) / 2f * density
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val colors = MaterialTheme.colorScheme
    fun update(raw: androidx.compose.ui.geometry.Offset) {
        val len = hypot(raw.x, raw.y)
        offset = if (len > radiusPx && len > 0f) raw * (radiusPx / len) else raw
        onChange((offset.x / radiusPx * 127f).roundToInt().coerceIn(-127, 127), (offset.y / radiusPx * 127f).roundToInt().coerceIn(-127, 127))
    }
    Box(
        Modifier.size(size).background(colors.surface, CircleShape).hcBorder(CircleShape).semantics { contentDescription = description; role = Role.Button }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var origin = androidx.compose.ui.geometry.Offset.Zero
                detectDragGestures(
                    onDragStart = { origin = it - androidx.compose.ui.geometry.Offset(this.size.width / 2f, this.size.height / 2f); update(origin) },
                    onDrag = { change, drag -> change.consume(); origin += drag; update(origin) },
                    onDragEnd = { offset = androidx.compose.ui.geometry.Offset.Zero; onChange(0, 0) },
                    onDragCancel = { offset = androidx.compose.ui.geometry.Offset.Zero; onChange(0, 0) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }.size(knob).background(if (enabled) colors.primary else colors.outline, CircleShape))
    }
}

// ------------------------------------------------------------------------------------------------ media

@Composable
private fun MediaTab(settings: Settings, input: InputActions, usable: Boolean) {
    val items = listOf(
        R.string.ic_m_play to ConsumerUsage.PLAY_PAUSE, R.string.ic_m_prev to ConsumerUsage.PREVIOUS, R.string.ic_m_next to ConsumerUsage.NEXT,
        R.string.ic_m_stop to ConsumerUsage.STOP, R.string.ic_m_rew to ConsumerUsage.REWIND, R.string.ic_m_ff to ConsumerUsage.FAST_FORWARD,
        R.string.ic_m_vol_down to ConsumerUsage.VOLUME_DOWN, R.string.ic_m_vol_up to ConsumerUsage.VOLUME_UP, R.string.ic_m_mute to ConsumerUsage.MUTE,
        R.string.ic_m_bright_down to ConsumerUsage.BRIGHTNESS_DOWN, R.string.ic_m_bright_up to ConsumerUsage.BRIGHTNESS_UP, R.string.ic_m_power to ConsumerUsage.POWER,
        R.string.ic_m_home to ConsumerUsage.HOME, R.string.ic_m_back to ConsumerUsage.BACK, R.string.ic_m_menu to ConsumerUsage.MENU,
        R.string.ic_m_browser to ConsumerUsage.BROWSER, R.string.ic_m_search to ConsumerUsage.SEARCH, R.string.ic_m_refresh to ConsumerUsage.REFRESH,
        R.string.ic_m_calc to ConsumerUsage.CALCULATOR,
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
        val per = if (androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) 6 else 3
        for (row in items.chunked(per)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            for ((res, usage) in row) { val l = stringResource(res); KeyButton(l, l, null, usable, { input.inputConsumer(usage) }, {}, Modifier.weight(1f), Sizes.KEY_HEIGHT.dp, settings.haptics, labelStyle = MaterialTheme.typography.labelMedium, monoCaps = false) }
            repeat(per - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}
