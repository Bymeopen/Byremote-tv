package id.byremote.tv.android

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HostChoiceTest {
    private fun v4(a: Int, b: Int, c: Int, d: Int) = InetAddress.getByAddress(byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte()))
    private fun v6LinkLocal() = InetAddress.getByAddress(ByteArray(16).also { it[0] = 0xfe.toByte(); it[1] = 0x80.toByte(); it[15] = 1 })

    @Test fun prefersIpv4EvenWhenIpv6IsListedFirst() = assertEquals("192.168.1.20", HostChoice.pick(listOf(v6LinkLocal(), v4(192, 168, 1, 20))))
    @Test fun usesFirstAddressWhenThereIsNoIpv4() = assertEquals("fe80:0:0:0:0:0:0:1", HostChoice.pick(listOf(v6LinkLocal())))
    @Test fun emptyListYieldsNothing() = assertNull(HostChoice.pick(emptyList()))
    @Test fun zoneScopeIsStripped() = assertEquals("fe80:0:0:0:0:0:0:1", HostChoice.pick(listOf(java.net.Inet6Address.getByAddress("tv", ByteArray(16).also { it[0] = 0xfe.toByte(); it[1] = 0x80.toByte(); it[15] = 1 }, 3))))
}
