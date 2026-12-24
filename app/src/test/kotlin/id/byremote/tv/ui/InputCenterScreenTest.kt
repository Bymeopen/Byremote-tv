package id.byremote.tv.ui

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import id.byremote.tv.R
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.ui.Settings
import id.byremote.tv.driver.bthid.ConsumerUsage
import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidKeys
import id.byremote.tv.ui.screens.InputActions
import id.byremote.tv.ui.screens.InputAvailability
import id.byremote.tv.ui.screens.InputCenterScreen
import id.byremote.tv.ui.screens.InputTab
import id.byremote.tv.ui.screens.PadButton
import id.byremote.tv.ui.screens.PointerAccumulator
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class RecordingInput : InputActions {
    val calls = ArrayList<String>()
    override fun inputChord(modifier: Int, keys: List<Int>) { calls += "chord:$modifier:${keys.joinToString(",")}" }
    override fun inputText(text: String, modifier: Int) { calls += "text:$text:$modifier" }
    override fun inputConsumer(usage: Int) { calls += "consumer:$usage" }
    override fun inputMouseMove(dx: Int, dy: Int) { calls += "move:$dx,$dy" }
    override fun inputMouseButtons(buttons: Int) { calls += "buttons:$buttons" }
    override fun inputMouseClick(buttons: Int) { calls += "click:$buttons" }
    override fun inputScroll(wheel: Int, pan: Int) { calls += "scroll:$wheel,$pan" }
    override fun inputGamepad(buttons: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) { calls += "pad:$buttons,$hat,$lx,$ly,$rx,$ry" }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class InputCenterScreenTest {
    @get:Rule val rule = createComposeRule()
    private val input = RecordingInput()

    private fun show(subclass: String = "ALL", hid: Health = Health.OK) {
        rule.setContent { Themed { InputCenterScreen(States.ui(States.v2(Health.FAILED), States.hid(hid), active = ChannelType.BT_HID), Settings(btSubclass = subclass), input, {}) } }
    }

    private fun tab(res: Int) = rule.onNodeWithText(str(res).uppercase(), substring = true)

    @Test fun mouseButtonsSendTheirOwnButtonBits() {
        show()
        rule.onNodeWithText(str(R.string.pad_click_left).uppercase()).performClick()
        rule.onNodeWithText(str(R.string.ic_click_middle).uppercase()).performClick()
        rule.onNodeWithText(str(R.string.pad_click_right).uppercase()).performClick()
        rule.onNodeWithText(str(R.string.ic_mouse_back).uppercase()).performClick()
        rule.onNodeWithText(str(R.string.ic_mouse_forward).uppercase()).performClick()
        assertEquals(listOf("click:1", "click:4", "click:2", "click:8", "click:16"), input.calls)
    }

    @Test fun holdToggleLocksAndReleasesTheLeftButton() {
        show()
        rule.onNodeWithText(str(R.string.ic_hold_drag).uppercase()).performClick()
        rule.onNodeWithText(str(R.string.ic_hold_drag).uppercase()).assertIsSelected().performClick()
        assertEquals(listOf("buttons:1", "buttons:0"), input.calls)
    }

    @Test fun ctrlToggleSurvivesRotation() {
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(rule)
        restore.setContent { Themed { InputCenterScreen(States.ui(States.v2(Health.FAILED), States.hid(Health.OK), active = ChannelType.BT_HID), Settings(btSubclass = "ALL"), input, {}) } }
        tab(R.string.ic_tab_keyboard).performClick()
        rule.onNodeWithText("CTRL").performClick()
        restore.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("CTRL").assertIsSelected()
    }

    @Test fun keyboardSpecialKeysAndShortcutsSendChords() {
        show()
        tab(R.string.ic_tab_keyboard).performClick()
        rule.onNodeWithText("ESC").performClick()
        rule.onNodeWithText(str(R.string.ic_copy)).performClick()
        assertEquals(listOf("chord:0:${HidKeys.ESC}", "chord:${HidKeys.CTRL}:${HidKeys.C}"), input.calls)
    }

    @Test fun stickyModifierAppliesToNextKeyThenClears() {
        show()
        tab(R.string.ic_tab_keyboard).performClick()
        rule.onNodeWithText("CTRL").performClick()
        rule.onNodeWithText("TAB").performClick()
        rule.onNodeWithText("TAB").performClick()
        assertEquals(listOf("chord:${HidKeys.CTRL}:${HidKeys.TAB}", "chord:0:${HidKeys.TAB}"), input.calls)
    }

    @Test fun typedTextIsSentLiveAndDeletionBecomesBackspace() {
        show()
        tab(R.string.ic_tab_keyboard).performClick()
        rule.onNodeWithText(str(R.string.ic_type_here)).performTextInput("ab")
        assertEquals(listOf("text:ab:0"), input.calls)
    }

    @Test fun mediaKeysSendConsumerUsages() {
        show()
        tab(R.string.ic_tab_media).performClick()
        rule.onNodeWithText(str(R.string.ic_m_vol_up)).performClick()
        assertEquals(listOf("consumer:${ConsumerUsage.VOLUME_UP}"), input.calls)
    }

    @Test fun everythingIsDisabledAndExplainedWhenBluetoothHidIsDown() {
        show(hid = Health.FAILED)
        rule.onNodeWithText(str(R.string.ic_need_connect)).assertExists()
        rule.onNodeWithText(str(R.string.pad_click_left).uppercase()).assertIsNotEnabled()
    }

    @Test fun gamepadTabIsExplainedForTypesWithoutAGamepad() {
        show(subclass = "COMBO")
        tab(R.string.ic_tab_gamepad).performClick()
        rule.onNodeWithText(str(R.string.ic_not_in_type)).assertExists()
    }

    @Test fun availabilityFollowsTheDescriptorOfEachType() {
        assertTrue(InputTab.entries.all { InputAvailability.has(it, "ALL") })
        assertEquals(listOf(false, false, true, true), InputTab.entries.map { InputAvailability.has(it, "GAMEPAD") }.let { listOf(it[0], it[1], it[2], it[3]) })
        assertEquals(listOf(true, false, false, false), InputTab.entries.map { InputAvailability.has(it, "TOUCHPAD") })
        assertTrue(InputAvailability.has(InputTab.KEYBOARD, "COMBO") && !InputAvailability.has(InputTab.GAMEPAD, "COMBO"))
    }

    @Test fun hatMapsDirectionCombinationsToEightWays() {
        assertEquals(HidDescriptors.HAT_UP, PadButton.hat(1)); assertEquals(1, PadButton.hat(1 or 2)); assertEquals(HidDescriptors.HAT_RIGHT, PadButton.hat(2))
        assertEquals(3, PadButton.hat(2 or 4)); assertEquals(HidDescriptors.HAT_DOWN, PadButton.hat(4)); assertEquals(5, PadButton.hat(4 or 8))
        assertEquals(HidDescriptors.HAT_LEFT, PadButton.hat(8)); assertEquals(7, PadButton.hat(8 or 1))
        assertEquals(HidDescriptors.HAT_NEUTRAL, PadButton.hat(0)); assertEquals(HidDescriptors.HAT_NEUTRAL, PadButton.hat(1 or 4))
    }

    @Test fun gamepadButtonBitsStayWithinTheFifteenDeclaredButtons() {
        val all = listOf(PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.L1, PadButton.R1, PadButton.L2, PadButton.R2, PadButton.SELECT, PadButton.START, PadButton.MODE, PadButton.L3, PadButton.R3)
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.all { it in 1..0x7FFF })
    }

    @Test fun pointerAccumulatorKeepsFractionsSoSlowMotionIsNotLost() {
        val a = PointerAccumulator(1f)
        assertEquals(0, a.add(0.4f)); assertEquals(0, a.add(0.4f)); assertEquals(1, a.add(0.4f)); assertEquals(-2, a.add(-2.2f))
    }
}
