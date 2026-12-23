package id.byremote.tv.protocol

import java.util.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** Fuzz deterministik (seed tetap): decoder tidak boleh melempar selain FrameCorruptException dan harus setia pada round-trip. */
class FramingFuzzTest {
    @Test fun randomBytesOnlyThrowFrameCorrupt() {
        val rnd = Random(20261223)
        repeat(3000) {
            val dec = FrameDecoder()
            try {
                repeat(1 + rnd.nextInt(6)) { dec.feed(ByteArray(rnd.nextInt(40)).also { b -> rnd.nextBytes(b) }) }
            } catch (_: FrameCorruptException) {
            }
        }
    }

    @Test fun randomSplitsRoundTrip() {
        val rnd = Random(7)
        repeat(500) {
            val payloads = List(1 + rnd.nextInt(5)) { ByteArray(rnd.nextInt(600)).also { b -> rnd.nextBytes(b) } }
            val stream = payloads.map { Framing.encode(it) }.reduce { a, b -> a + b }
            val dec = FrameDecoder()
            val got = mutableListOf<ByteArray>()
            var i = 0
            while (i < stream.size) {
                val n = minOf(stream.size - i, 1 + rnd.nextInt(50))
                got += dec.feed(stream.copyOfRange(i, i + n)); i += n
            }
            assertEquals(payloads.size, got.size)
            payloads.zip(got).forEach { (a, b) -> assertContentEquals(a, b) }
        }
    }
}
