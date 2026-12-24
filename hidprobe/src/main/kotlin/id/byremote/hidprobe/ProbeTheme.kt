package id.byremote.hidprobe

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.byremote.tv.controller.ui.Palette
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.TactilePalette
import id.byremote.tv.controller.ui.TypeScale

/** Warna di luar skema Material: status dan LED oranye khas Byremote. */
@Immutable
class StatusColors(val success: Color, val warning: Color, val led: Color)

val LocalStatusColors = staticCompositionLocalOf { StatusColors(Color.Unspecified, Color.Unspecified, Color.Unspecified) }

private fun Long.c() = Color(this)

private val ProbeType = TextStyle(fontSize = TypeScale.BODY.sp, lineHeight = 20.sp).let { body ->
    val title = body.copy(fontSize = TypeScale.TITLE.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
    val subtitle = body.copy(fontSize = TypeScale.SUBTITLE.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
    val label = body.copy(fontSize = TypeScale.LABEL.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    val caption = body.copy(fontSize = TypeScale.CAPTION.sp, lineHeight = 16.sp)
    Typography(
        titleLarge = title, titleMedium = subtitle, titleSmall = label,
        bodyLarge = body, bodyMedium = body, bodySmall = caption,
        labelLarge = label, labelMedium = caption.copy(fontWeight = FontWeight.Medium), labelSmall = caption,
    )
}

private val ProbeShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.SMALL.dp), small = RoundedCornerShape(Radius.CHIP.dp), medium = RoundedCornerShape(Radius.MEDIUM.dp),
    large = RoundedCornerShape(Radius.LARGE.dp), extraLarge = RoundedCornerShape(Radius.XL.dp),
)

/** Tema Konsep A yang sama dengan Byremote (krem hangat / graphite, aksen tinta, LED oranye), mengikuti mode sistem. */
@Composable
fun ProbeTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val s = if (dark) Palette.DARK else Palette.LIGHT
    val t = if (dark) TactilePalette.DARK else TactilePalette.LIGHT
    // Semua peran yang dipakai diisi: peran kosong jatuh ke ungu bawaan Material.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = s.primary.c(), onPrimary = s.onPrimary.c(), primaryContainer = s.primaryContainer.c(), onPrimaryContainer = s.onPrimaryContainer.c(),
        secondary = s.primary.c(), onSecondary = s.onPrimary.c(), secondaryContainer = s.primaryContainer.c(), onSecondaryContainer = s.onPrimaryContainer.c(),
        tertiary = s.primary.c(), onTertiary = s.onPrimary.c(),
        background = s.background.c(), onBackground = s.onBackground.c(), surface = s.surface.c(), onSurface = s.onSurface.c(),
        surfaceVariant = s.background.c(), onSurfaceVariant = s.onSurfaceVariant.c(), surfaceTint = s.primary.c(),
        error = s.error.c(), onError = s.onError.c(), errorContainer = s.surface.c(), onErrorContainer = s.error.c(),
        outline = s.outline.c(), outlineVariant = s.outline.c().copy(alpha = 0.45f),
        surfaceContainerLowest = s.background.c(), surfaceContainerLow = s.surface.c(), surfaceContainer = s.surface.c(),
        surfaceContainerHigh = s.surface.c(), surfaceContainerHighest = s.surface.c(),
    )
    CompositionLocalProvider(LocalStatusColors provides StatusColors(s.success.c(), s.warning.c(), t.led.c())) {
        MaterialTheme(colorScheme = scheme, typography = ProbeType, shapes = ProbeShapes, content = content)
    }
}
