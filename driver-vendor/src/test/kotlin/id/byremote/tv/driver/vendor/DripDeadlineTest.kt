package id.byremote.tv.driver.vendor

import java.io.IOException
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/** Host jahat yang menetes satu byte per 150 ms tidak boleh menahan handshake melewati batas total. */
class DripDeadlineTest {
    @Test fun slowDrippingPeerIsCutOffByTheTotalDeadline() {
        ServerSocket(0).use { server ->
            val feeder = thread(isDaemon = true) {
                try {
                    server.accept().use { c ->
                        c.getInputStream().read() // tunggu permintaan masuk
                        for (ch in "HTTP/1.1 101 Switching Protocols\r\n") { c.getOutputStream().write(ch.code); c.getOutputStream().flush(); Thread.sleep(150) }
                    }
                } catch (_: Exception) { /* klien memutus sambungan: itu yang diharapkan */ }
            }
            val t0 = System.nanoTime()
            try {
                MiniWebSocket.connect("127.0.0.1", server.localPort, "/", tls = false, readTimeoutMs = 3_000, totalDeadlineMs = 800)
                fail("handshake yang menetes tidak boleh berhasil")
            } catch (e: IOException) { /* diharapkan: soket ditutup watchdog */ }
            val ms = (System.nanoTime() - t0) / 1_000_000
            assertTrue(ms < 3_000, "seharusnya terputus sekitar 800 ms, tetapi $ms ms")
            feeder.join(2_000)
        }
    }
}
