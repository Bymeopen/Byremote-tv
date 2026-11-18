package id.byremote.tv.controller

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
        assertTrue(r.log.export().contains("fallback"))
        assertTrue(r.log.export().contains("channel_switch"))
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
        assertEquals(ChannelType.REMOTE_V2, r.c.send(volUp).channel)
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
}
