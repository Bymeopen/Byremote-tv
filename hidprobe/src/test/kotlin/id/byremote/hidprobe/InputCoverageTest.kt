package id.byremote.hidprobe

import android.view.KeyEvent
import android.view.MotionEvent
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InputCoverageTest {
    private fun InputCoverage.mouse(action: Int = MotionEvent.ACTION_HOVER_MOVE, buttons: Int = 0, x: Float = 0f, y: Float = 0f, v: Float = 0f, h: Float = 0f) =
        onMotion(action, buttons, false, x, y, 0f, 0f, 0f, 0f, 0f, 0f, v, h)
    private fun InputCoverage.pad(x: Float = 0f, y: Float = 0f, z: Float = 0f, rz: Float = 0f, hx: Float = 0f, hy: Float = 0f, lt: Float = 0f, rt: Float = 0f) =
        onMotion(MotionEvent.ACTION_MOVE, 0, true, x, y, z, rz, hx, hy, lt, rt, 0f, 0f)

    @Test fun pointerMovementNeedsAPreviousPositionAndAChange() {
        val c = InputCoverage()
        assertEquals(emptyList(), c.mouse(x = 10f, y = 10f)) // posisi pertama hanya titik awal
        assertEquals(listOf(Feature.MOUSE_MOVE), c.mouse(x = 12f, y = 10f))
        assertEquals(emptyList(), c.mouse(x = 12f, y = 10f)) // tidak bergerak
    }

    @Test fun eachMouseButtonAndScrollAxisIsRecognisedOnce() {
        val c = InputCoverage()
        val first = c.mouse(buttons = MotionEvent.BUTTON_PRIMARY or MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_TERTIARY or MotionEvent.BUTTON_BACK or MotionEvent.BUTTON_FORWARD, v = 1f, h = -1f)
        assertTrue(first.containsAll(listOf(Feature.CLICK_LEFT, Feature.CLICK_RIGHT, Feature.CLICK_MIDDLE, Feature.CLICK_BACK, Feature.CLICK_FORWARD, Feature.SCROLL_V, Feature.SCROLL_H)))
        assertEquals(emptyList(), c.mouse(buttons = MotionEvent.BUTTON_PRIMARY, v = 1f))
    }

    @Test fun dragIsMovementWhileThePrimaryButtonIsHeld() {
        val c = InputCoverage()
        c.mouse(x = 0f, y = 0f)
        assertEquals(listOf(Feature.MOUSE_MOVE, Feature.DRAG), c.mouse(MotionEvent.ACTION_MOVE, MotionEvent.BUTTON_PRIMARY, 5f, 5f).filter { it == Feature.MOUSE_MOVE || it == Feature.DRAG })
    }

    @Test fun keyboardKeysFallIntoTheirGroupsAndReleaseIsIgnored() {
        val c = InputCoverage()
        assertEquals(emptyList(), c.onKey(KeyEvent.KEYCODE_A, false, 0, false))
        assertEquals(listOf(Feature.KEY_LETTER), c.onKey(KeyEvent.KEYCODE_A, true, 0, false))
        assertEquals(listOf(Feature.KEY_DIGIT), c.onKey(KeyEvent.KEYCODE_5, true, 0, false))
        assertEquals(listOf(Feature.KEY_FUNCTION), c.onKey(KeyEvent.KEYCODE_F5, true, 0, false))
        assertEquals(listOf(Feature.KEY_NAV), c.onKey(KeyEvent.KEYCODE_PAGE_UP, true, 0, false))
        assertEquals(listOf(Feature.KEY_ARROW), c.onKey(KeyEvent.KEYCODE_DPAD_LEFT, true, 0, false))
        assertEquals(listOf(Feature.KEY_MEDIA), c.onKey(KeyEvent.KEYCODE_VOLUME_UP, true, 0, false))
    }

    @Test fun modifierKeysAndCombosAreSeparate() {
        val c = InputCoverage()
        assertEquals(listOf(Feature.KEY_MODIFIER), c.onKey(KeyEvent.KEYCODE_CTRL_LEFT, true, KeyEvent.META_CTRL_ON, false))
        val combo = c.onKey(KeyEvent.KEYCODE_C, true, KeyEvent.META_CTRL_ON, false)
        assertTrue(combo.containsAll(listOf(Feature.KEY_COMBO, Feature.KEY_LETTER)) && combo.size == 2)
    }

    @Test fun arrowsFromAGamepadCountAsTheDpad() {
        val c = InputCoverage()
        assertEquals(listOf(Feature.PAD_DPAD), c.onKey(KeyEvent.KEYCODE_DPAD_UP, true, 0, true))
        assertEquals(listOf(Feature.PAD_BUTTON), c.onKey(KeyEvent.KEYCODE_BUTTON_A, true, 0, true))
    }

    @Test fun sticksNeedMovementBeyondTheDeadzone() {
        val c = InputCoverage()
        assertEquals(emptyList(), c.pad(x = 0.05f, y = -0.1f))
        assertEquals(listOf(Feature.PAD_STICK_LEFT), c.pad(x = 0.8f))
        assertEquals(listOf(Feature.PAD_STICK_RIGHT), c.pad(rz = -0.5f))
        assertEquals(listOf(Feature.PAD_DPAD), c.pad(hy = -1f))
        assertEquals(listOf(Feature.PAD_TRIGGER), c.pad(rt = 0.9f))
    }

    @Test fun resetForgetsEverythingIncludingThePointerPosition() {
        val c = InputCoverage()
        c.mouse(x = 1f); c.mouse(x = 2f); c.reset()
        assertTrue(c.observed.isEmpty())
        assertEquals(emptyList(), c.mouse(x = 9f)) // titik awal baru, bukan gerak
    }
}
