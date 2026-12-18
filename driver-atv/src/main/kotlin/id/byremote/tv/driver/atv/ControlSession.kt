package id.byremote.tv.driver.atv

import com.google.protobuf.InvalidProtocolBufferException
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.protocol.FrameCorruptException
import id.byremote.tv.protocol.FrameDecoder
import id.byremote.tv.protocol.Framing
import id.byremote.tv.protocol.RemoteCommands
import id.byremote.tv.protocol.RemoteEngine
import id.byremote.tv.protocol.RemoteEvent
import id.byremote.tv.protocol.RemoteFeature
import id.byremote.tv.protocol.RemoteState
import id.byremote.tv.protocol.TvPorts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicBoolean

enum class CloseCause {
    IDENTITY_CHANGED, IO_ERROR, IDLE_TIMEOUT, PEER_CLOSED, LOCAL_CLOSE, PROTOCOL_ERROR, HANDSHAKE_TIMEOUT,
    /** TLS selesai tetapi TV langsung memutus tanpa satu frame pun (SSLException, rx=0): ciri TV tidak lagi mengenali sertifikat klien HP ini (pairing hilang, mis. TV direset). */
    PAIRING_REJECTED;

    /** Penyebab yang tidak boleh memicu reconnect otomatis. */
    val isTerminal: Boolean get() = this == LOCAL_CLOSE || this == IDENTITY_CHANGED
}

sealed interface LinkState {
    data object Idle : LinkState
    data object Connecting : LinkState
    data object Ready : LinkState
    data class Closed(val cause: CloseCause) : LinkState
}

sealed interface PowerResult {
    data object AlreadyOn : PowerResult
    data object Sent : PowerResult
    data object NotConnected : PowerResult
}

/** [dropped]: karakter yang tidak dikirim (tak terpetakan atau tulis gagal); [failed]: tulis ke TV gagal di tengah jalan. */
class TypeResult(val dropped: Int, val failed: Boolean)

sealed interface VoiceStart {
    class Started(val session: VoiceSession) : VoiceStart
    /** Hanya satu sesi suara dalam satu waktu [Komunitas]. */
    data object Busy : VoiceStart
    data object NotConnected : VoiceStart
    /** TV tidak membalas `voice_begin` dalam batas waktu (asisten nonaktif?). */
    data object NoAssistant : VoiceStart
}

class VoiceSession internal constructor(private val owner: ControlSession, val id: Int) {
    private val ended = AtomicBoolean(false)

    /** false setelah [end] atau bila sesi putus; tidak mengirim apa pun pada sesi yang sudah berakhir. */
    suspend fun sendPcm(pcm: ByteArray): Boolean {
        if (ended.get()) return false
        // Statistik untuk log: bukti audio benar-benar terkirim dan tidak senyap (puncak 0 = mikrofon HP memberi nol).
        var i = 0
        while (i + 1 < pcm.size) { val v = Math.abs(((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toInt()); if (v > peak) peak = v; i += 2 }
        val ok = RemoteCommands.voiceChunks(pcm, id).all { owner.send(it) }
        bytes += pcm.size; if (ok) chunks++ else failed++
        return ok
    }
    private var bytes = 0L; private var chunks = 0; private var failed = 0; private var peak = 0

    /** Idempoten: `voice_end` terkirim sekali dan slot suara hanya dilepas bila sesi ini yang aktif. */
    suspend fun end() { if (ended.compareAndSet(false, true)) owner.endVoice(id, bytes, chunks, failed, peak) }
}

/**
 * Sesi kontrol Remote v2 persisten. Satu instance = satu koneksi; buat instance baru untuk reconnect
 * (lihat [Reconnector]). Pembaca berjalan di [scope]; menutup sesi membatalkan pembaca.
 */
class ControlSession(
    private val scope: CoroutineScope,
    enableVoice: Boolean = false,
    enableIme: Boolean = true,
    private val writeTimeoutMs: Long = TlsConnector.WRITE_TIMEOUT_MS,
    private val log: DiagLog? = null,
    /** Diam (tanpa pesan dari TV DAN tanpa kiriman klien) selama ini = koneksi dianggap mati. Referensi androidtvremote2: 16 dtk; TV baru memutus setelah 3 ping tak terjawab (≈15 dtk). */
    private val idleLimitMs: Int = IDLE_TIMEOUT_MS,
    /** Interval bangun pembaca untuk memeriksa idle; soket tidak boleh memblokir lebih lama dari ini. */
    private val pollMs: Int = IDLE_POLL_MS,
) {
    /** Terakhir ada lalu lintas (baca atau tulis). TV hanya mengirim ping saat TIDAK ada perintah (log 16 Des: diam 10 dtk setelah rentetan tombol bukan tanda mati). */
    @Volatile private var lastActivityNanos = System.nanoTime()
    private fun touch() { lastActivityNanos = System.nanoTime() }

    // Penghitung untuk log penutupan: ringkas, tanpa isi pesan.
    private val rxBytes = java.util.concurrent.atomic.AtomicLong(); private val rxFrames = java.util.concurrent.atomic.AtomicInteger()
    private val txFrames = java.util.concurrent.atomic.AtomicInteger(); private val eventCount = java.util.concurrent.atomic.AtomicInteger()
    @Volatile private var openedAtNanos = 0L
    private val requestedFeatures = RemoteFeature.PING or RemoteFeature.KEY or RemoteFeature.POWER or
        RemoteFeature.VOLUME or RemoteFeature.APP_LINK or
        (if (enableIme) RemoteFeature.IME else 0) or (if (enableVoice) RemoteFeature.VOICE else 0)
    private val engine = RemoteEngine(requestedFeatures)
    private val mutableLink = MutableStateFlow<LinkState>(LinkState.Idle)
    private val mutableRemote = MutableStateFlow(engine.state)
    private val mutableEvents = MutableSharedFlow<RemoteEvent>(extraBufferCapacity = EVENT_BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val voiceActive = AtomicBoolean(false)
    @Volatile private var voiceStartedMs = 0L
    @Volatile private var activeVoiceId: Int? = null
    private val closeLock = Any()
    private var connection: TvConnection? = null
    private var reader: Job? = null

    val link: StateFlow<LinkState> get() = mutableLink
    val remote: StateFlow<RemoteState> get() = mutableRemote
    val events: SharedFlow<RemoteEvent> get() = mutableEvents

    suspend fun open(
        host: String,
        identity: ClientIdentity,
        pinnedFingerprint: String,
        port: Int = TvPorts.CONTROL,
        startTimeoutMs: Long = START_TIMEOUT_MS,
    ): LinkState {
        check(mutableLink.value == LinkState.Idle) { "Sesi sudah dipakai" }
        mutableLink.value = LinkState.Connecting
        openedAtNanos = System.nanoTime()
        log?.log("atv_open_start", mapOf("host" to host, "port" to port, "features_requested" to requestedFeatures))
        val conn = try {
            TlsConnector.connect(host, port, identity, PinningTrustManager(pinnedFingerprint, allowFirstUse = false), pollMs, writeTimeoutMs, log)
        } catch (e: TvIdentityChangedException) {
            log?.log("atv_identity_changed", level = LogLevel.ERROR) // sertifikat TV berbeda dari pin: koneksi ditolak (FR-SEC-002)
            return close(CloseCause.IDENTITY_CHANGED)
        } catch (e: IOException) {
            log?.log("atv_open_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            return close(CloseCause.IO_ERROR)
        } catch (e: java.security.GeneralSecurityException) {
            log?.log("atv_open_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            return close(CloseCause.IO_ERROR)
        } catch (e: CancellationException) {
            close(CloseCause.LOCAL_CLOSE)
            throw e
        }
        synchronized(closeLock) {
            // close() bisa terpanggil saat connect berjalan; jangan hidupkan pembaca untuk sesi yang sudah ditutup.
            if (mutableLink.value is LinkState.Closed) { conn.close(); return mutableLink.value }
            connection = conn
            reader = scope.launch { readLoop(conn) }
        }
        val ready = try {
            withTimeoutOrNull(startTimeoutMs) { mutableLink.first { it is LinkState.Ready || it is LinkState.Closed } }
        } catch (e: CancellationException) {
            close(CloseCause.LOCAL_CLOSE)
            throw e
        }
        return ready ?: close(CloseCause.HANDSHAKE_TIMEOUT)
    }

    fun close(cause: CloseCause = CloseCause.LOCAL_CLOSE): LinkState {
        val closed = LinkState.Closed(cause)
        synchronized(closeLock) {
            if (mutableLink.value is LinkState.Closed) return mutableLink.value
            mutableLink.value = closed
            voiceActive.set(false)
            activeVoiceId = null
            connection?.close()
        }
        reader?.cancel()
        val up = if (openedAtNanos > 0) (System.nanoTime() - openedAtNanos) / 1_000_000 else 0L
        log?.log("atv_closed", mapOf("cause" to cause, "uptime_ms" to up, "rx_bytes" to rxBytes.get(), "rx_frames" to rxFrames.get(), "tx_frames" to txFrames.get(), "events" to eventCount.get()),
            if (cause == CloseCause.LOCAL_CLOSE) LogLevel.INFO else LogLevel.WARN)
        return closed
    }

    private suspend fun readLoop(conn: TvConnection) {
        val decoder = FrameDecoder()
        val buffer = ByteArray(READ_BUFFER_BYTES)
        try {
            while (true) {
                val n = try { conn.read(buffer) } catch (e: SocketTimeoutException) {
                    val idleMs = (System.nanoTime() - lastActivityNanos) / 1_000_000
                    if (idleMs < idleLimitMs) continue // masih ada aktivitas klien baru-baru ini; TV memang tidak mengirim ping saat perintah mengalir
                    log?.log("atv_idle_timeout", mapOf("after_ms" to idleMs, "limit_ms" to idleLimitMs), LogLevel.WARN)
                    close(CloseCause.IDLE_TIMEOUT); return
                }
                if (n < 0) { close(CloseCause.PEER_CLOSED); return }
                touch()
                rxBytes.addAndGet(n.toLong())
                for (frame in decoder.feed(buffer.copyOf(n))) { rxFrames.incrementAndGet(); handle(conn, frame) }
            }
        } catch (e: CancellationException) {
            close(CloseCause.LOCAL_CLOSE) // pembatalan scope tidak boleh meninggalkan soket terbuka (no-op bila sudah Closed)
            throw e
        } catch (e: IOException) {
            log?.log("atv_read_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            close(if (e is javax.net.ssl.SSLException && rxFrames.get() == 0) CloseCause.PAIRING_REJECTED else CloseCause.IO_ERROR)
        } catch (e: FrameCorruptException) {
            log?.log("atv_frame_corrupt", level = LogLevel.ERROR)
            close(CloseCause.PROTOCOL_ERROR)
        }
    }

    private suspend fun handle(conn: TvConnection, frame: ByteArray) {
        val msg = try {
            RemoteMessage.parseFrom(frame)
        } catch (e: InvalidProtocolBufferException) {
            log?.log("atv_proto_error", mapOf("bytes" to frame.size), LogLevel.WARN) // isi frame tidak dicatat
            return // pesan tak dikenal diabaikan, aliran tetap sinkron karena panjang frame sudah benar
        }
        val rejected = if (msg.hasRemoteError()) rxKind(msg.remoteError.getMessage()) else null // permintaan yang ditolak TV
        val kind = rxKind(msg)
        val sinceVoice = if (kind.startsWith("voice") && voiceStartedMs > 0) System.currentTimeMillis() - voiceStartedMs else null // jeda dari sesi suara kita mulai
        log?.log("atv_rx", mapOf("kind" to kind, "bytes" to frame.size, "rejected" to rejected, "since_voice_ms" to sinceVoice), LogLevel.DEBUG)
        if (msg.hasRemoteConfigure()) {
            // Identitas dan kemampuan yang TV umumkan (vendor, model, versi layanan, bitmask fitur): bukan data pengguna.
            val cfg = msg.remoteConfigure
            log?.log("atv_tv_config", mapOf("vendor" to cfg.deviceInfo.vendor, "model" to cfg.deviceInfo.model, "service_version" to cfg.deviceInfo.appVersion,
                "tv_features" to cfg.code1, "requested" to requestedFeatures, "active" to (requestedFeatures and cfg.code1)))
        }
        val out = engine.onMessage(msg)
        mutableRemote.value = engine.state
        for (reply in out.replies) { conn.write(Framing.encode(reply.toByteArray())); txFrames.incrementAndGet() }
        if (msg.hasRemotePingRequest()) log?.log("atv_tx", mapOf("kind" to "pong", "ok" to true), LogLevel.DEBUG)
        for (event in out.events) {
            eventCount.incrementAndGet()
            // Hanya jenis peristiwa (dan boolean daya). Nama aplikasi yang sedang diputar dan teks tidak pernah dicatat: itu data pemakaian pengguna.
            when (event) {
                RemoteEvent.Started -> log?.log("atv_ready", mapOf("ms" to (System.nanoTime() - openedAtNanos) / 1_000_000, "features_active" to engine.state.activeFeatures))
                is RemoteEvent.PowerChanged -> log?.log("atv_tv_power", mapOf("on" to event.isOn))
                is RemoteEvent.VolumeChanged -> log?.log("atv_tv_volume", mapOf("level" to event.volume.level, "max" to event.volume.max, "muted" to event.volume.muted))
                RemoteEvent.TvError -> log?.log("atv_tv_error", level = LogLevel.WARN)
                else -> log?.log("atv_event", mapOf("type" to event::class.simpleName), LogLevel.DEBUG)
            }
            mutableEvents.emit(event)
            if (event == RemoteEvent.Started) synchronized(closeLock) {
                if (mutableLink.value == LinkState.Connecting) mutableLink.value = LinkState.Ready
            }
        }
    }

    /** @return false bila sesi tidak siap atau tulis gagal (sesi lalu ditutup). Tidak pernah melempar IOException. */
    suspend fun send(message: RemoteMessage): Boolean {
        val conn = synchronized(closeLock) { if (mutableLink.value == LinkState.Ready) connection else null } ?: return false
        return try {
            conn.write(Framing.encode(message.toByteArray()))
            txFrames.incrementAndGet(); touch()
            true
        } catch (e: IOException) {
            log?.log("atv_send_failed", mapOf("type" to e::class.simpleName), LogLevel.WARN)
            close(CloseCause.IO_ERROR)
            false
        }
    }

    suspend fun pressKey(code: RemoteKeyCode): Boolean {
        val ok = send(RemoteCommands.key(code))
        log?.log("atv_tx", mapOf("kind" to "key", "button" to loggableKey(code), "ok" to ok), LogLevel.DEBUG) // digit disamarkan (bisa PIN)
        return ok
    }

    /**
     * Tekan-tahan (FR-NET-002): START_LONG, lalu [whileHeld] sampai tombol dilepas, lalu END_LONG.
     * END_LONG selalu dicoba di `finally` dan tidak bisa dibatalkan, supaya tombol tidak tertahan di TV.
     */
    suspend fun holdKey(code: RemoteKeyCode, whileHeld: suspend () -> Unit) = holdKey(code, whileHeld, ::send)

    /**
     * START_LONG juga berada di dalam `try`: pembatalan yang tiba tepat setelah byte terkirim membuat `withContext` melempar
     * CancellationException walau TV sudah menerimanya, dan tanpa END_LONG tombol tertahan. [sender] disuntikkan agar kasus itu bisa diuji.
     */
    internal suspend fun holdKey(code: RemoteKeyCode, whileHeld: suspend () -> Unit, sender: suspend (RemoteMessage) -> Boolean) {
        var mayBeHeld = false
        val t0 = System.nanoTime()
        try {
            mayBeHeld = true // dianggap tertekan sebelum menulis: tulis yang dibatalkan bisa saja sudah sampai
            if (!sender(RemoteCommands.key(code, RemoteDirection.START_LONG))) { mayBeHeld = false; return }
            log?.log("atv_hold_start", mapOf("button" to loggableKey(code)), LogLevel.DEBUG)
            whileHeld()
        } finally {
            if (mayBeHeld) {
                withContext(NonCancellable) { sender(RemoteCommands.key(code, RemoteDirection.END_LONG)) }
                log?.log("atv_hold_end", mapOf("button" to loggableKey(code), "ms" to (System.nanoTime() - t0) / 1_000_000), LogLevel.DEBUG)
            }
        }
    }

    suspend fun sendText(text: String): Boolean {
        val s = remote.value
        log?.log("atv_text_send", mapOf("chars" to text.length, "ime_counter" to s.imeCounter, "field_counter" to s.imeFieldCounter), LogLevel.DEBUG) // hanya panjang, tidak pernah isinya
        return send(RemoteCommands.text(text, s.imeCounter, s.imeFieldCounter))
    }

    /**
     * Cadangan bila IME TV tidak menerima teks: setiap karakter dikirim sebagai tombol (a-z, 0-9, spasi, enter, titik, minus).
     * Huruf besar dikirim sebagai huruf kecil; karakter lain dibuang. @return jumlah karakter yang dibuang.
     */
    suspend fun typeByKeys(text: String, gapMs: Long = KEY_TYPING_GAP_MS): TypeResult {
        var dropped = 0; var failed = false
        for ((i, ch) in text.withIndex()) {
            val code = TypingKeys.codeFor(ch)
            if (code == null) { dropped++; continue }
            if (!send(RemoteCommands.key(code))) { dropped += text.length - i; failed = true; break } // hanya yang belum terkirim
            if (gapMs > 0) kotlinx.coroutines.delay(gapMs)
        }
        log?.log("atv_text_send", mapOf("mode" to "keys", "chars" to text.length, "dropped" to dropped, "failed" to failed), LogLevel.DEBUG) // hanya jumlah
        return TypeResult(dropped, failed)
    }

    /**
     * Ketik langsung seperti papan ketik Android TV: bila TV sudah mengumumkan kolom teks aktif (counter dari `ime_key_inject`/`show_request`),
     * teks disisipkan lewat IME (satu-satunya jalur yang diterima kolom pencarian YouTube/Play Store; log 16 Des: kode tombol huruf tidak muncul
     * di TV sementara DEL bekerja). Tanpa kolom aktif jatuh ke kode tombol. @return true bila terkirim.
     */
    suspend fun typeLive(text: String): Boolean {
        val st = remote.value
        val ime = st.imeFieldCounter != 0 || st.imeCounter != 0
        if (!ime) return !typeByKeys(text).failed
        log?.log("atv_type_live", mapOf("chars" to text.length, "path" to "ime"), LogLevel.DEBUG)
        val sent = sendText(text)
        if (sent) observeImeAck(st)
        return sent
    }

    /**
     * Hanya pengamatan (tanpa mengubah perilaku): apakah TV menjawab teks IME dengan memperbarui counter kolom/IME dalam [IME_ACK_WINDOW_MS]?
     * `changed=false` BUKAN bukti teks hilang (TV mungkin tidak menjawab), tetapi bersama keluhan "tidak muncul di TV" log ini membedakan
     * "TV menerima lalu menolak" dari "kolom sudah tidak aktif". Hanya isi counter/waktu yang dicatat, tidak pernah teksnya.
     */
    private fun observeImeAck(before: RemoteState) {
        scope.launch {
            val started = System.nanoTime()
            val after = withTimeoutOrNull(IME_ACK_WINDOW_MS) { remote.first { it.imeCounter != before.imeCounter || it.imeFieldCounter != before.imeFieldCounter } }
            log?.log(
                "atv_ime_ack",
                mapOf("changed" to (after != null), "waited_ms" to (System.nanoTime() - started) / 1_000_000, "counter_before" to before.imeCounter, "field_before" to before.imeFieldCounter),
                if (after != null) LogLevel.DEBUG else LogLevel.INFO,
            )
        }
    }

    suspend fun launchApp(appLink: String): Boolean { log?.log("atv_app_launch", mapOf("scheme" to appLink.substringBefore(':', "?").take(24)), LogLevel.DEBUG); return send(RemoteCommands.launchApp(appLink)) } // tautan tidak dicatat

    /** FR-PWR-001: POWER hanya dikirim bila TV tidur. */
    suspend fun wake(): PowerResult = when {
        link.value != LinkState.Ready -> PowerResult.NotConnected
        remote.value.isOn -> PowerResult.AlreadyOn
        pressKey(RemoteKeyCode.KEYCODE_POWER) -> PowerResult.Sent
        else -> PowerResult.NotConnected
    }.also { log?.log("atv_wake", mapOf("result" to it, "tv_on" to remote.value.isOn)) }

    suspend fun startVoice(timeoutMs: Long = VOICE_BEGIN_TIMEOUT_MS): VoiceStart {
        if (link.value != LinkState.Ready) { log?.log("atv_voice_start", mapOf("result" to "NotConnected"), LogLevel.WARN); return VoiceStart.NotConnected }
        // Fitur suara tidak aktif atau tidak didukung TV: jangan menekan KEYCODE_SEARCH di TV lalu menunggu sia-sia.
        if (remote.value.activeFeatures and RemoteFeature.VOICE == 0) { log?.log("atv_voice_start", mapOf("result" to "NoAssistant", "reason" to "feature_not_active", "features_active" to remote.value.activeFeatures), LogLevel.WARN); return VoiceStart.NoAssistant }
        if (!voiceActive.compareAndSet(false, true)) { log?.log("atv_voice_start", mapOf("result" to "Busy"), LogLevel.WARN); return VoiceStart.Busy }
        val began = try {
            coroutineScope {
                // Berlangganan sebelum KEYCODE_SEARCH dikirim agar `voice_begin` tidak terlewat.
                val waiter = async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(timeoutMs) { events.filterIsInstance<RemoteEvent.VoiceBegan>().first() }
                }
                if (!pressKey(RemoteKeyCode.KEYCODE_SEARCH)) waiter.cancel()
                if (waiter.isCancelled) null else waiter.await()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Tombol dilepas/ketuk cepat saat menunggu TV: tanpa ini flag tertinggal true dan SEMUA tekan berikutnya "Busy" (terlihat di log nyata).
            voiceActive.set(false)
            log?.log("atv_voice_start", mapOf("result" to "Cancelled"), LogLevel.INFO)
            throw e
        }
        val sent = try { began != null && send(RemoteCommands.voiceBegin(began.sessionId)) } catch (e: kotlinx.coroutines.CancellationException) { voiceActive.set(false); throw e }
        if (began == null || !sent) {
            voiceActive.set(false)
            log?.log("atv_voice_start", mapOf("result" to if (link.value == LinkState.Ready) "NoAssistant" else "NotConnected", "reason" to "no_voice_begin", "timeout_ms" to timeoutMs), LogLevel.WARN)
            return if (link.value == LinkState.Ready) VoiceStart.NoAssistant else VoiceStart.NotConnected
        }
        activeVoiceId = began.sessionId
        voiceStartedMs = System.currentTimeMillis()
        log?.log("atv_voice_start", mapOf("result" to "Started", "id" to began.sessionId))
        return VoiceStart.Started(VoiceSession(this, began.sessionId))
    }

    internal suspend fun endVoice(id: Int, bytes: Long = 0, chunks: Int = 0, failed: Int = 0, peak: Int = 0) {
        send(RemoteCommands.voiceEnd(id))
        log?.log("atv_voice_end", mapOf("id" to id, "bytes" to bytes, "chunks" to chunks, "failed" to failed, "peak" to peak))
        if (activeVoiceId == id) { activeVoiceId = null; voiceActive.set(false); voiceStartedMs = 0 }
    }

    companion object {
        const val IME_ACK_WINDOW_MS = 1_500L
        const val KEY_TYPING_GAP_MS = 35L

        /** Konfigurasi yang dipakai aplikasi: IME dan SUARA aktif (tanpa VOICE, fitur suara tidak pernah dinegosiasikan dan startVoice selalu NoAssistant). */
        fun forApp(scope: CoroutineScope, log: DiagLog? = null): ControlSession = ControlSession(scope, enableVoice = true, enableIme = true, log = log)

        /** Nama tombol untuk log: digit disamarkan (urutan angka bisa berupa PIN kunci anak/pembelian). */
        internal fun rxKind(m: RemoteMessage): String = when {
            m.hasRemoteConfigure() -> "configure"; m.hasRemoteSetActive() -> "set_active"; m.hasRemotePingRequest() -> "ping"
            m.hasRemoteImeKeyInject() -> "ime_inject"; m.hasRemoteImeBatchEdit() -> "ime_batch"; m.hasRemoteImeShowRequest() -> "ime_show"
            m.hasRemoteSetVolumeLevel() -> "volume"; m.hasRemoteStart() -> "start"; m.hasRemoteVoiceBegin() -> "voice_begin"
            m.hasRemoteAppLinkLaunchRequest() -> "app_link"; m.hasRemoteVoicePayload() -> "voice_payload"; m.hasRemoteVoiceEnd() -> "voice_end"; m.hasRemoteError() -> "error"
            else -> "other"
        }

        internal fun loggableKey(code: RemoteKeyCode): String = if (code.name.matches(Regex("KEYCODE_[0-9]"))) "DIGIT" else code.name

        /**
         * TV mengirim ping tiap ±5 detik. Dulu 16 detik [Komunitas, library rujukan]; log nyata (73 menit, 10 putus) menunjukkan tiap putus
         * didahului 16 detik sunyi saat tombol terkirim ke sambungan mati. 10 detik = satu ping terlewat dengan sisa jeda; salah deteksi hanya
         * memicu sambung ulang ±1-3 detik.
         */
        const val IDLE_TIMEOUT_MS: Int = 16_000
        const val IDLE_POLL_MS: Int = 4_000
        const val START_TIMEOUT_MS: Long = 5_000
        const val VOICE_BEGIN_TIMEOUT_MS: Long = 2_000
        private const val READ_BUFFER_BYTES = 16 * 1024
        private const val EVENT_BUFFER = 64
    }
}
