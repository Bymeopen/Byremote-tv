package id.byremote.tv.driver.vendor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

enum class TvPlatform { ANDROID_TV, SAMSUNG_TIZEN, LG_WEBOS, ROKU, VIZIO, PHILIPS, UNKNOWN }

/** [certain] false = hanya berdasarkan port terbuka (bukan konten yang cocok); [supported] = aplikasi punya jalur kontrol untuk platform ini. */
data class FoundTv(val host: String, val platform: TvPlatform, val ports: Set<Int>, val certain: Boolean, val supported: Boolean)

/** Mengenali platform TV dari port terbuka (dan isi REST Samsung). Murni, tanpa jaringan. */
object PlatformFingerprint {
    const val ANDROID_REMOTE = 6466
    const val SAMSUNG_REST = 8001
    const val LG_WS = 3000
    const val LG_WSS = 3001
    const val ROKU_ECP = 8060
    const val VIZIO = 7345
    const val PHILIPS = 1926
    val PROBE_PORTS = listOf(ANDROID_REMOTE, SAMSUNG_REST, LG_WSS, LG_WS, ROKU_ECP, VIZIO, PHILIPS)

    /** [samsungBody]: isi `GET /api/v2/` di port 8001 (null bila tidak diambil/gagal). */
    fun classify(host: String, open: Set<Int>, samsungBody: String?): FoundTv? {
        if (open.isEmpty()) return null
        return when {
            ANDROID_REMOTE in open -> FoundTv(host, TvPlatform.ANDROID_TV, open, certain = true, supported = true)
            SAMSUNG_REST in open && samsungBody != null && (samsungBody.contains("Samsung", true) || samsungBody.contains("Tizen", true)) ->
                FoundTv(host, TvPlatform.SAMSUNG_TIZEN, open, certain = true, supported = true)
            LG_WSS in open -> FoundTv(host, TvPlatform.LG_WEBOS, open, certain = false, supported = true) // 3001 tanpa konfirmasi isi
            LG_WS in open && SAMSUNG_REST !in open -> FoundTv(host, TvPlatform.LG_WEBOS, open, certain = false, supported = true)
            ROKU_ECP in open -> FoundTv(host, TvPlatform.ROKU, open, certain = false, supported = false)
            VIZIO in open -> FoundTv(host, TvPlatform.VIZIO, open, certain = false, supported = false)
            PHILIPS in open -> FoundTv(host, TvPlatform.PHILIPS, open, certain = false, supported = false)
            else -> null
        }
    }
}

/**
 * Memindai alamat LAN untuk TV: probe TCP beberapa port khas lalu klasifikasi. Dijalankan hanya atas permintaan pengguna dan hanya ke alamat
 * LAN yang diberikan pemanggil. [probe] dan [httpGet] disuntikkan supaya dapat diuji tanpa jaringan.
 */
class LanScanner(
    private val probe: suspend (host: String, port: Int) -> Boolean,
    private val httpGet: suspend (host: String, port: Int, path: String) -> String?,
    private val concurrency: Int = 96,
) {
    suspend fun scan(hosts: List<String>, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): List<FoundTv> = coroutineScope {
        val gate = Semaphore(concurrency)
        var done = 0
        val results = hosts.map { host ->
            async(Dispatchers.IO) {
                val open = PlatformFingerprint.PROBE_PORTS.map { port -> async { gate.withPermit { port.takeIf { probe(host, it) } } } }.awaitAll().filterNotNull().toSet()
                val body = if (PlatformFingerprint.SAMSUNG_REST in open && PlatformFingerprint.ANDROID_REMOTE !in open) gate.withPermit { httpGet(host, PlatformFingerprint.SAMSUNG_REST, "/api/v2/") } else null
                synchronized(this@coroutineScope) { done++; onProgress(done, hosts.size) }
                PlatformFingerprint.classify(host, open, body)
            }
        }.awaitAll().filterNotNull()
        results.sortedWith(compareBy({ !it.supported }, { it.platform.ordinal }, { it.host }))
    }

    companion object {
        /** Alamat IPv4 dalam subnet [prefix] dari [ownIp] tanpa alamat sendiri/jaringan/siaran; dibatasi [maxHosts] (prefiks lebih pendek dipotong ke /24 milik HP). */
        fun hostsIn(ownIp: ByteArray, prefix: Int, maxHosts: Int = 1022): List<String> {
            if (ownIp.size != 4 || prefix !in 16..30) return emptyList()
            val eff = if ((1 shl (32 - prefix)) - 2 > maxHosts) 24 else prefix
            val ip = ownIp.fold(0L) { a, b -> (a shl 8) or (b.toLong() and 0xFF) }
            val mask = (0xFFFFFFFFL shl (32 - eff)) and 0xFFFFFFFFL
            val net = ip and mask
            val size = 1L shl (32 - eff)
            return (1 until size - 1).map { net + it }.filter { it != ip }.map { v -> "${(v shr 24) and 0xFF}.${(v shr 16) and 0xFF}.${(v shr 8) and 0xFF}.${v and 0xFF}" }
        }

        /** Probe TCP nyata dengan batas waktu pendek; [prepare] mengikat soket ke jaringan Wi-Fi. */
        fun tcpProbe(timeoutMs: Int = 350, prepare: ((Socket) -> Unit)? = null): suspend (String, Int) -> Boolean = { host, port ->
            withContext(Dispatchers.IO) {
                try { Socket().use { prepare?.invoke(it); it.connect(InetSocketAddress(host, port), timeoutMs); true } } catch (_: IOException) { false }
            }
        }

        /** GET HTTP/1.0 minimal (isi dipotong 8 KiB); null bila gagal. */
        fun httpGet(timeoutMs: Int = 900, prepare: ((Socket) -> Unit)? = null): suspend (String, Int, String) -> String? = { host, port, path ->
            withContext(Dispatchers.IO) {
                try {
                    Socket().use { s ->
                        prepare?.invoke(s); s.connect(InetSocketAddress(host, port), timeoutMs); s.soTimeout = timeoutMs
                        s.getOutputStream().apply { write("GET $path HTTP/1.0\r\nHost: $host\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII)); flush() }
                        val buf = ByteArray(8192); var n = 0
                        val limit = System.nanoTime() + timeoutMs * 3_000_000L // batas total: timeout per read saja bisa ditahan host yang menetes 1 byte
                        while (n < buf.size && System.nanoTime() < limit) { val r = s.getInputStream().read(buf, n, buf.size - n); if (r < 0) break; n += r }
                        String(buf, 0, n, Charsets.UTF_8).substringAfter("\r\n\r\n", "")
                    }
                } catch (_: IOException) { null }
            }
        }
    }
}
