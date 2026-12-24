package id.byremote.hidprobe

import android.app.Application
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Render tiap tab Probe (ponsel 360×640 dp) ke build/screenshots untuk ditinjau. */
abstract class ProbeShots(private val suffix: String) {
    @get:Rule val rule = createComposeRule()

    private fun model(connected: Boolean): ProbeViewModel {
        val vm = ProbeViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.store.clear()
        vm.focused.value = true
        if (!connected) { vm.devices.value = emptyList(); return vm }
        vm.devices.value = listOf(
            InputInfo(12, "Xiaomi 17", 0x1D6B, 0x0246, "keyboard+mouse", false, Origin.BLUETOOTH, true),
            InputInfo(2, "gpio-keys", 0, 0, "keyboard", false, Origin.BUILTIN, true),
        )
        vm.bonded.value = listOf("Xiaomi 17[A4:C7:88:00:00:01]")
        vm.coverage.value = setOf(Feature.MOUSE_MOVE, Feature.CLICK_LEFT, Feature.KEY_LETTER, Feature.KEY_ENTER)
        vm.inputEvents.value = listOf("10:12:03.120 KEY tekan KEYCODE_A scan=30 ulang=0 meta=0x0 dev=Xiaomi 17(12)", "10:12:02.001 GERAK ACTION_HOVER_MOVE X=512.00 Y=300.00 dev=Xiaomi 17(12)")
        vm.classic.items.value = listOf(
            ClassicScanner.Item("A4:C7:88:00:00:01", "Xiaomi 17", "terpasang", "klasik", true, listOf("HID (0x1124)", "PnP (0x1200)")),
            ClassicScanner.Item("11:22:33:44:55:66", null, "belum", "dual", null, emptyList()),
        )
        vm.ble.found.value = listOf(BleInspector.Found("5B:00:11:22:33:44", "Byremote", -52, listOf("HID (0x1812)", "Battery (0x180F)"), true))
        vm.ble.report.value = listOf("menyambung ke 5B:00:11:22:33:44 (bond=terpasang)", "OK: layanan HID 0x1812 ada")
        listOf(
            "10:11:58.000 SYS: perangkat=Xiaomi 13 android=15 sdk=35",
            "10:11:59.000 BLE: pemindaian dimulai (semua perangkat)",
            "10:12:00.000 BT: ACL TERSAMBUNG Xiaomi 17[A4:C7:88:00:00:01]",
            "10:12:00.500 Klasik: HID host connect(A4:C7:88:00:00:01) DITOLAK SecurityException",
            "10:12:01.000 === TANDA 1 10:12:01.000 epoch_ms=1797358055377 ===",
            "10:12:03.120 KEY tekan KEYCODE_A scan=30 dev=Xiaomi 17(12)",
        ).forEach { vm.store.add(it) }
        return vm
    }

    private fun show(connected: Boolean, tab: String?, name: String) {
        val vm = model(connected)
        rule.setContent { ProbeTheme { ProbeApp(vm, onCapture = {}, onShare = {}, onSave = {}) } }
        rule.waitForIdle()
        if (tab != null) rule.onNode(hasText(tab) and hasClickAction()).performClick()
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name-$suffix.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun inputEmpty() = show(false, null, "1-kosong")
    @Test fun input() = show(true, null, "2-input")
    @Test fun ble() = show(true, "BLE", "3-ble")
    @Test fun classic() = show(true, "Klasik", "4-klasik")
    @Test fun log() = show(true, "Log", "5-log")
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h640dp-xxhdpi")
class ScreenshotProbeLightTest : ProbeShots("terang")

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h640dp-night-xxhdpi")
class ScreenshotProbeDarkTest : ProbeShots("gelap")

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h640dp-xxhdpi", fontScale = 1.3f)
class ScreenshotProbeLargeFontTest : ProbeShots("font13")

/** Layar sangat tinggi: memeriksa isi di bawah lipatan tiap tab. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h1500dp-xhdpi")
class ScreenshotProbeTallTest : ProbeShots("tinggi")
