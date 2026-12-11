package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.MouseMove
import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HidTvDriverTest {
    private val tv = "AA:BB:CC:DD:EE:FF"

    private fun kotlinx.coroutines.test.TestScope.rig(connected: Boolean): Triple<HidTvDriver, FakeHidPlatform, BtHidManager> {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope)
        if (connected) {
            m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
            m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
            m.connect(tv); runCurrent(); m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.CONNECTED); runCurrent()
        }
        val input = HidInput(p, { (m.state.value as? HidState.Connected)?.address }, keyGapMs = 0)
        return Triple(HidTvDriver(m, input, backgroundScope).also { runCurrent() }, p, m)
    }

    @Test fun volumeUsesConsumerControlAndNavUsesKeyboardArrows() = runTest {
        val (d, p, _) = rig(true)
        assertEquals(CommandResult.Ok, d.send(RemoteKey.VOL_UP.command()))
        assertEquals(Triple(tv, ReportId.CONSUMER, listOf(0xE9, 0)), p.reports.first())
        p.reports.clear()
        assertEquals(CommandResult.Ok, d.send(RemoteKey.UP.command()))
        assertEquals(Triple(tv, ReportId.KEYBOARD, listOf(0, 0, 0x52, 0, 0, 0, 0, 0)), p.reports.first())
        assertEquals(List(8) { 0 }, p.reports.last().third) // dilepas
    }

    @Test fun digitsAndPowerAndHomeMapToExpectedReports() = runTest {
        val (d, p, _) = rig(true)
        d.send(RemoteKey.DIGIT_7.command()); d.send(RemoteKey.POWER.command()); d.send(RemoteKey.HOME.command())
        val firsts = p.reports.filter { r -> r.third.any { it != 0 } }.map { it.second to it.third }
        assertEquals(
            listOf(ReportId.KEYBOARD to listOf(0, 0, 0x24, 0, 0, 0, 0, 0), ReportId.CONSUMER to listOf(0x30, 0), ReportId.CONSUMER to listOf(0x23, 0x02)),
            firsts,
        )
    }

    @Test fun channelKeysAreUnsupportedOverHid() = runTest {
        val (d, p, _) = rig(true)
        assertEquals(CommandResult.Unsupported, d.send(RemoteKey.CHANNEL_UP.command()))
        assertTrue(p.reports.isEmpty())
    }

    @Test fun textAndMouseGoThroughTheInputLayer() = runTest {
        val (d, p, _) = rig(true)
        assertEquals(CommandResult.Ok, d.send(Command(Cap.TEXT, "t", "a")))
        assertEquals(CommandResult.Ok, d.send(Command(Cap.MOUSE, "m", MouseMove(5, -3))))
        assertEquals(Triple(tv, ReportId.MOUSE, listOf(0, 5, 0xFD, 0, 0)), p.reports.last())
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.TEXT, "t", 1)))
    }

    @Test fun notConnectedFailsAndSendsNothing() = runTest {
        val (d, p, _) = rig(false)
        assertTrue(d.send(RemoteKey.VOL_UP.command()) is CommandResult.Failed)
        assertTrue(p.reports.isEmpty())
        assertEquals(Health.FAILED, d.health.value)
    }

    @Test fun healthFollowsManagerState() = runTest {
        val (d, p, m) = rig(true)
        assertEquals(Health.OK, d.health.value)
        m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.DISCONNECTED); runCurrent()
        assertEquals(Health.FAILED, d.health.value) // REGISTERED: belum bisa kirim; DEGRADED akan memblokir fallback ke IR
        m.stop(); runCurrent()
        assertEquals(Health.FAILED, d.health.value)
    }

    @Test fun transportKeysMapToConsumerUsages() {
        assertEquals(HidKeyMap.Target.Consumer(ConsumerUsage.REWIND), HidKeyMap.targetFor(RemoteKey.REWIND))
        assertEquals(HidKeyMap.Target.Consumer(ConsumerUsage.FAST_FORWARD), HidKeyMap.targetFor(RemoteKey.FAST_FORWARD))
        assertEquals(HidKeyMap.Target.Consumer(ConsumerUsage.STOP), HidKeyMap.targetFor(RemoteKey.STOP))
    }

    @Test fun everyKeyEitherHasATargetOrIsKnownUnsupported() {
        val unmapped = RemoteKey.entries.filter { HidKeyMap.targetFor(it) == null }
        assertEquals(
            listOf(RemoteKey.CHANNEL_UP, RemoteKey.CHANNEL_DOWN, RemoteKey.GUIDE, RemoteKey.INPUT, RemoteKey.INFO, RemoteKey.RED, RemoteKey.GREEN, RemoteKey.YELLOW, RemoteKey.BLUE, RemoteKey.SETTINGS),
            unmapped,
        )
    }

    // Regresi (review): platform menolak report tetapi driver melapor sukses.
    @Test fun rejectedReportsAreNotReportedAsSuccess() = runTest {
        val (d, p, _) = rig(true)
        p.sendResult = false
        assertEquals(CommandResult.Failed("kirim report gagal"), d.send(RemoteKey.VOL_UP.command()))
        assertEquals(CommandResult.Failed("kirim report gagal"), d.send(RemoteKey.UP.command()))
        assertEquals(CommandResult.Failed("kirim report gagal"), d.send(Command(Cap.TEXT, "t", "a")))
        assertEquals(CommandResult.Failed("kirim report gagal"), d.send(Command(Cap.MOUSE, "m", MouseMove(1, 1))))
        assertEquals(List(8) { 0 }, p.reports.filter { it.second == ReportId.KEYBOARD }.last().third) // pelepasan tetap dicoba
    }

    @Test fun closeStopsTheHealthWatcher() = runTest {
        val (d, p, m) = rig(true)
        d.close(); runCurrent()
        m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.DISCONNECTED); runCurrent()
        assertEquals(Health.OK, d.health.value) // tidak lagi mengikuti
    }

    @Test fun backspaceMapsToKeyboardDelete() {
        assertEquals(HidKeys.BACKSPACE, (HidKeyMap.targetFor(RemoteKey.BACKSPACE) as HidKeyMap.Target.Keyboard).usage)
    }
}
