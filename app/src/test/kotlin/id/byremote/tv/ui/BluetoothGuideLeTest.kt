package id.byremote.tv.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
        rule.onNodeWithText(str(R.string.bt_pick_title)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.bt_make_discoverable)).assertDoesNotExist()
    }

    @Test fun classicModeStillShowsThePickerAndTheDiscoverableButton() {
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = false) } }
        rule.onNodeWithText(str(R.string.bt_pick_title)).assertExists()
        rule.onNodeWithText(str(R.string.bt_make_discoverable)).assertExists()
        rule.onNodeWithText(str(R.string.bt_le_title)).assertDoesNotExist()
    }
}
