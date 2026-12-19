package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import id.byremote.tv.R
import id.byremote.tv.ui.screens.EnterOrDownKey
import id.byremote.tv.ui.theme.ByremoteTheme
import id.byremote.tv.controller.ui.Settings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Permintaan pengguna: ketukan = Enter, tahan = panah Bawah (dan Enter TIDAK ikut terkirim setelah tahan). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EnterOrDownKeyTest {
    @get:Rule val rule = createComposeRule()
    private val desc get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.cd_enter_hold)

    private fun setup(fake: FakeActions, enters: MutableList<String>) = rule.setContent {
        ByremoteTheme(Settings()) { EnterOrDownKey(true, {}, fake, androidx.compose.ui.Modifier, false, androidx.compose.ui.unit.Dp(48f)) { enters += "enter" } }
    }

    @Test fun aQuickTapIsEnter() {
        val fake = FakeActions(); val enters = ArrayList<String>(); setup(fake, enters)
        rule.onNodeWithContentDescription(desc).performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(listOf("enter"), enters)
    }

    @Test fun aLongPressStartsArrowDownAndDoesNotSendEnter() {
        val fake = FakeActions(); val enters = ArrayList<String>(); setup(fake, enters)
        rule.onNodeWithContentDescription(desc).performTouchInput { longClick(durationMillis = 700) }
        rule.waitForIdle()
        assertTrue(fake.calls.any { it == "holdStart:DOWN" }, fake.calls.toString())
        assertEquals(emptyList<String>(), enters)
    }

    @Test fun talkBackGetsAnArrowDownCustomActionBesideEnter() {
        val fake = FakeActions(); val enters = ArrayList<String>(); setup(fake, enters)
        val actions = rule.onNodeWithContentDescription(desc).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
        val down = actions.single { it.label == androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.cd_enter_action_down) }
        rule.runOnUiThread { down.action() }
        assertEquals(listOf(id.byremote.tv.controller.RemoteKey.DOWN), fake.pressed)
        assertEquals(emptyList<String>(), enters)
    }
    @Test fun releaseAfterAHoldStopsTheRepeatAndSendsNoEnter() {
        val fake = FakeActions(); val enters = ArrayList<String>(); setup(fake, enters)
        rule.onNodeWithContentDescription(desc).performTouchInput { longClick(durationMillis = 900) }
        rule.waitForIdle()
        val start = fake.calls.indexOf("holdStart:DOWN"); val end = fake.calls.lastIndexOf("holdEnd")
        assertTrue(start >= 0 && end > start, fake.calls.toString()) // pelepasan mengakhiri pengulangan
        assertEquals(emptyList<String>(), enters)
    }

    @Test fun aShortHoldBelowTheThresholdIsStillEnter() {
        val fake = FakeActions(); val enters = ArrayList<String>(); setup(fake, enters)
        rule.onNodeWithContentDescription(desc).performTouchInput { down(center); advanceEventTime(150); up() } // 150 ms < HOLD_INDICATOR_MS (400)
        rule.waitForIdle()
        assertEquals(listOf("enter"), enters)
        assertEquals("holdEnd", fake.calls.lastOrNull(), fake.calls.toString()) // pengulangan panah Bawah (bila sempat mulai) pasti dihentikan
    }

    @Test fun twoQuickTapsAreTwoEnters() {
        val fake = FakeActions(); val enters = ArrayList<String>(); setup(fake, enters)
        repeat(2) { rule.onNodeWithContentDescription(desc).performTouchInput { click() }; rule.waitForIdle() }
        assertEquals(listOf("enter", "enter"), enters)
    }
}
