package id.byremote.tv.driver.bthid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HidKeyboardTextTest {
    private fun stroke(c: Char) = HidKeyboardText.strokeFor(c)!!.let { it.modifier to it.keyCode }
    private val shift = HidDescriptors.SHIFT_MODIFIER

    @Test fun unsupportedListsUniqueCodePointsInOrderWithEmojiAsOneAndControlsReadable() {
        assertEquals(listOf("é", "ö", "😀"), HidKeyboardText.unsupported("héllo wörld 😀 é"))
        assertEquals(listOf("U+0001"), HidKeyboardText.unsupported("a\u0001b"))
        assertEquals(emptyList(), HidKeyboardText.unsupported("Halo, dunia!\n\t~`|"))
        assertEquals(emptyList(), HidKeyboardText.unsupported(""))
    }

    @Test fun lettersAndDigits() {
        assertEquals(0 to 0x04, stroke('a'))
        assertEquals(0 to 0x1D, stroke('z'))
        assertEquals(shift to 0x04, stroke('A'))
        assertEquals(0 to 0x1E, stroke('1'))
        assertEquals(0 to 0x26, stroke('9'))
        assertEquals(0 to 0x27, stroke('0'))
    }

    @Test fun whitespaceAndControl() {
        assertEquals(0 to 0x2C, stroke(' '))
        assertEquals(0 to 0x28, stroke('\n'))
        assertEquals(0 to 0x2B, stroke('\t'))
    }

    @Test fun shiftedDigitsGiveSymbolsOnUsLayout() {
        assertEquals(shift to 0x1E, stroke('!'))
        assertEquals(shift to 0x1F, stroke('@'))
        assertEquals(shift to 0x26, stroke('('))
        assertEquals(shift to 0x27, stroke(')'))
    }

    @Test fun punctuation() {
        assertEquals(0 to 0x38, stroke('/'))
        assertEquals(shift to 0x38, stroke('?'))
        assertEquals(0 to 0x2D, stroke('-'))
        assertEquals(shift to 0x2D, stroke('_'))
        assertEquals(0 to 0x33, stroke(';'))
        assertEquals(shift to 0x33, stroke(':'))
        assertEquals(0 to 0x36, stroke(','))
        assertEquals(0 to 0x37, stroke('.'))
    }

    @Test fun everyPrintableAsciiHasAUniqueStroke() {
        val seen = HashSet<Pair<Int, Int>>()
        for (c in ' '..'~') {
            val s = HidKeyboardText.strokeFor(c)
            assertTrue(s != null, "tidak ada pemetaan untuk '$c'")
            assertTrue(seen.add(s.modifier to s.keyCode), "'$c' bertabrakan dengan karakter lain")
            assertTrue(s.keyCode in 0x04..0x38, "scancode di luar rentang untuk '$c'")
        }
    }

    // FR-BT-007: non-ASCII dibuang dengan peringatan.
    @Test fun nonAsciiIsDroppedAndReported() {
        val plan = HidKeyboardText.plan("héllo wörld 😀")
        assertTrue(plan.hasDroppedCharacters)
        assertEquals(listOf('é', 'ö', '\uD83D', '\uDE00'), plan.dropped)
        assertEquals("hllo wrld ".length, plan.strokes.size)
        assertFalse(HidKeyboardText.plan("plain").hasDroppedCharacters)
        assertNull(HidKeyboardText.strokeFor('é'))
    }
}
