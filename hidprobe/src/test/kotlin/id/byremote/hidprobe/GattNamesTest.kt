package id.byremote.hidprobe

import java.util.UUID
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GattNamesTest {
    @Test fun bluetoothBaseUuidsRoundTripTo16Bit() {
        assertEquals(GattNames.HID_SERVICE, GattNames.short16(GattNames.uuid16(GattNames.HID_SERVICE)))
        assertEquals("Human Interface Device (0x1812)", GattNames.name(GattNames.uuid16(0x1812)))
        assertEquals("Report Map (0x2A4B)", GattNames.name(GattNames.uuid16(GattNames.REPORT_MAP)))
        assertEquals("0x1234", GattNames.name(GattNames.uuid16(0x1234))) // tidak dikenal tetapi basis Bluetooth
    }

    @Test fun vendorUuidsAreShownAsIs() {
        val vendor = UUID.fromString("12345678-1234-5678-1234-56789abcdef0")
        assertNull(GattNames.short16(vendor))
        assertEquals(vendor.toString(), GattNames.name(vendor))
    }

    @Test fun reportReferenceReadsIdAndType() {
        assertEquals("Report ID 4, Input", GattNames.reportReference(byteArrayOf(4, 1)))
        assertEquals("Report ID 1, Output", GattNames.reportReference(byteArrayOf(1, 2)))
        assertEquals("tidak valid (1 byte)", GattNames.reportReference(byteArrayOf(1)))
    }

    @Test fun pnpIdReadsVendorProductAndVersionLittleEndian() {
        val v = byteArrayOf(1, 0x34, 0x12, 0x78, 0x56, 0x01, 0x00)
        assertEquals("VID 0x1234, PID 0x5678, versi 0x0001 (Bluetooth SIG)", GattNames.pnpId(v))
        assertEquals("tidak valid (3 byte)", GattNames.pnpId(byteArrayOf(1, 2, 3)))
    }

    @Test fun hexIsTruncatedWithTheTotalLength() {
        assertEquals("01 02", GattNames.hex(byteArrayOf(1, 2)))
        assertEquals("00 01 … (4 byte)", GattNames.hex(byteArrayOf(0, 1, 2, 3), max = 2))
    }

    @Test fun gattStatusIsNamedWhenKnownAndNumericWhenNot() {
        assertEquals("0 (0x0 SUCCESS)", GattNames.status(0))
        assertEquals("21 (0x15 REMOTE_POWER_OFF)", GattNames.status(21))
        assertEquals("147 (0x93 ?)", GattNames.status(147))
    }
}
