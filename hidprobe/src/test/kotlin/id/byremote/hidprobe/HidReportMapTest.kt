package id.byremote.hidprobe

import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidProfile
import id.byremote.tv.driver.bthid.ReportId
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HidReportMapTest {
    private val known = mapOf(
        "FULL" to HidDescriptors.descriptor(HidProfile.FULL),
        "GAMEPAD" to HidDescriptors.descriptor(HidProfile.GAMEPAD),
        "CONSUMER_ONLY" to HidDescriptors.descriptor(HidProfile.CONSUMER_ONLY),
    )

    @Test fun fullProfileListsKeyboardConsumerAndMouseWithTheirReportSizes() {
        val info = HidReportMap.parse(HidDescriptors.descriptor(HidProfile.FULL))
        assertTrue(info.balanced)
        assertEquals(listOf("Keyboard", "Consumer Control", "Mouse"), info.applications)
        assertEquals(
            mapOf(ReportId.KEYBOARD to 64, ReportId.CONSUMER to 16, ReportId.MOUSE to 40),
            info.inputBitsByReport,
        )
    }

    @Test fun allProfileListsFourApplicationsIncludingTheGamepad() {
        val info = HidReportMap.parse(HidDescriptors.descriptor(HidProfile.ALL))
        assertTrue(info.balanced)
        assertEquals(listOf("Keyboard", "Consumer Control", "Mouse", "Game Pad"), info.applications)
    }

    @Test fun gamepadProfileHasAGamePadOf7BytesPlusConsumer() {
        val info = HidReportMap.parse(HidDescriptors.descriptor(HidProfile.GAMEPAD))
        assertTrue(info.balanced)
        assertEquals(listOf("Game Pad", "Consumer Control"), info.applications)
        assertEquals(HidDescriptors.GAMEPAD_REPORT_BYTES * 8, info.inputBitsByReport[ReportId.GAMEPAD])
        assertTrue("ID ${ReportId.GAMEPAD}: 7 byte (56 bit)" in info.reportLines())
    }

    @Test fun matchNameFindsTheExactByremoteDescriptorAndOnlyThat() {
        assertEquals("GAMEPAD", HidReportMap.matchName(HidDescriptors.descriptor(HidProfile.GAMEPAD), known))
        assertEquals("FULL", HidReportMap.matchName(HidDescriptors.descriptor(HidProfile.FULL), known))
        assertNull(HidReportMap.matchName(HidDescriptors.descriptor(HidProfile.FULL).copyOf(10), known))
        assertNull(HidReportMap.matchName(ByteArray(0), known))
    }

    @Test fun unbalancedOrTruncatedMapsAreReportedAsInvalidInsteadOfCrashing() {
        // Collection dibuka tapi tidak ditutup.
        assertFalse(HidReportMap.parse(byteArrayOf(0x05, 0x01, 0x09, 0x06, 0xA1.toByte(), 0x01)).balanced)
        // Item dua byte yang terpotong di akhir.
        assertFalse(HidReportMap.parse(byteArrayOf(0x05, 0x01, 0x26)).balanced)
        // Collection ditutup tanpa dibuka.
        assertFalse(HidReportMap.parse(byteArrayOf(0xC0.toByte())).balanced)
        assertEquals(emptyList(), HidReportMap.parse(ByteArray(0)).applications)
    }

    @Test fun unknownTopLevelUsageIsShownWithItsNumbers() {
        val info = HidReportMap.parse(byteArrayOf(0x05, 0xFF.toByte(), 0x09, 0x01, 0xA1.toByte(), 0x01, 0xC0.toByte()))
        assertEquals(listOf("Usage page 0xFF, usage 0x01"), info.applications)
    }
}
