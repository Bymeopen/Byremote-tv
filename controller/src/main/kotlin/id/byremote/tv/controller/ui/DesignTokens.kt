package id.byremote.tv.controller.ui

import kotlin.math.pow

/**
 * Token desain (satu sumber, PRD §10.1): skala spasi, radius, tipografi 3 tingkat, ukuran minimum, dan palet.
 * Berada di modul JVM supaya kontras dapat diuji tanpa Android; Compose hanya memetakan nilai ini.
 */
object Spacing {
    const val XS = 4
    const val S = 8
    const val M = 12
    const val L = 16
    const val XL = 24
    const val XXL = 32
    const val XXXL = 48
    val SCALE = listOf(XS, S, M, L, XL, XXL, XXXL)
}

object Radius {
    const val SMALL = 8
    const val MEDIUM = 16
    const val FULL = 999
}

/** Tiga tingkat tipografi (sp). */
object TypeScale {
    const val TITLE = 22
    const val BODY = 16
    const val LABEL = 12
}

object Sizes {
    /** Target sentuh minimum (NFR-A11Y-01) dan jarak minimum antar-target. */
    const val MIN_TOUCH = 48
    const val MIN_GAP = 8
    const val KEY_HEIGHT = 56
    const val DPAD_SEGMENT_MIN = 64
    const val DPAD_OK_MIN = 72
    const val TV_CARD_MIN = 72
    const val SHEET_PEEK = 72
    const val TOP_BAR = 56
}

object Motion {
    /** Animasi hanya umpan balik dan ≤200 ms; harus tetap berfungsi pada animator scale 0. */
    const val MAX_MS = 200
    /** Tahan Power (keputusan pemilik, ADR 0006). */
    const val POWER_HOLD_MS = 500L
    /** Umpan balik sentuh dan perubahan warna kecil. */
    const val SHORT_MS = 120
    /** Transisi layar, pemilihan, dan perubahan ukuran panel. Tidak pernah melebihi [MAX_MS]. */
    const val MEDIUM_MS = 200
    /** Skala tombol saat ditekan (pegas): cukup terasa, tidak mengubah tata letak (hanya transformasi gambar). */
    const val PRESS_SCALE = 0.94f
}

/** Arah perpindahan layar dari kedalaman tumpukan: maju = geser masuk dari kanan, mundur = dari kiri, ganti = pudar saja. */
enum class NavDirection {
    FORWARD, BACK, REPLACE;

    companion object {
        fun of(fromDepth: Int, toDepth: Int): NavDirection = when {
            toDepth > fromDepth -> FORWARD
            toDepth < fromDepth -> BACK
            else -> REPLACE
        }
    }
}

/** Warna ARGB 0xAARRGGBB. */
data class Scheme(
    val background: Long, val onBackground: Long,
    val surface: Long, val onSurface: Long, val onSurfaceVariant: Long,
    val primary: Long, val onPrimary: Long,
    val primaryContainer: Long, val onPrimaryContainer: Long,
    val error: Long, val onError: Long,
    val success: Long, val warning: Long, val outline: Long,
)

object Palette {
    // Mengikuti contoh desain pemilik (2026-11-18): latar gelap netral #0F1014, kartu #161A1E, permukaan tombol #202329, aksen biru #7CC4FF.
    // Terang: padanan biru tua. Tanpa ungu bawaan template, tanpa gradien.
    val LIGHT = Scheme(
        background = 0xFFF6F8FB, onBackground = 0xFF10141A,
        surface = 0xFFFFFFFF, onSurface = 0xFF10141A, onSurfaceVariant = 0xFF465060,
        primary = 0xFF0B5CAD, onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFE3EAF3, onPrimaryContainer = 0xFF0F1A2A,
        error = 0xFFB3261E, onError = 0xFFFFFFFF,
        success = 0xFF1B6E3A, warning = 0xFF8A5600, outline = 0xFF677282,
    )
    val DARK = Scheme(
        background = 0xFF0F1014, onBackground = 0xFFE8EBF0,
        surface = 0xFF161A1E, onSurface = 0xFFE8EBF0, onSurfaceVariant = 0xFFA9B1BC,
        primary = 0xFF7CC4FF, onPrimary = 0xFF06263F,
        primaryContainer = 0xFF202329, onPrimaryContainer = 0xFFE8EBF0,
        error = 0xFFFF8A80, onError = 0xFF4A0A05,
        success = 0xFF5BD98B, warning = 0xFFFFC857, outline = 0xFF6F7A87,
    )
}

object PaletteHc {
    // Kontras tinggi (AAA): teks ≥7:1, garis ≥4,5:1. Hitam/putih murni untuk latar dan teks utama, batas komponen selalu tegas.
    val LIGHT = Scheme(
        background = 0xFFFFFFFF, onBackground = 0xFF000000,
        surface = 0xFFFFFFFF, onSurface = 0xFF000000, onSurfaceVariant = 0xFF1F1F1F,
        primary = 0xFF00356B, onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFD6E6F7, onPrimaryContainer = 0xFF00101F,
        error = 0xFF8C0009, onError = 0xFFFFFFFF,
        success = 0xFF0B5A2A, warning = 0xFF6B3F00, outline = 0xFF000000,
    )
    val DARK = Scheme(
        background = 0xFF000000, onBackground = 0xFFFFFFFF,
        surface = 0xFF0A0A0A, onSurface = 0xFFFFFFFF, onSurfaceVariant = 0xFFF0F0F0,
        primary = 0xFFA8D8FF, onPrimary = 0xFF00131F,
        primaryContainer = 0xFF10304F, onPrimaryContainer = 0xFFFFFFFF,
        error = 0xFFFFB4AB, onError = 0xFF3B0000,
        success = 0xFF8EF0A8, warning = 0xFFFFD27A, outline = 0xFFFFFFFF,
    )
}

/** Memilih skema menurut mode gelap dan sakelar "Kontras tinggi". */
fun paletteFor(dark: Boolean, highContrast: Boolean): Scheme = when {
    highContrast -> if (dark) PaletteHc.DARK else PaletteHc.LIGHT
    else -> if (dark) Palette.DARK else Palette.LIGHT
}

object Contrast {
    private fun channel(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    fun luminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF).toInt(); val g = ((argb shr 8) and 0xFF).toInt(); val b = (argb and 0xFF).toInt()
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    /** Rasio kontras WCAG 2.x antara dua warna (1..21). */
    fun ratio(a: Long, b: Long): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    const val TEXT_MIN = 4.5
    const val ICON_MIN = 3.0
    const val TEXT_HC_MIN = 7.0
    const val ICON_HC_MIN = 4.5
}
