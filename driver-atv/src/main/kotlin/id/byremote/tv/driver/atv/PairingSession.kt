package id.byremote.tv.driver.atv

import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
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
    /** Sambungan ke TV hilang atau tidak terbentuk; [cause] menentukan pesan yang spesifik di UI. */
    data class ConnectionLost(val cause: LostCause = LostCause.CLOSED_BY_TV) : PairingOutcome
    data object Cancelled : PairingOutcome
}

/** Tahap dan sifat kegagalan sambungan pairing, supaya pesan ke pengguna bisa spesifik. */
enum class LostCause {
    /** TCP ke port pairing gagal (ditolak, waktu habis, tidak ada rute): TV mati/tidur, beda jaringan, atau tidak menjalankan layanan itu. */
    CANNOT_CONNECT,
    /** TCP terbentuk tetapi jabat tangan TLS gagal. */
    TLS_FAILED,
    /** Tersambung, tetapi TV tidak membalas dalam [PairingSession.RESPONSE_TIMEOUT_MS] (mis. layanan Remote versi lama). */
    NO_REPLY,
    /** TV menutup koneksi di tengah pairing. */
    CLOSED_BY_TV,
}

/** Menjalankan pairing Remote v2 lewat TLS memakai [PairingClientEngine]. */
class PairingSession(private val clientName: String, private val log: DiagLog? = null) {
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
        val t0 = System.nanoTime()
        fun elapsed() = (System.nanoTime() - t0) / 1_000_000
        log?.log("pair_start", mapOf("host" to host, "port" to port))
        val conn = try {
            TlsConnector.connect(host, port, identity, trust, RESPONSE_TIMEOUT_MS, log = log)
        } catch (e: IOException) {
            val cause = if (e is javax.net.ssl.SSLException) LostCause.TLS_FAILED else LostCause.CANNOT_CONNECT
            log?.log("pair_result", mapOf("outcome" to "ConnectionLost", "stage" to "connect", "cause" to cause, "type" to e::class.simpleName, "ms" to elapsed()), LogLevel.WARN)
            return PairingOutcome.ConnectionLost(cause)
        } catch (e: java.security.GeneralSecurityException) {
            log?.log("pair_result", mapOf("outcome" to "ConnectionLost", "stage" to "connect", "cause" to LostCause.TLS_FAILED, "type" to e::class.simpleName, "ms" to elapsed()), LogLevel.WARN)
            return PairingOutcome.ConnectionLost(LostCause.TLS_FAILED)
        }
        val outcome = conn.use { drive(it, identity, requestCode) }
        // Hanya jenis hasil dan alasan (enum); kode, hash, dan sertifikat tidak pernah masuk log.
        log?.log("pair_result", mapOf("outcome" to outcome::class.simpleName, "reason" to (outcome as? PairingOutcome.Failed)?.reason, "cause" to (outcome as? PairingOutcome.ConnectionLost)?.cause, "ms" to elapsed()),
            if (outcome is PairingOutcome.Paired) LogLevel.INFO else LogLevel.WARN)
        return outcome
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
            var lastPhase: String? = null
            var codeRequests = 0
            while (true) {
                val st0 = engine.state
                if (st0::class.simpleName != lastPhase) {
                    lastPhase = st0::class.simpleName ?: "?"
                    log?.log("pair_phase", mapOf("state" to lastPhase), LogLevel.DEBUG)
                }
                when (val st = engine.state) {
                    PairingState.Paired -> return PairingOutcome.Paired(fingerprintOf(conn.serverCertificate), conn.serverCertificate)
                    is PairingState.Failed -> return PairingOutcome.Failed(st.reason)
                    PairingState.AwaitingCode -> {
                        codeRequests++
                        log?.log("pair_code_requested", mapOf("attempt" to codeRequests, "after_local_reject" to (rejection != null)))
                        val code = requestCode(rejection) ?: return PairingOutcome.Cancelled
                        val submission = engine.submitCode(code, rsaPublicOf(identity.certificate), rsaPublicOf(conn.serverCertificate))
                        when (submission) {
                            is CodeSubmission.Send -> {
                                log?.log("pair_code_sent", level = LogLevel.DEBUG)
                                conn.write(Framing.encode(submission.message.toByteArray()))
                            }
                            is CodeSubmission.Rejected -> { rejection = submission.reason; log?.log("pair_code_rejected_locally", mapOf("reason" to submission.reason)) }
                        }
                    }
                    else -> {
                        val n = conn.read(buffer)
                        if (n < 0) return PairingOutcome.ConnectionLost(LostCause.CLOSED_BY_TV)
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
            return PairingOutcome.ConnectionLost(LostCause.NO_REPLY)
        } catch (e: IOException) {
            return PairingOutcome.ConnectionLost(LostCause.CLOSED_BY_TV)
        } catch (e: FrameCorruptException) {
            log?.log("pair_error", mapOf("type" to "FrameCorrupt"), LogLevel.WARN)
            return PairingOutcome.Failed(PairingFailure.UNEXPECTED_MESSAGE)
        } catch (e: InvalidProtocolBufferException) {
            log?.log("pair_error", mapOf("type" to "InvalidProtocolBuffer"), LogLevel.WARN)
            return PairingOutcome.Failed(PairingFailure.UNEXPECTED_MESSAGE)
        } catch (e: java.security.GeneralSecurityException) {
            log?.log("pair_error", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            return PairingOutcome.Failed(PairingFailure.UNEXPECTED_MESSAGE) // mis. sertifikat TV bukan RSA
        }
    }

    companion object {
        /** PAIRING_TIMEOUT library rujukan = 10 detik [Komunitas]. */
        const val RESPONSE_TIMEOUT_MS: Int = 10_000
        private const val READ_BUFFER_BYTES = 8 * 1024
    }
}
