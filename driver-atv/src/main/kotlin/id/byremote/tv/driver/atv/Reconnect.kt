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
class Reconnector(private val policy: BackoffPolicy = BackoffPolicy()) {
    suspend fun run(attempt: suspend () -> Attempt): CloseCause {
        var failures = 0
        while (true) {
            when (val result = attempt()) {
                is Attempt.Connected -> {
                    failures = 0
                    val cause = result.awaitClose()
                    if (cause.isTerminal) return cause
                }
                is Attempt.Failed -> if (result.cause.isTerminal) return result.cause
            }
            delay(policy.delayMs(failures))
            failures++
        }
    }
}
