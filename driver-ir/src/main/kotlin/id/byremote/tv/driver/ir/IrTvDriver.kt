package id.byremote.tv.driver.ir

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.TvDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Nama sinyal pada berkas `.ir` → tombol logis (huruf kecil; beberapa alias umum di basis data). */
object IrKeyNames {
    private val BY_NAME: Map<String, RemoteKey> = buildMap {
        for (n in listOf("power", "pwr")) put(n, RemoteKey.POWER)
        for (n in listOf("mute", "muting")) put(n, RemoteKey.MUTE)
        for (n in listOf("vol_up", "volume_up", "vol+", "vol_plus", "volup")) put(n, RemoteKey.VOL_UP)
        for (n in listOf("vol_dn", "vol_down", "volume_down", "vol-", "vol_minus", "voldown", "vol_dwn")) put(n, RemoteKey.VOL_DOWN)
        put("up", RemoteKey.UP); put("down", RemoteKey.DOWN); put("left", RemoteKey.LEFT); put("right", RemoteKey.RIGHT)
        for (n in listOf("ok", "enter", "select")) put(n, RemoteKey.OK)
        for (n in listOf("back", "return", "exit")) put(n, RemoteKey.BACK)
        put("home", RemoteKey.HOME)
        for (n in listOf("menu", "settings")) put(n, RemoteKey.MENU)
        for (n in listOf("play_pause", "play/pause", "play")) put(n, RemoteKey.PLAY_PAUSE)
        for (n in listOf("ch_next", "ch_up", "channel_up", "ch+", "ch_plus")) put(n, RemoteKey.CHANNEL_UP)
        for (n in listOf("ch_prev", "ch_down", "channel_down", "ch-", "ch_minus")) put(n, RemoteKey.CHANNEL_DOWN)
        for (n in listOf("rewind", "rew", "rwd", "fast_backward")) put(n, RemoteKey.REWIND)
        for (n in listOf("fast_forward", "ff", "fwd", "forward")) put(n, RemoteKey.FAST_FORWARD)
        put("guide", RemoteKey.GUIDE)
        for (n in listOf("input", "source", "tv_input")) put(n, RemoteKey.INPUT)
        for (n in listOf("info", "display")) put(n, RemoteKey.INFO)
        put("red", RemoteKey.RED); put("green", RemoteKey.GREEN); put("yellow", RemoteKey.YELLOW); put("blue", RemoteKey.BLUE)
        for (n in listOf("settings", "setup")) put(n, RemoteKey.SETTINGS)
        put("stop", RemoteKey.STOP)
        RemoteKey.entries.filter { it.name.startsWith("DIGIT_") }.forEach { put(it.name.removePrefix("DIGIT_"), it) }
    }

    fun keyFor(signalName: String): RemoteKey? = BY_NAME[signalName.trim().lowercase()]

    /** Peta tombol → sinyal dari satu berkas; nama ganda: yang pertama menang. */
    fun mapSignals(signals: List<IrSignal>): Map<RemoteKey, IrSignal> {
        val out = LinkedHashMap<RemoteKey, IrSignal>()
        for (s in signals) keyFor(s.name)?.let { out.putIfAbsent(it, s) }
        return out
    }
}

/**
 * Driver IR (FR-IR-*). IR tidak punya ack, jadi kesehatan hanya "ada emitter dan ada kode". Bit toggle RC5 berganti
 * pada setiap penekanan baru supaya penekanan berulang pada tombol sama tidak dianggap pengulangan oleh TV.
 */
class IrTvDriver(private val sender: IrSender, private val hasEmitter: () -> Boolean, codes: Map<RemoteKey, IrSignal>, private val log: DiagLog? = null) : TvDriver {
    override val channel = ChannelType.IR
    override val capabilities: Set<Cap> = buildSet {
        for ((key, _) in codes) { add(key.cap); if (key == RemoteKey.POWER) add(Cap.POWER_ON) }
    }
    override val health: StateFlow<Health> = MutableStateFlow(if (hasEmitter() && codes.isNotEmpty()) Health.OK else Health.FAILED)
    private val codeMap = codes
    override val supportedKeys: Set<RemoteKey> = codes.keys
    private val rc5Toggle = java.util.concurrent.atomic.AtomicBoolean(false)

    init { log?.log("ir_driver_ready", mapOf("signals" to codes.size, "emitter" to hasEmitter(), "health" to health.value)) }

    override suspend fun send(command: Command): CommandResult {
        val key = command.payload as? RemoteKey ?: return CommandResult.Unsupported.also { log?.log("ir_cmd_unsupported", mapOf("reason" to "no_button"), LogLevel.DEBUG) }
        val button = if (key.name.startsWith("DIGIT_")) "DIGIT" else key.name // urutan digit bisa berupa PIN
        val signal = codeMap[key] ?: return CommandResult.Unsupported.also { log?.log("ir_cmd_unsupported", mapOf("reason" to "no_code", "button" to button), LogLevel.DEBUG) }
        val pattern = when (val e = IrEncoder.encode(signal, rc5Toggle.get())) {
            is EncodeResult.Encoded -> e.pattern
            else -> return CommandResult.Unsupported.also { log?.log("ir_cmd_unsupported", mapOf("reason" to "encode_" + e::class.simpleName, "button" to button, "protocol" to ((signal as? IrSignal.Parsed)?.protocol ?: "raw")), LogLevel.WARN) }
        }
        return when (val r = sender.send(pattern)) {
            SendResult.Sent -> { rc5Toggle.set(!rc5Toggle.get()); CommandResult.Ok } // hanya berganti bila benar terkirim
            SendResult.NoEmitter, SendResult.UnsupportedCarrier, SendResult.TooLong, SendResult.Failed -> CommandResult.Failed("IR gagal").also { log?.log("ir_cmd_failed", mapOf("result" to r::class.simpleName, "button" to button), LogLevel.WARN) }
        }
    }
}
