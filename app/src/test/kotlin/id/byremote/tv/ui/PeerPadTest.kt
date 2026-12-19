package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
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

    @Test fun tvStillGetsTheOriginalDpadWithoutTheMouseSwitch() {
        val fake = FakeActions(); show(null, fake)
        assertTrue(rule.onAllNodesWithTextCount(str(id.byremote.tv.R.string.pad_mouse_mode)) == 0)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(t: String) = onAllNodes(androidx.compose.ui.test.hasText(t)).fetchSemanticsNodes().size
