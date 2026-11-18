package id.byremote.tv.controller

/**
 * Kategori log untuk menyaring ratusan baris. Kategori diturunkan dari AWALAN nama peristiwa (konvensi penamaan), bukan disimpan di baris,
 * sehingga format berkas log tidak berubah dan log lama tetap bisa disaring.
 */
enum class LogCategory {
    ALL, NETWORK, PAIRING, SESSION, HID, IR, ORCHESTRATOR, UI, SYSTEM;

    companion object {
        // Urutan penting: aturan pertama yang cocok menang (mis. "ir_" harus dicek sebelum awalan umum lain).
        private val RULES: List<Pair<Regex, LogCategory>> = listOf(
            Regex("^(net|nsd|discovery|tls|wifi)_") to NETWORK,
            Regex("^(pair|pairing)_") to PAIRING,
            Regex("^(atv|link|session|reconnect|tv|voice_session)_") to SESSION,
            Regex("^(hid|bt|bluetooth)_") to HID,
            Regex("^ir_") to IR,
            Regex("^(ctl|channel|fallback|no_channel|driver_exception|flags)_?") to ORCHESTRATOR,
            Regex("^(ui|screen|key|kb|tp|voice|shortcut|settings|health|log|permission|perm)_") to UI,
            Regex("^(app|sys|svc|fgs|activity|trim|strictmode|crash|uncaught|db|keystore|forget|tile|config)_?") to SYSTEM,
        )

        /** Kategori konkret (bukan [ALL]) untuk sebuah nama peristiwa; yang tak dikenal masuk [SYSTEM]. */
        fun of(event: String): LogCategory = RULES.firstOrNull { it.first.containsMatchIn(event) }?.second ?: SYSTEM
    }
}

/** Ringkasan latensi (ms) satu saluran. */
data class LatencyStats(val count: Int, val p50: Long, val p95: Long, val max: Long)

data class LogSummary(
    val total: Int,
    val byLevel: Map<LogLevel, Int>,
    val topEvents: List<Pair<String, Int>>,
    val latencyByChannel: Map<String, LatencyStats>,
)

/** Statistik turunan dari baris log (tanpa menyimpan apa pun tambahan), dipakai di header laporan agar masalah terbaca sekilas. */
object LogStats {
    private val MS = Regex(""" ms=(\d+)""")
    private val CHANNEL = Regex(""" channel=(\w+)""")

    fun summarize(lines: List<String>, topN: Int = 12): LogSummary {
        val byLevel = LogLevel.entries.associateWith { 0 }.toMutableMap()
        val events = HashMap<String, Int>()
        val latencies = HashMap<String, MutableList<Long>>()
        var total = 0
        for (line in lines) {
            val level = DiagLog.levelOf(line) ?: continue
            total++; byLevel[level] = (byLevel[level] ?: 0) + 1
            val event = eventOf(line) ?: continue
            events[event] = (events[event] ?: 0) + 1
            if (event == CMD_EVENT) {
                val ms = MS.find(line)?.groupValues?.get(1)?.toLongOrNull() ?: continue
                latencies.getOrPut(CHANNEL.find(line)?.groupValues?.get(1) ?: "?") { ArrayList() }.add(ms)
            }
        }
        val top = events.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(topN).map { it.key to it.value }
        val lat = latencies.mapValues { (_, v) -> v.sorted().let { LatencyStats(it.size, percentile(it, 50), percentile(it, 95), it.last()) } }.toSortedMap()
        return LogSummary(total, byLevel, top, lat)
    }

    /** Nama peristiwa pada baris `<ms> <LEVEL> <event> ...`; null bila bukan baris log. */
    fun eventOf(line: String): String? = if (DiagLog.levelOf(line) == null) null else line.split(' ', limit = 4).getOrNull(2)

    /** Peringkat terdekat (nearest-rank); daftar harus sudah terurut dan tidak kosong. */
    fun percentile(sorted: List<Long>, p: Int): Long = sorted[((p / 100.0) * sorted.size).let { kotlin.math.ceil(it).toInt() }.coerceIn(1, sorted.size) - 1]

    const val CMD_EVENT = "ctl_cmd"
}
