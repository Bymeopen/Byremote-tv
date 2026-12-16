package id.byremote.tv.driver.atv.adb

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Pesan ADB: header 24 byte little-endian (perintah, arg0, arg1, panjang data, checksum data, perintah xor 0xFFFFFFFF) lalu data. */
class AdbMessage(val command: Int, val arg0: Int, val arg1: Int, val data: ByteArray = ByteArray(0)) {
    override fun toString() = "AdbMessage(${commandName(command)}, $arg0, $arg1, ${data.size}B)"

    companion object {
        const val A_SYNC = 0x434e5953
        const val A_CNXN = 0x4e584e43
        const val A_AUTH = 0x48545541
        const val A_OPEN = 0x4e45504f
        const val A_OKAY = 0x59414b4f
        const val A_CLSE = 0x45534c43
        const val A_WRTE = 0x45545257

        const val VERSION = 0x01000000
        const val AUTH_TOKEN = 1
        const val AUTH_SIGNATURE = 2
        const val AUTH_RSAPUBLICKEY = 3
        /** Batas data satu pesan yang kita terima; TV boleh menurunkannya. */
        const val MAX_DATA = 256 * 1024
        private const val HEADER = 24

        fun commandName(c: Int) = when (c) { A_CNXN -> "CNXN"; A_AUTH -> "AUTH"; A_OPEN -> "OPEN"; A_OKAY -> "OKAY"; A_CLSE -> "CLSE"; A_WRTE -> "WRTE"; A_SYNC -> "SYNC"; else -> "0x%08x".format(c) }

        fun checksum(data: ByteArray): Int { var s = 0; for (b in data) s += b.toInt() and 0xFF; return s }

        fun encode(m: AdbMessage): ByteArray {
            val bb = ByteBuffer.allocate(HEADER + m.data.size).order(ByteOrder.LITTLE_ENDIAN)
            bb.putInt(m.command).putInt(m.arg0).putInt(m.arg1).putInt(m.data.size).putInt(checksum(m.data)).putInt(m.command xor -1).put(m.data)
            return bb.array()
        }

        fun write(out: OutputStream, m: AdbMessage) { out.write(encode(m)); out.flush() }

        /** @throws IOException bila magic salah, data terlalu besar, atau checksum tidak cocok. EOF → [java.io.EOFException]. */
        fun read(input: InputStream, maxData: Int = MAX_DATA): AdbMessage {
            val h = ByteBuffer.wrap(readFully(input, HEADER)).order(ByteOrder.LITTLE_ENDIAN)
            val cmd = h.int; val a0 = h.int; val a1 = h.int; val len = h.int; val crc = h.int; val magic = h.int
            if (magic != (cmd xor -1)) throw IOException("magic ADB salah untuk ${commandName(cmd)}")
            if (len < 0 || len > maxData) throw IOException("panjang data ADB tidak wajar: $len")
            val data = if (len == 0) ByteArray(0) else readFully(input, len)
            // Versi >= 0x01000001 membolehkan checksum 0; kita hanya menolak yang jelas salah (bukan 0 dan tidak cocok).
            if (crc != 0 && crc != checksum(data)) throw IOException("checksum ADB tidak cocok untuk ${commandName(cmd)}")
            return AdbMessage(cmd, a0, a1, data)
        }

        private fun readFully(input: InputStream, n: Int): ByteArray {
            val buf = ByteArray(n); var off = 0
            while (off < n) { val r = input.read(buf, off, n - off); if (r < 0) throw java.io.EOFException("koneksi ADB ditutup"); off += r }
            return buf
        }
    }
}
