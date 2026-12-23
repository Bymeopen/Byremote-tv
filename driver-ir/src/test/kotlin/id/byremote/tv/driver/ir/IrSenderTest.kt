package id.byremote.tv.driver.ir

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IrSenderTest {
    private class FakeTx(override val hasEmitter: Boolean = true, override val carrierRangesHz: List<IntRange> = listOf(30_000..60_000)) : IrTransmitter {
        val sent = ArrayList<Pair<Int, Int>>() // (carrier, jumlah durasi)
        val threadNames = ArrayList<String>()
        override fun transmit(carrierHz: Int, durationsUs: IntArray) { sent += carrierHz to durationsUs.size; threadNames += Thread.currentThread().name }
    }

    private val pattern = IrPattern(38_000, intArrayOf(9000, 4500, 560))

    @Test fun sendsOnce() = runTest {
        val tx = FakeTx()
        assertEquals(SendResult.Sent, IrSender(tx, Dispatchers.Unconfined).send(pattern))
        assertEquals(listOf(38_000 to 3), tx.sent)
    }

    @Test fun noEmitterSendsNothing() = runTest {
        val tx = FakeTx(hasEmitter = false)
        assertEquals(SendResult.NoEmitter, IrSender(tx, Dispatchers.Unconfined).send(pattern))
        assertTrue(tx.sent.isEmpty())
    }

    @Test fun patternOfTwoSecondsIsNotTransmitted() = runTest {
        val tx = FakeTx()
        val long = IrPattern(38_000, intArrayOf(1_000_000, 1_000_000))
        assertEquals(SendResult.TooLong, IrSender(tx, Dispatchers.Unconfined).send(long))
        assertTrue(tx.sent.isEmpty())
    }

    @Test fun unsupportedCarrierIsReportedButNearbyIsSnapped() = runTest {
        val tx = FakeTx(carrierRangesHz = listOf(36_000..38_000))
        val sender = IrSender(tx, Dispatchers.Unconfined)
        assertEquals(SendResult.UnsupportedCarrier, sender.send(IrPattern(56_000, intArrayOf(100))))
        assertEquals(SendResult.Sent, sender.send(IrPattern(40_000, intArrayOf(100)))) // 40k → 38k (5%)
        assertEquals(38_000, tx.sent.single().first)
    }

    @Test fun transmitterExceptionsBecomeFailedAndHoldDoesNotCrash() = runTest {
        val tx = object : IrTransmitter {
            override val hasEmitter = true
            override val carrierRangesHz = listOf(30_000..60_000)
            override fun transmit(carrierHz: Int, durationsUs: IntArray) { throw IllegalStateException("emitter hilang") }
        }
        val sender = IrSender(tx, Dispatchers.Unconfined)
        assertEquals(SendResult.Failed, sender.send(pattern))
        var released = false
        assertEquals(SendResult.Failed, sender.hold(pattern) { released = true })
        assertEquals(false, released)
    }

    @Test fun carrierSelector() {
        assertEquals(38_000, CarrierSelector.pick(38_000, listOf(30_000..60_000)))
        assertEquals(38_000, CarrierSelector.pick(40_000, listOf(36_000..38_000)))
        assertNull(CarrierSelector.pick(56_000, listOf(36_000..38_000)))
        assertNull(CarrierSelector.pick(38_000, emptyList()))
        assertNull(CarrierSelector.pick(38_000, listOf(38_100..37_900))) // rentang kosong (min>max) diabaikan
    }

    // FR-IR-002: tekan-tahan = transmit berulang; berhenti saat dilepas.
    @Test fun holdRepeatsWhileHeldAndStopsOnRelease() = runTest {
        val tx = FakeTx()
        val result = IrSender(tx, Dispatchers.Unconfined, nowMs = { currentTime }).hold(pattern, repeatIntervalMs = 110) { delay(1_000) }
        assertEquals(SendResult.Sent, result)
        assertEquals(1 + 1_000 / 110, tx.sent.size) // 1 awal + 9 ulangan (110..990 ms)
        val countAtRelease = tx.sent.size
        delay(5_000)
        assertEquals(countAtRelease, tx.sent.size)
        assertEquals(6_000, currentTime)
    }

    @Test fun holdWithoutEmitterDoesNotWaitForRelease() = runTest {
        val tx = FakeTx(hasEmitter = false)
        var released = false
        assertEquals(SendResult.NoEmitter, IrSender(tx, Dispatchers.Unconfined).hold(pattern) { released = true })
        assertEquals(false, released)
    }

    @Test fun transmitRunsOffTheCallingThreadWithDefaultIoDispatcher() = kotlinx.coroutines.runBlocking {
        val tx = FakeTx()
        val caller = Thread.currentThread().name
        IrSender(tx).send(pattern)
        assertTrue(tx.threadNames.single() != caller, "transmit berjalan di thread pemanggil: $caller")
    }

    // Regresi (review): periode dihitung setelah transmit selesai, bukan dari awal pengiriman.
    @Test fun holdKeepsStartToStartPeriodEvenWhenTransmitTakesTime() = runTest {
        val starts = ArrayList<Long>()
        // transmit memblokir ±40 ms (disimulasikan lewat jam yang maju sendiri setiap kirim)
        var clock = 0L
        val sender = IrSender(object : IrTransmitter {
            override val hasEmitter = true
            override val carrierRangesHz = listOf(30_000..60_000)
            override fun transmit(carrierHz: Int, durationsUs: IntArray) { starts += clock + currentTime; clock += 40 }
        }, Dispatchers.Unconfined, nowMs = { clock + currentTime })
        sender.hold(pattern, repeatIntervalMs = 110) { delay(500) }
        val gaps = starts.zip(starts.drop(1)).map { (a, b) -> b - a }
        assertTrue(starts.size >= 4)
        assertTrue(gaps.all { it in 100L..120L }, "jarak awal-ke-awal: $gaps")
    }
}
