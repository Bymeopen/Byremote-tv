package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Base64

/**
 * Samsung Tizen (2016+): WebSocket `/api/v2/channels/samsung.remote.control`. Port 8002 (wss, token di query) dicoba dulu lalu 8001 (ws).
 * Pairing: popup izin di TV; token ada pada event `ms.channel.connect` (`data.token`) dan dipakai ulang sebagai `&token=`.
 *
 * STATUS: ditulis dari fakta protokol yang dibaca dari kode komunitas (xchwarze/samsung-tv-ws-api, LGPL: hanya fakta, tanpa menyalin kode);
 * BELUM diuji di TV Samsung nyata. Nama tombol media (KEY_PLAY dsb.) tidak terverifikasi.
 */
class SamsungLink(
    private val host: String,
    private val token: String?,
    private val pinSha256: String? = null,
    private val appName: String = "Byremote",
    private val prepareSocket: ((java.net.Socket) -> Unit)? = null,
    private val ports: List<Pair<Int, Boolean>> = listOf(8002 to true, 8001 to false),
    private val approvalTimeoutMs: Int = 45_000,
) : VendorLink {
    @Volatile private var fingerprint: String? = null

    override val brand = "samsung"
    private var ws: MiniWebSocket? = null

    override val supportedKeys: Set<RemoteKey> = KEYS.keys

    override suspend fun open(): VendorOpen = withContext(Dispatchers.IO) {
        var last: String = "tidak ada port yang menjawab"
        for ((port, tls) in ports) {
            val name = Base64.getEncoder().encodeToString(appName.toByteArray(Charsets.UTF_8))
            val path = "/api/v2/channels/samsung.remote.control?name=$name" + if (tls && !token.isNullOrEmpty()) "&token=${java.net.URLEncoder.encode(token, "UTF-8")}" else ""
            val sock = try {
                MiniWebSocket.connect(host, port, path, tls = tls, pinSha256 = pinSha256, onPeerFingerprint = { fingerprint = it }, readTimeoutMs = approvalTimeoutMs, prepareSocket = prepareSocket)
            } catch (e: IOException) { last = "port $port: ${e::class.simpleName}"; continue }
            // Baca event sampai connect/unauthorized. Event lain (clientConnect, dsb.) diabaikan.
            try {
                while (true) {
                    val msg = sock.readText()
                    if (msg == null) { sock.close(); last = "TV menutup sambungan"; break }
                    when (MiniJson.field(msg, "event")) {
                        "ms.channel.connect" -> { sock.socketTimeout(0); ws = sock; return@withContext VendorOpen.Ready(MiniJson.field(msg, "token") ?: token, fingerprint) }
                        "ms.channel.unauthorized", "ms.channel.timeOut", "ms.channel.timeout" -> { sock.close(); return@withContext VendorOpen.Rejected }
                        "ms.error" -> { sock.close(); last = "TV melaporkan galat (model terlalu lama?)"; break }
                    }
                }
            } catch (e: java.net.SocketTimeoutException) { sock.close(); return@withContext VendorOpen.Rejected // izin tidak dijawab sampai batas waktu
            } catch (e: IOException) { sock.close(); last = "port $port: ${e::class.simpleName}" }
        }
        VendorOpen.Failed(last)
    }

    override suspend fun press(key: RemoteKey): Boolean = withContext(Dispatchers.IO) {
        val code = KEYS[key] ?: return@withContext false
        val s = ws ?: return@withContext false
        try {
            s.sendText("""{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":${MiniJson.quote(code)},"Option":"false","TypeOfRemote":"SendRemoteKey"}}""")
            true
        } catch (e: IOException) { close(); false }
    }

    override suspend fun awaitClose() {
        val s = ws ?: return
        withContext(Dispatchers.IO) {
            try { while (s.readText() != null) { /* peristiwa dari TV diabaikan */ } } catch (_: IOException) { /* soket sudah rusak atau tertutup; tidak ada yang bisa dipulihkan */ }
        }
        close()
    }

    override fun close() { ws?.close(); ws = null }

    companion object {
        /** Nama tombol dari shortcuts.py (xchwarze) bila ditandai; angka KEY_0..9. Media: tidak terverifikasi. */
        val KEYS: Map<RemoteKey, String> = buildMap {
            put(RemoteKey.POWER, "KEY_POWER"); put(RemoteKey.MUTE, "KEY_MUTE"); put(RemoteKey.VOL_UP, "KEY_VOLUP"); put(RemoteKey.VOL_DOWN, "KEY_VOLDOWN")
            put(RemoteKey.UP, "KEY_UP"); put(RemoteKey.DOWN, "KEY_DOWN"); put(RemoteKey.LEFT, "KEY_LEFT"); put(RemoteKey.RIGHT, "KEY_RIGHT")
            put(RemoteKey.OK, "KEY_ENTER"); put(RemoteKey.BACK, "KEY_RETURN"); put(RemoteKey.HOME, "KEY_HOME"); put(RemoteKey.MENU, "KEY_MENU")
            put(RemoteKey.CHANNEL_UP, "KEY_CHUP"); put(RemoteKey.CHANNEL_DOWN, "KEY_CHDOWN"); put(RemoteKey.GUIDE, "KEY_GUIDE")
            put(RemoteKey.INPUT, "KEY_SOURCE"); put(RemoteKey.INFO, "KEY_INFO"); put(RemoteKey.SETTINGS, "KEY_TOOLS")
            put(RemoteKey.RED, "KEY_RED"); put(RemoteKey.GREEN, "KEY_GREEN"); put(RemoteKey.YELLOW, "KEY_YELLOW"); put(RemoteKey.BLUE, "KEY_BLUE")
            put(RemoteKey.PLAY_PAUSE, "KEY_PLAY"); put(RemoteKey.STOP, "KEY_STOP"); put(RemoteKey.REWIND, "KEY_REWIND"); put(RemoteKey.FAST_FORWARD, "KEY_FF")
            for (d in 0..9) put(RemoteKey.valueOf("DIGIT_$d"), "KEY_$d")
        }
    }
}
