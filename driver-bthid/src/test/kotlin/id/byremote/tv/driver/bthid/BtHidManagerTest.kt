package id.byremote.tv.driver.bthid

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotEquals

@OptIn(ExperimentalCoroutinesApi::class)
class BtHidManagerTest {
    private val tv = "AA:BB:CC:DD:EE:FF"

    private class Rig(val m: BtHidManager, val p: FakeHidPlatform, val scope: TestScope) {
        val notices = ArrayList<HidNotice>()
        init { scope.backgroundScope.launch { m.notices.collect { notices += it } } }
        fun settle() = scope.runCurrent()
        fun advance(ms: Long) { scope.advanceTimeBy(ms); scope.runCurrent() }
        fun registered() { m.start(); settle(); m.onProxyReady(p.bindGeneration); settle(); m.onAppStatusChanged(p.registerGeneration, true); settle() }
        fun connected(address: String) { m.connect(address); settle(); m.onConnectionStateChanged(p.registerGeneration, address, LinkEvent.CONNECTED); settle() }
    }

    private fun TestScope.rig(timings: HidTimings = HidTimings()): Rig {
        val p = FakeHidPlatform()
        return Rig(BtHidManager(p, backgroundScope, timings, clockMs = { currentTime }), p, this)
    }

    // Log 19 Des: registerApp diterima tetapi tidak pernah dijawab; harus diulang (lepas, daftar lagi, ikat ulang) sebelum menyerah sebagai konflik.
    @Test fun unansweredRegistrationIsRetriedThenRecoversWhenTheSystemFinallyAnswers() = runTest {
        val r = rig()
        r.m.start(); r.settle(); r.m.onProxyReady(r.p.bindGeneration); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
        r.advance(5_000)                                          // jawaban tak datang: percobaan ke-2 (tanpa bind ulang)
        assertEquals(HidState.Registering, r.m.state.value)
        assertEquals(1, r.p.count("unregister")); assertEquals(2, r.p.count("register"))
        r.advance(5_000)                                          // percobaan ke-3 mengikat ulang proxy
        assertEquals(2, r.p.count("unregister")); assertEquals(2, r.p.count("bind"))
        r.m.onProxyReady(r.p.bindGeneration); r.settle()
        assertEquals(3, r.p.count("register"))
        assertEquals(listOf(0, 1, 2), r.p.attempts)
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
        assertEquals(emptyList<HidNotice>(), r.notices)
    }

    @Test fun registrationThatNeverAnswersEndsAsConflictAfterTheRetries() = runTest {
        val r = rig()
        r.m.start(); r.settle(); r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.advance(5_000); r.advance(5_000)
        r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.advance(5_000)
        assertEquals(HidState.RegisterConflict, r.m.state.value)
        assertEquals(listOf<HidNotice>(HidNotice.RegisterConflict), r.notices)
    }

    // TV yang masih tersambung saat server GATT dibuka ulang melapor selagi Registering: tidak boleh hilang dari status.
    @Test fun leHostThatConnectsWhileRegisteringIsShownConnectedOnceRegistered() = runTest {
        val r = rig()
        r.p.peerAddressStable = false
        r.m.start(); r.settle(); r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Connected(tv), r.m.state.value)
    }

    @Test fun happyPathReachesConnected() = runTest {
        val r = rig()
        r.m.start(); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        r.m.onProxyReady(r.p.bindGeneration); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
        r.m.connect(tv); r.settle()
        assertEquals(HidState.Connecting(tv), r.m.state.value)
        assertEquals(listOf("bind", "register", "connect:$tv"), r.p.calls)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Connected(tv), r.m.state.value)
    }

    // Bluetooth lambat: proxy baru datang setelah percobaan pertama habis; harus tetap berhasil, bukan "tidak tersedia".
    @Test fun slowBluetoothThatAnswersOnTheRetryStillRegisters() = runTest {
        val r = rig()
        r.m.start(); r.settle()
        r.advance(5_000)                                         // percobaan pertama habis tanpa jawaban
        r.advance(2_000); r.m.onProxyReady(r.p.bindGeneration); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
        assertEquals(emptyList<HidNotice>(), r.notices)
    }

    // FR-BT-005
    @Test fun noProxyCallbackAfterOneRetryMeansProfileUnavailable() = runTest {
        val r = rig()
        r.m.start(); r.settle()
        r.advance(4_999)
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        r.advance(1)                                             // 5 dtk: dicoba ulang sekali, belum dinyatakan tidak tersedia
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        assertEquals(2, r.p.count("bind"))
        r.advance(4_999)
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        r.advance(1)                                             // 10 dtk: baru tidak tersedia
        assertEquals(HidState.ProfileUnavailable, r.m.state.value)
        assertEquals(listOf<HidNotice>(HidNotice.ProfileUnavailable), r.notices)
    }

    @Test fun lateProxyCallbackRecoversFromUnavailable() = runTest {
        val r = rig()
        r.m.start(); r.settle(); r.advance(6_000)
        r.m.onProxyReady(r.p.bindGeneration); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
    }

    // FR-BT-004
    @Test fun registrationTimeoutOrRefusalIsReportedAsConflictAndCanRecover() = runTest {
        val r = rig(HidTimings(maxRegisterRetries = 0))
        r.m.start(); r.settle(); r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.advance(5_000)
        assertEquals(HidState.RegisterConflict, r.m.state.value)
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)

        val r2 = rig()
        r2.m.start(); r2.settle(); r2.m.onProxyReady(r2.p.bindGeneration); r2.settle()
        r2.m.onAppStatusChanged(r2.p.registerGeneration, false); r2.settle()
        assertEquals(HidState.RegisterConflict, r2.m.state.value)
        assertEquals(listOf<HidNotice>(HidNotice.RegisterConflict), r2.notices)
    }

    // FR-BT-001: callback basi dari generasi lama diabaikan.
    @Test fun staleCallbacksFromAnOlderGenerationAreIgnored() = runTest {
        val r = rig()
        r.m.start(); r.settle()
        val oldGen = r.p.bindGeneration
        r.m.stop(); r.settle(); r.m.start(); r.settle()
        assertNotEquals(oldGen, r.p.bindGeneration)
        r.m.onProxyReady(oldGen); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.m.onAppStatusChanged(oldGen, true); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
        r.m.onConnectionStateChanged(oldGen, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
    }

    // Log 15 Des: BLE tidak bisa disambung dari sisi HP; tidak ada upaya connect, tidak ada ReconnectGaveUp, tetap Registered menunggu TV, dan sambungan dari TV tetap diterima.
    @Test fun blePeripheralNeverDialsOutAndStillAcceptsTheTv() = runTest {
        val r = rig()
        r.p.peerAddressStable = false
        r.registered()
        r.m.connect(tv); r.settle()
        r.advance(10 * 60_000L)
        assertEquals(0, r.p.count("connect"))
        assertEquals(emptyList<HidNotice>(), r.notices)
        assertEquals(HidState.Registered, r.m.state.value)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Connected(tv), r.m.state.value)
    }

    // BLE: dua host terpasang tersambung bersamaan; host kedua tidak melapor ulang, jadi harus diingat.
    @Test fun bleSecondHostTakesOverWhenTheFirstLeaves() = runTest {
        val r = rig()
        r.p.peerAddressStable = false
        r.registered()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        r.m.onConnectionStateChanged(r.p.registerGeneration, "11:22:33:44:55:66", LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Connected(tv), r.m.state.value)
        r.advance(10_000)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        assertEquals(HidState.Connected("11:22:33:44:55:66"), r.m.state.value)
    }

    @Test fun bleSwitchingToAnAlreadyConnectedHostUsesIt() = runTest {
        val r = rig()
        r.p.peerAddressStable = false
        r.registered()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        r.m.onConnectionStateChanged(r.p.registerGeneration, "11:22:33:44:55:66", LinkEvent.CONNECTED); r.settle()
        r.m.connect("11:22:33:44:55:66"); r.settle()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        assertEquals(HidState.Connected("11:22:33:44:55:66"), r.m.state.value)
    }

    // Log 16 Des (build 99): alamat tersimpan adalah alamat acak LE (sisa pairing BLE); TV klasik yang sebenarnya menyambung sendiri harus DITERIMA, bukan ditolak.
    @Test fun staleLeAddressIsNeverDialledAndTheRealTvIsAdopted() = runTest {
        val r = rig()
        r.registered()
        r.m.connect("FF:DD:4D:00:11:22"); r.settle()
        r.advance(60_000)
        assertEquals(0, r.p.count("connect"), "alamat acak LE tidak boleh dihubungi lewat klasik")
        r.m.onConnectionStateChanged(r.p.registerGeneration, "44:A9:72:AA:BB:CC", LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Connected("44:A9:72:AA:BB:CC"), r.m.state.value)
        assertEquals(0, r.p.count("disconnect"))
    }

    // Alamat publik yang berbeda tetap ditolak (laptop/mobil tidak boleh menjadi TV).
    @Test fun aDifferentPublicPeerIsStillRejectedWhenTheSavedAddressIsPublic() = runTest {
        val r = rig()
        r.registered()
        r.m.connect("44:A9:72:AA:BB:CC"); r.settle()
        r.m.onConnectionStateChanged(r.p.registerGeneration, "6C:4C:80:11:22:33", LinkEvent.CONNECTED); r.settle()
        assertEquals(1, r.p.count("disconnect:6C:4C:80"))
    }

    // FR-BT-001: connect() tanpa callback terminal kembali ke REGISTERED setelah 15 detik.
    @Test fun connectWithoutTerminalCallbackFallsBackToRegisteredAfterFifteenSeconds() = runTest {
        val r = rig()
        r.registered()
        r.m.connect(tv); r.settle()
        r.advance(14_999)
        assertEquals(HidState.Connecting(tv), r.m.state.value)
        r.advance(1)
        assertEquals(HidState.Registered, r.m.state.value)
    }

    // FR-BT-003: backoff minimum 2 detik; setelah 3 kegagalan berhenti dan memberi tahu.
    @Test fun threeConsecutiveFailuresStopAggressiveRetryAndNotify() = runTest {
        val r = rig()
        r.registered()
        r.m.connect(tv); r.settle()
        r.advance(15_000)                       // gagal #1
        r.advance(1_999); assertEquals(1, r.p.count("connect"))
        r.advance(1); assertEquals(2, r.p.count("connect")) // ulang tepat 2 s setelah gagal
        r.advance(15_000)                       // gagal #2
        r.advance(4_000); assertEquals(3, r.p.count("connect"))
        r.advance(15_000)                       // gagal #3
        assertEquals(listOf<HidNotice>(HidNotice.ReconnectGaveUp), r.notices)
        r.advance(10 * 60_000L)
        assertEquals(3, r.p.count("connect"))
        assertEquals(HidState.Registered, r.m.state.value)
    }

    @Test fun immediateConnectRefusalCountsAsFailure() = runTest {
        val r = rig()
        r.p.connectResult = false
        r.registered()
        r.m.connect(tv); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
        r.advance(2_000)
        assertEquals(2, r.p.count("connect"))
    }

    @Test fun tvLeavingRangeAndReturningReconnectsWithinTenSeconds() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
        r.advance(2_000)
        assertEquals(HidState.Connecting(tv), r.m.state.value)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Connected(tv), r.m.state.value)
    }

    @Test fun connectionInitiatedByTvIsAcceptedEvenAfterGivingUp() = runTest {
        val r = rig()
        r.registered()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.Connected(tv), r.m.state.value)
    }

    // FR-BT-002
    @Test fun unrequestedUnregisterTriggersReRegisterAndReconnect() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        val before = r.p.registerGeneration
        r.m.onAppStatusChanged(before, false); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
        assertNotEquals(before, r.p.registerGeneration)
        assertEquals(2, r.p.count("register"))
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Connecting(tv), r.m.state.value)
        assertEquals(listOf<HidNotice>(HidNotice.ReRegistered), r.notices)
    }

    // H-09: Bluetooth mati lalu nyala → REGISTERED ≤5 detik tanpa input.
    @Test fun bluetoothOffOnRestoresRegistrationWithinFiveSeconds() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.m.onBluetoothStateChanged(false); r.settle()
        assertEquals(HidState.BluetoothOff, r.m.state.value)
        assertEquals(1, r.p.count("release"))
        val t0 = currentTime
        r.m.onBluetoothStateChanged(true); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        r.advance(500); r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.advance(500); r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Connecting(tv), r.m.state.value) // tujuan tersimpan → sambung lagi
        assertEquals(true, currentTime - t0 <= 5_000)
    }

    @Test fun callbacksFromBeforeABluetoothCycleAreIgnored() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        val oldGen = r.p.registerGeneration
        r.m.onBluetoothStateChanged(false); r.m.onBluetoothStateChanged(true); r.settle()
        r.m.onAppStatusChanged(oldGen, true); r.m.onProxyReady(oldGen); r.m.onConnectionStateChanged(oldGen, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        assertEquals(1, r.p.count("register"))
    }

    // Regresi: start() kedua membocorkan proxy dan menaikkan generasi di tengah registrasi.
    @Test fun startIsIdempotentWhileRunning() = runTest {
        val r = rig()
        r.m.start(); r.settle()
        val gen = r.p.bindGeneration
        r.m.start(); r.settle()
        assertEquals(1, r.p.count("bind"))
        assertEquals(gen, r.p.bindGeneration)
        r.m.onProxyReady(gen); r.settle()
        assertEquals(HidState.Registering, r.m.state.value)
    }

    // Regresi (review): pergantian TV saat sudah terhubung/menyambung ke TV lain tidak melakukan apa pun.
    @Test fun connectingToAnotherTvWhileConnectedSwitchesAfterDisconnect() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        val other = "11:22:33:44:55:66"
        r.m.connect(other); r.settle()
        assertEquals(HidState.Disconnecting(tv), r.m.state.value)
        assertEquals(1, r.p.count("disconnect:$tv"))
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        assertEquals(HidState.Connecting(other), r.m.state.value)
        assertEquals(1, r.p.count("connect:$other"))
    }

    @Test fun connectWhileDisconnectingIsPickedUpWhenRegistered() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.m.disconnect(); r.settle()
        r.m.connect(tv); r.settle()
        assertEquals(HidState.Disconnecting(tv), r.m.state.value)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        assertEquals(HidState.Connecting(tv), r.m.state.value)
    }

    // Regresi (review): koneksi dari sisi TV tidak mengisi tujuan, sehingga putus berikutnya tidak disambung ulang.
    @Test fun tvInitiatedConnectionIsRememberedForReconnect() = runTest {
        val r = rig()
        r.registered()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        r.advance(2_000)
        assertEquals(HidState.Connecting(tv), r.m.state.value)
    }

    // Regresi (review): start() ulang dan BT-on tidak memulihkan ProfileUnavailable/RegisterConflict.
    @Test fun startAgainRetriesFromProfileUnavailableAndConflict() = runTest {
        val r = rig(HidTimings(maxRegisterRetries = 0))
        r.m.start(); r.settle(); r.advance(10_000)
        assertEquals(HidState.ProfileUnavailable, r.m.state.value)
        r.m.start(); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        assertEquals(3, r.p.count("bind")) // awal + satu percobaan ulang + start() ulang
        r.m.onProxyReady(r.p.bindGeneration); r.settle(); r.advance(5_000)
        assertEquals(HidState.RegisterConflict, r.m.state.value)
        r.m.start(); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
    }

    @Test fun bluetoothTurningOnRebindsWhenProfileWasUnavailable() = runTest {
        val r = rig()
        r.m.start(); r.settle(); r.advance(10_000)
        assertEquals(HidState.ProfileUnavailable, r.m.state.value)
        r.m.onBluetoothStateChanged(true); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
    }

    @Test fun lostProxyRebindsAndOldProxyIsReleasedFirst() = runTest {
        val r = rig()
        r.registered()
        val gen = r.p.bindGeneration
        r.m.onProxyLost(gen); r.settle()
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        assertEquals(listOf("bind", "register", "release", "bind"), r.p.calls)
        r.m.onProxyLost(gen); r.settle() // generasi basi
        assertEquals(2, r.p.count("bind"))
    }

    // Regresi H-1: adaptor melaporkan ProxyLost dengan generasi BIND (bukan registrasi). Setelah re-register, event itu tidak boleh tertelan.
    @Test fun lostProxyAfterAReRegisterStillRebinds() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        val bindGen = r.p.bindGeneration
        r.m.onAppStatusChanged(r.p.registerGeneration, false); r.settle()          // re-register: generasi registrasi naik, proxy sama
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertNotEquals(bindGen, r.p.registerGeneration)
        r.m.onProxyLost(bindGen); r.settle()                                       // proses Bluetooth restart
        assertEquals(HidState.ProxyBinding, r.m.state.value)
        assertEquals(2, r.p.count("bind")); assertEquals(1, r.p.count("release"))
    }

    // Regresi H-2: setelah putus dari Connected penundaan berturut-turut 2, 4, 8 detik, lalu menyerah pada kegagalan ke-3 (8 s bukan kode mati).
    @Test fun afterADropRetriesWaitTwoFourEightSecondsThenGiveUp() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.advance(3_000) // sambungan stabil dulu; putus segera setelah tersambung dihitung gagal (lihat test di bawah)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        val base = r.p.count("connect")
        r.advance(1_999); assertEquals(base, r.p.count("connect")); r.advance(1); assertEquals(base + 1, r.p.count("connect")) // 2 s
        r.advance(15_000)                                                            // gagal #1
        r.advance(3_999); assertEquals(base + 1, r.p.count("connect")); r.advance(1); assertEquals(base + 2, r.p.count("connect")) // 4 s
        r.advance(15_000)                                                            // gagal #2
        r.advance(7_999); assertEquals(base + 2, r.p.count("connect")); r.advance(1); assertEquals(base + 3, r.p.count("connect")) // 8 s
        r.advance(15_000)                                                            // gagal #3
        assertEquals(listOf<HidNotice>(HidNotice.ReconnectGaveUp), r.notices)
        r.advance(10 * 60_000L); assertEquals(base + 3, r.p.count("connect"))
    }

    @Test fun aSuccessfulReconnectResetsTheBackoffSequence() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.advance(3_000)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        r.advance(2_000); r.advance(15_000)                                          // gagal #1 → berikutnya 4 s
        r.advance(4_000)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        r.advance(3_000)                                                             // bertahan: kegagalan direset
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        val c = r.p.count("connect")
        r.advance(2_000); assertEquals(c + 1, r.p.count("connect"))                  // kembali 2 s, bukan lanjutan 4/8
    }

    @Test fun maxConsecutiveFailuresIsConfigurable() = runTest {
        val r = rig(HidTimings(maxConsecutiveFailures = 2))
        r.registered()
        r.m.connect(tv); r.settle(); r.advance(15_000); r.advance(2_000); r.advance(15_000)
        assertEquals(listOf<HidNotice>(HidNotice.ReconnectGaveUp), r.notices)
        assertEquals(2, r.p.count("connect"))
    }

    // Regresi S-2: Bluetooth yang sudah mati saat start() harus dilaporkan BluetoothOff (setelah event awal), bukan "profil tidak tersedia" 5 detik kemudian.
    @Test fun bluetoothAlreadyOffAtStartIsReportedAsBluetoothOffNotProfileUnavailable() = runTest {
        val r = rig()
        r.m.start(); r.m.onBluetoothStateChanged(false); r.settle()
        assertEquals(HidState.BluetoothOff, r.m.state.value)
        r.advance(60_000)
        assertEquals(HidState.BluetoothOff, r.m.state.value) // tidak berubah menjadi ProfileUnavailable oleh timeout lama
    }

    @Test fun bluetoothEventsBeforeStartAreIgnored() = runTest {
        val r = rig()
        r.m.onBluetoothStateChanged(false); r.m.onBluetoothStateChanged(true); r.settle()
        assertEquals(HidState.Idle, r.m.state.value)
        assertEquals(0, r.p.calls.size)
    }

    @Test fun userDisconnectDoesNotReconnect() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.m.disconnect(); r.settle()
        assertEquals(HidState.Disconnecting(tv), r.m.state.value)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        assertEquals(HidState.Registered, r.m.state.value)
        r.advance(60_000)
        assertEquals(1, r.p.count("connect"))
    }

    @Test fun disconnectTimeoutForcesUnregisterAndRestartsRegistration() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        r.m.disconnect(); r.settle()
        r.advance(5_000)
        assertEquals(1, r.p.count("unregister"))
        assertEquals(HidState.ProxyBinding, r.m.state.value)
    }

    @Test fun stopUnregistersGoesIdleAndIgnoresLaterCallbacks() = runTest {
        val r = rig()
        r.registered(); r.connected(tv)
        val gen = r.p.registerGeneration
        r.m.stop(); r.settle()
        assertEquals(HidState.Idle, r.m.state.value)
        assertEquals(1, r.p.count("unregister"))
        r.m.onConnectionStateChanged(gen, tv, LinkEvent.CONNECTED); r.m.onAppStatusChanged(gen, true); r.settle()
        r.advance(60_000)
        assertEquals(HidState.Idle, r.m.state.value)
        assertEquals(1, r.p.count("connect"))
    }

    @Test fun connectBeforeRegisteredIsRemembered() = runTest {
        val r = rig()
        r.m.start(); r.settle()
        r.m.connect(tv); r.settle()
        assertEquals(0, r.p.count("connect"))
        r.m.onProxyReady(r.p.bindGeneration); r.settle()
        r.m.onAppStatusChanged(r.p.registerGeneration, true); r.settle()
        assertEquals(HidState.Connecting(tv), r.m.state.value)
    }

    @Test fun consumerOnlyProfileRegistersWithTheShorterDescriptor() = runTest {
        val sizes = ArrayList<Int>()
        val p = object : HidPlatform by FakeHidPlatform() {
            override fun register(generation: Long, descriptor: ByteArray) { sizes += descriptor.size }
        }
        val m = BtHidManager(p, backgroundScope, profile = HidProfile.CONSUMER_ONLY)
        m.start(); runCurrent(); m.onProxyReady(0); runCurrent()
        assertEquals(0, sizes.size) // generasi 0 basi: bind memakai generasi 1
        m.onProxyReady(1); runCurrent()
        assertEquals(listOf(HidDescriptors.descriptor(HidProfile.CONSUMER_ONLY).size), sizes)
        assertEquals(true, sizes.single() < HidDescriptors.descriptor(HidProfile.FULL).size)
    }

    // Bukti dari log nyata: TV menerima lalu memutus dalam puluhan ms, berulang tiap 2 dtk (142 kali). Harus berhenti setelah 3 kali.
    @Test fun immediateDropsAfterConnectingCountAsFailuresAndStopTheLoop() = runTest {
        val r = rig()
        r.registered(); r.m.connect(tv); r.settle()
        repeat(5) {
            r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
            r.advance(40)
            r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
            r.advance(8_000)
        }
        assertTrue(r.notices.isNotEmpty() && r.notices.all { it == HidNotice.ReconnectGaveUp })
        assertTrue(r.p.count("connect") <= 3, "percobaan sambung berhenti di batas: ${r.p.count("connect")}") // sebelumnya 142 kali tiap 2 dtk
        val c = r.p.count("connect")
        r.advance(10 * 60_000L); assertEquals(c, r.p.count("connect"))                // tidak ada percobaan lagi
    }
}
