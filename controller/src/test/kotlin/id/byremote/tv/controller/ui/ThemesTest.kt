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
}
