package id.byremote.tv.controller

import java.io.File
import java.io.IOException

/**
 * Penyimpanan log lokal yang bertahan setelah proses mati: dua berkas bergilir (`diag.log` dan `diag.1.log`),
 * masing-masing ≤ [maxFileBytes]. Kegagalan I/O tidak pernah dilempar ke pemanggil (log bukan fitur kritis).
 */
open class LogFile(private val dir: File, private val maxFileBytes: Long = DEFAULT_FILE_BYTES) {
    private val current get() = File(dir, "diag.log")
    private val old get() = File(dir, "diag.1.log")

    @Synchronized
    open fun append(line: String): Boolean = try {
        dir.mkdirs()
        val size = line.toByteArray().size + 1
        if (current.length() + size > maxFileBytes) { old.delete(); current.renameTo(old) }
        current.appendText(line + "\n")
        true
    } catch (_: IOException) { false } catch (_: SecurityException) { false }

    /** Baris berurutan waktu (berkas lama dulu). */
    @Synchronized
    fun readAll(): List<String> = try {
        (if (old.exists()) old.readLines() else emptyList()) + (if (current.exists()) current.readLines() else emptyList())
    } catch (_: IOException) { emptyList() }

    @Synchronized
    fun clear() { try { current.delete(); old.delete() } catch (_: SecurityException) { /* tidak boleh menghapus: biarkan, log bukan fitur kritis */ } }

    companion object { const val DEFAULT_FILE_BYTES: Long = 1_000_000 }
}
