package id.byremote.tv.android

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.driver.atv.DiscoveredTv
import id.byremote.tv.protocol.MdnsTxt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Discovery `_androidtvremote2._tcp` lewat `NsdManager` (FR-DISC-001). Multicast lock dipegang paling lama
 * [MAX_DISCOVERY_MS] (30 detik) dan selalu dilepas saat flow ditutup. Resolusi diserialkan karena NsdManager menolak
 * resolve paralel (FAILURE_ALREADY_ACTIVE).
 */
class NsdDiscovery(private val context: Context, private val log: DiagLog) {
    @Suppress("DEPRECATION") // resolveService baru digantikan di API 34; minSdk 28 memerlukannya
    fun discover(): Flow<DiscoveredTv> = callbackFlow {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock(LOCK_TAG).apply { setReferenceCounted(false); acquire() }
        val resolveMutex = Mutex()

        // Beberapa perangkat tidak pernah memanggil callback resolve; tanpa batas waktu mutex macet dan resolusi lain ikut tertahan.
        suspend fun resolve(info: NsdServiceInfo): NsdServiceInfo? = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { suspendCancellableCoroutine { cont ->
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    log.log("nsd_resolve_failed", mapOf("error" to errorCode))
                    cont.resume(null)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) = cont.resume(serviceInfo)
            })
        } }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { log.log("nsd_start_failed", mapOf("error" to errorCode)); close() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { log.log("nsd_stop_failed", mapOf("error" to errorCode)) }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                launch {
                    val resolved = resolveMutex.withLock { resolve(serviceInfo) } ?: return@launch
                    // Alamat IPv6 link-local memuat "%wlan0"; scope tidak berguna untuk koneksi dan tidak boleh ikut tersimpan.
                    val host = resolved.host?.hostAddress?.substringBefore('%') ?: return@launch
                    trySend(DiscoveredTv(resolved.serviceName, resolved.serviceName, host, resolved.port, MdnsTxt.wakePort(resolved.attributes)))
                }
            }
        }
        try {
            nsd.discoverServices(MdnsTxt.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: IllegalArgumentException) {
            if (lock.isHeld) lock.release() // jangan bocorkan multicast lock bila discovery gagal dimulai
            log.log("nsd_start_threw", mapOf("type" to e::class.simpleName))
            close(e)
            return@callbackFlow awaitClose { }
        } catch (e: SecurityException) {
            if (lock.isHeld) lock.release()
            log.log("nsd_start_threw", mapOf("type" to e::class.simpleName))
            close(e)
            return@callbackFlow awaitClose { }
        }
        launch { kotlinx.coroutines.delay(MAX_DISCOVERY_MS); close() }
        awaitClose {
            try { nsd.stopServiceDiscovery(listener) } catch (e: IllegalArgumentException) { log.log("nsd_not_running") }
            if (lock.isHeld) lock.release()
        }
    }

    companion object {
        const val MAX_DISCOVERY_MS: Long = 30_000
        private const val RESOLVE_TIMEOUT_MS = 5_000L
        private const val LOCK_TAG = "byremote-mdns"
    }
}
