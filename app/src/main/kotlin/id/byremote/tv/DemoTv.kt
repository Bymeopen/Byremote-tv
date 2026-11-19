package id.byremote.tv

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.TvDriver
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Mode uji khusus DEBUG: TV palsu supaya seluruh layar dan kontrol bisa dicoba di HP tanpa TV. Tidak membuka jaringan atau Bluetooth;
 * setiap perintah hanya tercatat di log (`demo_send`) dan dijawab Ok setelah jeda singkat. Saluran bisa dimatikan dan pengiriman
 * bisa digagalkan dari panel uji untuk memeriksa banner, fallback, dan pesan galat. Bukan bukti perilaku TV nyata.
 */
class DemoTv(private val log: DiagLog) {
    val failSends = MutableStateFlow(false)
    private val up = MutableStateFlow(ChannelType.entries.associateWith { true })
    val channelsUp: StateFlow<Map<ChannelType, Boolean>> = up.asStateFlow()

    val drivers: Map<ChannelType, DemoTvDriver> = mapOf(
        ChannelType.REMOTE_V2 to DemoTvDriver(ChannelType.REMOTE_V2, Cap.entries.toSet() - Cap.MOUSE - Cap.VOICE, this),
        ChannelType.BT_HID to DemoTvDriver(ChannelType.BT_HID, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.TEXT, Cap.MOUSE), this),
        ChannelType.IR to DemoTvDriver(ChannelType.IR, setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.POWER_ON), this),
    )

    fun setChannelUp(type: ChannelType, value: Boolean) {
        up.value = up.value + (type to value)
        drivers.getValue(type).setHealth(if (value) Health.OK else Health.FAILED)
        log.log("demo_channel", mapOf("channel" to type, "up" to value))
    }

    internal fun record(channel: ChannelType, command: Command, failed: Boolean) =
        log.log("demo_send", mapOf("channel" to channel, "cap" to command.cap, "failed" to failed), LogLevel.DEBUG) // nama perintah/isi tidak dicatat

    companion object { const val MDNS_ID = "demo-tv" }
}

class DemoTvDriver(override val channel: ChannelType, override val capabilities: Set<Cap>, private val demo: DemoTv) : TvDriver {
    private val mutableHealth = MutableStateFlow(Health.OK)
    override val health: StateFlow<Health> get() = mutableHealth.asStateFlow()
    override val supportedKeys: Set<RemoteKey>? = null
    fun setHealth(h: Health) { mutableHealth.value = h }

    override suspend fun send(command: Command): CommandResult {
        delay(SEND_DELAY_MS)
        val failed = demo.failSends.value || mutableHealth.value == Health.FAILED
        demo.record(channel, command, failed)
        return if (failed) CommandResult.Failed("demo") else CommandResult.Ok
    }

    private companion object { const val SEND_DELAY_MS = 60L }
}
