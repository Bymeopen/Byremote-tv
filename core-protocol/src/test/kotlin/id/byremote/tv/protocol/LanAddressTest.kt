package id.byremote.tv.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanAddressTest {
    @Test fun privateLinkLocalAndLoopbackAreAccepted() {
        for (ok in listOf("192.168.1.50", "10.0.0.7", "10.255.255.255", "172.16.0.1", "172.31.255.254", "169.254.10.10", "127.0.0.1", "fe80::1", "fe80::1%wlan0", "[fe80::abcd]", "fd12:3456::1", "fc00::1", "::1", "::ffff:192.168.1.5", " 192.168.1.5 "))
            assertTrue(LanAddress.isLan(ok), ok)
    }

    @Test fun publicAddressesAreRejected() {
        for (bad in listOf("8.8.8.8", "1.1.1.1", "172.15.0.1", "172.32.0.1", "11.0.0.1", "192.169.1.1", "100.64.0.1", "2001:4860:4860::8888", "::ffff:8.8.8.8", "fec0::1x"))
            assertFalse(LanAddress.isLan(bad), bad)
    }

    @Test fun malformedAndNonLiteralInputIsRejectedWithoutDnsLookups() {
        for (bad in listOf("", " ", "tv.local", "example.com", "localhost", "192.168.1", "192.168.1.256", "192.168.01.5", "0.0.0.0", "::", "224.0.0.1", "ff02::1", "192.168.1.5:6466", "http://192.168.1.5", "192.168.1.5/24", "-1.2.3.4"))
            assertFalse(LanAddress.isLan(bad), bad)
    }

    @Test fun boundariesOfThe172Block() {
        assertEquals(listOf(false, true, true, false), listOf("172.15.255.255", "172.16.0.0", "172.31.255.255", "172.32.0.0").map(LanAddress::isLan))
    }
}
