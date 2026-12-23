package id.byremote.tv.protocol

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FramingTest {
    private fun payload(n: Int) = ByteArray(n) { (it % 251).toByte() }

    @Test fun roundTripSingleFrame() {
        val frames = FrameDecoder().feed(Framing.encode(payload(10)))
        assertEquals(1, frames.size)
        assertContentEquals(payload(10), frames[0])
    }

    @Test fun lengthAbove127UsesTwoByteVarint() {
        val encoded = Framing.encode(payload(300))
        assertEquals(0xAC, encoded[0].toInt() and 0xFF) // 300 = 0b1_0010_1100 -> 0xAC 0x02
        assertEquals(0x02, encoded[1].toInt())
        assertContentEquals(payload(300), FrameDecoder().feed(encoded).single())
    }

    @Test fun splitAtEveryByteBoundaryYieldsSameFrames() {
        val stream = Framing.encode(payload(300)) + Framing.encode(payload(5)) + Framing.encode(ByteArray(0))
        for (cut in 1 until stream.size) {
            val decoder = FrameDecoder()
            val got = decoder.feed(stream.copyOfRange(0, cut)) + decoder.feed(stream.copyOfRange(cut, stream.size))
            assertEquals(3, got.size, "gagal pada pemotongan $cut")
            assertContentEquals(payload(300), got[0])
            assertContentEquals(payload(5), got[1])
            assertTrue(got[2].isEmpty())
        }
    }

    @Test fun byteByByteDelivery() {
        val decoder = FrameDecoder()
        val got = Framing.encode(payload(200)).flatMap { decoder.feed(byteArrayOf(it)) }
        assertContentEquals(payload(200), got.single())
    }

    @Test fun overlongVarintIsCorrupt() {
        assertFailsWith<FrameCorruptException> { FrameDecoder().feed(ByteArray(6) { 0xFF.toByte() }) }
    }

    @Test fun lengthAboveLimitIsCorrupt() {
        val tooBig = byteArrayOf(0x81.toByte(), 0x80.toByte(), 0x40) // 1 MiB + 1
        assertFailsWith<FrameCorruptException> { FrameDecoder().feed(tooBig) }
    }

    @Test fun encodeRejectsOversizePayload() {
        assertFailsWith<IllegalArgumentException> { Framing.encode(ByteArray(Framing.MAX_FRAME_BYTES + 1)) }
    }

    @Test fun fifthVarintByteOverflowingIntIsCorruptNotTruncated() {
        // 0x80000000 + 1 = 2^31 + 1 tidak boleh terpotong menjadi panjang kecil; 5 byte: 81 80 80 80 08.
        val bytes = byteArrayOf(0x81.toByte(), 0x80.toByte(), 0x80.toByte(), 0x80.toByte(), 0x10, 0x01)
        assertFailsWith<FrameCorruptException> { FrameDecoder().feed(bytes) }
        // 2^32 + 1: bit ke-33 hilang pada aritmetika Int sehingga dulu terbaca panjang 1.
        val wrap = byteArrayOf(0x81.toByte(), 0x80.toByte(), 0x80.toByte(), 0x80.toByte(), 0x10, 0x7F)
        assertFailsWith<FrameCorruptException> { FrameDecoder().feed(wrap) }
    }
}
