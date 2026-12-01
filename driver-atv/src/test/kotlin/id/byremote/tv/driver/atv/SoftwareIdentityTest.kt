package id.byremote.tv.driver.atv

import id.byremote.tv.controller.DiagLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SoftwareIdentityTest {
    private val id = SoftwareIdentity.generate("Byremote TV")

    @Test fun certificateIsSelfSignedWithTheRequestedNameAndTheKeysPublicHalf() {
        val c = id.certificate
        c.verify(c.publicKey) // tanda tangan benar atas dirinya sendiri
        assertEquals("CN=Byremote TV", c.subjectX500Principal.name)
        assertEquals(c.subjectX500Principal, c.issuerX500Principal)
        assertEquals(3, c.version)
        assertEquals("SHA256withRSA", c.sigAlgName)
        assertEquals("RSA", c.publicKey.algorithm)
        assertTrue((c.publicKey as java.security.interfaces.RSAPublicKey).modulus.bitLength() == 2048)
        c.checkValidity()
        assertTrue(c.notAfter.after(Date(System.currentTimeMillis() + 15L * 365 * 24 * 3600 * 1000))) // GeneralizedTime sesudah 2049 tetap terbaca
    }

    @Test fun serializationRoundTripsAndStillSigns() {
        val back = SoftwareIdentity.decode(SoftwareIdentity.encode(id))
        assertEquals(id.certificate, back.certificate)
        assertEquals(id.privateKey, back.privateKey)
        val data = byteArrayOf(1, 2, 3)
        val sig = java.security.Signature.getInstance("SHA256withRSA").apply { initSign(back.privateKey); update(data) }.sign()
        assertTrue(java.security.Signature.getInstance("SHA256withRSA").apply { initVerify(id.certificate.publicKey); update(data) }.verify(sig))
    }

    // Bukti ujung ke ujung: identitas perangkat lunak ini lulus pairing penuh ke TV tiruan lewat TLS dengan sertifikat klien.
    @Test fun softwareIdentityPairsWithTheMockTv() {
        val tv = MockTv(TestPki.identity("tv"))
        try {
            val outcome = runBlocking(Dispatchers.Default) {
                withTimeout(30_000) { PairingSession("Byremote TV", DiagLog()).pair("127.0.0.1", id, tv.pairingPort) { tv.displayedCode } }
            }
            assertTrue(outcome is PairingOutcome.Paired, "outcome: $outcome")
        } finally { tv.close() }
    }
}
