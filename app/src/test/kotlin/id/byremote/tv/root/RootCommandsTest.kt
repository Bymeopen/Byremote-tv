package id.byremote.tv.root

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RootCommandsTest {
    @Test fun onlyBluetoothPackagesAreExtractedFromPmListOutput() {
        val out = """
            package:com.android.bluetooth
            package:com.google.android.apps.maps
            package:com.android.btservices
            package:com.evil.bluetooth
            package:com.android.bluetooth.extra
            package:com.android.bluetooth
        """.trimIndent()
        assertEquals(listOf("com.android.bluetooth", "com.android.btservices"), RootCommands.bluetoothPackages(out))
    }

    // Perintah root hanya boleh disusun dari nama paket dalam daftar izin; teks lain (mis. berisi titik koma) ditolak.
    @Test fun componentIsBuiltOnlyForAllowedPackageNames() {
        assertEquals("com.android.bluetooth/com.android.bluetooth.hid.HidDeviceService", RootCommands.hidDeviceComponent("com.android.bluetooth"))
        assertEquals("com.google.android.bluetooth/com.android.bluetooth.hid.HidDeviceService", RootCommands.hidDeviceComponent("com.google.android.bluetooth"))
        assertNull(RootCommands.hidDeviceComponent("com.android.bluetooth; rm -rf /"))
        assertNull(RootCommands.hidDeviceComponent("com.evil.app"))
        assertNull(RootCommands.hidDeviceComponent(""))
    }

    @Test fun pmEnableOutputIsClassified() {
        assertTrue(RootCommands.enableSucceeded("Component {com.android.bluetooth/com.android.bluetooth.hid.HidDeviceService} new state: enabled"))
        assertFalse(RootCommands.enableSucceeded("Error: java.lang.IllegalArgumentException: Unknown component: {x/y}"))
        assertFalse(RootCommands.enableSucceeded(""))
    }

    @Test fun rootIsRecognisedOnlyFromUidZero() {
        assertTrue(RootCommands.isRoot("uid=0(root) gid=0(root) groups=0(root) context=u:r:magisk:s0"))
        assertFalse(RootCommands.isRoot("uid=10234(u0_a234) gid=10234"))
        assertFalse(RootCommands.isRoot("uid=00 something"))
    }
}
