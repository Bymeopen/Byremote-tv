package id.byremote.tv.controller.ui

/**
 * Satu perangkat Bluetooth di daftar pilihan TV. [majorClass] adalah kelas utama perangkat (BluetoothClass.Device.Major),
 * null bila tidak diketahui; TV dan perangkat audio/video memakai [BtPicker.MAJOR_AUDIO_VIDEO].
 */
data class BtDeviceItem(
    val address: String, val name: String?, val bonded: Boolean, val majorClass: Int? = null,
    /** Kelas perangkat Bluetooth lengkap (major+minor, `BluetoothClass.getDeviceClass()`), bila terbaca. */
    val deviceClass: Int? = null,
    /** Pilihan pengguna: perangkat ini dianggap jenis tertentu (mengalahkan tebakan otomatis). */
    val kindOverride: BtDeviceKind? = null,
) { val kind: BtDeviceKind get() = kindOverride ?: BtDeviceKinds.guess(name, majorClass, deviceClass) }

/** Jenis perangkat untuk ikon dan penamaan di daftar: TV, kotak TV, host (komputer), ponsel, audio, lainnya. */
enum class BtDeviceKind { TV, TV_BOX, HOST, PHONE, AUDIO, OTHER }

object BtDeviceKinds {
    // Kelas minor Audio/Video (Bluetooth Assigned Numbers, nilai BluetoothClass.Device.*).
    private const val SET_TOP_BOX = 0x0424
    private const val VIDEO_MONITOR = 0x0438
    private const val VIDEO_DISPLAY_AND_LOUDSPEAKER = 0x043C
    private val TV_NAME = Regex("""(?i)\b(tv|bravia|polytron|chromecast|android ?tv|google ?tv|fire ?tv)\b""")
    private val BOX_NAME = Regex("""(?i)\b(box|mi ?box|shield|stb|set.?top)\b""")

    /**
     * Tebakan dari kelas perangkat lalu nama. Nama dipakai karena banyak TV dan HP melaporkan kelas generik (log: "102 Polytron TV" terbaca sebagai headset).
     * Hanya tebakan; pengguna dapat menimpa lewat [BtDeviceItem.kindOverride].
     */
    fun guess(name: String?, majorClass: Int?, deviceClass: Int?): BtDeviceKind {
        when (deviceClass) {
            SET_TOP_BOX -> return BtDeviceKind.TV_BOX
            VIDEO_MONITOR, VIDEO_DISPLAY_AND_LOUDSPEAKER -> return BtDeviceKind.TV
        }
        if (name != null) {
            if (BOX_NAME.containsMatchIn(name)) return BtDeviceKind.TV_BOX
            if (TV_NAME.containsMatchIn(name)) return BtDeviceKind.TV
        }
        return when (majorClass) {
            0x0100 -> BtDeviceKind.HOST
            0x0200 -> BtDeviceKind.PHONE
            0x0400 -> BtDeviceKind.AUDIO
            else -> BtDeviceKind.OTHER
        }
    }
}

enum class BtPickError { PAIR_FAILED, CONNECT_FAILED, PEER_DROPPED }

/** Keadaan layar pemilih TV Bluetooth. */
data class BtPickerUi(
    val devices: List<BtDeviceItem> = emptyList(),
    val scanning: Boolean = false,
    /** Alamat perangkat yang sedang dipasangkan/disambung (daftar dikunci), null bila diam. */
    val busyAddress: String? = null,
    val needsScanPermission: Boolean = false,
    /** false di Android 11 ke bawah: pencarian butuh izin lokasi dan tidak ditawarkan (ADR 0012). */
    val scanAvailable: Boolean = true,
    val error: BtPickError? = null,
    /** Menunggu TV menyambung ke HP (mode TV yang memulai). */
    val waitingForTv: Boolean = false,
)

object BtPicker {
    const val MAJOR_AUDIO_VIDEO: Int = 0x0400

    /**
     * Daftar siap tampil: satu entri per alamat (hasil pindai tidak menimpa status "sudah dipasangkan"), nama tidak kosong
     * diutamakan, lalu TV (audio/video), lalu yang sudah dipasangkan, lalu urut nama.
     */
    fun arrange(items: List<BtDeviceItem>): List<BtDeviceItem> {
        val merged = LinkedHashMap<String, BtDeviceItem>()
        for (i in items) {
            val key = i.address.uppercase()
            val old = merged[key]
            merged[key] = if (old == null) i.copy(address = key, name = i.name?.takeIf { it.isNotBlank() }) else old.copy(
                name = old.name ?: i.name?.takeIf { it.isNotBlank() },
                bonded = old.bonded || i.bonded,
                majorClass = old.majorClass ?: i.majorClass,
                deviceClass = old.deviceClass ?: i.deviceClass,
                kindOverride = old.kindOverride ?: i.kindOverride,
            )
        }
        return merged.values.sortedWith(
            compareBy<BtDeviceItem> { it.name == null }
                .thenBy { it.majorClass != MAJOR_AUDIO_VIDEO }
                .thenBy { !it.bonded }
                .thenBy { it.name?.lowercase() ?: it.address },
        )
    }

    /** Tiga alamat terakhir ("..:A2:37:A1") untuk perangkat tanpa nama; alamat penuh tidak perlu tampil. */
    fun shortAddress(address: String): String = address.takeLast(8)
}

/**
 * Identitas perangkat Bluetooth untuk entri daftar: satu perangkat = satu entri. Alamat LE penerima acak dan bisa berganti (satu HP tampil sebagai
 * 5E:7B:0A… di LE dan A4:C7:88… di klasik), jadi nama perangkat ikut dipakai. Entri perangkat BERBEDA tidak boleh dipakai ulang (log 19 Des:
 * Xiaomi 17 masuk ke entri "102 Polytron TV (Bluetooth)").
 */
object BtPeerIdentity {
    data class Candidate(val id: Long, val name: String, val macs: Set<String>)

    /** Id entri yang cocok dengan alamat atau nama perangkat, atau null bila perangkat ini baru. [suffix] = akhiran nama entri, mis. " (Bluetooth)". */
    fun find(candidates: List<Candidate>, address: String, peerName: String?, suffix: String = " (Bluetooth)"): Long? {
        candidates.firstOrNull { c -> c.macs.any { it.equals(address, ignoreCase = true) } }?.let { return it.id }
        val wanted = peerName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return candidates.firstOrNull { c -> c.name.trim().removeSuffix(suffix.trim()).trim().equals(wanted, ignoreCase = true) }?.id
    }
}
