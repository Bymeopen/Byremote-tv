package id.byremote.tv.driver.bthid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HidDescriptorsTest {
    /** Parser item HID pendek independen: memeriksa kolom/koleksi seimbang dan menghitung bit Input per Report ID. */
    private class Parsed(val inputBitsByReport: Map<Int, Int>, val collectionsBalanced: Boolean)

    private fun parse(bytes: ByteArray): Parsed {
        val d = bytes.map { it.toInt() and 0xFF }
        var i = 0
        var depth = 0
        var balanced = true
        var reportId = 0
        var size = 0
        var count = 0
        val bits = LinkedHashMap<Int, Int>()
        while (i < d.size) {
            val prefix = d[i]
            val dataLen = when (prefix and 3) { 3 -> 4; else -> prefix and 3 }
            val type = (prefix shr 2) and 3
            val tag = prefix shr 4
            val value = (0 until dataLen).sumOf { d[i + 1 + it] shl (8 * it) }
            when {
                type == 0 && tag == 0xA -> depth++
                type == 0 && tag == 0xC -> { depth--; if (depth < 0) balanced = false }
                type == 0 && tag == 0x8 -> bits.merge(reportId, size * count, Int::plus)
                type == 1 && tag == 0x7 -> size = value
                type == 1 && tag == 0x9 -> count = value
                type == 1 && tag == 0x8 -> reportId = value
            }
            i += 1 + dataLen
        }
        return Parsed(bits, balanced && depth == 0)
    }

    @Test fun fullDescriptorIsWellFormedWithExpectedReportSizes() {
        val p = parse(HidDescriptors.descriptor(HidProfile.FULL))
        assertTrue(p.collectionsBalanced)
        assertEquals(
            mapOf(
                ReportId.KEYBOARD to HidDescriptors.KEYBOARD_REPORT_BYTES * 8,
                ReportId.CONSUMER to HidDescriptors.CONSUMER_REPORT_BYTES * 8,
                ReportId.MOUSE to HidDescriptors.MOUSE_REPORT_BYTES * 8,
            ),
            p.inputBitsByReport,
        )
    }

    @Test fun consumerOnlyDescriptorHasOnlyReportTwo() {
        val p = parse(HidDescriptors.descriptor(HidProfile.CONSUMER_ONLY))
        assertTrue(p.collectionsBalanced)
        assertEquals(mapOf(ReportId.CONSUMER to 16), p.inputBitsByReport)
    }

    @Test fun reportBuildersMatchDeclaredSizes() {
        assertEquals(HidDescriptors.KEYBOARD_REPORT_BYTES, HidDescriptors.keyboardReport(0, 4).size)
        assertEquals(HidDescriptors.KEYBOARD_REPORT_BYTES, HidDescriptors.keyboardRelease().size)
        assertEquals(HidDescriptors.CONSUMER_REPORT_BYTES, HidDescriptors.consumerReport(ConsumerUsage.HOME).size)
        assertEquals(HidDescriptors.MOUSE_REPORT_BYTES, HidDescriptors.mouseReport(0, 1, 1).size)
    }

    @Test fun consumerReportIsLittleEndianAndHomeFitsDeclaredLogicalMax() {
        assertEquals(listOf(0x23, 0x02), HidDescriptors.consumerReport(ConsumerUsage.HOME).map { it.toInt() })
        val all = listOf(ConsumerUsage.POWER, ConsumerUsage.MENU, ConsumerUsage.PLAY_PAUSE, ConsumerUsage.NEXT, ConsumerUsage.PREVIOUS,
            ConsumerUsage.MUTE, ConsumerUsage.VOLUME_UP, ConsumerUsage.VOLUME_DOWN, ConsumerUsage.HOME, ConsumerUsage.BACK)
        assertTrue(all.all { it <= 0x03FF }, "usage melebihi Logical Maximum 0x03FF pada descriptor")
    }

    @Test fun mouseDeltasAreClampedToSignedByteRange() {
        assertEquals(listOf(0, 127, 0x81, 0, 0), HidDescriptors.mouseReport(0, 500, -500).map { it.toInt() and 0xFF })
    }

    @Test fun keyboardReportLayoutIsModifierReservedKey() {
        assertEquals(listOf(2, 0, 0x0B, 0, 0, 0, 0, 0), HidDescriptors.keyboardReport(HidDescriptors.SHIFT_MODIFIER, 0x0B).map { it.toInt() })
    }

    // Balasan GET_REPORT harus sepanjang report sebenarnya per ID; ID tak dikenal null (dijawab INVALID_RPT_ID).
    @Test fun reportSizeMatchesBuildersAndRejectsUnknownIds() {
        assertEquals(HidDescriptors.keyboardRelease().size, HidDescriptors.reportSize(ReportId.KEYBOARD))
        assertEquals(HidDescriptors.consumerReport(0).size, HidDescriptors.reportSize(ReportId.CONSUMER))
        assertEquals(HidDescriptors.mouseReport(0, 0, 0).size, HidDescriptors.reportSize(ReportId.MOUSE))
        assertEquals(null, HidDescriptors.reportSize(99))
    }
}
