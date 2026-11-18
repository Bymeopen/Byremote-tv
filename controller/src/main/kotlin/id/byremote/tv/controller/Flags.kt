package id.byremote.tv.controller

/** Fitur eksperimental; mati default di build stabil (FR-SET-002). */
enum class Experimental { WAKE_PORT_6465, COMPANION_DEVICE_MANAGER }

/** Kill switch per driver dan flag eksperimental; tanpa server (§9.2). */
data class DriverFlags(
    val enabledChannels: Set<ChannelType> = ChannelType.entries.toSet(),
    val experimental: Set<Experimental> = emptySet(),
) {
    fun isEnabled(channel: ChannelType) = channel in enabledChannels
    fun isOn(feature: Experimental) = feature in experimental
    fun withChannel(channel: ChannelType, enabled: Boolean) =
        copy(enabledChannels = if (enabled) enabledChannels + channel else enabledChannels - channel)

    companion object {
        /** Build stabil: semua saluran aktif, semua fitur eksperimental mati. */
        val STABLE = DriverFlags()
    }
}
