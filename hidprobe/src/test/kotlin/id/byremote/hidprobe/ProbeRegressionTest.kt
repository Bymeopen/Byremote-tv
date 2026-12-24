package id.byremote.hidprobe

import id.byremote.tv.driver.bthid.HidDescriptors
import id.byremote.tv.driver.bthid.HidProfile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test

class ProbeRegressionTest {
    @Test fun everyByremoteProfileIsRecognisedByReportMap() {
        for (p in HidProfile.entries) assertNotNull(HidReportMap.matchName(HidDescriptors.descriptor(p), byremoteDescriptors()), "profil $p")
    }

    @Test fun logLineAfterCloseIsDroppedInsteadOfCrashing() {
        val writer = LogWriter(LogFile(File.createTempFile("probe", ".txt").apply { deleteOnExit() }))
        writer.close()
        writer.append("diagnosa terlambat")
        writer.clear()
    }

    @Test fun timestampsStayCorrectAcrossThreads() {
        val clock = LogClock()
        val wrong = AtomicInteger()
        (1..8).map { n ->
            thread {
                val ms = n * 3_723_111L
                val expected = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(ms))
                repeat(20_000) { if (runCatching { clock.format(ms) }.getOrNull() != expected) wrong.incrementAndGet() }
            }
        }.forEach { it.join() }
        assertEquals(0, wrong.get())
    }

    @Test fun sharedLogIncludesRotatedPart() {
        val dir = File.createTempFile("probe", "").apply { delete(); mkdirs(); deleteOnExit() }
        val log = LogFile(File(dir, "log.txt"), maxBytes = 10)
        log.append("baris pertama yang lama")
        log.append("baris kedua")
        val all = log.readAll()
        assertTrue("baris pertama" in all && "baris kedua" in all, all)
    }

    @Test fun disconnectStopsPendingGattOperations() {
        var pending: Runnable? = null
        var ran = 0
        val lines = ArrayList<String>()
        val q = GattOpQueue({ r, _ -> pending = r }, { if (pending === it) pending = null }, { lines.add(it) }, { "terpasang" })
        q.add("baca A") { ran++; true }
        q.add("baca B") { ran++; true }
        q.next()
        q.abort()
        pending?.run()
        q.next()
        assertEquals(1, ran, lines.joinToString("\n"))
        assertTrue(lines.none { "TIDAK DIJAWAB" in it || "inspeksi selesai" in it }, lines.joinToString("\n"))
        q.reset() // inspeksi baru tanpa operasi apa pun tetap dilaporkan selesai
        q.next()
        assertTrue(lines.any { "inspeksi selesai" in it })
    }
}
