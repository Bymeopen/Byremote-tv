package id.byremote.hidprobe

import android.view.InputDevice
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InputSourcesTest {
    @Test fun keyboardAndGamepadSourcesGetReadableNames() {
        assertEquals("keyboard", InputSources.describe(InputDevice.SOURCE_KEYBOARD))
        assertEquals("keyboard+dpad+gamepad", InputSources.describe(InputDevice.SOURCE_KEYBOARD or InputDevice.SOURCE_DPAD or InputDevice.SOURCE_GAMEPAD))
        assertEquals("mouse", InputSources.describe(InputDevice.SOURCE_MOUSE))
    }

    @Test fun unknownSourcesAreShownAsHex() = assertEquals("0x1", InputSources.describe(0x1))

    @Test fun onlyRemoteLikeSourcesCount() {
        assertTrue(InputSources.isRemoteLike(InputDevice.SOURCE_GAMEPAD))
        assertTrue(InputSources.isRemoteLike(InputDevice.SOURCE_KEYBOARD))
        assertFalse(InputSources.isRemoteLike(InputDevice.SOURCE_TOUCHSCREEN))
    }
}
