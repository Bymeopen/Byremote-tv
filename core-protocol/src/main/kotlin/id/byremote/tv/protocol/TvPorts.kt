package id.byremote.tv.protocol

/**
 * Satu-satunya tempat definisi port. Sumber sekunder bertentangan soal pairing/kontrol (Q-10),
 * jadi nilai ini harus dikonfirmasi di perangkat (S-01 + Wireshark). Default mengikuti library
 * androidtvremote2: pairing 6467, kontrol 6466; wake 6465 [Komunitas].
 */
object TvPorts {
    const val PAIRING: Int = 6467
    const val CONTROL: Int = 6466
    const val WAKE: Int = 6465
}
