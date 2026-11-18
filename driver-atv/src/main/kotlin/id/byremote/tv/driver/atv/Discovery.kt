package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.TvPorts
import kotlinx.coroutines.Dispatchers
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
    suspend fun isOpen(host: String, port: Int, timeoutMs: Int = DEFAULT_TIMEOUT_MS): Boolean =
        withContext(Dispatchers.IO) {
            try {
                Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
                true
            } catch (_: IOException) {
                false
            }
        }
}

data class DiscoveredTv(val instanceName: String, val displayName: String, val host: String, val port: Int, val wakePort: Int?)

data class DiscoveryListing(val tv: DiscoveredTv, val alreadyPaired: Boolean)

/** Hasil discovery tanpa duplikat: kunci = nama instance mDNS; entri terbaru menang (FR-DISC-001). */
class DiscoveryResults {
    private val byInstance = LinkedHashMap<String, DiscoveredTv>()

    fun upsert(tv: DiscoveredTv) { byInstance[tv.instanceName] = tv }
    fun remove(instanceName: String) { byInstance.remove(instanceName) }
    fun listing(pairedInstanceNames: Set<String>): List<DiscoveryListing> =
        byInstance.values.map { DiscoveryListing(it, it.instanceName in pairedInstanceNames) }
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
        var waited = 0L
        while (waited <= CONTROL_OPEN_TIMEOUT_MS) {
            if (isControlOpen()) return WakeResult.ControlPortOpened
            kotlinx.coroutines.delay(POLL_INTERVAL_MS)
            waited += POLL_INTERVAL_MS
        }
        return WakeResult.NoResponse
    }
}
