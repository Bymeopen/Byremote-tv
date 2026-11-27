package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tema tambahan: kontras teks ≥4,5:1 dan komponen ≥3:1 (sama dengan palet Konsep A), serta pemetaan mode terang/gelap. */
class ThemesTest {
    private val modes = ThemeMode.entries.filter { it != ThemeMode.SYSTEM }

    @Test fun everyThemeHasUniqueSchemeExceptDefaultsAndIsNotHighContrast() {
        val schemes = modes.map { Themes.scheme(it, Themes.isDark(it, false), false) }
        assertEquals(schemes.size, schemes.toSet().size)
        for (m in modes) assertTrue(Themes.tactile(m, Themes.isDark(m, false), false).raised, "$m harus timbul")
    }

    @Test fun darkMappingIsConsistentWithPaletteBrightness() {
        for (m in modes) {
            val dark = Themes.isDark(m, false)
            val bg = Themes.scheme(m, dark, false).background
            assertEquals(dark, Contrast.luminance(bg) < 0.18, "$m: gelap=$dark tetapi latar ${"%X".format(bg)}")
        }
        assertTrue(Themes.isDark(ThemeMode.SYSTEM, true)); assertFalse(Themes.isDark(ThemeMode.SYSTEM, false))
    }

    @Test fun textPairsMeetAa() {
        for (m in modes) {
            val dark = Themes.isDark(m, false); val s = Themes.scheme(m, dark, false); val t = Themes.tactile(m, dark, false)
            val pairs = mapOf(
                "teks utama/latar" to (s.onBackground to t.ground), "teks redup/latar" to (t.textDim to t.ground),
                "label tombol/atas" to (t.keyText to t.keyTop), "label tombol/bawah" to (t.keyText to t.keyBottom),
                "teks OK/atas" to (t.okText to t.okTop), "teks OK/bawah" to (t.okText to t.okBottom),
                "placeholder/kolom ketik" to (t.fieldText to t.field), "sekunder/permukaan" to (s.onSurfaceVariant to s.surface),
                "sekunder/latar" to (s.onSurfaceVariant to s.background), "teks/permukaan" to (s.onSurface to s.surface),
                "teks utama/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer), "onPrimary/primary" to (s.onPrimary to s.primary),
                "error/latar" to (s.error to s.background), "sukses/latar" to (s.success to s.background), "peringatan/latar" to (s.warning to s.background),
            )
            for ((label, p) in pairs) assertTrue(Contrast.ratio(p.first, p.second) >= Contrast.TEXT_MIN, "$m: $label ${"%.2f".format(Contrast.ratio(p.first, p.second))}")
        }
    }

    @Test fun markersAndComponentsMeet3to1() {
        for (m in modes) {
            val dark = Themes.isDark(m, false); val s = Themes.scheme(m, dark, false); val t = Themes.tactile(m, dark, false)
            val pairs = mapOf(
                "segitiga arah/sumur atas" to (t.arrow to t.wellTop), "segitiga arah/sumur bawah" to (t.arrow to t.wellBottom),
                "ikon Power/atas" to (t.powerIcon to t.powerTop), "ikon Power/bawah" to (t.powerIcon to t.powerBottom),
                "outline/latar" to (s.outline to t.ground), "teks nonaktif/tombol" to (t.textDim to t.keyTop),
                "aksen/latar" to (s.primary to s.background), "aksen/permukaan" to (s.primary to s.surface),
            )
            for ((label, p) in pairs) assertTrue(Contrast.ratio(p.first, p.second) >= Contrast.ICON_MIN, "$m: $label ${"%.2f".format(Contrast.ratio(p.first, p.second))}")
        }
    }

    @Test fun highContrastOverridesAnyTheme() {
        for (m in modes) for (dark in listOf(false, true)) {
            assertEquals(if (dark) PaletteHc.DARK else PaletteHc.LIGHT, Themes.scheme(m, dark, true))
            assertFalse(Themes.tactile(m, dark, true).raised)
        }
    }

    @Test fun defaultsKeepKonsepAPalettes() {
        assertEquals(Palette.LIGHT, Themes.scheme(ThemeMode.LIGHT, false, false)); assertEquals(Palette.DARK, Themes.scheme(ThemeMode.DARK, true, false))
        assertEquals(TactilePalette.LIGHT, Themes.tactile(ThemeMode.SYSTEM, false, false)); assertEquals(TactilePalette.DARK, Themes.tactile(ThemeMode.SYSTEM, true, false))
    }

    @Test fun mixBlendsChannels() {
        assertEquals(0xFF7F7F7FL, ThemePalettes.mix(0xFF000000, 0xFFFFFFFF, 0.5)) // 127,5 dipotong ke 127
        assertEquals(0xFF000000L, ThemePalettes.mix(0xFF000000, 0xFFFFFFFF, 0.0)); assertEquals(0xFFFFFFFFL, ThemePalettes.mix(0xFF000000, 0xFFFFFFFF, 1.0))
    }

    // Regresi review: tombol teks dialog (primary di atas wadah tonal tinggi) harus terbaca di SEMUA tema.
    @Test fun dialogContainerKeepsAccentTextReadable() {
        for (m in modes) {
            val s = Themes.scheme(m, Themes.isDark(m, false), false); val c = Themes.containerHigh(s)
            assertTrue(Contrast.ratio(s.primary, c) >= Contrast.TEXT_MIN, "$m: aksen/wadah ${"%.2f".format(Contrast.ratio(s.primary, c))}")
            assertTrue(Contrast.ratio(s.onSurface, c) >= Contrast.TEXT_MIN, "$m: teks/wadah")
        }
        assertEquals(Palette.LIGHT.primaryContainer, Themes.containerHigh(Palette.LIGHT)) // tema lama tidak berubah
        assertEquals(ThemePalettes.BLUE_LIGHT.surface, Themes.containerHigh(ThemePalettes.BLUE_LIGHT)) // tema terang baru jatuh ke kartu
    }

    @Test fun focusedFieldBorderIsVisible() {
        for (m in modes) {
            val dark = Themes.isDark(m, false); val s = Themes.scheme(m, dark, false); val t = Themes.tactile(m, dark, false)
            assertTrue(Contrast.ratio(s.primary, t.field) >= Contrast.ICON_MIN, "$m: garis fokus/kolom ${"%.2f".format(Contrast.ratio(s.primary, t.field))}")
        }
    }

    @Test fun tactilePalettesAreDistinctPerTheme() {
        val tactiles = modes.map { Themes.tactile(it, Themes.isDark(it, false), false) }
        assertEquals(tactiles.size, tactiles.toSet().size)
    }

    @Test fun highContrastUsesExactFlatPalettes() {
        for (m in modes) {
            assertEquals(TactilePalette.HC_LIGHT, Themes.tactile(m, false, true)); assertEquals(TactilePalette.HC_DARK, Themes.tactile(m, true, true))
        }
    }

    @Test fun mixKeepsChannelsSeparate() {
        assertEquals(0xFFFF0000L, ThemePalettes.mix(0xFFFF0000, 0xFF0000FF, 0.0)); assertEquals(0xFF0000FFL, ThemePalettes.mix(0xFFFF0000, 0xFF0000FF, 1.0))
        assertEquals(0xFF7F007FL, ThemePalettes.mix(0xFFFF0000, 0xFF0000FF, 0.5)) // R turun, B naik, G tetap 0
        assertEquals(0xFF00FF00L, ThemePalettes.mix(0xFF00FF00, 0xFF00FF00, 0.3)) // campuran dua warna sama tidak berubah
    }

    @Test fun previewMatchesTheSchemeColors() {
        for (m in modes) {
            val s = Themes.scheme(m, Themes.isDark(m, false), false); assertEquals(Triple(s.background, s.surface, s.primary), Themes.preview(m))
        }
    }
}
