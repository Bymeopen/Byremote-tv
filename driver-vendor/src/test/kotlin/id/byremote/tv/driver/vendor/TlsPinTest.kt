package id.byremote.tv.driver.vendor

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.IOException
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TlsPinTest {
    private class Tv(val ctx: SSLContext, val fingerprint: String)

    private fun selfSignedTv(): Tv {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val name = X500Name("CN=tv")
        val now = System.currentTimeMillis()
        val cert: X509Certificate = JcaX509CertificateConverter().getCertificate(
            JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now), Date(now - 86_400_000L), Date(now + 86_400_000L), name, kp.public)
                .build(JcaContentSignerBuilder("SHA256withRSA").build(kp.private)))
        val ks = KeyStore.getInstance("PKCS12").apply { load(null, null); setKeyEntry("tv", kp.private, CharArray(0), arrayOf(cert)) }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, CharArray(0)) }
        val ctx = SSLContext.getInstance("TLS").apply { init(kmf.keyManagers, null, null) }
        return Tv(ctx, MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) })
    }

    @Test fun firstConnectionReportsTheFingerprintAndALaterConnectionWithTheSamePinWorks() {
        val tv = selfSignedTv()
        MockWsServer(tv.ctx) { c -> c.sendText("hai") }.use { srv ->
            var seen: String? = null
            MiniWebSocket.connect("127.0.0.1", srv.port, "/", tls = true, onPeerFingerprint = { seen = it }, readTimeoutMs = 3_000).use { assertEquals("hai", it.readText()) }
            assertEquals(tv.fingerprint, seen)
            MiniWebSocket.connect("127.0.0.1", srv.port, "/", tls = true, pinSha256 = seen, readTimeoutMs = 3_000).use { assertEquals("hai", it.readText()) }
        }
    }

    @Test fun aDifferentCertificateThanThePinnedOneIsRefused() {
        val tv = selfSignedTv()
        MockWsServer(tv.ctx) { c -> c.sendText("hai") }.use { srv ->
            assertFailsWith<IOException> { MiniWebSocket.connect("127.0.0.1", srv.port, "/", tls = true, pinSha256 = "0".repeat(64), readTimeoutMs = 3_000) }
        }
    }
}
