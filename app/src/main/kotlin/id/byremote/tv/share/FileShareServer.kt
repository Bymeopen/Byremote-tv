package id.byremote.tv.share

import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom
import kotlin.concurrent.thread

/** Berkas yang disajikan: [open] dipanggil per permintaan (mendukung Range, jadi pemutar TV bisa melompat). */
class SharedFile(val name: String, val mime: String, val length: Long, val open: () -> InputStream)

/**
 * Server HTTP/1.1 minimal untuk SATU berkas, supaya TV bisa membuka tautan `http://IP-HP:port/token/nama`.
 * Keamanan: token acak 128-bit di jalur URL, hanya GET/HEAD, hanya satu berkas, hanya klien yang lolos [allowPeer] (mis. IP TV),
 * berhenti otomatis setelah [idleMs] tanpa permintaan. Ini BUKAN server umum: tidak ada daftar direktori atau jalur lain.
 */
class FileShareServer(
    private val file: SharedFile,
    private val allowPeer: (InetAddress) -> Boolean = { true },
    private val idleMs: Long = 10 * 60_000L,
    private val onEvent: (String, Map<String, Any?>) -> Unit = { _, _ -> },
) {
    private val token = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    private var server: ServerSocket? = null
    @Volatile private var lastActivity = System.currentTimeMillis()
    @Volatile private var running = false

    val port: Int get() = server?.localPort ?: -1
    val path: String get() = "/$token/${encode(file.name)}"

    fun urlFor(hostIp: String): String = "http://$hostIp:$port$path"

    fun start(): Int {
        val s = ServerSocket(0, 4)
        s.soTimeout = ACCEPT_POLL_MS
        server = s; running = true; lastActivity = System.currentTimeMillis()
        thread(isDaemon = true, name = "file-share") {
            try {
                while (running) {
                    if (System.currentTimeMillis() - lastActivity > idleMs) { onEvent("share_idle_stop", emptyMap()); break }
                    val c = try { s.accept() } catch (_: SocketTimeoutException) { continue }
                    lastActivity = System.currentTimeMillis()
                    thread(isDaemon = true, name = "file-share-conn") { runCatching { handle(c) } }
                }
            } catch (_: java.io.IOException) { /* ditutup lewat stop() */ } finally { stop() }
        }
        return s.localPort
    }

    fun stop() { running = false; runCatching { server?.close() }; server = null }

    private fun handle(c: Socket) = c.use { sock ->
        sock.soTimeout = 15_000
        if (!allowPeer(sock.inetAddress)) { onEvent("share_peer_rejected", emptyMap()); return }
        val input = sock.getInputStream().bufferedReader(Charsets.ISO_8859_1)
        val request = readLimitedLine(input) ?: return
        var range: String? = null
        var headers = 0
        while (true) {
            val l = readLimitedLine(input) ?: return // putus atau baris terlalu panjang
            if (l.isEmpty()) break
            if (++headers > MAX_HEADERS) return
            if (l.startsWith("Range:", ignoreCase = true)) range = l.substringAfter(':').trim()
        }
        val parts = request.split(' ')
        val out = sock.getOutputStream()
        if (parts.size < 2 || (parts[0] != "GET" && parts[0] != "HEAD")) { reply(out, 405, "Method Not Allowed"); return }
        if (parts[1].substringBefore('?') != path) { reply(out, 404, "Not Found"); return }
        val (start, end) = parseRange(range, file.length) ?: run { reply(out, 416, "Range Not Satisfiable", extra = "Content-Range: bytes */${file.length}\r\n"); return }
        val partial = range != null
        val len = end - start + 1
        val head = StringBuilder().append(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
            .append("Content-Type: ${file.mime}\r\nContent-Length: $len\r\nAccept-Ranges: bytes\r\nConnection: close\r\n")
            .append("Content-Disposition: inline; filename=\"${file.name.replace("\"", "")}\"\r\n")
        if (partial) head.append("Content-Range: bytes $start-$end/${file.length}\r\n")
        head.append("\r\n")
        out.write(head.toString().toByteArray(Charsets.ISO_8859_1))
        if (parts[0] == "GET" && len > 0) file.open().use { copyRange(it, out, start, len) { lastActivity = System.currentTimeMillis() } } // unduhan yang masih berjalan bukan "diam"
        out.flush()
        lastActivity = System.currentTimeMillis()
        onEvent("share_served", mapOf("bytes" to len, "partial" to partial))
    }

    /** Satu baris paling panjang [MAX_LINE_CHARS]; null bila aliran habis lebih dulu atau batas terlampaui. */
    private fun readLimitedLine(input: java.io.Reader): String? {
        val line = StringBuilder()
        while (line.length <= MAX_LINE_CHARS) {
            val ch = input.read()
            if (ch < 0) return null
            if (ch == '\n'.code) return line.toString().removeSuffix("\r")
            line.append(ch.toChar())
        }
        return null
    }

    private fun reply(out: OutputStream, code: Int, text: String, extra: String = "") {
        out.write("HTTP/1.1 $code $text\r\nContent-Length: 0\r\nConnection: close\r\n$extra\r\n".toByteArray(Charsets.ISO_8859_1)); out.flush()
    }

    companion object {
        private const val ACCEPT_POLL_MS = 1_000
        private const val MAX_LINE_CHARS = 8 * 1024
        private const val MAX_HEADERS = 100

        /** `bytes=a-b`, `bytes=a-`, `bytes=-n`; null bila tak terpenuhi. Tanpa header = seluruh berkas. */
        fun parseRange(header: String?, length: Long): Pair<Long, Long>? {
            if (header == null) return 0L to (length - 1).coerceAtLeast(0)
            val m = Regex("""bytes=(\d*)-(\d*)""").matchEntire(header) ?: return null
            val a = m.groupValues[1]; val b = m.groupValues[2]
            if (a.isEmpty() && b.isEmpty()) return null
            val start: Long; val end: Long
            if (a.isEmpty()) { val n = b.toLong(); if (n == 0L) return null; start = (length - n).coerceAtLeast(0); end = length - 1 }
            else { start = a.toLong(); end = if (b.isEmpty()) length - 1 else minOf(b.toLong(), length - 1) }
            if (length == 0L || start > end || start >= length) return null
            return start to end
        }

        private fun copyRange(src: InputStream, out: OutputStream, start: Long, count: Long, onChunk: () -> Unit) {
            var skip = start
            while (skip > 0) { val s = src.skip(skip); if (s <= 0) break; skip -= s }
            val buf = ByteArray(32 * 1024); var left = count
            while (left > 0) { val n = src.read(buf, 0, minOf(buf.size.toLong(), left).toInt()); if (n < 0) break; out.write(buf, 0, n); left -= n; onChunk() }
        }

        fun encode(name: String): String = java.net.URLEncoder.encode(name, "UTF-8").replace("+", "%20")
    }
}
