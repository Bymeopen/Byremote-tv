package id.byremote.tv.driver.bthid

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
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
        assertEquals(InputResult.Sent(listOf("é")), r)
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

    // Regresi (review): operasi paralel pada Report ID yang sama saling melepas tombol.
    @Test fun concurrentTypingNeverInterleavesPressAndRelease() = runTest {
        val p = FakeHidPlatform()
        val input = HidInput(p, { tv }, keyGapMs = 10)
        val a = launch { input.typeText("ab") }
        val b = launch { input.typeText("cd") }
        a.join(); b.join()
        val kinds = p.reports.map { r -> if (r.third.any { it != 0 }) "P" else "R" }
        assertEquals(listOf("P", "R", "P", "R", "P", "R", "P", "R"), kinds) // tak pernah dua tekan berturut tanpa lepas
    }

    @Test fun releaseIsFollowedByAGapSoDoubledLettersAreNotSwallowed() = runTest {
        val p = FakeHidPlatform()
        HidInput(p, { tv }, keyGapMs = 10).typeText("ll")
        assertEquals(40, currentTime) // tekan→10→lepas→10 per huruf
    }

    @Test fun rejectedPressIsReportedAndStillReleased() = runTest {
        val p = FakeHidPlatform().also { it.sendResult = false }
        val r = HidInput(p, { tv }, keyGapMs = 0).typeText("abc")
        assertEquals(InputResult.SendFailed, r)
        assertEquals(4, p.reports.size) // satu tekan (ditolak) + lepas dicoba 3x (semua ditolak); huruf berikutnya tidak dicoba
        assertEquals(InputResult.SendFailed, HidInput(p, { tv }).pressConsumer(ConsumerUsage.MUTE))
        assertEquals(InputResult.SendFailed, HidInput(p, { tv }).moveMouse(1, 1))
    }

    @Test fun holdingConsumerDoesNotBlockMouseOrKeyboard() = runTest {
        val p = FakeHidPlatform()
        val input = HidInput(p, { tv }, keyGapMs = 0)
        val hold = launch { input.holdConsumer(ConsumerUsage.VOLUME_UP) { awaitCancellation() } }
        testScheduler.runCurrent()
        assertEquals(InputResult.Sent(), input.moveMouse(1, 1))
        assertEquals(InputResult.Sent(), input.typeText("a"))
        hold.cancel()
    }

    // Pelepasan yang gagal sesaat harus diulang: tombol yang tak terlepas membuat TV mengulang tombol itu terus.
    @Test fun failedReleaseIsRetriedUntilItGoesThrough() = runTest {
        val p = FakeHidPlatform()
        var releaseFailures = 1
        p.onSendReport = { id, data -> if (id == ReportId.CONSUMER && data.all { it.toInt() == 0 } && releaseFailures-- > 0) p.sendResult = false else p.sendResult = true }
        val r = HidInput(p, { tv }).pressConsumer(ConsumerUsage.MUTE)
        assertEquals(InputResult.Sent(), r)
        val releases = p.reports.filter { it.second == ReportId.CONSUMER && it.third.all { b -> b == 0 } }
        assertEquals(2, releases.size) // satu gagal, satu berhasil
    }

    // Klik mouse: pelepasan tetap terkirim bila dibatalkan di antara tekan dan lepas.
    @Test fun mouseClickAlwaysReleasesEvenWhenCancelled() = runTest {
        val p = FakeHidPlatform()
        val job = launch { HidInput(p, { tv }).clickMouse() }
        testScheduler.advanceTimeBy(10)
        job.cancel()
        testScheduler.advanceUntilIdle()
        val mouse = p.reports.filter { it.second == ReportId.MOUSE }.map { it.third }
        assertEquals(listOf(1, 0, 0), mouse.first().drop(0).take(3).let { listOf(it[0], it[1], it[2]) })
        assertEquals(0, mouse.last()[0])
    }

    @Test fun mouseClickNormalPressesThenReleases() = runTest {
        val p = FakeHidPlatform()
        assertEquals(InputResult.Sent(), HidInput(p, { tv }).clickMouse())
        assertEquals(listOf(1, 0), p.reports.filter { it.second == ReportId.MOUSE }.map { it.third[0] })
    }
}
