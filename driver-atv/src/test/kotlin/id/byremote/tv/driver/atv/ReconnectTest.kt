package id.byremote.tv.driver.atv

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReconnectTest {
    private fun within(base: Long, actual: Long) = actual in (base * 0.8).toLong()..(base * 1.2).toLong() + 1

    @Test fun backoffFollowsScheduleWithinJitterAndCapsAtThirtySeconds() {
        val policy = BackoffPolicy(Random(1))
        val expected = listOf(1_000L, 2_000, 4_000, 8_000, 16_000, 30_000, 30_000, 30_000)
        for ((i, base) in expected.withIndex()) {
            repeat(500) { assertTrue(within(base, policy.delayMs(i)), "percobaan $i") }
        }
    }

    // Log 16 Des: TV menutup tepat setelah TLS 88 kali berturut-turut (pairing hilang); berhenti setelah 3 dan lapor penyebabnya.
    @Test fun repeatedPairingRejectionStopsReconnectingAndReportsTheCause() = runTest {
        var attempts = 0
        val cause = Reconnector(BackoffPolicy(Random(4)), now = { currentTime }).run { attempts++; Attempt.Failed(CloseCause.PAIRING_REJECTED) }
        assertEquals(CloseCause.PAIRING_REJECTED, cause)
        assertTrue(attempts >= PAIRING_REJECTED_LIMIT)
        assertTrue(currentTime >= PAIRING_REJECTED_MIN_SPAN_MS, "berhenti terlalu cepat: ${currentTime}ms") // TV yang sedang boot tidak boleh memicu hapus TV dalam hitungan detik
    }

    @Test fun fastRejectionsWithinTheMinimumSpanDoNotStopReconnecting() = runTest {
        val script = ArrayDeque<Attempt>(listOf(
            Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Failed(CloseCause.PAIRING_REJECTED),
            Attempt.Connected { CloseCause.LOCAL_CLOSE },
        ))
        // Jeda awal 1+2+4 dtk = 7 dtk < 30 dtk: harus terus mencoba sampai tersambung.
        assertEquals(CloseCause.LOCAL_CLOSE, Reconnector(BackoffPolicy(Random(6)), now = { currentTime }).run { script.removeFirst() })
        assertTrue(script.isEmpty())
    }

    @Test fun anOtherFailureBetweenRejectionsResetsThePairingCounter() = runTest {
        val script = ArrayDeque<Attempt>(listOf(
            Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Failed(CloseCause.IO_ERROR),
            Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Failed(CloseCause.PAIRING_REJECTED), Attempt.Connected { CloseCause.LOCAL_CLOSE },
        ))
        assertEquals(CloseCause.LOCAL_CLOSE, Reconnector(BackoffPolicy(Random(5)), now = { currentTime }).run { script.removeFirst() })
        assertTrue(script.isEmpty())
    }

    @Test fun jitterActuallyVaries() {
        val policy = BackoffPolicy(Random(2))
        assertTrue((1..50).map { policy.delayMs(3) }.toSet().size > 10)
    }

    // Regresi (review): koneksi yang langsung ditutup TV tidak boleh mereset backoff (loop 1 detik tanpa henti).
    @Test fun connectionsThatDieImmediatelyDoNotResetTheBackoff() = runTest {
        val times = mutableListOf<Long>()
        val script = ArrayDeque<Attempt>(listOf(
            Attempt.Connected { CloseCause.PEER_CLOSED }, Attempt.Connected { CloseCause.PEER_CLOSED },
            Attempt.Connected { CloseCause.PEER_CLOSED }, Attempt.Connected { CloseCause.LOCAL_CLOSE },
        ))
        Reconnector(BackoffPolicy(Random(3)), now = { currentTime }).run { times += currentTime; script.removeFirst() }
        val gaps = times.zipWithNext { a, b -> b - a }
        gaps.zip(listOf(1_000L, 2_000, 4_000)).forEachIndexed { i, (gap, base) -> assertTrue(within(base, gap), "jeda $i = $gap, harapan ≈ $base") }
    }

    @Test fun delaysGrowThenResetAfterAStableConnection() = runTest {
        val times = mutableListOf<Long>()
        val script = ArrayDeque<Attempt>(listOf(
            Attempt.Failed(CloseCause.IO_ERROR),
            Attempt.Failed(CloseCause.IO_ERROR),
            Attempt.Connected { delay(31_000); CloseCause.PEER_CLOSED }, // stabil ≥30 s → backoff kembali ke awal
            Attempt.Failed(CloseCause.IO_ERROR),
            Attempt.Connected { CloseCause.LOCAL_CLOSE },
        ))
        val end = Reconnector(BackoffPolicy(Random(3)), now = { currentTime }).run { times += currentTime; script.removeFirst() }
        assertEquals(CloseCause.LOCAL_CLOSE, end)
        val gaps = times.zipWithNext { a, b -> b - a }
        // gagal → 1s, gagal → 2s, tersambung 31s lalu putus → reset → 1s, gagal → 2s.
        val expected = listOf(1_000L, 2_000, 31_000 + 1_000, 2_000)
        assertEquals(expected.size, gaps.size)
        gaps.zip(expected).forEachIndexed { i, (gap, base) -> assertTrue(within(base, gap), "jeda $i = $gap, harapan ≈ $base") }
    }

    @Test fun maxWaitCapsTheBackoffWhileTheScreenIsVisible() = runTest {
        val times = mutableListOf<Long>()
        val script = ArrayDeque<Attempt>(List(7) { Attempt.Failed(CloseCause.IO_ERROR) } + Attempt.Connected { CloseCause.LOCAL_CLOSE })
        Reconnector(BackoffPolicy(Random(4)), now = { currentTime }, maxWaitMs = { 5_000 }).run { times += currentTime; script.removeFirst() }
        assertTrue(times.zipWithNext { a, b -> b - a }.all { it <= 5_000 }, "jeda ${times.zipWithNext { a, b -> b - a }}")
    }

    @Test fun nudgeCutsTheCurrentWaitShort() = runTest {
        val times = mutableListOf<Long>()
        val script = ArrayDeque<Attempt>(listOf(Attempt.Failed(CloseCause.IO_ERROR), Attempt.Failed(CloseCause.IO_ERROR), Attempt.Connected { CloseCause.LOCAL_CLOSE }))
        lateinit var r: Reconnector
        r = Reconnector(BackoffPolicy(Random(5)), now = { currentTime })
        val job = launch { r.run { times += currentTime; script.removeFirst() } }
        kotlinx.coroutines.delay(500); r.nudge() // jeda pertama (≈1 dtk) dipotong di 500 ms
        job.join()
        assertTrue(times[1] - times[0] <= 600, "jeda pertama ${times[1] - times[0]}")
    }

    @Test fun onWaitReportsTheAttemptNumberAndTheWaitBeforeEachDelay() = runTest {
        val seen = mutableListOf<Pair<Int, Long>>()
        val script = ArrayDeque<Attempt>(listOf(Attempt.Failed(CloseCause.IO_ERROR), Attempt.Failed(CloseCause.IO_ERROR), Attempt.Connected { CloseCause.LOCAL_CLOSE }))
        Reconnector(BackoffPolicy(Random(6)), now = { currentTime }, onWait = { n, ms -> seen += n to ms }).run { script.removeFirst() }
        assertEquals(listOf(1, 2), seen.map { it.first })
        assertTrue(seen.all { it.second in 800..2_500 })
    }

    @Test fun identityChangeStopsImmediatelyWithoutRetry() = runTest {
        var attempts = 0
        val end = Reconnector().run { attempts++; Attempt.Failed(CloseCause.IDENTITY_CHANGED) }
        assertEquals(CloseCause.IDENTITY_CHANGED, end)
        assertEquals(1, attempts)
        assertEquals(0, currentTime)
    }

    @Test fun localCloseAfterConnectedStops() = runTest {
        var attempts = 0
        val end = Reconnector().run { attempts++; Attempt.Connected { CloseCause.LOCAL_CLOSE } }
        assertEquals(CloseCause.LOCAL_CLOSE, end)
        assertEquals(1, attempts)
    }
}
