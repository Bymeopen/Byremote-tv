package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.RsaPublic
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.protocol.LanAddress
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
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
    /** Untuk log: apakah koneksi ini memakai pin (TV tersimpan) atau first-use (pairing). Sidik jarinya sendiri tidak pernah dicatat. */
    val isPinned: Boolean get() = pinnedFingerprint != null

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
class TvConnection internal constructor(
    private val socket: SSLSocket,
    private val raw: Socket,
    val serverCertificate: X509Certificate,
    private val writeTimeoutMs: Long = TlsConnector.WRITE_TIMEOUT_MS,
) : Closeable {
    private val writeLock = Any()
    private val readerThreads = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * `soTimeout` hanya berlaku untuk baca; tulis ke TV yang macet memblokir tanpa batas sambil memegang kunci tulis.
     * Pengawas menutup soket bila tulis melebihi [writeTimeoutMs], sehingga tulis melempar IOException dan balasan ping
     * serta deteksi idle tidak ikut macet.
     */
    suspend fun write(bytes: ByteArray) = withContext(Dispatchers.IO) {
        val watchdog = launch { delay(writeTimeoutMs); abort() }
        try {
            synchronized(writeLock) {
                socket.outputStream.write(bytes)
                socket.outputStream.flush()
            }
        } finally {
            watchdog.cancel()
        }
    }

    /** Mengembalikan jumlah byte terbaca, atau -1 bila peer menutup. SocketTimeoutException berarti idle. */
    suspend fun read(buffer: ByteArray): Int = suspendCancellableCoroutine { cont ->
        // I/O soket tidak bisa diinterupsi: pembatalan harus memutus TCP agar read yang memblokir ikut berhenti.
        // Membebaskan thread IO yang memblokir pada read. Soket sendiri juga ditutup oleh readLoop saat menerima
        // CancellationException, jadi efek ini tidak teramati dari luar (mutan ekuivalen untuk tes soket).
        cont.invokeOnCancellation { abort() }
        readerThreads.launch { cont.resumeFromBlockingRead { socket.inputStream.read(buffer) } }
    }

    /**
     * Memutus TCP di bawah TLS tanpa mengambil kunci SSLSocket: `SSLSocket.close()` bisa menunggu tulis yang sedang
     * memblokir, sehingga tidak bisa dipakai untuk membebaskannya.
     */
    private fun abort() {
        try {
            raw.close()
        } catch (_: IOException) {
            // Sudah tertutup.
        }
    }

    override fun close() {
        abort()
        try {
            socket.close()
        } catch (_: IOException) {
            // Menutup soket yang sudah rusak: tidak ada yang bisa dipulihkan.
        }
    }
}

object TlsConnector {
    const val CONNECT_TIMEOUT_MS: Int = 5_000
    /** Sama dengan batas waktu perintah (3 dtk): tulis macet lebih lama dari itu menahan kunci tulis sehingga tombol berikutnya ikut kena batas waktu dan saluran ditandai gagal. */
    const val WRITE_TIMEOUT_MS: Long = 3_000
    private val ALLOWED_PROTOCOLS = listOf("TLSv1.3", "TLSv1.2")

    /** @throws TvIdentityChangedException bila sertifikat tidak cocok dengan pin. */
    suspend fun connect(
        host: String,
        port: Int,
        identity: ClientIdentity,
        trust: PinningTrustManager,
        readTimeoutMs: Int,
        writeTimeoutMs: Long = WRITE_TIMEOUT_MS,
        log: DiagLog? = null,
    ): TvConnection {
        // Izin INTERNET hanya untuk soket ke TV di LAN: alamat publik/nama host tidak pernah disambung (pemeriksaan di satu pintu keluar).
        val address = LanAddress.parse(host) ?: run { log?.log("tls_rejected_non_lan", mapOf("port" to port), LogLevel.WARN); throw java.io.IOException("alamat bukan jaringan lokal") }
        return try {
            open(address, port, identity, trust, readTimeoutMs, writeTimeoutMs, log, ALLOWED_PROTOCOLS)
        } catch (e: javax.net.ssl.SSLHandshakeException) {
            // Jabat tangan ditolak TV (TLS 1.3 gagal pada sebagian firmware): ulangi SEKALI hanya dengan TLS 1.2, yang lebih
            // luas diterima dan tidak memakai tanda tangan RSA-PSS untuk sertifikat klien.
            val inner = unwrapIdentityChange(e)
            if (inner is TvIdentityChangedException) throw inner
            log?.log("tls_retry_tls12", mapOf("reason" to sslReason(e)), LogLevel.WARN)
            open(address, port, identity, trust, readTimeoutMs, writeTimeoutMs, log, listOf("TLSv1.2"))
        }
    }

    private suspend fun open(
        address: java.net.InetAddress,
        port: Int,
        identity: ClientIdentity,
        trust: PinningTrustManager,
        readTimeoutMs: Int,
        writeTimeoutMs: Long,
        log: DiagLog?,
        protocols: List<String>,
        cipherSuites: List<String>? = null,
        clientCert: Boolean = true,
    ): TvConnection {
    // Sambungan yang sudah jadi tetapi hasilnya dibuang karena pembatalan tepat di akhir withContext harus tetap ditutup.
    val created = java.util.concurrent.atomic.AtomicReference<TvConnection?>(null)
    try {
    return withContext(Dispatchers.IO) {
        val t0 = System.nanoTime()
        var phase = "connect"
        log?.log("tls_connect_start", mapOf("host" to address.hostAddress, "port" to port, "trust" to if (trust.isPinned) "pinned" else "first_use"), LogLevel.DEBUG)
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(if (clientCert) arrayOf<KeyManager>(SingleIdentityKeyManager(identity)) else null, arrayOf<TrustManager>(trust), null)
        val raw = Socket()
        var socket: SSLSocket? = null
        try {
            socketBinder?.invoke(raw) // di dalam try: bila melempar, raw tetap ditutup
            raw.connect(InetSocketAddress(address, port), CONNECT_TIMEOUT_MS) // alamat hasil parse: tidak pernah lewat resolver
            val ssl = ctx.socketFactory.createSocket(raw, address.hostAddress?.substringBefore('%'), port, true) as SSLSocket
            socket = ssl
            // Hanya TLS 1.2/1.3: jangan menegosiasi protokol lama pada koneksi yang membawa kunci klien.
            ssl.enabledProtocols = ssl.supportedProtocols.filter { it in protocols }.toTypedArray()
            if (cipherSuites != null) ssl.enabledCipherSuites = ssl.supportedCipherSuites.filter { it in cipherSuites }.toTypedArray()
            ssl.soTimeout = CONNECT_TIMEOUT_MS
            phase = "handshake"
            val tHandshake = System.nanoTime()
            ssl.startHandshake()
            ssl.soTimeout = readTimeoutMs
            log?.log("tls_connected", mapOf("protocol" to ssl.session.protocol, "cipher" to ssl.session.cipherSuite, "trust" to if (trust.isPinned) "pinned" else "first_use",
                "tcp_ms" to (tHandshake - t0) / 1_000_000, "handshake_ms" to (System.nanoTime() - tHandshake) / 1_000_000))
            TvConnection(ssl, raw, trust.observed ?: throw CertificateException("Sertifikat TV tidak teramati"), writeTimeoutMs).also { created.set(it) }
        } catch (e: Throwable) {
            // Throwable disengaja: soket harus ditutup pada kegagalan apa pun (termasuk pembatalan); selalu dilempar ulang.
            try { socket?.close() } catch (_: IOException) { /* sudah rusak */ }
            try { raw.close() } catch (_: IOException) { /* sudah rusak */ }
            val shown = unwrapIdentityChange(e)
            if (e !is kotlinx.coroutines.CancellationException) log?.log("tls_failed", mapOf("phase" to phase, "type" to shown::class.simpleName, "cause" to shown.cause?.let { it::class.simpleName }, "reason" to sslReason(shown), "errno" to errnoName(shown), "msg" to sslMessage(shown), "protocols" to protocols.joinToString("+"), "ms" to (System.nanoTime() - t0) / 1_000_000), LogLevel.WARN)
            throw shown
        }
    }
    } catch (e: kotlinx.coroutines.CancellationException) { created.getAndSet(null)?.close(); throw e }
    }

    /**
     * Diagnosis jabat tangan: mencoba beberapa variasi klien terhadap satu TV dan mencatat hasil TIAP variasi (`tls_probe`),
     * supaya penyebab penolakan terlihat dari satu kali uji: bawaan, hanya TLS 1.2, TLS 1.2 dengan daftar cipher sempit, dan
     * tanpa sertifikat klien (membedakan penolakan ClientHello dari penolakan sertifikat). Sambungan langsung ditutup.
     */
    suspend fun diagnose(host: String, port: Int, identity: ClientIdentity, log: DiagLog) {
        val address = LanAddress.parse(host) ?: return
        val narrow = listOf("TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256", "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384", "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256", "TLS_RSA_WITH_AES_128_GCM_SHA256", "TLS_RSA_WITH_AES_128_CBC_SHA", "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA")
        val variants = listOf(
            Triple("default", ALLOWED_PROTOCOLS, true) to null,
            Triple("tls12", listOf("TLSv1.2"), true) to null,
            Triple("tls12_narrow_ciphers", listOf("TLSv1.2"), true) to narrow,
            Triple("tls12_no_client_cert", listOf("TLSv1.2"), false) to null,
            Triple("default_no_client_cert", ALLOWED_PROTOCOLS, false) to null,
        )
        for ((v, ciphers) in variants) {
            val (name, protos, cert) = v
            val t0 = System.nanoTime()
            try {
                open(address, port, identity, PinningTrustManager(null, allowFirstUse = true), 3_000, WRITE_TIMEOUT_MS, null, protos, ciphers, cert).use { c ->
                    log.log("tls_probe", mapOf("variant" to name, "result" to "ok", "ms" to (System.nanoTime() - t0) / 1_000_000), LogLevel.INFO)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.log("tls_probe", mapOf("variant" to name, "result" to "fail", "type" to e::class.simpleName, "reason" to sslReason(e), "msg" to sslMessage(e), "ms" to (System.nanoTime() - t0) / 1_000_000), LogLevel.WARN)
            }
        }
    }

    /**
     * Alasan penolakan dari BoringSSL/Conscrypt (mis. SSLV3_ALERT_HANDSHAKE_FAILURE, TLSV1_ALERT_PROTOCOL_VERSION): hanya token
     * huruf besar; pesan mentah bisa memuat alamat atau pointer dan tidak dicatat.
     */
    internal fun sslReason(e: Throwable): String {
        var c: Throwable? = e
        while (c != null) {
            val m = c.message
            if (m != null) SSL_REASON.find(m)?.let { return it.groupValues[1] }
            c = c.cause
        }
        return "unknown"
    }

    /**
     * Ringkasan pesan galat TLS untuk diagnosis ("reset by peer", "handshake failure", "certificate unknown", ...): rantai
     * penyebab digabung, pointer/angka heksa dibuang, alamat disamarkan, dipotong. Tidak memuat data pengguna.
     */
    internal fun sslMessage(e: Throwable): String {
        val parts = ArrayList<String>()
        var c: Throwable? = e
        while (c != null && parts.size < 4) {
            c.message?.let { parts += it }
            c = c.cause
        }
        return DiagLog.mask(parts.joinToString(" | ").replace(HEX_POINTER, "0x").replace(Regex("\\s+"), " ")).take(MSG_MAX)
    }

    /** Dipasang aplikasi: mengikat soket ke jaringan Wi-Fi sebelum connect (lihat WifiBinding). Null di JVM murni/tes. */
    @Volatile var socketBinder: ((Socket) -> Unit)? = null

    /** Nama errno jaringan (ECONNREFUSED, EHOSTUNREACH, ...) dari rantai penyebab; pesan log dipotong sehingga nama ini sering hilang. */
    internal fun errnoName(e: Throwable): String {
        var c: Throwable? = e
        while (c != null) {
            c.message?.let { m -> ERRNO.find(m)?.let { return it.value } }
            c = c.cause
        }
        return if (e is java.net.SocketTimeoutException) "TIMEOUT" else "none"
    }

    private val ERRNO = Regex("\\bE(?:CONNREFUSED|HOSTUNREACH|NETUNREACH|NETDOWN|TIMEDOUT|CONNRESET|CONNABORTED|PIPE|ADDRNOTAVAIL|ACCES|PERM)\\b")
    private val HEX_POINTER = Regex("0x[0-9a-fA-F]+")
    private const val MSG_MAX = 220
    private val SSL_REASON = Regex("SSL routines:(?:OPENSSL_internal:)?([A-Z0-9_]{4,60})")

    private fun unwrapIdentityChange(e: Throwable): Throwable {
        var cause: Throwable? = e
        while (cause != null) {
            if (cause is TvIdentityChangedException) return cause
            cause = cause.cause
        }
        return e
    }
}


/**
 * Hasil baca soket diteruskan ke [CancellableContinuation]. RuntimeException dari JSSE/Conscrypt (soket ditutup bersamaan: NPE,
 * IllegalState, ArrayIndex...) dibungkus IOException; tanpa itu continuation tidak pernah selesai dan readLoop menggantung.
 */
internal fun CancellableContinuation<Int>.resumeFromBlockingRead(read: () -> Int) {
    try {
        resume(read())
    } catch (e: IOException) {
        resumeWithException(e)
    } catch (e: RuntimeException) {
        resumeWithException(IOException("baca soket gagal: ${e::class.simpleName}"))
    }
}
