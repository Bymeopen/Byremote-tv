package id.byremote.tv.protocol

import remote.Remotemessage.RemoteMessage

/** Bit fitur pada `RemoteConfigure.code1` [Komunitas: nilai dari library androidtvremote2]. */
object RemoteFeature {
    const val PING = 1 shl 0
    const val KEY = 1 shl 1
    const val IME = 1 shl 2
    const val VOICE = 1 shl 3
    const val POWER = 1 shl 5
    const val VOLUME = 1 shl 6
    const val APP_LINK = 1 shl 9
}

data class VolumeInfo(val level: Int, val max: Int, val muted: Boolean)

data class TvDeviceInfo(val vendor: String, val model: String, val appVersion: String)

/** Snapshot status; tidak pernah dimutasi di tempat. */
data class RemoteState(
    val started: Boolean = false,
    val isOn: Boolean = false,
    val currentApp: String = "",
    val volume: VolumeInfo? = null,
    val imeCounter: Int = 0,
    val imeFieldCounter: Int = 0,
    val deviceInfo: TvDeviceInfo? = null,
    val activeFeatures: Int = 0,
)

sealed interface RemoteEvent {
    data object Started : RemoteEvent
    data class PowerChanged(val isOn: Boolean) : RemoteEvent
    data class AppChanged(val app: String) : RemoteEvent
    data class VolumeChanged(val volume: VolumeInfo) : RemoteEvent
    /** TV meminta papan ketik (FR-KBD-003). */
    data object ImeShowRequested : RemoteEvent
    data class VoiceBegan(val sessionId: Int) : RemoteEvent
    /** TV mengirim `voice_payload` (hanya id sesi) selama sesi suara: dalam log nyata datang ±8 dtk setelah mulai, saat TV selesai mendengarkan. Maknanya belum dipastikan dokumen resmi. */
    data class VoiceTvSignal(val sessionId: Int) : RemoteEvent
    /** Pesan galat dari TV; isi sengaja tidak diteruskan ke log (bisa memuat data perangkat). */
    data object TvError : RemoteEvent
}

class EngineOutput(val replies: List<RemoteMessage>, val events: List<RemoteEvent>)

/**
 * Mesin sesi kontrol Remote v2 tanpa I/O. Menjawab handshake (configure, set_active, ping) dan
 * menjaga status. Counter IME mengikuti TV: counter dari `ime_key_inject`/`show_request` didahulukan
 * dan `batch_edit` hanya dipakai bila TV tidak pernah mengirim counter (YouTube mengirim 0) [Komunitas].
 */
class RemoteEngine(private val requestedFeatures: Int) {
    var state: RemoteState = RemoteState(activeFeatures = requestedFeatures)
        private set

    private var hasImeCounter = false
    private var hasImeFieldCounter = false

    fun onMessage(msg: RemoteMessage): EngineOutput {
        val replies = ArrayList<RemoteMessage>()
        val events = ArrayList<RemoteEvent>()
        when {
            msg.hasRemoteConfigure() -> {
                val cfg = msg.remoteConfigure
                val active = requestedFeatures and cfg.code1
                state = state.copy(
                    deviceInfo = TvDeviceInfo(cfg.deviceInfo.vendor, cfg.deviceInfo.model, cfg.deviceInfo.appVersion),
                    activeFeatures = active,
                )
                replies += RemoteCommands.configureReply(active)
            }
            msg.hasRemoteSetActive() -> replies += RemoteCommands.setActiveReply(state.activeFeatures)
            msg.hasRemoteImeKeyInject() -> {
                val inject = msg.remoteImeKeyInject
                val app = inject.appInfo.appPackage
                hasImeCounter = inject.appInfo.counter != 0
                hasImeFieldCounter = inject.textFieldStatus.counterField != 0
                if (app != state.currentApp) events += RemoteEvent.AppChanged(app)
                state = state.copy(
                    currentApp = app,
                    imeCounter = inject.appInfo.counter,
                    imeFieldCounter = inject.textFieldStatus.counterField,
                )
            }
            msg.hasRemoteImeShowRequest() -> {
                if (msg.remoteImeShowRequest.hasRemoteTextFieldStatus()) {
                    hasImeFieldCounter = true
                    state = state.copy(imeFieldCounter = msg.remoteImeShowRequest.remoteTextFieldStatus.counterField)
                }
                events += RemoteEvent.ImeShowRequested
            }
            msg.hasRemoteImeBatchEdit() -> {
                state = state.copy(
                    imeCounter = if (hasImeCounter) state.imeCounter else msg.remoteImeBatchEdit.imeCounter,
                    imeFieldCounter = if (hasImeFieldCounter) state.imeFieldCounter else msg.remoteImeBatchEdit.fieldCounter,
                )
            }
            msg.hasRemoteSetVolumeLevel() -> {
                val v = msg.remoteSetVolumeLevel
                val info = VolumeInfo(v.volumeLevel, v.volumeMax, v.volumeMuted)
                state = state.copy(volume = info)
                events += RemoteEvent.VolumeChanged(info)
            }
            msg.hasRemoteStart() -> {
                val on = msg.remoteStart.started
                val firstStart = !state.started
                state = state.copy(started = true, isOn = on)
                if (firstStart) events += RemoteEvent.Started
                events += RemoteEvent.PowerChanged(on)
            }
            msg.hasRemotePingRequest() -> replies += RemoteCommands.pingReply(msg.remotePingRequest.val1)
            msg.hasRemoteVoiceBegin() -> events += RemoteEvent.VoiceBegan(msg.remoteVoiceBegin.sessionId)
            msg.hasRemoteVoicePayload() -> events += RemoteEvent.VoiceTvSignal(msg.remoteVoicePayload.sessionId)
            msg.hasRemoteError() -> events += RemoteEvent.TvError
        }
        return EngineOutput(replies, events)
    }
}
