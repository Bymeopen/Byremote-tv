package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.PairingFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PairingSessionTest {
    private val tvId = TestPki.identity("tv")
    private val clientId = TestPki.identity("client")
    private val tv = MockTv(tvId)

    @AfterTest fun tearDown() = tv.close()

    private fun wrongVersionOf(code: String) = "%02x".format((code.substring(0, 2).toInt(16) + 1) and 0xFF) + code.substring(2)

    private fun pair(requestCode: suspend (PairingFailure?) -> String?) = runBlocking(Dispatchers.Default) {
        withTimeout(20_000) { PairingSession("Byremote TV").pair("127.0.0.1", clientId, tv.pairingPort, requestCode) }
    }

    @Test fun correctCodePairsAndReturnsServerFingerprintForPinning() {
        val outcome = pair { tv.displayedCode }
        val paired = assertIs<PairingOutcome.Paired>(outcome)
        assertEquals(fingerprintOf(tvId.certificate), paired.serverFingerprint)
    }

    // S-02: kode salah ditolak lokal; tidak ada rahasia yang dikirim ke TV sampai kode benar.
    @Test fun wrongCodeIsRejectedLocallyThenCorrectCodeSucceeds() {
        val rejections = mutableListOf<PairingFailure?>()
        var secretsAtSecondPrompt = -1
        val outcome = pair { last ->
            rejections += last
            when (rejections.size) {
                1 -> wrongVersionOf(tv.displayedCode!!)
                else -> { secretsAtSecondPrompt = tv.secretsSeen.size; tv.displayedCode }
            }
        }
        assertIs<PairingOutcome.Paired>(outcome)
        assertEquals(listOf(null, PairingFailure.BAD_SECRET), rejections)
        assertEquals(0, secretsAtSecondPrompt)
    }

    @Test fun malformedCodeIsReportedAsMalformed() {
        val seen = mutableListOf<PairingFailure?>()
        pair { last -> seen += last; if (seen.size == 1) "12" else null }
        assertEquals(listOf(null, PairingFailure.MALFORMED_CODE), seen)
    }

    @Test fun cancellingByReturningNullYieldsCancelled() {
        assertEquals(PairingOutcome.Cancelled, pair { null })
    }

    @Test fun tvRejectingTheSecretYieldsFailed() {
        tv.forceBadSecret = true
        assertEquals(PairingOutcome.Failed(PairingFailure.BAD_SECRET), pair { tv.displayedCode })
    }

    // TV tersambung (TLS jadi) tetapi diam: harus dibedakan dari "tidak bisa tersambung" supaya pesan ke pengguna tepat.
    @Test fun silentTvAfterConnectYieldsNoReply() {
        tv.stallReads = true
        try {
            assertEquals(PairingOutcome.ConnectionLost(LostCause.NO_REPLY), pair { tv.displayedCode })
        } finally { tv.stallReads = false }
    }

    @Test fun unreachableTvYieldsConnectionLost() {
        // Port 1: di luar rentang ephemeral, jadi tidak bisa terjadi TCP self-connect pada localhost (sumber flaky bila memakai port yang baru ditutup).
        val outcome = runBlocking(Dispatchers.Default) { PairingSession("x").pair("127.0.0.1", clientId, port = 1) { null } }
        assertEquals(PairingOutcome.ConnectionLost(LostCause.CANNOT_CONNECT), outcome)
    }

    @Test fun pairedFingerprintAllowsControlConnectionAndOtherFingerprintDoesNot() = runBlocking(Dispatchers.Default) {
        val paired = assertIs<PairingOutcome.Paired>(PairingSession("x").pair("127.0.0.1", clientId, tv.pairingPort) { tv.displayedCode })
        val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
        val ok = ControlSession(scope).also { assertEquals(LinkState.Ready, it.open("127.0.0.1", clientId, paired.serverFingerprint, tv.controlPort)) }
        ok.close()
        val bad = ControlSession(scope).open("127.0.0.1", clientId, "00".repeat(32), tv.controlPort)
        assertEquals(LinkState.Closed(CloseCause.IDENTITY_CHANGED), bad)
        assertNull(tv.keys.poll())
        assertTrue(tv.secretsSeen.size == 1)
    }

    // Regresi (review): sertifikat TV bukan RSA melempar CertificateException mentah dari pair().
    @Test fun nonRsaServerCertificateFailsGracefully() {
        val ecTv = MockTv(TestPki.ecIdentity("ec-tv"))
        try {
            val outcome = runBlocking(Dispatchers.Default) {
                withTimeout(20_000) { PairingSession("x").pair("127.0.0.1", clientId, ecTv.pairingPort) { "000000" } }
            }
            assertTrue(outcome is PairingOutcome.Failed || outcome is PairingOutcome.ConnectionLost, "outcome: $outcome")
        } finally { ecTv.close() }
    }
}
