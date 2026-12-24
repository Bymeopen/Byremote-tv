package id.byremote.tv.share

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class FileShareServerTest {
    private val data = ByteArray(10_000) { (it % 251).toByte() }
    private var server: FileShareServer? = null
    @After fun stop() { server?.stop() }

    private fun start(allow: Boolean = true): FileShareServer =
        FileShareServer(SharedFile("foto saya.jpg", "image/jpeg", data.size.toLong()) { data.inputStream() }, allowPeer = { allow }).also { it.start(); server = it }

    private fun get(url: String, range: String? = null, method: String = "GET"): Triple<Int, ByteArray, HttpURLConnection> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method; range?.let { c.setRequestProperty("Range", it) }
        val code = c.responseCode
        val body = (if (code < 400) c.inputStream else c.errorStream)?.readBytes() ?: ByteArray(0)
        return Triple(code, body, c)
    }

    @Test fun servesTheWholeFileWithLengthAndType() {
        val s = start(); val (code, body, c) = get(s.urlFor("127.0.0.1"))
        assertEquals(200, code); assertArrayEquals(data, body)
        assertEquals("image/jpeg", c.contentType); assertEquals("bytes", c.getHeaderField("Accept-Ranges"))
    }
    @Test fun rangeRequestReturnsPartialContent() {
        val s = start(); val (code, body, c) = get(s.urlFor("127.0.0.1"), "bytes=100-199")
        assertEquals(206, code); assertArrayEquals(data.copyOfRange(100, 200), body)
        assertEquals("bytes 100-199/10000", c.getHeaderField("Content-Range"))
    }
    @Test fun wrongTokenOrPathIs404() {
        val s = start(); assertEquals(404, get("http://127.0.0.1:${s.port}/salah/foto").first)
        assertEquals(404, get("http://127.0.0.1:${s.port}/").first)
    }
    @Test fun headReturnsNoBody() {
        val s = start(); val (code, body, c) = get(s.urlFor("127.0.0.1"), method = "HEAD")
        assertEquals(200, code); assertEquals(0, body.size); assertEquals(10_000, c.contentLength)
    }
    @Test fun rejectedPeerGetsNothing() {
        val s = start(allow = false)
        val r = runCatching { get(s.urlFor("127.0.0.1")) }
        assertTrue(r.isFailure || r.getOrThrow().first != 200)
    }
    @Test fun tokensDifferBetweenInstances() {
        val a = start().path; val b = FileShareServer(SharedFile("x", "a/b", 1) { data.inputStream() }).path
        assertTrue(a != b && a.split('/')[1].length == 32)
    }
    @Test fun parseRangeCoversTheForms() {
        assertEquals(0L to 99L, FileShareServer.parseRange(null, 100))
        assertEquals(10L to 99L, FileShareServer.parseRange("bytes=10-", 100))
        assertEquals(90L to 99L, FileShareServer.parseRange("bytes=-10", 100))
        assertEquals(10L to 99L, FileShareServer.parseRange("bytes=10-500", 100))
        assertNull(FileShareServer.parseRange("bytes=200-300", 100)); assertNull(FileShareServer.parseRange("bytes=-", 100)); assertNull(FileShareServer.parseRange("nonsense", 100))
    }
    @Test fun urlEncodesTheFileName() { assertTrue(start().path.endsWith("/foto%20saya.jpg")) }
    @Test fun aDownloadLongerThanTheIdleTimeoutDoesNotStopTheServer() {
        val slow = { object : java.io.FilterInputStream(ByteArray(12).inputStream()) {
            override fun read(b: ByteArray, off: Int, len: Int): Int { Thread.sleep(250); return super.read(b, off, 1) }
        } }
        val events = java.util.concurrent.CopyOnWriteArrayList<String>()
        val s = FileShareServer(SharedFile("v.mp4", "video/mp4", 12, slow), idleMs = 1_500, onEvent = { e, _ -> events += e }).also { it.start(); server = it }
        assertEquals(12, get(s.urlFor("127.0.0.1")).second.size) // ~3 dtk, dua kali batas diam
        assertEquals(200, get(s.urlFor("127.0.0.1"), method = "HEAD").first)
        assertTrue("share_idle_stop" !in events)
    }

    // Klien yang mengirim baris atau header tanpa ujung harus diputus, bukan ditampung terus di memori.
    private fun assertCutOff(payload: ByteArray) {
        val s = start()
        java.net.Socket("127.0.0.1", s.port).use { c ->
            c.soTimeout = 4_000
            runCatching { c.getOutputStream().write(payload); c.getOutputStream().flush() } // server boleh menutup di tengah pengiriman
            val closed = try { c.getInputStream().readBytes(); true } catch (_: java.net.SocketTimeoutException) { false } catch (_: java.net.SocketException) { true }
            assertTrue("server masih menunggu", closed)
        }
        assertEquals(200, get(s.urlFor("127.0.0.1"), method = "HEAD").first)
    }
    @Test fun endlessRequestLineIsCutOff() = assertCutOff(ByteArray(64 * 1024) { 'a'.code.toByte() })
    @Test fun endlessHeaderListIsCutOff() = assertCutOff(("GET / HTTP/1.1\r\n" + "X-A: b\r\n".repeat(2_000)).toByteArray())
}
