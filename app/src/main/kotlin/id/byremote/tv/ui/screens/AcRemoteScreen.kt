package id.byremote.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.ui.components.Hint
import id.byremote.tv.ui.components.PrimaryAction
import id.byremote.tv.ui.components.SecondaryAction

enum class AcPhase { BRANDS, SCAN, CONTROL, NO_EMITTER }

/** Keadaan layar Remote AC (IR): pilih merek → cari kode yang cocok (pindai otomatis) → papan kontrol mode/kipas/suhu. */
data class AcUi(
    val phase: AcPhase = AcPhase.BRANDS,
    val brands: List<Pair<String, Int>> = emptyList(),
    val scanTotal: Int = 0, val scanIndex: Int = 0, val scanLabel: String = "", val scanning: Boolean = false,
    val modelLabel: String = "", val modes: List<String> = emptyList(), val mode: String = "", val fans: List<String> = emptyList(), val fan: String = "",
    val temp: Int? = null, val tempUnit: String = "°C", val canTemp: Boolean = false,
)

class AcActions(
    val onPickBrand: (String?) -> Unit = {}, val onToggleScan: () -> Unit = {}, val onSendTrial: () -> Unit = {}, val onStep: (Int) -> Unit = {},
    val onWorked: () -> Unit = {}, val onBrands: () -> Unit = {}, val onMode: (String) -> Unit = {}, val onFan: (String) -> Unit = {},
    val onTemp: (Boolean) -> Unit = {}, val onSendState: () -> Unit = {}, val onOff: () -> Unit = {}, val onReset: () -> Unit = {},
)

@Composable
private fun modeLabel(m: String) = stringResource(when (m) { "cool" -> R.string.ac_mode_cool; "heat" -> R.string.ac_mode_heat; "dry" -> R.string.ac_mode_dry; "fan_only" -> R.string.ac_mode_fan; "auto" -> R.string.ac_mode_auto; else -> R.string.ac_mode_other })
@Composable
private fun fanLabel(f: String) = stringResource(when (f) { "auto" -> R.string.ac_fan_auto; "low" -> R.string.ac_fan_low; "mid", "medium" -> R.string.ac_fan_mid; "high" -> R.string.ac_fan_high; "turbo" -> R.string.ac_fan_turbo; else -> R.string.ac_fan_other })

@Composable
fun AcRemoteScreen(ui: AcUi, a: AcActions, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.ac_title), onBack) {
        when (ui.phase) {
            AcPhase.NO_EMITTER -> Hint(stringResource(R.string.ac_no_emitter), error = true)
            AcPhase.BRANDS -> Brands(ui, a)
            AcPhase.SCAN -> Scan(ui, a)
            AcPhase.CONTROL -> Control(ui, a)
        }
    }
}

@Composable
private fun Brands(ui: AcUi, a: AcActions) {
    id.byremote.tv.ui.components.LongHint(stringResource(R.string.ac_brands_hint))
    PrimaryAction(stringResource(R.string.ac_all_brands), { a.onPickBrand(null) }, Modifier.fillMaxWidth())
    for (row in ui.brands.chunked(2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((b, n) in row) SecondaryAction("$b ($n)", { a.onPickBrand(b) }, Modifier.weight(1f))
        if (row.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun Scan(ui: AcUi, a: AcActions) {
    if (ui.scanTotal == 0) { Hint(stringResource(R.string.ac_empty), error = true); SecondaryAction(stringResource(R.string.ac_back_brands), a.onBrands, Modifier.fillMaxWidth()); return }
    id.byremote.tv.ui.components.LongHint(stringResource(R.string.ac_scan_hint), collapsedLines = 3)
    Text(stringResource(R.string.ac_trial_progress, ui.scanIndex + 1, ui.scanTotal, ui.scanLabel), style = MaterialTheme.typography.bodyLarge)
    androidx.compose.material3.LinearProgressIndicator(progress = { (ui.scanIndex + 1).toFloat() / ui.scanTotal.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
    PrimaryAction(stringResource(if (ui.scanning) R.string.ac_scan_stop else R.string.ac_scan_start), a.onToggleScan, Modifier.fillMaxWidth())
    if (!ui.scanning) {
        SecondaryAction(stringResource(R.string.ac_send_trial), a.onSendTrial, Modifier.fillMaxWidth())
        val prev = stringResource(R.string.ac_prev)
        val next = stringResource(R.string.ac_next)
        id.byremote.tv.ui.components.ButtonGroup(listOf(
            { m: Modifier -> SecondaryAction(prev, { a.onStep(-1) }, m) },
            { m: Modifier -> SecondaryAction(next, { a.onStep(1) }, m) },
        ))
        PrimaryAction(stringResource(R.string.ac_worked), a.onWorked, Modifier.fillMaxWidth())
        SecondaryAction(stringResource(R.string.ac_back_brands), a.onBrands, Modifier.fillMaxWidth())
    } else Hint(stringResource(R.string.ac_scan_running))
}

@Composable
private fun Control(ui: AcUi, a: AcActions) {
    Text(ui.modelLabel, style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryAction("−", { a.onTemp(false) }, Modifier.weight(1f), enabled = ui.canTemp)
        Text(if (ui.temp != null) "${ui.temp}${ui.tempUnit}" else "—", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, modifier = Modifier.weight(2f))
        SecondaryAction("+", { a.onTemp(true) }, Modifier.weight(1f), enabled = ui.canTemp)
    }
    Text(stringResource(R.string.ac_mode), style = MaterialTheme.typography.labelLarge)
    Choices(ui.modes, ui.mode, { modeLabel(it) }, a.onMode)
    Text(stringResource(R.string.ac_fan), style = MaterialTheme.typography.labelLarge)
    Choices(ui.fans, ui.fan, { fanLabel(it) }, a.onFan)
    val on = stringResource(R.string.ac_power_on)
    val off = stringResource(R.string.ac_power_off)
    id.byremote.tv.ui.components.ButtonGroup(listOf(
        { m: Modifier -> PrimaryAction(on, a.onSendState, m) },
        { m: Modifier -> SecondaryAction(off, a.onOff, m) },
    ))
    Hint(stringResource(R.string.ac_control_hint))
    SecondaryAction(stringResource(R.string.ac_reset), a.onReset, Modifier.fillMaxWidth())
}

@Composable
private fun Choices(items: List<String>, selected: String, label: @Composable (String) -> String, onPick: (String) -> Unit) {
    // Empat pilihan atau font besar: dua kolom (tanpa satu tombol yatim dan tanpa kata patah seperti "Otoma-tis").
    val columns = if (items.size == 4 || items.size == 2 || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f) 2 else 3
    for (row in items.chunked(columns)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (it in row) {
            val text = label(it)
            if (it == selected) PrimaryAction(text, { onPick(it) }, Modifier.weight(1f)) else SecondaryAction(text, { onPick(it) }, Modifier.weight(1f))
        }
        repeat(columns - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
    }
}
