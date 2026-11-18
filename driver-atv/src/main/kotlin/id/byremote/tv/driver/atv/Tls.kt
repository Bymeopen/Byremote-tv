package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.RsaPublic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/** Sertifikat TV berbeda dari yang dipin (FR-SEC-002): koneksi harus ditolak dan pengguna diminta pair ulang. */
class TvIdentityChangedException(val expected: String, val actual: String) :
    CertificateException("Identitas TV berubah")

/** Sidik jari SHA-256 sertifikat (DER), heksadesimal huruf kecil. */
fun fingerprintOf(cert: X509Certificate): String =
    MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }

fun rsaPublicOf(cert: X509Certificate): RsaPublic {
    val key = cert.publicKey as? RSAPublicKey ?: throw CertificateException("Kunci publik bukan RSA")
    return RsaPublic(key.modulus, key.publicExponent)
}

/** Kunci klien + sertifikatnya. Dibuat/disimpan oleh CredentialStore (M5); di sini hanya dipakai. */
class ClientIdentity(val privateKey: PrivateKey, val certificate: X509Certificate)

private class SingleIdentityKeyManager(private val identity: ClientIdentity) : X509ExtendedKeyManager() {
    override fun getClientAliases(keyType: String?, issuers: Array<out java.security.Principal>?) = arrayOf(ALIAS)
    override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out java.security.Principal>?, socket: Socket?) = ALIAS
    override fun getServerAliases(keyType: String?, issuers: Array<out java.security.Principal>?): Array<String>? = null
    override fun chooseServerAlias(keyType: String?, issuers: Array<out java.security.Principal>?, socket: Socket?): String? = null
    override fun getCertificateChain(alias: String?) = if (alias == ALIAS) arrayOf(identity.certificate) else null
    override fun getPrivateKey(alias: String?) = if (alias == ALIAS) identity.privateKey else null

    private companion object { const val ALIAS = "byremote-client" }
}

/**
 * Pin per-TV (TOFU). Bukan TrustManager permisif: tanpa pin hanya menerima bila [allowFirstUse]
 * (saat pairing, dan sertifikatnya dicatat di [observed]); dengan pin, hanya sertifikat bersidik jari sama.
 */
class PinningTrustManager(private val pinnedFingerprint: String?, private val allowFirstUse: Boolean) : X509TrustManager {
    @Volatile var observed: X509Certificate? = null
        private set

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
        throw CertificateException("Sertifikat klien tidak dipakai pada sisi ini")

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("Rantai sertifikat kosong")
        val actual = fingerprintOf(leaf)
        when {
            pinnedFingerprint != null -> if (actual != pinnedFingerprint) throw TvIdentityChangedException(pinnedFingerprint, actual)
            !allowFirstUse -> throw CertificateException("TV belum dipercaya")
        }
        observed = leaf
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

/** Satu koneksi TLS terhubung. Semua I/O di Dispatchers.IO (NFR-REL-01). */
class TvConnection internal constructor(private val socket: SSLSocket, val serverCertificate: X509Certificate) : Closeable {
    private val writeLock = Any()

    suspend fun write(bytes: ByteArray) = withContext(Dispatchers.IO) {
        synchronized(writeLock) {
            socket.outputStream.write(bytes)
            socket.outputStream.flush()
        }
    }

    /** Mengembalikan jumlah byte terbaca, atau -1 bila peer menutup. SocketTimeoutException berarti idle. */
    suspend fun read(buffer: ByteArray): Int = withContext(Dispatchers.IO) { socket.inputStream.read(buffer) }

    override fun close() {
        try {
            socket.close()
        } catch (_: IOException) {
            // Menutup soket yang sudah rusak: tidak ada yang bisa dipulihkan.
        }
    }
}

object TlsConnector {
    const val CONNECT_TIMEOUT_MS: Int = 5_000

    /** @throws TvIdentityChangedException bila sertifikat tidak cocok dengan pin. */
    suspend fun connect(
        host: String,
        port: Int,
        identity: ClientIdentity,
        trust: PinningTrustManager,
        readTimeoutMs: Int,
    ): TvConnection = withContext(Dispatchers.IO) {
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(arrayOf<KeyManager>(SingleIdentityKeyManager(identity)), arrayOf<TrustManager>(trust), null)
        val socket = ctx.socketFactory.createSocket() as SSLSocket
        try {
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            socket.soTimeout = CONNECT_TIMEOUT_MS
            socket.startHandshake()
            socket.soTimeout = readTimeoutMs
            TvConnection(socket, trust.observed ?: throw CertificateException("Sertifikat TV tidak teramati"))
        } catch (e: Throwable) {
            // Throwable disengaja: soket harus ditutup pada kegagalan apa pun (termasuk pembatalan); selalu dilempar ulang.
            try { socket.close() } catch (_: IOException) { /* sudah rusak */ }
            throw unwrapIdentityChange(e)
        }
    }

    private fun unwrapIdentityChange(e: Throwable): Throwable {
        var cause: Throwable? = e
        while (cause != null) {
            if (cause is TvIdentityChangedException) return cause
            cause = cause.cause
        }
        return e
    }
}

