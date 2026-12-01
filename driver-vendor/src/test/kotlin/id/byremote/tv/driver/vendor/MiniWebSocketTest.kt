package id.byremote.tv.driver.vendor

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MiniWebSocketTest {
    private fun connect(s: MockWsServer, path: String = "/x") = MiniWebSocket.connect("127.0.0.1", s.port, path, tls = false, readTimeoutMs = 3_000)

    @Test fun echoRoundTripSendsAMaskedFrameAndSeesTheRequestPath() {
        MockWsServer { c -> while (true) { val t = c.readClientText() ?: break; c.sendText("echo:$t") } }.use { srv ->
            connect(srv, "/api/v2/channels").use { ws ->
                ws.sendText("halo"); assertEquals("echo:halo", ws.readText())
            }
            assertTrue(srv.requests.first().startsWith("GET /api/v2/channels HTTP/1.1"))
        }
    }

    @Test fun pingIsAnsweredAndFragmentedMessagesAreJoined() {
        MockWsServer { c ->
            c.sendFrame(9, "p".toByteArray()) // ping
            c.sendFrame(1, "ab".toByteArray(), fin = false)
            c.sendFrame(0, "cd".toByteArray(), fin = true)
            c.input.readFully(ByteArray(7)) // pong dari klien: 2 byte header + 4 byte topeng + 1 byte isi
            c.sendText("akhir")
            c.readClientText() // tahan sambungan sampai klien menutup
        }.use { srv ->
            connect(srv).use { ws -> assertEquals("abcd", ws.readText()); assertEquals("akhir", ws.readText()) }
        }
    }

    @Test fun largePayloadsUseTheExtendedLengthFields() {
        val big = "x".repeat(70_000)
        MockWsServer { c -> val t = c.readClientText(); c.sendText("n=${t?.length}"); c.sendText(big) }.use { srv ->
            connect(srv).use { ws -> ws.sendText("y".repeat(300)); assertEquals("n=300", ws.readText()); assertEquals(70_000, ws.readText()?.length) }
        }
    }

    @Test fun serverCloseEndsTheReadLoop() {
        MockWsServer { c -> c.sendFrame(8, ByteArray(0)) }.use { srv -> connect(srv).use { ws -> assertNull(ws.readText()) } }
    }

    @Test fun nonWebSocketServerIsRejected() {
        val bad = java.net.ServerSocket(0)
        val t = Thread { try { val s = bad.accept(); s.getOutputStream().write("HTTP/1.1 400 Bad Request\r\n\r\n".toByteArray()); s.close() } catch (_: Exception) { } }.also { it.isDaemon = true; it.start() }
        try { assertFailsWith<IOException> { MiniWebSocket.connect("127.0.0.1", bad.localPort, "/", tls = false, readTimeoutMs = 2_000) } } finally { bad.close(); t.join(1000) }
    }
}
