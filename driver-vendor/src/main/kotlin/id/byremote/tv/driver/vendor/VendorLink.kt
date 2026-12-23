package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.RemoteKey

/** Hasil membuka sambungan ke TV merek tertentu. */
sealed interface VendorOpen {
    /** [secret]: token/client-key yang harus disimpan dan dipakai pada sambungan berikutnya (null bila merek tidak memakainya). */
    data class Ready(val secret: String?, val fingerprint: String? = null) : VendorOpen
    /** TV menolak atau pengguna menolak/mengabaikan izin di layar TV. */
    data object Rejected : VendorOpen
    data class Failed(val reason: String) : VendorOpen
}

/** Satu sambungan kontrol ke TV non-Android: dibuka sekali, dipakai mengirim tombol, ditutup. Implementasi menolak dipakai ulang setelah ditutup. */
interface VendorLink : AutoCloseable {
    val brand: String
    val supportedKeys: Set<RemoteKey>
    suspend fun open(): VendorOpen
    /** true bila perintah terkirim ke soket (TV tidak membalas penerimaan tombol). */
    suspend fun press(key: RemoteKey): Boolean
    /** Menunggu sampai sambungan putus; kembali segera bila sudah tertutup. */
    suspend fun awaitClose()
}

/** JSON sangat kecil: hanya yang dibutuhkan protokol merek (membangun string aman dan membaca beberapa field bernama). Bukan parser umum. */
internal object MiniJson {
    const val MAX_JSON_CHARS = 64 * 1024

    fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when {
            c == '"' -> append("\\\""); c == '\\' -> append("\\\\"); c == '\n' -> append("\\n"); c == '\r' -> append("\\r"); c == '\t' -> append("\\t")
            c < ' ' -> append(String.format("\\u%04x", c.code)); else -> append(c)
        }
        append('"')
    }

    /** Nilai string/angka pertama dari field [name] di mana pun dalam [json] (cukup untuk field protokol yang unik). null bila tidak ada. */
    fun field(json: String, name: String): String? {
        if (json.length > MAX_JSON_CHARS) return null // pesan sebesar ini bukan balasan protokol; hindari kerja regex pada masukan dari TV
        // Kuantifier possessive: tanpa rekursi per karakter (StackOverflowError pada string panjang).
        val m = Regex("\"" + Regex.escape(name) + "\"\\s*:\\s*(?:\"([^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+)\"|(-?\\d+(?:\\.\\d+)?|true|false|null))").find(json) ?: return null
        val text = m.groups[1]?.value
        if (text != null) return unescape(text).takeIf { it.isNotEmpty() }
        return m.groupValues[2].takeIf { it.isNotEmpty() && it != "null" }
    }

    /** Membongkar escape JSON dalam satu lintasan (termasuk `\/` pada alamat soket, `\n`, `\uXXXX`); escape tak dikenal dibiarkan apa adanya. */
    private fun unescape(s: String): String = buildString(s.length) {
        var i = 0
        while (i < s.length) {
            val c = s[i++]
            if (c != '\\' || i >= s.length) { append(c); continue }
            when (val e = s[i++]) {
                '"', '\\', '/' -> append(e)
                'n' -> append('\n'); 'r' -> append('\r'); 't' -> append('\t'); 'b' -> append('\b'); 'f' -> append('\u000c')
                'u' -> {
                    val code = if (i + 4 <= s.length) s.substring(i, i + 4).toIntOrNull(16) else null
                    if (code != null) { append(code.toChar()); i += 4 } else append("\\u")
                }
                else -> append('\\').append(e)
            }
        }
    }
}
