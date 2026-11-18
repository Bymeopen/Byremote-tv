package id.byremote.tv

import android.content.Context
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogFile
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Infrastruktur log yang sengaja ringan (tanpa Room/Keystore/Bluetooth) agar bisa dibuat sedini mungkin
 * (penangan crash) dan tetap aman dibuat saat proses sedang crash. Penulisan berkas di satu thread latar.
 */
class AppLog(context: Context, val file: LogFile = LogFile(File(context.applicationContext.filesDir, "logs"))) {
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "log-writer").apply { isDaemon = true } }

    /** Log lokal yang bertahan setelah proses mati. Sesi sebelumnya dimuat sebagai tugas pertama penulis, sebelum baris mana pun ditulis. */
    val log = DiagLog(sink = { line -> writer.execute { file.append(line) } }).also { l -> writer.execute { l.preload(file.readAll()) } }

    /** Menunggu antrean tulis kosong (maks 1 dtk), dipakai sebelum proses mati karena crash. */
    fun flush() { try { writer.submit {}.get(1, TimeUnit.SECONDS) } catch (_: Exception) { /* proses akan mati juga */ } }

    fun clear() { log.clear(); writer.execute { file.clear() } }
}
