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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.byremote.tv.controller.ui.Radius
import id.byremote.tv.controller.ui.Scheme
import id.byremote.tv.controller.ui.TactilePalette
import id.byremote.tv.controller.ui.Themes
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
        outline = outline.c(), outlineVariant = outline.c().copy(alpha = 0.45f), scrim = Color.Black,
        // Tangga tonal nyata (UXR-101): kedalaman dari nada, bukan garis. Lowest=latar, Low/Container=surface, High/Highest=primaryContainer bila terbaca (Themes.containerHigh), selain itu surface.
        surfaceBright = surface.c(), surfaceDim = background.c(),
        surfaceContainerLowest = background.c(), surfaceContainerLow = surface.c(), surfaceContainer = surface.c(),
        surfaceContainerHigh = Themes.containerHigh(this).c(), surfaceContainerHighest = Themes.containerHigh(this).c(),
    )
}

/** Enam tingkat tipografi (ADR 0008): judul 22, subjudul 16, isi 14, label 13, keterangan 12, mono 11. Bobot Medium, bukan Bold. */
private val Type = TextStyle(fontSize = TypeScale.BODY.sp, lineHeight = 20.sp).let { body ->
    val title = body.copy(fontSize = TypeScale.TITLE.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
    val subtitle = body.copy(fontSize = TypeScale.SUBTITLE.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    val label = body.copy(fontSize = TypeScale.LABEL.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    val caption = body.copy(fontSize = TypeScale.CAPTION.sp, lineHeight = 16.sp)
    val mono = body.copy(fontSize = TypeScale.MONO.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp, fontFamily = FontFamily.Monospace)
    Typography(
        displayLarge = title, displayMedium = title, displaySmall = title,
        headlineLarge = title, headlineMedium = title, headlineSmall = title,
        titleLarge = title, titleMedium = subtitle, titleSmall = label,
        bodyLarge = body, bodyMedium = body, bodySmall = caption,
        labelLarge = label, labelMedium = caption.copy(fontWeight = FontWeight.Medium), labelSmall = mono,
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.SMALL.dp),
    small = RoundedCornerShape(Radius.CHIP.dp),
    medium = RoundedCornerShape(Radius.MEDIUM.dp),
    large = RoundedCornerShape(Radius.LARGE.dp),
    extraLarge = RoundedCornerShape(Radius.XL.dp),
)

/** Warna komponen taktil Konsep A, tersedia lewat [LocalTactile]. Nilai awal = terang agar pratinjau tanpa tema tetap terbaca. */
val LocalTactile = staticCompositionLocalOf { TactilePalette.LIGHT }

@Composable
fun ByremoteTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = Themes.isDark(settings.theme, isSystemInDarkTheme())
    val s = Themes.scheme(settings.theme, dark, settings.highContrast)
    // Ikon status bar dan bilah navigasi mengikuti tema yang dipilih, bukan mode sistem (tema gelap di ponsel terang tidak boleh berikon gelap di atas gelap).
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val c = androidx.core.view.WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = !dark; c.isAppearanceLightNavigationBars = !dark
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalStatusColors provides StatusColors(s.success.c(), s.warning.c()),
        LocalTactile provides Themes.tactile(settings.theme, dark, settings.highContrast),
        LocalReducedMotion provides rememberReducedMotion(),
    ) {
        MaterialTheme(colorScheme = s.toMaterial(dark), typography = Type, shapes = AppShapes, content = content)
    }
}
