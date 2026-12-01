package id.byremote.tv.controller

/** Potret keadaan sistem untuk laporan. Sengaja tanpa pengenal perangkat (serial, ID iklan/Android) dan tanpa IP/MAC. */
data class SystemInfo(
    val appVersion: String,
    /** Identitas build: commit git + jenis (debug/release). Nama versi sama di semua build rc, jadi tanpa ini laporan tidak bisa dikaitkan ke APK tertentu. */
    val buildId: String,
    val versionCode: Int,
    val sdk: Int,
    val manufacturer: String,
    val model: String,
    val locale: String,
    val permissions: Map<String, Boolean>,
    val wifiConnected: Boolean?,
    val bluetoothOn: Boolean?,
    val hasIrEmitter: Boolean,
    val channels: List<ChannelStatus>,
    val settings: Map<String, String>,
    val flags: String,
    /** Keadaan lingkungan bebas-skema (jaringan, baterai, fitur perangkat, layar, ...); nilai disamarkan saat dirender. Tanpa SSID/IP/pengenal perangkat. */
    val environment: Map<String, String> = emptyMap(),
    /** Ringkasan TV yang sedang aktif (identitas yang TV umumkan, fitur aktif, volume, saluran aktif). Tanpa nama aplikasi yang diputar. */
    val tv: Map<String, String> = emptyMap(),
)

object SystemReport {
    /** Laporan teks: header sistem, lalu log. Semua nilai bebas disamarkan lewat [DiagLog.mask]. */
    fun render(info: SystemInfo, nowMs: Long, logLines: List<String>): String = buildString {
        fun v(x: String) = DiagLog.mask(x).map { if (it.isISOControl()) ' ' else it }.joinToString("").take(120)
        appendLine("Byremote TV - laporan sistem")
        appendLine("waktu_ms=$nowMs")
        appendLine("aplikasi=${v(info.appVersion)} (${info.versionCode}) build=${v(info.buildId)}")
        appendLine("android_sdk=${info.sdk} perangkat=${v(info.manufacturer)} ${v(info.model)} bahasa=${v(info.locale)}")
        appendLine("wifi=${info.wifiConnected ?: "tidak diketahui"} bluetooth=${info.bluetoothOn ?: "tidak diketahui"} emitter_ir=${info.hasIrEmitter}")
        appendLine("izin: " + info.permissions.entries.sortedBy { it.key }.joinToString(" ") { "${v(it.key)}=${if (it.value) "ya" else "tidak"}" })
        appendLine("saluran: " + if (info.channels.isEmpty()) "tidak ada" else info.channels.joinToString("; ") { "${it.type} health=${it.health} terhubung=${it.connected}" })
        appendLine("pengaturan: " + info.settings.entries.sortedBy { it.key }.joinToString(" ") { "${v(it.key)}=${v(it.value)}" })
        appendLine("flag: ${v(info.flags)}")
        if (info.environment.isNotEmpty()) {
            appendLine("lingkungan:")
            info.environment.entries.sortedBy { it.key }.forEach { appendLine("  ${v(it.key)}=${v(it.value)}") }
        }
        if (info.tv.isNotEmpty()) {
            appendLine("tv_aktif:")
            info.tv.entries.sortedBy { it.key }.forEach { appendLine("  ${v(it.key)}=${v(it.value)}") }
        }
        val sum = LogStats.summarize(logLines)
        appendLine("ringkasan: baris=${sum.total} " + LogLevel.entries.joinToString(" ") { "${it.name}=${sum.byLevel[it] ?: 0}" })
        if (sum.topEvents.isNotEmpty()) appendLine("peristiwa_teratas: " + sum.topEvents.joinToString(" ") { "${it.first}=${it.second}" })
        sum.latencyByChannel.forEach { (ch, l) -> appendLine("latensi_perintah[$ch]: n=${l.count} p50=${l.p50}ms p95=${l.p95}ms max=${l.max}ms") }
        // TERBARU DI ATAS: bila laporan terpotong (batas tempel chat/papan klip), yang hilang adalah baris tertua, bukan kejadian terakhir yang paling dibutuhkan.
        appendLine("--- log (${logLines.size} baris, terbaru di atas) ---")
        logLines.asReversed().forEach { appendLine(it) }
    }
}

/** Ringkasan crash untuk log: hanya nama kelas dan lokasi frame; pesan pengecualian TIDAK disertakan (bisa memuat data pengguna). */
object CrashFormat {
    fun fields(t: Throwable, maxFrames: Int = 6): Map<String, Any?> {
        val m = linkedMapOf<String, Any?>("type" to t::class.java.name)
        t.stackTrace.take(maxFrames).forEachIndexed { i, f -> m["f$i"] = "${f.className.substringAfterLast('.')}.${f.methodName}:${f.lineNumber}" }
        t.cause?.let { m["cause"] = it::class.java.name }
        return m
    }
}
