package id.byremote.tv.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.screens.BluetoothSettingsScreen
import id.byremote.tv.ui.screens.ChannelSwitch
import id.byremote.tv.ui.screens.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Layar panjang (Pengaturan) pada viewport tinggi supaya seluruh isi terlihat dalam satu tangkapan. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h2400dp-xxhdpi")
class ScreenshotTallTest {
    @get:Rule val rule = createComposeRule()
    private fun shot(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun settingsFull() {
        rule.setContent { Themed { SettingsScreen(Settings(), ChannelType.entries.map { ChannelSwitch(it, true) }, {}, { _, _ -> }, {}, {}, {}, {},
            onTvList = {}, onInputCenter = {}, onAc = {}, onSendFile = {}, onShortcuts = {}, onBluetoothSettings = {}, onDemo = {}) } }
        shot("20-pengaturan-penuh")
    }
    @Test fun bluetoothSettingsFull() { rule.setContent { Themed { BluetoothSettingsScreen(Settings(), {}, {}, {}, {}) } }; shot("21-bluetooth-penuh") }
}
