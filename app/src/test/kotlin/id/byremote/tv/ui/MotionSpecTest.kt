package id.byremote.tv.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import id.byremote.tv.controller.ui.Motion
import id.byremote.tv.ui.theme.LocalReducedMotion
import id.byremote.tv.ui.theme.MotionSpec
import id.byremote.tv.ui.theme.staggerIn
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MotionSpecTest {
    @get:Rule val rule = createComposeRule()

    @Test fun staggerStepsFiftyMsAndStopsAfterTheCap() {
        assertEquals(0L, MotionSpec.staggerDelayMs(0))
        assertEquals(50L, MotionSpec.staggerDelayMs(1))
        assertEquals(50L * (Motion.STAGGER_MAX_ITEMS - 1), MotionSpec.staggerDelayMs(Motion.STAGGER_MAX_ITEMS - 1))
        assertNull(MotionSpec.staggerDelayMs(Motion.STAGGER_MAX_ITEMS)) // daftar panjang: sisanya langsung tampil
        assertNull(MotionSpec.staggerDelayMs(-1))
    }

    @Test fun easingEntersFastAndLeavesSlowlyEndingFast() {
        // Ease-out sudah >50% di separuh waktu; ease-in masih <50% di separuh waktu.
        assertTrue(MotionSpec.EaseOut.transform(0.5f) > 0.5f)
        assertTrue(MotionSpec.EaseIn.transform(0.5f) < 0.5f)
        assertEquals(0f, MotionSpec.EaseOut.transform(0f)); assertEquals(1f, MotionSpec.EaseOut.transform(1f), 1e-4f)
    }

    @Test fun staggeredItemsAllAppearAndStayReachableAfterTheAnimation() {
        rule.setContent { Column { for (i in 0 until 12) Text("item$i", Modifier.staggerIn(i)) } }
        rule.waitForIdle()
        for (i in 0 until 12) rule.onNodeWithText("item$i").assertIsDisplayed()
    }

    @Test fun reducedMotionSkipsTheEntranceAnimation() {
        rule.mainClock.autoAdvance = false
        rule.setContent { CompositionLocalProvider(LocalReducedMotion provides true) { Text("langsung", Modifier.staggerIn(7)) } }
        rule.onNodeWithText("langsung").assertIsDisplayed() // tanpa menunggu jeda 350 ms
    }
}
