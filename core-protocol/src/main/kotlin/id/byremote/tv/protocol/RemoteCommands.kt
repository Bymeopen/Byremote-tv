package id.byremote.tv.protocol

import com.google.protobuf.ByteString
import remote.Remotemessage.RemoteAppLinkLaunchRequest
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDeviceInfo
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteEditInfo
import remote.Remotemessage.RemoteImeBatchEdit
import remote.Remotemessage.RemoteImeObject
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteKeyInject
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemotePingResponse
import remote.Remotemessage.RemoteSetActive
import remote.Remotemessage.RemoteVoiceBegin
import remote.Remotemessage.RemoteVoiceEnd
import remote.Remotemessage.RemoteVoicePayload

/** Pembangun pesan Remote v2 yang dikirim klien. */
object RemoteCommands {
    /** Chunk suara: TV menutup koneksi bila terlalu besar; Shield menolak yang terlalu kecil [Komunitas]. */
    const val VOICE_CHUNK_MAX_BYTES: Int = 20 * 1024
    const val VOICE_CHUNK_MIN_BYTES: Int = 8 * 1024

    // Sama dengan library rujukan; TV mungkin tidak memeriksanya, tetapi nilai berbeda belum terbukti aman [Belum diverifikasi].
    private const val CLIENT_PACKAGE = "atvremote"
    private const val CLIENT_VERSION = "1.0.0"
    private const val DEVICE_INFO_UNKNOWN1 = 1
    private const val DEVICE_INFO_UNKNOWN2 = "1"

    fun key(code: RemoteKeyCode, direction: RemoteDirection = RemoteDirection.SHORT): RemoteMessage =
        RemoteMessage.newBuilder().setRemoteKeyInject(
            RemoteKeyInject.newBuilder().setKeyCode(code).setDirection(direction),
        ).build()

    /** Menyisipkan teks di kursor; kursor berada setelahnya. Counter berasal dari status TV terbaru. */
    fun text(text: String, imeCounter: Int, fieldCounter: Int): RemoteMessage {
        require(text.isNotEmpty()) { "teks kosong" }
        val obj = RemoteImeObject.newBuilder().setStart(text.length).setEnd(text.length).setValue(text)
        return RemoteMessage.newBuilder().setRemoteImeBatchEdit(
            RemoteImeBatchEdit.newBuilder()
                .setImeCounter(imeCounter).setFieldCounter(fieldCounter)
                .addEditInfo(RemoteEditInfo.newBuilder().setInsert(1).setTextFieldStatus(obj)),
        ).build()
    }

    fun launchApp(appLink: String): RemoteMessage =
        RemoteMessage.newBuilder().setRemoteAppLinkLaunchRequest(
            RemoteAppLinkLaunchRequest.newBuilder().setAppLink(appLink),
        ).build()

    fun voiceBegin(sessionId: Int): RemoteMessage =
        RemoteMessage.newBuilder().setRemoteVoiceBegin(RemoteVoiceBegin.newBuilder().setSessionId(sessionId)).build()

    fun voiceEnd(sessionId: Int): RemoteMessage =
        RemoteMessage.newBuilder().setRemoteVoiceEnd(RemoteVoiceEnd.newBuilder().setSessionId(sessionId)).build()

    /** Memecah PCM menjadi chunk ≤20 KiB; chunk akhir diisi nol sampai 8 KiB (setelah pemecahan). */
    fun voiceChunks(pcm: ByteArray, sessionId: Int): List<RemoteMessage> =
        (pcm.indices step VOICE_CHUNK_MAX_BYTES).map { start ->
            val part = pcm.copyOfRange(start, minOf(start + VOICE_CHUNK_MAX_BYTES, pcm.size))
            val bytes = if (part.size < VOICE_CHUNK_MIN_BYTES) part.copyOf(VOICE_CHUNK_MIN_BYTES) else part
            RemoteMessage.newBuilder().setRemoteVoicePayload(
                RemoteVoicePayload.newBuilder().setSessionId(sessionId).setSamples(ByteString.copyFrom(bytes)),
            ).build()
        }

    internal fun configureReply(activeFeatures: Int): RemoteMessage =
        RemoteMessage.newBuilder().setRemoteConfigure(
            RemoteConfigure.newBuilder().setCode1(activeFeatures).setDeviceInfo(
                RemoteDeviceInfo.newBuilder()
                    .setUnknown1(DEVICE_INFO_UNKNOWN1).setUnknown2(DEVICE_INFO_UNKNOWN2)
                    .setPackageName(CLIENT_PACKAGE).setAppVersion(CLIENT_VERSION),
            ),
        ).build()

    internal fun setActiveReply(activeFeatures: Int): RemoteMessage =
        RemoteMessage.newBuilder().setRemoteSetActive(RemoteSetActive.newBuilder().setActive(activeFeatures)).build()

    internal fun pingReply(value: Int): RemoteMessage =
        RemoteMessage.newBuilder().setRemotePingResponse(RemotePingResponse.newBuilder().setVal1(value)).build()
}
