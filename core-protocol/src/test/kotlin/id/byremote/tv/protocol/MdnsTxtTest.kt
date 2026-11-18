package id.byremote.tv.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MdnsTxtTest {
    private fun txt(v: String) = mapOf("wp" to v.toByteArray(Charsets.US_ASCII))

    @Test fun parsesWakePort() = assertEquals(6465, MdnsTxt.wakePort(txt("6465")))
    @Test fun trimsWhitespace() = assertEquals(6465, MdnsTxt.wakePort(txt(" 6465 ")))
    @Test fun missingKeyIsNull() = assertNull(MdnsTxt.wakePort(emptyMap()))
    @Test fun nonNumericIsNull() = assertNull(MdnsTxt.wakePort(txt("64x5")))
    @Test fun emptyIsNull() = assertNull(MdnsTxt.wakePort(txt("")))
    @Test fun zeroAndOverflowAreNull() {
        assertNull(MdnsTxt.wakePort(txt("0")))
        assertNull(MdnsTxt.wakePort(txt("65536")))
        assertNull(MdnsTxt.wakePort(txt("999999")))
    }
    @Test fun maxPortAccepted() = assertEquals(65535, MdnsTxt.wakePort(txt("65535")))
    @Test fun portsAreDefinedOnce() = assertEquals(listOf(6467, 6466, 6465), listOf(TvPorts.PAIRING, TvPorts.CONTROL, TvPorts.WAKE))
}
