package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GamepadProfileTest {
    private val tv = "AA:BB:CC:DD:EE:FF"

    /** Menghitung bit Input per Report ID dan keseimbangan koleksi, dari item HID pendek. */
    private fun inputBits(descriptor: ByteArray): Pair<Map<Int, Int>, Boolean> {
        val d = descriptor.map { it.toInt() and 0xFF }
        var i = 0; var depth = 0; var reportId = 0; var size = 0; var count = 0
        val bits = LinkedHashMap<Int, Int>()
        while (i < d.size) {
            val prefix = d[i]
            val len = if (prefix and 3 == 3) 4 else prefix and 3
            val tag = prefix shr 4; val type = (prefix shr 2) and 3
            val value = (0 until len).sumOf { d[i + 1 + it] shl (8 * it) }
            when {
                type == 0 && tag == 0xA -> depth++
                type == 0 && tag == 0xC -> depth--
                type == 0 && tag == 0x8 -> bits.merge(reportId, size * count, Int::plus)
                type == 1 && tag == 0x7 -> size = value
                type == 1 && tag == 0x9 -> count = value
                type == 1 && tag == 0x8 -> reportId = value
            }
            i += 1 + len
        }
        return bits to (depth == 0)
    }

    private fun TestScope.rig(): Triple<HidTvDriver, FakeHidPlatform, BtHidManager> {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope, profile = HidProfile.GAMEPAD)
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        m.onAppStatusChanged(p.registerGeneration, true); runCurrent()
        m.connect(tv); runCurrent(); m.onConnectionStateChanged(p.registerGeneration, tv, LinkEvent.CONNECTED); runCurrent()
        val input = HidInput(p, { (m.state.value as? HidState.Connected)?.address }, keyGapMs = 0)
        return Triple(HidTvDriver(m, input, backgroundScope).also { runCurrent() }, p, m)
    }

    @Test fun gamepadDescriptorIsBalancedAndMatchesReportSizes() {
        val (bits, balanced) = inputBits(HidDescriptors.descriptor(HidProfile.GAMEPAD))
        assertTrue(balanced)
        assertEquals(mapOf(ReportId.GAMEPAD to HidDescriptors.GAMEPAD_REPORT_BYTES * 8, ReportId.CONSUMER to 16), bits)
        assertEquals(HidDescriptors.GAMEPAD_REPORT_BYTES, HidDescriptors.gamepadReport(0, HidDescriptors.HAT_NEUTRAL).size)
        assertEquals(HidDescriptors.GAMEPAD_REPORT_BYTES, HidDescriptors.reportSize(ReportId.GAMEPAD))
    }

    @Test fun reportLayoutIsButtonsThenHatThenAxes() {
        assertContentEquals(byteArrayOf(1, 0, 0, 0, 0, 0, 0), HidDescriptors.gamepadReport(HidDescriptors.GAMEPAD_BUTTON_A, HidDescriptors.HAT_UP))
        assertContentEquals(byteArrayOf(0, 0, 8, 0, 0, 0, 0), HidDescriptors.gamepadRelease())
        // Sumbu dibatasi ke -127..127 dan bit tombol di luar 15 dibuang.
        assertContentEquals(byteArrayOf(0xFF.toByte(), 0x7F, 8, 127, -127, 0, 0), HidDescriptors.gamepadReport(0xFFFF, 8, 500, -500))
    }

    @Test fun managerRegistersTheGamepadDescriptorOnlyForTheGamepadProfile() = runTest {
        val p = FakeHidPlatform()
        val m = BtHidManager(p, backgroundScope)
        m.profile = HidProfile.GAMEPAD
        m.start(); runCurrent(); m.onProxyReady(p.bindGeneration); runCurrent()
        assertContentEquals(HidDescriptors.descriptor(HidProfile.GAMEPAD), p.lastDescriptor)
    }

    @Test fun dpadAndOkBecomeHatAndAButtonWithRelease() = runTest {
        val (d, p, _) = rig()
        assertEquals(CommandResult.Ok, d.send(RemoteKey.UP.command()))
        assertEquals(Triple(tv, ReportId.GAMEPAD, listOf(0, 0, 0, 0, 0, 0, 0)), p.reports.first())
        assertEquals(Triple(tv, ReportId.GAMEPAD, listOf(0, 0, 8, 0, 0, 0, 0)), p.reports.last())
        p.reports.clear()
        assertEquals(CommandResult.Ok, d.send(RemoteKey.OK.command()))
        assertEquals(listOf(1, 0, 8, 0, 0, 0, 0), p.reports.first().third)
        p.reports.clear()
        d.send(RemoteKey.RIGHT.command()); d.send(RemoteKey.DOWN.command()); d.send(RemoteKey.LEFT.command())
        assertEquals(listOf(2, 4, 6), p.reports.filter { it.third[2] != 8 }.map { it.third[2] })
    }

    @Test fun mediaKeysStillUseConsumerButDigitsAndTextAndMouseAreUnsupported() = runTest {
        val (d, p, _) = rig()
        assertEquals(CommandResult.Ok, d.send(RemoteKey.VOL_UP.command()))
        assertEquals(ReportId.CONSUMER, p.reports.first().second)
        p.reports.clear()
        assertEquals(CommandResult.Unsupported, d.send(RemoteKey.DIGIT_5.command()))
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.TEXT, "type", "halo")))
        assertEquals(CommandResult.Unsupported, d.send(Command(Cap.MOUSE, "click")))
        assertTrue(p.reports.isEmpty(), "tidak boleh ada report ke ID yang tidak ada di deskriptor")
    }

    @Test fun gamepadProfileAdvertisesOnlyWhatItCanSend() = runTest {
        val (d, _, m) = rig()
        assertFalse(Cap.TEXT in d.capabilities || Cap.MOUSE in d.capabilities)
        assertTrue(RemoteKey.UP in d.supportedKeys && RemoteKey.VOL_UP in d.supportedKeys && RemoteKey.DIGIT_5 !in d.supportedKeys)
        m.profile = HidProfile.FULL
        assertTrue(Cap.TEXT in d.capabilities && Cap.MOUSE in d.capabilities && RemoteKey.DIGIT_5 in d.supportedKeys)
    }
}
