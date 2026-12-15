package id.byremote.tv.controller

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** Prioritas saluran per kemampuan (FR-FB-001, §9.2). */
object DefaultPriorities {
    val ALL: Map<Cap, List<ChannelType>> = mapOf(
        Cap.NAV to listOf(ChannelType.REMOTE_V2, ChannelType.VENDOR_LAN, ChannelType.BT_HID, ChannelType.IR),
        Cap.VOLUME to listOf(ChannelType.REMOTE_V2, ChannelType.VENDOR_LAN, ChannelType.BT_HID, ChannelType.IR),
        Cap.POWER_OFF to listOf(ChannelType.REMOTE_V2, ChannelType.VENDOR_LAN, ChannelType.BT_HID, ChannelType.IR),
        Cap.POWER_ON to listOf(ChannelType.REMOTE_V2, ChannelType.IR),
        Cap.TEXT to listOf(ChannelType.REMOTE_V2, ChannelType.BT_HID),
        Cap.VOICE to listOf(ChannelType.REMOTE_V2),
        Cap.APP_LAUNCH to listOf(ChannelType.REMOTE_V2),
        Cap.MOUSE to listOf(ChannelType.BT_HID),
        Cap.STATUS to listOf(ChannelType.REMOTE_V2),
    )
}

/** Parameter histeresis (FR-FB-001); angkanya [Opini] PRD. */
class Hysteresis(
    val successesToRecover: Int = 2,
    val timeoutsToFail: Int = 2,
    val timeoutWindowMs: Long = 30_000,
    val minSwitchIntervalMs: Long = 10_000,
    val commandTimeoutMs: Long = 3_000,
    /** Teks/suara memakan waktu sebanding panjangnya; batas 3 s akan memotong tempelan panjang di tengah. */
    val longCommandTimeoutMs: Long = 30_000,
    /** Saluran yang ditandai gagal dicoba lagi (setengah-terbuka) setelah selama ini, meski saluran lain masih sehat. */
    val probeAfterMs: Long = 30_000,
)

/**
 * Orkestrator: memilih saluran per perintah menurut prioritas, kesehatan driver, kill switch, dan histeresis.
 * Saluran dianggap gagal setelah [Hysteresis.timeoutsToFail] timeout dalam [Hysteresis.timeoutWindowMs], dan pulih setelah
 * [Hysteresis.successesToRecover] sukses berturut-turut atau saat driver sendiri melaporkan OK kembali.
 * Saluran aktif per `Cap` bersifat lengket: kembali ke prioritas lebih tinggi hanya setelah [Hysteresis.minSwitchIntervalMs];
 * pergantian karena saluran aktif tidak bisa dipakai terjadi segera (perintah harus sampai).
 */
class RemoteController(
    private val drivers: List<TvDriver>,
    private val log: DiagLog,
    private val flags: () -> DriverFlags = { DriverFlags.STABLE },
    private val priorities: Map<Cap, List<ChannelType>> = DefaultPriorities.ALL,
    private val hysteresis: Hysteresis = Hysteresis(),
    private val clock: () -> Long,
) {
    private class Stats {
        val timeoutAt = ArrayDeque<Long>()
        var markedFailed = false
        var successStreak = 0
        var failedAt = 0L
        var lastDriverHealth: Health? = null
        /** Kapan perintah terakhir sukses (0 = belum pernah); dasar antrean singkat. */
        var lastOkAt = 0L
    }

    // Semua status di bawah dilindungi [lock]; kunci hanya dipegang sebentar dan tidak pernah selama driver.send().
    private val lock = Any()
    private val stats = ChannelType.entries.associateWith { Stats() }
    private val current = HashMap<Cap, ChannelType>()
    private val lastSwitchAt = HashMap<Cap, Long>()

    /** Saluran aktif untuk indikator UI (FR-FB-002). */
    fun activeChannel(cap: Cap): ChannelType? = synchronized(lock) { current[cap] }

    /** Status saluran untuk UI (ketersediaan kontrol, chip saluran). */
    fun statuses(): List<ChannelStatus> = drivers.map { d ->
        ChannelStatus(d.channel, d.capabilities, d.supportedKeys, d.health.value, flags().isEnabled(d.channel))
    }

    private fun driver(channel: ChannelType) = drivers.firstOrNull { it.channel == channel }

    private fun usable(channel: ChannelType, cap: Cap): Boolean {
        val d = driver(channel) ?: return false
        if (!flags().isEnabled(channel) || cap !in d.capabilities) return false
        val s = stats.getValue(channel)
        val h = d.health.value
        if (s.lastDriverHealth == Health.FAILED && h != Health.FAILED) { s.markedFailed = false; s.timeoutAt.clear(); s.successStreak = 0 }
        s.lastDriverHealth = h
        if (h == Health.FAILED) return false
        // Setengah-terbuka: setelah probeAfterMs saluran yang ditandai gagal boleh dicoba lagi (pulih bila 2 sukses berturut-turut).
        return !s.markedFailed || clock() - s.failedAt >= hysteresis.probeAfterMs
    }

    private fun canTry(channel: ChannelType, cap: Cap): Boolean {
        val d = driver(channel) ?: return false
        return flags().isEnabled(channel) && cap in d.capabilities && d.health.value != Health.FAILED
    }

    private fun choose(cap: Cap): ChannelType? {
        val order = priorities[cap].orEmpty()
        // Bila semua saluran ditandai gagal, tetap coba yang driver-nya belum FAILED: tanpa upaya ini tidak ada sukses
        // yang bisa memulihkannya (dan perintah pengguna tidak pernah dikirim).
        val best = order.firstOrNull { usable(it, cap) } ?: order.firstOrNull { canTry(it, cap) } ?: return null
        val now = clock()
        val cur = current[cap]
        val chosen = when {
            cur == null -> best
            cur == best -> cur
            usable(cur, cap) && now - (lastSwitchAt[cap] ?: Long.MIN_VALUE / 2) < hysteresis.minSwitchIntervalMs -> cur
            else -> best
        }
        if (chosen != cur) {
            if (cur != null) log.log("channel_switch", mapOf("cap" to cap, "from" to cur, "to" to chosen))
            current[cap] = chosen
            lastSwitchAt[cap] = now
        }
        return chosen
    }

    /**
     * Antrean singkat: saat sambungan sedang pulih (beberapa detik; terlihat 2-3 s di log nyata) tombol navigasi/volume ditahan
     * sampai saluran sehat lagi, bukan dibuang dengan "gagal dikirim". Hanya bila saluran itu baru saja sehat atau sedang menyambung:
     * TV yang memang mati tidak membuat setiap ketukan menunggu.
     */
    private suspend fun awaitHealthy(cap: Cap) {
        val candidates = priorities[cap].orEmpty().mapNotNull(::driver).filter { flags().isEnabled(it.channel) && cap in it.capabilities }
        if (candidates.isEmpty() || candidates.any { it.health.value == Health.OK }) return
        val recent = synchronized(lock) { candidates.any { d -> val s = stats.getValue(d.channel); d.health.value == Health.DEGRADED || (s.lastOkAt > 0 && clock() - s.lastOkAt < RECENT_OK_MS) } }
        if (!recent) return
        val t0 = clock()
        kotlinx.coroutines.withTimeoutOrNull(QUEUE_WAIT_MS) { while (candidates.none { it.health.value == Health.OK }) kotlinx.coroutines.delay(QUEUE_POLL_MS) }
        log.log("ctl_queued", mapOf("cap" to cap, "waited_ms" to (clock() - t0), "ok" to candidates.any { it.health.value == Health.OK }), LogLevel.INFO)
    }

    suspend fun send(command: Command): Dispatch {
        if (command.cap in QUEUEABLE) awaitHealthy(command.cap)
        val t0 = clock()
        val first = priorities[command.cap]?.firstOrNull()
        val channel = synchronized(lock) { choose(command.cap) }
        if (channel == null) {
            log.log("no_channel", mapOf("cap" to command.cap))
            return Dispatch(command, null, CommandResult.Unsupported, fallback = false)
        }
        val fallback = channel != first
        if (fallback) log.log("fallback", mapOf("cap" to command.cap, "channel" to channel), LogLevel.DEBUG) // satu per perintah bila hanya satu saluran aktif: ctl_cmd sudah memuat fallback=
        val result = try {
            // Ketik huruf demi huruf butuh waktu sebanding panjang teks (±35 ms per huruf); batas tetap membuat teks panjang terpotong.
            val limit = if (command.cap == Cap.TEXT || command.cap == Cap.VOICE) maxOf(hysteresis.longCommandTimeoutMs, ((command.payload as? String)?.length ?: 0) * TEXT_MS_PER_CHAR + TEXT_MARGIN_MS) else hysteresis.commandTimeoutMs
            withTimeout(limit) { checkNotNull(driver(channel)).send(command) }
        } catch (e: TimeoutCancellationException) {
            CommandResult.Timeout
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Kontrak driver: kegagalan dikembalikan sebagai Failed. Exception tak terduga tidak boleh menjatuhkan pemanggil.
            log.log("driver_exception", mapOf("channel" to channel, "type" to e::class.simpleName))
            CommandResult.Failed("exception")
        }
        // Batas waktu teks/suara bukan tanda saluran rusak: jangan ikut hitungan kegagalan (dua tempel panjang menandai saluran sehat gagal).
        if (!(result == CommandResult.Timeout && (command.cap == Cap.TEXT || command.cap == Cap.VOICE))) synchronized(lock) { record(channel, result) }
        // Saluran "sehat" tapi pengiriman gagal (mis. Remote v2 sedang menyambung ulang): arahkan SEKALI ke saluran berikutnya
        // supaya tombol tidak hilang saat Bluetooth siap. Navigasi, volume, dan daya: Failed berarti tidak terkirim, jadi mengulangnya
        // aman (berbeda dengan teks yang bisa terkirim sebagian, dan dengan Timeout daya yang bisa terlanjur sampai).
        if (result is CommandResult.Failed && command.cap in RETRYABLE) {
            val next = synchronized(lock) { priorities[command.cap].orEmpty().firstOrNull { it != channel && canTry(it, command.cap) } }
            if (next != null) {
                val retry = try { withTimeout(hysteresis.commandTimeoutMs) { checkNotNull(driver(next)).send(command) } }
                    catch (e: TimeoutCancellationException) { CommandResult.Timeout }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { CommandResult.Failed("exception") }
                synchronized(lock) { record(next, retry) }
                log.log("ctl_cmd_retry", mapOf("cap" to command.cap, "from" to channel, "to" to next, "result" to retry::class.simpleName), LogLevel.INFO)
                if (retry == CommandResult.Ok) return Dispatch(command, next, retry, fallback = true)
            }
        }
        // Satu baris per perintah (DEBUG): saluran, hasil, dan latensi. Isi perintah (teks, tautan, tombol) tidak dicatat di sini.
        log.log("ctl_cmd", mapOf("cap" to command.cap, "cmd" to (if (command.name.startsWith("DIGIT")) "DIGIT" else command.name), "channel" to channel, "result" to result::class.simpleName, "fallback" to fallback, "ms" to (clock() - t0)),
            if (result == CommandResult.Ok) LogLevel.DEBUG else LogLevel.INFO)
        return Dispatch(command, channel, result, fallback)
    }

    private fun record(channel: ChannelType, result: CommandResult) {
        val s = stats.getValue(channel)
        val now = clock()
        when (result) {
            CommandResult.Ok -> {
                s.lastOkAt = now
                s.successStreak++
                if (s.markedFailed && s.successStreak >= hysteresis.successesToRecover) {
                    s.markedFailed = false; s.timeoutAt.clear()
                    log.log("channel_recovered", mapOf("channel" to channel))
                }
            }
            CommandResult.Timeout -> {
                s.successStreak = 0
                s.timeoutAt.addLast(now)
                while (s.timeoutAt.isNotEmpty() && now - s.timeoutAt.first() > hysteresis.timeoutWindowMs) s.timeoutAt.removeFirst()
                if (s.markedFailed) {
                    s.failedAt = now // gagal lagi saat probe: tunda probe berikutnya
                } else if (s.timeoutAt.size >= hysteresis.timeoutsToFail) {
                    s.markedFailed = true
                    s.failedAt = now
                    log.log("channel_failed", mapOf("channel" to channel))
                }
            }
            is CommandResult.Failed -> s.successStreak = 0
            CommandResult.Unsupported -> Unit
        }
    }
    private companion object {
        // Daya ikut: Failed berarti tidak terkirim (Wi-Fi: sesi belum siap; Bluetooth: tidak tersambung). Timeout TIDAK diulang, karena toggle daya bisa terlanjur sampai.
        val RETRYABLE = setOf(Cap.NAV, Cap.VOLUME, Cap.POWER_OFF, Cap.POWER_ON)
        val QUEUEABLE = setOf(Cap.NAV, Cap.VOLUME)
        const val QUEUE_WAIT_MS = 3_000L
        const val TEXT_MS_PER_CHAR = 60L
        const val TEXT_MARGIN_MS = 5_000L
        const val QUEUE_POLL_MS = 100L
        const val RECENT_OK_MS = 10_000L
    }
}
