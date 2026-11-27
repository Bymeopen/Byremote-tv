package id.byremote.tv.android

import java.net.Inet4Address
import java.net.InetAddress

/** Memilih alamat TV dari hasil resolve mDNS: IPv4 bila ada, selain itu alamat pertama. Scope zona (`%wlan0`) dibuang. Null bila tidak ada alamat yang bisa dipakai. */
object HostChoice {
    fun pick(candidates: List<InetAddress>): String? {
        val chosen = candidates.firstOrNull { it is Inet4Address } ?: candidates.firstOrNull() ?: return null
        return chosen.hostAddress?.substringBefore('%')?.takeIf { it.isNotEmpty() }
    }
}
