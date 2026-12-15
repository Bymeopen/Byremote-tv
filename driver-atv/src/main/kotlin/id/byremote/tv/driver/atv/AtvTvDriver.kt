package id.byremote.tv.driver.atv

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.TvDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import remote.Remotemessage.RemoteKeyCode

/** Pemetaan tombol logis → keycode Android TV. MUTE memakai KEYCODE_VOLUME_MUTE (KEYCODE_MUTE membisukan mikrofon). */
object AtvKeyMap {
    fun codeFor(key: RemoteKey): RemoteKeyCode = when (key) {
        RemoteKey.POWER -> RemoteKeyCode.KEYCODE_POWER
        RemoteKey.MUTE -> RemoteKeyCode.KEYCODE_VOLUME_MUTE
        RemoteKey.VOL_UP -> RemoteKeyCode.KEYCODE_VOLUME_UP
        RemoteKey.VOL_DOWN -> RemoteKeyCode.KEYCODE_VOLUME_DOWN
        RemoteKey.UP -> RemoteKeyCode.KEYCODE_DPAD_UP
        RemoteKey.DOWN -> RemoteKeyCode.KEYCODE_DPAD_DOWN
        RemoteKey.LEFT -> RemoteKeyCode.KEYCODE_DPAD_LEFT
        RemoteKey.RIGHT -> RemoteKeyCode.KEYCODE_DPAD_RIGHT
        RemoteKey.OK -> RemoteKeyCode.KEYCODE_DPAD_CENTER
        RemoteKey.BACK -> RemoteKeyCode.KEYCODE_BACK
        RemoteKey.HOME -> RemoteKeyCode.KEYCODE_HOME
        RemoteKey.MENU -> RemoteKeyCode.KEYCODE_MENU
        RemoteKey.PLAY_PAUSE -> RemoteKeyCode.KEYCODE_MEDIA_PLAY_PAUSE
        RemoteKey.NEXT -> RemoteKeyCode.KEYCODE_MEDIA_NEXT
        RemoteKey.PREVIOUS -> RemoteKeyCode.KEYCODE_MEDIA_PREVIOUS
        RemoteKey.CHANNEL_UP -> RemoteKeyCode.KEYCODE_CHANNEL_UP
        RemoteKey.CHANNEL_DOWN -> RemoteKeyCode.KEYCODE_CHANNEL_DOWN
        RemoteKey.REWIND -> RemoteKeyCode.KEYCODE_MEDIA_REWIND
        RemoteKey.FAST_FORWARD -> RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD
        RemoteKey.GUIDE -> RemoteKeyCode.KEYCODE_GUIDE
        RemoteKey.INPUT -> RemoteKeyCode.KEYCODE_TV_INPUT
        RemoteKey.INFO -> RemoteKeyCode.KEYCODE_INFO
        RemoteKey.BACKSPACE -> RemoteKeyCode.KEYCODE_DEL
        RemoteKey.RED -> RemoteKeyCode.KEYCODE_PROG_RED
        RemoteKey.GREEN -> RemoteKeyCode.KEYCODE_PROG_GREEN
        RemoteKey.YELLOW -> RemoteKeyCode.KEYCODE_PROG_YELLOW
        RemoteKey.BLUE -> RemoteKeyCode.KEYCODE_PROG_BLUE
        RemoteKey.SETTINGS -> RemoteKeyCode.KEYCODE_SETTINGS
        RemoteKey.STOP -> RemoteKeyCode.KEYCODE_MEDIA_STOP
        RemoteKey.DIGIT_0 -> RemoteKeyCode.KEYCODE_0
        RemoteKey.DIGIT_1 -> RemoteKeyCode.KEYCODE_1
        RemoteKey.DIGIT_2 -> RemoteKeyCode.KEYCODE_2
        RemoteKey.DIGIT_3 -> RemoteKeyCode.KEYCODE_3
        RemoteKey.DIGIT_4 -> RemoteKeyCode.KEYCODE_4
        RemoteKey.DIGIT_5 -> RemoteKeyCode.KEYCODE_5
        RemoteKey.DIGIT_6 -> RemoteKeyCode.KEYCODE_6
        RemoteKey.DIGIT_7 -> RemoteKeyCode.KEYCODE_7
        RemoteKey.DIGIT_8 -> RemoteKeyCode.KEYCODE_8
        RemoteKey.DIGIT_9 -> RemoteKeyCode.KEYCODE_9
    }
}

/**
 * Driver Remote v2. [ControlSession] sekali pakai, jadi setiap (re)connect memanggil [attach] dengan sesi baru;
 * tanpa sesi driver berstatus FAILED. Suara memakai API sesi langsung (push-to-talk), bukan lewat orkestrator.
 */
class AtvTvDriver(private val scope: CoroutineScope, private val log: DiagLog? = null) : TvDriver {
    override val channel = ChannelType.REMOTE_V2
    override val capabilities = Cap.entries.toSet() - Cap.MOUSE - Cap.VOICE
    override val supportedKeys: Set<RemoteKey> = RemoteKey.entries.toSet()
    private val mutableHealth = MutableStateFlow(Health.FAILED)
    override val health: StateFlow<Health> get() = mutableHealth

    @Volatile private var session: ControlSession? = null
    private var watcher: Job? = null

    /** Mengganti sesi aktif. Sesi lama ditutup (idempoten) agar koneksi/soket tidak bocor; pemanggil tidak perlu menutupnya sendiri. */
    fun attach(newSession: ControlSession) {
        watcher?.cancel()
        val replaced = session != null
        session?.takeIf { it !== newSession }?.close()
        session = newSession
        log?.log("atv_attach", mapOf("replaced" to replaced), LogLevel.DEBUG)
        watcher = scope.launch {
            newSession.link.collect {
                val next = when (it) {
                    LinkState.Ready -> Health.OK
                    LinkState.Connecting -> Health.DEGRADED
                    LinkState.Idle, is LinkState.Closed -> Health.FAILED
                }
                if (next != mutableHealth.value) log?.log("atv_health", mapOf("from" to mutableHealth.value, "to" to next, "link" to it::class.simpleName))
                mutableHealth.value = next
            }
        }
    }

    /** Melepas sesi dan menghentikan pengamat statusnya (tanpa ini tiap aktivasi meninggalkan satu coroutine yang menahan sesi). Sesi ditutup bila [closeSession]. */
    fun detach(closeSession: Boolean = true) {
        watcher?.cancel(); watcher = null
        val s = session; session = null
        if (closeSession) s?.close()
        mutableHealth.value = Health.FAILED
    }

    override suspend fun send(command: Command): CommandResult {
        val s = session ?: return CommandResult.Failed("tidak ada sesi")
        val ok = when (command.cap) {
            Cap.POWER_ON -> return when (s.wake()) {
                PowerResult.Sent, PowerResult.AlreadyOn -> CommandResult.Ok
                PowerResult.NotConnected -> CommandResult.Failed("tidak terhubung")
            }
            Cap.TEXT -> {
                if (command.name == "hidkey") { // Pusat Input lewat Wi-Fi: usage keyboard HID -> tombol Android
                    val code = AtvHidKeys.codeFor(command.payload as? Int ?: return CommandResult.Unsupported) ?: return CommandResult.Unsupported
                    return if (s.pressKey(code)) CommandResult.Ok else CommandResult.Failed("sesi tidak siap")
                }
                val text = command.payload as? String ?: return CommandResult.Unsupported
                when (command.name) { "keys" -> !s.typeByKeys(text).failed; "live" -> s.typeLive(text); else -> s.sendText(text) }
            }
            Cap.APP_LAUNCH -> s.launchApp(command.payload as? String ?: return CommandResult.Unsupported)
            Cap.STATUS -> s.link.value == LinkState.Ready
            Cap.NAV, Cap.VOLUME, Cap.POWER_OFF -> s.pressKey(AtvKeyMap.codeFor(command.payload as? RemoteKey ?: return CommandResult.Unsupported))
            Cap.VOICE, Cap.MOUSE -> return CommandResult.Unsupported
        }
        return if (ok) CommandResult.Ok else CommandResult.Failed("sesi tidak siap")
    }
}
