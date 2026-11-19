package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kontras palet Konsep A (PRD-UIUX-v2 §3A): teks ≥4,5:1, komponen/tanda ≥3:1, di terang, graphite, dan kontras tinggi. */
class TactileTokensTest {
    private val sets = mapOf(
        "terang" to (Palette.LIGHT to TactilePalette.LIGHT), "graphite" to (Palette.DARK to TactilePalette.DARK),
        "HC-terang" to (PaletteHc.LIGHT to TactilePalette.HC_LIGHT), "HC-gelap" to (PaletteHc.DARK to TactilePalette.HC_DARK),
    )

    @Test fun textPairsMeetAa() {
        for ((name, v) in sets) {
            val (s, t) = v
            val pairs = mapOf(
                "teks utama/latar" to (s.onBackground to t.ground), "teks redup/latar" to (t.textDim to t.ground),
                "label tombol/tombol atas" to (t.keyText to t.keyTop), "label tombol/tombol bawah" to (t.keyText to t.keyBottom),
                "teks OK/OK atas" to (t.okText to t.okTop), "teks OK/OK bawah" to (t.okText to t.okBottom),
                "placeholder/kolom ketik" to (t.fieldText to t.field), "teks sekunder/permukaan" to (s.onSurfaceVariant to s.surface),
                "teks sekunder/latar" to (s.onSurfaceVariant to s.background),
            )
            for ((label, p) in pairs) assertTrue(Contrast.ratio(p.first, p.second) >= Contrast.TEXT_MIN, "$name: $label ${"%.2f".format(Contrast.ratio(p.first, p.second))}")
        }
    }

    @Test fun markersAndComponentsMeet3to1() {
        for ((name, v) in sets) {
            val (s, t) = v
            val pairs = mapOf(
                "segitiga arah/sumur atas" to (t.arrow to t.wellTop), "segitiga arah/sumur bawah" to (t.arrow to t.wellBottom),
                "ikon Power/Power atas" to (t.powerIcon to t.powerTop), "ikon Power/Power bawah" to (t.powerIcon to t.powerBottom),
                "outline/latar" to (s.outline to t.ground),
                "teks tombol nonaktif/permukaan datar" to (t.textDim to t.keyTop),
            )
            for ((label, p) in pairs) assertTrue(Contrast.ratio(p.first, p.second) >= Contrast.ICON_MIN, "$name: $label ${"%.2f".format(Contrast.ratio(p.first, p.second))}")
        }
    }

    @Test fun highContrastIsFlatWhileNormalPalettesAreRaised() {
        assertTrue(TactilePalette.LIGHT.raised && TactilePalette.DARK.raised)
        assertFalse(TactilePalette.HC_LIGHT.raised || TactilePalette.HC_DARK.raised)
        for (t in listOf(TactilePalette.HC_LIGHT, TactilePalette.HC_DARK)) {
            assertEquals(t.keyTop, t.keyBottom); assertEquals(t.okTop, t.okBottom) // tanpa gradien sebagai pembeda
            assertTrue(Contrast.ratio(t.keyEdge, t.ground) >= Contrast.TEXT_MIN) // batas tegas
        }
    }

    @Test fun tactileForFollowsModeAndContrast() {
        assertEquals(TactilePalette.LIGHT, tactileFor(false, false)); assertEquals(TactilePalette.DARK, tactileFor(true, false))
        assertEquals(TactilePalette.HC_LIGHT, tactileFor(false, true)); assertEquals(TactilePalette.HC_DARK, tactileFor(true, true))
    }
}
