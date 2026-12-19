package id.byremote.tv.driver.bthid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HidSmartCharsTest {
    private fun codes(s: String) = HidKeyboardText.plan(s).strokes.map { it.modifier to it.keyCode }

    @Test fun curlyApostropheAndQuotesBecomeAscii() {
        assertEquals(codes("don't \"ok\""), codes("don\u2019t \u201Cok\u201D"))
        assertFalse(HidKeyboardText.plan("don\u2019t \u201Cok\u201D").hasDroppedCharacters)
    }

    @Test fun dashesBecomeHyphen() {
        assertEquals(codes("a-b-c-d"), codes("a\u2013b\u2014c\u2212d"))
    }

    @Test fun ellipsisBecomesThreeDots() {
        assertEquals(codes("tunggu..."), codes("tunggu\u2026"))
    }

    @Test fun nonBreakingSpaceBecomesSpaceAndZeroWidthIsInvisible() {
        assertEquals(codes("a b"), codes("a\u00A0b"))
        val p = HidKeyboardText.plan("a\u200Bb")
        assertEquals(2, p.strokes.size)
        assertFalse(p.hasDroppedCharacters)
    }

    @Test fun crlfBecomesSingleEnter() {
        assertEquals(codes("a\nb"), codes("a\r\nb"))
        assertEquals(codes("a\nb"), codes("a\rb"))
    }

    @Test fun trulyUnsupportedStillCountedAfterMapping() {
        val p = HidKeyboardText.plan("caf\u00E9 \u2018x\u2019 \uD83D\uDE00")
        assertEquals(listOf("\u00E9", "\uD83D\uDE00"), p.dropped)
        assertEquals(listOf("\u00E9", "\uD83D\uDE00"), HidKeyboardText.unsupported("caf\u00E9 \u2018x\u2019 \uD83D\uDE00"))
    }

    @Test fun plainAsciiIsUntouched() {
        val s = "Hello, World! 123 {}[]<>~`|\\"
        assertTrue(HidKeyboardText.normalize(s) === s)
    }
}
