package id.byremote.tv.driver.atv

import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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
}
