package id.byremote.tv.ui.screens

/** Saringan baris logcat TV menurut topik. Pencocokan tanpa membedakan kapital pada tag/isi baris. */
object TvLogFilter {
    private val bluetooth = Regex("bluetooth|\\bbt[_a-z]|\\bhid\\b|hogp|gatt|a2dp|btif|bta_|bluedroid", RegexOption.IGNORE_CASE)
    private val remote = Regex("tvremote|atvremote|androidtv\\.remote|remoteservice|remote_service|polo|pairing|ime_|inputmethod", RegexOption.IGNORE_CASE)
    private val wifi = Regex("wifi|wlan|supplicant|dhcp|netd|connectivity|nsd|mdns|network", RegexOption.IGNORE_CASE)

    fun matches(f: AdbFilter, line: String) = when (f) { AdbFilter.ALL -> true; AdbFilter.BLUETOOTH -> bluetooth.containsMatchIn(line); AdbFilter.REMOTE -> remote.containsMatchIn(line); AdbFilter.WIFI -> wifi.containsMatchIn(line) }

    fun counts(lines: List<String>): Map<AdbFilter, Int> = AdbFilter.entries.associateWith { f -> if (f == AdbFilter.ALL) lines.size else lines.count { matches(f, it) } }

    fun apply(f: AdbFilter, lines: List<String>): List<String> = if (f == AdbFilter.ALL) lines else lines.filter { matches(f, it) }

    /** Alamat IPv4 dengan port opsional → (host, port); null bila tidak valid. Hanya IPv4 literal (tidak ada nama host) agar tidak menembak alamat sembarang. */
    fun parseHost(input: String): Pair<String, Int>? {
        val m = Regex("""^\s*(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})(?::(\d{1,5}))?\s*$""").matchEntire(input) ?: return null
        val octets = m.groupValues.subList(1, 5).map { it.toInt() }
        if (octets.any { it > 255 }) return null
        val port = m.groupValues[5].takeIf { it.isNotEmpty() }?.toInt() ?: 5555
        if (port !in 1..65535) return null
        return octets.joinToString(".") to port
    }
}
