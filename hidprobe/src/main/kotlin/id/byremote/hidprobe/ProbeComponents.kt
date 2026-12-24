package id.byremote.hidprobe

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing

/** Kartu tonal tanpa garis tepi, sama dengan GroupCard di Byremote. */
@Composable
internal fun ProbeCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(Spacing.L.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.S.dp), content = content,
    )
}

/** LED status bercahaya, penanda khas Byremote. Warna selalu didampingi teks. */
@Composable
internal fun Led(color: Color) {
    Box(Modifier.size(14.dp).drawBehind {
        drawCircle(color.copy(alpha = 0.22f), radius = size.minDimension / 2f)
        drawCircle(color, radius = size.minDimension * 0.32f)
    })
}

internal enum class Tone { PRIMARY, TONAL, DANGER }

/** Tombol ≥48 dp: utama (kapsul tinta), tonal, atau destruktif; di dalam kartu nada tonalnya memakai warna latar. */
@Composable
internal fun ProbeButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, tone: Tone = Tone.TONAL, enabled: Boolean = true,
    /** Tombol di luar kartu: nada tonal memakai warna kartu supaya tetap terlihat sebagai tombol. */
    onBackground: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val container = when (tone) { Tone.PRIMARY -> c.primary; Tone.TONAL -> if (onBackground) c.surface else c.background; Tone.DANGER -> c.error.copy(alpha = 0.14f) }
    val content = when (tone) { Tone.PRIMARY -> c.onPrimary; Tone.TONAL -> c.onSurface; Tone.DANGER -> c.error }
    Button(
        onClick, modifier.heightIn(min = Sizes.MIN_TOUCH.dp), enabled = enabled,
        shape = if (tone == Tone.PRIMARY) CircleShape else MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content,
            disabledContainerColor = c.background.copy(alpha = 0.55f), disabledContentColor = c.onSurfaceVariant.copy(alpha = 0.7f)),
        contentPadding = PaddingValues(horizontal = Spacing.L.dp, vertical = Spacing.S.dp),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

/** Pemilih tab tersegmen; label mengecil, tidak pernah patah per huruf. */
@Composable
internal fun SegmentedTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(c.surface).padding(Spacing.XS.dp).selectableGroup()) {
        tabs.forEachIndexed { i, name ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = Sizes.MIN_TOUCH.dp).clip(CircleShape).background(if (on) c.primary else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) }.padding(horizontal = Spacing.XS.dp),
                contentAlignment = Alignment.Center,
            ) {
                val style = MaterialTheme.typography.labelLarge
                Text(name, color = if (on) c.onPrimary else c.onSurface, style = style, maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp))
            }
        }
    }
}

/** Saklar yang seluruh barisnya dapat diketuk. */
@Composable
internal fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.MIN_TOUCH.dp).clip(MaterialTheme.shapes.small).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp),
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked, null)
    }
}

/** Petunjuk panjang: diringkas satu baris agar aksi dan hasil tetap di atas; ketuk kartu untuk membaca utuh. */
@Composable
internal fun GuideCard(title: String, text: String) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClickLabel = if (open) "Ringkas" else "Selengkapnya") { open = !open }
            .heightIn(min = Sizes.MIN_TOUCH.dp).padding(horizontal = Spacing.L.dp, vertical = Spacing.M.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(if (open) "Ringkas" else "Selengkapnya", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (open) Int.MAX_VALUE else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)

/** Lencana kecil (tidak dapat diketuk). [strong] = terisi warna utama. */
@Composable
internal fun Badge(text: String, strong: Boolean) {
    val c = MaterialTheme.colorScheme
    Text(text, Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.FULL.dp)).background(if (strong) c.primary else c.background)
        .padding(horizontal = Spacing.M.dp, vertical = Spacing.XS.dp + 2.dp),
        style = MaterialTheme.typography.labelMedium, color = if (strong) c.onPrimary else c.onSurfaceVariant)
}

@Composable
internal fun Mono(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, modifier, color = color, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
