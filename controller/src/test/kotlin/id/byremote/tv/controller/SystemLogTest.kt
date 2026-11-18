package id.byremote.tv.controller

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogLevelTest {
    private var t = 0L
    private fun log(sink: ((String) -> Unit)? = null) = DiagLog(clock = { ++t }, sink = sink)

    @Test fun lineCarriesLevelAndDebugIsDroppedByDefault() {
        val l = log()
        l.log("a_debug", level = LogLevel.DEBUG); l.log("a_info"); l.log("a_warn", level = LogLevel.WARN)
        assertEquals(listOf("1 INFO a_info", "2 WARN a_warn"), l.lines().let { it.map { s -> s.substringBefore(" ", "") + " " + s.split(' ')[1] + " " + s.split(' ')[2] } })
    }

    @Test fun enablingVerboseRecordsDebug() {
        val l = log(); l.minLevel = LogLevel.DEBUG
        l.log("x", level = LogLevel.DEBUG); assertEquals(1, l.lines().size)
    }

    @Test fun exportFiltersByMinimumLevel() {
        val l = log(); l.minLevel = LogLevel.DEBUG
        l.log("d", level = LogLevel.DEBUG); l.log("i"); l.log("w", level = LogLevel.WARN); l.log("e", level = LogLevel.ERROR)
        assertEquals(listOf("w", "e"), l.lines(LogLevel.WARN).map { it.split(' ')[2] })
        assertEquals(4, l.lines().size)
    }

    @Test fun controlCharactersInValuesCannotForgeLines() {
        val l = log(); l.log("evt", mapOf("v" to "a\nb\r1 ERROR fake"))
        assertEquals(1, l.export().lines().size)
        assertFalse(l.export().contains('\n'))
    }

    @Test fun sinkReceivesEveryRecordedLineAndFailuresAreSwallowed() {
        val got = mutableListOf<String>()
        log { got += it }.apply { log("one"); log("two", level = LogLevel.DEBUG) }
        assertEquals(1, got.size)
        val broken = log { error("disk penuh") }
        broken.log("still_works"); assertEquals(1, broken.lines().size)
    }

    @Test fun previousSessionIsMarkedFilteredAndGarbageDropped() {
        val l = log()
        l.preload(listOf("100 ERROR crash type=X", "bukan baris log", "101 INFO app_start", "102 DEBUG noisy"))
        l.log("now")
        val all = l.lines()
        assertEquals(listOf("100 ERROR crash type=X", "101 INFO app_start", "102 DEBUG noisy", DiagLog.PREVIOUS_SESSION_MARKER), all.take(4))
        assertTrue(all.last().contains("now"))
        assertEquals(listOf("100 ERROR crash type=X"), l.lines(LogLevel.ERROR).takeWhile { it != DiagLog.PREVIOUS_SESSION_MARKER })
    }

    @Test fun clearRemovesPreviousSessionToo() {
        val l = log(); l.preload(listOf("1 INFO a")); l.log("b"); l.clear()
        assertEquals(emptyList(), l.lines())
    }

    @Test fun levelOfParsesOnlyRealLines() {
        assertEquals(LogLevel.WARN, DiagLog.levelOf("5 WARN x")); assertNull(DiagLog.levelOf("5 LOUD x")); assertNull(DiagLog.levelOf("hello"))
    }

    @Test fun redactionStillAppliesAtEveryLevel() {
        val l = log(); l.minLevel = LogLevel.DEBUG
        l.log("e", mapOf("pairing_code" to "ABC123", "ip" to "192.168.1.50"), LogLevel.DEBUG)
        val out = l.export(); assertFalse(out.contains("ABC123")); assertFalse(out.contains("192.168.1.50")); assertTrue(out.contains("192.168.1.x"))
    }
}

class LogFileTest {
    private fun dir(): File = createTempDirectory("logfile").toFile().also { it.deleteOnExit() }

    @Test fun appendThenReadBackInOrder() {
        val f = LogFile(dir()); f.append("1 INFO a"); f.append("2 INFO b")
        assertEquals(listOf("1 INFO a", "2 INFO b"), f.readAll())
    }

    @Test fun rotationKeepsNewestAndNeverExceedsTwoFiles() {
        val d = dir(); val f = LogFile(d, maxFileBytes = 40)
        repeat(30) { f.append("%03d INFO line".format(it)) } // 14 byte/baris → rotasi berulang
        val all = f.readAll()
        assertTrue(all.last().startsWith("029"), all.toString())
        assertTrue(all.size in 2..6, all.size.toString())
        assertEquals(setOf("diag.log", "diag.1.log"), d.list()!!.toSet())
        assertTrue(File(d, "diag.log").length() <= 40 && File(d, "diag.1.log").length() <= 40)
        assertEquals(all.sorted(), all) // berurutan waktu: berkas lama dulu
    }

    @Test fun clearDeletesBothFiles() {
        val d = dir(); val f = LogFile(d, 20); repeat(5) { f.append("0$it INFO x") }
        f.clear(); assertEquals(emptyList(), f.readAll()); assertEquals(0, d.list()!!.size)
    }

    @Test fun ioFailureIsReportedAsFalseNotThrown() {
        val blocker = File(dir(), "file").also { it.writeText("x") }
        assertFalse(LogFile(File(blocker, "sub")).append("1 INFO a")) // induk berupa berkas biasa
        assertEquals(emptyList(), LogFile(File(blocker, "sub")).readAll())
    }

    @Test fun roundTripIntoDiagLogRestoresPreviousSession() {
        val d = dir(); val f = LogFile(d)
        DiagLog(sink = { f.append(it) }).log("old_event", mapOf("n" to 1))
        val next = DiagLog().also { it.preload(f.readAll()); it.log("new_event") }
        val lines = next.lines(); assertTrue(lines.first().contains("old_event")); assertTrue(lines.last().contains("new_event")); assertTrue(DiagLog.PREVIOUS_SESSION_MARKER in lines)
    }
}

class SystemReportTest {
    private fun info(model: String = "Pixel 7") = SystemInfo(
        "1.0.0", "abc1234-dirty (debug)", 1, 34, "Google", model, "id-ID",
        mapOf("RECORD_AUDIO" to false, "BLUETOOTH_CONNECT" to true), true, null, false,
        listOf(ChannelStatus(ChannelType.REMOTE_V2, setOf(Cap.NAV), setOf(RemoteKey.OK), Health.OK, true)),
        mapOf("theme" to "SYSTEM"), "eksperimental=[]",
    )

    @Test fun headerListsSystemStateAndLogBelow() {
        val r = SystemReport.render(info(), 123L, listOf("1 INFO a", "2 WARN b"))
        for (x in listOf("build=abc1234-dirty (debug)", "android_sdk=34", "Google Pixel 7", "wifi=true", "bluetooth=tidak diketahui", "emitter_ir=false", "RECORD_AUDIO=tidak", "BLUETOOTH_CONNECT=ya", "REMOTE_V2 health=OK terhubung=true", "(2 baris)")) assertTrue(r.contains(x), x)
        assertTrue(r.endsWith("2 WARN b\n"))
    }

    @Test fun identifiersLikeIpAndMacAreMaskedAndControlCharsStripped() {
        val r = SystemReport.render(info(model = "X 192.168.1.77 AA:BB:CC:DD:EE:FF\nINJECT"), 1, emptyList())
        assertFalse(r.contains("192.168.1.77")); assertFalse(r.contains("DD:EE:FF")); assertFalse(r.contains("\nINJECT"))
        assertTrue(r.contains("192.168.1.x"))
    }
}

class CrashFormatTest {
    @Test fun containsTypeFramesAndCauseButNeverTheMessage() {
        val e = IllegalStateException("token=SECRET123 ip 192.168.1.9", RuntimeException("inner rahasia"))
        val f = CrashFormat.fields(e)
        assertEquals("java.lang.IllegalStateException", f["type"]); assertEquals("java.lang.RuntimeException", f["cause"])
        assertTrue((f["f0"] as String).startsWith("CrashFormatTest.containsTypeFramesAndCauseButNeverTheMessage:"))
        assertFalse(f.values.joinToString().contains("SECRET123")); assertFalse(f.values.joinToString().contains("rahasia"))
    }

    @Test fun frameCountIsBounded() = assertTrue(CrashFormat.fields(RuntimeException(), 2).keys.count { it.startsWith("f") } <= 2)
}

class MemoryTrimTest {
    // Regresi: UI_HIDDEN/BACKGROUND (rutin saat aplikasi masuk latar) dulu dicatat WARN sehingga log tampak penuh tekanan memori.
    @Test fun routineBackgroundSignalsAreNotWarningsButRealPressureIs() {
        assertEquals(LogLevel.DEBUG, MemoryTrim.levelFor(20)); assertEquals(LogLevel.DEBUG, MemoryTrim.levelFor(40)); assertEquals(LogLevel.DEBUG, MemoryTrim.levelFor(5))
        assertEquals(LogLevel.WARN, MemoryTrim.levelFor(10)); assertEquals(LogLevel.WARN, MemoryTrim.levelFor(15))
        assertEquals(LogLevel.INFO, MemoryTrim.levelFor(60)); assertEquals(LogLevel.INFO, MemoryTrim.levelFor(80))
    }

    @Test fun namesAreReadableAndUnknownLevelsKeepTheirNumber() {
        assertEquals("UI_HIDDEN", MemoryTrim.nameOf(20)); assertEquals("BACKGROUND", MemoryTrim.nameOf(40)); assertEquals("LEVEL_7", MemoryTrim.nameOf(7))
    }
}
