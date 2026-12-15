package id.byremote.tv.driver.ir

import java.util.Base64

/**
 * Dekoder format IR Broadlink (dipakai basis data SmartIR): `0x26`, byte pengulangan, panjang data (2 byte little-endian), lalu durasi
 * bergantian menyala/mati dalam satuan 2^-15 detik (≈30,5176 µs); durasi ≥256 satuan ditulis `0x00` + 2 byte big-endian.
 * Pembawa tidak ada di format ini; 38 kHz dipakai (standar remote AC). Diverifikasi pada data nyata: header ≈ 9 ms + 4,5 ms.
 */
object BroadlinkIr {
    const val CARRIER_HZ = 38_000
    private const val US_PER_TICK = 1_000_000.0 / 32768.0

    /** Durasi dalam mikrodetik (diawali menyala), atau null bila bukan format Broadlink IR yang valid. */
    fun decode(base64: String): IntArray? {
        // Berkas SmartIR kadang berpadding '=' yang salah panjang (mis. LG 1067): buang padding, perbaiki panjang, lalu dekode tanpa padding.
        val clean = base64.filterNot { it.isWhitespace() || it == '=' }.let { if (it.length % 4 == 1) it.dropLast(1) else it }
        val bytes = try { Base64.getDecoder().decode(clean) } catch (_: IllegalArgumentException) { return null }
        if (bytes.size < 6 || bytes[0] != 0x26.toByte()) return null
        val declared = (bytes[2].toInt() and 0xFF) or ((bytes[3].toInt() and 0xFF) shl 8)
        val end = minOf(bytes.size, 4 + declared)
        val out = ArrayList<Int>()
        var i = 4
        while (i < end) {
            var v = bytes[i++].toInt() and 0xFF
            if (v == 0) {
                if (i + 1 >= end) break // escape terpotong di ujung data: abaikan sisanya (ada berkas dengan panjang tertulis meleset)
                v = ((bytes[i].toInt() and 0xFF) shl 8) or (bytes[i + 1].toInt() and 0xFF); i += 2
            }
            out += Math.round(v * US_PER_TICK).toInt()
        }
        // Penutup 0x0d 0x05 (akhir data) di beberapa berkas dibaca sebagai jeda panjang; dibiarkan, pola tetap valid.
        return if (out.size >= 2) out.toIntArray() else null
    }

    fun pattern(base64: String): IrPattern? = decode(base64)?.let { IrPattern(CARRIER_HZ, it) }
}
