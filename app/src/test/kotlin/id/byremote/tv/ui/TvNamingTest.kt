package id.byremote.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TvNamingTest {
    @Test fun appendsTheSuffixOnce() {
        assertEquals("102 Polytron TV (Bluetooth)", TvNaming.bluetoothEntry("102 Polytron TV", "Bluetooth"))
        assertEquals("102 Polytron TV (Bluetooth)", TvNaming.bluetoothEntry("102 Polytron TV (Bluetooth)", "Bluetooth"))
    }
    @Test fun blankOrPlainBluetoothStaysPlain() {
        assertEquals("Bluetooth", TvNaming.bluetoothEntry(null, "Bluetooth")); assertEquals("Bluetooth", TvNaming.bluetoothEntry("  ", "Bluetooth"))
        assertEquals("Bluetooth", TvNaming.bluetoothEntry("Bluetooth", "Bluetooth"))
    }
}
