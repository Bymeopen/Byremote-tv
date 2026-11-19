package id.byremote.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import id.byremote.tv.R
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.ChipKind
import id.byremote.tv.controller.ui.HealthStatus
import id.byremote.tv.controller.ui.Motion
import id.byremote.tv.controller.ui.PowerHoldModel
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.theme.LocalStatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Opasitas kontrol nonaktif (≈38%, PRD/riset): masih dapat diketuk untuk menampilkan alasan. */
const val DISABLED_ALPHA = 0.38f

/**
 * Tombol remote. Bila [enabled] false tetap dapat diketuk: yang terjadi adalah [onDisabledTap] (menampilkan alasan),
 * bukan diam-diam tidak berfungsi. Tinggi minimum mengikuti target sentuh 48 dp.
 */
@Composable
fun KeyButton(
    label: String?,
    description: String,
    icon: ImageVector?,
    enabled: Boolean,
    onClick: () -> Unit,
    onDisabledTap: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Sizes.KEY_HEIGHT.dp,
    haptics: Boolean = true,
    onHoldStart: (() -> Unit)? = null,
    onHoldEnd: (() -> Unit)? = null,
    /** Aksi untuk layanan aksesibilitas bila berbeda dari [onClick] (mis. tombol tahan-bicara: TalkBack tidak bisa menahan, jadi ketuk = mulai/berhenti). */
    a11yOnClick: (() -> Unit)? = null,
    /** Ikon di atas label (baris tombol sistem dan tab panel, mengikuti contoh desain). */
    stacked: Boolean = false,
    labelStyle: androidx.compose.ui.text.TextStyle? = null,
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp)
    // Umpan balik sentuh: skala pegas + warna menuju aksen. Hanya transformasi gambar, tata letak tidak bergeser.
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && enabled) Motion.PRESS_SCALE else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "keyScale")
    val base = MaterialTheme.colorScheme.primaryContainer
    val fill by animateColorAsState(if (pressed && enabled) lerp(base, MaterialTheme.colorScheme.primary, 0.30f) else base, tween(Motion.SHORT_MS), label = "keyFill")
    Box(
        modifier = modifier
            .heightIn(min = maxOf(height, Sizes.MIN_TOUCH.dp))
            .sizeIn(minWidth = Sizes.MIN_TOUCH.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .background(fill, shape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                // Aksi semantik: TalkBack/switch access mengaktifkan lewat sini (gesture kustom di bawah tidak terlihat oleh layanan aksesibilitas).
                onClick(label = description) { if (enabled) (a11yOnClick ?: onClick)() else onDisabledTap(); true }
                if (!enabled) disabled()
            }
            .pointerInput(enabled, onHoldStart, onHoldEnd) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    try {
                        if (!enabled) {
                            if (waitForUpOrCancellation() != null) onDisabledTap()
                        } else {
                            onHoldStart?.invoke()
                            val up = waitForUpOrCancellation()
                            onHoldEnd?.invoke()
                            if (up != null) {
                                if (haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onClick()
                            }
                        }
                    } finally { pressed = false }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val textStyle = labelStyle ?: MaterialTheme.typography.labelLarge
        if (stacked) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp), modifier = Modifier.padding(horizontal = Spacing.S.dp, vertical = Spacing.XS.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
            if (label != null) Text(label, color = MaterialTheme.colorScheme.onPrimaryContainer, style = textStyle, maxLines = 1)
        } else Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = Spacing.M.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
            if (label != null) Text(label, color = MaterialTheme.colorScheme.onPrimaryContainer, style = textStyle)
        }
    }
}

/** Power: harus ditahan 0,5 detik (ADR 0006); progres terlihat; TalkBack punya aksi kustom "kirim" (tanpa menahan). */
@Composable
fun PowerHoldButton(
    description: String,
    sendActionLabel: String,
    enabled: Boolean,
    onFire: () -> Unit,
    onDisabledTap: () -> Unit,
    onShortTap: () -> Unit,
    modifier: Modifier = Modifier,
    clock: () -> Long = System::currentTimeMillis,
) {
    val model = remember { PowerHoldModel() }
    var progress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var pressedNow by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(if (pressedNow) Motion.PRESS_SCALE else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "powerScale")
    val shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp)
    val fill = MaterialTheme.colorScheme.error.copy(alpha = 0.28f)
    Column(modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)) {
        Box(
            Modifier
                .sizeIn(minWidth = Sizes.MIN_TOUCH.dp, minHeight = Sizes.MIN_TOUCH.dp)
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .clip(shape)
                .background(MaterialTheme.colorScheme.primaryContainer, shape)
                .drawBehind { if (progress > 0f) drawRect(fill, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * (1f - progress)), size = androidx.compose.ui.geometry.Size(size.width, size.height * progress)) }
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    role = Role.Button
                    // Pengguna TalkBack tidak bisa "menahan": aktivasi semantik langsung mengirim.
                    onClick(label = sendActionLabel) { if (enabled) onFire() else onDisabledTap(); true }
                    customActions = listOf(CustomAccessibilityAction(sendActionLabel) { if (enabled) onFire() else onDisabledTap(); true })
                    if (!enabled) disabled()
                }
                .pointerInput(enabled) {
                    awaitEachGesture {
                        awaitFirstDown()
                        if (!enabled) { if (waitForUpOrCancellation() != null) onDisabledTap(); return@awaitEachGesture }
                        model.press(clock()); pressedNow = true; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) // umpan balik awal: tahan sedang dihitung
                        // Loop indikator + pemicu dijalankan langsung dari gestur (bukan lewat state/recompose) agar deterministik.
                        val ticker = scope.launch {
                            while (true) {
                                progress = model.progress(clock())
                                if (model.tick(clock())) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onFire() }
                                delay(30)
                            }
                        }
                        val up = waitForUpOrCancellation()
                        ticker.cancel()
                        val short = !model.tick(clock()) && !model.hasFired && up != null
                        model.release(); progress = 0f; pressedNow = false
                        if (short) onShortTap() // tap singkat: hanya petunjuk "tahan", tidak mengirim apa pun
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Icon(PowerIcon, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp)) }
    }
}

@Composable
fun StatusChip(kind: ChipKind, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalStatusColors.current
    val target = when (kind) {
        ChipKind.WIFI, ChipKind.BLUETOOTH -> colors.success
        ChipKind.IR -> MaterialTheme.colorScheme.primary
        ChipKind.CONNECTING -> colors.warning
        ChipKind.DISCONNECTED -> MaterialTheme.colorScheme.error
    }
    val chipDescription = stringResource(R.string.cd_status_chip, text)
    val color by animateColorAsState(target, tween(Motion.MEDIUM_MS), label = "chipColor") // perpindahan saluran terlihat sebagai peralihan warna, bukan lompatan
    Row(
        modifier
            .heightIn(min = Sizes.MIN_TOUCH.dp)
            .border(BorderStroke(1.dp, color), RoundedCornerShape(id.byremote.tv.controller.ui.Radius.FULL.dp))
            .semantics { contentDescription = chipDescription }.clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.M.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp),
    ) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(50)))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun HealthDot(status: HealthStatus) {
    val colors = LocalStatusColors.current
    val c = when (status) { HealthStatus.OK -> colors.success; HealthStatus.WARNING -> colors.warning; HealthStatus.PROBLEM -> MaterialTheme.colorScheme.error }
    Box(Modifier.size(12.dp).background(c, RoundedCornerShape(50)))
}

@Composable
fun PrimaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = Sizes.KEY_HEIGHT.dp).fillMaxWidth(), enabled = enabled, shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick, modifier.heightIn(min = Sizes.KEY_HEIGHT.dp), enabled = enabled, shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp),
        contentPadding = PaddingValues(horizontal = Spacing.L.dp)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Tombol destruktif: garis dan teks merah, tinggi sama dengan tombol sekunder. */
@Composable
fun DangerAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val error = MaterialTheme.colorScheme.error
    OutlinedButton(onClick, modifier.heightIn(min = Sizes.KEY_HEIGHT.dp), enabled = enabled, shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp),
        border = BorderStroke(1.dp, error), colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = error),
        contentPadding = PaddingValues(horizontal = Spacing.L.dp)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Satu baris tombol berbobot sama; pada font besar ditumpuk penuh lebar supaya teks tidak terpotong atau patah per huruf. */
@Composable
fun ButtonGroup(items: List<@Composable (Modifier) -> Unit>) {
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) { items.forEach { it(Modifier.fillMaxWidth()) } }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp)) { items.forEach { it(Modifier.weight(1f)) } }
    }
}

private const val STACK_FONT_SCALE = 1.3f

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = modifier.semantics { heading() }.padding(vertical = Spacing.S.dp))

@Composable
fun SectionLabel(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.L.dp, bottom = Spacing.XS.dp).semantics { heading() })

@Composable
fun Hint(text: String, modifier: Modifier = Modifier, error: Boolean = false) =
    Text(text, style = MaterialTheme.typography.bodyLarge, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Start, modifier = modifier)

@Composable
fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

/** Baris daftar ≥56 dp yang seluruhnya dapat diketuk. */
@Composable
fun ListRow(title: String, modifier: Modifier = Modifier, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = Sizes.KEY_HEIGHT.dp).let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }.padding(vertical = Spacing.S.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}
