package id.byremote.tv.android

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel

/**
 * Mencatat alasan proses aplikasi berakhir sebelumnya (ApplicationExitInfo, API 30+): membedakan crash, ANR, dimatikan penghemat baterai/OEM,
 * kehabisan memori, dan penghentian pengguna tanpa SDK pihak ketiga. Hanya kode alasan, tingkat kepentingan, dan umur; tanpa isi trace atau data pengguna.
 */
object ExitReasons {
    /** Nama stabil untuk log (nilai angka sistem sulit dibaca). Nilai tak dikenal menjadi `other_<angka>`. */
    fun name(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "anr"
        ApplicationExitInfo.REASON_CRASH -> "crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash_native"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "dependency_died"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "excessive_resource_usage"
        ApplicationExitInfo.REASON_EXIT_SELF -> "exit_self"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "initialization_failure"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "low_memory"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "permission_change"
        ApplicationExitInfo.REASON_SIGNALED -> "signaled"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "user_requested"
        ApplicationExitInfo.REASON_USER_STOPPED -> "user_stopped"
        ApplicationExitInfo.REASON_FREEZER -> "freezer"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "package_state_change" // API 34: komponen/paket diubah (mis. dinonaktifkan)
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "package_updated" // API 34: aplikasi diperbarui (memasang APK baru menghentikan proses lama)
        ApplicationExitInfo.REASON_OTHER -> "other"
        ApplicationExitInfo.REASON_UNKNOWN -> "unknown"
        else -> "other_$reason"
    }

    /** Hanya entri yang lebih baru dari yang sudah dicatat: tanpa ini alasan lama dicatat ulang di tiap start. */
    fun fresh(timestamps: List<Long>, lastLogged: Long): List<Long> = timestamps.filter { it > lastLogged }

    /** Dicatat saat start; aman di API < 30 (tidak ada data) dan tidak pernah melempar. [maxEntries] entri terbaru. */
    fun logRecent(context: Context, log: DiagLog, maxEntries: Int = 5) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val now = System.currentTimeMillis()
            val prefs = context.applicationContext.getSharedPreferences("exit_reasons", Context.MODE_PRIVATE)
            val last = prefs.getLong("last_ts", 0L)
            val infos = am.getHistoricalProcessExitReasons(null, 0, maxEntries)
            val fresh = fresh(infos.map { it.timestamp }, last).toSet()
            for (info in infos.filter { it.timestamp in fresh }.sortedBy { it.timestamp }) {
                log.log("process_exit", mapOf("reason" to name(info.reason), "importance" to info.importance, "ageMs" to (now - info.timestamp), "status" to info.status), LogLevel.INFO)
            }
            infos.maxOfOrNull { it.timestamp }?.let { if (it > last) prefs.edit().putLong("last_ts", it).apply() }
        } catch (e: RuntimeException) { log.log("process_exit_unavailable", mapOf("type" to e::class.simpleName), LogLevel.DEBUG) }
    }
}
