package id.byremote.tv

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppLogTest {
    private val app get() = ApplicationProvider.getApplicationContext<ByremoteApp>()

    private fun freshDir() { File(app.filesDir, "logs").deleteRecursively() }

    @Test fun logSurvivesProcessRestartAndIsMarkedAsPreviousSession() {
        freshDir()
        val first = AppLog(app); first.log.log("before_death", mapOf("n" to 1)); first.flush()
        val second = AppLog(app); second.flush() // tugas preload sudah selesai setelah flush
        second.log.log("after_restart")
        val lines = second.log.lines()
        assertTrue(lines.first().contains("before_death")); assertTrue(DiagLog.PREVIOUS_SESSION_MARKER in lines); assertTrue(lines.last().contains("after_restart"))
    }

    // Deterministik: berkas sengaja lambat; tanpa flush yang benar-benar menunggu, tulisan terakhir belum sampai saat proses mati.
    @Test fun flushWaitsUntilQueuedLinesAreWrittenToTheFile() {
        freshDir()
        val written = java.util.concurrent.atomic.AtomicInteger()
        val slow = object : id.byremote.tv.controller.LogFile(File(app.filesDir, "logs")) {
            override fun append(line: String): Boolean { Thread.sleep(150); written.incrementAndGet(); return super.append(line) }
        }
        val l = AppLog(app, slow)
        l.log.log("one"); l.log.log("two")
        l.flush()
        assertEquals(2, written.get())
    }

    @Test fun clearRemovesMemoryAndFiles() {
        freshDir()
        val l = AppLog(app); l.log.log("x"); l.flush(); l.clear(); l.flush()
        assertEquals(emptyList(), l.log.lines()); assertEquals(emptyList(), l.file.readAll())
    }

    // Regresi: Application.onCreate tidak boleh membangun graf berat (Keystore, Room, Bluetooth) hanya untuk memasang log.
    @Test fun applicationStartDoesNotBuildTheContainer() {
        val f = ByremoteApp::class.java.getDeclaredField("container\$delegate").apply { isAccessible = true }
        assertFalse((f.get(app) as Lazy<*>).isInitialized())
    }

    @Test fun crashHandlerRecordsTypeAndFramesButNeverTheMessageAndStillChainsToThePreviousHandler() {
        freshDir()
        val seen = mutableListOf<Throwable>()
        val original = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> seen += e }
        try {
            app.installCrashLoggingForTest()
            val boom = IllegalStateException("pin=123456 rahasia 192.168.1.9")
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), boom)
            assertEquals(listOf<Throwable>(boom), seen) // penanganan bawaan tetap berjalan
            val text = app.appLog.log.export(LogLevel.ERROR)
            assertTrue(text.contains("crash") && text.contains("IllegalStateException"), text)
            assertFalse(text.contains("rahasia") || text.contains("123456") || text.contains("192.168.1.9"), text)
            assertEquals(1, app.appLog.file.readAll().count { it.contains(" crash ") }) // sudah di berkas, bukan hanya memori
        } finally { Thread.setDefaultUncaughtExceptionHandler(original) }
    }
}
