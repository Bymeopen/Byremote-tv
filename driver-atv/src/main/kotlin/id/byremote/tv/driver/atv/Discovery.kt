package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.LanAddress
import id.byremote.tv.protocol.TvPorts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

sealed interface ProbeResult {
    /** Port kontrol atau pairing terbuka. */
    data object Reachable : ProbeResult
    /** Hanya port wake terbuka (FR-PWR-002). */
    data object SleepingViaWakePort : ProbeResult
    /** Hanya ADB 5555: "TV ini tidak punya Remote Service; gunakan IR/HID". */
    data object NoRemoteService : ProbeResult
    data object Unreachable : ProbeResult
}

/** Probe port berurutan 6466 → 6467 → 6465 (FR-DISC-002), lalu 5555 hanya untuk pesan yang jujur. */
object RemoteServiceProbe {
    const val ADB_PORT: Int = 5555

    suspend fun probe(isOpen: suspend (Int) -> Boolean): ProbeResult = when {
        isOpen(TvPorts.CONTROL) || isOpen(TvPorts.PAIRING) -> ProbeResult.Reachable
        isOpen(TvPorts.WAKE) -> ProbeResult.SleepingViaWakePort
        isOpen(ADB_PORT) -> ProbeResult.NoRemoteService
        else -> ProbeResult.Unreachable
    }
}

object TcpProbe {
    const val DEFAULT_TIMEOUT_MS: Int = 1_500

    /** false berarti tertutup atau tidak terjangkau; keduanya diperlakukan sama oleh pemanggil. */
    suspend fun isOpen(host: String, port: Int, timeoutMs: Int = DEFAULT_TIMEOUT_MS): Boolean {
        // Izin INTERNET hanya untuk LAN: sambung ke alamat hasil parse (bukan string asli); alamat publik/nama host tidak pernah disambung.
        val address = LanAddress.parse(host) ?: return false
        return withContext(Dispatchers.IO) {
            try {
                Socket().use { TlsConnector.socketBinder?.invoke(it); it.connect(InetSocketAddress(address, port), timeoutMs) }
                true
            } catch (_: IOException) {
                false
            }
        }
    }
}

/** Satu percobaan sambung TCP berwaktu, dengan nama errno saat gagal (dipakai uji koneksi di layar Kesehatan). */
suspend fun tcpSample(host: String, port: Int, timeoutMs: Int = TcpProbe.DEFAULT_TIMEOUT_MS): id.byremote.tv.controller.ui.ProbeSample {
    val address = LanAddress.parse(host) ?: return id.byremote.tv.controller.ui.ProbeSample(false, 0, "BAD_ADDRESS")
    return withContext(Dispatchers.IO) {
        val t0 = System.nanoTime()
        try {
            Socket().use { TlsConnector.socketBinder?.invoke(it); it.connect(InetSocketAddress(address, port), timeoutMs) }
            id.byremote.tv.controller.ui.ProbeSample(true, (System.nanoTime() - t0) / 1_000_000)
        } catch (e: IOException) {
            id.byremote.tv.controller.ui.ProbeSample(false, (System.nanoTime() - t0) / 1_000_000, TlsConnector.errnoName(e))
        }
    }
}

/** Apakah TV tersimpan terlihat oleh discovery sekarang (baris "TV ditemukan" di layar Kesehatan, FR-HLT). */
object TvPresence {
    const val DEFAULT_TIMEOUT_MS: Long = 4_000

    /** true bila ada pengumuman dengan nama instance atau IP yang sama sebelum [timeoutMs]; false bila tidak. Aliran discovery dibatalkan setelahnya. */
    suspend fun isVisible(instanceName: String?, lastIp: String?, discover: kotlinx.coroutines.flow.Flow<DiscoveredTv>, timeoutMs: Long = DEFAULT_TIMEOUT_MS): Boolean {
        if (instanceName == null && lastIp == null) return false
        return kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            discover.first { (instanceName != null && it.instanceName == instanceName) || (lastIp != null && it.host == lastIp) }
            true
        } ?: false
    }
}

data class DiscoveredTv(val instanceName: String, val displayName: String, val host: String, val port: Int, val wakePort: Int?)

data class DiscoveryListing(val tv: DiscoveredTv, val alreadyPaired: Boolean)

/**
 * Hasil discovery tanpa duplikat (FR-DISC-001): kunci utama = nama instance mDNS, entri terbaru menang. Entri lain dengan IP yang sama
 * dianggap perangkat yang sama (mis. TV diganti nama lalu mengumumkan ulang) dan digantikan. Sidik jari sertifikat belum dipakai:
 * itu butuh handshake TLS per TV sebelum pairing, yang belum bisa diverifikasi tanpa perangkat.
 */
class DiscoveryResults {
    private val byInstance = LinkedHashMap<String, DiscoveredTv>()

    fun upsert(tv: DiscoveredTv) {
        byInstance.values.removeAll { it.host == tv.host && it.instanceName != tv.instanceName }
        byInstance.remove(tv.instanceName) // pindah ke urutan terakhir bila diumumkan ulang
        byInstance[tv.instanceName] = tv
    }
    fun remove(instanceName: String) { byInstance.remove(instanceName) }

    /** Sudah dipasangkan bila nama instance cocok, atau IP-nya sama dengan IP terakhir TV tersimpan (TV yang ditambah manual tak punya nama mDNS). */
    fun listing(pairedInstanceNames: Set<String>, pairedHosts: Set<String> = emptySet()): List<DiscoveryListing> =
        byInstance.values.map { DiscoveryListing(it, it.instanceName in pairedInstanceNames || it.host in pairedHosts) }
}

sealed interface WakeResult {
    data object ControlPortOpened : WakeResult
    data object NoResponse : WakeResult
}

/**
 * Wake lewat port 6465 (FR-PWR-002, EKSPERIMENTAL, default mati). Diuji satu TV oleh satu PR komunitas;
 * isi pesan di port ini **[Belum diverifikasi]**, jadi di sini hanya TLS connect ber-pin lalu menunggu 6466 terbuka.
 */
object WakePortClient {
    const val CONTROL_OPEN_TIMEOUT_MS: Long = 8_000
    private const val POLL_INTERVAL_MS = 500L

    suspend fun wake(
        host: String,
        identity: ClientIdentity,
        pinnedFingerprint: String,
        wakePort: Int = TvPorts.WAKE,
        isControlOpen: suspend () -> Boolean,
    ): WakeResult {
        try {
            TlsConnector.connect(host, wakePort, identity, PinningTrustManager(pinnedFingerprint, false), TlsConnector.CONNECT_TIMEOUT_MS).close()
        } catch (e: IOException) {
            return WakeResult.NoResponse
        } catch (e: java.security.GeneralSecurityException) {
            return WakeResult.NoResponse
        }
        val opened = kotlinx.coroutines.withTimeoutOrNull(CONTROL_OPEN_TIMEOUT_MS) {
            while (!isControlOpen()) kotlinx.coroutines.delay(POLL_INTERVAL_MS)
            true
        }
        return if (opened == true) WakeResult.ControlPortOpened else WakeResult.NoResponse
    }
}
