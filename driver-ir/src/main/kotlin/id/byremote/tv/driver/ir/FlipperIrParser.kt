package id.byremote.tv.driver.ir

data class ParseIssue(val line: Int, val message: String)

class ParseResult(val signals: List<IrSignal>, val issues: List<ParseIssue>) {
    val isFileValid: Boolean get() = issues.none { it.line == 0 }
}

/**
 * Parser berkas Flipper `.ir` (teks: `Filetype`, `Version`, lalu blok `name/type/...` dipisah `#`).
 * Blok rusak dilewati dan dilaporkan di [ParseResult.issues]; blok lain tetap dipakai.
 */
object FlipperIrParser {
    private const val FILETYPE = "IR signals file"
    private const val SUPPORTED_VERSION = "1"
    private const val ADDRESS_BYTES = 4
    private const val MAX_RAW_SAMPLES = 4_096

    fun parse(text: String): ParseResult {
        val issues = ArrayList<ParseIssue>()
        // BOM UTF-8 di awal berkas membuat kunci "Filetype" tidak dikenali; komentar sebelum header diabaikan.
        val lines = text.removePrefix("\uFEFF").lineSequence().map { it.trimEnd('\r') }.toList()
        val header = lines.takeWhile { !it.trim().startsWith("name:") }
            .filter { !it.trim().startsWith("#") }.mapNotNull { splitKeyValue(it) }.toMap()
        if (header["Filetype"] != FILETYPE) issues += ParseIssue(0, "Bukan berkas Flipper IR (Filetype tidak sesuai)")
        if (header["Version"] != SUPPORTED_VERSION) issues += ParseIssue(0, "Versi berkas tidak didukung: ${header["Version"] ?: "tidak ada"}")
        if (issues.isNotEmpty()) return ParseResult(emptyList(), issues)

        val signals = ArrayList<IrSignal>()
        var block = LinkedHashMap<String, String>()
        var blockStart = 0
        fun flush() {
            if (block.isNotEmpty()) toSignal(block, blockStart, issues)?.let(signals::add)
            block = LinkedHashMap()
        }
        lines.forEachIndexed { idx, raw ->
            val line = raw.trim()
            when {
                line.startsWith("#") -> flush()
                line.isEmpty() -> Unit
                else -> splitKeyValue(line)?.let { (k, v) ->
                    if (k == "name" && block.isNotEmpty()) flush()
                    if (block.isEmpty()) blockStart = idx + 1
                    if (k != "Filetype" && k != "Version") block[k] = v
                }
            }
        }
        flush()
        return ParseResult(signals, issues)
    }

    private fun splitKeyValue(line: String): Pair<String, String>? {
        val i = line.indexOf(':')
        return if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
    }

    private fun toSignal(f: Map<String, String>, line: Int, issues: MutableList<ParseIssue>): IrSignal? {
        val name = f["name"]
        if (name.isNullOrBlank()) { issues += ParseIssue(line, "Blok tanpa name"); return null }
        return when (f["type"]) {
            "parsed" -> {
                val protocol = f["protocol"]
                val address = f["address"]?.let(::hexBytesLe)
                val command = f["command"]?.let(::hexBytesLe)
                if (protocol.isNullOrBlank() || address == null || command == null) {
                    issues += ParseIssue(line, "Sinyal '$name': protocol/address/command tidak valid"); null
                } else IrSignal.Parsed(name, protocol, address, command)
            }
            "raw" -> {
                val freq = f["frequency"]?.toIntOrNull()
                val duty = f["duty_cycle"]?.toDoubleOrNull()
                val data = f["data"]?.split(' ')?.filter { it.isNotEmpty() }?.map { it.toIntOrNull() }
                when {
                    freq == null || freq <= 0 || duty == null || duty <= 0.0 || duty >= 1.0 ->
                        { issues += ParseIssue(line, "Sinyal '$name': frequency/duty_cycle tidak valid"); null }
                    data.isNullOrEmpty() || data.any { it == null || it <= 0 } || data.size > MAX_RAW_SAMPLES ->
                        { issues += ParseIssue(line, "Sinyal '$name': data raw kosong, tidak positif, atau terlalu panjang"); null }
                    else -> IrSignal.Raw(name, freq, duty, data.filterNotNull().toIntArray())
                }
            }
            else -> { issues += ParseIssue(line, "Sinyal '$name': type '${f["type"]}' tidak dikenal"); null }
        }
    }

    private fun isHexDigit(c: Char) = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

    /** "07 00 00 00" → 7 (little-endian). Null bila bukan tepat 4 byte hex. */
    private fun hexBytesLe(s: String): Long? {
        val parts = s.split(' ').filter { it.isNotEmpty() }
        if (parts.size != ADDRESS_BYTES || parts.any { it.length != 2 || !it.all(::isHexDigit) }) return null
        var value = 0L
        for ((i, p) in parts.withIndex()) {
            val b = p.toIntOrNull(16) ?: return null
            value = value or (b.toLong() shl (8 * i))
        }
        return value
    }
}
