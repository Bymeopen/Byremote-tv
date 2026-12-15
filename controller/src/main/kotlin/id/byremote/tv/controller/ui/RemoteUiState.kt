package id.byremote.tv.controller.ui

import id.byremote.tv.controller.Availability
import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelStatus
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.ControlAvailability
import id.byremote.tv.controller.DisabledReason
import id.byremote.tv.controller.RemoteKey

/** WIFI_BLUETOOTH: satu TV, dua jalur (Wi-Fi dan Bluetooth) tersambung bersamaan; ditampilkan sebagai satu hubungan. */
enum class ChipKind { WIFI, BLUETOOTH, WIFI_BLUETOOTH, IR, CONNECTING, DISCONNECTED }

/** Banner satu baris saat terputus; [irAlternative] menawarkan "Pakai IR". */
/** [attempt] = percobaan sambung ulang yang baru gagal (0 = belum ada info); [retryAtElapsedMs] = kapan percobaan berikutnya (SystemClock.elapsedRealtime), null bila tidak diketahui. */
/** [bleWaiting]: satu-satunya saluran adalah Bluetooth LE yang belum disambung penerima; yang menyambung adalah perangkat penerima, jadi "Sambungkan" (Wi-Fi) tidak berlaku. */
data class ConnectionBanner(val irAlternative: Boolean, val attempt: Int = 0, val retryAtElapsedMs: Long? = null, val phoneOffWifi: Boolean = false, val bleWaiting: Boolean = false,
    /** Ada saluran Bluetooth HID aktif: tawarkan "Tampil di TV" (HP didaftarkan dan dibuat terlihat bagi TV yang sedang mencari aksesori). */
    val btDiscoverable: Boolean = false)

data class ControlState(val enabled: Boolean, val reason: DisabledReason?, val via: ChannelType?)

data class VolumeLevel(val level: Int, val max: Int, val muted: Boolean)

/**
 * Keadaan layar Remote yang diturunkan murni dari saluran: chip saluran, banner terputus, status tiap tombol/kemampuan,
 * dan bilah level volume (hanya bila TV melaporkannya, yaitu lewat Remote v2).
 */
data class RemoteUiState(
    val chip: ChipKind,
    val banner: ConnectionBanner?,
    val keys: Map<RemoteKey, ControlState>,
    val capabilities: Map<Cap, ControlState>,
    val volume: VolumeLevel?,
    val currentApp: String?,
) {
    fun key(k: RemoteKey): ControlState = keys.getValue(k)
    fun cap(c: Cap): ControlState = capabilities.getValue(c)

    companion object {
        fun from(statuses: List<ChannelStatus>, activeNav: ChannelType?, volume: VolumeLevel?, currentApp: String?, connecting: Boolean = false, reconnectAttempt: Int = 0, retryAtElapsedMs: Long? = null, phoneOnWifi: Boolean = true, bleTransport: Boolean = false): RemoteUiState {
            fun state(a: Availability) = when (a) {
                is Availability.Enabled -> ControlState(true, null, a.channel)
                is Availability.Disabled -> ControlState(false, a.reason, null)
            }
            val keys = RemoteKey.entries.associateWith { state(ControlAvailability.resolve(it, statuses)) }
            val caps = Cap.entries.associateWith { state(ControlAvailability.resolve(it, null, statuses)) }
            val connected = statuses.filter { it.connected }
            val chip = when {
                connected.isEmpty() && connecting -> ChipKind.CONNECTING
                connected.isEmpty() -> ChipKind.DISCONNECTED
                connected.any { it.type == ChannelType.REMOTE_V2 || it.type == ChannelType.VENDOR_LAN } && connected.any { it.type == ChannelType.BT_HID } -> ChipKind.WIFI_BLUETOOTH
                else -> when (activeNav?.takeIf { t -> connected.any { it.type == t } } ?: connected.first().type) {
                    ChannelType.REMOTE_V2, ChannelType.VENDOR_LAN -> ChipKind.WIFI
                    ChannelType.BT_HID -> ChipKind.BLUETOOTH
                    ChannelType.IR -> ChipKind.IR
                }
            }
            val banner = if (connected.isEmpty() && !connecting) ConnectionBanner(attempt = reconnectAttempt, retryAtElapsedMs = retryAtElapsedMs, phoneOffWifi = !phoneOnWifi, bleWaiting = bleTransport && statuses.any { it.type == ChannelType.BT_HID && it.enabled } && statuses.none { it.type != ChannelType.BT_HID && it.enabled && it.capabilities.isNotEmpty() }, irAlternative = statuses.any { it.type == ChannelType.IR && it.enabled && it.capabilities.isNotEmpty() }, btDiscoverable = statuses.any { it.type == ChannelType.BT_HID && it.enabled && it.capabilities.isNotEmpty() }) else null
            val v2Connected = connected.any { it.type == ChannelType.REMOTE_V2 }
            return RemoteUiState(chip, banner, keys, caps, volume.takeIf { v2Connected }, currentApp.takeIf { v2Connected })
        }
    }
}
