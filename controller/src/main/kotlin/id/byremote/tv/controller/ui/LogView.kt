package id.byremote.tv.controller.ui

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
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

    /** Terbaru di atas, dibatasi [MAX_VISIBLE] agar daftar tetap ringan; berkas dan ekspor tetap memuat semuanya. */
    fun visible(lines: List<String>, zone: ZoneId = ZoneId.systemDefault()): List<LogLineView> =
        lines.takeLast(MAX_VISIBLE).asReversed().map { parse(it, zone) }
}
