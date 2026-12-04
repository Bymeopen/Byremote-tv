package id.byremote.tv.driver.bthid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MouseReportMergerTest {
    private fun r(b: Int, x: Int, y: Int, w: Int = 0, p: Int = 0) = HidDescriptors.mouseReport(b, x, y, w, p)
    private fun ByteArray.u() = map { it.toInt() }

    @Test fun motionIsSummedAcrossReports() {
        val m = MouseReportMerger()
        m.add(r(0, 3, -2)); m.add(r(0, 4, 5)); m.add(r(0, -1, 0, 1, 0))
        assertEquals(listOf(0, 6, 3, 1, 0), m.take()!!.u())
        assertNull(m.take())
    }

    @Test fun largeSumsAreSplitAndTheRemainderWaits() {
        val m = MouseReportMerger()
        repeat(5) { m.add(r(0, 100, 0)) }
        assertEquals(listOf(0, 127, 0, 0, 0), m.take()!!.u())
        assertEquals(listOf(0, 127, 0, 0, 0), m.take()!!.u())
        assertEquals(listOf(0, 127, 0, 0, 0), m.take()!!.u())
        assertEquals(listOf(0, 119, 0, 0, 0), m.take()!!.u())
        assertTrue(m.isEmpty)
    }

    @Test fun buttonChangesAndIdleReportsAreNeverMerged() {
        val m = MouseReportMerger()
        assertFalse(m.canMerge(r(1, 0, 0)), "klik murni harus dikirim sendiri")
        assertFalse(m.canMerge(r(0, 0, 0)), "report lepas harus dikirim sendiri")
        m.add(r(1, 2, 2)) // seret
        assertTrue(m.canMerge(r(1, 3, 3)))
        assertFalse(m.canMerge(r(0, 3, 3)), "tombol berubah di tengah gerak: urutan harus terjaga")
    }

    @Test fun heldButtonRidesWithTheMergedMotion() {
        val m = MouseReportMerger()
        m.add(r(1, 5, 0)); m.add(r(1, 5, 0))
        assertEquals(listOf(1, 10, 0, 0, 0), m.take()!!.u())
    }

    @Test fun clearDropsEverything() {
        val m = MouseReportMerger()
        m.add(r(0, 9, 9)); m.clear()
        assertTrue(m.isEmpty); assertNull(m.take())
    }

    @Test fun shortReportsAreRejected() = assertFalse(MouseReportMerger().canMerge(byteArrayOf(0, 1, 1)))
}
