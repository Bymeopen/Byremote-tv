package id.byremote.tv.controller.ui

/**
 * Satu perangkat Bluetooth di daftar pilihan TV. [majorClass] adalah kelas utama perangkat (BluetoothClass.Device.Major),
 * null bila tidak diketahui; TV dan perangkat audio/video memakai [BtPicker.MAJOR_AUDIO_VIDEO].
 */
data class BtDeviceItem(val address: String, val name: String?, val bonded: Boolean, val majorClass: Int? = null)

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
