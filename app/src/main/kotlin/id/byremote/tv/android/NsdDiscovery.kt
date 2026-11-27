package id.byremote.tv.android

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.DiscoveryDiagnosis
import id.byremote.tv.controller.LogLevel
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
    fun discover(diagnose: Boolean = false): Flow<DiscoveredTv> = callbackFlow {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock(LOCK_TAG).apply { setReferenceCounted(false); acquire() }
        val resolveMutex = Mutex()
        val seen = java.util.concurrent.atomic.AtomicInteger(); val resolvedCount = java.util.concurrent.atomic.AtomicInteger()
        val probeFound = java.util.concurrent.atomic.AtomicInteger()
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val startFailed = java.util.concurrent.atomic.AtomicBoolean(false)
        val probeOk = java.util.concurrent.atomic.AtomicBoolean(true)
        log.log("nsd_lock_acquired", level = LogLevel.DEBUG)
        // Awal diagnosis: kondisi yang menentukan apakah paket mDNS bisa sampai (tanpa SSID/alamat: hanya status).
        log.log("nsd_diag_start", mapOf("wifiEnabled" to wifi.isWifiEnabled, "lockHeld" to lock.isHeld, "sdk" to android.os.Build.VERSION.SDK_INT, "target" to MdnsTxt.SERVICE_TYPE, "probe" to (if (diagnose) PROBE_TYPE else "off")))

        // Beberapa perangkat tidak pernah memanggil callback resolve; tanpa batas waktu mutex macet dan resolusi lain ikut tertahan.
        suspend fun resolve(info: NsdServiceInfo): NsdServiceInfo? = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { suspendCancellableCoroutine { cont ->
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    log.log("nsd_resolve_failed", mapOf("error" to errorCode, "errorName" to nsdError(errorCode)))
                    cont.resume(null)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) = cont.resume(serviceInfo)
            })
        } }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) { log.log("nsd_started", mapOf("type" to serviceType)) }
            override fun onDiscoveryStopped(serviceType: String) { log.log("nsd_stopped", level = LogLevel.DEBUG) }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { startFailed.set(true); log.log("nsd_start_failed", mapOf("error" to errorCode, "errorName" to nsdError(errorCode))); close() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { log.log("nsd_stop_failed", mapOf("error" to errorCode)) }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) { log.log("nsd_service_lost", level = LogLevel.DEBUG) }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                log.log("nsd_service_found", mapOf("count" to seen.incrementAndGet(), "afterMs" to (android.os.SystemClock.elapsedRealtime() - startedAt), "type" to serviceInfo.serviceType))
                launch {
                    // Tanpa log ini, resolusi yang habis waktu (5 dtk) tampak sama dengan "tidak ada TV".
                    val resolved = resolveMutex.withLock { resolve(serviceInfo) } ?: run { log.log("nsd_resolve_none", level = LogLevel.WARN); return@launch }
                    // API 34+ memberi semua alamat; bila daftar kosong atau API lebih rendah pakai host tunggal. Tanpa ini TV hilang diam-diam.
                    val candidates = (if (android.os.Build.VERSION.SDK_INT >= 34) resolved.hostAddresses else emptyList()).ifEmpty { listOfNotNull(resolved.host) }
                    val host = HostChoice.pick(candidates)
                    if (host == null) { log.log("nsd_resolve_no_address", mapOf("port" to resolved.port), LogLevel.WARN); return@launch }
                    log.log("nsd_resolved", mapOf("count" to resolvedCount.incrementAndGet(), "port" to resolved.port, "addresses" to candidates.size))
                    trySend(DiscoveredTv(resolved.serviceName, resolved.serviceName, host, resolved.port, MdnsTxt.wakePort(resolved.attributes)))
                }
            }
        }
        // Pembanding: layanan Cast hampir selalu diiklankan Google TV/Chromecast. Hanya dihitung (nama TV tidak dicatat).
        val probe = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) { log.log("nsd_probe_started", mapOf("type" to serviceType), LogLevel.DEBUG) }
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { probeOk.set(false); log.log("nsd_probe_failed", mapOf("error" to errorCode, "errorName" to nsdError(errorCode)), LogLevel.WARN) }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) { log.log("nsd_probe_found", mapOf("count" to probeFound.incrementAndGet(), "afterMs" to (android.os.SystemClock.elapsedRealtime() - startedAt)), LogLevel.DEBUG) }
        }
        var probeStarted = false
        try {
            nsd.discoverServices(MdnsTxt.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            if (diagnose) try { nsd.discoverServices(PROBE_TYPE, NsdManager.PROTOCOL_DNS_SD, probe); probeStarted = true } catch (e: RuntimeException) { probeOk.set(false); log.log("nsd_probe_threw", mapOf("type" to e::class.simpleName), LogLevel.WARN) }
        } catch (e: RuntimeException) {
            if (lock.isHeld) lock.release() // jangan bocorkan multicast lock bila discovery gagal dimulai (apa pun jenis pengecualiannya)
            log.log("nsd_start_threw", mapOf("type" to e::class.simpleName))
            close(e)
            return@callbackFlow awaitClose { }
        }
        launch { kotlinx.coroutines.delay(MAX_DISCOVERY_MS); close() }
        // Kemajuan berkala: terlihat apakah layanan muncul terlambat atau tidak sama sekali.
        launch {
            var last = 0L
            for (t in PROGRESS_MS) {
                kotlinx.coroutines.delay(t - last); last = t
                log.log("nsd_progress", mapOf("elapsedMs" to t, "found" to seen.get(), "resolved" to resolvedCount.get(), "probeFound" to probeFound.get()), LogLevel.DEBUG)
            }
        }
        awaitClose {
            val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
            val verdict = DiscoveryDiagnosis.verdict(startFailed.get(), seen.get(), resolvedCount.get(), probeFound.get(), elapsed, probeUsable = diagnose && probeOk.get())
            log.log("nsd_closed", mapOf("found" to seen.get(), "resolved" to resolvedCount.get(), "probeFound" to probeFound.get(), "elapsedMs" to elapsed, "verdict" to verdict.label))
            try {
                if (probeStarted) try { nsd.stopServiceDiscovery(probe) } catch (e: RuntimeException) { /* sudah berhenti */ }
                try { nsd.stopServiceDiscovery(listener) } catch (e: RuntimeException) { log.log("nsd_not_running", mapOf("type" to e::class.simpleName)) }
            } finally {
                if (lock.isHeld) lock.release() // selalu dilepas, apa pun yang dilempar saat menghentikan pencarian
            }
        }
    }

    companion object {
        const val MAX_DISCOVERY_MS: Long = 30_000
        private const val RESOLVE_TIMEOUT_MS = 5_000L
        private const val LOCK_TAG = "byremote-mdns"
        private const val PROBE_TYPE = "_googlecast._tcp"
        private val PROGRESS_MS = longArrayOf(3_000, 8_000, 15_000, 25_000)

        /** Nama galat NsdManager untuk log (kode angka saja sulit dibaca). */
        fun nsdError(code: Int): String = when (code) {
            NsdManager.FAILURE_INTERNAL_ERROR -> "internal_error"
            NsdManager.FAILURE_ALREADY_ACTIVE -> "already_active"
            NsdManager.FAILURE_MAX_LIMIT -> "max_limit"
            else -> "other"
        }
    }
}
