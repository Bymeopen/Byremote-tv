package id.byremote.tv.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.screens.AcActions
import id.byremote.tv.ui.screens.AcPhase
import id.byremote.tv.ui.screens.AcRemoteScreen
import id.byremote.tv.ui.screens.AcUi
import id.byremote.tv.ui.screens.BluetoothSettingsScreen
import id.byremote.tv.ui.screens.ChannelSwitch
import id.byremote.tv.ui.screens.PickerRoom
import id.byremote.tv.ui.screens.PickerTv
import id.byremote.tv.ui.screens.SendFileScreen
import id.byremote.tv.ui.screens.SettingsScreen
import id.byremote.tv.ui.screens.TvPickerScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Menyimpan tangkapan layar PNG ke build/screenshots untuk ditinjau manusia (bukan penegasan visual). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xxhdpi")
class ScreenshotDumpTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun settingsHub() {
        rule.setContent { Themed { SettingsScreen(Settings(), ChannelType.entries.map { ChannelSwitch(it, true) }, {}, { _, _ -> }, {}, {}, {}, {},
            onTvList = {}, onInputCenter = {}, onAc = {}, onSendFile = {}, onShortcuts = {}, onBluetoothSettings = {}) } }
        shot("01-pengaturan")
    }
    @Test fun bluetoothSettings() { rule.setContent { Themed { BluetoothSettingsScreen(Settings(), {}, {}, {}, {}) } }; shot("02-bluetooth") }
    @Test fun acBrands() { rule.setContent { Themed { AcRemoteScreen(AcUi(AcPhase.BRANDS, brands = listOf("Hisense" to 7, "Midea" to 21, "Gree" to 14, "Daikin" to 28, "AUX" to 5)), AcActions(), {}) } }; shot("03-ac-merek") }
    @Test fun acScan() { rule.setContent { Themed { AcRemoteScreen(AcUi(AcPhase.SCAN, scanTotal = 211, scanIndex = 3, scanLabel = "Hisense DG11J1-99", scanning = true), AcActions(), {}) } }; shot("04-ac-pindai") }
    @Test fun acControl() {
        rule.setContent { Themed { AcRemoteScreen(AcUi(AcPhase.CONTROL, modelLabel = "Hisense DG11J1-99", modes = listOf("cool", "heat", "dry", "fan_only"), mode = "cool", fans = listOf("auto", "low", "medium", "high"), fan = "auto", temp = 24, canTemp = true), AcActions(), {}) } }
        shot("05-ac-kontrol")
    }
    @Test fun sendFile() { rule.setContent { Themed { SendFileScreen(true, {}, {}, {}, {}) } }; shot("06-kirim-berkas") }
    @Test fun picker() {
        rule.setContent { Themed { TvPickerScreen(listOf(PickerRoom("Kamar", listOf(
            PickerTv(42, "102 Polytron TV", listOf(ChannelType.REMOTE_V2, ChannelType.BT_HID), null, true),
            PickerTv(43, "Bluetooth", listOf(ChannelType.BT_HID), null, false)))), {}, {}, { _, _ -> }, {}, {}, onMergeBluetooth = {}, mergeTargetName = "102 Polytron TV") } }
        shot("07-pilih-tv")
    }

    private fun remote(sheet: id.byremote.tv.controller.ui.KeyboardSheetModel, name: String, state: id.byremote.tv.controller.ui.RemoteUiState = States.ui(States.v2(), States.hid(), States.ir(), volume = id.byremote.tv.controller.ui.VolumeLevel(7, 15, false), app = "com.google.android.youtube.tv")) {
        rule.setContent { Themed(Settings()) { id.byremote.tv.ui.screens.RemoteScreen("102 Polytron TV", state, Settings(), id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, FakeActions(), sheetModel = sheet) } }
        shot(name)
    }
    @Test fun remoteMain() { remote(id.byremote.tv.controller.ui.KeyboardSheetModel(), "10-remote") }
    @Test fun remoteKeyboard() { remote(id.byremote.tv.controller.ui.KeyboardSheetModel().also { it.onHandleTap(); it.onHandleTap() }, "11-remote-keyboard") }
    @Test fun remoteWifiOnly() { remote(id.byremote.tv.controller.ui.KeyboardSheetModel(), "12-remote-wifi", States.ui(States.v2(), volume = id.byremote.tv.controller.ui.VolumeLevel(7, 15, false))) }

    private fun shotTall(name: String) {
        // Gulir kolom ke bawah: tangkap beberapa potongan.
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun remoteInAppKeyboard() {
        val sheet = id.byremote.tv.controller.ui.KeyboardSheetModel()
        remote(sheet, "13-remote-papan-ketik-awal")
        rule.onNodeWithText("Buka papan ketik aplikasi").performClick()
        rule.waitForIdle()
        shot("14-remote-papan-ketik")
    }
}
