package id.byremote.tv

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import android.os.Bundle
import android.os.StrictMode
import id.byremote.tv.controller.CrashFormat
import id.byremote.tv.controller.LogLevel

class ByremoteApp : Application() {
    /** Ringan; dipakai penangan crash dan callback siklus hidup tanpa membangun graf aplikasi. */
    val appLog: AppLog by lazy { AppLog(this) }
    val container: AppContainer by lazy { AppContainer(this, appLog) }

    override fun onCreate() {
        super.onCreate()
        installCrashLogging()
        enableStrictModeInDebug()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) = appLog.log.log("activity_started", mapOf("activity" to a::class.simpleName), LogLevel.DEBUG)
            override fun onActivityStopped(a: Activity) = appLog.log.log("activity_stopped", mapOf("activity" to a::class.simpleName), LogLevel.DEBUG)
            override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
    }

    /**
     * Hanya build debug: pelanggaran StrictMode (disk/jaringan di thread utama, kebocoran, cleartext) dicatat ke log lokal sebagai WARN
     * (tipe + frame, tanpa pesan) dan terlihat di layar Log; tidak pernah mematikan proses. Rilis tidak terpengaruh.
     */
    private fun enableStrictModeInDebug() {
        if (!BuildConfig.DEBUG) return
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll()
            .penaltyListener(mainExecutor) { v -> appLog.log.log("strictmode_thread", CrashFormat.fields(v, 4), LogLevel.WARN) }.build())
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll()
            .penaltyListener(mainExecutor) { v -> appLog.log.log("strictmode_vm", CrashFormat.fields(v, 4), LogLevel.WARN) }.build())
    }

    /** Crash tercatat (tipe + frame, tanpa pesan) dan disimpan ke berkas sebelum proses mati; penanganan bawaan sistem tetap dijalankan. */
    internal fun installCrashLoggingForTest() = installCrashLogging()

    private fun installCrashLogging() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                appLog.log.log("crash", CrashFormat.fields(e) + ("thread" to thread.name), LogLevel.ERROR)
                appLog.flush()
            } catch (_: Throwable) { /* jangan menutupi crash aslinya */ }
            previous?.uncaughtException(thread, e)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) appLog.log.log("trim_memory", mapOf("level" to level), LogLevel.WARN)
    }
}
