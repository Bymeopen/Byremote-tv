package id.byremote.tv.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.ui.HealthChecks
import id.byremote.tv.controller.ui.HealthInputs
import id.byremote.tv.controller.ui.LogView
import id.byremote.tv.controller.ui.OnboardingModel
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.screens.AboutScreen
import id.byremote.tv.ui.screens.AdbFilter
import id.byremote.tv.ui.screens.AdbLogScreen
import id.byremote.tv.ui.screens.AdbPhase
import id.byremote.tv.ui.screens.AdbUi
import id.byremote.tv.ui.screens.BluetoothGuideScreen
import id.byremote.tv.ui.screens.DiscoveryScreen
import id.byremote.tv.ui.screens.FoundTv
import id.byremote.tv.ui.screens.HealthScreen
import id.byremote.tv.ui.screens.InputActions
import id.byremote.tv.ui.screens.InputCenterScreen
import id.byremote.tv.ui.screens.IrWizardScreen
import id.byremote.tv.ui.screens.IrWizardUi
import id.byremote.tv.ui.screens.KindScreen
import id.byremote.tv.ui.screens.LogScreen
import id.byremote.tv.ui.screens.PairingScreen
import id.byremote.tv.ui.screens.ProbeUi
import id.byremote.tv.ui.screens.PickerRoom
import id.byremote.tv.ui.screens.PickerTv
import id.byremote.tv.ui.screens.RemoteScreen
import id.byremote.tv.ui.screens.TvPickerScreen
import id.byremote.tv.controller.ui.NavMode
import androidx.compose.ui.test.onAllNodesWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Menu dan layar sekunder (tambah TV, Bluetooth, pairing, Kesehatan, Log, Tentang, Pusat Input) sebagai PNG untuk tinjauan manusia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xxhdpi")
class ScreenshotMoreTest {
    @get:Rule val rule = createComposeRule()
    private fun shot(name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private val noInput = object : InputActions {
        override fun inputChord(modifier: Int, keys: List<Int>) {}
        override fun inputText(text: String, modifier: Int) {}
        override fun inputConsumer(usage: Int) {}
        override fun inputMouseMove(dx: Int, dy: Int) {}
        override fun inputMouseButtons(buttons: Int) {}
        override fun inputMouseClick(buttons: Int) {}
        override fun inputScroll(wheel: Int, pan: Int) {}
        override fun inputGamepad(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) {}
    }

    @Test fun kind() { rule.setContent { Themed { KindScreen(OnboardingModel.cards(true, true), true, {}, null, {}, {}, {}) } }; shot("30-tambah-tv") }
    @Test fun bluetoothGuideClassic() { rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = false) } }; shot("31-bluetooth-klasik") }
    @Test fun bluetoothGuideLe() { rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, leMode = true, lePeer = null) } }; shot("32-bluetooth-le") }
    @Test fun pairing() { rule.setContent { Themed { PairingScreen("102 Polytron TV", "A1B2", null, false, false, {}, {}, {}, {}) } }; shot("33-pairing") }
    @Test fun discovery() {
        rule.setContent { Themed { DiscoveryScreen(listOf(FoundTv("a", "102 Polytron TV", "192.168.120.x", true), FoundTv("b", "Sharp", "192.168.120.x", false)), false, "Kamar", false, false, false, ProbeUi.NO_REMOTE_SERVICE, {}, {}, {}, {}, {}, {}) } }
        shot("34-cari-tv")
    }
    @Test fun health() {
        val rows = HealthChecks.evaluate(HealthInputs(true, "192.168.1.20", "192.168.1.7", true, false, true, true, true, true, false, true, false))
        rule.setContent { Themed { HealthScreen(rows, null, false, {}, {}, {}, {}) } }; shot("35-kesehatan")
    }
    @Test fun healthBluetoothPeerHasNoWifiRows() {
        val rows = HealthChecks.evaluate(HealthInputs(true, null, null, null, true, true, true, true, true, false, true, true, networkChecksApply = false))
        rule.setContent { Themed { HealthScreen(rows, null, false, {}, {}, {}, {}) } }; shot("peer-kesehatan")
    }
    @Test fun pickerMixedWithBluetoothForgetDialog() {
        val rooms = listOf(PickerRoom("Kamar", listOf(
            PickerTv(1, "Sharp", listOf(ChannelType.REMOTE_V2, ChannelType.IR), null, false),
            PickerTv(2, "Xiaomi 17", listOf(ChannelType.BT_HID), null, true, id.byremote.tv.controller.ui.BtDeviceKind.PHONE),
        )))
        rule.setContent { Themed { TvPickerScreen(rooms, {}, {}, { _, _ -> }, {}, {}, onExport = {}, onImport = {}) } }; shot("peer-pemilih")
        rule.onAllNodesWithContentDescription(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id.byremote.tv.R.string.cd_more))[1].performClick()
        rule.onNodeWithText(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id.byremote.tv.R.string.action_forget)).performClick()
        shot("peer-hapus-bluetooth")
    }
    @Test fun peerRemoteWithoutHidShowsDisabledMouseSwitch() {
        val peer = id.byremote.tv.controller.ui.RemotePeer("Xiaomi 17", id.byremote.tv.controller.ui.BtDeviceKind.PHONE, true)
        rule.setContent { Themed { RemoteScreen("Xiaomi 17", States.ui(States.v2()), Settings(), NavMode.DPAD, false, 0, FakeActions(), sheetModel = id.byremote.tv.controller.ui.KeyboardSheetModel(), peer = peer) } }; shot("peer-remote-tanpa-hid")
    }
    @Test fun log() {
        val sample = listOf("1797358055377 WARN atv_idle_timeout after_ms=16000", "1797358055384 WARN atv_closed cause=IDLE_TIMEOUT uptime_ms=137101", "1797358079720 INFO sys_env power_save=false", "1797358079764 INFO app_start version=0.0.1")
        rule.setContent { Themed { LogScreen(LogView.visible(sample), sample.size, LogLevel.INFO, {}, {}, {}, {}, {}) } }; shot("36-log")
    }
    @Test fun about() { rule.setContent { Themed { AboutScreen("0.0.1 (96)", {}) } }; shot("37-tentang") }
    @Test fun inputCenterMouse() { rule.setContent { Themed { InputCenterScreen(States.ui(States.v2(Health.FAILED), States.hid(Health.OK), active = ChannelType.BT_HID), Settings(btSubclass = "ALL"), noInput, {}) } }; shot("38-pusat-input-mouse") }
    @Test fun inputCenterKeyboard() {
        rule.setContent { Themed { InputCenterScreen(States.ui(States.v2(Health.FAILED), States.hid(Health.OK), active = ChannelType.BT_HID), Settings(btSubclass = "ALL"), noInput, {}) } }
        rule.onNodeWithText("KETIK", substring = true, ignoreCase = true).performClick(); rule.waitForIdle(); shot("39-pusat-input-keyboard")
    }
    @Test fun irWizard() { rule.setContent { Themed { IrWizardScreen(IrWizardUi.Testing(0, 5, false), {}, {}, {}, {}, {}, {}) } }; shot("40-ir-tv") }

    @Test fun adbIdle() { rule.setContent { Themed { AdbLogScreen(AdbUi(host = "192.168.120.20"), {}, {}, {}, {}, {}) } }; shot("41-adb-awal") }
    @Test fun adbWaiting() { rule.setContent { Themed { AdbLogScreen(AdbUi(AdbPhase.WAITING, host = "192.168.120.20"), {}, {}, {}, {}, {}) } }; shot("42-adb-menunggu") }
    @Test fun adbDone() {
        rule.setContent { Themed { AdbLogScreen(AdbUi(AdbPhase.DONE, host = "192.168.120.20", model = "POLYTRON 2K", android = "14", lines = 7993, filterCounts = mapOf(AdbFilter.ALL to 7993, AdbFilter.BLUETOOTH to 412, AdbFilter.REMOTE to 88, AdbFilter.WIFI to 530), filter = AdbFilter.BLUETOOTH), {}, {}, {}, {}, {}) } }
        shot("43-adb-selesai")
    }

    @Test fun acScanProgress() {
        rule.setContent { Themed { id.byremote.tv.ui.screens.AcRemoteScreen(id.byremote.tv.ui.screens.AcUi(id.byremote.tv.ui.screens.AcPhase.SCAN, scanTotal = 211, scanIndex = 72, scanLabel = "Hisense DG11J1-99", scanning = true), id.byremote.tv.ui.screens.AcActions(), {}) } }
        shot("44-ac-progres")
    }

    @Test fun bluetoothPickerKinds() {
        val devices = listOf(
            id.byremote.tv.controller.ui.BtDeviceItem("A4:C7:88:00:00:01", "102 Polytron TV", true, 0x0400, 0x0404),
            id.byremote.tv.controller.ui.BtDeviceItem("A4:C7:88:00:00:02", "Xiaomi 17 ultra", true, 0x0200, 0x020C, id.byremote.tv.controller.ui.BtDeviceKind.TV_BOX),
            id.byremote.tv.controller.ui.BtDeviceItem("A4:C7:88:00:00:03", "DESKTOP-CS5Q8OV", true, 0x0100, 0x010C),
            id.byremote.tv.controller.ui.BtDeviceItem("A4:C7:88:00:00:04", "POCO F4 GT", true, 0x0200, 0x020C),
            id.byremote.tv.controller.ui.BtDeviceItem("A4:C7:88:00:00:05", "EarFun Air Pro 4", true, 0x0400, 0x0404),
        )
        rule.setContent { Themed { BluetoothGuideScreen(problem = null, onDiscoverable = {}, onGrant = {}, onConnect = {}, onBack = {}, picker = id.byremote.tv.controller.ui.BtPickerUi(devices = devices), leMode = false) } }
        rule.waitForIdle(); shot("72-bt-jenis-perangkat")
    }

    private fun peerShot(name: String, connected: Boolean, theme: id.byremote.tv.controller.ui.ThemeMode) {
        val s = Settings(theme = theme)
        val state = if (connected) States.ui(States.hid()) else States.ui(States.v2(id.byremote.tv.controller.Health.FAILED), States.hid(id.byremote.tv.controller.Health.FAILED), active = null)
        val peer = id.byremote.tv.controller.ui.RemotePeer("Xiaomi 17", id.byremote.tv.controller.ui.BtDeviceKind.PHONE, connected)
        rule.setContent { Themed(s) { id.byremote.tv.ui.screens.RemoteScreen("Xiaomi 17", state, s, id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, FakeActions(), peer = peer) } }
        rule.waitForIdle(); shot(name)
    }
    @Test fun peerPhoneDisconnectedLight() = peerShot("73-peer-ponsel-terputus-terang", false, id.byremote.tv.controller.ui.ThemeMode.LIGHT)
    @Test fun peerPhoneConnectedLight() = peerShot("74-peer-ponsel-tersambung-terang", true, id.byremote.tv.controller.ui.ThemeMode.LIGHT)
    @Test fun peerPhoneDisconnectedDark() = peerShot("75-peer-ponsel-terputus-gelap", false, id.byremote.tv.controller.ui.ThemeMode.DARK)
    @Test fun peerPhoneConnectedDark() = peerShot("76-peer-ponsel-tersambung-gelap", true, id.byremote.tv.controller.ui.ThemeMode.DARK)
    @Test fun deviceListWithKindIcons() {
        val k = id.byremote.tv.controller.ui.BtDeviceKind.entries
        rule.setContent { Themed { id.byremote.tv.ui.screens.TvPickerScreen(listOf(id.byremote.tv.ui.screens.PickerRoom("Bluetooth", listOf(
            id.byremote.tv.ui.screens.PickerTv(1, "Polytron TV", listOf(ChannelType.BT_HID), null, false, k[0]),
            id.byremote.tv.ui.screens.PickerTv(2, "DESKTOP-CS5Q8OV", listOf(ChannelType.BT_HID), null, false, id.byremote.tv.controller.ui.BtDeviceKind.HOST),
            id.byremote.tv.ui.screens.PickerTv(3, "Xiaomi 17", listOf(ChannelType.BT_HID), null, true, id.byremote.tv.controller.ui.BtDeviceKind.PHONE),
            id.byremote.tv.ui.screens.PickerTv(4, "Perangkat lain", listOf(ChannelType.BT_HID), null, false, id.byremote.tv.controller.ui.BtDeviceKind.OTHER)))), {}, {}, { _, _ -> }, {}, {}) } }
        rule.waitForIdle(); shot("77-daftar-perangkat-ikon")
    }

    @Test fun appsPanelWithLogos() {
        val sheet = id.byremote.tv.controller.ui.KeyboardSheetModel().also { it.onHandleTap() }
        rule.setContent { Themed { id.byremote.tv.ui.screens.RemoteScreen("102 Polytron TV", States.ui(States.v2(), States.hid(), States.ir(), volume = id.byremote.tv.controller.ui.VolumeLevel(7, 15, false), app = "com.google.android.youtube.tv"), id.byremote.tv.controller.ui.Settings(), id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, FakeActions(), sheetModel = sheet) } }
        rule.onNodeWithContentDescription("Aplikasi").performClick()
        rule.waitForIdle(); shot("70-pintasan-logo")
    }
}

/** Tinjauan visual font 1,5× (pengaturan aksesibilitas umum): panel Apps dan layar Remote. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h1100dp-xxhdpi", fontScale = 1.5f)
class ScreenshotLargeFontTest {
    @get:Rule val rule = createComposeRule()
    @Test fun remoteWithAppsPanel() {
        val sheet = id.byremote.tv.controller.ui.KeyboardSheetModel().also { it.onHandleTap() }
        rule.setContent { Themed { id.byremote.tv.ui.screens.RemoteScreen("102 Polytron TV", States.ui(States.v2(), States.hid(), States.ir(), volume = id.byremote.tv.controller.ui.VolumeLevel(7, 15, false), app = "com.google.android.youtube.tv"), id.byremote.tv.controller.ui.Settings(), id.byremote.tv.controller.ui.NavMode.DPAD, false, 0, FakeActions(), sheetModel = sheet) } }
        rule.onNodeWithContentDescription("Aplikasi").performClick()
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "71-font-1-5x-remote.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
