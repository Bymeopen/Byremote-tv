package id.byremote.tv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ui.KeyboardSheetModel
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.ThemeMode
import id.byremote.tv.controller.ui.VolumeLevel
import id.byremote.tv.ui.screens.AcActions
import id.byremote.tv.ui.screens.AcPhase
import id.byremote.tv.ui.screens.AcRemoteScreen
import id.byremote.tv.ui.screens.AcUi
import id.byremote.tv.ui.screens.ChannelSwitch
import id.byremote.tv.ui.screens.RemoteScreen
import id.byremote.tv.ui.screens.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private fun ScreenshotRule.save(name: String) {
    val dir = File("build/screenshots").apply { mkdirs() }
    val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
    File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
}
private interface ScreenshotRule { val rule: androidx.compose.ui.test.junit4.ComposeContentTestRule }

/** Seperti AppRoot: latar mengikuti tema (tanpa ini tema gelap tampil di atas putih; itu artefak tes, bukan aplikasi). */
@androidx.compose.runtime.Composable
private fun Screen(settings: Settings = Settings(), content: @androidx.compose.runtime.Composable () -> Unit) = Themed(settings) {
    androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background, content = content)
}

private val remoteState get() = States.ui(States.v2(), States.hid(), States.ir(), volume = VolumeLevel(7, 15, false), app = "com.google.android.youtube.tv")

/** Tema gelap (Graphite dan Senja) pada layar potret. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xxhdpi")
class ScreenshotDarkTest : ScreenshotRule {
    @get:Rule override val rule = createComposeRule()
    private fun remote(theme: ThemeMode, name: String) {
        val s = Settings(theme = theme)
        rule.setContent { Screen(s) { RemoteScreen("102 Polytron TV", remoteState, s, NavMode.DPAD, false, 0, FakeActions(), sheetModel = KeyboardSheetModel()) } }; save(name)
    }
    @Test fun graphiteRemote() = remote(ThemeMode.DARK, "50-gelap-graphite-remote")
    @Test fun duskRemote() = remote(ThemeMode.DUSK, "51-gelap-senja-remote")
    @Test fun graphiteAc() {
        val s = Settings(theme = ThemeMode.DARK)
        rule.setContent { Screen(s) { AcRemoteScreen(AcUi(AcPhase.CONTROL, modelLabel = "Hisense DG11J1-99", modes = listOf("cool", "heat", "dry", "fan_only"), mode = "cool", fans = listOf("auto", "low", "medium", "high"), fan = "auto", temp = 24, canTemp = true), AcActions(), {}) } }; save("52-gelap-graphite-ac")
    }
    @Test fun blueDarkSettings() {
        val s = Settings(theme = ThemeMode.BLUE_DARK)
        rule.setContent { Screen(s) { SettingsScreen(s, ChannelType.entries.map { ChannelSwitch(it, true) }, {}, { _, _ -> }, {}, {}, {}, {}, onTvList = {}, onInputCenter = {}, onAc = {}, onSendFile = {}, onShortcuts = {}, onBluetoothSettings = {}) } }; save("53-gelap-biru-pengaturan")
    }
}

/** Lanskap ponsel (640×360 dp), tema terang dan gelap. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w640dp-h360dp-land-xxhdpi")
class ScreenshotLandscapeTest : ScreenshotRule {
    @get:Rule override val rule = createComposeRule()
    @Test fun remoteLight() { val s = Settings(); rule.setContent { Screen(s) { RemoteScreen("102 Polytron TV", remoteState, s, NavMode.DPAD, false, 0, FakeActions(), sheetModel = KeyboardSheetModel()) } }; save("60-lanskap-remote") }
    @Test fun remoteDark() { val s = Settings(theme = ThemeMode.DARK); rule.setContent { Screen(s) { RemoteScreen("102 Polytron TV", remoteState, s, NavMode.DPAD, false, 0, FakeActions(), sheetModel = KeyboardSheetModel()) } }; save("61-lanskap-remote-gelap") }
    @Test fun acControl() {
        rule.setContent { Screen { AcRemoteScreen(AcUi(AcPhase.CONTROL, modelLabel = "Hisense DG11J1-99", modes = listOf("cool", "heat", "dry", "fan_only"), mode = "cool", fans = listOf("auto", "low", "medium", "high"), fan = "auto", temp = 24, canTemp = true), AcActions(), {}) } }; save("62-lanskap-ac")
    }
    @Test fun settings() {
        val s = Settings(); rule.setContent { Screen(s) { SettingsScreen(s, ChannelType.entries.map { ChannelSwitch(it, true) }, {}, { _, _ -> }, {}, {}, {}, {}, onTvList = {}, onInputCenter = {}, onAc = {}, onSendFile = {}, onShortcuts = {}, onBluetoothSettings = {}) } }; save("63-lanskap-pengaturan")
    }
}
