package id.byremote.tv.driver.bthid

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BtHidRestartTest {
    private val tv = "AA:BB:CC:DD:EE:FF"
    private val other = "11:22:33:44:55:66"

    private fun TestScope.connected(): Pair<BtHidManager, FakeHidPlatform> {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(tv); runCurrent(); m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.CONNECTED); runCurrent()
        return m to p
    }

    // Mengganti jenis perangkat/mode kompatibel mendaftar ulang; TV tujuan harus tetap diingat dan disambung lagi otomatis.
    @Test fun restartKeepsTheTargetTvAndReconnectsAfterRegistering() = runTest {
        val (m, p) = connected()
        assertTrue(m.state.value is HidState.Connected)
        m.restart(); runCurrent()
        assertEquals(HidState.ProxyBinding, m.state.value)
        m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        assertEquals(HidState.Connecting(tv), m.state.value)
        assertTrue(p.calls.contains("connect:$tv"))
    }

    @Test fun plainStopStillForgetsTheTarget() = runTest {
        val (m, p) = connected()
        m.stop(); runCurrent()
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        assertEquals(HidState.Registered, m.state.value) // tanpa tujuan: tidak menyambung sendiri
    }

    @Test fun restartBeforeStartDoesNothing() = runTest {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope)
        m.restart(); runCurrent()
        assertEquals(HidState.Idle, m.state.value)
        assertEquals(0, p.count("bind"))
    }

    // Ada TV tujuan: perangkat lain yang tersambung (laptop, mobil, headset) tidak boleh dijadikan TV.
    @Test fun aForeignPeerIsRejectedWhileATargetTvIsWanted() = runTest {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(tv); runCurrent()
        m.onConnectionStateChanged(p.registerGeneration, other, LinkEvent.CONNECTED); runCurrent()
        assertTrue(m.state.value !is HidState.Connected, "perangkat asing tidak boleh menjadi Connected")
        assertTrue(p.calls.contains("disconnect:$other"))
        m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.CONNECTED); runCurrent()
        assertEquals(HidState.Connected(tv), m.state.value)
    }

    // LE memakai alamat acak yang berganti: alamat di callback bisa berbeda dari yang tersimpan, jadi tidak boleh ditolak sebagai perangkat asing.
    @Test fun aDifferentCallbackAddressIsAcceptedWhenThePlatformAddressesAreNotStable() = runTest {
        val p = FakeHidPlatform().also { it.peerAddressStable = false }
        val m = BtHidManager(p, backgroundScope)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(tv); runCurrent()
        m.onConnectionStateChanged(p.registerGeneration, other, LinkEvent.CONNECTED); runCurrent()
        assertEquals(HidState.Connected(other), m.state.value)
        assertTrue(p.calls.none { it.startsWith("disconnect:") })
    }
}
