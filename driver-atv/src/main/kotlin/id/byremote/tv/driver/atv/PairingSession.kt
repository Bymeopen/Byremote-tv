package id.byremote.tv.driver.atv

import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import id.byremote.tv.protocol.CodeSubmission
import id.byremote.tv.protocol.FrameCorruptException
import id.byremote.tv.protocol.FrameDecoder
import id.byremote.tv.protocol.Framing
import id.byremote.tv.protocol.PairingClientEngine
import id.byremote.tv.protocol.PairingFailure
import id.byremote.tv.protocol.PairingState
import id.byremote.tv.protocol.TvPorts
import com.google.protobuf.InvalidProtocolBufferException
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.cert.X509Certificate

sealed interface PairingOutcome {
    /** Sertifikat TV dicatat untuk pin (TOFU). */
    class Paired(val serverFingerprint: String, val serverCertificate: X509Certificate) : PairingOutcome
    data class Failed(val reason: PairingFailure) : PairingOutcome
    /** TV tidak merespons dalam [PairingSession.RESPONSE_TIMEOUT_MS] atau menutup koneksi. */
    data object ConnectionLost : PairingOutcome
    data object Cancelled : PairingOutcome
}

/** Menjalankan pairing Remote v2 lewat TLS memakai [PairingClientEngine]. */
class PairingSession(private val clientName: String) {
    /**
     * @param requestCode dipanggil saat TV menampilkan kode; [lastRejection] terisi bila kode sebelumnya
     * ditolak secara lokal. Kembalikan null untuk membatalkan.
     */
    suspend fun pair(
        host: String,
        identity: ClientIdentity,
        port: Int = TvPorts.PAIRING,
        requestCode: suspend (lastRejection: PairingFailure?) -> String?,
    ): PairingOutcome {
        val trust = PinningTrustManager(pinnedFingerprint = null, allowFirstUse = true)
        val conn = try {
            TlsConnector.connect(host, port, identity, trust, RESPONSE_TIMEOUT_MS)
        } catch (e: IOException) {
            return PairingOutcome.ConnectionLost
        } catch (e: java.security.GeneralSecurityException) {
            return PairingOutcome.ConnectionLost
        }
        return conn.use { drive(it, identity, requestCode) }
    }

    private suspend fun drive(
        conn: TvConnection,
        identity: ClientIdentity,
        requestCode: suspend (lastRejection: PairingFailure?) -> String?,
    ): PairingOutcome {
        val engine = PairingClientEngine(clientName)
        val decoder = FrameDecoder()
        val buffer = ByteArray(READ_BUFFER_BYTES)
        try {
            conn.write(Framing.encode(engine.start().toByteArray()))
            var rejection: PairingFailure? = null
            while (true) {
                when (val st = engine.state) {
                    PairingState.Paired -> return PairingOutcome.Paired(fingerprintOf(conn.serverCertificate), conn.serverCertificate)
                    is PairingState.Failed -> return PairingOutcome.Failed(st.reason)
                    PairingState.AwaitingCode -> {
                        val code = requestCode(rejection) ?: return PairingOutcome.Cancelled
                        val submission = engine.submitCode(code, rsaPublicOf(identity.certificate), rsaPublicOf(conn.serverCertificate))
                        when (submission) {
                            is CodeSubmission.Send -> conn.write(Framing.encode(submission.message.toByteArray()))
                            is CodeSubmission.Rejected -> rejection = submission.reason
                        }
                    }
                    else -> {
                        val n = conn.read(buffer)
                        if (n < 0) return PairingOutcome.ConnectionLost
                        for (frame in decoder.feed(buffer.copyOf(n))) {
                            for (reply in engine.onMessage(OuterMessage.parseFrom(frame))) {
                                conn.write(Framing.encode(reply.toByteArray()))
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            return PairingOutcome.ConnectionLost
        } catch (e: IOException) {
            return PairingOutcome.ConnectionLost
        } catch (e: FrameCorruptException) {
            return PairingOutcome.Failed(PairingFailure.UNEXPECTED_MESSAGE)
        } catch (e: InvalidProtocolBufferException) {
            return PairingOutcome.Failed(PairingFailure.UNEXPECTED_MESSAGE)
        } catch (e: java.security.GeneralSecurityException) {
            return PairingOutcome.Failed(PairingFailure.UNEXPECTED_MESSAGE) // mis. sertifikat TV bukan RSA
        }
    }

    companion object {
        /** PAIRING_TIMEOUT library rujukan = 10 detik [Komunitas]. */
        const val RESPONSE_TIMEOUT_MS: Int = 10_000
        private const val READ_BUFFER_BYTES = 8 * 1024
    }
}
