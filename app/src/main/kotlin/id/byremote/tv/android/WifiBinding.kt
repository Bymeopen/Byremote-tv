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

    /** Mengikat [socket] sebelum connect. Gagal tidak fatal: soket tetap dipakai dengan jaringan bawaan. */
    fun bind(socket: Socket) {
        val net = wifi()
        if (net == null) { log.log("net_bind", mapOf("result" to "no_wifi"), LogLevel.WARN); return }
        try {
            net.bindSocket(socket)
            log.log("net_bind", mapOf("result" to "ok"), LogLevel.DEBUG)
        } catch (e: java.io.IOException) {
            log.log("net_bind", mapOf("result" to "failed", "type" to e::class.simpleName), LogLevel.WARN)
        }
    }

    /** true/false bila [host] (IPv4) berada di subnet IPv4 Wi-Fi HP; null bila tidak bisa ditentukan. */
    fun sameSubnet(host: String): Boolean? {
        val net = wifi() ?: return null
        val local = cm?.getLinkProperties(net)?.linkAddresses?.firstOrNull { it.address is Inet4Address } ?: return null
        val remote = java.net.InetAddress.getByName(host.takeIf { Regex("""\d+\.\d+\.\d+\.\d+""").matches(it) } ?: return null).address
        return sameSubnetV4(local.address.address, remote, local.prefixLength)
    }

    companion object {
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
