package id.byremote.hidprobe

import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidInput
import id.byremote.tv.driver.bthid.HidPlatform
import id.byremote.tv.driver.bthid.HidProfile
import id.byremote.tv.driver.bthid.ReportId
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Uji hubungan Byremote → Probe tanpa radio: laporan yang dikirim HidInput Byremote dicocokkan dengan Report Map
 * yang dibaca parser Probe dari deskriptor yang sama. Laporan dengan ID/ukuran yang tidak diiklankan akan diabaikan host nyata.
 */
class ByremoteLinkTest {
    private class Capture : HidPlatform {
        val sent = ArrayList<Pair<Int, ByteArray>>()
        override fun bindProfile(generation: Long) {}
        override fun register(generation: Long, descriptor: ByteArray) {}
        override fun unregister() {}
        override fun connect(address: String) = true
        override fun disconnect(address: String) = true
        override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean { sent += reportId to data; return true }
        override fun release() {}
    }

    @Test fun everyReportByremoteSendsMatchesTheSizeProbeReadsFromTheDescriptor() = runBlocking {
        val info = HidReportMap.parse(HidDescriptors.descriptor(HidProfile.ALL))
        assertTrue(info.balanced)
        val p = Capture()
        val input = HidInput(p, { "AA:BB:CC:DD:EE:FF" }, keyGapMs = 0)
        input.typeText("Hi 1!")
        input.pressKeyboardKey(android.view.KeyEvent.KEYCODE_ENTER)
        input.pressConsumer(0xE9, holdMs = 1)
        input.clickMouse(1)
        input.moveMouse(300, -300)
        input.scroll(1, -1)
        input.pressGamepad(1, HidDescriptors.HAT_UP)
        input.gamepadState(3, HidDescriptors.HAT_NEUTRAL, 10, -10, 5, -5)
        assertTrue(p.sent.isNotEmpty())
        val ids = p.sent.map { it.first }.toSet()
        assertEquals(setOf(ReportId.KEYBOARD, ReportId.CONSUMER, ReportId.MOUSE, ReportId.GAMEPAD), ids)
        for ((id, data) in p.sent) {
            val bits = info.inputBitsByReport[id]
            assertTrue(bits != null, "Report ID $id tidak diiklankan deskriptor")
            assertEquals((bits + 7) / 8, data.size, "ukuran report ID $id tidak sama dengan deskriptor")
        }
    }
}
