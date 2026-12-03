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
}
