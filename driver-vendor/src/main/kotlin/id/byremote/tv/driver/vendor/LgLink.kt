package id.byremote.tv.driver.vendor

import id.byremote.tv.controller.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLHandshakeException

/**
 * LG webOS: SSAP lewat WebSocket (`wss://IP:3001`, cadangan `ws://IP:3000`). Pairing `PROMPT` (izin di layar TV) menghasilkan `client-key`.
 * Tombol navigasi lewat soket kedua (`getPointerInputSocket`) dengan pesan teks `type:button\nname:UP\n\n`; daya dan volume lewat SSAP.
 *
 * Keamanan: bila [pinSha256] ada, hanya wss dengan sertifikat yang sama (tanpa fallback ke ws polos); soket penunjuk hanya ke host TV yang sama.
 *
 * STATUS: ditulis dari kode klien komunitas (PyWebOSTV, bscpylgtv) yang dibaca ringkasannya; BELUM diuji di TV LG nyata. Manifest izin di sini
 * TANPA blok tanda tangan LG (konstannya tidak terbaca utuh): TV mungkin hanya memberi izin dasar, sehingga sebagian perintah bisa ditolak.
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
    private val main = AtomicReference<MiniWebSocket?>(null)
    private val pointer = AtomicReference<MiniWebSocket?>(null)
    @Volatile private var opening: MiniWebSocket? = null
    private val nextId = AtomicInteger(1)

    override val brand = "lg"
    override val supportedKeys: Set<RemoteKey> = BUTTONS.keys + RemoteKey.POWER

    override suspend fun open(): VendorOpen = blockingCancellable(onCancel = { closeAll() }) {
        var last = "tidak ada port yang menjawab"
        for ((port, tls) in ports) {
            if (!tls && pinSha256 != null) continue // sudah dipin: client-key tidak pernah dikirim lewat ws polos
            val sock = try { MiniWebSocket.connect(host, port, "/", tls = tls, pinSha256 = pinSha256, onPeerFingerprint = { fingerprint = it }, readTimeoutMs = approvalTimeoutMs, prepareSocket = prepareSocket) }
            catch (e: SSLHandshakeException) {
                if (pinSha256 != null) return@blockingCancellable VendorOpen.Failed("sertifikat TV berubah")
                last = "port $port: ${e::class.simpleName}"; continue
            } catch (e: IOException) { last = "port $port: ${e::class.simpleName}"; continue }
            opening = sock
            try {
                sock.sendText(registerMessage(clientKey))
                val deadline = System.currentTimeMillis() + approvalTimeoutMs // batas TOTAL menunggu izin
                var key: String? = null
                while (key == null && System.currentTimeMillis() < deadline) {
                    val msg = sock.readText()
                    if (msg == null) { last = "TV menutup sambungan"; break }
                    when (MiniJson.field(msg, "type")) {
                        "registered" -> key = MiniJson.field(msg, "client-key")
                        "error" -> {
                            sock.close()
                            val err = MiniJson.field(msg, "error") ?: ""
                            return@blockingCancellable if (err.startsWith("403") || err.contains("denied", true) || err.contains("cancel", true)) VendorOpen.Rejected else VendorOpen.Failed("TV: ${err.take(40).ifEmpty { "galat" }}")
                        }
                    }
                }
                if (key == null) { sock.close(); if (System.currentTimeMillis() >= deadline) last = "izin tidak dijawab"; continue }
                // Soket penunjuk untuk tombol: minta alamatnya lewat SSAP. Timeout/galat di sini TIDAK membatalkan pendaftaran (key sudah didapat).
                var path: String? = null
                try {
                    sock.socketTimeout(10_000)
                    sock.sendText("""{"type":"request","id":"ptr_${nextId.getAndIncrement()}","uri":"ssap://com.webos.service.networkinput/getPointerInputSocket"}""")
                    while (path == null) {
                        val msg = sock.readText() ?: break
                        path = MiniJson.field(msg, "socketPath")
                        if (path == null && MiniJson.field(msg, "type") == "error") break
                    }
                } catch (_: java.net.SocketTimeoutException) { /* tanpa soket penunjuk: volume dan daya lewat SSAP tetap bisa */ }
                sock.socketTimeout(0)
                main.set(sock); opening = null
                pointer.set(path?.let { openPointer(it) })
                return@blockingCancellable VendorOpen.Ready(key, fingerprint)
            } catch (e: java.net.SocketTimeoutException) {
                sock.close()
                // Timeout menunggu izin = penolakan hanya pada pairing pertama; dengan client-key tersimpan TV sekadar lambat/standby.
                return@blockingCancellable if (clientKey == null) VendorOpen.Rejected else VendorOpen.Failed("TV tidak menjawab")
            } catch (e: IOException) { sock.close(); last = "port $port: ${e::class.simpleName}" }
            finally { opening = null }
        }
        VendorOpen.Failed(last)
    }

    private fun openPointer(socketPath: String): MiniWebSocket? = try {
        val u = URI(socketPath)
        val tls = u.scheme.equals("wss", true)
        // Hanya host TV yang sama: TV (atau penyerang) tidak boleh mengarahkan soket tombol ke alamat LAN lain.
        if (u.host != host) null else MiniWebSocket.connect(host, if (u.port > 0) u.port else if (tls) 443 else 80, (u.rawPath ?: "/") + (u.rawQuery?.let { "?$it" } ?: ""),
            tls = tls, pinSha256 = fingerprint ?: pinSha256, readTimeoutMs = 0, prepareSocket = prepareSocket)
    } catch (e: Exception) { null }

    override suspend fun press(key: RemoteKey): Boolean = blockingCancellable(onCancel = { closeAll() }) {
        try {
            when (key) {
                RemoteKey.POWER -> { (main.get() ?: return@blockingCancellable false).sendText("""{"type":"request","id":"pwr_${nextId.getAndIncrement()}","uri":"ssap://system/turnOff"}"""); true }
                else -> {
                    val name = BUTTONS[key] ?: return@blockingCancellable false
                    val p = pointer.get()
                    if (p != null) { p.sendText("type:button\nname:$name\n\n"); true }
                    else when (key) { // tanpa soket penunjuk: volume lewat SSAP
                        RemoteKey.VOL_UP -> { (main.get() ?: return@blockingCancellable false).sendText("""{"type":"request","id":"v_${nextId.getAndIncrement()}","uri":"ssap://audio/volumeUp"}"""); true }
                        RemoteKey.VOL_DOWN -> { (main.get() ?: return@blockingCancellable false).sendText("""{"type":"request","id":"v_${nextId.getAndIncrement()}","uri":"ssap://audio/volumeDown"}"""); true }
                        else -> false
                    }
                }
            }
        } catch (e: IOException) { close(); false }
    }

    override suspend fun awaitClose() {
        val s = main.get() ?: return
        // Soket penunjuk juga harus dibaca: ping dari TV hanya dibalas saat dibaca, tanpa itu TV berhak memutusnya dan tombol berikutnya gagal.
        coroutineScope {
            pointer.get()?.let { p -> launch(Dispatchers.IO) { drain(p); if (pointer.compareAndSet(p, null)) p.close() } } // putus sendiri: volume jatuh ke SSAP
            try { blockingCancellable(onCancel = { closeAll() }) { drain(s) } } finally { close() } // close() membangunkan pembaca soket penunjuk
        }
    }

    private fun drain(s: MiniWebSocket) {
        try { while (s.readText() != null) { /* respons dan peristiwa SSAP diabaikan */ } } catch (_: IOException) { /* sambungan putus */ }
    }

    private fun closeAll() { opening?.close(); pointer.get()?.close(); main.get()?.close() }

    override fun close() { closeAll(); pointer.set(null); main.set(null) }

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
