package id.byremote.tv.protocol

import java.math.BigInteger
import java.security.MessageDigest

/** Kunci publik RSA satu pihak (modulus dan eksponen). */
data class RsaPublic(val modulus: BigInteger, val exponent: BigInteger)

sealed interface SecretResult {
    /** Kode lolos pemeriksaan checksum lokal; [secret] adalah hash penuh yang dikirim ke TV. */
    class Accepted(val secret: ByteArray) : SecretResult
    /** Bukan tepat 6 karakter heksadesimal. */
    data object BadFormat : SecretResult
    /** Byte pertama hash tidak cocok dengan 2 karakter pertama kode: kode salah. */
    data object ChecksumMismatch : SecretResult
}

/**
 * Perhitungan rahasia pairing Remote v2 (ditulis dari deskripsi protokol publik, clean-room):
 * SHA-256(klien.modulus ‖ klien.eksponen ‖ server.modulus ‖ server.eksponen ‖ bytes(kode[2:])),
 * semua bilangan sebagai big-endian tanpa byte tanda. Byte pertama hash harus sama dengan kode[0:2].
 */
object PairingSecret {
    const val CODE_LENGTH: Int = 6

    fun isHexCode(code: String): Boolean =
        code.length == CODE_LENGTH && code.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

    fun evaluate(code: String, client: RsaPublic, server: RsaPublic): SecretResult {
        if (!isHexCode(code)) return SecretResult.BadFormat
        val digest = MessageDigest.getInstance("SHA-256").apply {
            update(unsignedBytes(client.modulus))
            update(unsignedBytes(client.exponent))
            update(unsignedBytes(server.modulus))
            update(unsignedBytes(server.exponent))
            update(code.substring(2).chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        }.digest()
        val expectedFirst = code.substring(0, 2).toInt(16)
        return if ((digest[0].toInt() and 0xFF) == expectedFirst) SecretResult.Accepted(digest)
        else SecretResult.ChecksumMismatch
    }

    /** Big-endian minimal tanpa byte tanda; nol menjadi array kosong. */
    internal fun unsignedBytes(value: BigInteger): ByteArray {
        require(value.signum() >= 0) { "bilangan negatif tidak didukung" }
        val raw = value.toByteArray()
        return if (raw.size > 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size)
        else if (value.signum() == 0) ByteArray(0) else raw
    }
}
