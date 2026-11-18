package id.byremote.tv.controller

/**
 * Log diagnostik lokal (§15 PRD): ring buffer ≤ [maxBytes], tanpa jaringan. Redaksi dua lapis:
 * (1) field bernama sensitif diganti [REDACTED]; (2) IP/MAC dalam nilai apa pun disamarkan.
 * Kunci, token, kode pairing, teks ketikan, dan audio tidak boleh diteruskan sebagai nilai biasa; API ini memaksa penamaan field.
 */
class DiagLog(private val maxBytes: Int = DEFAULT_MAX_BYTES, private val clock: () -> Long = System::currentTimeMillis) {
    private val lines = ArrayDeque<String>()
    private var bytes = 0

    @Synchronized
    fun log(event: String, fields: Map<String, Any?> = emptyMap()) {
        val rendered = buildString {
            append(clock()).append(' ').append(if (EVENT_NAME.matches(event)) event else INVALID_EVENT)
            for ((k, v) in fields) {
                val name = k.filter { it.isLetterOrDigit() || it == '_' }.take(MAX_NAME_CHARS).ifEmpty { "_" }
                append(' ').append(name).append('=')
                append(if (isSensitiveName(k)) REDACTED else render(v))
            }
        }.take(MAX_LINE_CHARS)
        lines.addLast(rendered)
        bytes += rendered.toByteArray().size + 1
        while (bytes > maxBytes && lines.isNotEmpty()) bytes -= lines.removeFirst().toByteArray().size + 1
    }

    @Synchronized fun export(): String = lines.joinToString("\n")
    @Synchronized fun clear() { lines.clear(); bytes = 0 }
    @Synchronized fun sizeBytes(): Int = bytes

    companion object {
        const val DEFAULT_MAX_BYTES: Int = 5 * 1024 * 1024
        const val REDACTED = "[REDACTED]"
        private const val MAX_LINE_CHARS = 2_000
        private const val MAX_NAME_CHARS = 40
        private const val MAX_VALUE_CHARS = 80
        private const val INVALID_EVENT = "invalid_event"
        /** Nama peristiwa berupa pengenal tetap, bukan teks bebas (teks bebas bisa memuat data pengguna). */
        private val EVENT_NAME = Regex("^[a-z][a-z0-9_]{0,63}$")
        /** Token 6 karakter heksadesimal berdiri sendiri: bentuk kode pairing; disembunyikan pada nilai string. */
        private val PAIRING_LIKE = Regex("""\b[0-9A-Fa-f]{6}\b""")

        private val SENSITIVE_PARTS = listOf("key", "token", "code", "pin", "secret", "password", "text", "audio", "samples", "cert", "fingerprint", "pcm", "payload")
        private val IPV4 = Regex("""\b(\d{1,3}\.\d{1,3}\.\d{1,3})\.\d{1,3}\b""")
        private val MAC = Regex("""\b([0-9A-Fa-f]{2}[:-][0-9A-Fa-f]{2}[:-][0-9A-Fa-f]{2})([:-][0-9A-Fa-f]{2}){3}\b""")
        private val IPV6_FULL = Regex("""\b(?:[0-9A-Fa-f]{1,4}:){7}[0-9A-Fa-f]{1,4}\b""")
        private val IPV6_COMPRESSED = Regex("""(?<![0-9A-Za-z:])[0-9A-Fa-f:]*::[0-9A-Fa-f:]*(?![0-9A-Za-z:])""")
        private val LONG_HEX = Regex("""\b[0-9A-Fa-f]{32,}\b""")

        /** Angka, boolean, dan enum apa adanya; string disamarkan dan dipotong; objek lain hanya nama kelasnya (tidak pernah toString). */
        private fun render(v: Any?): String = when (v) {
            null -> "null"
            is Number, is Boolean, is Enum<*> -> v.toString()
            is String -> mask(v).replace(PAIRING_LIKE, REDACTED).take(MAX_VALUE_CHARS)
            else -> v::class.simpleName ?: "object"
        }

        fun isSensitiveName(name: String): Boolean = SENSITIVE_PARTS.any { name.lowercase().contains(it) }

        /** IPv4 → `192.168.1.x`; IPv6 → `ipv6:x`; MAC → tiga oktet pertama + `xx:xx:xx`; heksadesimal ≥32 karakter (sidik jari/kunci) disembunyikan. */
        fun mask(value: String): String = value
            .replace(MAC) { "${it.groupValues[1]}:xx:xx:xx" }
            .replace(IPV6_FULL, "ipv6:x")
            .replace(IPV6_COMPRESSED, "ipv6:x")
            .replace(IPV4) { "${it.groupValues[1]}.x" }
            .replace(LONG_HEX, REDACTED)
    }
}
