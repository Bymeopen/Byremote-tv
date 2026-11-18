package id.byremote.tv.controller.ui

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogCategory
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.LogStats
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Satu baris log siap tampil. [level] null untuk penanda sesi atau teks tak dikenal. */
data class LogLineView(val level: LogLevel?, val time: String?, val body: String)

object LogView {
    const val MAX_VISIBLE = 500
    private val fmt = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS")

    /** `<ms> <LEVEL> <event> k=v ...` → waktu terbaca + isi (`event k=v ...`). Baris lain ditampilkan apa adanya. */
    fun parse(line: String, zone: ZoneId = ZoneId.systemDefault()): LogLineView {
        val level = DiagLog.levelOf(line)
        val ms = line.substringBefore(' ').toLongOrNull()
        if (level == null || ms == null) return LogLineView(null, null, line)
        return LogLineView(level, fmt.format(Instant.ofEpochMilli(ms).atZone(zone)), line.split(' ', limit = 3).getOrElse(2) { "" })
    }

    /**
     * Saring baris log: level minimum, kategori ([LogCategory.ALL] = semua), dan kata kunci (tanpa membedakan huruf besar/kecil; kosong = semua).
     * Penanda sesi dan baris tak berformat dipertahankan hanya bila kata kunci kosong (tidak punya kategori).
     */
    fun filter(lines: List<String>, min: LogLevel = LogLevel.DEBUG, category: LogCategory = LogCategory.ALL, query: String = ""): List<String> {
        val q = query.trim()
        return lines.filter { line ->
            val level = DiagLog.levelOf(line)
            if (level == null) return@filter category == LogCategory.ALL && q.isEmpty()
            level >= min &&
                (category == LogCategory.ALL || LogStats.eventOf(line)?.let { LogCategory.of(it) } == category) &&
                (q.isEmpty() || line.contains(q, ignoreCase = true))
        }
    }

    /** Terbaru di atas, dibatasi [MAX_VISIBLE] agar daftar tetap ringan; berkas dan ekspor tetap memuat semuanya. */
    fun visible(lines: List<String>, zone: ZoneId = ZoneId.systemDefault()): List<LogLineView> =
        lines.takeLast(MAX_VISIBLE).asReversed().map { parse(it, zone) }
}
