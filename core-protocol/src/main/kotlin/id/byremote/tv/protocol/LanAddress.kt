package id.byremote.tv.protocol

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Aplikasi memegang izin INTERNET hanya untuk soket ke TV di jaringan lokal. Semua koneksi keluar melewati pemeriksaan ini
 * (lihat `TlsConnector.connect` dan `TcpProbe.isOpen`), sehingga IP manual yang salah ketik tidak pernah dikirim ke internet.
 *
 * Diterima: loopback, privat IPv4 (10/8, 172.16/12, 192.168/16), link-local (169.254/16, fe80::/10), ULA IPv6 (fc00::/7).
 * Ditolak: alamat publik, 0.0.0.0, multicast, CGNAT 100.64/10 (mis. VPN overlay: sengaja belum didukung), dan nama host
 * (tidak ada DNS; discovery mDNS selalu menghasilkan IP literal).
 */
object LanAddress {
    private val IPV4 = Regex("""^(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})$""")
    private val IPV6_CHARS = Regex("""^[0-9A-Fa-f:.]+$""")

    fun isLan(host: String): Boolean {
        var h = host.trim().removePrefix("[").removeSuffix("]")
        h = h.substringBefore('%') // zona/scope: fe80::1%wlan0
        val addr = literal(h) ?: return false
        return when (addr) {
            is Inet4Address -> addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
            is Inet6Address -> addr.isLoopbackAddress || addr.isLinkLocalAddress || (addr.address[0].toInt() and 0xFE) == 0xFC
            else -> false
        }
    }

    /** Hanya literal IP; `InetAddress.getByName` tidak pernah dipanggil dengan nama host (tidak ada DNS). */
    private fun literal(h: String): InetAddress? {
        val m = IPV4.matchEntire(h)
        if (m != null) {
            val octets = m.groupValues.drop(1).map { it.toInt() }
            return if (octets.all { it <= 255 }) InetAddress.getByAddress(ByteArray(4) { octets[it].toByte() }) else null
        }
        if (':' in h && IPV6_CHARS.matches(h)) return try { InetAddress.getByName(h) } catch (_: java.net.UnknownHostException) { null }
        return null
    }
}
