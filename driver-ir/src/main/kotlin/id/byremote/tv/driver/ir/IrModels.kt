package id.byremote.tv.driver.ir

/** Pola IR siap kirim: durasi dalam mikrodetik, bergantian menyala/mati dan diawali menyala. */
class IrPattern(val carrierHz: Int, val durationsUs: IntArray) {
    val totalUs: Long get() = durationsUs.sumOf { it.toLong() }

    override fun equals(other: Any?) = other is IrPattern && carrierHz == other.carrierHz && durationsUs.contentEquals(other.durationsUs)
    override fun hashCode() = 31 * carrierHz + durationsUs.contentHashCode()
    override fun toString() = "IrPattern(${carrierHz}Hz, ${durationsUs.size} durasi, ${totalUs}µs)"

    companion object {
        /** `ConsumerIrManager` hanya mengirim pola < 2 detik [Fakta, dokumentasi Android]. */
        const val MAX_TOTAL_US: Long = 2_000_000
    }
}

/** Sinyal dari berkas `.ir` sebelum dikonversi. */
sealed interface IrSignal {
    val name: String

    /** Sinyal terurai: alamat/perintah little-endian dari 4 byte heksadesimal. */
    data class Parsed(override val name: String, val protocol: String, val address: Long, val command: Long) : IrSignal

    data class Raw(override val name: String, val frequencyHz: Int, val dutyCycle: Double, val durationsUs: IntArray) : IrSignal {
        override fun equals(other: Any?) = other is Raw && name == other.name && frequencyHz == other.frequencyHz &&
            dutyCycle == other.dutyCycle && durationsUs.contentEquals(other.durationsUs)
        override fun hashCode() = 31 * (31 * name.hashCode() + frequencyHz) + durationsUs.contentHashCode()
    }
}

sealed interface EncodeResult {
    class Encoded(val pattern: IrPattern) : EncodeResult
    /** Protokol dikenal Flipper tetapi belum diimplementasikan: ditolak dengan pesan (FR-IR-005). */
    data class Unsupported(val protocol: String) : EncodeResult
    data class Invalid(val reason: String) : EncodeResult
}
