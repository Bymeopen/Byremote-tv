package id.byremote.hidprobe

import java.io.File

/** Log di memori: terbaru di depan, dibatasi [maxLines] baris. Aman dipakai dari beberapa thread (callback Bluetooth datang dari thread binder). */
class LogStore(private val maxLines: Int = 20_000) {
    private val lines = ArrayDeque<String>()

    @Synchronized fun add(line: String) { lines.addFirst(line); while (lines.size > maxLines) lines.removeLast() }
    @Synchronized fun snapshot(): List<String> = lines.toList()
    @Synchronized fun clear() = lines.clear()
    @Synchronized fun size(): Int = lines.size
    /** Teks lengkap berurutan dari yang tertua ke yang terbaru (untuk disalin atau dibagikan). */
    @Synchronized fun text(): String = lines.reversed().joinToString("\n")
}

/** Log di berkas: ditambah baris demi baris; bila melewati [maxBytes] berkas dipindah ke `.1` (yang lama dibuang). Tidak pernah melempar ke pemanggil. */
class LogFile(val file: File, private val maxBytes: Long = 2_000_000L) {
    @Synchronized fun append(line: String) {
        try {
            file.parentFile?.mkdirs()
            if (file.length() > maxBytes) { val old = File(file.path + ".1"); old.delete(); file.renameTo(old) }
            file.appendText(line + "\n")
        } catch (e: java.io.IOException) {
            failures++ // disk penuh atau berkas terkunci: log di memori tetap jalan
        }
    }

    @Volatile var failures = 0
        private set

    @Synchronized fun clear() { file.delete(); File(file.path + ".1").delete() }
    fun sizeBytes(): Long = file.length()

    /** Seluruh isi berkas, tertua di atas (termasuk bagian hasil rotasi). */
    @Synchronized fun readAll(): String {
        val old = File(file.path + ".1")
        return (if (old.exists()) old.readText() else "") + (if (file.exists()) file.readText() else "")
    }
}

/** Penulis log berkas di satu thread latar. */
class LogWriter(private val file: LogFile) {
    // Callback Bluetooth yang terlambat bisa mencatat setelah [close]: barisnya dibuang (DiscardPolicy), bukan melempar RejectedExecutionException.
    private val executor = java.util.concurrent.ThreadPoolExecutor(
        1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS, java.util.concurrent.LinkedBlockingQueue<Runnable>(),
        { r -> Thread(r, "hidprobe-log-writer").apply { isDaemon = true } }, java.util.concurrent.ThreadPoolExecutor.DiscardPolicy(),
    )
    fun append(line: String) = executor.execute { file.append(line) }
    fun clear() = executor.execute { file.clear() }
    fun close() = executor.shutdown()
}

/** SimpleDateFormat tidak aman untuk banyak thread. */
class LogClock {
    private val format = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US)
    @Synchronized fun format(epochMs: Long): String = format.format(java.util.Date(epochMs))
}
