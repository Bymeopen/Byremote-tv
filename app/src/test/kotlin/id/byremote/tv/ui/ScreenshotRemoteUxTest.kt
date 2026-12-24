package id.byremote.tv.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.ui.AppShortcuts
import id.byremote.tv.controller.ui.BtDeviceKind
import id.byremote.tv.controller.ui.KeyboardSheetModel
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemotePeer
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.SheetPosition
import id.byremote.tv.controller.ui.VolumeLevel
import id.byremote.tv.ui.screens.InputActions
import id.byremote.tv.ui.screens.InputCenterScreen
import id.byremote.tv.ui.screens.RemoteScreen
import id.byremote.tv.ui.screens.ShortcutsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** PNG layar Remote, panel keyboard, Pusat Input dan Pintasan pada beberapa ukuran/skala font (tinjauan visual, bukan penegasan). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class RemoteUxShots(private val tag: String) {
    @get:Rule val rule = createComposeRule()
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

    private fun shot(name: String) {
        rule.waitForIdle()
        val dir = File("build/screenshots/ux/$tag").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun set(content: @androidx.compose.runtime.Composable () -> Unit) = rule.setContent {
        Themed { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
    }

    private val full: RemoteUiState get() = States.ui(States.v2(), States.hid(), States.ir(), volume = VolumeLevel(7, 15, false), app = "com.google.android.youtube.tv")
    private val phone = RemotePeer("Xiaomi 17", BtDeviceKind.PHONE, true)

    private fun remote(state: RemoteUiState = full, peer: RemotePeer? = null, nav: NavMode = NavMode.DPAD, sheet: KeyboardSheetModel = KeyboardSheetModel(), name: String = "102 Polytron TV") =
        set { RemoteScreen(peer?.name ?: name, state, Settings(), nav, false, 0, FakeActions(), sheetModel = sheet, peer = peer) }

    private fun half() = KeyboardSheetModel().also { it.onHandleTap() }

    @Test fun tvMain() { remote(); shot("remote-tv") }
    @Test fun tvTouchpad() { remote(nav = NavMode.TOUCHPAD); shot("remote-tv-touchpad") }
    @Test fun tvDisconnected() { remote(States.ui(States.v2(Health.FAILED), active = null)); shot("remote-terputus") }
    @Test fun peerMouse() { remote(States.ui(States.hid(), active = ChannelType.BT_HID), phone); shot("remote-mouse") }
    @Test fun peerNoHid() { remote(States.ui(States.v2()), phone); shot("remote-mouse-tanpa-hid") }
    @Test fun sheetKeyboard() { remote(sheet = half()); shot("sheet-keyboard") }
    private fun tab(id: Int, name: String) { remote(sheet = half()); rule.onNodeWithContentDescription(str(id)).performClick(); shot(name) }
    @Test fun sheetNumbers() = tab(R.string.tab_numbers, "sheet-angka")
    @Test fun sheetMedia() = tab(R.string.tab_media, "sheet-media")
    @Test fun sheetApps() = tab(R.string.tab_apps, "sheet-pintasan")
    @Test fun sheetPhoneKeyboard() { remote(); rule.onNodeWithText(str(R.string.kb_use_phone)).performClick(); shot("sheet-keyboard-hp") }

    private fun center(tabLabel: Int?, name: String) {
        set { InputCenterScreen(States.ui(States.v2(Health.FAILED), States.hid(Health.OK), active = ChannelType.BT_HID), Settings(btSubclass = "ALL"), noInput, {}) }
        if (tabLabel != null) rule.onNodeWithContentDescription(str(tabLabel)).performClick()
        shot(name)
    }
    @Test fun centerMouse() = center(null, "pusat-mouse")
    @Test fun centerKeyboard() = center(R.string.ic_tab_keyboard, "pusat-keyboard")
    @Test fun centerGamepad() = center(R.string.ic_tab_gamepad, "pusat-gamepad")
    @Test fun centerMedia() = center(R.string.ic_tab_media, "pusat-media")
    @Test fun shortcuts() { set { ShortcutsScreen(AppShortcuts.DEFAULTS, { _, _, _ -> null }, {}, {}, {}) }; shot("pintasan") }
}

@Config(sdk = [34], qualifiers = "in-w360dp-h640dp-xhdpi")
class RemoteUxSmallTest : RemoteUxShots("kecil")

@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xhdpi")
class RemoteUxTallTest : RemoteUxShots("tinggi")

@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xhdpi", fontScale = 1.3f)
class RemoteUxFontTest : RemoteUxShots("font13")
