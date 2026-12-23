package id.byremote.tv.driver.ir

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pembungkus `ConsumerIrManager` (adaptor Android di `app`). `transmit` bersifat sinkron/memblokir. */
interface IrTransmitter {
    val hasEmitter: Boolean
    /** Rentang frekuensi pembawa yang didukung perangkat, dalam Hz (dari `getCarrierFrequencies()`). */
    val carrierRangesHz: List<IntRange>
    fun transmit(carrierHz: Int, durationsUs: IntArray)
}

sealed interface SendResult {
    data object Sent : SendResult
    data object NoEmitter : SendResult
    data object UnsupportedCarrier : SendResult
    /** Pola ≥ 2 detik tidak dikirim oleh `ConsumerIrManager` [Fakta]. */
    data object TooLong : SendResult
    /** `transmit` melempar (emitter hilang, argumen ditolak, izin dicabut). */
    data object Failed : SendResult
}

/** Memilih frekuensi pembawa yang didukung: persis bila dalam rentang, bila tidak tepi terdekat dalam 5%. */
object CarrierSelector {
    private const val TOLERANCE = 0.05 // [Opini]: selisih ≤5% umumnya masih diterima penerima IR

    fun pick(desiredHz: Int, allRanges: List<IntRange>): Int? {
        val ranges = allRanges.filterNot { it.isEmpty() } // rentang min>max dari perangkat bukan frekuensi yang valid
        if (ranges.any { desiredHz in it }) return desiredHz
        val nearest = ranges.flatMap { listOf(it.first, it.last) }.minByOrNull { kotlin.math.abs(it - desiredHz) } ?: return null
        return nearest.takeIf { kotlin.math.abs(it - desiredHz) <= desiredHz * TOLERANCE }
    }
}

/** Pengirim IR: validasi, kirim di luar main thread (NFR-REL-01), dan tekan-tahan = kirim berulang (FR-IR-002). */
class IrSender(
    private val transmitter: IrTransmitter,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val log: DiagLog? = null,
) {
    suspend fun send(pattern: IrPattern): SendResult {
        val t0 = System.nanoTime()
        val result = sendInternal(pattern)
        // Pola gelombangnya sendiri tidak dicatat; hanya ukuran, pembawa, hasil, dan lama.
        log?.log("ir_send", mapOf("result" to result::class.simpleName, "carrier_hz" to pattern.carrierHz, "pulses" to pattern.durationsUs.size, "total_us" to pattern.totalUs, "ms" to (System.nanoTime() - t0) / 1_000_000),
            if (result == SendResult.Sent) LogLevel.DEBUG else LogLevel.WARN)
        return result
    }

    private suspend fun sendInternal(pattern: IrPattern): SendResult {
        if (!transmitter.hasEmitter) return SendResult.NoEmitter
        if (pattern.totalUs >= IrPattern.MAX_TOTAL_US) return SendResult.TooLong
        val carrier = CarrierSelector.pick(pattern.carrierHz, transmitter.carrierRangesHz) ?: return SendResult.UnsupportedCarrier
        return try {
            withContext(io) { transmitter.transmit(carrier, pattern.durationsUs) }
            SendResult.Sent
        } catch (e: IllegalStateException) {
            SendResult.Failed
        } catch (e: IllegalArgumentException) {
            SendResult.Failed
        } catch (e: SecurityException) {
            SendResult.Failed
        }
    }

    /** Kirim sekali, lalu ulangi (awal-ke-awal) tiap [repeatIntervalMs] selama [whileHeld] berjalan; berhenti segera saat dilepas. */
    suspend fun hold(pattern: IrPattern, repeatIntervalMs: Long = DEFAULT_REPEAT_MS, whileHeld: suspend () -> Unit): SendResult {
        var next = nowMs() + repeatIntervalMs // periode dihitung dari awal pengiriman, bukan dari akhirnya (transmit memblokir)
        val first = send(pattern)
        if (first != SendResult.Sent) return first
        coroutineScope {
            val repeater = launch {
                while (true) {
                    delay((next - nowMs()).coerceAtLeast(0))
                    send(pattern)
                    next += repeatIntervalMs
                }
            }
            try {
                whileHeld()
            } finally {
                repeater.cancelAndJoin()
            }
        }
        return SendResult.Sent
    }

    companion object {
        /** Sekitar satu frame NEC (±108 ms) [Perkiraan]; frame penuh diulang, bukan kode repeat khusus. */
        const val DEFAULT_REPEAT_MS: Long = 110
    }
}
