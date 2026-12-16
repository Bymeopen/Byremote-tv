package id.byremote.tv.driver.atv.adb

import java.io.ByteArrayInputStream
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AdbClientTest {
    private val key = AdbKey.generate()

    @Test fun messageRoundTripsWithChecksumAndMagic() {
        val m = AdbMessage(AdbMessage.A_WRTE, 5, 9, "halo".toByteArray())
        val back = AdbMessage.read(ByteArrayInputStream(AdbMessage.encode(m)))
        assertEquals(AdbMessage.A_WRTE, back.command); assertEquals(5, back.arg0); assertEquals(9, back.arg1); assertEquals("halo", String(back.data))
        assertEquals(AdbMessage.checksum("halo".toByteArray()), 'h'.code + 'a'.code + 'l'.code + 'o'.code)
    }

    @Test fun badMagicOrChecksumOrLengthIsRejected() {
        val good = AdbMessage.encode(AdbMessage(AdbMessage.A_OKAY, 1, 2, byteArrayOf(1, 2, 3)))
        val badMagic = good.copyOf().also { it[20] = 0 }
        assertFailsWith<IOException> { AdbMessage.read(ByteArrayInputStream(badMagic)) }
        val badCrc = good.copyOf().also { it[good.size - 1] = 99 }
        assertFailsWith<IOException> { AdbMessage.read(ByteArrayInputStream(badCrc)) }
        val hugeLen = good.copyOf().also { it[12] = 0; it[13] = 0; it[14] = 0x10 }
        assertFailsWith<IOException> { AdbMessage.read(ByteArrayInputStream(hugeLen), maxData = 1024) }
    }

    @Test fun firstConnectionSendsThePublicKeyThenLaterOnesOnlyASignature() {
        MockAdbd().use { adbd ->
            val states = ArrayList<AdbState>()
            val first = AdbClient(key, approvalWaitMs = 5_000).run("127.0.0.1", adbd.port, listOf("logcat -d")) { states += it }
            val out = assertIs<AdbResult.Output>(first)
            assertEquals(listOf("keluaran:logcat -d\n"), out.outputs)
            assertEquals(1, adbd.sawPublicKey); assertTrue(AdbState.WaitingForApproval in states)
            val second = AdbClient(key).run("127.0.0.1", adbd.port, listOf("getprop"))
            assertIs<AdbResult.Output>(second)
            assertEquals(1, adbd.sawPublicKey, "kunci sudah dikenal: tidak boleh dikirim lagi"); assertEquals(1, adbd.signatureAccepted)
        }
    }

    @Test fun largeOutputArrivesWholeAcrossManyChunksAndIsAcknowledged() {
        val big = "baris\n".repeat(5_000)
        MockAdbd(chunk = 700, outputFor = { big }).use { adbd ->
            val r = assertIs<AdbResult.Output>(AdbClient(key).run("127.0.0.1", adbd.port, listOf("logcat -d")))
            assertEquals(big, r.outputs.single()); assertTrue(adbd.okaysFromClient >= big.length / 700)
        }
    }

    @Test fun severalCommandsReturnSeparateOutputsInOrder() {
        MockAdbd().use { adbd ->
            val r = assertIs<AdbResult.Output>(AdbClient(key).run("127.0.0.1", adbd.port, listOf("a", "b", "c")))
            assertEquals(listOf("keluaran:a\n", "keluaran:b\n", "keluaran:c\n"), r.outputs)
        }
    }

    @Test fun outputBeyondTheLimitIsTruncatedAndFlagged() {
        MockAdbd(outputFor = { "x".repeat(10_000) }).use { adbd ->
            val r = assertIs<AdbResult.Output>(AdbClient(key, maxBytes = 2_500).run("127.0.0.1", adbd.port, listOf("logcat -d")))
            assertEquals(2_500, r.outputs.single().length); assertTrue(r.truncated)
        }
    }

    @Test fun tvThatNeverApprovesTheKeyReportsNotApproved() {
        MockAdbd(approve = false).use { adbd ->
            val r = AdbClient(key, approvalWaitMs = 600).run("127.0.0.1", adbd.port, listOf("logcat -d"))
            assertIs<AdbResult.NotApproved>(r)
        }
    }

    @Test fun closedPortReportsConnectFailed() {
        val port = java.net.ServerSocket(0).use { it.localPort } // port bebas lalu ditutup
        assertIs<AdbResult.ConnectFailed>(AdbClient(key, connectTimeoutMs = 500).run("127.0.0.1", port, listOf("x")))
    }

    @Test fun aDifferentKeyIsNotTrustedByTheTv() {
        MockAdbd().use { adbd ->
            assertIs<AdbResult.Output>(AdbClient(key).run("127.0.0.1", adbd.port, listOf("x")))
            val other = AdbKey.generate()
            AdbClient(other).run("127.0.0.1", adbd.port, listOf("x")) // kunci baru: harus mengirim kunci publik lagi
            assertEquals(2, adbd.sawPublicKey)
        }
    }
}
