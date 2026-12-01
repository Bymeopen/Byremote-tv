package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.Cap
import id.byremote.tv.controller.ChannelType
import id.byremote.tv.controller.Command
import id.byremote.tv.controller.CommandResult
import id.byremote.tv.controller.Health
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.controller.TvDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Driver untuk TV non-Android yang dikontrol lewat jaringan (Samsung Tizen, LG webOS). Sambungan [VendorLink] dipasang oleh manajer sesi
 * (satu sambungan per percobaan sambung); tanpa sambungan driver berstatus FAILED. Hanya navigasi, volume, dan daya (mati): protokol merek
 * tidak dipakai untuk teks, suara, atau peluncuran aplikasi di versi ini.
 */
class VendorTvDriver(private val fallbackKeys: Set<RemoteKey> = emptySet()) : TvDriver {
    override val channel = ChannelType.VENDOR_LAN
    override val capabilities = setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF)
    private val mutableHealth = MutableStateFlow(Health.FAILED)
    override val health: StateFlow<Health> get() = mutableHealth
    @Volatile private var link: VendorLink? = null

    override val supportedKeys: Set<RemoteKey> get() = link?.supportedKeys ?: fallbackKeys

    fun attach(newLink: VendorLink) { link?.takeIf { it !== newLink }?.close(); link = newLink; mutableHealth.value = Health.DEGRADED }
    fun markReady() { mutableHealth.value = Health.OK }
    fun markDown() { mutableHealth.value = Health.FAILED }
    fun detach() { link?.close(); link = null; mutableHealth.value = Health.FAILED }

    override suspend fun send(command: Command): CommandResult {
        val l = link ?: return CommandResult.Failed("tidak ada sambungan")
        val key = command.payload as? RemoteKey ?: return CommandResult.Unsupported
        if (key !in l.supportedKeys) return CommandResult.Unsupported
        return when (command.cap) {
            Cap.NAV, Cap.VOLUME, Cap.POWER_OFF -> if (l.press(key)) CommandResult.Ok else CommandResult.Failed("tombol tidak terkirim")
            else -> CommandResult.Unsupported
        }
    }
}
