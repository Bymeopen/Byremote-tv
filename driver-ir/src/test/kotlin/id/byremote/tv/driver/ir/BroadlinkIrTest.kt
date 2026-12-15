package id.byremote.tv.driver.ir

import java.io.File
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BroadlinkIrTest {
    private fun frame(vararg data: Int): String {
        val body = data.map { it.toByte() }.toByteArray()
        val head = byteArrayOf(0x26, 0, (body.size and 0xFF).toByte(), (body.size shr 8).toByte())
        return Base64.getEncoder().encodeToString(head + body)
    }

    @Test fun decodesShortAndEscapedDurations() {
        // 0x12 = 18 satuan; 0x00 0x01 0x2c = 300 satuan (escape); satuan = 1e6/32768 µs
        val d = BroadlinkIr.decode(frame(0x12, 0x00, 0x01, 0x2C, 0x12, 0x12))!!
        assertEquals(listOf(549, 9155, 549, 549), d.toList())
    }
    @Test fun rejectsGarbage() {
        assertNull(BroadlinkIr.decode("bukan base64!!"))
        assertNull(BroadlinkIr.decode(Base64.getEncoder().encodeToString(byteArrayOf(0x30, 0, 2, 0, 1, 1)))) // bukan 0x26
        assertNull(BroadlinkIr.decode(frame(0x12))) // kurang dari dua durasi
        assertEquals(listOf(549, 549), BroadlinkIr.decode(frame(0x12, 0x12, 0x00, 0x01))!!.toList()) // escape terpotong di ujung dibuang
    }
    @Test fun patternUses38kHz() { assertEquals(38_000, BroadlinkIr.pattern(frame(0x12, 0x12))!!.carrierHz) }

    /** Data nyata (SmartIR Hisense 1524): header remote AC ≈ 9 ms menyala + 4,4 ms mati. */
    @Test fun realHisenseFrameHasTheTypicalHeader() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "ir-db/ac-smartir/Hisense/1524.json") }.first { it.isFile }
        val off = Regex("\"off\":\"([^\"]+)\"").find(root.readText())!!.groupValues[1]
        val d = assertNotNull(BroadlinkIr.decode(off))
        assertTrue(d[0] in 8_500..9_500 && d[1] in 4_000..4_800, "header ${d[0]}/${d[1]}")
        assertTrue(d.sum() < IrPattern.MAX_TOTAL_US)
    }
}

class BroadlinkIrRegressionTest {
    /** LG 1067: panjang tertulis 64 tetapi berkas diberi padding nol; tidak boleh gagal didekode. */
    @Test fun paddedFrameWithDeclaredLengthDecodes() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "ir-db/ac-smartir/LG/1067.json") }.first { it.isFile }
        val code = Regex("\"24\":\"([^\"]+)\"").find(root.readText())!!.groupValues[1]
        val d = assertNotNull(BroadlinkIr.decode(code))
        assertEquals(60, d.size)
    }
}
