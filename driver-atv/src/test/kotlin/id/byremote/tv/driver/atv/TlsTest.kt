package id.byremote.tv.driver.atv

import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.net.ServerSocket
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TlsTest {
    private val a: X509Certificate = TestPki.identity("a").certificate
    private val b: X509Certificate = TestPki.identity("b").certificate

    @Test fun matchingPinIsAccepted() {
        val tm = PinningTrustManager(fingerprintOf(a), allowFirstUse = false)
        tm.checkServerTrusted(arrayOf(a), "RSA")
        assertEquals(a, tm.observed)
    }

    @Test fun differentCertificateThanPinThrowsIdentityChanged() {
        val tm = PinningTrustManager(fingerprintOf(a), allowFirstUse = false)
        val e = assertFailsWith<TvIdentityChangedException> { tm.checkServerTrusted(arrayOf(b), "RSA") }
        assertEquals(fingerprintOf(a), e.expected)
        assertEquals(fingerprintOf(b), e.actual)
        assertNull(tm.observed)
    }

    @Test fun pinStillAppliesWhenFirstUseIsAllowed() {
        assertFailsWith<TvIdentityChangedException> { PinningTrustManager(fingerprintOf(a), allowFirstUse = true).checkServerTrusted(arrayOf(b), "RSA") }
    }

    @Test fun unpinnedIsRejectedUnlessFirstUseAllowed() {
        assertFailsWith<CertificateException> { PinningTrustManager(null, allowFirstUse = false).checkServerTrusted(arrayOf(a), "RSA") }
        val tofu = PinningTrustManager(null, allowFirstUse = true)
        tofu.checkServerTrusted(arrayOf(a), "RSA")
        assertNotNull(tofu.observed)
    }

    @Test fun emptyChainAndClientCheckAreRejected() {
        assertFailsWith<CertificateException> { PinningTrustManager(null, true).checkServerTrusted(emptyArray(), "RSA") }
        assertFailsWith<CertificateException> { PinningTrustManager(null, true).checkClientTrusted(arrayOf(a), "RSA") }
    }

    @Test fun fingerprintIs64LowercaseHexChars() {
        val fp = fingerprintOf(a)
        assertEquals(64, fp.length)
        assertEquals(fp.lowercase(), fp)
    }

    // Izin INTERNET hanya untuk LAN: alamat publik ditolak sebelum soket dibuat (waktu < 1 dtk membuktikan tidak ada percobaan koneksi).
    @Test fun tlsConnectorRefusesPublicAndNameHostsBeforeAnyConnectionAttempt() = runBlocking {
        val id = TestPki.identity("c")
        for (host in listOf("8.8.8.8", "example.com", "2001:4860:4860::8888")) {
            val t0 = System.nanoTime()
            assertFailsWith<IOException>(host) { TlsConnector.connect(host, 6466, id, PinningTrustManager(null, true), 5_000) }
            assertTrue((System.nanoTime() - t0) / 1_000_000 < 1_000, "$host: ditolak seketika")
        }
    }

    // Regresi P-03: string dengan spasi lolos isLan tetapi dulu diteruskan mentah ke resolver sebagai nama host.
    @Test fun tcpProbeConnectsToTheParsedAddressSoPaddedInputWorksAndNeverReachesTheResolver() = runBlocking {
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            assertEquals(true, TcpProbe.isOpen(" 127.0.0.1 ", server.localPort))
            assertEquals(false, TcpProbe.isOpen("127.0.0.1%evil.example.com", server.localPort)) // % pada IPv4 ditolak, bukan di-resolve
        }
    }

    // Regresi P-02: RuntimeException dari JSSE saat soket ditutup bersamaan tidak boleh membuat read menggantung.
    @Test fun blockingReadWrapsRuntimeExceptionsIntoIoExceptionInsteadOfHanging() = runBlocking {
        for (boom in listOf<() -> Int>({ throw NullPointerException() }, { throw IllegalStateException("x") }, { throw ArrayIndexOutOfBoundsException() })) {
            val e = assertFailsWith<IOException> {
                kotlinx.coroutines.withTimeout(2_000) { kotlinx.coroutines.suspendCancellableCoroutine<Int> { it.resumeFromBlockingRead(boom) } }
            }
            assertTrue(e.message!!.contains("baca soket gagal"))
        }
        assertEquals(7, kotlinx.coroutines.suspendCancellableCoroutine<Int> { it.resumeFromBlockingRead { 7 } })
        assertFailsWith<IOException> { kotlinx.coroutines.suspendCancellableCoroutine<Int> { it.resumeFromBlockingRead { throw IOException("tutup") } } }
        Unit // JUnit 5 mengabaikan metode tes yang tidak mengembalikan Unit
    }

    @Test fun tcpProbeRefusesPublicHostsImmediatelyButStillReachesLanPorts() = runBlocking {
        val t0 = System.nanoTime()
        assertEquals(false, TcpProbe.isOpen("8.8.8.8", 443, timeoutMs = 5_000))
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 1_000)
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { assertEquals(true, TcpProbe.isOpen("127.0.0.1", it.localPort)) } // kontrol positif
    }
}
