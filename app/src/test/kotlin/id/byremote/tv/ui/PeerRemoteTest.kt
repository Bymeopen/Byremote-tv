package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.ui.BtDeviceKind
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemotePeer
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/** Layar Remote untuk perangkat Bluetooth bukan TV (ponsel/komputer): bahasa netral, tanpa "Tampil di TV", Pusat Input menonjol. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xxhdpi")
class PeerRemoteTest {
    @get:Rule val rule = createComposeRule()
    private val actions = FakeActions()
    private val down get() = States.ui(States.v2(Health.FAILED), States.hid(Health.FAILED), active = null)
    private fun show(state: RemoteUiState, peer: RemotePeer?) {
        rule.setContent { Themed { id.byremote.tv.ui.screens.RemoteScreen("POCO F4 GT", state, Settings(), NavMode.DPAD, false, 0, actions, peer = peer) } }
    }

    @Test fun phonePeerDisconnectedUsesNeutralBannerWithoutShowToTv() {
        show(down, RemotePeer("POCO F4 GT", BtDeviceKind.PHONE, false))
        rule.onNodeWithText(str(R.string.banner_peer_disconnected, "POCO F4 GT")).assertExists()
        rule.onNodeWithText(str(R.string.banner_disconnected)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.banner_show_to_tv)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.banner_reconnect)).performClick()
        assertTrue("reconnect" in actions.calls)
    }

    @Test fun phonePeerConnectedShowsNameAndOpensInputCenter() {
        show(States.ui(States.hid()), RemotePeer("Xiaomi 17", BtDeviceKind.PHONE, true))
        rule.onNodeWithText(str(R.string.info_peer_connected, "Xiaomi 17")).assertExists()
        rule.onNodeWithText(str(R.string.peer_input_center)).performClick()
        assertTrue("openInputCenter" in actions.calls)
    }

    @Test fun tvPeerKeepsTheOldBehaviour() {
        show(down, RemotePeer("Polytron", BtDeviceKind.TV, false))
        rule.onNodeWithText(str(R.string.banner_disconnected)).assertExists()
        rule.onNodeWithText(str(R.string.banner_show_to_tv)).assertExists()
        rule.onNodeWithText(str(R.string.peer_input_center)).assertDoesNotExist()
    }

    @Test fun noPeerKeepsTheOldBehaviour() {
        show(down, null)
        rule.onNodeWithText(str(R.string.banner_disconnected)).assertExists()
        rule.onNodeWithText(str(R.string.banner_show_to_tv)).assertExists()
    }
}
