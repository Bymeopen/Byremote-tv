package id.byremote.tv.driver.bthid

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class InputCenterTest {
    private val host = "AA:BB:CC:DD:EE:FF"

    private fun TestScope.rig(): Pair<HidInput, FakeHidPlatform> {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(host); runCurrent(); m.onConnectionStateChanged(p.registerGeneration, host, LinkEvent.CONNECTED); runCurrent()
        return HidInput(p, { (m.state.value as? HidState.Connected)?.address }, keyGapMs = 0) to p
    }

    private fun FakeHidPlatform.of(id: Int) = reports.filter { it.second == id }.map { it.third }

    @Test fun mouseReportCarriesWheelAndHorizontalPan() {
        assertEquals(listOf(0, 0, 0, 3, 0xFE), HidDescriptors.mouseReport(0, 0, 0, 3, -2).map { it.toInt() and 0xFF })
    }

    @Test fun mouseDescriptorDeclaresFiveButtonsWheelAndPan() {
        val d = HidDescriptors.descriptor(HidProfile.MOUSE).map { it.toInt() and 0xFF }
        fun has(seq: List<Int>) = (0..d.size - seq.size).any { i -> d.subList(i, i + seq.size) == seq }
        assertTrue(has(listOf(0x19, 0x01, 0x29, 0x05)), "5 tombol")
        assertTrue(has(listOf(0x09, 0x38)), "roda vertikal")
        assertTrue(has(listOf(0x0A, 0x38, 0x02)), "AC Pan")
    }

    @Test fun chordSendsModifierWithKeyThenReleases() = runTest {
        val (input, p) = rig()
        input.tapChord(HidKeys.CTRL, listOf(HidKeys.C))
        assertEquals(listOf(listOf(1, 0, 6, 0, 0, 0, 0, 0), List(8) { 0 }), p.of(ReportId.KEYBOARD))
    }

    @Test fun chordWithManyKeysIsLimitedToSix() = runTest {
        val (input, p) = rig()
        input.tapChord(0, (4..12).toList())
        assertEquals(listOf(0, 0, 4, 5, 6, 7, 8, 9), p.of(ReportId.KEYBOARD).first())
    }

    @Test fun heldMouseButtonRidesAlongWithMovesUntilReleased() = runTest {
        val (input, p) = rig()
        input.setMouseButtons(1)
        input.moveMouse(10, 5)
        input.setMouseButtons(0)
        input.moveMouse(1, 1)
        assertEquals(listOf(listOf(1, 0, 0, 0, 0), listOf(1, 10, 5, 0, 0), listOf(0, 0, 0, 0, 0), listOf(0, 1, 1, 0, 0)), p.of(ReportId.MOUSE))
    }

    @Test fun scrollSendsWheelAndPanWithoutMotion() = runTest {
        val (input, p) = rig()
        input.scroll(2, -1)
        assertEquals(listOf(listOf(0, 0, 0, 2, 0xFF)), p.of(ReportId.MOUSE))
    }

    @Test fun gamepadStateIsSentWithoutAutoRelease() = runTest {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope, profile = HidProfile.GAMEPAD)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(host); runCurrent(); m.onConnectionStateChanged(p.registerGeneration, host, LinkEvent.CONNECTED); runCurrent()
        val input = HidInput(p, { (m.state.value as? HidState.Connected)?.address }, keyGapMs = 0)
        input.gamepadState(3, HidDescriptors.HAT_UP, 100, -100, 0, 0)
        assertEquals(listOf(listOf(3, 0, 0, 100, 0x9C, 0, 0)), p.of(ReportId.GAMEPAD))
    }

    @Test fun functionKeysMapToUsageRange() {
        assertEquals(0x3A, HidKeys.function(1)); assertEquals(0x45, HidKeys.function(12))
    }
}
