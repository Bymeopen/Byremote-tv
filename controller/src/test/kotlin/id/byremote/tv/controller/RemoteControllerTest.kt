package id.byremote.tv.controller

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteControllerTest {
    private class FakeDriver(override val channel: ChannelType, override val capabilities: Set<Cap>) : TvDriver {
        override val health = MutableStateFlow(Health.OK)
        val sent = ArrayList<String>()
        var behaviour: suspend () -> CommandResult = { CommandResult.Ok }
        override suspend fun send(command: Command): CommandResult { sent += command.name; return behaviour() }
    }

    private val all = Cap.entries.toSet()
    private fun v2() = FakeDriver(ChannelType.REMOTE_V2, all - Cap.MOUSE)
    private fun hid() = FakeDriver(ChannelType.BT_HID, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.TEXT, Cap.MOUSE))
    private fun ir() = FakeDriver(ChannelType.IR, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.POWER_ON))
    private val volUp = Command(Cap.VOLUME, "vol_up")

    private class Rig(val c: RemoteController, val log: DiagLog)

    private fun TestScope.rig(vararg d: TvDriver, flags: () -> DriverFlags = { DriverFlags.STABLE }, h: Hysteresis = Hysteresis()): Rig {
        val log = DiagLog(clock = { currentTime })
        return Rig(RemoteController(d.toList(), log, flags, hysteresis = h, clock = { currentTime }), log)
    }

    @Test fun prefersRemoteV2WhenHealthy() = runTest {
        val a = v2(); val b = hid()
        val d = rig(a, b).c.send(volUp)
        assertEquals(ChannelType.REMOTE_V2, d.channel)
        assertEquals(false, d.fallback)
        assertTrue(b.sent.isEmpty())
    }

    // Skenario prompt M5: Remote v2 putus → volume lewat HID → indikator berubah.
    @Test fun remoteV2DownSendsVolumeViaHidAndIndicatorChanges() = runTest {
        val a = v2(); val b = hid()
        val r = rig(a, b)
        r.c.send(volUp)
        assertEquals(ChannelType.REMOTE_V2, r.c.activeChannel(Cap.VOLUME))
        a.health.value = Health.FAILED
        val d = r.c.send(volUp)
        assertEquals(ChannelType.BT_HID, d.channel)
        assertEquals(true, d.fallback)
        assertEquals(ChannelType.BT_HID, r.c.activeChannel(Cap.VOLUME))
        assertTrue(r.log.export().contains("channel_switch")) // perpindahan saluran tetap INFO; "fallback" per perintah kini DEBUG (ctl_cmd memuat fallback=)
    }

    // Remote v2 "sehat" tapi sedang menyambung ulang (kirim Failed): tombol harus tetap sampai lewat Bluetooth.
    @Test fun failedSendOnPreferredChannelIsRetriedOnceOnTheNextOne() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Failed("sesi tidak siap") }
        val d = rig(a, b).c.send(volUp)
        assertEquals(ChannelType.BT_HID, d.channel)
        assertEquals(CommandResult.Ok, d.result)
        assertEquals(1, b.sent.size)
    }

    // Log 15 Des: TV mati, Wi-Fi putus, Power gagal tanpa mencoba jalur lain. Failed = tidak terkirim, jadi aman diulang.
    @Test fun failedPowerOnWifiIsRetriedOnBluetooth() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Failed("sesi tidak siap") }
        val d = rig(a, b).c.send(Command(Cap.POWER_OFF, "POWER"))
        assertEquals(ChannelType.BT_HID, d.channel)
        assertEquals(CommandResult.Ok, d.result)
        assertEquals(1, b.sent.size)
    }

    @Test fun failedPowerOnFallsBackToIrWhenWifiIsNotConnected() = runTest {
        val a = v2(); val i = ir()
        a.behaviour = { CommandResult.Failed("tidak terhubung") }
        val d = rig(a, i).c.send(Command(Cap.POWER_ON, "POWER"))
        assertEquals(ChannelType.IR, d.channel)
        assertEquals(CommandResult.Ok, d.result)
    }

    // Timeout daya bisa berarti perintah SUDAH sampai: tidak boleh diulang (TV akan menyala lalu mati lagi).
    @Test fun timedOutPowerIsNeverRetried() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { delay(5_000); CommandResult.Ok }
        val d = rig(a, b).c.send(Command(Cap.POWER_OFF, "POWER"))
        assertEquals(CommandResult.Timeout, d.result)
        assertTrue(b.sent.isEmpty())
    }

    // Teks bisa terkirim sebagian: tidak diulang di saluran lain.
    @Test fun failedTextIsNotRetriedElsewhere() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Failed("x") }
        val d = rig(a, b).c.send(Command(Cap.TEXT, "type"))
        assertTrue(d.result is CommandResult.Failed)
        assertTrue(b.sent.isEmpty())
    }

    // Sambungan sedang pulih (DEGRADED): tombol ditahan sampai sehat lagi, bukan dibuang.
    @Test fun navKeyIsHeldWhileTheChannelRecoversInsteadOfBeingDropped() = runTest {
        val a = v2()
        val r = rig(a)
        assertEquals(CommandResult.Ok, r.c.send(volUp).result) // tercatat sehat
        a.health.value = Health.DEGRADED
        val job = launch { delay(1_000); a.health.value = Health.OK }
        val t0 = currentTime
        val d = r.c.send(volUp)
        assertEquals(CommandResult.Ok, d.result)
        assertTrue(currentTime - t0 in 900..1_300, "menunggu ±1 dtk, bukan segera: ${currentTime - t0}")
        job.join()
    }

    // TV yang memang mati (tidak pernah sehat): ketukan tidak menunggu 3 dtk setiap kali.
    @Test fun neverHealthyChannelDoesNotMakeEveryTapWait() = runTest {
        val a = v2()
        a.health.value = Health.FAILED
        val r = rig(a)
        val t0 = currentTime
        r.c.send(volUp)
        assertTrue(currentTime - t0 < 500, "tanpa menunggu: ${currentTime - t0}")
    }

    @Test fun powerOnFallsBackToIr() = runTest {
        val a = v2(); val i = ir()
        a.health.value = Health.FAILED
        assertEquals(ChannelType.IR, rig(a, hid(), i).c.send(Command(Cap.POWER_ON, "on")).channel)
    }

    @Test fun textNeverGoesThroughIrAndReportsNoChannel() = runTest {
        val a = v2(); val b = hid(); val i = ir()
        a.health.value = Health.FAILED; b.health.value = Health.FAILED
        val d = rig(a, b, i).c.send(Command(Cap.TEXT, "type"))
        assertNull(d.channel)
        assertEquals(CommandResult.Unsupported, d.result)
        assertTrue(i.sent.isEmpty())
    }

    @Test fun killSwitchSkipsDisabledChannelsAndExperimentalIsOffByDefault() = runTest {
        val a = v2(); val b = hid()
        var flags = DriverFlags.STABLE.withChannel(ChannelType.REMOTE_V2, false)
        val r = rig(a, b, flags = { flags })
        assertEquals(ChannelType.BT_HID, r.c.send(volUp).channel)
        flags = flags.withChannel(ChannelType.BT_HID, false)
        assertNull(r.c.send(volUp).channel)
        assertTrue(a.sent.isEmpty())
        assertTrue(DriverFlags.STABLE.experimental.isEmpty())
        assertEquals(false, DriverFlags.STABLE.isOn(Experimental.WAKE_PORT_6465))
        assertEquals(false, DriverFlags.STABLE.isOn(Experimental.COMPANION_DEVICE_MANAGER))
    }

    @Test fun twoTimeoutsWithin30SecondsMarkChannelFailed() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Timeout }
        val r = rig(a, b)
        r.c.send(volUp)
        assertEquals(ChannelType.REMOTE_V2, r.c.send(volUp).channel) // timeout kedua tercatat di sini
        val third = r.c.send(volUp)
        assertEquals(ChannelType.BT_HID, third.channel)
        assertEquals(2, a.sent.size)
        assertTrue(r.log.export().contains("channel_failed"))
    }

    @Test fun timeoutsFurtherApartThanTheWindowDoNotFailTheChannel() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Timeout }
        val r = rig(a, b)
        r.c.send(volUp)
        delay(31_000)
        r.c.send(volUp)
        assertEquals(ChannelType.REMOTE_V2, r.c.send(volUp).channel)
    }

    @Test fun otherFailuresDoNotCountAsTimeouts() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Failed("x") }
        val r = rig(a, b)
        repeat(5) { r.c.send(volUp) }
        r.c.send(volUp)
        assertEquals(ChannelType.REMOTE_V2, r.c.activeChannel(Cap.VOLUME)) // tidak ditandai gagal; tombolnya sendiri tetap sampai lewat HID
    }

    @Test fun slowDriverIsCutOffAtCommandTimeout() = runTest {
        val a = v2()
        a.behaviour = { delay(5_000); CommandResult.Ok }
        val d = rig(a, h = Hysteresis(commandTimeoutMs = 3_000)).c.send(volUp)
        assertEquals(CommandResult.Timeout, d.result)
        assertEquals(3_000, currentTime)
    }

    // Satu-satunya saluran yang ditandai gagal tetap dicoba; dua sukses berturut-turut memulihkannya.
    @Test fun lastResortChannelRecoversAfterTwoSuccesses() = runTest {
        val a = v2()
        var ok = false
        a.behaviour = { if (ok) CommandResult.Ok else CommandResult.Timeout }
        val r = rig(a)
        r.c.send(volUp); r.c.send(volUp)
        assertTrue(r.log.export().contains("channel_failed"))
        ok = true
        r.c.send(volUp)
        assertFalse(r.log.export().contains("channel_recovered"), "satu sukses belum cukup")
        r.c.send(volUp)
        assertTrue(r.log.export().contains("channel_recovered"))
    }

    @Test fun driverReportingOkAgainClearsFailureMark() = runTest {
        val a = v2(); val b = hid()
        a.behaviour = { CommandResult.Timeout }
        val r = rig(a, b)
        r.c.send(volUp); r.c.send(volUp)
        assertEquals(ChannelType.BT_HID, r.c.send(volUp).channel)
        a.behaviour = { CommandResult.Ok }
        a.health.value = Health.FAILED; r.c.send(volUp)
        a.health.value = Health.OK
        delay(10_000)
        assertEquals(ChannelType.REMOTE_V2, r.c.send(volUp).channel)
    }

    // FR-FB-001: pergantian maksimal 1 kali per 10 detik; kembali ke prioritas lebih tinggi hanya setelah 10 detik.
    @Test fun stickyChannelReturnsToHigherPriorityOnlyAfterTenSeconds() = runTest {
        val a = v2(); val b = hid()
        val r = rig(a, b)
        r.c.send(volUp)
        a.health.value = Health.FAILED
        assertEquals(ChannelType.BT_HID, r.c.send(volUp).channel)  // t=0 pindah ke HID
        delay(3_000); a.health.value = Health.OK                    // v2 pulih t=3 s
        assertEquals(ChannelType.BT_HID, r.c.send(volUp).channel)
        assertEquals(ChannelType.BT_HID, r.c.activeChannel(Cap.VOLUME))
        delay(6_999)                                                // t=9,999 s
        assertEquals(ChannelType.BT_HID, r.c.send(volUp).channel)
        delay(1)                                                    // t=10 s
        assertEquals(ChannelType.REMOTE_V2, r.c.send(volUp).channel)
        assertEquals(2, Regex("channel_switch").findAll(r.log.export()).count())
    }

    @Test fun unusableCurrentChannelSwitchesImmediatelyEvenWithinTenSeconds() = runTest {
        val a = v2(); val b = hid(); val i = ir()
        val r = rig(a, b, i)
        a.health.value = Health.FAILED
        r.c.send(volUp)                       // → HID
        delay(1_000)
        b.health.value = Health.FAILED
        assertEquals(ChannelType.IR, r.c.send(volUp).channel)
    }

    @Test fun unexpectedDriverExceptionBecomesFailedNotACrash() = runTest {
        val a = v2()
        a.behaviour = { throw java.io.IOException("soket putus") }
        val r = rig(a)
        val d = r.c.send(volUp)
        assertEquals(CommandResult.Failed("exception"), d.result)
        assertTrue(r.log.export().contains("driver_exception"))
    }

    @Test fun cancellationIsNotSwallowed() = runTest {
        val a = v2()
        a.behaviour = { throw kotlinx.coroutines.CancellationException("batal") }
        val r = rig(a)
        var thrown = false
        try { r.c.send(volUp) } catch (e: kotlinx.coroutines.CancellationException) { thrown = true }
        assertTrue(thrown)
    }

    @Test fun capabilityNotOfferedByDriverIsSkipped() = runTest {
        val a = v2(); val b = hid()
        assertEquals(ChannelType.BT_HID, rig(a, b).c.send(Command(Cap.MOUSE, "move")).channel)
    }

    // Satu baris ctl_cmd per perintah: saluran, hasil, latensi; dan statistik laporan dapat membacanya.
    @Test fun everyCommandIsLoggedWithChannelResultAndLatencyAndFeedsTheLatencyStats() = runTest {
        val a = v2(); a.behaviour = { delay(30); CommandResult.Ok }
        val r = rig(a); r.log.minLevel = LogLevel.DEBUG
        repeat(3) { r.c.send(volUp) }
        a.behaviour = { delay(50); CommandResult.Failed("x") }
        r.c.send(volUp)
        val cmds = r.log.lines().filter { it.contains(" ctl_cmd ") }
        assertEquals(4, cmds.size)
        assertTrue(cmds[0].let { it.contains("cap=VOLUME") && it.contains("channel=REMOTE_V2") && it.contains("result=Ok") && it.contains("ms=30") && it.contains(" DEBUG ") }, cmds[0])
        assertTrue(cmds[3].let { it.contains("result=Failed") && it.contains("ms=50") && it.contains(" INFO ") }) // gagal naik level agar terlihat tanpa mode rinci
        val lat = LogStats.summarize(r.log.lines()).latencyByChannel.getValue("REMOTE_V2")
        assertEquals(LatencyStats(4, 30, 50, 50), lat)
    }

    @Test fun commandWithoutAnyChannelIsStillLoggedByNoChannel() = runTest {
        val r = rig(ir())
        r.c.send(Command(Cap.TEXT, "type", "rahasia"))
        assertTrue(r.log.lines().any { it.contains("no_channel") && it.contains("cap=TEXT") })
        assertFalse(r.log.export().contains("rahasia"))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteControllerReviewTest {
    private class Fake(override val channel: ChannelType, override val capabilities: Set<Cap>) : TvDriver {
        override val health = MutableStateFlow(Health.OK)
        @Volatile var behaviour: suspend () -> CommandResult = { CommandResult.Ok }
        override suspend fun send(command: Command) = behaviour()
    }
    private val all = Cap.entries.toSet()
    private val volUp = Command(Cap.VOLUME, "vol_up")

    private fun TestScope.ctl(vararg d: TvDriver, h: Hysteresis = Hysteresis()) =
        RemoteController(d.toList(), DiagLog(clock = { currentTime }), hysteresis = h, clock = { currentTime })

    // Regresi (review): perintah teks panjang dipotong oleh batas 3 s.
    @Test fun longTextIsNotCutAtTheShortCommandTimeout() = runTest {
        val a = Fake(ChannelType.REMOTE_V2, all)
        a.behaviour = { delay(10_000); CommandResult.Ok }
        val c = ctl(a)
        assertEquals(CommandResult.Ok, c.send(Command(Cap.TEXT, "t", "x")).result)
        assertEquals(CommandResult.Timeout, c.send(volUp).result) // perintah pendek tetap dibatasi
    }

    // Regresi (review): saluran yang ditandai gagal tidak pernah dicoba lagi selama saluran lain sehat.
    @Test fun failedChannelIsProbedAgainAfterTheProbeInterval() = runTest {
        val a = Fake(ChannelType.REMOTE_V2, all); val b = Fake(ChannelType.BT_HID, all)
        a.behaviour = { CommandResult.Timeout }
        val c = ctl(a, b)
        c.send(volUp); c.send(volUp)                                  // v2 ditandai gagal
        assertEquals(ChannelType.BT_HID, c.send(volUp).channel)
        a.behaviour = { CommandResult.Ok }
        delay(29_000); assertEquals(ChannelType.BT_HID, c.send(volUp).channel) // belum waktunya probe
        delay(1_000); c.send(volUp)                                   // probe 1 → sukses
        assertEquals(ChannelType.REMOTE_V2, c.send(volUp).channel)    // sukses ke-2 → pulih
        delay(10_000)
        assertEquals(ChannelType.REMOTE_V2, c.send(volUp).channel)
    }

    @Test fun failedProbeDelaysTheNextProbe() = runTest {
        val a = Fake(ChannelType.REMOTE_V2, all); val b = Fake(ChannelType.BT_HID, all)
        a.behaviour = { CommandResult.Timeout }
        val c = ctl(a, b)
        c.send(volUp); c.send(volUp); delay(30_000)
        assertEquals(ChannelType.REMOTE_V2, c.send(volUp).channel)    // probe gagal (timeout)
        assertEquals(ChannelType.BT_HID, c.send(volUp).channel)
        delay(29_000); assertEquals(ChannelType.BT_HID, c.send(volUp).channel)
    }

    // Regresi (review): RemoteController dipakai paralel dari tombol, notifikasi, dan tile.
    @Test fun concurrentSendsNeverCorruptStateOrThrow() = kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.Default) {
        val a = Fake(ChannelType.REMOTE_V2, all); val b = Fake(ChannelType.BT_HID, all)
        a.behaviour = { if (java.util.concurrent.ThreadLocalRandom.current().nextInt(3) == 0) CommandResult.Timeout else CommandResult.Ok }
        val c = RemoteController(listOf(a, b), DiagLog(), hysteresis = Hysteresis(commandTimeoutMs = 1_000), clock = System::currentTimeMillis)
        val results = kotlinx.coroutines.coroutineScope { (1..4_000).map { async { c.send(volUp) } }.map { it.await() } }
        assertEquals(4_000, results.size)
        assertTrue(results.all { it.channel != null })
        Unit
    }

    @Test fun commandPayloadsNeverReachTheLog() = runTest {
        val a = Fake(ChannelType.REMOTE_V2, all)
        val log = DiagLog(clock = { currentTime })
        RemoteController(listOf(a), log, clock = { currentTime }).send(Command(Cap.TEXT, "type", "rahasia123"))
        assertTrue(!log.export().contains("rahasia123"))
    }
}
