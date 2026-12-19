package id.byremote.tv.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.unit.dp
import id.byremote.tv.R
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.BtDeviceKind
import id.byremote.tv.controller.ui.NavMode
import id.byremote.tv.controller.ui.RemotePeer
import id.byremote.tv.controller.ui.RemoteUiState
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.controller.ui.ThemeMode
import id.byremote.tv.ui.screens.InputActions
import id.byremote.tv.ui.screens.RemoteActions
import id.byremote.tv.ui.screens.RemoteScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertTrue

/** Aksi palsu yang juga InputActions (seperti AppViewModel): mencatat panggilan mouse HID. */
class PeerInputFake(val base: FakeActions = FakeActions()) : RemoteActions by base, InputActions {
    val input = ArrayList<String>()
    override fun inputChord(modifier: Int, keys: List<Int>) { input += "chord" }
    override fun inputText(text: String, modifier: Int) { input += "text:$text" }
    override fun inputConsumer(usage: Int) {}
    override fun inputMouseMove(dx: Int, dy: Int) { input += "move" }
    override fun inputMouseButtons(buttons: Int) { input += "buttons:$buttons" }
    override fun inputMouseClick(buttons: Int) { input += "click:$buttons" }
    override fun inputScroll(wheel: Int, pan: Int) { input += "scroll:$wheel,$pan" }
    override fun inputGamepad(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) {}
}

private val phone = RemotePeer("Xiaomi 17", BtDeviceKind.PHONE, true)

/** Layar utama perangkat Bluetooth bukan TV: touchpad, tombol arah, Back, Ketik; TV tetap tata letak lama. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xxhdpi")
class PeerLayoutTest {
    @get:Rule val rule = createComposeRule()
    private val fake = PeerInputFake()

    private fun show(peer: RemotePeer?, a: RemoteActions = fake, s: Settings = Settings(), state: RemoteUiState = States.ui(States.hid())) {
        rule.setContent { Themed(s) { RemoteScreen(peer?.name ?: "Polytron", state, s, NavMode.DPAD, false, 0, a, peer = peer) } }
    }

    @Test fun phoneShowsTouchpadArrowsBackAndTypeBarOnMainScreen() {
        show(phone)
        rule.onNodeWithContentDescription(str(R.string.peer_pad_hint)).assertExists()
        for (d in listOf(R.string.cd_up, R.string.cd_down, R.string.cd_left, R.string.cd_right, R.string.cd_ok, R.string.cd_back, R.string.cd_home, R.string.cd_menu)) rule.onNodeWithContentDescription(str(d)).assertExists()
        rule.onNodeWithText(str(R.string.peer_type_label)).assertExists()
        // Tanpa tombol pindah mode: mouse selalu di layar utama.
        rule.onNodeWithContentDescription(str(R.string.cd_nav_to_touchpad)).assertDoesNotExist()
        rule.onNodeWithContentDescription(str(R.string.cd_nav_to_dpad)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.peer_input_center)).assertExists()
    }

    @Test fun touchpadIsLargeAndTouchTargetsAre48dp() {
        show(phone)
        rule.onNodeWithContentDescription(str(R.string.peer_pad_hint)).assertHeightIsAtLeast(160.dp)
        for (d in listOf(R.string.cd_up, R.string.cd_left, R.string.cd_right, R.string.cd_down)) rule.onNodeWithContentDescription(str(d)).assertHeightIsAtLeast(48.dp)
    }

    @Test fun arrowsAndBackGoThroughPress() {
        show(phone)
        rule.onNodeWithContentDescription(str(R.string.cd_up)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_left)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_ok)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_back)).performClick()
        assertTrue(fake.base.pressed == listOf(RemoteKey.UP, RemoteKey.LEFT, RemoteKey.OK, RemoteKey.BACK), "${fake.base.pressed}")
    }

    @Test fun tapOnTouchpadClicksLeftAndSwipeMovesPointer() {
        show(phone)
        val pad = rule.onNodeWithContentDescription(str(R.string.peer_pad_hint))
        pad.performTouchInput { click() }
        rule.waitForIdle()
        assertTrue("click:1" in fake.input, "${fake.input}")
        pad.performTouchInput { swipeRight() }
        rule.waitForIdle()
        assertTrue(fake.input.any { it == "move" }, "${fake.input}")
    }

    @Test fun typingSendsLiveCharactersAndEnter() {
        show(phone)
        rule.onNodeWithText(str(R.string.peer_type_label)).performTextInput("ab")
        rule.waitForIdle()
        assertTrue(fake.base.typed.joinToString("") == "ab", "${fake.base.typed}")
        rule.onNodeWithContentDescription(str(R.string.cd_backspace)).performClick()
        rule.onNodeWithContentDescription(str(R.string.cd_enter)).performClick()
        assertTrue(fake.base.typed.takeLast(2) == listOf("\b", "\n"), "${fake.base.typed}")
    }

    @Test fun worksWithPlainRemoteActionsViaAdapter() {
        val plain = FakeActions()
        show(phone, plain)
        rule.onNodeWithContentDescription(str(R.string.peer_pad_hint)).performTouchInput { click() }
        rule.waitForIdle()
        assertTrue("mouseClick" in plain.calls, "${plain.calls}")
    }

    @Test fun tvPeerKeepsOldLayout() {
        show(RemotePeer("Polytron", BtDeviceKind.TV, true))
        rule.onNodeWithContentDescription(str(R.string.peer_pad_hint)).assertDoesNotExist()
        rule.onNodeWithText(str(R.string.peer_type_label)).assertDoesNotExist()
        rule.onNodeWithContentDescription(str(R.string.cd_nav_to_touchpad)).assertExists()
    }

    @Test fun noPeerKeepsOldLayout() {
        show(null)
        rule.onNodeWithContentDescription(str(R.string.peer_pad_hint)).assertDoesNotExist()
        rule.onNodeWithContentDescription(str(R.string.cd_nav_to_touchpad)).assertExists()
    }
}

/** Render PNG layar utama perangkat non-TV: terang/gelap, 360 dp, lanskap, font 1,5x, layar pendek. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "in-w360dp-h800dp-xxhdpi")
class PeerShotPortraitTest {
    @get:Rule val rule = createComposeRule()
    private fun shot(name: String, theme: ThemeMode) {
        val s = Settings(theme = theme)
        rule.setContent { Themed(s) { RemoteScreen("Xiaomi 17", States.ui(States.hid()), s, NavMode.DPAD, false, 0, PeerInputFake(), peer = phone) } }
        save(rule, name)
    }
    @Test fun light() = shot("90-peer-terang-360", ThemeMode.LIGHT)
    @Test fun dark() = shot("91-peer-gelap-360", ThemeMode.DARK)
    @Test @Config(qualifiers = "in-w360dp-h620dp-xxhdpi") fun short() = shot("92-peer-pendek-620", ThemeMode.LIGHT)
    @Test @Config(qualifiers = "in-w360dp-h900dp-xxhdpi", fontScale = 1.5f) fun bigFont() = shot("93-peer-font15", ThemeMode.LIGHT)
    @Test @Config(qualifiers = "in-w640dp-h360dp-land-xxhdpi") fun landscape() = shot("94-peer-lanskap-terang", ThemeMode.LIGHT)
    @Test @Config(qualifiers = "in-w640dp-h360dp-land-xxhdpi") fun landscapeDark() = shot("95-peer-lanskap-gelap", ThemeMode.DARK)
}

private fun save(rule: androidx.compose.ui.test.junit4.ComposeContentTestRule, name: String) {
    val dir = File("build/screenshots").apply { mkdirs() }
    val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
    File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
}
