package id.byremote.tv.controller

/** Kemampuan yang dapat diminta pengguna; satu perintah = satu [Cap]. */
enum class Cap { NAV, VOLUME, POWER_OFF, POWER_ON, TEXT, VOICE, APP_LAUNCH, MOUSE, STATUS }

/** VENDOR_LAN = kontrol jaringan merek non-Android TV (Samsung Tizen, LG webOS, ...); merek dicatat pada parameter saluran. */
enum class ChannelType { REMOTE_V2, BT_HID, IR, VENDOR_LAN }

enum class Health { OK, DEGRADED, FAILED }

/** Perintah abstrak; driver menerjemahkan ke protokolnya. [payload] tidak pernah dicatat ke log. */
class Command(val cap: Cap, val name: String, val payload: Any? = null)

sealed interface CommandResult {
    data object Ok : CommandResult
    data object Timeout : CommandResult
    data class Failed(val reason: String) : CommandResult
    data object Unsupported : CommandResult
}

interface TvDriver {
    val channel: ChannelType
    val capabilities: Set<Cap>
    /** Kesehatan koneksi menurut driver sendiri (mis. sesi Remote v2 tertutup = FAILED). */
    val health: kotlinx.coroutines.flow.StateFlow<Health>
    /** Tombol yang benar-benar bisa dikirim saluran ini; null = semua tombol yang kemampuannya didukung. Dipakai UI untuk alasan nonaktif yang akurat. */
    val supportedKeys: Set<RemoteKey>? get() = null
    suspend fun send(command: Command): CommandResult
}

/** Hasil pengiriman beserta saluran yang dipakai (FR-FB-002). */
data class Dispatch(
    val command: Command,
    val channel: ChannelType?,
    val result: CommandResult,
    /** true bila saluran yang dipakai bukan pilihan pertama menurut prioritas. */
    val fallback: Boolean,
)

/** Hierarki penyimpanan (FR-ROOM-001): Ruang > TV > Saluran. */
data class RoomModel(val id: Long, val name: String)
data class TvModel(
    val id: Long,
    val roomId: Long,
    val name: String,
    val brand: String,
    val os: String,
    val lastIp: String?,
    val macWifi: String?,
    val macLan: String?,
    val mdnsId: String?,
    val certFingerprint: String?,
)
data class ChannelConfig(
    val tvId: Long,
    val type: ChannelType,
    val priority: Int,
    val enabled: Boolean,
    val lastOkAtMs: Long?,
    val failCount: Int,
    val config: String?,
)

/** Tombol logis yang dipakai UI; setiap driver memetakannya ke protokolnya sendiri. */
enum class RemoteKey(val cap: Cap) {
    POWER(Cap.POWER_OFF), MUTE(Cap.VOLUME), VOL_UP(Cap.VOLUME), VOL_DOWN(Cap.VOLUME),
    UP(Cap.NAV), DOWN(Cap.NAV), LEFT(Cap.NAV), RIGHT(Cap.NAV), OK(Cap.NAV), BACK(Cap.NAV), HOME(Cap.NAV), MENU(Cap.NAV),
    PLAY_PAUSE(Cap.NAV), NEXT(Cap.NAV), PREVIOUS(Cap.NAV), CHANNEL_UP(Cap.NAV), CHANNEL_DOWN(Cap.NAV),
    REWIND(Cap.NAV), FAST_FORWARD(Cap.NAV), GUIDE(Cap.NAV), INPUT(Cap.NAV), INFO(Cap.NAV),
    // Tombol warna (TV siaran/teletext), pengaturan, dan stop; keycode Android: PROG_RED/GREEN/YELLOW/BLUE, SETTINGS, MEDIA_STOP.
    BACKSPACE(Cap.NAV), RED(Cap.NAV), GREEN(Cap.NAV), YELLOW(Cap.NAV), BLUE(Cap.NAV), SETTINGS(Cap.NAV), STOP(Cap.NAV),
    DIGIT_0(Cap.NAV), DIGIT_1(Cap.NAV), DIGIT_2(Cap.NAV), DIGIT_3(Cap.NAV), DIGIT_4(Cap.NAV),
    DIGIT_5(Cap.NAV), DIGIT_6(Cap.NAV), DIGIT_7(Cap.NAV), DIGIT_8(Cap.NAV), DIGIT_9(Cap.NAV);

    fun command() = Command(cap, name, this)
}

data class MouseMove(val dx: Int, val dy: Int, val buttons: Int = 0)

/** Perintah "nyalakan TV": tombol POWER dengan kemampuan POWER_ON (prioritasnya berbeda dari POWER_OFF). */
fun powerOnCommand() = Command(Cap.POWER_ON, RemoteKey.POWER.name, RemoteKey.POWER)
