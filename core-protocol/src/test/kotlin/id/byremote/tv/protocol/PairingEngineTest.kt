package id.byremote.tv.protocol

import com.google.polo.wire.protobuf.PoloProto.Configuration
import com.google.polo.wire.protobuf.PoloProto.ConfigurationAck
import com.google.polo.wire.protobuf.PoloProto.Options
import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import com.google.polo.wire.protobuf.PoloProto.OuterMessage.Status
import com.google.polo.wire.protobuf.PoloProto.PairingRequestAck
import com.google.polo.wire.protobuf.PoloProto.SecretAck
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PairingEngineTest {
    private val client = RsaPublic(BigInteger.ONE.shiftLeft(2047).or(BigInteger("1234567890abcdef1234567890abcdef1", 16)), BigInteger.valueOf(65537))
    private val server = RsaPublic(BigInteger.ONE.shiftLeft(2047).or(BigInteger("fedcba0987654321fedcba0987654321f", 16)), BigInteger.valueOf(3))
    private val goodCode = "23a1b2"

    private fun tv(configure: OuterMessage.Builder.() -> Unit) =
        OuterMessage.newBuilder().setProtocolVersion(2).setStatus(Status.STATUS_OK).apply(configure).build()

    /** Menjalankan handshake sampai TV menampilkan kode. */
    private fun negotiated(): PairingClientEngine {
        val e = PairingClientEngine("Byremote TV")
        val req = e.start()
        assertEquals("Byremote TV", req.pairingRequest.clientName)
        assertEquals("atvremote", req.pairingRequest.serviceName)
        val opts = e.onMessage(tv { pairingRequestAck = PairingRequestAck.getDefaultInstance() }).single()
        assertEquals(Options.RoleType.ROLE_TYPE_INPUT, opts.options.preferredRole)
        val enc = opts.options.getInputEncodings(0)
        assertEquals(Options.Encoding.EncodingType.ENCODING_TYPE_HEXADECIMAL, enc.type)
        assertEquals(6, enc.symbolLength)
        val cfg = e.onMessage(tv { options = Options.newBuilder().setPreferredRole(Options.RoleType.ROLE_TYPE_OUTPUT).build() }).single()
        assertEquals(Options.RoleType.ROLE_TYPE_INPUT, cfg.configuration.clientRole)
        assertTrue(e.onMessage(tv { configurationAck = ConfigurationAck.getDefaultInstance() }).isEmpty())
        assertEquals(PairingState.AwaitingCode, e.state)
        return e
    }

    @Test fun happyPathReachesPaired() {
        val e = negotiated()
        val send = assertIs<CodeSubmission.Send>(e.submitCode(goodCode, client, server))
        assertEquals(32, send.message.secret.secret.size())
        assertEquals(PairingState.AwaitingSecretAck, e.state)
        e.onMessage(tv { secretAck = SecretAck.newBuilder().setSecret(com.google.protobuf.ByteString.copyFrom(ByteArray(32))).build() })
        assertEquals(PairingState.Paired, e.state)
    }

    // S-02: kode salah ditolak lokal, tidak ada yang dikirim, dan pengguna boleh mencoba lagi.
    @Test fun wrongCodeIsRejectedLocallyAndRetryIsPossible() {
        val e = negotiated()
        assertEquals(CodeSubmission.Rejected(PairingFailure.BAD_SECRET), e.submitCode("00a1b2", client, server))
        assertEquals(PairingState.AwaitingCode, e.state)
        assertIs<CodeSubmission.Send>(e.submitCode(goodCode, client, server))
    }

    @Test fun malformedCodeIsReportedAsMalformed() {
        val e = negotiated()
        assertEquals(CodeSubmission.Rejected(PairingFailure.MALFORMED_CODE), e.submitCode("zzzzzz", client, server))
    }

    @Test fun tvReportingBadSecretFails() {
        val e = negotiated()
        e.submitCode(goodCode, client, server)
        e.onMessage(OuterMessage.newBuilder().setProtocolVersion(2).setStatus(Status.STATUS_BAD_SECRET).build())
        assertEquals(PairingState.Failed(PairingFailure.BAD_SECRET), e.state)
    }

    @Test fun otherErrorStatusIsTvRejected() {
        val e = PairingClientEngine("x").also { it.start() }
        e.onMessage(OuterMessage.newBuilder().setProtocolVersion(2).setStatus(Status.STATUS_ERROR).build())
        assertEquals(PairingState.Failed(PairingFailure.TV_REJECTED), e.state)
    }

    @Test fun unexpectedMessageFails() {
        val e = PairingClientEngine("x").also { it.start() }
        e.onMessage(tv { configuration = Configuration.newBuilder().setClientRole(Options.RoleType.ROLE_TYPE_INPUT).setEncoding(Options.Encoding.newBuilder().setType(Options.Encoding.EncodingType.ENCODING_TYPE_HEXADECIMAL).setSymbolLength(6)).build() })
        assertEquals(PairingState.Failed(PairingFailure.UNEXPECTED_MESSAGE), e.state)
    }

    @Test fun messagesAfterFailureAreIgnored() {
        val e = PairingClientEngine("x").also { it.start() }
        e.onMessage(OuterMessage.newBuilder().setProtocolVersion(2).setStatus(Status.STATUS_ERROR).build())
        assertTrue(e.onMessage(tv { pairingRequestAck = PairingRequestAck.getDefaultInstance() }).isEmpty())
        assertIs<PairingState.Failed>(e.state)
    }

    // Regresi (review): ack/opsi di luar urutan tidak boleh melompatkan pairing ke Paired.
    @Test fun secretAckBeforeTheCodeWasSentFailsInsteadOfPairing() {
        val e = negotiated()
        e.onMessage(tv { secretAck = SecretAck.newBuilder().setSecret(com.google.protobuf.ByteString.copyFrom(ByteArray(32))).build() })
        assertEquals(PairingState.Failed(PairingFailure.UNEXPECTED_MESSAGE), e.state)
    }

    @Test fun secretAckDuringNegotiationFails() {
        val e = PairingClientEngine("x").also { it.start() }
        e.onMessage(tv { secretAck = SecretAck.newBuilder().setSecret(com.google.protobuf.ByteString.copyFrom(ByteArray(32))).build() })
        assertEquals(PairingState.Failed(PairingFailure.UNEXPECTED_MESSAGE), e.state)
    }

    @Test fun optionsBeforeRequestAckFailsAndDuplicateAckFails() {
        val a = PairingClientEngine("x").also { it.start() }
        a.onMessage(tv { options = Options.newBuilder().setPreferredRole(Options.RoleType.ROLE_TYPE_OUTPUT).build() })
        assertEquals(PairingState.Failed(PairingFailure.UNEXPECTED_MESSAGE), a.state)
        val b = PairingClientEngine("x").also { it.start() }
        b.onMessage(tv { pairingRequestAck = PairingRequestAck.getDefaultInstance() })
        b.onMessage(tv { pairingRequestAck = PairingRequestAck.getDefaultInstance() })
        assertEquals(PairingState.Failed(PairingFailure.UNEXPECTED_MESSAGE), b.state)
    }
}
