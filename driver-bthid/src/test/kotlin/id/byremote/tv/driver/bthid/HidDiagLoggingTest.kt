package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HidDiagLoggingTest {
    private val tv = "AA:BB:CC:DD:EE:FF"

    private class Rig(val m: BtHidManager, val p: FakeHidPlatform, val log: DiagLog, val scope: TestScope) {
        fun settle() = scope.runCurrent()
        fun advance(ms: Long) { scope.advanceTimeBy(ms); scope.runCurrent() }
        fun registered() { m.start(); settle(); m.onProxyReady(p.bindGeneration); settle(); m.onAppStatusChanged(p.registerGeneration, true); settle() }
        fun lines(event: String) = log.lines().filter { it.split(' ').getOrNull(2) == event }
    }

    private fun TestScope.rig(): Rig {
        val log = DiagLog(clock = { currentTime }).apply { minLevel = LogLevel.DEBUG }
        val p = FakeHidPlatform()
        return Rig(BtHidManager(p, backgroundScope, log = log, clockMs = { currentTime }), p, log, this)
    }

    private fun Rig.stateTargets() = lines("hid_state").map { Regex("""to=(\w+)""").find(it)!!.groupValues[1] }

    @Test fun everyStateTransitionIsLoggedInOrderWithItsPreviousState() = runTest {
        val r = rig()
        r.registered(); r.m.connect(tv); r.settle(); r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        assertEquals(listOf("ProxyBinding", "Registering", "Registered", "Connecting", "Connected"), r.stateTargets())
        assertTrue(r.lines("hid_state").first().contains("from=Idle"))
        assertTrue(r.lines("hid_state").first().contains("timeout_ms=5000")) // batas waktu pengikatan proxy
        assertFalse(r.log.export().contains(tv)) // MAC disamarkan di semua baris (AA:BB:CC:xx:xx:xx)
    }

    @Test fun reconnectBackoffAndGiveUpAreVisibleInTheLog() = runTest {
        val r = rig()
        r.registered(); r.m.connect(tv); r.settle(); r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.CONNECTED); r.settle()
        r.advance(3_000)
        r.m.onConnectionStateChanged(r.p.registerGeneration, tv, LinkEvent.DISCONNECTED); r.settle()
        r.advance(2_000); r.advance(15_000); r.advance(4_000); r.advance(15_000); r.advance(8_000); r.advance(15_000)
        assertEquals(listOf("ms=2000", "ms=4000", "ms=8000"), r.lines("hid_reconnect_wait").map { Regex("""ms=\d+""").find(it)!!.value })
        assertEquals(3, r.lines("hid_connect_failed").size)
        assertTrue(r.lines("hid_connect_failed").all { it.contains(" WARN ") })
        assertTrue(r.lines("hid_notice").any { it.contains("type=ReconnectGaveUp") && it.contains(" WARN ") })
        assertEquals(3, r.lines("hid_timeout").size) // tiap percobaan berakhir karena timeout 15 dtk
    }

    @Test fun staleCallbacksAreLoggedAsIgnoredSoTheirSilenceIsExplainable() = runTest {
        val r = rig()
        r.registered()
        r.m.onAppStatusChanged(r.p.registerGeneration - 1, false); r.settle()
        assertEquals(1, r.lines("hid_stale_ignored").size)
        assertTrue(r.lines("hid_stale_ignored").single().contains("type=AppStatus"))
    }

    @Test fun reRegisterIsLoggedAsInfoNotice() = runTest {
        val r = rig()
        r.registered(); r.m.onAppStatusChanged(r.p.registerGeneration, false); r.settle()
        assertTrue(r.lines("hid_notice").single().let { it.contains("type=ReRegistered") && it.contains(" INFO ") })
    }

    @Test fun loggingPlatformRecordsCallsAndOnlyFailedReportsWithoutTheirContents() {
        val log = DiagLog().apply { minLevel = LogLevel.DEBUG }
        val fake = FakeHidPlatform().apply { connectResult = false; sendResult = false }
        val p = LoggingHidPlatform(fake, log)
        p.bindProfile(3); p.register(3, ByteArray(40)); p.connect(tv); p.disconnect(tv); p.release(); p.unregister()
        p.sendReport(tv, 1, byteArrayOf(2, 0, 0x1E, 0, 0, 0, 0, 0))
        fake.sendResult = true; p.sendReport(tv, 1, byteArrayOf(0))
        val ev = log.lines().map { it.split(' ')[2] }
        assertEquals(listOf("hid_platform_bind", "hid_platform_register", "hid_platform_connect", "hid_platform_disconnect", "hid_platform_release", "hid_platform_unregister", "hid_report_failed"), ev)
        assertTrue(log.lines().first { it.contains("hid_platform_connect") }.let { it.contains(" WARN ") && it.contains("accepted=false") })
        assertTrue(log.lines().last().contains("report_id=1") && log.lines().last().contains("bytes=8"))
        assertEquals(fake.calls.size, 6 + 0) // semua panggilan tetap diteruskan ke platform asli
    }

    @Test fun typedTextIsLoggedAsCountsOnlyAndDigitKeysAreMasked() = runTest {
        val log = DiagLog().apply { minLevel = LogLevel.DEBUG }
        val input = HidInput(FakeHidPlatform(), { tv }, keyGapMs = 0, log = log)
        input.typeText("kata-sandi-9876é")
        input.pressKeyboardKey(0x1E); input.pressKeyboardKey(0x27); input.pressKeyboardKey(0x04); input.pressConsumer(0xE9)
        val export = log.export()
        assertFalse(export.contains("sandi") || export.contains("9876"), export)
        val text = log.lines().first { it.contains("hid_text") }
        assertTrue(text.contains("result=Sent") && text.contains("chars=16") && text.contains("dropped=1") && text.contains("strokes=15"), text)
        assertEquals(listOf("scan=DIGIT", "scan=DIGIT", "scan=0x04"), log.lines().filter { it.contains("hid_keyboard_key") }.map { Regex("""scan=\S+""").find(it)!!.value })
        assertTrue(log.lines().any { it.contains("hid_consumer") && it.contains("usage=0x0E9") })
    }

    @Test fun textWithoutAConnectedTvIsAWarning() = runTest {
        val log = DiagLog()
        HidInput(FakeHidPlatform(), { null }, log = log).typeText("abc")
        assertTrue(log.lines().single().let { it.contains(" WARN ") && it.contains("result=NotConnected") })
    }
}
