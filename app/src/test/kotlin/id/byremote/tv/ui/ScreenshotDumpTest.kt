package id.byremote.tv.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.Settings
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
    @Test fun acTrial() { rule.setContent { Themed { AcRemoteScreen(AcUi(total = 13, index = 0, label = "Hisense/Hisense DG11R1-01"), {}, {}, {}, {}, {}, {}) } }; shot("03-ac-uji") }
    @Test fun acFound() {
        rule.setContent { Themed { AcRemoteScreen(AcUi(total = 13, index = 0, label = "Hisense/Hisense DG11R1-01", found = true, buttons = listOf("Power_on", "Off", "Mode_cool", "Mode_heat", "Temp_cool_22c", "Temp_cool_24c", "Fan_auto", "Fan_low", "Swing_vertical")), {}, {}, {}, {}, {}, {}) } }
        shot("04-ac-tombol")
    }
    @Test fun sendFile() { rule.setContent { Themed { SendFileScreen(true, {}, {}, {}, {}) } }; shot("05-kirim-berkas") }
    @Test fun picker() {
        rule.setContent { Themed { TvPickerScreen(listOf(PickerRoom("Kamar", listOf(
            PickerTv(42, "102 Polytron TV", listOf(ChannelType.REMOTE_V2, ChannelType.BT_HID), null, true),
            PickerTv(43, "Bluetooth", listOf(ChannelType.BT_HID), null, false)))), {}, {}, { _, _ -> }, {}, {}, onMergeBluetooth = {}, mergeTargetName = "102 Polytron TV") } }
        shot("06-pilih-tv")
    }
}
