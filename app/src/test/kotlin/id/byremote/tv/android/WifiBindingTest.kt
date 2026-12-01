package id.byremote.tv.android

import org.junit.Test
import kotlin.test.assertEquals

class WifiBindingTest {
    private fun ip(s: String) = s.split('.').map { it.toInt().toByte() }.toByteArray()

    @Test fun slash23CoversTwoThirdOctetValuesButNotThe24Next() {
        assertEquals(true, WifiBinding.sameSubnetV4(ip("192.168.10.5"), ip("192.168.11.200"), 23))
        assertEquals(false, WifiBinding.sameSubnetV4(ip("192.168.10.5"), ip("192.168.12.1"), 23))
        assertEquals(false, WifiBinding.sameSubnetV4(ip("192.168.10.5"), ip("192.168.11.200"), 24))
    }

    @Test fun edgePrefixesAndBadInputAreHandled() {
        assertEquals(true, WifiBinding.sameSubnetV4(ip("1.2.3.4"), ip("200.2.3.4"), 0))
        assertEquals(true, WifiBinding.sameSubnetV4(ip("1.2.3.4"), ip("1.2.3.4"), 32))
        assertEquals(false, WifiBinding.sameSubnetV4(ip("1.2.3.4"), ip("1.2.3.5"), 32))
        assertEquals(false, WifiBinding.sameSubnetV4(ByteArray(16), ip("1.2.3.4"), 24))
    }
}
