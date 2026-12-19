package id.byremote.hidprobe

import android.view.InputDevice
import android.view.MotionEvent
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProbeLogicTest {
    private val bt = setOf("POCO F4 GT")

    @Test fun builtInPhoneDevicesAreNotBluetooth() {
        for (n in listOf("gpio-keys", "pmic_resin", "pmic_pwrkey", "Xiaomi_Touch_Input_0", "uinput-fpc"))
            assertEquals(Origin.BUILTIN, InputOrigin.classify(n, false, null, bt), n)
        assertFalse(Origin.BUILTIN.counts)
    }

    @Test fun nameMatchingABondedDeviceIsBluetoothEvenIfItLooksLikeATouchName() {
        assertEquals(Origin.BLUETOOTH, InputOrigin.classify(" poco f4 gt ", false, null, bt))
        assertEquals(Origin.BLUETOOTH, InputOrigin.classify("Mouse X", false, true, emptySet()))
    }

    @Test fun virtualAndExplicitlyInternalAreBuiltin() {
        assertEquals(Origin.BUILTIN, InputOrigin.classify("POCO F4 GT", true, null, bt))
        assertEquals(Origin.BUILTIN, InputOrigin.classify("sesuatu", false, false, emptySet()))
    }

    @Test fun unknownIsStillCountedButFlagged() {
        val o = InputOrigin.classify("Remote Aneh", false, null, emptySet())
        assertEquals(Origin.UNKNOWN, o); assertTrue(o.counts)
    }

    @Test fun pureTouchscreenIsSeparatedFromMouseAndStylus() {
        assertTrue(InputOrigin.isPureTouchscreen(InputDevice.SOURCE_TOUCHSCREEN))
        assertFalse(InputOrigin.isPureTouchscreen(InputDevice.SOURCE_MOUSE))
        assertFalse(InputOrigin.isPureTouchscreen(InputDevice.SOURCE_TOUCHSCREEN or InputDevice.SOURCE_STYLUS))
        assertFalse(InputOrigin.isPureTouchscreen(InputDevice.SOURCE_GAMEPAD))
    }

    @Test fun clickAndDragViaTheTouchPathAreDetected() {
        val c = InputCoverage()
        assertEquals(listOf(Feature.CLICK_LEFT), c.onMotion(MotionEvent.ACTION_DOWN, MotionEvent.BUTTON_PRIMARY, false, 5f, 5f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
        val moved = c.onMotion(MotionEvent.ACTION_MOVE, MotionEvent.BUTTON_PRIMARY, false, 9f, 5f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        assertEquals(listOf(Feature.MOUSE_MOVE, Feature.DRAG), moved)
    }

    @Test fun relativePointerCaptureCountsDeltasAsMovement() {
        val c = InputCoverage()
        assertEquals(listOf(Feature.MOUSE_MOVE), c.onMotion(MotionEvent.ACTION_MOVE, 0, false, 3f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, relative = true))
        assertEquals(emptyList(), c.onMotion(MotionEvent.ACTION_MOVE, 0, false, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, relative = true))
    }

    @Test fun eventAgeAndMarkFormats() {
        assertEquals("belum ada event", eventAgeText(0, 5000))
        assertEquals("event terakhir 2.5 dtk lalu", eventAgeText(1000, 3500))
        assertEquals("=== TANDA 3 12:00:01.234 epoch_ms=99 ===", markLine(3, "12:00:01.234", 99))
    }

    @Test fun inspectWarnsOnlyForBondedAndConnected() {
        assertNull(inspectWarning("AA:BB", setOf("aa:bb"), emptySet()))
        assertNull(inspectWarning("AA:BB", emptySet(), setOf("AA:BB")))
        assertTrue(inspectWarning("aa:bb", setOf("AA:BB"), setOf("AA:BB"))!!.contains("GATT"))
    }

    @Test fun sessionSummaryCountsPerDeviceAndAcl() {
        val s = SessionStats()
        s.onEvent("POCO", "KEY"); s.onEvent("POCO", "KEY"); s.onEvent("Mouse", "GERAK")
        s.onDeviceAppeared("POCO [046D:C52B] (kemungkinan Bluetooth)")
        s.onAcl("aa:bb", true); s.onAcl("AA:BB", false); s.onAcl("AA:BB", true)
        val t = s.summary()
        assertTrue("POCO: KEY=2" in t && "Mouse: GERAK=1" in t, t)
        assertTrue("AA:BB tersambung=2 terputus=1" in t, t)
        assertTrue("POCO [046D:C52B]" in t)
        assertTrue("tidak ada" in SessionStats().summary())
    }
}
