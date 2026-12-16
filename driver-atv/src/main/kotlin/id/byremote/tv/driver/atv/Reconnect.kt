package id.byremote.tv.driver.atv

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import kotlinx.coroutines.delay
import kotlin.math.roundToLong
import kotlin.random.Random

/** Backoff 1-2-4-8-16-30 detik dengan jitter ±20% (FR-NET-006). Angka jitter adalah [Opini] PRD. */
class BackoffPolicy(private val random: Random = Random.Default) {
    fun delayMs(failuresSoFar: Int): Long {
        val base = BASE_DELAYS_MS[failuresSoFar.coerceIn(0, BASE_DELAYS_MS.lastIndex)]
        val jitter = (random.nextDouble() * 2 - 1) * JITTER_FRACTION
        return (base * (1 + jitter)).roundToLong()
    }

    companion object {
        val BASE_DELAYS_MS: List<Long> = listOf(1_000, 2_000, 4_000, 8_000, 16_000, 30_000)
        const val JITTER_FRACTION: Double = 0.2
    }
}

sealed interface Attempt {
    /** Terhubung; [awaitClose] selesai ketika koneksi putus dan mengembalikan penyebabnya. */
    class Connected(val awaitClose: suspend () -> CloseCause) : Attempt
    data class Failed(val cause: CloseCause) : Attempt
}

/** Menyambung ulang tanpa input pengguna sampai penyebab penutupan bersifat final ([CloseCause.isTerminal]). */
class Reconnector(
    private val policy: BackoffPolicy = BackoffPolicy(),
    private val now: () -> Long = System::currentTimeMillis,
    /** Koneksi yang putus sebelum ini dianggap tidak stabil: backoff tidak direset (hindari loop 1 detik pada TV yang menutup terus). */
    private val stableAfterMs: Long = STABLE_AFTER_MS,
    private val log: DiagLog? = null,
    /** Batas atas jeda antar percobaan saat ini (mis. lebih pendek selama layar remote terlihat). */
    private val maxWaitMs: () -> Long = { Long.MAX_VALUE },
    /** Dipanggil sebelum tiap jeda: nomor percobaan yang baru gagal dan lama jeda (untuk ditampilkan di UI). */
    private val onWait: ((attempt: Int, waitMs: Long) -> Unit)? = null,
) {
    private val nudges = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)

    /** Memotong jeda yang sedang berjalan (Wi-Fi HP aktif lagi, aplikasi dibuka): percobaan berikutnya langsung dilakukan. */
    fun nudge() { nudges.trySend(Unit) }

    suspend fun run(attempt: suspend () -> Attempt): CloseCause {
        var failures = 0
        var attempts = 0
        var rejected = 0
        var firstRejectedAt = 0L
        while (true) {
            attempts++
            log?.log("reconnect_attempt", mapOf("n" to attempts, "failures" to failures), LogLevel.DEBUG)
            when (val result = attempt()) {
                is Attempt.Connected -> {
                    val connectedAt = now()
                    log?.log("reconnect_connected", mapOf("n" to attempts))
                    val cause = result.awaitClose()
                    val uptime = now() - connectedAt
                    val stable = uptime >= stableAfterMs
                    if (stable) failures = 0
                    log?.log("reconnect_dropped", mapOf("cause" to cause, "uptime_ms" to uptime, "stable" to stable, "terminal" to cause.isTerminal))
                    if (cause.isTerminal) return cause
                    rejected = if (cause == CloseCause.PAIRING_REJECTED) rejected + 1 else 0
                    if (rejected == 0) firstRejectedAt = 0L
                }
                is Attempt.Failed -> {
                    log?.log("reconnect_failed", mapOf("cause" to result.cause, "terminal" to result.cause.isTerminal), LogLevel.WARN)
                    if (result.cause.isTerminal) return result.cause
                    rejected = if (result.cause == CloseCause.PAIRING_REJECTED) rejected + 1 else 0
                    if (rejected == 0) firstRejectedAt = 0L else if (rejected == 1) firstRejectedAt = now()
                    // Harus beruntun DAN bertahan: TV yang sedang boot atau Wi-Fi yang goyah bisa menolak beberapa kali dalam hitungan detik. Hapus TV hanya bila persisten.
                    if (rejected >= PAIRING_REJECTED_LIMIT && now() - firstRejectedAt >= PAIRING_REJECTED_MIN_SPAN_MS) { // 88 percobaan sia-sia di log 16 Des: berhenti dan minta pasang ulang
                        log?.log("reconnect_pairing_lost", mapOf("attempts" to rejected), LogLevel.WARN)
                        return result.cause
                    }
                }
            }
            val wait = minOf(policy.delayMs(failures), maxWaitMs())
            log?.log("reconnect_wait", mapOf("ms" to wait, "failures" to failures))
            onWait?.invoke(attempts, wait)
            if (kotlinx.coroutines.withTimeoutOrNull(wait) { nudges.receive() } != null) log?.log("reconnect_nudged", mapOf("failures" to failures))
            failures++
        }
    }

    companion object {
        const val STABLE_AFTER_MS: Long = 30_000
    }
}

/** Jumlah penolakan pairing beruntun sebelum pengguna diminta memasangkan ulang. */
const val PAIRING_REJECTED_LIMIT = 3

/** ...dan penolakan pertama sudah berlangsung selama ini (ms). */
const val PAIRING_REJECTED_MIN_SPAN_MS = 30_000L
