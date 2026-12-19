package id.byremote.tv.driver.bthid

class KeyStroke(val modifier: Int, val keyCode: Int)

/** Hasil rencana mengetik: [strokes] untuk karakter ASCII yang bisa dikirim, [dropped] untuk yang dibuang (FR-BT-007). */
class TextPlan(val strokes: List<KeyStroke>, val dropped: List<String>) {
    val hasDroppedCharacters: Boolean get() = dropped.isNotEmpty()
}

/** Pemetaan ASCII → scancode keyboard US (HID Usage Tables, halaman Keyboard 0x07). */
object HidKeyboardText {
    private const val SHIFT = HidDescriptors.SHIFT_MODIFIER
    private const val KEY_A = 0x04
    private const val KEY_1 = 0x1E
    private const val KEY_0 = 0x27
    private const val KEY_ENTER = 0x28
    private const val KEY_TAB = 0x2B
    private const val KEY_SPACE = 0x2C

    private val SYMBOLS_NO_SHIFT = mapOf('-' to 0x2D, '=' to 0x2E, '[' to 0x2F, ']' to 0x30, '\\' to 0x31, ';' to 0x33, '\'' to 0x34, '`' to 0x35, ',' to 0x36, '.' to 0x37, '/' to 0x38)
    private val SYMBOLS_SHIFT = mapOf('_' to 0x2D, '+' to 0x2E, '{' to 0x2F, '}' to 0x30, '|' to 0x31, ':' to 0x33, '"' to 0x34, '~' to 0x35, '<' to 0x36, '>' to 0x37, '?' to 0x38)
    private const val SHIFTED_DIGITS = ")!@#$%^&*(" // Shift+0, Shift+1 … Shift+9

    fun strokeFor(c: Char): KeyStroke? = when {
        c in 'a'..'z' -> KeyStroke(0, KEY_A + (c - 'a'))
        c in 'A'..'Z' -> KeyStroke(SHIFT, KEY_A + (c - 'A'))
        c in '1'..'9' -> KeyStroke(0, KEY_1 + (c - '1'))
        c == '0' -> KeyStroke(0, KEY_0)
        c == ' ' -> KeyStroke(0, KEY_SPACE)
        c == '\n' -> KeyStroke(0, KEY_ENTER)
        c == '\t' -> KeyStroke(0, KEY_TAB)
        c in SYMBOLS_NO_SHIFT -> KeyStroke(0, SYMBOLS_NO_SHIFT.getValue(c))
        c in SYMBOLS_SHIFT -> KeyStroke(SHIFT, SYMBOLS_SHIFT.getValue(c))
        SHIFTED_DIGITS.indexOf(c) >= 0 -> SHIFTED_DIGITS.indexOf(c).let { KeyStroke(SHIFT, if (it == 0) KEY_0 else KEY_1 + it - 1) }
        else -> null
    }

    /**
     * Karakter unik (per code point, urutan kemunculan) yang tidak bisa diketik lewat HID, untuk peringatan di UI.
     * Emoji dihitung satu karakter, bukan dua surrogate; karakter kontrol ditulis `U+XXXX` agar terbaca.
     */
    fun unsupported(raw: String): List<String> {
        val out = LinkedHashSet<String>()
        val text = normalize(raw)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (cp <= 0xFFFF && strokeFor(cp.toChar()) != null) continue
            out += if (Character.isISOControl(cp)) "U+%04X".format(cp) else String(Character.toChars(cp))
        }
        return out.toList()
    }

    /** Padanan ASCII untuk karakter "pintar" hasil dikte/keyboard HP; yang tidak punya padanan dibiarkan (nanti dilewati dan dihitung). */
    private val ASCII_EQUIVALENT: Map<Int, String> = buildMap {
        for (c in "\u2018\u2019\u201A\u201B\u2032\u02BC") put(c.code, "'")
        for (c in "\u201C\u201D\u201E\u201F\u2033\u00AB\u00BB") put(c.code, "\"")
        for (c in "\u2010\u2011\u2012\u2013\u2014\u2015\u2212") put(c.code, "-")
        put(0x2026, "...")
        for (c in "\u00A0\u1680\u2000\u2001\u2002\u2003\u2004\u2005\u2006\u2007\u2008\u2009\u200A\u202F\u205F\u3000") put(c.code, " ")
        for (c in "\u200B\u200C\u200D\u2060\uFEFF") put(c.code, "") // tak terlihat: dibuang tanpa dihitung sebagai karakter yang hilang
        put(0x2028, "\n"); put(0x2029, "\n")
    }

    /** Ubah karakter pintar ke ASCII sebelum direncanakan. "\r\n" dan "\r" menjadi satu "\n". */
    fun normalize(text: String): String {
        if (text.all { it.code < 0x80 && it != '\r' }) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            when {
                cp == '\r'.code -> { if (i < text.length && text[i] == '\n') i++; sb.append('\n') }
                else -> ASCII_EQUIVALENT[cp]?.let { sb.append(it) } ?: sb.appendCodePoint(cp)
            }
        }
        return sb.toString()
    }

    fun plan(raw: String): TextPlan {
        val text = normalize(raw)
        val strokes = ArrayList<KeyStroke>()
        val dropped = ArrayList<String>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            val stroke = if (cp <= 0xFFFF) strokeFor(cp.toChar()) else null
            if (stroke != null) strokes.add(stroke) else dropped.add(String(Character.toChars(cp)))
        }
        return TextPlan(strokes, dropped)
    }
}
