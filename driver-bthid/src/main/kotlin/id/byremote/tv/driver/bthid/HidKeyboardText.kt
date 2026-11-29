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
    fun unsupported(text: String): List<String> {
        val out = LinkedHashSet<String>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (cp <= 0xFFFF && strokeFor(cp.toChar()) != null) continue
            out += if (Character.isISOControl(cp)) "U+%04X".format(cp) else String(Character.toChars(cp))
        }
        return out.toList()
    }

    fun plan(text: String): TextPlan {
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
