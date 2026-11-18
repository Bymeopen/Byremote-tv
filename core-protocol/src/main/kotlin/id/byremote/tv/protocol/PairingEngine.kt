package id.byremote.tv.protocol

import com.google.polo.wire.protobuf.PoloProto.Options
import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import com.google.polo.wire.protobuf.PoloProto.OuterMessage.Status

/** Tahap pairing sisi klien. */
sealed interface PairingState {
    data object Idle : PairingState
    /** Handshake konfigurasi sedang berjalan; TV belum menampilkan kode. */
    data object Negotiating : PairingState
    /** TV menampilkan kode; menunggu pengguna memasukkannya. */
    data object AwaitingCode : PairingState
    data object AwaitingSecretAck : PairingState
    data object Paired : PairingState
    data class Failed(val reason: PairingFailure) : PairingState
}

enum class PairingFailure { TV_REJECTED, BAD_SECRET, UNEXPECTED_MESSAGE, MALFORMED_CODE }

/**
 * Mesin pairing murni (tanpa I/O): terima pesan TV, kembalikan pesan balasan.
 * Alur: request → request_ack → options → options → configuration → configuration_ack → (kode) → secret → secret_ack.
 */
class PairingClientEngine(private val clientName: String, private val serviceName: String = SERVICE_NAME) {
    var state: PairingState = PairingState.Idle
        private set

    fun start(): OuterMessage {
        check(state == PairingState.Idle) { "pairing sudah dimulai" }
        state = PairingState.Negotiating
        return base().setPairingRequest(
            com.google.polo.wire.protobuf.PoloProto.PairingRequest.newBuilder()
                .setClientName(clientName).setServiceName(serviceName),
        ).build()
    }

    fun onMessage(msg: OuterMessage): List<OuterMessage> {
        if (state is PairingState.Failed || state == PairingState.Paired) return emptyList()
        if (msg.status != Status.STATUS_OK) {
            state = PairingState.Failed(
                if (msg.status == Status.STATUS_BAD_SECRET) PairingFailure.BAD_SECRET else PairingFailure.TV_REJECTED,
            )
            return emptyList()
        }
        return when {
            msg.hasPairingRequestAck() -> listOf(
                base().setOptions(
                    Options.newBuilder()
                        .setPreferredRole(Options.RoleType.ROLE_TYPE_INPUT)
                        .addInputEncodings(hexEncoding()),
                ).build(),
            )
            msg.hasOptions() -> listOf(
                base().setConfiguration(
                    com.google.polo.wire.protobuf.PoloProto.Configuration.newBuilder()
                        .setClientRole(Options.RoleType.ROLE_TYPE_INPUT)
                        .setEncoding(hexEncoding()),
                ).build(),
            )
            msg.hasConfigurationAck() -> {
                state = PairingState.AwaitingCode
                emptyList()
            }
            msg.hasSecretAck() -> {
                state = PairingState.Paired
                emptyList()
            }
            else -> {
                state = PairingState.Failed(PairingFailure.UNEXPECTED_MESSAGE)
                emptyList()
            }
        }
    }

    /**
     * Mengevaluasi kode dari pengguna. Kode salah ditolak lokal tanpa mengirim apa pun,
     * sehingga pengguna dapat mencoba lagi pada sesi yang sama.
     */
    fun submitCode(code: String, client: RsaPublic, server: RsaPublic): CodeSubmission {
        check(state == PairingState.AwaitingCode) { "belum waktunya memasukkan kode" }
        return when (val r = PairingSecret.evaluate(code, client, server)) {
            is SecretResult.Accepted -> {
                state = PairingState.AwaitingSecretAck
                CodeSubmission.Send(
                    base().setSecret(
                        com.google.polo.wire.protobuf.PoloProto.Secret.newBuilder()
                            .setSecret(com.google.protobuf.ByteString.copyFrom(r.secret)),
                    ).build(),
                )
            }
            SecretResult.BadFormat -> CodeSubmission.Rejected(PairingFailure.MALFORMED_CODE)
            SecretResult.ChecksumMismatch -> CodeSubmission.Rejected(PairingFailure.BAD_SECRET)
        }
    }

    private fun base(): OuterMessage.Builder =
        OuterMessage.newBuilder().setProtocolVersion(PROTOCOL_VERSION).setStatus(Status.STATUS_OK)

    private fun hexEncoding(): Options.Encoding =
        Options.Encoding.newBuilder()
            .setType(Options.Encoding.EncodingType.ENCODING_TYPE_HEXADECIMAL)
            .setSymbolLength(PairingSecret.CODE_LENGTH).build()

    companion object {
        const val PROTOCOL_VERSION: Int = 2
        const val SERVICE_NAME: String = "atvremote"
    }
}

sealed interface CodeSubmission {
    class Send(val message: OuterMessage) : CodeSubmission
    data class Rejected(val reason: PairingFailure) : CodeSubmission
}
