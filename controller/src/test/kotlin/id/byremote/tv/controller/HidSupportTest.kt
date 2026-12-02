package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HidSupportTest {
    private fun pre(feature: Boolean = true, adapter: Boolean = true, sdk: Int = 33, enabled: Boolean = true, perm: Boolean = true) =
        HidSupport.precheck(feature, adapter, sdk, enabled, perm)

    @Test fun readyPhoneProceedsToProbe() = assertNull(pre())

    @Test fun noBluetoothFeatureOrAdapterIsReportedFirst() {
        assertEquals(HidSupportVerdict.NO_BLUETOOTH, pre(feature = false, enabled = false, perm = false))
        assertEquals(HidSupportVerdict.NO_BLUETOOTH, pre(adapter = false))
    }

    @Test fun androidBelowNineHasNoHidDeviceApi() = assertEquals(HidSupportVerdict.API_TOO_OLD, pre(sdk = 27))

    @Test fun minimumSupportedSdkProceeds() = assertNull(pre(sdk = HidSupport.MIN_SDK, perm = true))

    // Izin dicek sebelum status Bluetooth: tanpa izin di Android 12+ isEnabled melempar SecurityException.
    @Test fun missingPermissionWinsOverBluetoothOff() = assertEquals(HidSupportVerdict.PERMISSION_MISSING, pre(enabled = false, perm = false))

    @Test fun bluetoothOffWithPermission() = assertEquals(HidSupportVerdict.BLUETOOTH_OFF, pre(enabled = false))

    @Test fun runtimePermissionStartsAtAndroid12() {
        assertFalse(HidSupport.needsRuntimePermission(30))
        assertTrue(HidSupport.needsRuntimePermission(31))
        assertTrue(HidSupport.needsRuntimePermission(33))
    }
}
