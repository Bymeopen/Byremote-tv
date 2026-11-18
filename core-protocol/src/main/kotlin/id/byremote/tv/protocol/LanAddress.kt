package id.byremote.tv.protocol

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Aplikasi memegang izin INTERNET hanya untuk soket ke TV di jaringan lokal. Semua koneksi keluar melewati [parse]
 * (lihat `TlsConnector.connect` dan `TcpProbe.isOpen`) dan menyambung ke `InetAddress` HASIL parse, bukan ke string asli:
 * string yang lolos pemeriksaan tidak pernah diteruskan ke resolver, jadi tidak ada DNS dan input yang kotor (spasi, kurung,
 * `%`) tidak bisa menjadi nama host.
 *
 * Diterima: loopback, privat IPv4 (10/8, 172.16/12, 192.168/16), link-local (169.254/16, fe80::/10), ULA IPv6 (fc00::/7).
 * Ditolak: alamat publik, 0.0.0.0, multicast, CGNAT 100.64/10 (mis. VPN overlay: sengaja belum didukung), nama host, dan `%` pada IPv4.
 */
object LanAddress {
    private val IPV4 = Regex("""^(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})$""")
    private val IPV6_CHARS = Regex("""^[0-9A-Fa-f:.]+$""")
    private val SCOPE = Regex("""^[A-Za-z0-9_.\-]{1,15}$""")

    fun isLan(host: String): Boolean = parse(host) != null

    /** @return alamat yang sudah dikanonikalkan bila [host] literal IP di LAN; null selain itu. Spasi tepi dan kurung `[ ]` dibuang. */
    fun parse(host: String): InetAddress? {
        var h = host.trim().removePrefix("[").removeSuffix("]")
        val scope = if ('%' in h) h.substringAfter('%').also { h = h.substringBefore('%') } else null
        val addr = literal(h) ?: return null
        if (scope != null && !SCOPE.matches(scope)) return null // scope berbentuk mencurigakan (spasi, garis miring, terlalu panjang): tolak, jangan abaikan
        val lan = when (addr) {
            is Inet4Address -> scope == null && (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress)
            is Inet6Address -> addr.isLoopbackAddress || addr.isLinkLocalAddress || (addr.address[0].toInt() and 0xFE) == 0xFC
            else -> false
        }
        if (!lan) return null
        // Scope hanya bermakna untuk link-local IPv6 (fe80::/10); selain itu diabaikan. Nama antarmuka yang tidak ada di perangkat ini tidak membatalkan alamat (jatuh ke tanpa scope); bentuk scope yang mencurigakan ditolak.
        if (addr is Inet6Address && addr.isLinkLocalAddress && scope != null) return withScope(addr, scope) ?: addr
        return addr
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

    private fun withScope(addr: Inet6Address, scope: String): Inet6Address? {
        return try {
            scope.toIntOrNull()?.let { Inet6Address.getByAddress(null, addr.address, it) }
                ?: NetworkInterface.getByName(scope)?.let { Inet6Address.getByAddress(null, addr.address, it) }
        } catch (_: java.net.UnknownHostException) { null } catch (_: java.net.SocketException) { null }
    }
}
