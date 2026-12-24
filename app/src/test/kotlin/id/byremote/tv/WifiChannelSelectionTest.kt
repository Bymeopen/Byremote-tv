package id.byremote.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiChannelSelectionTest {
    @Test fun entriHanyaBluetoothTanpaSaluranWifi() = assertFalse(usesWifiChannel(false, null, "AA:BB:CC:DD:EE:FF"))

    @Test fun entriWifiTetapMemakaiSaluranWifi() {
        assertTrue(usesWifiChannel(false, "sidik", null))
        assertTrue(usesWifiChannel(false, "sidik", "AA:BB:CC:DD:EE:FF"))
        assertTrue(usesWifiChannel(false, null, null))
    }

    @Test fun tvSamsungLgTidakMemakaiSaluranAndroidTv() = assertFalse(usesWifiChannel(true, "sidik", null))
}
