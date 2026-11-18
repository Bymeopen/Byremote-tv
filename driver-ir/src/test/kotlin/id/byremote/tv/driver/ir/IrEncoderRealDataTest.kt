package id.byremote.tv.driver.ir

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Mencocokkan encoder dengan tangkapan raw nyata (lihat RealCaptures.kt) dan dengan spesifikasi. */
class IrEncoderRealDataTest {
    private fun encoded(protocol: String, address: Long, command: Long) =
        assertIs<EncodeResult.Encoded>(IrEncoder.encode(IrSignal.Parsed("x", protocol, address, command))).pattern

    private fun near(expected: Int, actual: Int, tol: Double = 0.35) = abs(expected - actual) <= expected * tol

    @Test fun parsedSignalMatchesRealCaptureElementByElement() {
        assertTrue(REAL_CAPTURES.size >= 5)
        for (c in REAL_CAPTURES) {
            val p = encoded(c.protocol, c.address.toLong(), c.command.toLong())
            // SIRC: frame pertama saja (tangkapan memuat 1 frame; ruang penutup bukan bagian frame kami).
            val n = if (c.protocol == "SIRC") c.raw.size - 1 else c.raw.size
            assertTrue(p.durationsUs.size >= n, "${c.protocol} ${c.button}: panjang ${p.durationsUs.size} < $n")
            for (i in 0 until n) {
                assertTrue(near(c.raw[i], p.durationsUs[i]), "${c.protocol} ${c.file}/${c.button} elemen $i: nyata ${c.raw[i]} vs encoder ${p.durationsUs[i]}")
            }
        }
    }

    // Samsung32 Power (alamat 07, perintah 02) = kode remote Samsung terkenal 0xE0E040BF (dibaca MSB dulu).
    @Test fun samsungPowerEqualsWellKnownE0E040BF() {
        val bits = "E0E040BF".chunked(2).joinToString("") { it.toInt(16).toString(2).padStart(8, '0') }
        val expected = ArrayList<Int>().apply {
            add(4500); add(4500)
            for (b in bits) { add(550); add(if (b == '1') 1650 else 550) }
            add(550)
        }
        assertEquals(expected, encoded("Samsung32", 0x07, 0x02).durationsUs.toList())
        assertEquals(38_000, encoded("Samsung32", 7, 2).carrierHz)
    }

    @Test fun necBitOrderAndInversion() {
        val p = encoded("NEC", 0x04, 0x08).durationsUs
        assertEquals(67, p.size)
        val bits = (0 until 32).map { if (p[3 + 2 * it] > 1000) 1 else 0 }
        fun byteAt(k: Int) = (0 until 8).sumOf { bits[8 * k + it] shl it }
        assertEquals(listOf(0x04, 0xFB, 0x08, 0xF7), listOf(byteAt(0), byteAt(1), byteAt(2), byteAt(3)))
    }

    @Test fun necExtUsesSixteenBitFieldsWithoutInversion() {
        val p = encoded("NECext", 0x1234, 0xABCD).durationsUs
        val bits = (0 until 32).map { if (p[3 + 2 * it] > 1000) 1 else 0 }
        fun byteAt(k: Int) = (0 until 8).sumOf { bits[8 * k + it] shl it }
        assertEquals(listOf(0x34, 0x12, 0xCD, 0xAB), listOf(byteAt(0), byteAt(1), byteAt(2), byteAt(3)))
    }

    private fun sircFrameBits(d: IntArray, from: Int, count: Int) = (0 until count).map { if (d[from + 2 + 2 * it] > 900) 1 else 0 }

    @Test fun sircSendsThreeFramesOn45msPeriodWithCommandThenAddress() {
        val p = encoded("SIRC", address = 1, command = 101)
        assertEquals(40_000, p.carrierHz)
        val frameLen = 2 + 12 * 2 - 1
        val frames = 3
        assertEquals(frames * frameLen + (frames - 1), p.durationsUs.size)
        val bits = sircFrameBits(p.durationsUs, 0, 12)
        val value = bits.withIndex().sumOf { (i, b) -> b shl i }
        assertEquals(101, value and 0x7F)
        assertEquals(1, value shr 7)
        val frameUs = p.durationsUs.take(frameLen).sum()
        assertEquals(45_000, frameUs + p.durationsUs[frameLen])
    }

    @Test fun sirc15And20UseWiderAddressFields() {
        assertEquals(3 * (2 + 15 * 2 - 1) + 2, encoded("SIRC15", 0xAB, 5).durationsUs.size)
        assertEquals(3 * (2 + 20 * 2 - 1) + 2, encoded("SIRC20", 0x1FFF, 5).durationsUs.size)
    }

    // RC5: tidak ada pasangan tangkapan nyata; diverifikasi dengan dekoder Manchester independen terhadap spesifikasi.
    @Test fun rc5ManchesterDecodesBackToFrameBits() {
        val p = encoded("RC5", address = 5, command = 12)
        assertEquals(36_000, p.carrierHz)
        val halves = ArrayList<Boolean>()
        p.durationsUs.forEachIndexed { i, us -> repeat(us / 889) { halves += (i % 2 == 0) } }
        val all = listOf(false) + halves // bit pertama (1) diawali ruang yang dibuang encoder
        val padded = if (all.size % 2 == 1) all + false else all
        val bits = padded.chunked(2).take(14).map { (a, b) -> if (!a && b) 1 else if (a && !b) 0 else -1 }
        assertEquals(listOf(1, 1, 0, 0, 0, 1, 0, 1, 0, 0, 1, 1, 0, 0), bits)
    }

    @Test fun outOfRangeFieldsAreInvalid() {
        assertIs<EncodeResult.Invalid>(IrEncoder.encode(IrSignal.Parsed("x", "RC5", 32, 0)))
        assertIs<EncodeResult.Invalid>(IrEncoder.encode(IrSignal.Parsed("x", "RC5", 0, 64)))
        assertIs<EncodeResult.Invalid>(IrEncoder.encode(IrSignal.Parsed("x", "SIRC", 32, 0)))
        assertIs<EncodeResult.Invalid>(IrEncoder.encode(IrSignal.Parsed("x", "SIRC", 0, 128)))
        assertIs<EncodeResult.Invalid>(IrEncoder.encode(IrSignal.Parsed("x", "SIRC20", 1 shl 13, 0)))
    }

    @Test fun knownButUnimplementedProtocolsAreRejectedWithTheirName() {
        for (name in listOf("Kaseikyo", "RC6", "RC5X", "RCA", "Pioneer", "NEC42", "Tidak-Dikenal")) {
            assertEquals(EncodeResult.Unsupported(name), IrEncoder.encode(IrSignal.Parsed("x", name, 1, 1)))
        }
    }

    // FR-IR-002: pola ≥ 2 detik ditolak.
    @Test fun rawPatternOfTwoSecondsOrMoreIsRejected() {
        val just = IrSignal.Raw("x", 38_000, 0.33, IntArray(2) { 999_999 }) // 1.999.998 µs
        val over = IrSignal.Raw("x", 38_000, 0.33, IntArray(2) { 1_000_000 }) // tepat 2.000.000 µs
        assertIs<EncodeResult.Encoded>(IrEncoder.encode(just))
        assertIs<EncodeResult.Invalid>(IrEncoder.encode(over))
    }

    @Test fun everyEncodedProtocolStaysUnderTwoSeconds() {
        for ((proto, addr, cmd) in listOf(Triple("NEC", 255L, 255L), Triple("NECext", 65535L, 65535L), Triple("Samsung32", 255L, 255L),
            Triple("RC5", 31L, 63L), Triple("SIRC", 31L, 127L), Triple("SIRC15", 255L, 127L), Triple("SIRC20", 8191L, 127L))) {
            val p = encoded(proto, addr, cmd)
            assertTrue(p.totalUs in 1 until IrPattern.MAX_TOTAL_US, "$proto ${p.totalUs}")
            assertTrue(p.durationsUs.all { it > 0 })
        }
    }
}

class IrEncoderRegressionTest {
    private fun rc5(toggle: Boolean) = (IrEncoder.encode(IrSignal.Parsed("x", "RC5", 5, 12), rc5Toggle = toggle) as EncodeResult.Encoded).pattern

    @Test fun rc5ToggleBitFlipsThePatternAndNothingElse() {
        val a = rc5(false); val b = rc5(true)
        assertTrue(a != b, "toggle tidak mengubah pola")
        assertEquals(a.totalUs, b.totalUs)
    }

    @Test fun toggleIsIgnoredByOtherProtocols() {
        val s = IrSignal.Parsed("x", "NEC", 4, 8)
        assertEquals(IrEncoder.encode(s, false).let { (it as EncodeResult.Encoded).pattern }, IrEncoder.encode(s, true).let { (it as EncodeResult.Encoded).pattern })
    }
}
