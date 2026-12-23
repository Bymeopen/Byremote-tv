package id.byremote.tv.protocol

/** Frame rusak: panjang varint tidak valid atau melebihi batas. Aliran tidak dapat disinkronkan ulang. */
class FrameCorruptException(message: String) : Exception(message)

/** Pembingkaian pesan: awalan panjang varint (protobuf) diikuti muatan. */
object Framing {
    /** Batas pengaman. Chunk suara terbesar yang dikirim 20 KiB, jadi 1 MiB sangat longgar. */
    const val MAX_FRAME_BYTES: Int = 1 shl 20

    private const val VARINT_MAX_BYTES = 5

    fun encode(payload: ByteArray): ByteArray {
        require(payload.size <= MAX_FRAME_BYTES) { "payload melebihi MAX_FRAME_BYTES" }
        val out = java.io.ByteArrayOutputStream(payload.size + VARINT_MAX_BYTES)
        var v = payload.size
        while (v >= 0x80) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v)
        out.write(payload)
        return out.toByteArray()
    }
}

/**
 * Pemecah aliran byte menjadi frame utuh. Data dapat terbelah di mana saja,
 * termasuk di tengah varint, atau berisi beberapa frame sekaligus.
 */
class FrameDecoder {
    private var buffer = ByteArray(0)

    /** @throws FrameCorruptException bila awalan panjang rusak; decoder tidak boleh dipakai lagi. */
    fun feed(data: ByteArray): List<ByteArray> {
        if (data.isEmpty()) return emptyList()
        buffer += data
        val frames = ArrayList<ByteArray>()
        var pos = 0
        while (pos < buffer.size) {
            var length = 0L
            var shift = 0
            var idx = pos
            var complete = false
            while (idx < buffer.size) {
                val b = buffer[idx++].toInt() and 0xFF
                length = length or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) {
                    complete = true
                    break
                }
                shift += 7
                if (shift >= 7 * 5) throw FrameCorruptException("varint panjang melebihi 5 byte")
            }
            if (!complete) break
            if (length > Framing.MAX_FRAME_BYTES) throw FrameCorruptException("panjang frame $length tidak valid")
            if (buffer.size - idx < length) break
            frames += buffer.copyOfRange(idx, idx + length.toInt())
            pos = idx + length.toInt()
        }
        buffer = buffer.copyOfRange(pos, buffer.size)
        return frames
    }
}
