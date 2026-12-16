package id.byremote.tv.driver.atv.adb

import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPrivateCrtKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAPublicKeySpec
import java.util.Base64

/**
 * Kunci RSA-2048 untuk autentikasi ADB. ADB tidak memakai TLS di sini: TV mengirim token 20 byte, klien menandatanganinya (RSA PKCS#1 v1.5 atas
 * DigestInfo SHA-1 yang sudah berisi token), dan kunci publik dikirim dalam format "androidpubkey" supaya TV menampilkan dialog "Izinkan debugging?".
 */
class AdbKey private constructor(private val priv: RSAPrivateCrtKey, private val pub: RSAPublicKey) {
    /** PKCS#8 (untuk disimpan terenkripsi oleh pemanggil). */
    fun pkcs8(): ByteArray = priv.encoded

    /** Tanda tangan token AUTH (20 byte). */
    fun signToken(token: ByteArray): ByteArray {
        require(token.size == TOKEN_BYTES) { "token ADB harus 20 byte" }
        return Signature.getInstance("NONEwithRSA").run { initSign(priv); update(SHA1_DIGEST_INFO_PREFIX + token); sign() }
    }

    /** Isi pesan AUTH tipe RSAPUBLICKEY: struct androidpubkey dalam Base64, spasi, label, NUL. */
    fun publicKeyMessage(label: String = "byremote@android"): ByteArray =
        Base64.getEncoder().encode(androidPublicKey(pub)) + " $label".toByteArray(Charsets.US_ASCII) + byteArrayOf(0)

    companion object {
        const val TOKEN_BYTES = 20
        private const val MODULUS_BYTES = 256
        private val SHA1_DIGEST_INFO_PREFIX = byteArrayOf(0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14)

        fun generate(): AdbKey = from(KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().private as RSAPrivateCrtKey)

        fun fromPkcs8(bytes: ByteArray): AdbKey = from(KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(bytes)) as RSAPrivateCrtKey)

        private fun from(priv: RSAPrivateCrtKey): AdbKey {
            require(priv.modulus.bitLength() in 2041..2048) { "hanya RSA-2048 yang didukung ADB" }
            return AdbKey(priv, KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(priv.modulus, priv.publicExponent)) as RSAPublicKey)
        }

        /**
         * struct RSAPublicKey (libcrypto_utils/android_pubkey.c): uint32 jumlah kata (64), n0inv = -n^-1 mod 2^32, n (little-endian, 64 kata),
         * rr = (2^2048)^2 mod n (little-endian, 64 kata), eksponen uint32. Total 524 byte.
         */
        internal fun androidPublicKey(pub: RSAPublicKey): ByteArray {
            val n = pub.modulus
            val words = MODULUS_BYTES / 4
            val two32 = BigInteger.ONE.shiftLeft(32)
            val n0inv = two32.subtract(n.mod(two32).modInverse(two32)).mod(two32)
            val rr = BigInteger.ONE.shiftLeft(2048).pow(2).mod(n)
            val out = java.nio.ByteBuffer.allocate(4 + 4 + MODULUS_BYTES + MODULUS_BYTES + 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            out.putInt(words); out.putInt(n0inv.toLong().toInt())
            out.put(littleEndian(n)); out.put(littleEndian(rr)); out.putInt(pub.publicExponent.toInt())
            return out.array()
        }

        private fun littleEndian(v: BigInteger): ByteArray {
            val be = v.toByteArray().let { if (it.size > MODULUS_BYTES) it.copyOfRange(it.size - MODULUS_BYTES, it.size) else it } // buang byte tanda
            val padded = ByteArray(MODULUS_BYTES).also { System.arraycopy(be, 0, it, MODULUS_BYTES - be.size, be.size) }
            return padded.reversedArray()
        }
    }
}
