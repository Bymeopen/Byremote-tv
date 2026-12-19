package id.byremote.tv.android

import id.byremote.tv.driver.bthid.HidPlatform
import org.junit.Test
import kotlin.test.assertEquals

class SwitchableHidPlatformTest {
    private class Recorder : HidPlatform {
        override var registerAttempt: Int = 0
        override fun bindProfile(generation: Long) {}
        override fun register(generation: Long, descriptor: ByteArray) {}
        override fun unregister() {}
        override fun connect(address: String) = true
        override fun disconnect(address: String) = true
        override fun sendReport(address: String, reportId: Int, data: ByteArray) = true
        override fun release() {}
    }

    @Test fun registerAttemptReachesTheActiveTransportOnly() {
        val classic = Recorder(); val ble = Recorder()
        val s = SwitchableHidPlatform(classic, ble)
        s.bindProfile(1)
        s.registerAttempt = 2
        assertEquals(2, classic.registerAttempt); assertEquals(0, ble.registerAttempt)
        assertEquals(2, s.registerAttempt)
    }
}
