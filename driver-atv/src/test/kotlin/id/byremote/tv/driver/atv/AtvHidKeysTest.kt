package id.byremote.tv.driver.atv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import remote.Remotemessage.RemoteKeyCode

class AtvHidKeysTest {
    @Test fun functionKeysMapInOrder() {
        for (n in 1..12) assertEquals(RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_F1_VALUE + n - 1), AtvHidKeys.codeFor(0x3A + n - 1))
        assertEquals(RemoteKeyCode.KEYCODE_F12, AtvHidKeys.codeFor(0x45))
    }
    @Test fun editingAndNavigationKeys() {
        assertEquals(RemoteKeyCode.KEYCODE_DEL, AtvHidKeys.codeFor(0x2A))
        assertEquals(RemoteKeyCode.KEYCODE_FORWARD_DEL, AtvHidKeys.codeFor(0x4C))
        assertEquals(RemoteKeyCode.KEYCODE_TAB, AtvHidKeys.codeFor(0x2B))
        assertEquals(RemoteKeyCode.KEYCODE_ESCAPE, AtvHidKeys.codeFor(0x29))
        assertEquals(RemoteKeyCode.KEYCODE_MOVE_HOME, AtvHidKeys.codeFor(0x4A))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP, AtvHidKeys.codeFor(0x52))
    }
    @Test fun unknownUsageIsNull() { assertNull(AtvHidKeys.codeFor(0x04)); assertNull(AtvHidKeys.codeFor(0x46)) }
}
