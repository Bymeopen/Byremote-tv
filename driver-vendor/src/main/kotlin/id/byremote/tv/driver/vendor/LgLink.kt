package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URI

/**
 * LG webOS: SSAP lewat WebSocket (`wss://IP:3001`, cadangan `ws://IP:3000`). Pairing `PROMPT` (izin di layar TV) menghasilkan `client-key`.
 * Tombol navigasi lewat soket kedua (`getPointerInputSocket`) dengan pesan teks `type:button\nname:UP\n\n`; daya dan volume lewat SSAP.
 *
 * STATUS: ditulis dari kode klien komunitas (PyWebOSTV, bscpylgtv) yang dibaca ringkasannya; BELUM diuji di TV LG nyata. Manifest izin di sini
 * TANPA blok tanda tangan LG (konstannya tidak terbaca utuh): TV mungkin hanya memberi izin dasar, sehingga sebagian perintah bisa ditolak.
 * Daftar manifest bersifat data supaya mudah diganti setelah diuji di perangkat.
 */
class LgLink(
    private val host: String,
    private val clientKey: String?,
    private val pinSha256: String? = null,
    private val prepareSocket: ((java.net.Socket) -> Unit)? = null,
    private val ports: List<Pair<Int, Boolean>> = listOf(3001 to true, 3000 to false),
    private val approvalTimeoutMs: Int = 60_000,
) : VendorLink {
    @Volatile private var fingerprint: String? = null

    override val brand = "lg"
    private var main: MiniWebSocket? = null
    private var pointer: MiniWebSocket? = null
    private var nextId = 1

    override val supportedKeys: Set<RemoteKey> = BUTTONS.keys + RemoteKey.POWER

    override suspend fun open(): VendorOpen = withContext(Dispatchers.IO) {
        var last = "tidak ada port yang menjawab"
        for ((port, tls) in ports) {
            val sock = try { MiniWebSocket.connect(host, port, "/", tls = tls, pinSha256 = pinSha256, onPeerFingerprint = { fingerprint = it }, readTimeoutMs = approvalTimeoutMs, prepareSocket = prepareSocket) }
            catch (e: IOException) { last = "port $port: ${e::class.simpleName}"; continue }
            try {
                sock.sendText(registerMessage(clientKey))
                var key: String? = null
                while (key == null) {
                    val msg = sock.readText()
                    if (msg == null) { last = "TV menutup sambungan"; break }
                    when (MiniJson.field(msg, "type")) {
                        "registered" -> key = MiniJson.field(msg, "client-key")
                        "error" -> { sock.close(); return@withContext if (msg.contains("403") || msg.contains("denied", true) || msg.contains("cancel", true)) VendorOpen.Rejected else VendorOpen.Failed("TV: ${MiniJson.field(msg, "error") ?: "galat"}") }
                    }
                }
                if (key == null) { sock.close(); continue }
                sock.socketTimeout(10_000)
                // Soket penunjuk untuk tombol: minta alamatnya lewat SSAP.
                sock.sendText("""{"type":"request","id":"ptr_${nextId++}","uri":"ssap://com.webos.service.networkinput/getPointerInputSocket"}""")
                var path: String? = null
                while (path == null) {
                    val msg = sock.readText() ?: break
                    path = MiniJson.field(msg, "socketPath")
                    if (path == null && MiniJson.field(msg, "type") == "error") break
                }
                sock.socketTimeout(0)
                main = sock
                pointer = path?.let { openPointer(it) } // null = tombol navigasi tidak tersedia (izin kurang); volume/daya via SSAP tetap bisa
                return@withContext VendorOpen.Ready(key, fingerprint)
            } catch (e: java.net.SocketTimeoutException) { sock.close(); return@withContext VendorOpen.Rejected
            } catch (e: IOException) { sock.close(); last = "port $port: ${e::class.simpleName}" }
        }
        VendorOpen.Failed(last)
    }

    private fun openPointer(socketPath: String): MiniWebSocket? = try {
        val u = URI(socketPath)
        val tls = u.scheme.equals("wss", true)
        MiniWebSocket.connect(u.host ?: host, if (u.port > 0) u.port else if (tls) 443 else 80, (u.rawPath ?: "/") + (u.rawQuery?.let { "?$it" } ?: ""), tls = tls, pinSha256 = fingerprint ?: pinSha256, readTimeoutMs = 0, prepareSocket = prepareSocket)
    } catch (e: Exception) { null }

    override suspend fun press(key: RemoteKey): Boolean = withContext(Dispatchers.IO) {
        try {
            when (key) {
                RemoteKey.POWER -> { main?.sendText("""{"type":"request","id":"pwr_${nextId++}","uri":"ssap://system/turnOff"}""") ?: return@withContext false; true }
                else -> {
                    val name = BUTTONS[key] ?: return@withContext false
                    val p = pointer
                    if (p != null) { p.sendText("type:button\nname:$name\n\n"); true }
                    else when (key) { // tanpa soket penunjuk: volume lewat SSAP
                        RemoteKey.VOL_UP -> { main?.sendText("""{"type":"request","id":"v_${nextId++}","uri":"ssap://audio/volumeUp"}""") ?: return@withContext false; true }
                        RemoteKey.VOL_DOWN -> { main?.sendText("""{"type":"request","id":"v_${nextId++}","uri":"ssap://audio/volumeDown"}""") ?: return@withContext false; true }
                        else -> false
                    }
                }
            }
        } catch (e: IOException) { close(); false }
    }

    override suspend fun awaitClose() {
        val s = main ?: return
        withContext(Dispatchers.IO) { try { while (s.readText() != null) { /* respons SSAP diabaikan */ } } catch (_: IOException) { /* soket sudah rusak atau tertutup; tidak ada yang bisa dipulihkan */ } }
        close()
    }

    override fun close() { pointer?.close(); pointer = null; main?.close(); main = null }

    companion object {
        /** Izin dasar SSAP (nama dari dokumentasi komunitas); tanpa tanda tangan LG. */
        val PERMISSIONS = listOf("LAUNCH", "LAUNCH_WEBAPP", "APP_TO_APP", "CLOSE", "TEST_OPEN", "TEST_PROTECTED", "CONTROL_AUDIO", "CONTROL_DISPLAY", "CONTROL_INPUT_JOYSTICK",
            "CONTROL_INPUT_MEDIA_PLAYBACK", "CONTROL_INPUT_TEXT", "CONTROL_INPUT_TV", "CONTROL_MOUSE_AND_KEYBOARD", "CONTROL_POWER", "READ_APP_STATUS", "READ_CURRENT_CHANNEL",
            "READ_INPUT_DEVICE_LIST", "READ_INSTALLED_APPS", "READ_NETWORK_STATE", "READ_POWER_STATE", "READ_RUNNING_APPS", "READ_TV_CHANNEL_LIST", "WRITE_NOTIFICATION_TOAST")

        fun registerMessage(clientKey: String?): String = buildString {
            append("""{"type":"register","id":"register_0","payload":{"forcePairing":false,"pairingType":"PROMPT",""")
            if (!clientKey.isNullOrEmpty()) append(""""client-key":${MiniJson.quote(clientKey)},""")
            append(""""manifest":{"manifestVersion":1,"appVersion":"1.1","permissions":[""")
            append(PERMISSIONS.joinToString(",") { MiniJson.quote(it) })
            append("]}}}")
        }

        /** Nama tombol pada soket penunjuk (PyWebOSTV InputControl). */
        val BUTTONS: Map<RemoteKey, String> = buildMap {
            put(RemoteKey.UP, "UP"); put(RemoteKey.DOWN, "DOWN"); put(RemoteKey.LEFT, "LEFT"); put(RemoteKey.RIGHT, "RIGHT"); put(RemoteKey.OK, "ENTER")
            put(RemoteKey.BACK, "BACK"); put(RemoteKey.HOME, "HOME"); put(RemoteKey.MENU, "MENU"); put(RemoteKey.INFO, "INFO")
            put(RemoteKey.MUTE, "MUTE"); put(RemoteKey.VOL_UP, "VOLUMEUP"); put(RemoteKey.VOL_DOWN, "VOLUMEDOWN")
            put(RemoteKey.CHANNEL_UP, "CHANNELUP"); put(RemoteKey.CHANNEL_DOWN, "CHANNELDOWN")
            put(RemoteKey.RED, "RED"); put(RemoteKey.GREEN, "GREEN"); put(RemoteKey.YELLOW, "YELLOW"); put(RemoteKey.BLUE, "BLUE")
            put(RemoteKey.PLAY_PAUSE, "PLAY"); put(RemoteKey.STOP, "STOP"); put(RemoteKey.REWIND, "REWIND"); put(RemoteKey.FAST_FORWARD, "FASTFORWARD")
            for (d in 0..9) put(RemoteKey.valueOf("DIGIT_$d"), "$d")
        }
    }
}
