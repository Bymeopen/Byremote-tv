package id.byremote.tv.driver.atv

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
) {
    suspend fun run(attempt: suspend () -> Attempt): CloseCause {
        var failures = 0
        while (true) {
            when (val result = attempt()) {
                is Attempt.Connected -> {
                    val connectedAt = now()
                    val cause = result.awaitClose()
                    if (now() - connectedAt >= stableAfterMs) failures = 0
                    if (cause.isTerminal) return cause
                }
                is Attempt.Failed -> if (result.cause.isTerminal) return result.cause
            }
            delay(policy.delayMs(failures))
            failures++
        }
    }

    companion object {
        const val STABLE_AFTER_MS: Long = 30_000
    }
}
