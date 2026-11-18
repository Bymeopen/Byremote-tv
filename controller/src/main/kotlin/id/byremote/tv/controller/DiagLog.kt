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
            append(clock()).append(' ').append(mask(event))
            for ((k, v) in fields) {
                append(' ').append(k).append('=')
                append(if (isSensitiveName(k)) REDACTED else mask(v.toString()))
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

        private val SENSITIVE_PARTS = listOf("key", "token", "code", "pin", "secret", "password", "text", "audio", "samples", "cert", "fingerprint", "pcm", "payload")
        private val IPV4 = Regex("""\b(\d{1,3}\.\d{1,3}\.\d{1,3})\.\d{1,3}\b""")
        private val MAC = Regex("""\b([0-9A-Fa-f]{2}[:-][0-9A-Fa-f]{2}[:-][0-9A-Fa-f]{2})([:-][0-9A-Fa-f]{2}){3}\b""")
        private val IPV6_FULL = Regex("""\b(?:[0-9A-Fa-f]{1,4}:){7}[0-9A-Fa-f]{1,4}\b""")
        private val IPV6_COMPRESSED = Regex("""(?<![0-9A-Za-z:])[0-9A-Fa-f:]*::[0-9A-Fa-f:]*(?![0-9A-Za-z:])""")
        private val LONG_HEX = Regex("""\b[0-9A-Fa-f]{32,}\b""")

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
