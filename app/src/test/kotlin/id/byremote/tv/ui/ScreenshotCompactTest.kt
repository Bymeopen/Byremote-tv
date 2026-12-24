package id.byremote.tv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.ui.BtDeviceItem
import id.byremote.tv.controller.ui.BtDeviceKind
import id.byremote.tv.controller.ui.BtPickerUi
import id.byremote.tv.controller.ui.HealthChecks
import id.byremote.tv.controller.ui.HealthInputs
import id.byremote.tv.controller.ui.LogView
import id.byremote.tv.controller.ui.OnboardingModel
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.screens.AcActions
import id.byremote.tv.ui.screens.AcPhase
import id.byremote.tv.ui.screens.AcRemoteScreen
import id.byremote.tv.ui.screens.AcUi
import id.byremote.tv.ui.screens.BluetoothGuideScreen
import id.byremote.tv.ui.screens.BluetoothSettingsScreen
import id.byremote.tv.ui.screens.ChannelSwitch
import id.byremote.tv.ui.screens.DiscoveryScreen
import id.byremote.tv.ui.screens.FoundTv
import id.byremote.tv.ui.screens.HealthScreen
import id.byremote.tv.ui.screens.KindScreen
import id.byremote.tv.ui.screens.LogScreen
import id.byremote.tv.ui.screens.PairingScreen
import id.byremote.tv.ui.screens.PickerRoom
import id.byremote.tv.ui.screens.PickerTv
import id.byremote.tv.ui.screens.SettingsScreen
import id.byremote.tv.ui.screens.TvPickerScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Menu dan layar pendukung pada ponsel kecil (360×640 dp); varian font 1,3× di kelas turunan. PNG untuk tinjauan manusia. */
abstract class CompactShots(private val suffix: String) {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { Themed { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) } }
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "s-$name-$suffix.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun picker() = shot("pemilih") {
        TvPickerScreen(listOf(PickerRoom("Kamar", listOf(
            PickerTv(1, "Sharp", listOf(ChannelType.REMOTE_V2, ChannelType.IR), null, false),
            PickerTv(2, "Xiaomi 17", listOf(ChannelType.BT_HID), null, true, BtDeviceKind.PHONE),
            PickerTv(3, "DESKTOP-CS5Q8OV", listOf(ChannelType.BT_HID), null, false, BtDeviceKind.HOST),
        ))), {}, {}, { _, _ -> }, {}, {}, onExport = {}, onImport = {})
    }
    @Test fun kind() = shot("jenis") { KindScreen(OnboardingModel.cards(true, true), true, {}, null, {}, {}, {}) }
    @Test fun discovery() = shot("cari") {
        DiscoveryScreen(listOf(FoundTv("a", "102 Polytron TV", "192.168.120.x", true)), false, "Kamar", false, false, false, null, {}, {}, {}, {}, {}, {})
    }
    @Test fun btGuide() = shot("panduan-bt") {
        BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = false,
            picker = BtPickerUi(devices = listOf(BtDeviceItem("A4:C7:88:00:00:01", "102 Polytron TV", true, 0x0400, 0x0404))))
    }
    @Test fun btSettings() = shot("set-bt") { BluetoothSettingsScreen(Settings(), {}, {}, {}, {}) }
    @Test fun settings() = shot("pengaturan") {
        SettingsScreen(Settings(), ChannelType.entries.map { ChannelSwitch(it, true) }, {}, { _, _ -> }, {}, {}, {}, {},
            onTvList = {}, onInputCenter = {}, onAc = {}, onSendFile = {}, onShortcuts = {}, onBluetoothSettings = {})
    }
    @Test fun health() = shot("kesehatan") {
        HealthScreen(HealthChecks.evaluate(HealthInputs(true, "192.168.1.20", "192.168.1.7", true, false, true, true, true, true, false, true, false)), null, false, {}, {}, {}, {})
    }
    @Test fun pairing() = shot("pairing") { PairingScreen("102 Polytron TV", "A1B2", null, false, false, {}, {}, {}, {}) }
    @Test fun log() = shot("log") {
        val sample = listOf("1797358055377 WARN atv_idle_timeout after_ms=16000", "1797358079764 INFO app_start version=0.0.1")
        LogScreen(LogView.visible(sample), sample.size, LogLevel.INFO, {}, {}, {}, {}, {})
    }
    @Test fun acBrands() = shot("ac-merek") {
        AcRemoteScreen(AcUi(AcPhase.BRANDS, brands = listOf("Hisense" to 7, "Midea" to 21, "Gree" to 14, "Daikin" to 28, "AUX" to 5)), AcActions(), {})
    }
    @Test fun acScan() = shot("ac-pindai") { AcRemoteScreen(AcUi(AcPhase.SCAN, scanTotal = 211, scanIndex = 3, scanLabel = "Hisense DG11J1-99"), AcActions(), {}) }
    @Test fun acControl() = shot("ac-kontrol") {
        AcRemoteScreen(AcUi(AcPhase.CONTROL, modelLabel = "Hisense DG11J1-99", modes = listOf("cool", "heat", "dry", "fan_only"), mode = "cool",
            fans = listOf("auto", "low", "medium", "high"), fan = "auto", temp = 24, canTemp = true), AcActions(), {})
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h640dp-xxhdpi")
class ScreenshotCompactTest : CompactShots("kecil")

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h640dp-xxhdpi", fontScale = 1.3f)
class ScreenshotCompactLargeFontTest : CompactShots("font13")
