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

/** Radius bertingkat (UXR-104): kolom 8, chip 12, tombol/kartu kecil 16, kartu 24, panel/dialog 28, kapsul penuh hanya untuk aksi utama. */
object Radius {
    const val SMALL = 8
    const val CHIP = 12
    const val MEDIUM = 16
    const val LARGE = 24
    const val XL = 28
    const val FULL = 999
}

/** Enam tingkat tipografi (sp), ADR 0008: judul, subjudul baris, isi, label, keterangan, label mono. Urut menurun dan berbeda. */
object TypeScale {
    const val TITLE = 22
    const val SUBTITLE = 16
    const val BODY = 14
    const val LABEL = 13
    const val CAPTION = 12
    const val MONO = 11
    val LEVELS = listOf(TITLE, SUBTITLE, BODY, LABEL, CAPTION, MONO)
}

object Sizes {
    /** Target sentuh minimum (NFR-A11Y-01) dan jarak minimum antar-target. */
    const val MIN_TOUCH = 48
    const val MIN_GAP = 8
    const val KEY_HEIGHT = 48
    /** Tinggi gambar tombol remote (UXR-105): lebih kecil dari area sentuh KEY_HEIGHT/MIN_TOUCH yang tetap 48 dp. */
    const val KEY_VISUAL = 44
    const val DPAD_SEGMENT_MIN = 64
    const val DPAD_OK_MIN = 72
    const val TV_CARD_MIN = 72
    const val SHEET_PEEK = 72
    const val TOP_BAR = 48
}

object Motion {
    /** Lama pesan sementara (Snackbar) tampil: 1 detik (permintaan pemilik). */
    const val MESSAGE_MS = 1_000L
    /** Transisi 200–300 ms (arahan motion terbaru; menggantikan batas lama 200 ms). Harus tetap berfungsi pada animator scale 0. */
    const val MAX_MS = 300
    /** Tahan Power (keputusan pemilik, ADR 0006). */
    const val POWER_HOLD_MS = 500L
    /** Perubahan keadaan kecil (warna, garis tepi, kilau): batas bawah rentang 200–300 ms. */
    const val SHORT_MS = 200
    /** Transisi layar, pemilihan, dan perubahan ukuran panel. Tidak pernah melebihi [MAX_MS]. */
    const val MEDIUM_MS = 240
    /** Skala tombol saat ditekan (pegas): cukup terasa, tidak mengubah tata letak (hanya transformasi gambar). */
    const val PRESS_SCALE = 0.96f
    /** Pegas kembali dari tekan (sedikit membal) dan kekakuannya (Spring.StiffnessMedium = 400). */
    const val PRESS_DAMPING = 0.6f
    const val PRESS_STIFFNESS = 400f
    /** Jeda masuk per item daftar/kisi dan jumlah item pertama yang di-stagger (selebihnya langsung tampil). */
    const val STAGGER_MS = 50L
    const val STAGGER_MAX_ITEMS = 8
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
    // Konsep A "Perangkat" (PRD-UIUX-v2 §3A, ADR 0009). Terang = krem hangat; gelap = graphite. Aksen utama netral (tinta); oranye hanya untuk Power dan LED (lihat Tactile).
    // Nilai sudah dikoreksi agar lulus kontras (teks ≥4,5:1, komponen ≥3:1); nilai mockup awal gagal pada label mono, teks redup, placeholder, dan segitiga arah.
    val LIGHT = Scheme(
        background = 0xFFE4E0D7, onBackground = 0xFF2B2924,
        surface = 0xFFEFECE5, onSurface = 0xFF2B2924, onSurfaceVariant = 0xFF5C584F,
        primary = 0xFF2B2924, onPrimary = 0xFFF4F1EA,
        primaryContainer = 0xFFF4F1EA, onPrimaryContainer = 0xFF2B2924,
        error = 0xFFB3261E, onError = 0xFFFFFFFF,
        success = 0xFF1B6E3A, warning = 0xFF8A5600, outline = 0xFF7C786E,
    )
    val DARK = Scheme(
        background = 0xFF1E1F22, onBackground = 0xFFE8E6E1,
        surface = 0xFF26272B, onSurface = 0xFFE8E6E1, onSurfaceVariant = 0xFFAAA7A0,
        primary = 0xFFE8E6E1, onPrimary = 0xFF1E1F22,
        primaryContainer = 0xFF393A3F, onPrimaryContainer = 0xFFE8E6E1,
        error = 0xFFFF8A80, onError = 0xFF4A0A05,
        success = 0xFF5BD98B, warning = 0xFFFFC857, outline = 0xFF77746E,
    )
}

/**
 * Warna komponen taktil Konsep A yang tidak ada di Material: bezel/sumur cincin, tombol OK, tombol biasa, tuas, kolom ketik, Power, LED.
 * [raised] false = datar (mode kontras tinggi): tanpa gradien dan bayangan, batas tegas. Gradien: *Top* di atas, *Bottom* di bawah.
 */
data class Tactile(
    val raised: Boolean,
    val bezelTop: Long, val bezelBottom: Long, val bezelEdge: Long,
    val wellTop: Long, val wellBottom: Long,
    val okTop: Long, val okBottom: Long, val okEdge: Long, val okText: Long,
    val keyTop: Long, val keyBottom: Long, val keyEdge: Long, val keyText: Long,
    val divider: Long, val field: Long, val fieldText: Long, val textDim: Long,
    val arrow: Long, val tick: Long,
    val powerTop: Long, val powerBottom: Long, val powerEdge: Long, val powerIcon: Long, val led: Long,
    /** Bayangan jatuh (ARGB) dan highlight tepi atas. */
    val shadow: Long, val highlight: Long,
    /** Latar yang dipakai untuk menghitung kontras teks/tanda di atasnya. */
    val ground: Long,
)

object TactilePalette {
    val LIGHT = Tactile(
        raised = true,
        bezelTop = 0xFFF2EFE8, bezelBottom = 0xFFD3CFC5, bezelEdge = 0xFFBDB8AC,
        wellTop = 0xFFCFCBC1, wellBottom = 0xFFE9E6DE,
        okTop = 0xFFFBF9F4, okBottom = 0xFFDAD6CC, okEdge = 0xFFB9B4A8, okText = 0xFF2B2924,
        keyTop = 0xFFF4F1EA, keyBottom = 0xFFDEDACF, keyEdge = 0xFFB9B4A8, keyText = 0xFF4A463E,
        divider = 0xFFC9C4B8, field = 0xFFD6D2C8, fieldText = 0xFF54504A, textDim = 0xFF5C584F,
        arrow = 0xFF5C584F, tick = 0xFF8A8579,
        powerTop = 0xFFF26B35, powerBottom = 0xFFD9501C, powerEdge = 0xFFA83A12, powerIcon = 0xFFFFFFFF, led = 0xFFD9501C,
        shadow = 0x38000000, highlight = 0xFFFFFFFF, ground = 0xFFE4E0D7,
    )
    val DARK = Tactile(
        raised = true,
        bezelTop = 0xFF3C3D42, bezelBottom = 0xFF2A2B2E, bezelEdge = 0xFF101113,
        wellTop = 0xFF18191B, wellBottom = 0xFF2D2E32,
        okTop = 0xFF44454A, okBottom = 0xFF2E2F33, okEdge = 0xFF111214, okText = 0xFFE8E6E1,
        keyTop = 0xFF393A3F, keyBottom = 0xFF2A2B2E, keyEdge = 0xFF111214, keyText = 0xFFCFCCC5,
        divider = 0xFF141517, field = 0xFF151618, fieldText = 0xFF8E8B84, textDim = 0xFF8E8B84,
        arrow = 0xFF8E8B84, tick = 0xFF5C5D63,
        powerTop = 0xFFF26B35, powerBottom = 0xFFD9501C, powerEdge = 0xFF7A2A0A, powerIcon = 0xFFFFFFFF, led = 0xFFFF6A2B,
        shadow = 0x8C000000, highlight = 0x1AFFFFFF, ground = 0xFF1E1F22,
    )
    // Kontras tinggi: datar, batas penuh (outline), tanpa bayangan sebagai pembeda.
    val HC_LIGHT = Tactile(
        raised = false,
        bezelTop = 0xFFFFFFFF, bezelBottom = 0xFFFFFFFF, bezelEdge = 0xFF000000,
        wellTop = 0xFFFFFFFF, wellBottom = 0xFFFFFFFF,
        okTop = 0xFFD6E6F7, okBottom = 0xFFD6E6F7, okEdge = 0xFF000000, okText = 0xFF000000,
        keyTop = 0xFFFFFFFF, keyBottom = 0xFFFFFFFF, keyEdge = 0xFF000000, keyText = 0xFF000000,
        divider = 0xFF000000, field = 0xFFFFFFFF, fieldText = 0xFF1F1F1F, textDim = 0xFF1F1F1F,
        arrow = 0xFF000000, tick = 0xFF000000,
        powerTop = 0xFFA83A12, powerBottom = 0xFFA83A12, powerEdge = 0xFF000000, powerIcon = 0xFFFFFFFF, led = 0xFFA83A12,
        shadow = 0x00000000, highlight = 0x00000000, ground = 0xFFFFFFFF,
    )
    val HC_DARK = Tactile(
        raised = false,
        bezelTop = 0xFF000000, bezelBottom = 0xFF000000, bezelEdge = 0xFFFFFFFF,
        wellTop = 0xFF000000, wellBottom = 0xFF000000,
        okTop = 0xFF10304F, okBottom = 0xFF10304F, okEdge = 0xFFFFFFFF, okText = 0xFFFFFFFF,
        keyTop = 0xFF0A0A0A, keyBottom = 0xFF0A0A0A, keyEdge = 0xFFFFFFFF, keyText = 0xFFFFFFFF,
        divider = 0xFFFFFFFF, field = 0xFF000000, fieldText = 0xFFF0F0F0, textDim = 0xFFF0F0F0,
        arrow = 0xFFFFFFFF, tick = 0xFFFFFFFF,
        powerTop = 0xFFFF8A55, powerBottom = 0xFFFF8A55, powerEdge = 0xFFFFFFFF, powerIcon = 0xFF000000, led = 0xFFFF8A55,
        shadow = 0x00000000, highlight = 0x00000000, ground = 0xFF000000,
    )
}

fun tactileFor(dark: Boolean, highContrast: Boolean): Tactile = when {
    highContrast -> if (dark) TactilePalette.HC_DARK else TactilePalette.HC_LIGHT
    else -> if (dark) TactilePalette.DARK else TactilePalette.LIGHT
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

/** Tata letak adaptif (HP kecil, HP lanskap, lipat, tablet). Murni agar bisa diuji di JVM. */
object Layout {
    /** Lebar maksimal isi layar sekunder dan onboarding; di atasnya isi dipusatkan. */
    const val CONTENT_MAX_DP = 640
    /** Lebar maksimal kolom Remote satu panel (tablet potret): remote fisik tidak melebar. */
    const val REMOTE_COLUMN_MAX_DP = 560
    /** Lebar maksimal Remote dua panel. */
    const val REMOTE_TWO_PANE_MAX_DP = 1040
    const val TWO_PANE_MIN_WIDTH_DP = 600
    /** Dua panel (kontrol kiri, panel angka/ketik kanan) hanya bila lebar cukup dan bentuknya melebar. */
    fun twoPane(widthDp: Float, heightDp: Float): Boolean = widthDp >= TWO_PANE_MIN_WIDTH_DP && widthDp >= heightDp * 1.15f
}
