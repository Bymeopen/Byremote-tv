package id.byremote.tv.driver.vendor

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VendorHardeningTest {
    @Test fun aPinnedLinkNeverFallsBackToPlainWebSocketAndSendsNothing() = runBlocking {
        val seen = java.util.concurrent.atomic.AtomicInteger()
        MockWsServer { c -> seen.incrementAndGet(); c.sendText("""{"event":"ms.channel.connect","data":{"token":"x"}}""") }.use { srv ->
            val r = SamsungLink("127.0.0.1", "SECRET", pinSha256 = "ab".repeat(32), ports = listOf(srv.port to false)).open()
            assertTrue(r is VendorOpen.Failed, r.toString())
            val r2 = LgLink("127.0.0.1", "SECRET", pinSha256 = "ab".repeat(32), ports = listOf(srv.port to false)).open()
            assertTrue(r2 is VendorOpen.Failed, r2.toString())
            assertEquals(0, srv.requests.size) // tidak ada koneksi polos sama sekali
        }
    }

    @Test fun silenceWithAStoredTokenIsATimeoutFailureNotARejectionButTheFirstPairingIs() = runBlocking {
        MockWsServer { c -> c.readClientText() } .use { srv ->
            val withToken = SamsungLink("127.0.0.1", "TOKEN", ports = listOf(srv.port to false), approvalTimeoutMs = 300).open()
            assertTrue(withToken is VendorOpen.Failed, withToken.toString())
            val first = SamsungLink("127.0.0.1", null, ports = listOf(srv.port to false), approvalTimeoutMs = 300).open()
            assertEquals(VendorOpen.Rejected, first)
            val lgStored = LgLink("127.0.0.1", "KEY", ports = listOf(srv.port to false), approvalTimeoutMs = 300).open()
            assertTrue(lgStored is VendorOpen.Failed, lgStored.toString())
        }
    }

    @Test fun cancellingOpenClosesTheSocketSoThePopupSideSeesEof() = runBlocking {
        val closedByClient = CountDownLatch(1)
        MockWsServer { c -> while (c.readClientText() != null) { /* menunggu */ }; closedByClient.countDown() }.use { srv ->
            val job = async(Dispatchers.Default, start = CoroutineStart.DEFAULT) { SamsungLink("127.0.0.1", null, ports = listOf(srv.port to false), approvalTimeoutMs = 30_000).open() }
            delay(400) // sudah menunggu izin
            job.cancelAndJoin()
            assertTrue(closedByClient.await(3, TimeUnit.SECONDS), "soket tidak ditutup saat dibatalkan")
        }
    }

    @Test fun overlongJsonIsIgnoredInsteadOfBlowingTheStack() {
        val huge = """{"event":"""" + "A".repeat(200_000) + """"}"""
        assertEquals(null, MiniJson.field(huge, "event"))
        assertEquals("ok", MiniJson.field("""{"event":"ok"}""", "event"))
    }
}
