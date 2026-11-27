package id.byremote.tv.controller.ui

/**
 * Tema warna tambahan (mockup `docs/ux/mockup/tema/`): Biru terang, Biru gelap, Krem, Zamrud, Senja.
 * Tiap tema = [Scheme] Material + [Tactile] yang diturunkan dari skema (bezel, tombol, sumur) supaya semua komponen taktil ikut berganti warna.
 * Power dan LED tetap oranye di semua tema (arti "Power" tetap sama). Mode kontras tinggi selalu memakai [PaletteHc] dan menimpa tema.
 * Semua pasangan teks/tanda diuji kontrasnya (`ThemesTest`): teks ≥4,5:1, komponen ≥3:1.
 */
object ThemePalettes {
    val BLUE_LIGHT = Scheme(
        background = 0xFFF2F3F5, onBackground = 0xFF141518,
        surface = 0xFFFFFFFF, onSurface = 0xFF141518, onSurfaceVariant = 0xFF565C67,
        primary = 0xFF1B6EF3, onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFE8F1FE, onPrimaryContainer = 0xFF0B3D91,
        error = 0xFFB3261E, onError = 0xFFFFFFFF,
        success = 0xFF1B6E3A, warning = 0xFF8A5600, outline = 0xFF747B88,
    )
    val BLUE_DARK = Scheme(
        background = 0xFF0E1014, onBackground = 0xFFECEEF3,
        surface = 0xFF1A1D24, onSurface = 0xFFECEEF3, onSurfaceVariant = 0xFF9AA2B0,
        primary = 0xFF5C9DFF, onPrimary = 0xFF0A1A33,
        primaryContainer = 0xFF1B2A45, onPrimaryContainer = 0xFFD6E4FF,
        error = 0xFFFF8A80, onError = 0xFF4A0A05,
        success = 0xFF5BD98B, warning = 0xFFFFC857, outline = 0xFF6B7280,
    )
    val CREAM = Scheme(
        background = 0xFFE9E2D3, onBackground = 0xFF2A2620,
        surface = 0xFFF6F1E6, onSurface = 0xFF2A2620, onSurfaceVariant = 0xFF5B5141,
        primary = 0xFFB8431A, onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFF4DFD3, onPrimaryContainer = 0xFF5A2008,
        error = 0xFFB3261E, onError = 0xFFFFFFFF,
        success = 0xFF1B6E3A, warning = 0xFF8A5600, outline = 0xFF7F735E,
    )
    val EMERALD = Scheme(
        background = 0xFFEBF3EE, onBackground = 0xFF10201A,
        surface = 0xFFFFFFFF, onSurface = 0xFF10201A, onSurfaceVariant = 0xFF4A6054,
        primary = 0xFF0B7F58, onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFDDF3E9, onPrimaryContainer = 0xFF053B28,
        error = 0xFFB3261E, onError = 0xFFFFFFFF,
        success = 0xFF1B6E3A, warning = 0xFF8A5600, outline = 0xFF6E8277,
    )
    val DUSK = Scheme(
        background = 0xFF14111D, onBackground = 0xFFF0EBFA,
        surface = 0xFF211C30, onSurface = 0xFFF0EBFA, onSurfaceVariant = 0xFFA59CBF,
        primary = 0xFFA98BFF, onPrimary = 0xFF1D0F44,
        primaryContainer = 0xFF2E2548, onPrimaryContainer = 0xFFE6DCFF,
        error = 0xFFFF8A93, onError = 0xFF4A0A10,
        success = 0xFF5BD98B, warning = 0xFFFFC857, outline = 0xFF70688A,
    )

    private const val WHITE = 0xFFFFFFFFL
    private const val BLACK = 0xFF000000L

    /** Campuran linier per kanal (alfa penuh). [t]=0 → [a], 1 → [b]. */
    internal fun mix(a: Long, b: Long, t: Double): Long {
        fun ch(shift: Int): Long = (((a shr shift) and 0xFF) * (1 - t) + ((b shr shift) and 0xFF) * t).toLong().coerceIn(0, 255)
        return 0xFF000000L or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Warna taktil dari skema; Power/LED/bayangan dari palet dasar Konsep A. */
    fun tactileFrom(s: Scheme, dark: Boolean): Tactile {
        val g = s.background
        return if (!dark) TactilePalette.LIGHT.copy(
            bezelTop = mix(g, WHITE, .35), bezelBottom = mix(g, s.onBackground, .10), bezelEdge = mix(g, s.onBackground, .25),
            wellTop = mix(g, s.onBackground, .12), wellBottom = mix(g, WHITE, .30),
            okTop = mix(s.surface, WHITE, .40), okBottom = mix(s.surface, s.onBackground, .12), okEdge = mix(s.surface, s.onBackground, .30), okText = s.onSurface,
            keyTop = mix(s.surface, WHITE, .25), keyBottom = mix(s.surface, s.onBackground, .10), keyEdge = mix(s.surface, s.onBackground, .30), keyText = s.onSurface,
            divider = mix(g, s.onBackground, .18), field = mix(g, s.onBackground, .10), fieldText = s.onSurfaceVariant, textDim = s.onSurfaceVariant,
            arrow = s.onSurfaceVariant, tick = mix(g, s.onBackground, .45), ground = g,
        ) else TactilePalette.DARK.copy(
            bezelTop = mix(s.surface, WHITE, .10), bezelBottom = mix(g, s.surface, .50), bezelEdge = mix(g, BLACK, .50),
            wellTop = mix(g, BLACK, .35), wellBottom = mix(s.surface, WHITE, .03),
            okTop = mix(s.surface, WHITE, .14), okBottom = mix(s.surface, BLACK, .10), okEdge = mix(g, BLACK, .50), okText = s.onSurface,
            keyTop = mix(s.surface, WHITE, .08), keyBottom = mix(s.surface, BLACK, .06), keyEdge = mix(g, BLACK, .50), keyText = s.onSurface,
            divider = mix(g, BLACK, .40), field = mix(g, BLACK, .30), fieldText = s.onSurfaceVariant, textDim = s.onSurfaceVariant,
            arrow = s.onSurfaceVariant, tick = mix(s.onSurfaceVariant, g, .45), ground = g,
        )
    }

    val TACTILE_BLUE_LIGHT = tactileFrom(BLUE_LIGHT, false)
    val TACTILE_BLUE_DARK = tactileFrom(BLUE_DARK, true)
    val TACTILE_CREAM = tactileFrom(CREAM, false)
    val TACTILE_EMERALD = tactileFrom(EMERALD, false)
    val TACTILE_DUSK = tactileFrom(DUSK, true)
}

/** Pemilihan tema: mode gelap, skema Material, dan palet taktil dari [ThemeMode] + sakelar kontras tinggi. */
object Themes {
    /** Tema bawaan (SYSTEM) mengikuti sistem; selain itu terang/gelap ditentukan temanya. */
    fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT, ThemeMode.BLUE_LIGHT, ThemeMode.CREAM, ThemeMode.EMERALD -> false
        ThemeMode.DARK, ThemeMode.BLUE_DARK, ThemeMode.DUSK -> true
    }

    fun scheme(mode: ThemeMode, dark: Boolean, highContrast: Boolean): Scheme = when {
        highContrast -> if (dark) PaletteHc.DARK else PaletteHc.LIGHT
        else -> when (mode) {
            ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK -> if (dark) Palette.DARK else Palette.LIGHT
            ThemeMode.BLUE_LIGHT -> ThemePalettes.BLUE_LIGHT
            ThemeMode.BLUE_DARK -> ThemePalettes.BLUE_DARK
            ThemeMode.CREAM -> ThemePalettes.CREAM
            ThemeMode.EMERALD -> ThemePalettes.EMERALD
            ThemeMode.DUSK -> ThemePalettes.DUSK
        }
    }

    fun tactile(mode: ThemeMode, dark: Boolean, highContrast: Boolean): Tactile = when {
        highContrast -> if (dark) TactilePalette.HC_DARK else TactilePalette.HC_LIGHT
        else -> when (mode) {
            ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK -> if (dark) TactilePalette.DARK else TactilePalette.LIGHT
            ThemeMode.BLUE_LIGHT -> ThemePalettes.TACTILE_BLUE_LIGHT
            ThemeMode.BLUE_DARK -> ThemePalettes.TACTILE_BLUE_DARK
            ThemeMode.CREAM -> ThemePalettes.TACTILE_CREAM
            ThemeMode.EMERALD -> ThemePalettes.TACTILE_EMERALD
            ThemeMode.DUSK -> ThemePalettes.TACTILE_DUSK
        }
    }

    /**
     * Warna wadah tonal tinggi (dialog, panel menonjol): primaryContainer bila teks beraksen (TextButton = primary) di atasnya terbaca (>=4,5:1),
     * jika tidak (mis. Biru terang, Krem, Zamrud) pakai warna kartu. Tanpa ini tombol teks dialog gagal kontras pada tema terang baru.
     */
    fun containerHigh(s: Scheme): Long = if (Contrast.ratio(s.primary, s.primaryContainer) >= Contrast.TEXT_MIN) s.primaryContainer else s.surface

    /** Tiga warna pratinjau (latar, permukaan, aksen) untuk pemilih tema; SYSTEM ditampilkan terbelah terang/gelap oleh UI. */
    fun preview(mode: ThemeMode): Triple<Long, Long, Long> {
        val s = scheme(mode, isDark(mode, false), false)
        return Triple(s.background, s.surface, s.primary)
    }
}
