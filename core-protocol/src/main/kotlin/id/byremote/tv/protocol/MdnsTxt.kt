package id.byremote.tv.protocol

/** Parser atribut TXT layanan `_androidtvremote2._tcp`. */
object MdnsTxt {
    const val SERVICE_TYPE: String = "_androidtvremote2._tcp"
    private const val WAKE_PORT_KEY = "wp"

    /** Port wake dari TXT `wp`; null bila tidak ada, bukan angka desimal, atau di luar 1..65535. */
    fun wakePort(txt: Map<String, ByteArray>): Int? {
        val raw = txt[WAKE_PORT_KEY]?.toString(Charsets.US_ASCII)?.trim() ?: return null
        if (raw.isEmpty() || !raw.all { it in '0'..'9' } || raw.length > 5) return null
        return raw.toInt().takeIf { it in 1..65535 }
    }
}
