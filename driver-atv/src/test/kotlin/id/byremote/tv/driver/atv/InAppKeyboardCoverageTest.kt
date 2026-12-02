package id.byremote.tv.driver.atv

import id.byremote.tv.controller.ui.InAppKeyboardLayout
import kotlin.test.Test
import kotlin.test.assertEquals

class InAppKeyboardCoverageTest {
    @Test fun everyCharacterOnTheInAppKeyboardCanBeTypedAsASingleAndroidKey() {
        val missing = InAppKeyboardLayout.allChars().filter { TypingKeys.codeFor(it) == null }
        assertEquals(emptyList<Char>(), missing)
    }
}
