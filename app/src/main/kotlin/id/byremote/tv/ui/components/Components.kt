package id.byremote.tv.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.selected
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
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.ChipKind
import id.byremote.tv.controller.ui.HealthStatus
import id.byremote.tv.controller.ui.Motion
import id.byremote.tv.controller.ui.PowerHoldModel
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.Sizes
import id.byremote.tv.controller.ui.Spacing
import id.byremote.tv.ui.theme.LocalStatusColors
import androidx.compose.foundation.layout.fillMaxHeight
import id.byremote.tv.ui.theme.LocalTactile
import id.byremote.tv.ui.theme.pressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Opasitas kontrol nonaktif (≈38%, PRD/riset): masih dapat diketuk untuk menampilkan alasan. */
const val DISABLED_ALPHA = 0.38f

/** Label tombol sempit mengecil (sampai 8 sp) alih-alih terpotong: "HOM", "Kunin", "?" pada font 1,3. */
private fun shrinkToFit(style: androidx.compose.ui.text.TextStyle) =
    androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)

/**
 * Tombol remote taktil (Konsep A). Bila [enabled] false tetap dapat diketuk: yang terjadi adalah [onDisabledTap] (menampilkan alasan),
 * bukan diam-diam tidak berfungsi. Nonaktif = permukaan datar (tanpa bibir/bayangan) dengan teks redup berkontras penuh, bukan opasitas. Tinggi minimum mengikuti target sentuh 48 dp.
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
    /** Label tetap (Back, Home, ...) tampil mono kapital; isi buatan pengguna (nama pintasan aplikasi) apa adanya agar tidak terpotong. */
    monoCaps: Boolean = true,
    /** Penanda di depan label (logo aplikasi pada pintasan). */
    leading: (@Composable () -> Unit)? = null,
    /** Jumlah baris label pada tombol bertumpuk (pintasan aplikasi memakai 2 saat font besar). */
    labelMaxLines: Int = 1,
    /** Pilihan aktif (tab, pengubah, tahan): garis tepi warna utama, bukan titik di depan label yang memakan lebar. */
    selected: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val t = LocalTactile.current
    val shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp)
    var pressed by remember { mutableStateOf(false) }
    var repeating by remember { mutableStateOf(false) }
    val press = animatedPress(pressed && enabled)
    val pressScale = id.byremote.tv.ui.theme.animatedPressScale(pressed && enabled)
    val content = Color(if (enabled) t.keyText else t.textDim)
    val repeatingLabel = stringResource(R.string.state_repeating)
    // Area sentuh (luar) = max(height, 48 dp); gambar (dalam) lebih rendah 4 dp: tinggi visual 44 dp tanpa mengecilkan target sentuh (UXR-105).
    Box(
        modifier = modifier
            .pressScale(pressScale)
            .heightIn(min = maxOf(height, Sizes.MIN_TOUCH.dp))
            .sizeIn(minWidth = Sizes.MIN_TOUCH.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                // Aksi semantik: TalkBack/switch access mengaktifkan lewat sini (gesture kustom di bawah tidak terlihat oleh layanan aksesibilitas).
                onClick(label = description) { if (enabled) (a11yOnClick ?: onClick)() else onDisabledTap(); true }
                if (!enabled) disabled()
                if (selected) this.selected = true
                if (repeating) stateDescription = repeatingLabel
            }
            .pressGesture(enabled, haptic, haptics, { pressed = it }, onClick, onDisabledTap, onHoldStart, onHoldEnd, { repeating = it }),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.matchParentSize().padding(vertical = ((Sizes.KEY_HEIGHT - Sizes.KEY_VISUAL) / 2).dp)
                .tactileSurface(shape, t.keyTop, if (enabled) t.keyBottom else t.keyTop, t.keyEdge, pressed = { press.value }, flat = !enabled)
                .then(if (repeating) Modifier.border(2.dp, Color(t.led), shape) else Modifier) // penanda "mengulang" (UXR-131)
                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                // Penanda kecil pada tombol nonaktif (UXR-133): bentuk datar + titik; mengetuknya menampilkan alasan.
                .drawBehind { if (!enabled) drawCircle(Color(t.textDim).copy(alpha = 0.8f), radius = 2.5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width - 9.dp.toPx(), 9.dp.toPx())) },
        )
        val textStyle = labelStyle ?: (if (monoCaps) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge) // mono kapital pendek (ADR 0008)
        val shown = if (monoCaps) label?.uppercase() else label
        val inner = Modifier.graphicsLayer { translationY = TACTILE_DEPTH.toPx() * press.value * (if (t.raised && enabled) 1f else 0f) }
        // Label kapital pendek di tombol sempit (Kembali/Beranda/Menu/Suara): skala font dibatasi 1,15× agar tidak jadi "KEMB…"; deskripsi aksesibilitas tetap utuh.
        val dens = androidx.compose.ui.platform.LocalDensity.current
        val labelDensity = if (monoCaps && dens.fontScale > 1.15f) androidx.compose.ui.unit.Density(dens.density, 1.15f) else dens
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides labelDensity) {
        if (stacked) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp), modifier = inner.padding(horizontal = Spacing.S.dp, vertical = Spacing.XS.dp)) {
            leading?.invoke()
            if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
            if (shown != null) Text(shown, color = content, style = textStyle, autoSize = if (labelMaxLines == 1) shrinkToFit(textStyle) else null, maxLines = labelMaxLines, softWrap = labelMaxLines > 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp), verticalAlignment = Alignment.CenterVertically, modifier = inner.padding(horizontal = Spacing.S.dp)) {
            leading?.invoke()
            if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
            if (shown != null) Text(shown, color = content, style = textStyle, autoSize = shrinkToFit(textStyle), maxLines = 1, softWrap = false)
        }
        }
    }
}

private const val POWER_SIZE = 52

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
    val onFireNow by androidx.compose.runtime.rememberUpdatedState(onFire)
    val onShortTapNow by androidx.compose.runtime.rememberUpdatedState(onShortTap)
    val onDisabledTapNow by androidx.compose.runtime.rememberUpdatedState(onDisabledTap)
    val clockNow by androidx.compose.runtime.rememberUpdatedState(clock)
    var progress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var pressedNow by remember { mutableStateOf(false) }
    val t = LocalTactile.current
    val press = animatedPress(pressedNow)
    val pressScale = id.byremote.tv.ui.theme.animatedPressScale(pressedNow)
    val shape = androidx.compose.foundation.shape.CircleShape
    val fill = Color.White.copy(alpha = 0.30f)
    Column(modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)) {
        Box(
            Modifier
                .size(POWER_SIZE.dp)
                .pressScale(pressScale)
                .tactileSurface(shape, t.powerTop, t.powerBottom, t.powerEdge, pressed = { press.value }, flat = !enabled)
                .clip(shape)
                .drawBehind { if (progress > 0f) drawRect(fill, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * (1f - progress)), size = androidx.compose.ui.geometry.Size(size.width, size.height * progress)) }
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
                        if (!enabled) { if (waitForUpOrCancellation() != null) onDisabledTapNow(); return@awaitEachGesture }
                        model.press(clockNow()); pressedNow = true; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) // umpan balik awal: tahan sedang dihitung
                        // Loop indikator + pemicu dijalankan langsung dari gestur (bukan lewat state/recompose) agar deterministik.
                        val ticker = scope.launch {
                            while (true) {
                                progress = model.progress(clockNow())
                                if (model.tick(clockNow())) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onFireNow() }
                                delay(30)
                            }
                        }
                        val up = try { waitForUpOrCancellation() } finally { ticker.cancel() } // gestur dibatalkan (mis. enabled berubah) tidak boleh meninggalkan loop pemicu
                        val short = !model.tick(clockNow()) && !model.hasFired && up != null
                        model.release(); progress = 0f; pressedNow = false
                        if (short) onShortTapNow() // tap singkat: hanya petunjuk "tahan", tidak mengirim apa pun
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Icon(PowerIcon, contentDescription = null, tint = Color(t.powerIcon), modifier = Modifier.size(26.dp).graphicsLayer { translationY = TACTILE_DEPTH.toPx() * press.value * (if (t.raised) 1f else 0f) }) }
    }
}

/** LED status: titik bercahaya (cahaya hanya pada palet biasa; kontras tinggi datar). Dipakai StatusChip dan layar lain (UXR-113). */
@Composable
fun StatusLed(color: Color, modifier: Modifier = Modifier, glow: Boolean = true) {
    Box(modifier.size(14.dp).drawBehind {
        if (glow) drawCircle(color.copy(alpha = 0.22f), radius = size.minDimension / 2f)
        drawCircle(color, radius = size.minDimension * 0.32f)
    })
}

/**
 * Status koneksi: LED (titik bercahaya) + label mono kapital. LED oranye = terhubung (satu aksen, PRD §3A), kuning = menyambung, merah = terputus.
 * Status tidak hanya warna: teks saluran selalu tampil dan TalkBack membacanya (UXR-111).
 */
@Composable
fun StatusChip(kind: ChipKind, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalStatusColors.current
    val t = LocalTactile.current
    val target = when (kind) {
        ChipKind.WIFI, ChipKind.BLUETOOTH, ChipKind.IR -> Color(t.led)
        ChipKind.CONNECTING -> colors.warning
        ChipKind.DISCONNECTED -> MaterialTheme.colorScheme.error
    }
    val chipDescription = stringResource(R.string.cd_status_chip, text)
    val color by animateColorAsState(target, id.byremote.tv.ui.theme.MotionSpec.enter(Motion.MEDIUM_MS), label = "chipColor") // perpindahan saluran terlihat sebagai peralihan warna, bukan lompatan
    Row(
        modifier
            .heightIn(min = Sizes.MIN_TOUCH.dp)
            // Wadah pil bernada sama dengan pil nama TV supaya chip tidak melayang tanpa batas di antara kontrol berwadah.
            .clip(RoundedCornerShape(Radius.FULL.dp)).background(MaterialTheme.colorScheme.surface)
            .semantics { contentDescription = chipDescription }.clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.M.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S.dp),
    ) {
        StatusLed(color, glow = t.raised)
        Text(text.uppercase(), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun HealthDot(status: HealthStatus) {
    val colors = LocalStatusColors.current
    val c = when (status) { HealthStatus.OK -> colors.success; HealthStatus.WARNING -> colors.warning; HealthStatus.PROBLEM -> MaterialTheme.colorScheme.error }
    Box(Modifier.size(12.dp).background(c, RoundedCornerShape(50)))
}

/** Aksi utama: kapsul penuh berwarna tinta (satu per layar). Tinggi 48 dp, tanpa border. [capsule]=false untuk segmen terpilih pada barisan pilihan (bentuk sama dengan segmen lain). */
@Composable
fun PrimaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, capsule: Boolean = true) {
    Button(onClick, modifier.heightIn(min = Sizes.KEY_HEIGHT.dp).fillMaxWidth(), enabled = enabled, shape = RoundedCornerShape((if (capsule) id.byremote.tv.controller.ui.Radius.FULL else id.byremote.tv.controller.ui.Radius.MEDIUM).dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surface, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Aksi sekunder: isi tonal (surface) tanpa border; hierarki dari nada, bukan garis (UXR-102). */
@Composable
fun SecondaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    /** Di dalam GroupCard (latar surface) pakai nada lain supaya tombol tetap terlihat sebagai tombol. */
    container: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface) {
    androidx.compose.material3.FilledTonalButton(onClick, modifier.heightIn(min = Sizes.KEY_HEIGHT.dp), enabled = enabled, shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = container, contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surface, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        contentPadding = PaddingValues(horizontal = Spacing.L.dp)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Tombol destruktif: isi tonal merah redup dan teks merah; tidak berborder. */
@Composable
fun DangerAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val error = MaterialTheme.colorScheme.error
    androidx.compose.material3.FilledTonalButton(onClick, modifier.heightIn(min = Sizes.KEY_HEIGHT.dp), enabled = enabled, shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.MEDIUM.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = error.copy(alpha = 0.14f), contentColor = error, disabledContainerColor = MaterialTheme.colorScheme.surface, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        contentPadding = PaddingValues(horizontal = Spacing.L.dp)) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Tuas volume satu bilah (−, tengah, +) dengan permukaan taktil dan pemisah; tiap segmen mendukung tekan-tahan dan alasan nonaktif (UXR-113). */
class RockerSegment(
    val description: String, val enabled: Boolean, val onClick: () -> Unit, val onDisabledTap: () -> Unit,
    val glyph: String? = null, val icon: ImageVector? = null,
    val onHoldStart: (() -> Unit)? = null, val onHoldEnd: (() -> Unit)? = null,
)

@Composable
fun RockerKey(segments: List<RockerSegment>, modifier: Modifier = Modifier, haptics: Boolean = true) {
    val t = LocalTactile.current
    val haptic = LocalHapticFeedback.current
    var pressedIndex by remember { mutableStateOf(-1) }
    val press = animatedPress(pressedIndex >= 0)
    val pressScale = id.byremote.tv.ui.theme.animatedPressScale(pressedIndex >= 0)
    val shape = RoundedCornerShape(id.byremote.tv.controller.ui.Radius.FULL.dp)
    Row(modifier.fillMaxWidth().height(Sizes.MIN_TOUCH.dp + TACTILE_DEPTH).pressScale(pressScale).tactileSurface(shape, t.keyTop, t.keyBottom, t.keyEdge, pressed = { press.value }), verticalAlignment = Alignment.CenterVertically) {
        segments.forEachIndexed { i, seg ->
            val content = Color(if (seg.enabled) t.keyText else t.textDim)
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .semantics(mergeDescendants = true) {
                        contentDescription = seg.description; role = Role.Button
                        onClick(label = seg.description) { if (seg.enabled) seg.onClick() else seg.onDisabledTap(); true }
                        if (!seg.enabled) disabled()
                    }
                    .pressGesture(seg.enabled, haptic, haptics, { pressedIndex = if (it) i else -1 }, seg.onClick, seg.onDisabledTap, seg.onHoldStart, seg.onHoldEnd),
                contentAlignment = Alignment.Center,
            ) {
                if (seg.icon != null) Icon(seg.icon, null, tint = content, modifier = Modifier.size(22.dp))
                else Text(seg.glyph.orEmpty(), color = content, style = MaterialTheme.typography.titleLarge.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace))
            }
            if (i < segments.lastIndex) Box(Modifier.width(1.dp).height(24.dp).background(Color(t.divider)))
        }
    }
}

/** Kartu tonal pengelompok baris pengaturan (UXR-102): kedalaman dari nada surface, tanpa border; isi diberi padding horizontal. */
@Composable
fun GroupCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(id.byremote.tv.controller.ui.Radius.LARGE.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Spacing.L.dp, vertical = Spacing.XS.dp),
        content = content,
    )
}

/** Baris navigasi (judul, keterangan opsional, panah) menggantikan tombol outline selebar layar untuk Log, Panel uji, Tentang (UXR-102). */
@Composable
fun NavRow(title: String, onClick: () -> Unit, subtitle: String? = null) {
    ListRow(title, subtitle = subtitle, onClick = onClick, trailing = {
        androidx.compose.material3.Icon(ChevronIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    })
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

/** Catatan panjang: dua baris dulu, "Selengkapnya" bila terpotong (tidak menumpuk dinding teks di layar pengaturan). */
@Composable
fun LongHint(text: String, modifier: Modifier = Modifier, collapsedLines: Int = 2) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(text) { mutableStateOf(false) }
    var overflow by remember(text) { mutableStateOf(false) }
    androidx.compose.foundation.layout.Column(modifier) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Start,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflow = it.hasVisualOverflow })
        // Tanpa padding horizontal bawaan (12 dp) agar "Selengkapnya" rata kiri dengan teks di atasnya; tinggi sentuh tetap ≥48 dp.
        if (overflow || expanded) androidx.compose.material3.TextButton({ expanded = !expanded }, Modifier.heightIn(min = Sizes.MIN_TOUCH.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 8.dp)) {
            Text(androidx.compose.ui.res.stringResource(if (expanded) id.byremote.tv.R.string.less_text else id.byremote.tv.R.string.more_text), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

/** Baris daftar ≥56 dp yang seluruhnya dapat diketuk. */
@Composable
fun ListRow(
    title: String, modifier: Modifier = Modifier, subtitle: String? = null, subtitleMaxLines: Int = Int.MAX_VALUE, trailing: @Composable (() -> Unit)? = null, onClick: (() -> Unit)? = null,
    /** Pada font besar (≥1,3) aksi trailing pindah ke bawah teks: tanpa ini judul menyusut ke lebar nol di samping tombol (UXR-130). Jangan dipakai untuk saklar. */
    stackOnLargeFont: Boolean = false,
    /** Ikon/penanda di depan teks (mis. jenis perangkat Bluetooth). */
    leading: (@Composable () -> Unit)? = null,
) {
    val rowModifier = modifier.fillMaxWidth().heightIn(min = Sizes.MIN_TOUCH.dp).let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }.padding(vertical = Spacing.S.dp)
    val texts: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = subtitleMaxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    if (stackOnLargeFont && trailing != null && androidx.compose.ui.platform.LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(rowModifier, verticalArrangement = Arrangement.spacedBy(Spacing.S.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp)) {
                leading?.invoke()
                texts(Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { trailing() }
        }
    } else {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M.dp)) {
            leading?.invoke()
            texts(Modifier.weight(1f))
            trailing?.invoke()
        }
    }
}


/** Logo aplikasi (lapisan latar + depan ikon peluncur, dipotong ke area terlihat 72/108 lalu dibulatkan). Dekoratif: nama aplikasi tertulis di sebelahnya. */
@Composable
fun AppLogo(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(size * 0.24f)),
        contentAlignment = Alignment.Center,
    ) {
        val full = size * (108f / 72f)
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(id.byremote.tv.R.drawable.ic_launcher_background), null, Modifier.requiredSize(full))
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(id.byremote.tv.R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(full))
    }
}
