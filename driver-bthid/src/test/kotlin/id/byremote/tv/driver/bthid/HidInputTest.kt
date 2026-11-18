package id.byremote.tv.driver.bthid

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HidInputTest {
    private val tv = "AA:BB:CC:DD:EE:FF"
    private val zeros = List(8) { 0 }

    @Test fun typeTextSendsPressThenReleasePerCharacterWithShift() = runTest {
        val p = FakeHidPlatform()
        val r = HidInput(p, { tv }).typeText("Hi")
        assertEquals(InputResult.Sent(), r)
        assertEquals(
            listOf(
                Triple(tv, 1, listOf(2, 0, 0x0B, 0, 0, 0, 0, 0)), Triple(tv, 1, zeros),
                Triple(tv, 1, listOf(0, 0, 0x0C, 0, 0, 0, 0, 0)), Triple(tv, 1, zeros),
            ),
            p.reports,
        )
    }

    @Test fun nothingIsSentWhenNotConnected() = runTest {
        val p = FakeHidPlatform()
        val input = HidInput(p, { null })
        assertEquals(InputResult.NotConnected, input.typeText("a"))
        assertEquals(InputResult.NotConnected, input.pressConsumer(ConsumerUsage.MUTE))
        assertEquals(InputResult.NotConnected, input.moveMouse(1, 1))
        assertTrue(p.reports.isEmpty())
    }

    @Test fun droppedNonAsciiIsReportedToCaller() = runTest {
        val r = HidInput(FakeHidPlatform(), { tv }).typeText("aé")
        assertEquals(InputResult.Sent(listOf('é')), r)
    }

    // Tombol tidak boleh tertinggal tertekan di TV bila pengetikan dibatalkan.
    @Test fun cancellingMidKeystrokeStillSendsRelease() = runTest {
        val p = FakeHidPlatform()
        lateinit var job: Job
        p.onSendReport = { id, data -> if (id == ReportId.KEYBOARD && data.any { it != 0.toByte() }) job.cancel() }
        job = launch { HidInput(p, { tv }).typeText("abc") }
        job.join()
        assertEquals(zeros, p.reports.last().third)
        assertEquals(2, p.reports.size) // satu tekan, satu lepas; 'b' dan 'c' tidak dikirim
    }

    @Test fun pressConsumerSendsUsageThenZero() = runTest {
        val p = FakeHidPlatform()
        HidInput(p, { tv }).pressConsumer(ConsumerUsage.VOLUME_UP)
        assertEquals(listOf(Triple(tv, 2, listOf(0xE9, 0)), Triple(tv, 2, listOf(0, 0))), p.reports)
    }

    @Test fun holdConsumerReleasesWhenCancelled() = runTest {
        val p = FakeHidPlatform()
        val job = launch { HidInput(p, { tv }).holdConsumer(ConsumerUsage.VOLUME_DOWN) { awaitCancellation() } }
        testScheduler.runCurrent()
        assertEquals(1, p.reports.size)
        job.cancel(); job.join()
        assertEquals(listOf(0, 0), p.reports.last().third)
    }

    @Test fun largeMouseMoveIsSplitIntoByteSizedReports() = runTest {
        val p = FakeHidPlatform()
        HidInput(p, { tv }).moveMouse(300, -5)
        val deltas = p.reports.map { r -> r.third[1].toByte().toInt() to r.third[2].toByte().toInt() }
        assertEquals(listOf(127 to -5, 127 to 0, 46 to 0), deltas)
        assertTrue(p.reports.all { it.second == ReportId.MOUSE })
    }
}
