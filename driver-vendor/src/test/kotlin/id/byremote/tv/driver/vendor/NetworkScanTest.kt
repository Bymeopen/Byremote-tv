package id.byremote.tv.driver.vendor

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NetworkScanTest {
    @Test fun classifiesByOpenPortsAndSamsungBody() {
        val c = PlatformFingerprint::classify
        assertEquals(TvPlatform.ANDROID_TV, c("h", setOf(6466, 6467), null)?.platform)
        assertEquals(TvPlatform.SAMSUNG_TIZEN, c("h", setOf(8001), """{"device":{"name":"x","OS":"Tizen"}}""")?.platform)
        assertNull(c("h", setOf(8001), """{"server":"nginx"}""")) // 8001 terbuka tapi bukan Samsung: tidak ditebak
        assertEquals(false, c("h", setOf(3001), null)?.certain)
        assertEquals(TvPlatform.LG_WEBOS, c("h", setOf(3000), null)?.platform)
        val roku = c("h", setOf(8060), null)!!
        assertEquals(TvPlatform.ROKU, roku.platform); assertEquals(false, roku.supported)
        assertNull(c("h", emptySet(), null))
    }

    @Test fun scanFindsTvsAmongManyHostsAndSortsSupportedFirst() = runBlocking {
        val open = mapOf("10.0.0.5" to setOf(8060), "10.0.0.9" to setOf(3001), "10.0.0.20" to setOf(6466, 6467), "10.0.0.30" to setOf(8001))
        val scanner = LanScanner({ h, p -> p in (open[h] ?: emptySet()) }, { h, _, _ -> if (h == "10.0.0.30") "Samsung Tizen" else null })
        var last = 0 to 0
        val found = scanner.scan((1..40).map { "10.0.0.$it" }) { d, t -> last = d to t }
        assertEquals(setOf("10.0.0.20", "10.0.0.30", "10.0.0.9", "10.0.0.5"), found.map { it.host }.toSet())
        assertTrue(found.indexOfFirst { !it.supported } > found.indexOfLast { it.supported }, found.toString())
        assertEquals(40 to 40, last)
    }

    @Test fun hostListSkipsOwnNetworkAndBroadcastAndCapsHugeNetworks() {
        val own = byteArrayOf(192.toByte(), 168.toByte(), 10, 5)
        val l24 = LanScanner.hostsIn(own, 24)
        assertEquals(253, l24.size); assertTrue("192.168.10.5" !in l24 && "192.168.10.0" !in l24 && "192.168.10.255" !in l24)
        assertEquals(509, LanScanner.hostsIn(own, 23).size) // /23: 510 - alamat sendiri
        val l16 = LanScanner.hostsIn(own, 16)
        assertEquals(253, l16.size); assertTrue(l16.all { it.startsWith("192.168.10.") }) // terlalu besar: dibatasi ke /24 milik HP
        assertEquals(emptyList(), LanScanner.hostsIn(own, 8))
    }

    @Test fun realTcpProbeAndHttpGetWorkAgainstALocalServer() = runBlocking {
        val server = java.net.ServerSocket(0)
        val t = Thread { try { while (true) { val s = server.accept(); s.getInputStream().read(ByteArray(512)); s.getOutputStream().write("HTTP/1.0 200 OK\r\n\r\n{\"OS\":\"Tizen\"}".toByteArray()); s.close() } } catch (_: Exception) { } }.also { it.isDaemon = true; it.start() }
        try {
            assertTrue(LanScanner.tcpProbe()("127.0.0.1", server.localPort))
            assertEquals("""{"OS":"Tizen"}""", LanScanner.httpGet()("127.0.0.1", server.localPort, "/api/v2/"))
            assertEquals(false, LanScanner.tcpProbe(200)("127.0.0.1", 1))
        } finally { server.close() }
    }
}
