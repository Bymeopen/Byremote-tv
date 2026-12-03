package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.byremote.tv.R
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.ui.screens.TouchpadFullScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Layar Touchpad: tombol klik kiri/kanan di bawah dan panah di empat sisi, mengikuti kemampuan saluran. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class TouchpadScreenTest {
    @get:Rule val rule = createComposeRule()
    private val actions = FakeActions()

    private fun show(hid: Health = Health.OK) {
        rule.setContent { Themed { TouchpadFullScreen(States.ui(States.v2(Health.FAILED), States.hid(hid), active = id.byremote.tv.controller.ChannelType.BT_HID), Settings(), actions, {}) } }
    }

    @Test fun leftAndRightClickButtonsSendTheirOwnClicks() {
        show()
        rule.onNodeWithText(str(R.string.pad_click_left).uppercase()).performClick()
        rule.onNodeWithText(str(R.string.pad_click_right).uppercase()).performClick()
        assertEquals(listOf("mouseClick", "mouseRightClick"), actions.calls.filter { it.startsWith("mouse") && it.endsWith("lick") })
    }

    @Test fun fourEdgeArrowsPressTheirKeys() {
        show()
        for ((desc, key) in listOf(R.string.cd_up to RemoteKey.UP, R.string.cd_down to RemoteKey.DOWN, R.string.cd_left to RemoteKey.LEFT, R.string.cd_right to RemoteKey.RIGHT)) {
            rule.onNode(androidx.compose.ui.test.hasContentDescription(str(desc)) and androidx.compose.ui.test.hasClickAction()).assertIsEnabled().performClick()
            assertTrue(key in actions.pressed, "tombol $key tidak terkirim: ${actions.pressed}")
        }
    }

    @Test fun clickButtonsAreDisabledWhenBluetoothHidIsDown() {
        show(Health.FAILED)
        rule.onNodeWithText(str(R.string.pad_click_left).uppercase()).assertIsNotEnabled()
        rule.onNodeWithText(str(R.string.pad_click_right).uppercase()).assertIsNotEnabled()
    }

    // Tata letak: panah di empat sisi area touchpad, klik kiri/kanan berdampingan di bawahnya, tidak ada yang saling menimpa.
    @Test fun arrowsSitAtTheFourEdgesAndTheClickButtonsBelowThem() {
        show()
        fun bounds(desc: Int) = rule.onNode(androidx.compose.ui.test.hasContentDescription(str(desc)) and androidx.compose.ui.test.hasClickAction()).getBoundsInRoot()
        val up = bounds(R.string.cd_up); val down = bounds(R.string.cd_down); val left = bounds(R.string.cd_left); val right = bounds(R.string.cd_right)
        assertTrue(up.top < left.top && left.top < down.top, "atas, kiri/kanan, bawah harus berurutan dari atas ke bawah")
        assertTrue(left.right <= up.left && up.right <= right.left, "kiri, atas/bawah, kanan harus berurutan dari kiri ke kanan")
        val clickLeft = rule.onNodeWithText(str(R.string.pad_click_left).uppercase()).getBoundsInRoot()
        val clickRight = rule.onNodeWithText(str(R.string.pad_click_right).uppercase()).getBoundsInRoot()
        assertTrue(down.bottom <= clickLeft.top, "panah bawah tidak boleh menimpa tombol klik")
        assertTrue(clickLeft.right <= clickRight.left, "klik kiri di sebelah kiri klik kanan")
    }
}
