package id.byremote.tv.driver.atv

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
class WakePortTest {
    private val tvId = TestPki.identity("tv")
    private val clientId = TestPki.identity("client")
    private val tv = MockTv(tvId)

    @AfterTest fun tearDown() = tv.close()

    @Test fun connectsToWakePortThenWaitsForControlPortToOpen() = runTest {
        var polls = 0
        val result = WakePortClient.wake("127.0.0.1", clientId, fingerprintOf(tvId.certificate), tv.wakePort) { ++polls >= 3 }
        assertEquals(WakeResult.ControlPortOpened, result)
        assertNotNull(tv.wakeConnections.poll(2, TimeUnit.SECONDS))
        assertEquals(3, polls)
    }

    @Test fun givesUpWhenControlPortNeverOpens() = runTest {
        val result = WakePortClient.wake("127.0.0.1", clientId, fingerprintOf(tvId.certificate), tv.wakePort) { false }
        assertEquals(WakeResult.NoResponse, result)
    }

    @Test fun wrongPinNeverReachesPolling() = runTest {
        var polled = false
        val result = WakePortClient.wake("127.0.0.1", clientId, "00".repeat(32), tv.wakePort) { polled = true; true }
        assertEquals(WakeResult.NoResponse, result)
        assertEquals(false, polled)
    }
}
