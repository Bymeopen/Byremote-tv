package id.byremote.tv.android

import id.byremote.tv.driver.bthid.HidPlatform
import org.junit.Test
import kotlin.test.assertEquals

class SwitchableHidPlatformTest {
    private class Fake(val name: String, val calls: MutableList<String>) : HidPlatform {
        override fun bindProfile(generation: Long) { calls += "$name.bind" }
        override fun register(generation: Long, descriptor: ByteArray) { calls += "$name.register" }
        override fun unregister() { calls += "$name.unregister" }
        override fun connect(address: String): Boolean { calls += "$name.connect"; return true }
        override fun disconnect(address: String): Boolean { calls += "$name.disconnect"; return true }
        override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean { calls += "$name.send"; return true }
        override fun release() { calls += "$name.release" }
    }

    @Test fun bindChoosesTheTransportAndLaterCallsFollowItEvenIfTheSettingChanges() {
        val calls = mutableListOf<String>()
        val s = SwitchableHidPlatform(Fake("classic", calls), Fake("ble", calls))
        s.useBle = true; s.bindProfile(1); s.register(1, ByteArray(0))
        s.useBle = false // pengaturan berubah di tengah sesi: unregister/release tetap ke transport yang terikat
        s.unregister(); s.release()
        assertEquals(listOf("ble.bind", "ble.register", "ble.unregister", "ble.release"), calls)
    }

    @Test fun defaultsToClassicAndSwitchesOnTheNextBind() {
        val calls = mutableListOf<String>()
        val s = SwitchableHidPlatform(Fake("classic", calls), Fake("ble", calls))
        s.bindProfile(1); s.release(); s.useBle = true; s.bindProfile(2); s.release()
        assertEquals(listOf("classic.bind", "classic.release", "ble.bind", "ble.release"), calls)
    }
}
