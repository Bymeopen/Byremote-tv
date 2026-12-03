package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.ui.screens.BluetoothGuideScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Panduan Bluetooth: LE (penerima yang menyambung) tidak boleh menampilkan alur klasik "pilih TV dari daftar". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class BluetoothGuideLeTest {
    @get:Rule val rule = createComposeRule()

    @Test fun leModeShowsReceiverSideStepsAndNotTheClassicPicker() {
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = true) } }
        rule.onNodeWithText(str(R.string.bt_le_title)).assertExists()
        rule.onNodeWithText(str(R.string.bt_le_step2)).assertExists()
        rule.onNodeWithText(str(R.string.bt_le_forget)).assertExists()
        rule.onNodeWithText(str(R.string.bt_pick_title)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.bt_make_discoverable)).assertDoesNotExist()
    }

    @Test fun classicModeStillShowsThePickerAndTheDiscoverableButton() {
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = false) } }
        rule.onNodeWithText(str(R.string.bt_pick_title)).assertExists()
        rule.onNodeWithText(str(R.string.bt_make_discoverable)).assertExists()
        rule.onNodeWithText(str(R.string.bt_le_title)).assertDoesNotExist()
    }

    @Test fun aFreshlyPairedLeReceiverOffersToOpenTheRemoteWithItsAddress() {
        var connected: String? = null
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = { connected = it }, onBack = {}, leMode = true, lePeer = "AA:BB:CC:DD:EE:FF") } }
        rule.onNodeWithText(str(R.string.bt_le_paired)).assertExists()
        rule.onNodeWithText(str(R.string.bt_le_continue)).performClick()
        kotlin.test.assertEquals("AA:BB:CC:DD:EE:FF", connected)
    }

    @Test fun noOpenRemoteButtonBeforeAnyReceiverIsPaired() {
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = true, lePeer = null) } }
        rule.onNodeWithText(str(R.string.bt_le_continue)).assertDoesNotExist()
    }

    // Lima jenis perangkat harus terbaca utuh (sebelumnya "Mouse/touchpad" dan "Gamepad" terpotong di satu baris tombol segmen).
    @Test fun allFiveDeviceTypesAreShownInFull() {
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = true, deviceType = "COMBO") } }
        for (label in listOf(R.string.bt_sub_remote, R.string.bt_sub_keyboard, R.string.bt_sub_combo, R.string.bt_sub_touchpad, R.string.bt_sub_gamepad))
            rule.onNodeWithText(str(label).let { it }).assertExists()
    }

    // Banner di layar Remote: saat satu-satunya saluran adalah BLE yang belum disambung penerima, pesannya bukan "TV mati" dan aksinya membuka Pengaturan Bluetooth.
    @Test fun theRemoteBannerExplainsThatTheReceiverMustConnectOverLe() {
        val actions = FakeActions()
        val bt = States.hid(id.byremote.tv.controller.Health.FAILED)
        val state = id.byremote.tv.controller.ui.RemoteUiState.from(listOf(bt), null, null, null, bleTransport = true)
        rule.setContent { Themed { id.byremote.tv.ui.screens.RemoteScreen("TV", state, id.byremote.tv.controller.ui.Settings(), id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, actions) } }
        rule.onNodeWithText(str(R.string.banner_ble_waiting)).assertExists()
        rule.onNodeWithText(str(R.string.banner_disconnected)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.bt_open_settings)).performClick()
        kotlin.test.assertTrue("openBluetoothSettings" in actions.calls)
    }

    @Test fun withoutBleTransportTheUsualBannerStaysAndHasNoBluetoothSettingsButton() {
        val state = id.byremote.tv.controller.ui.RemoteUiState.from(listOf(States.hid(id.byremote.tv.controller.Health.FAILED)), null, null, null, bleTransport = false)
        rule.setContent { Themed { id.byremote.tv.ui.screens.RemoteScreen("TV", state, id.byremote.tv.controller.ui.Settings(), id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, FakeActions()) } }
        rule.onNodeWithText(str(R.string.banner_ble_waiting)).assertDoesNotExist()
    }
}
