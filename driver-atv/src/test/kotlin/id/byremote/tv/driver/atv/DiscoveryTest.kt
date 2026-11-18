package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.TvPorts
import kotlinx.coroutines.runBlocking
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiscoveryTest {
    private fun tv(name: String, host: String = "192.168.1.5", wp: Int? = null) = DiscoveredTv(name, "TV $name", host, 6466, wp)

    @Test fun sameInstanceAppearingTwiceIsListedOnceWithLatestData() {
        val r = DiscoveryResults()
        r.upsert(tv("a", "192.168.1.5"))
        r.upsert(tv("a", "192.168.1.9"))
        r.upsert(tv("b", "192.168.1.6"))
        val list = r.listing(emptySet())
        assertEquals(listOf("a", "b"), list.map { it.tv.instanceName })
        assertEquals("192.168.1.9", list[0].tv.host)
    }

    @Test fun pairedInstancesAreFlaggedAndRemovalWorks() {
        val r = DiscoveryResults().apply { upsert(tv("a", "192.168.1.5")); upsert(tv("b", "192.168.1.6")) }
        assertEquals(listOf(true, false), r.listing(setOf("a")).map { it.alreadyPaired })
        r.remove("a")
        assertEquals(listOf("b"), r.listing(emptySet()).map { it.tv.instanceName })
    }

    @Test fun sameHostUnderAnotherInstanceNameReplacesTheOldEntry() {
        val r = DiscoveryResults()
        r.upsert(tv("lama", "192.168.1.5")); r.upsert(tv("lain", "192.168.1.8")); r.upsert(tv("baru", "192.168.1.5"))
        assertEquals(listOf("lain", "baru"), r.listing(emptySet()).map { it.tv.instanceName })
    }

    @Test fun differentHostsWithDifferentNamesAreBothKept() {
        val r = DiscoveryResults().apply { upsert(tv("a", "192.168.1.5")); upsert(tv("b", "192.168.1.6")) }
        assertEquals(2, r.listing(emptySet()).size)
    }

    @Test fun pairedIsAlsoRecognisedByLastKnownHost() {
        val r = DiscoveryResults().apply { upsert(tv("a", "192.168.1.5")); upsert(tv("b", "192.168.1.6")) }
        assertEquals(listOf(true, false), r.listing(emptySet(), setOf("192.168.1.5")).map { it.alreadyPaired })
    }

    private fun visible(name: String?, ip: String?, vararg found: DiscoveredTv, timeout: Long = 300) =
        runBlocking { TvPresence.isVisible(name, ip, kotlinx.coroutines.flow.flow { found.forEach { emit(it) }; kotlinx.coroutines.awaitCancellation() }, timeout) }

    @Test fun presenceMatchesByInstanceNameOrByIpAndOtherwiseTimesOut() {
        assertTrue(visible("a", null, tv("x", "10.0.0.1"), tv("a", "192.168.1.9")))
        assertTrue(visible("zzz", "192.168.1.9", tv("a", "192.168.1.9")))
        assertFalse(visible("a", "192.168.1.5", tv("b", "192.168.1.6")))
        assertFalse(visible("a", "192.168.1.5")) // tak ada pengumuman sama sekali
        assertFalse(visible(null, null, tv("a", "192.168.1.5"))) // tanpa kunci pencocok, tidak menebak
    }

    private fun probe(open: Set<Int>) = runBlocking { RemoteServiceProbe.probe { it in open } }

    @Test fun probeClassification() {
        assertEquals(ProbeResult.Reachable, probe(setOf(TvPorts.CONTROL)))
        assertEquals(ProbeResult.Reachable, probe(setOf(TvPorts.PAIRING)))
        assertEquals(ProbeResult.SleepingViaWakePort, probe(setOf(TvPorts.WAKE)))
        assertEquals(ProbeResult.NoRemoteService, probe(setOf(5555)))
        assertEquals(ProbeResult.Unreachable, probe(emptySet()))
        // 6466/6467 menang atas 6465 dan 5555.
        assertEquals(ProbeResult.Reachable, probe(setOf(TvPorts.WAKE, 5555, TvPorts.CONTROL)))
    }

    @Test fun probeOrderIs6466Then6467Then6465Then5555() {
        val order = mutableListOf<Int>()
        runBlocking { RemoteServiceProbe.probe { order += it; false } }
        assertEquals(listOf(TvPorts.CONTROL, TvPorts.PAIRING, TvPorts.WAKE, 5555), order)
    }

    @Test fun tcpProbeDetectsOpenAndClosedPorts() = runBlocking {
        ServerSocket(0).use { assertTrue(TcpProbe.isOpen("127.0.0.1", it.localPort)) }
        assertFalse(TcpProbe.isOpen("127.0.0.1", 1)) // bukan port ephemeral yang baru ditutup: hindari TCP self-connect
    }
}
