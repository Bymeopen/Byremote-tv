package id.byremote.tv.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.Scheme
import id.byremote.tv.controller.ui.paletteFor
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.ThemeMode
import id.byremote.tv.controller.ui.TypeScale

/** Warna status di luar skema Material (hijau/kuning untuk chip dan baris kesehatan). */
@Immutable
class StatusColors(val success: Color, val warning: Color)

val LocalStatusColors = staticCompositionLocalOf { StatusColors(Color.Unspecified, Color.Unspecified) }

private fun Long.c() = Color(this)

/** Seluruh peran warna diisi eksplisit: peran yang dibiarkan kosong jatuh ke warna dasar Material (ungu), yang dilarang PRD §10.1. */
private fun Scheme.toMaterial(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary.c(), onPrimary = onPrimary.c(), primaryContainer = primaryContainer.c(), onPrimaryContainer = onPrimaryContainer.c(),
        secondary = primary.c(), onSecondary = onPrimary.c(), secondaryContainer = primaryContainer.c(), onSecondaryContainer = onPrimaryContainer.c(),
        tertiary = primary.c(), onTertiary = onPrimary.c(), tertiaryContainer = primaryContainer.c(), onTertiaryContainer = onPrimaryContainer.c(),
        background = background.c(), onBackground = onBackground.c(),
        surface = surface.c(), onSurface = onSurface.c(), surfaceVariant = background.c(), onSurfaceVariant = onSurfaceVariant.c(),
        surfaceTint = primary.c(),
        inverseSurface = onSurface.c(), inverseOnSurface = surface.c(), inversePrimary = primaryContainer.c(),
        error = error.c(), onError = onError.c(), errorContainer = background.c(), onErrorContainer = error.c(),
        outline = outline.c(), outlineVariant = outline.c(), scrim = Color.Black,
        surfaceBright = surface.c(), surfaceDim = background.c(),
        surfaceContainerLowest = surface.c(), surfaceContainerLow = surface.c(), surfaceContainer = surface.c(),
        surfaceContainerHigh = surface.c(), surfaceContainerHighest = surface.c(),
    )
}

/** Tiga tingkat tipografi saja: judul, isi, label (PRD §10.1). */
private val Type = TextStyle(fontSize = TypeScale.BODY.sp).let { body ->
    val title = body.copy(fontSize = TypeScale.TITLE.sp, fontWeight = FontWeight.SemiBold)
    val label = body.copy(fontSize = TypeScale.LABEL.sp, fontWeight = FontWeight.Bold)
    Typography(
        displayLarge = title, displayMedium = title, displaySmall = title,
        headlineLarge = title, headlineMedium = title, headlineSmall = title,
        titleLarge = title, titleMedium = body.copy(fontWeight = FontWeight.SemiBold), titleSmall = body.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = body, bodyMedium = body, bodySmall = label.copy(fontWeight = FontWeight.Normal),
        labelLarge = label, labelMedium = label, labelSmall = label,
    )
}

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(Radius.MEDIUM.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(Radius.MEDIUM.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(Radius.MEDIUM.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(Radius.MEDIUM.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(Radius.MEDIUM.dp),
)

@Composable
fun ByremoteTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
    val s = paletteFor(dark, settings.highContrast)
    androidx.compose.runtime.CompositionLocalProvider(LocalStatusColors provides StatusColors(s.success.c(), s.warning.c())) {
        MaterialTheme(colorScheme = s.toMaterial(dark), typography = Type, shapes = AppShapes, content = content)
    }
}
