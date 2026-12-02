package id.byremote.tv.android

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import java.net.Inet4Address
import java.net.Socket

/**
 * Memaksa soket LAN lewat jaringan Wi-Fi. Tanpa ini Android bisa memilih jaringan lain (mis. data seluler saat Wi-Fi hotel tidak
 * lolos validasi internet atau saat "Wi-Fi assistant" aktif) dan menyambung ke alamat pribadi TV gagal dengan EHOSTUNREACH walau TV menyala.
 */
class WifiBinding(context: Context, private val log: DiagLog) {
    private val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    @Suppress("DEPRECATION") // allNetworks: cukup untuk memilih jaringan Wi-Fi saat ini tanpa callback berkepanjangan
    private fun wifi() = cm?.allNetworks?.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }

    /**
     * Opsi soket untuk kontrol TV: TCP_NODELAY (tombol tidak menunggu penggabungan paket) dan keepalive pendek. Lalu lintas ACK berkala
     * menjaga jalur Wi-Fi ke TV tetap hidup dan memutus sambungan mati lebih cepat daripada bawaan Linux (2 jam). Gagal tidak fatal.
     */
    fun tune(socket: Socket) {
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.getReuseAddress() // memaksa fd soket dibuat sebelum connect (cara yang sama dipakai Network.bindSocket)
            android.os.ParcelFileDescriptor.fromSocket(socket).use { pfd ->
                val fd = pfd.fileDescriptor
                android.system.Os.setsockoptInt(fd, android.system.OsConstants.IPPROTO_TCP, TCP_KEEPIDLE, KEEPIDLE_S)
                android.system.Os.setsockoptInt(fd, android.system.OsConstants.IPPROTO_TCP, TCP_KEEPINTVL, KEEPINTVL_S)
                android.system.Os.setsockoptInt(fd, android.system.OsConstants.IPPROTO_TCP, TCP_KEEPCNT, KEEPCNT)
            }
            log.log("net_tune", mapOf("result" to "ok", "idle_s" to KEEPIDLE_S, "intvl_s" to KEEPINTVL_S, "cnt" to KEEPCNT), LogLevel.DEBUG)
        } catch (e: java.io.IOException) {
            log.log("net_tune", mapOf("result" to "failed", "type" to e::class.simpleName), LogLevel.WARN)
        } catch (e: android.system.ErrnoException) {
            log.log("net_tune", mapOf("result" to "failed", "type" to e::class.simpleName, "errno" to e.errno), LogLevel.WARN)
        } catch (e: RuntimeException) {
            log.log("net_tune", mapOf("result" to "failed", "type" to e::class.simpleName), LogLevel.WARN)
        }
    }

    /** Mengikat [socket] sebelum connect. Gagal tidak fatal: soket tetap dipakai dengan jaringan bawaan. */
    fun bind(socket: Socket) {
        tune(socket)
        val net = wifi()
        if (net == null) { log.log("net_bind", mapOf("result" to "no_wifi"), LogLevel.WARN); return }
        try {
            net.bindSocket(socket)
            log.log("net_bind", mapOf("result" to "ok"), LogLevel.DEBUG)
        } catch (e: java.io.IOException) {
            log.log("net_bind", mapOf("result" to "failed", "type" to e::class.simpleName), LogLevel.WARN)
        } catch (e: RuntimeException) {
            log.log("net_bind", mapOf("result" to "failed", "type" to e::class.simpleName), LogLevel.WARN) // SecurityException/IllegalStateException: pakai jaringan bawaan
        }
    }

    /** Ada jaringan Wi-Fi di HP (apa pun status validasinya)? Sumber tunggal dengan pengikatan soket. */
    fun hasWifi(): Boolean = wifi() != null

    /** Kekuatan dan kecepatan tautan Wi-Fi saat ini (tanpa SSID/BSSID): untuk mencocokkan putus dengan sinyal. Kosong bila tidak tersedia (API < 29). */
    fun signal(): Map<String, Any?> {
        if (android.os.Build.VERSION.SDK_INT < 29) return emptyMap()
        val net = wifi() ?: return emptyMap()
        val info = cm?.getNetworkCapabilities(net)?.transportInfo as? android.net.wifi.WifiInfo ?: return emptyMap()
        return mapOf("rssi_dbm" to info.rssi, "link_mbps" to info.linkSpeed, "freq_mhz" to info.frequency)
    }

    /** Alamat IPv4 HP dan panjang prefiks di Wi-Fi saat ini (untuk menyusun daftar alamat yang dipindai); null bila tidak ada. */
    fun localSubnet(): Pair<ByteArray, Int>? {
        val net = wifi() ?: return null
        val a = cm?.getLinkProperties(net)?.linkAddresses?.firstOrNull { it.address is Inet4Address } ?: return null
        return a.address.address to a.prefixLength
    }

    /** true/false bila [host] (IPv4) berada di subnet IPv4 Wi-Fi HP; null bila tidak bisa ditentukan. */
    fun sameSubnet(host: String): Boolean? {
        val net = wifi() ?: return null
        val local = cm?.getLinkProperties(net)?.linkAddresses?.firstOrNull { it.address is Inet4Address } ?: return null
        val remote = java.net.InetAddress.getByName(host.takeIf { Regex("""\d+\.\d+\.\d+\.\d+""").matches(it) } ?: return null).address
        return sameSubnetV4(local.address.address, remote, local.prefixLength)
    }

    companion object {
        // Nilai opsi TCP Linux (linux/tcp.h); OsConstants Android tidak mengekspos ketiganya.
        private const val TCP_KEEPIDLE = 4
        private const val TCP_KEEPINTVL = 5
        private const val TCP_KEEPCNT = 6
        const val KEEPIDLE_S = 4
        const val KEEPINTVL_S = 2
        const val KEEPCNT = 3

        fun sameSubnetV4(a: ByteArray, b: ByteArray, prefix: Int): Boolean {
            if (a.size != 4 || b.size != 4 || prefix !in 0..32) return false
            var bits = prefix
            for (i in 0 until 4) {
                val take = minOf(8, bits).coerceAtLeast(0)
                val mask = if (take == 0) 0 else (0xFF shl (8 - take)) and 0xFF
                if ((a[i].toInt() and mask) != (b[i].toInt() and mask)) return false
                bits -= 8
            }
            return true
        }
    }
}
