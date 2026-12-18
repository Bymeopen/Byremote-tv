package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesignTokensTest {
    private val schemes = mapOf("terang" to Palette.LIGHT, "gelap" to Palette.DARK)

    @Test fun contrastFormulaMatchesKnownWcagValues() {
        assertEquals(21.0, Contrast.ratio(0xFF000000, 0xFFFFFFFF), 0.001)
        assertEquals(1.0, Contrast.ratio(0xFF777777, 0xFF777777), 0.001)
        assertEquals(4.48, Contrast.ratio(0xFF777777, 0xFFFFFFFF), 0.02) // #777 di atas putih: gagal AA (4,5), nilai rujukan umum
    }

    // NFR-A11Y-01: teks ≥4,5:1.
    @Test fun everyTextPairingMeetsAaInBothThemes() {
        for ((name, s) in schemes) {
            val pairs = mapOf(
                "onBackground/background" to (s.onBackground to s.background),
                "onSurface/surface" to (s.onSurface to s.surface),
                "onSurfaceVariant/surface" to (s.onSurfaceVariant to s.surface),
                "onSurfaceVariant/background" to (s.onSurfaceVariant to s.background),
                "onPrimary/primary" to (s.onPrimary to s.primary),
                "onPrimaryContainer/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
                "onError/error" to (s.onError to s.error),
                "onSurface/primaryContainer" to (s.onSurface to s.primaryContainer),
                "success/surface (teks status)" to (s.success to s.surface),
                "warning/surface (teks status)" to (s.warning to s.surface),
                "error/surface (teks galat)" to (s.error to s.surface),
                "primary/surface (tautan/aksi)" to (s.primary to s.surface),
            )
            for ((label, p) in pairs) assertTrue(Contrast.ratio(p.first, p.second) >= Contrast.TEXT_MIN, "$name $label = ${Contrast.ratio(p.first, p.second)}")
        }
    }

    // Ikon dan batas komponen ≥3:1.
    @Test fun outlinesAndIconsMeet3To1() {
        for ((name, s) in schemes) {
            assertTrue(Contrast.ratio(s.outline, s.surface) >= Contrast.ICON_MIN, "$name outline/surface")
            assertTrue(Contrast.ratio(s.outline, s.background) >= Contrast.ICON_MIN, "$name outline/background")
            assertTrue(Contrast.ratio(s.primary, s.background) >= Contrast.ICON_MIN, "$name primary/background")
        }
    }

    @Test fun statusColorsAreDistinguishableFromEachOther() {
        for ((name, s) in schemes) assertEquals(3, setOf(s.success, s.warning, s.error).size, name)
    }

    @Test fun spacingScaleIsStrictlyIncreasingAndUsesFourPointGrid() {
        assertEquals(Spacing.SCALE.sorted(), Spacing.SCALE)
        assertTrue(Spacing.SCALE.all { it % 4 == 0 })
    }

    // ADR 0008: tiga tingkat awal diperluas menjadi enam (PRD-UIUX-v2 UXR-103). Tujuan tes dipertahankan: urut menurun, tanpa duplikat, dan nilai terkecil terbaca.
    @Test fun typographyHasSixDistinctLevelsInDescendingOrder() {
        val levels = TypeScale.LEVELS
        assertEquals(listOf(TypeScale.TITLE, TypeScale.SUBTITLE, TypeScale.BODY, TypeScale.LABEL, TypeScale.CAPTION, TypeScale.MONO), levels)
        assertEquals(levels.sortedDescending(), levels)
        assertEquals(6, levels.toSet().size)
        assertTrue(levels.last() >= 11)
    }

    @Test fun keyVisualHeightIsSmallerThanTheTouchTargetWhichStays48() {
        assertTrue(Sizes.KEY_VISUAL < Sizes.KEY_HEIGHT && Sizes.KEY_HEIGHT >= Sizes.MIN_TOUCH && Sizes.MIN_TOUCH == 48)
        assertEquals(0, (Sizes.KEY_HEIGHT - Sizes.KEY_VISUAL) % 2) // selisih dibagi rata atas-bawah
    }

    @Test fun radiiAreTieredAndAscending() {
        val r = listOf(Radius.SMALL, Radius.CHIP, Radius.MEDIUM, Radius.LARGE, Radius.XL)
        assertEquals(r.sorted(), r); assertEquals(5, r.toSet().size)
    }

    @Test fun touchTargetsAndMotionFollowThePrd() {
        assertEquals(48, Sizes.MIN_TOUCH)
        assertTrue(Sizes.DPAD_SEGMENT_MIN >= 64 && Sizes.DPAD_OK_MIN >= 72 && Sizes.KEY_HEIGHT >= Sizes.MIN_TOUCH && Sizes.TV_CARD_MIN >= 72)
        assertTrue(Motion.MAX_MS in 200..300)
        assertTrue(Motion.SHORT_MS in 200..300 && Motion.MEDIUM_MS in 200..300 && Motion.SHORT_MS <= Motion.MEDIUM_MS && Motion.MEDIUM_MS <= Motion.MAX_MS) // semua transisi 200–300 ms
        assertEquals(0.96f, Motion.PRESS_SCALE)
        assertEquals(50L, Motion.STAGGER_MS)
        assertTrue(Motion.STAGGER_MAX_ITEMS in 8..10)
        assertEquals(500L, Motion.POWER_HOLD_MS)
        assertTrue(Sizes.MIN_GAP >= 8)
    }

    @Test fun lightAndDarkSchemesDiffer() = assertTrue(Palette.LIGHT.background != Palette.DARK.background && Palette.LIGHT.primary != Palette.DARK.primary)

    // Sakelar "Kontras tinggi" harus benar-benar memberi palet AAA (sebelumnya sakelar tersimpan tetapi tidak berefek).
    @Test fun highContrastSchemesMeetAaaForText() {
        for ((name, s) in mapOf("terang-HC" to PaletteHc.LIGHT, "gelap-HC" to PaletteHc.DARK)) {
            val pairs = mapOf(
                "onBackground/background" to (s.onBackground to s.background), "onSurface/surface" to (s.onSurface to s.surface),
                "onSurfaceVariant/surface" to (s.onSurfaceVariant to s.surface), "onSurfaceVariant/background" to (s.onSurfaceVariant to s.background),
                "onPrimary/primary" to (s.onPrimary to s.primary), "onPrimaryContainer/primaryContainer" to (s.onPrimaryContainer to s.primaryContainer),
                "onError/error" to (s.onError to s.error), "onSurface/primaryContainer" to (s.onSurface to s.primaryContainer),
                "success/surface" to (s.success to s.surface), "warning/surface" to (s.warning to s.surface), "error/surface" to (s.error to s.surface),
                "error/background" to (s.error to s.background), "primary/surface" to (s.primary to s.surface), "primary/background" to (s.primary to s.background),
            )
            for ((label, p) in pairs) assertTrue(Contrast.ratio(p.first, p.second) >= Contrast.TEXT_HC_MIN, "$name $label = ${Contrast.ratio(p.first, p.second)}")
            assertTrue(Contrast.ratio(s.outline, s.surface) >= Contrast.ICON_HC_MIN, "$name outline/surface")
            assertTrue(Contrast.ratio(s.outline, s.background) >= Contrast.ICON_HC_MIN, "$name outline/background")
            assertEquals(3, setOf(s.success, s.warning, s.error).size, name)
        }
    }

    @Test fun paletteForPicksHighContrastOnlyWhenAskedAndEveryPairIsAtLeastAsContrastyAsStandard() {
        assertEquals(Palette.LIGHT, paletteFor(dark = false, highContrast = false)); assertEquals(Palette.DARK, paletteFor(true, false))
        assertEquals(PaletteHc.LIGHT, paletteFor(false, true)); assertEquals(PaletteHc.DARK, paletteFor(true, true))
        for ((std, hc) in listOf(Palette.LIGHT to PaletteHc.LIGHT, Palette.DARK to PaletteHc.DARK)) {
            assertTrue(Contrast.ratio(hc.onBackground, hc.background) >= Contrast.ratio(std.onBackground, std.background))
            assertTrue(Contrast.ratio(hc.outline, hc.background) > Contrast.ratio(std.outline, std.background))
            assertTrue(Contrast.ratio(hc.onSurfaceVariant, hc.surface) > Contrast.ratio(std.onSurfaceVariant, std.surface))
        }
    }

    @Test fun navigationDirectionFollowsStackDepth() {
        assertEquals(NavDirection.FORWARD, NavDirection.of(1, 2)); assertEquals(NavDirection.BACK, NavDirection.of(3, 1))
        assertEquals(NavDirection.REPLACE, NavDirection.of(2, 2)) // mis. onboarding selesai: layar diganti, bukan didorong
    }
}

class MessageDurationTest {
    @Test fun messageIsOneSecond() { assertEquals(1_000L, Motion.MESSAGE_MS) }
}

class LayoutTest {
    @Test fun twoPaneOnlyWhenWideAndLandscape() {
        assertTrue(Layout.twoPane(891f, 411f))
        assertTrue(Layout.twoPane(1280f, 800f))
        assertFalse(Layout.twoPane(411f, 891f))
        assertFalse(Layout.twoPane(800f, 1280f))
        assertFalse(Layout.twoPane(600f, 600f))
        assertFalse(Layout.twoPane(568f, 320f)) // lebar < 600: tetap satu panel
    }
}
