package id.byremote.tv.controller

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

/**
 * Log diagnostik lokal (§15 PRD): ring buffer ≤ [maxBytes], tanpa jaringan. Redaksi dua lapis:
 * (1) field bernama sensitif diganti [REDACTED]; (2) IP/MAC dalam nilai apa pun disamarkan.
 * Kunci, token, kode pairing, teks ketikan, dan audio tidak boleh diteruskan sebagai nilai biasa; API ini memaksa penamaan field.
 */
class DiagLog(
    private val maxBytes: Int = DEFAULT_MAX_BYTES,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Dipanggil untuk setiap baris yang direkam (mis. penulis berkas). Harus cepat dan tidak melempar; kegagalannya diabaikan. */
    private val sink: ((String) -> Unit)? = null,
) {
    private class Entry(val level: LogLevel, val text: String)
    private val lines = ArrayDeque<Entry>()
    private var previous: List<String> = emptyList()
    private var bytes = 0

    /** Peristiwa di bawah level ini tidak direkam (DEBUG hanya bila log rinci dinyalakan). */
    @Volatile var minLevel: LogLevel = LogLevel.INFO

    @Synchronized
    fun log(event: String, fields: Map<String, Any?> = emptyMap(), level: LogLevel = LogLevel.INFO) {
        if (level < minLevel) return
        val rendered = buildString {
            append(clock()).append(' ').append(level.name).append(' ').append(if (EVENT_NAME.matches(event)) event else INVALID_EVENT)
            for ((k, v) in fields) {
                val name = k.filter { it.isLetterOrDigit() || it == '_' }.take(MAX_NAME_CHARS).ifEmpty { "_" }
                append(' ').append(name).append('=')
                append(if (isSensitiveName(k)) REDACTED else render(v))
            }
        }.take(MAX_LINE_CHARS)
        lines.addLast(Entry(level, rendered))
        bytes += rendered.toByteArray().size + 1
        while (bytes > maxBytes && lines.isNotEmpty()) bytes -= lines.removeFirst().text.toByteArray().size + 1
        sink?.let { try { it(rendered) } catch (_: Exception) { /* log tidak boleh menjatuhkan aplikasi */ } }
    }

    /** Memuat baris dari sesi sebelumnya (hasil baca berkas). Baris tak berbentuk log dibuang. */
    @Synchronized fun preload(old: List<String>) { previous = old.filter { levelOf(it) != null }.takeLast(MAX_PREVIOUS_LINES) }

    /** Baris log (sesi sebelumnya + penanda + sesi ini) pada level ≥ [min], berurutan waktu. */
    @Synchronized fun lines(min: LogLevel = LogLevel.DEBUG): List<String> {
        val prev = previous.filter { (levelOf(it) ?: LogLevel.DEBUG) >= min }
        val cur = lines.filter { it.level >= min }.map { it.text }
        return if (prev.isEmpty()) cur else prev + PREVIOUS_SESSION_MARKER + cur
    }

    fun export(min: LogLevel = LogLevel.DEBUG): String = lines(min).joinToString("\n")
    @Synchronized fun clear() { lines.clear(); previous = emptyList(); bytes = 0 }
    @Synchronized fun sizeBytes(): Int = bytes

    companion object {
        const val DEFAULT_MAX_BYTES: Int = 5 * 1024 * 1024
        const val REDACTED = "[REDACTED]"
        const val PREVIOUS_SESSION_MARKER = "--- akhir sesi sebelumnya ---"
        private const val MAX_PREVIOUS_LINES = 5_000
        private const val MAX_LINE_CHARS = 2_000
        private const val MAX_NAME_CHARS = 40
        private const val MAX_VALUE_CHARS = 80
        private const val INVALID_EVENT = "invalid_event"
        /** Nama peristiwa berupa pengenal tetap, bukan teks bebas (teks bebas bisa memuat data pengguna). */
        private val EVENT_NAME = Regex("^[a-z][a-z0-9_]{0,63}$")
        /** Token 6 karakter heksadesimal berdiri sendiri (dipisah tanda baca/spasi/garis bawah, bukan huruf-angka): bentuk kode pairing; disembunyikan pada nilai string. Pola alamat/hex panjang sengaja tanpa batas kiri agar tidak lolos saat menempel pada huruf. */
        private val PAIRING_LIKE = Regex("""(?<![0-9A-Za-z])[0-9A-Fa-f]{6}(?![0-9A-Za-z])""")

        private val SENSITIVE_PARTS = listOf("key", "token", "code", "pin", "secret", "password", "text", "audio", "samples", "cert", "fingerprint", "pcm", "payload")
        private val IPV4 = Regex("""(?<!\d)(\d{1,3}\.\d{1,3}\.\d{1,3})\.\d{1,3}(?!\d)""")
        /** 4-6 oktet berurutan (bentuk sebagian seperti "..:7B:0A:11:22" juga tertangkap); IPv6 disamarkan lebih dulu (lihat [mask]) sehingga tidak terpotong. */
        private val MAC = Regex("""(?<![0-9A-Fa-f-])[0-9A-Fa-f]{2}(?:[:-][0-9A-Fa-f]{2}){3,5}(?![0-9A-Fa-f:-])""")
        private val IPV6_FULL = Regex("""(?:[0-9A-Fa-f]{1,4}:){7}[0-9A-Fa-f]{1,4}""")
        private val IPV6_COMPRESSED = Regex("""(?<!:)[0-9A-Fa-f:]*::[0-9A-Fa-f:]*(?![0-9A-Za-z:])""")
        private val LONG_HEX = Regex("""[0-9A-Fa-f]{32,}""")

        /** Angka, boolean, dan enum apa adanya; string disamarkan dan dipotong; objek lain hanya nama kelasnya (tidak pernah toString). */
        private fun render(v: Any?): String = when (v) {
            null -> "null"
            is Number, is Boolean, is Enum<*> -> v.toString()
            is String -> mask(v).replace(PAIRING_LIKE, REDACTED).map { if (it.isISOControl()) ' ' else it }.joinToString("").take(MAX_VALUE_CHARS)
            else -> v::class.simpleName ?: "object"
        }

        /** Level pada baris berformat `<ms> <LEVEL> <event> ...`; null bila bukan baris log. */
        fun levelOf(line: String): LogLevel? = line.split(' ', limit = 3).getOrNull(1)?.let { n -> LogLevel.entries.firstOrNull { it.name == n } }

        fun isSensitiveName(name: String): Boolean = SENSITIVE_PARTS.any { name.lowercase().contains(it) }

        /**
         * SATU-SATUNYA gaya penyamaran alamat Bluetooth/MAC: hanya OUI (3 oktet pertama) yang tersisa, mis. `AA:BB:CC:xx:xx:xx`.
         * Dipilih OUI (bukan oktet terakhir) karena oktet terakhir adalah bagian paling unik per perangkat; OUI hanya menunjukkan pabrikan.
         * Bentuk sebagian (4-5 oktet) disamarkan penuh menjadi `xx:xx:xx` agar tidak ada oktet unik yang lolos. Keluaran selalu berpemisah titik dua.
         */
        fun maskAddress(value: String): String = mask(value)

        private fun maskMac(m: String): String {
            val octets = m.split(':', '-')
            return if (octets.size == 6) octets.take(3).joinToString(":") + ":xx:xx:xx" else "xx:xx:xx"
        }

        /** IPv4 → `192.168.1.x`; IPv6 → `ipv6:x`; MAC → tiga oktet pertama + `xx:xx:xx` (4-5 oktet: `xx:xx:xx`); heksadesimal ≥32 karakter (sidik jari/kunci) disembunyikan. */
        fun mask(value: String): String = value
            .replace(IPV6_FULL, "ipv6:x")
            .replace(IPV6_COMPRESSED, "ipv6:x")
            .replace(MAC) { maskMac(it.value) }
            .replace(IPV4) { "${it.groupValues[1]}.x" }
            .replace(LONG_HEX, REDACTED)
    }
}
