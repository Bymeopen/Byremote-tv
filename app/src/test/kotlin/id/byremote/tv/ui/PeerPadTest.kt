package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import id.byremote.tv.controller.ui.BtDeviceKind
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemotePeer
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.screens.RemoteScreen
import id.byremote.tv.ui.theme.ByremoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/** Permintaan pengguna 19 Des: layar utama perangkat bukan TV tetap berupa layar luar yang sama; pad di tengah menjadi mouse, tombol arah tetap di tepi. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class PeerPadTest {
    @get:Rule val rule = createComposeRule()
    private val phone = RemotePeer("Xiaomi 17", BtDeviceKind.PHONE, true)
    private fun str(id: Int) = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun show(peer: RemotePeer?, fake: FakeActions) = rule.setContent {
        ByremoteTheme(Settings()) {
            RemoteScreen("Xiaomi 17", States.ui(States.v2(), States.hid(), States.ir()), Settings(), NavMode.DPAD, false, 0, fake, sheetModel = id.byremote.tv.controller.ui.KeyboardSheetModel(), peer = peer)
        }
    }

    @Test fun nonTvPeerShowsTheMouseModeSwitchOnTheMainScreenAndTheSamePadAsMouse() {
        val fake = FakeActions(); show(phone, fake)
        rule.onNodeWithText(str(id.byremote.tv.R.string.pad_mouse_mode)).assertIsDisplayed()
        rule.onNodeWithText(str(id.byremote.tv.R.string.pad_hint_mouse)).assertIsDisplayed() // pad utama berbahasa mouse
    }

    @Test fun mouseSwitchStaysVisibleButDisabledWithAReasonWhenHidIsNotConnected() {
        val fake = FakeActions()
        rule.setContent {
            ByremoteTheme(Settings()) {
                RemoteScreen("Xiaomi 17", States.ui(States.v2()), Settings(), NavMode.DPAD, false, 0, fake, sheetModel = id.byremote.tv.controller.ui.KeyboardSheetModel(), peer = phone)
            }
        }
        rule.onNodeWithText(str(id.byremote.tv.R.string.pad_mouse_mode)).assertIsDisplayed()
        rule.onNodeWithText(str(id.byremote.tv.R.string.reason_needs_bluetooth)).assertIsDisplayed()
        // TalkBack membaca sakelar (bukan tombol) dan statusnya nonaktif.
        rule.onNode(androidx.compose.ui.test.isToggleable()).assertIsNotEnabled()
        rule.onNode(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Switch)).assertExists()
    }

    @Test fun mouseSwitchIsAToggleableSwitchWhenHidIsConnected() {
        val fake = FakeActions(); show(phone, fake)
        rule.onNode(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Switch)).assertIsEnabled().assertIsOn()
    }

    private fun pad(id: Int) = rule.onNode(hasContentDescription(str(id)))

    @Test fun swipingTheMousePadMovesTheCursorAndTappingClicks() {
        val fake = FakeActions(); show(phone, fake)
        pad(id.byremote.tv.R.string.pad_hint_mouse).performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertTrue(fake.calls.any { it.startsWith("mouse:") && !it.startsWith("mouseC") && !it.startsWith("mouseR") }, fake.calls.toString())
        assertTrue(fake.pressed.isEmpty(), fake.pressed.toString()) // gerak mouse bukan tombol arah
        pad(id.byremote.tv.R.string.pad_hint_mouse).performTouchInput { click() }
        rule.waitForIdle()
        assertTrue("mouseClick" in fake.calls, fake.calls.toString())
    }

    @Test fun mouseSwitchOffTurnsThePadBackIntoArrowKeys() {
        val fake = FakeActions(); show(phone, fake)
        rule.onNodeWithText(str(id.byremote.tv.R.string.pad_mouse_mode)).performClick(); rule.waitForIdle()
        rule.onNodeWithText(str(id.byremote.tv.R.string.pad_hint)).assertIsDisplayed()
        pad(id.byremote.tv.R.string.pad_hint).performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertTrue(fake.pressed.isNotEmpty(), "sapuan di mode panah harus menekan tombol arah")
        assertTrue(fake.calls.none { it.startsWith("mouse:") }, fake.calls.toString())
        pad(id.byremote.tv.R.string.pad_hint).performTouchInput { click() }; rule.waitForIdle()
        assertTrue("mouseClick" !in fake.calls) // ketuk di mode panah = OK, bukan klik mouse
    }

    @Test fun tvStillGetsTheOriginalDpadWithoutTheMouseSwitch() {
        val fake = FakeActions(); show(null, fake)
        assertTrue(rule.onAllNodesWithTextCount(str(id.byremote.tv.R.string.pad_mouse_mode)) == 0)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(t: String) = onAllNodes(androidx.compose.ui.test.hasText(t)).fetchSemanticsNodes().size
