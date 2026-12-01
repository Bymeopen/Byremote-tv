package id.byremote.tv.driver.atv

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Identitas klien TLS berbasis kunci RSA biasa (di memori), seperti klien Remote v2 lain yang terbukti berfungsi.
 *
 * Alasan (ADR 0013): pada uji nyata, tanda tangan RSA dengan kunci Android Keystore gagal di jabat tangan TLS ke TV
 * (galat BoringSSL kelompok RSA, `error:04…`, dalam 70 ms, TLS 1.2 maupun 1.3), sedangkan tanpa sertifikat klien TV menjawab alert
 * TLS yang sah. Kunci perangkat lunak menghindari jalur penandatanganan Keystore; penyimpanannya dienkripsi oleh kunci
 * Keystore (lihat AndroidCredentialStore).
 */
object SoftwareIdentity {
    private const val KEY_BITS = 2048
    private const val CLOCK_SKEW_MS = 24L * 60 * 60 * 1000
    private const val VALIDITY_MS = 20L * 365 * 24 * 60 * 60 * 1000

    /** Membuat kunci RSA 2048 dan sertifikat self-signed (SHA256withRSA) untuk [commonName]. */
    fun generate(commonName: String = "Byremote TV", now: Long = System.currentTimeMillis()): ClientIdentity {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_BITS, SecureRandom()) }.generateKeyPair()
        return ClientIdentity(pair.private, SelfSignedCertificate.create(pair, commonName, Date(now - CLOCK_SKEW_MS), Date(now + VALIDITY_MS)))
    }

    /** Serialisasi untuk disimpan terenkripsi: PKCS#8 + sertifikat DER, masing-masing diawali panjang 4 byte. */
    fun encode(identity: ClientIdentity): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { d ->
            val key = identity.privateKey.encoded ?: throw java.security.KeyStoreException("kunci tidak dapat diekspor")
            d.writeInt(key.size); d.write(key)
            val cert = identity.certificate.encoded
            d.writeInt(cert.size); d.write(cert)
        }
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): ClientIdentity = DataInputStream(ByteArrayInputStream(bytes)).use { d ->
        val key = ByteArray(d.readInt().also { require(it in 1..16_384) }).also { d.readFully(it) }
        val cert = ByteArray(d.readInt().also { require(it in 1..16_384) }).also { d.readFully(it) }
        val privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(key))
        val certificate = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(cert)) as X509Certificate
        ClientIdentity(privateKey, certificate)
    }
}

/** Pembuat sertifikat X.509 v3 self-signed minimal (tanpa ekstensi) dengan DER tulisan tangan: tanpa pustaka tambahan. */
object SelfSignedCertificate {
    private val SHA256_WITH_RSA = oid("1.2.840.113549.1.1.11")
    private val COMMON_NAME = oid("2.5.4.3")

    fun create(pair: KeyPair, commonName: String, notBefore: Date, notAfter: Date, serial: BigInteger = BigInteger(64, SecureRandom()).abs().add(BigInteger.ONE)): X509Certificate {
        val algorithm = seq(SHA256_WITH_RSA, NULL)
        val name = seq(set(seq(COMMON_NAME, tlv(0x0C, commonName.toByteArray(Charsets.UTF_8)))))
        val tbs = seq(
            tlv(0xA0, tlv(0x02, byteArrayOf(2))), // versi 3
            tlv(0x02, serial.toByteArray()),
            algorithm,
            name,
            seq(time(notBefore), time(notAfter)),
            name,
            pair.public.encoded, // SubjectPublicKeyInfo sudah DER
        )
        val signature = Signature.getInstance("SHA256withRSA").apply { initSign(pair.private); update(tbs) }.sign()
        val der = seq(tbs, algorithm, tlv(0x03, byteArrayOf(0) + signature))
        return CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(der)) as X509Certificate
    }

    private val NULL = byteArrayOf(0x05, 0x00)

    private fun seq(vararg parts: ByteArray) = tlv(0x30, parts.fold(ByteArray(0)) { a, b -> a + b })
    private fun set(vararg parts: ByteArray) = tlv(0x31, parts.fold(ByteArray(0)) { a, b -> a + b })

    private fun tlv(tag: Int, content: ByteArray): ByteArray {
        val len = content.size
        val header = when {
            len < 0x80 -> byteArrayOf(tag.toByte(), len.toByte())
            len < 0x100 -> byteArrayOf(tag.toByte(), 0x81.toByte(), len.toByte())
            len < 0x10000 -> byteArrayOf(tag.toByte(), 0x82.toByte(), (len shr 8).toByte(), len.toByte())
            else -> error("terlalu panjang")
        }
        return header + content
    }

    private fun oid(dotted: String): ByteArray {
        val parts = dotted.split('.').map { it.toLong() }
        val body = ByteArrayOutputStream()
        body.write((parts[0] * 40 + parts[1]).toInt())
        for (p in parts.drop(2)) {
            val groups = ArrayList<Int>()
            var v = p
            do { groups += (v and 0x7F).toInt(); v = v shr 7 } while (v > 0)
            for (i in groups.indices.reversed()) body.write(groups[i] or if (i > 0) 0x80 else 0)
        }
        return tlv(0x06, body.toByteArray())
    }

    /** UTCTime sampai tahun 2049, GeneralizedTime sesudahnya (aturan RFC 5280). */
    private fun time(d: Date): ByteArray {
        val utc = TimeZone.getTimeZone("UTC")
        val year = java.util.Calendar.getInstance(utc).apply { time = d }.get(java.util.Calendar.YEAR)
        return if (year < 2050) tlv(0x17, SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply { timeZone = utc }.format(d).toByteArray(Charsets.US_ASCII))
        else tlv(0x18, SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply { timeZone = utc }.format(d).toByteArray(Charsets.US_ASCII))
    }
}
