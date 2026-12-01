package id.byremote.tv.controller.ui

/** Hasil satu percobaan sambung TCP ke TV. [error] = nama errno (ECONNREFUSED, EHOSTUNREACH, TIMEOUT, ...) bila gagal. */
data class ProbeSample(val ok: Boolean, val ms: Long, val error: String? = null)

enum class ConnVerdict { NO_DATA, HEALTHY, SLOW, INTERMITTENT, TV_SILENT, SERVICE_DOWN, TV_NOT_FOUND, DIFFERENT_SUBNET }

data class ConnDiag(val verdict: ConnVerdict, val ok: Int, val total: Int, val minMs: Long, val medianMs: Long, val maxMs: Long, val topError: String?)

/**
 * Menyimpulkan keadaan jalur HP ke TV dari beberapa percobaan sambung, apakah TV terlihat lewat mDNS, dan apakah satu subnet.
 * Aturan sengaja sederhana dan tidak mengklaim penyebab pasti: yang dilaporkan hanya apa yang bisa diukur dari HP.
 */
object ConnectionDiagnosis {
    const val SLOW_P90_MS = 150L
    const val SLOW_MAX_MS = 200L // di LAN normalnya beberapa ms; log nyata TV bermasalah: p90 218 ms

    fun analyze(samples: List<ProbeSample>, mdnsFound: Boolean?, sameSubnet: Boolean?): ConnDiag {
        if (samples.isEmpty()) return ConnDiag(ConnVerdict.NO_DATA, 0, 0, 0, 0, 0, null)
        val oks = samples.filter { it.ok }.map { it.ms }.sorted()
        val topError = samples.filter { !it.ok }.mapNotNull { it.error }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        val min = oks.firstOrNull() ?: 0L
        val median = if (oks.isEmpty()) 0L else oks[oks.size / 2]
        val max = oks.lastOrNull() ?: 0L
        val p90 = if (oks.isEmpty()) 0L else oks[((oks.size - 1) * 0.9).toInt()]
        val verdict = when {
            oks.isEmpty() && sameSubnet == false -> ConnVerdict.DIFFERENT_SUBNET
            oks.isEmpty() && topError == "ECONNREFUSED" -> ConnVerdict.SERVICE_DOWN
            oks.isEmpty() && mdnsFound == false -> ConnVerdict.TV_NOT_FOUND
            oks.isEmpty() -> ConnVerdict.TV_SILENT
            oks.size < samples.size -> ConnVerdict.INTERMITTENT
            p90 > SLOW_P90_MS || max > SLOW_MAX_MS -> ConnVerdict.SLOW
            else -> ConnVerdict.HEALTHY
        }
        return ConnDiag(verdict, oks.size, samples.size, min, median, max, topError)
    }
}
