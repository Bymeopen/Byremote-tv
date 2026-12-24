package id.byremote.hidprobe

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class LogFilterTest {
    private val lines = listOf(
        "10:00:00.000 KEY tekan KEYCODE_A",
        "10:00:00.001 BLE: pemindaian dimulai (semua perangkat)",
        "10:00:00.002 Klasik: HID host connect(AA) DITOLAK SecurityException",
        "10:00:00.003 BT: ACL TERSAMBUNG x",
        "10:00:00.004 === TANDA 1 10:00:00.004 epoch_ms=1 ===",
    )

    private fun pick(f: LogFilter, q: String = "") = lines.indices.filter { LogFilter.matches(lines[it], f, q) }

    @Test fun categoriesSelectTheirLinesAndKeepMarks() {
        assertEquals(listOf(0, 1, 2, 3, 4), pick(LogFilter.ALL))
        assertEquals(listOf(0, 4), pick(LogFilter.INPUT))
        assertEquals(listOf(1, 4), pick(LogFilter.BLE))
        assertEquals(listOf(2, 4), pick(LogFilter.CLASSIC))
        assertEquals(listOf(3, 4), pick(LogFilter.SYSTEM))
        assertEquals(listOf(2, 4), pick(LogFilter.PROBLEM))
    }

    @Test fun searchIgnoresCaseAndCombinesWithCategory() {
        assertEquals(listOf(2), pick(LogFilter.ALL, "securityexception"))
        assertEquals(emptyList(), pick(LogFilter.BLE, "KEYCODE"))
    }

    @Test fun inspectExplanationIsNotAProblem() {
        assertTrue(LogFilter.isProblem("BLE: baca x gagal, status=5"))
        assertFalse(LogFilter.isProblem("Inspeksi AA: baris TIDAK DIJAWAB adalah perilaku Android, BUKAN cacat pengirim"))
    }
}
