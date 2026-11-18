package id.byremote.tv.controller

/** Keadaan satu saluran untuk keperluan UI. [keys] null = semua tombol yang kemampuannya didukung. */
data class ChannelStatus(
    val type: ChannelType,
    val capabilities: Set<Cap>,
    val keys: Set<RemoteKey>?,
    val health: Health,
    /** false bila dimatikan lewat kill switch/Pengaturan. */
    val enabled: Boolean,
) {
    val connected: Boolean get() = enabled && health != Health.FAILED
    fun supports(cap: Cap, key: RemoteKey?): Boolean = enabled && cap in capabilities && (key == null || keys == null || key in keys)
}

/** Alasan kontrol nonaktif; UI memetakannya ke string (tanpa teks keras di logika). */
enum class DisabledReason {
    /** Tidak ada saluran yang terhubung: tampilkan banner "Sambungkan ulang". */
    NOT_CONNECTED,
    /** Hanya tersedia lewat jaringan (aplikasi, suara). */
    NEEDS_WIFI,
    /** Hanya tersedia lewat Bluetooth HID (mouse). */
    NEEDS_BLUETOOTH,
    /** Satu-satunya saluran terhubung adalah IR, yang tidak bisa mengirim teks. */
    TEXT_NOT_ON_IR,
    /** Menyalakan TV tidak bisa lewat saluran yang terhubung (mis. hanya Bluetooth). */
    POWER_ON_UNAVAILABLE,
    /** Saluran IR terhubung tetapi kode tombol ini belum ada. */
    IR_CODE_MISSING,
    /** Saluran terhubung tidak mendukung tombol ini (mis. kanal lewat Bluetooth). */
    KEY_UNAVAILABLE,
}

sealed interface Availability {
    /** Dapat dikirim; [channel] = saluran yang akan dipakai menurut prioritas. */
    data class Enabled(val channel: ChannelType) : Availability
    data class Disabled(val reason: DisabledReason) : Availability
}

/**
 * Menurunkan ketersediaan kontrol dari kemampuan saluran (PRD §10: kontrol tidak disembunyikan diam-diam; nonaktif + alasan).
 * Aturan murni tanpa Android sehingga dapat diuji lengkap.
 */
object ControlAvailability {
    fun resolve(cap: Cap, key: RemoteKey?, statuses: List<ChannelStatus>, priorities: Map<Cap, List<ChannelType>> = DefaultPriorities.ALL): Availability {
        val byType = statuses.associateBy { it.type }
        val order = priorities[cap].orEmpty()
        order.firstNotNullOfOrNull { t -> byType[t]?.takeIf { it.connected && it.supports(cap, key) } }
            ?.let { return Availability.Enabled(it.type) }

        val connected = statuses.filter { it.connected }
        if (connected.isEmpty()) return Availability.Disabled(DisabledReason.NOT_CONNECTED)
        // Saluran yang mendukungnya ada tetapi tidak terhubung: bagi pengguna itu "terputus", bukan "tidak didukung".
        if (order.any { t -> byType[t]?.let { it.enabled && it.supports(cap, key) } == true }) return Availability.Disabled(DisabledReason.NOT_CONNECTED)

        val irConnected = connected.any { it.type == ChannelType.IR }
        return Availability.Disabled(
            when (cap) {
                Cap.APP_LAUNCH, Cap.VOICE, Cap.STATUS -> DisabledReason.NEEDS_WIFI
                Cap.MOUSE -> DisabledReason.NEEDS_BLUETOOTH
                Cap.TEXT -> if (connected.all { it.type == ChannelType.IR }) DisabledReason.TEXT_NOT_ON_IR else DisabledReason.NEEDS_WIFI
                Cap.POWER_ON -> DisabledReason.POWER_ON_UNAVAILABLE
                Cap.NAV, Cap.VOLUME, Cap.POWER_OFF -> if (irConnected) DisabledReason.IR_CODE_MISSING else DisabledReason.KEY_UNAVAILABLE
            },
        )
    }

    fun resolve(key: RemoteKey, statuses: List<ChannelStatus>) = resolve(key.cap, key, statuses)
}
