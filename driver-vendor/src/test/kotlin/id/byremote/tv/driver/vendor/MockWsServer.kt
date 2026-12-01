package id.byremote.tv.driver.vendor

import java.io.DataInputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import kotlin.concurrent.thread

/** Server WebSocket tiruan untuk tes: handshake sah, membaca bingkai klien (bertopeng), dan bisa menjalankan skenario. */
class MockWsServer(private val ssl: javax.net.ssl.SSLContext? = null, private val script: (Conn) -> Unit) : AutoCloseable {
    private val server: ServerSocket = ssl?.serverSocketFactory?.createServerSocket(0) ?: ServerSocket(0)
    val port get() = server.localPort
    val requests = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val worker = thread(isDaemon = true) {
        try { while (true) { val s = server.accept(); thread(isDaemon = true) { handle(s) } } } catch (_: Exception) { }
    }

    class Conn(val socket: Socket, val input: DataInputStream, val out: OutputStream) {
        fun readClientText(): String? {
            val b0 = input.read(); if (b0 < 0) return null
            val op = b0 and 0x0F
            val b1 = input.readUnsignedByte()
            var len = (b1 and 0x7F).toLong()
            if (len == 126L) len = input.readUnsignedShort().toLong() else if (len == 127L) len = input.readLong()
            val mask = ByteArray(4).also { input.readFully(it) }
            val p = ByteArray(len.toInt()).also { input.readFully(it) }
            for (i in p.indices) p[i] = (p[i].toInt() xor mask[i % 4].toInt()).toByte()
            return if (op == 1) String(p, Charsets.UTF_8) else if (op == 8) null else ""
        }
        fun sendFrame(op: Int, payload: ByteArray, fin: Boolean = true) {
            val h = java.io.ByteArrayOutputStream()
            h.write((if (fin) 0x80 else 0) or op)
            when {
                payload.size < 126 -> h.write(payload.size)
                payload.size <= 0xFFFF -> { h.write(126); h.write(payload.size ushr 8); h.write(payload.size and 0xFF) }
                else -> { h.write(127); for (i in 7 downTo 0) h.write(((payload.size.toLong() ushr (8 * i)) and 0xFF).toInt()) }
            }
            out.write(h.toByteArray()); out.write(payload); out.flush()
        }
        fun sendText(t: String) = sendFrame(1, t.toByteArray())
    }

    private fun handle(s: Socket) {
        try {
            val ins = DataInputStream(s.getInputStream())
            var key = ""
            val sb = StringBuilder()
            var line: String
            fun readLine(): String { val b = StringBuilder(); while (true) { val c = ins.read(); if (c < 0) return b.toString(); if (c == '\n'.code) return b.toString().trimEnd('\r'); b.append(c.toChar()) } }
            val first = readLine(); requests += first
            while (true) { line = readLine(); if (line.isEmpty()) break; if (line.startsWith("Sec-WebSocket-Key:")) key = line.substringAfter(':').trim() }
            val accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()))
            s.getOutputStream().write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n".toByteArray())
            s.getOutputStream().flush()
            script(Conn(s, ins, s.getOutputStream()))
        } catch (_: Exception) { } finally { try { s.close() } catch (_: Exception) { } }
    }

    override fun close() { try { server.close() } catch (_: Exception) { } }
}
