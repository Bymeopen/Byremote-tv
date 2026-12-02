package id.byremote.tv.driver.vendor

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Klien WebSocket (RFC 6455) minimal, ditulis sendiri supaya tidak menambah dependensi (Samsung dan LG memakai WebSocket lokal).
 * Mendukung pesan teks/biner, pecahan (fragmentation), ping/pong otomatis, dan penutupan. Dipakai hanya ke alamat LAN.
 *
 * TLS: TV memakai sertifikat self-signed (Samsung 8002, LG 3001), jadi tidak ada rantai yang bisa diverifikasi. Sebagai gantinya sidik jari SHA-256
 * sertifikat daun dipin: sambungan pertama (pairing) mencatatnya lewat [onPeerFingerprint], sambungan berikutnya wajib sama ([pinSha256]).
 */
class MiniWebSocket private constructor(private val socket: Socket, private val input: DataInputStream, private val output: OutputStream) : AutoCloseable {
    private val random = SecureRandom()
    private val writeLock = Any()
    @Volatile private var closed = false

    /** Menunggu pesan teks berikutnya. null = server menutup koneksi. Ping dibalas otomatis. Pesan biner diabaikan. */
    fun readText(): String? {
        val buffer = ByteArrayOutputStream()
        var opcode = -1
        while (true) {
            val b0: Int
            try { b0 = input.readUnsignedByte() } catch (e: EOFException) { return null }
            val fin = b0 and 0x80 != 0
            val op = b0 and 0x0F
            val b1 = input.readUnsignedByte()
            val masked = b1 and 0x80 != 0
            var len = (b1 and 0x7F).toLong()
            if (len == 126L) len = input.readUnsignedShort().toLong() else if (len == 127L) len = input.readLong()
            if (len < 0 || len > MAX_MESSAGE_BYTES) throw IOException("Bingkai WebSocket terlalu besar: $len")
            val mask = if (masked) ByteArray(4).also { input.readFully(it) } else null
            val payload = ByteArray(len.toInt()).also { input.readFully(it) }
            if (mask != null) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            when (op) {
                OP_PING -> sendFrame(OP_PONG, payload)
                OP_PONG -> Unit
                OP_CLOSE -> { try { sendFrame(OP_CLOSE, payload) } catch (_: IOException) { /* soket sudah rusak atau tertutup; tidak ada yang bisa dipulihkan */ }; closed = true; return null }
                OP_TEXT, OP_BINARY, OP_CONTINUATION -> {
                    if (op != OP_CONTINUATION) { opcode = op; buffer.reset() }
                    if (buffer.size() + payload.size > MAX_MESSAGE_BYTES) throw IOException("Pesan WebSocket terlalu besar")
                    buffer.write(payload)
                    if (fin) { if (opcode == OP_TEXT) return buffer.toString(Charsets.UTF_8.name()); buffer.reset(); opcode = -1 }
                }
                else -> throw IOException("Opcode WebSocket tidak dikenal: $op")
            }
        }
    }

    /** Mengubah batas waktu baca (0 = tanpa batas), mis. setelah handshake izin selesai. */
    fun socketTimeout(ms: Int) { socket.soTimeout = ms }

    fun sendText(text: String) = sendFrame(OP_TEXT, text.toByteArray(Charsets.UTF_8))

    private fun sendFrame(opcode: Int, payload: ByteArray) {
        if (closed && opcode != OP_CLOSE) throw IOException("WebSocket sudah ditutup")
        val header = ByteArrayOutputStream()
        header.write(0x80 or opcode)
        when {
            payload.size < 126 -> header.write(0x80 or payload.size)
            payload.size <= 0xFFFF -> { header.write(0x80 or 126); header.write(payload.size ushr 8); header.write(payload.size and 0xFF) }
            else -> { header.write(0x80 or 127); for (i in 7 downTo 0) header.write(((payload.size.toLong() ushr (8 * i)) and 0xFF).toInt()) }
        }
        val mask = ByteArray(4).also { random.nextBytes(it) }
        header.write(mask)
        val masked = ByteArray(payload.size) { (payload[it].toInt() xor mask[it % 4].toInt()).toByte() }
        synchronized(writeLock) { output.write(header.toByteArray()); output.write(masked); output.flush() }
    }

    /** Menutup soket langsung (tanpa menulis frame CLOSE): peer yang berhenti membaca tidak boleh menahan penutupan lewat kunci tulis. */
    override fun close() {
        closed = true
        try { socket.close() } catch (_: IOException) { /* soket sudah rusak atau tertutup; tidak ada yang bisa dipulihkan */ }
    }

    companion object {
        const val MAX_MESSAGE_BYTES = 1L shl 20
        private const val MAX_HEADERS = 64
        private const val OP_CONTINUATION = 0x0
        private const val OP_TEXT = 0x1
        private const val OP_BINARY = 0x2
        private const val OP_CLOSE = 0x8
        private const val OP_PING = 0x9
        private const val OP_PONG = 0xA
        private const val HANDSHAKE_DEADLINE_MS = 12_000L
        private val watchdog: java.util.concurrent.ScheduledExecutorService = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "ws-watchdog").apply { isDaemon = true } }

        private const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

        /** Membuka koneksi dan menyelesaikan handshake. @throws IOException bila gagal; soket ditutup. */
        fun connect(host: String, port: Int, path: String, tls: Boolean, pinSha256: String? = null, onPeerFingerprint: ((String) -> Unit)? = null, connectTimeoutMs: Int = 3_000, readTimeoutMs: Int = 0,
                    extraHeaders: Map<String, String> = emptyMap(), prepareSocket: ((Socket) -> Unit)? = null, totalDeadlineMs: Long = HANDSHAKE_DEADLINE_MS): MiniWebSocket {
            val raw = Socket()
            // Batas TOTAL handshake (TCP+TLS+header): soTimeout hanya per read, jadi host yang mengirim 1 byte per detik bisa menahan tanpa batas.
            val guard = watchdog.schedule({ try { raw.close() } catch (_: IOException) { /* soket sudah tertutup; yang dibutuhkan hanya membuat read yang menggantung gagal */ } }, totalDeadlineMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            try {
                prepareSocket?.invoke(raw)
                raw.connect(InetSocketAddress(host, port), connectTimeoutMs)
                raw.soTimeout = connectTimeoutMs
                val socket: Socket = if (tls) {
                    val ctx = SSLContext.getInstance("TLS")
                    ctx.init(null, arrayOf<TrustManager>(PinTrust(pinSha256, onPeerFingerprint)), SecureRandom())
                    ctx.socketFactory.createSocket(raw, host, port, true).also { (it as javax.net.ssl.SSLSocket).startHandshake() }
                } else raw
                val keyBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
                val key = Base64.getEncoder().encodeToString(keyBytes)
                val request = buildString {
                    append("GET $path HTTP/1.1\r\nHost: $host:$port\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\n")
                    for ((k, v) in extraHeaders) append("$k: $v\r\n")
                    append("\r\n")
                }
                socket.getOutputStream().apply { write(request.toByteArray(Charsets.US_ASCII)); flush() }
                val ins = DataInputStream(socket.getInputStream())
                val status = readLine(ins)
                if (!status.startsWith("HTTP/1.1 101")) throw IOException("Handshake WebSocket ditolak: ${status.take(60)}")
                var accept: String? = null
                var headers = 0
                while (true) {
                    val l = readLine(ins); if (l.isEmpty()) break
                    if (++headers > MAX_HEADERS) throw IOException("Terlalu banyak header handshake")
                    if (l.startsWith("Sec-WebSocket-Accept:", ignoreCase = true)) accept = l.substringAfter(':').trim()
                }
                val expected = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + GUID).toByteArray(Charsets.US_ASCII)))
                if (accept != expected) throw IOException("Sec-WebSocket-Accept tidak cocok")
                if (!guard.cancel(false)) throw IOException("Handshake melewati batas waktu total")
                socket.soTimeout = readTimeoutMs
                return MiniWebSocket(socket, ins, socket.getOutputStream())
            } catch (e: Throwable) {
                guard.cancel(false)
                try { raw.close() } catch (_: IOException) { /* soket sudah rusak atau tertutup; tidak ada yang bisa dipulihkan */ }
                throw e
            }
        }

        private fun readLine(ins: InputStream): String {
            val sb = StringBuilder()
            while (true) {
                val c = ins.read()
                if (c < 0) throw EOFException("Koneksi ditutup saat handshake")
                if (c == '\n'.code) return sb.toString().trimEnd('\r')
                if (sb.length > 8192) throw IOException("Header handshake terlalu panjang")
                sb.append(c.toChar())
            }
        }

        /** Menerima sertifikat daun hanya bila sidik jarinya sama dengan [pin] (bila ada); sidik jari yang terlihat dilaporkan ke [onSeen]. */
        private class PinTrust(private val pin: String?, private val onSeen: ((String) -> Unit)?) : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = throw java.security.cert.CertificateException("klien tidak didukung")
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw java.security.cert.CertificateException("TV tidak mengirim sertifikat")
                val fp = MessageDigest.getInstance("SHA-256").digest(leaf.encoded).joinToString("") { "%02x".format(it) }
                if (pin != null && !pin.equals(fp, ignoreCase = true)) throw java.security.cert.CertificateException("Sertifikat TV berubah")
                onSeen?.invoke(fp)
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
    }
}
