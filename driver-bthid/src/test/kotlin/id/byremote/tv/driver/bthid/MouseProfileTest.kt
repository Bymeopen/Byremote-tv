package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.MouseMove
import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MouseProfileTest {
    private val tv = "AA:BB:CC:DD:EE:FF"

    private fun TestScope.rig(): Triple<HidTvDriver, FakeHidPlatform, BtHidManager> {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope, profile = HidProfile.MOUSE)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(tv); runCurrent(); m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.CONNECTED); runCurrent()
        val input = HidInput(p, { (m.state.value as? HidState.Connected)?.address }, keyGapMs = 0)
        return Triple(HidTvDriver(m, input, backgroundScope).also { runCurrent() }, p, m)
    }

    @Test fun mouseOnlyDescriptorIsOneApplicationWithTheMouseReport() {
        val d = HidDescriptors.descriptor(HidProfile.MOUSE)
        assertContentEquals(HidDescriptors.descriptor(HidProfile.FULL).takeLast(d.size).toByteArray(), d) // mouse adalah bagian terakhir deskriptor lengkap
        assertEquals(listOf(ReportId.MOUSE), HidDescriptors.reportIds(d))
    }

    // GATT HOGP hanya boleh memuat report yang ada di Report Map; sebelumnya selalu ID 1..3 walau profilnya gamepad atau mouse.
    @Test fun reportIdsFollowTheDescriptorOfEachProfile() {
        assertEquals(listOf(ReportId.KEYBOARD, ReportId.CONSUMER, ReportId.MOUSE), HidDescriptors.reportIds(HidDescriptors.descriptor(HidProfile.FULL)))
        assertEquals(listOf(ReportId.GAMEPAD, ReportId.CONSUMER), HidDescriptors.reportIds(HidDescriptors.descriptor(HidProfile.GAMEPAD)))
        assertEquals(listOf(ReportId.CONSUMER), HidDescriptors.reportIds(HidDescriptors.descriptor(HidProfile.CONSUMER_ONLY)))
        assertEquals(emptyList(), HidDescriptors.reportIds(ByteArray(0)))
        assertEquals(emptyList(), HidDescriptors.reportIds(byteArrayOf(0x85.toByte()))) // item terpotong tidak membuat crash
    }

    @Test fun theTouchpadProfileAdvertisesOnlyMouseAndRejectsEverythingElse() = runTest {
        val (d, p, _) = rig()
        assertEquals(setOf(Cap.MOUSE), d.capabilities)
        assertTrue(d.supportedKeys.isEmpty())
        assertEquals(CommandResult.Unsupported, d.send(RemoteKey.UP.command()))
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.TEXT, "type", "halo")))
        assertTrue(p.reports.isEmpty(), "tidak boleh ada report keyboard/consumer yang tidak ada di deskriptor")
    }

    @Test fun movingAndClickingSendMouseReportsWithReleaseAfterTheClick() = runTest {
        val (d, p, _) = rig()
        assertEquals(CommandResult.Ok, d.send(Command(Cap.MOUSE, "move", MouseMove(10, -5))))
        assertEquals(Triple(tv, ReportId.MOUSE, listOf(0, 10, 0xFB, 0, 0)), p.reports.single())
        p.reports.clear()
        assertEquals(CommandResult.Ok, d.send(Command(Cap.MOUSE, "click", MouseMove(0, 0, 1))))
        assertEquals(listOf(1, 0, 0, 0, 0), p.reports.first().third)
        assertEquals(listOf(0, 0, 0, 0, 0), p.reports.last().third)
    }

    @Test fun rightClickSendsButtonTwoAndReleasesAndAnInvalidButtonFallsBackToLeft() = runTest {
        val (d, p, _) = rig()
        assertEquals(CommandResult.Ok, d.send(Command(Cap.MOUSE, "click", MouseMove(0, 0, 2))))
        assertEquals(listOf(2, 0, 0, 0, 0), p.reports.first().third)
        assertEquals(listOf(0, 0, 0, 0, 0), p.reports.last().third)
        p.reports.clear()
        assertEquals(CommandResult.Ok, d.send(Command(Cap.MOUSE, "click", MouseMove(0, 0, 99)))) // nilai di luar bit tombol: klik kiri
        assertEquals(listOf(1, 0, 0, 0, 0), p.reports.first().third)
    }
}
