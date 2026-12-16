package id.byremote.tv.ui

import id.byremote.tv.ui.screens.AdbFilter
import id.byremote.tv.ui.screens.TvLogFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvLogFilterTest {
    private val lines = listOf(
        "12-16 01:00:00.000  500  501 I bluetooth: gatt connection state=0",
        "12-16 01:00:01.000  600  601 W AtvRemoteService: ping timeout",
        "12-16 01:00:02.000  700  701 D WifiStateMachine: link lost",
        "12-16 01:00:03.000  800  801 I ActivityManager: start proc",
    )

    @Test fun filtersByTopicCaseInsensitively() {
        assertEquals(listOf(lines[0]), TvLogFilter.apply(AdbFilter.BLUETOOTH, lines))
        assertEquals(listOf(lines[1]), TvLogFilter.apply(AdbFilter.REMOTE, lines))
        assertEquals(listOf(lines[2]), TvLogFilter.apply(AdbFilter.WIFI, lines))
        assertEquals(lines, TvLogFilter.apply(AdbFilter.ALL, lines))
    }
    @Test fun countsPerFilter() { assertEquals(mapOf(AdbFilter.ALL to 4, AdbFilter.BLUETOOTH to 1, AdbFilter.REMOTE to 1, AdbFilter.WIFI to 1), TvLogFilter.counts(lines)) }

    @Test fun parsesIpv4WithOptionalPort() {
        assertEquals("192.168.1.20" to 5555, TvLogFilter.parseHost("192.168.1.20"))
        assertEquals("10.0.0.7" to 5037, TvLogFilter.parseHost(" 10.0.0.7:5037 "))
    }
    @Test fun rejectsAnythingThatIsNotALiteralIpv4() {
        for (bad in listOf("", "tv.local", "192.168.1", "256.1.1.1", "1.2.3.4:0", "1.2.3.4:70000", "1.2.3.4:abc", "http://1.2.3.4")) assertNull(bad, TvLogFilter.parseHost(bad))
        assertTrue(TvLogFilter.parseHost("1.2.3.4") != null)
    }
}
