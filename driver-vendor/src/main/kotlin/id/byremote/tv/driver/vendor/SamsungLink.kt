package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.RemoteKey
import java.io.IOException
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLHandshakeException

/**
 * Samsung Tizen (2016+): WebSocket `/api/v2/channels/samsung.remote.control`. Port 8002 (wss, token di query) dicoba dulu lalu 8001 (ws).
 * Pairing: popup izin di TV; token ada pada event `ms.channel.connect` (`data.token`) dan dipakai ulang sebagai `&token=`.
 *
 * Keamanan: bila [pinSha256] ada, sambungan HARUS wss dengan sertifikat yang sama; tidak ada fallback ke ws polos (token tidak dikirim ke penyerang).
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
    private val live = AtomicReference<MiniWebSocket?>(null)
    @Volatile private var opening: MiniWebSocket? = null

    override val brand = "samsung"
    override val supportedKeys: Set<RemoteKey> = KEYS.keys

    override suspend fun open(): VendorOpen = blockingCancellable(onCancel = { closeAll() }) {
        var last = "tidak ada port yang menjawab"
        for ((port, tls) in ports) {
            if (!tls && pinSha256 != null) continue // sudah dipin: tidak pernah turun ke ws polos
            val name = Base64.getEncoder().encodeToString(appName.toByteArray(Charsets.UTF_8))
            val path = "/api/v2/channels/samsung.remote.control?name=$name" + if (tls && !token.isNullOrEmpty()) "&token=${java.net.URLEncoder.encode(token, "UTF-8")}" else ""
            val sock = try {
                MiniWebSocket.connect(host, port, path, tls = tls, pinSha256 = pinSha256, onPeerFingerprint = { fingerprint = it }, readTimeoutMs = approvalTimeoutMs, prepareSocket = prepareSocket)
            } catch (e: SSLHandshakeException) {
                if (pinSha256 != null) return@blockingCancellable VendorOpen.Failed("sertifikat TV berubah") // jangan coba port lain
                last = "port $port: ${e::class.simpleName}"; continue
            } catch (e: IOException) { last = "port $port: ${e::class.simpleName}"; continue }
            opening = sock
            try {
                val deadline = System.currentTimeMillis() + approvalTimeoutMs // batas TOTAL: event acak/ping dari peer tidak memperpanjangnya
                while (System.currentTimeMillis() < deadline) {
                    val msg = sock.readText()
                    if (msg == null) { sock.close(); last = "TV menutup sambungan"; break }
                    when (MiniJson.field(msg, "event")) {
                        "ms.channel.connect" -> { sock.socketTimeout(0); live.set(sock); opening = null; return@blockingCancellable VendorOpen.Ready(MiniJson.field(msg, "token") ?: token, fingerprint) }
                        "ms.channel.unauthorized", "ms.channel.timeOut", "ms.channel.timeout" -> { sock.close(); return@blockingCancellable VendorOpen.Rejected }
                        "ms.error" -> { sock.close(); last = "TV melaporkan galat (model terlalu lama?)"; break }
                    }
                }
                if (sock !== live.get()) { sock.close(); if (System.currentTimeMillis() >= deadline) last = "izin tidak dijawab" }
            } catch (e: java.net.SocketTimeoutException) {
                sock.close()
                // Timeout saat menunggu izin = penolakan HANYA pada pairing pertama; dengan token tersimpan TV sekadar lambat/standby: bukan "ditolak".
                return@blockingCancellable if (token == null) VendorOpen.Rejected else VendorOpen.Failed("TV tidak menjawab")
            } catch (e: IOException) { sock.close(); last = "port $port: ${e::class.simpleName}" }
            finally { opening = null }
        }
        VendorOpen.Failed(last)
    }

    override suspend fun press(key: RemoteKey): Boolean = blockingCancellable(onCancel = { closeAll() }) {
        val code = KEYS[key] ?: return@blockingCancellable false
        val s = live.get() ?: return@blockingCancellable false
        try {
            s.sendText("""{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":${MiniJson.quote(code)},"Option":"false","TypeOfRemote":"SendRemoteKey"}}""")
            true
        } catch (e: IOException) { close(); false }
    }

    override suspend fun awaitClose() {
        val s = live.get() ?: return
        blockingCancellable(onCancel = { closeAll() }) { try { while (s.readText() != null) { /* peristiwa dari TV diabaikan */ } } catch (_: IOException) { /* sambungan putus */ } }
        close()
    }

    private fun closeAll() { opening?.close(); live.get()?.close() }

    override fun close() { closeAll(); live.set(null) }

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
