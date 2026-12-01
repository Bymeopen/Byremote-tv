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
        for (x in listOf("build=abc1234-dirty (debug)", "android_sdk=34", "Google Pixel 7", "wifi=true", "bluetooth=tidak diketahui", "emitter_ir=false", "RECORD_AUDIO=tidak", "BLUETOOTH_CONNECT=ya", "REMOTE_V2 health=OK terhubung=true", "(2 baris, terbaru di atas)")) assertTrue(r.contains(x), x)
        // Terbaru di atas: baris terakhir muncul lebih dulu dari yang tertua, supaya pemotongan membuang yang lama.
        assertTrue(r.indexOf("2 WARN b") < r.indexOf("1 INFO a"))
        assertTrue(r.endsWith("1 INFO a\n"))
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

class LogCategoryAndStatsTest {
    @Test fun eventPrefixesMapToCategoriesAndUnknownGoesToSystem() {
        val expected = mapOf(
            "nsd_started" to LogCategory.NETWORK, "tls_connected" to LogCategory.NETWORK, "discovery_end" to LogCategory.NETWORK, "net_changed" to LogCategory.NETWORK,
            "pair_result" to LogCategory.PAIRING, "pairing_failed" to LogCategory.PAIRING,
            "atv_closed" to LogCategory.SESSION, "reconnect_wait" to LogCategory.SESSION, "tv_activate" to LogCategory.SESSION,
            "hid_state" to LogCategory.HID, "bluetooth_state" to LogCategory.HID, "bt_discoverable_requested" to LogCategory.HID,
            "ir_send" to LogCategory.IR, "ir_wizard_brand" to LogCategory.IR,
            "ctl_cmd" to LogCategory.ORCHESTRATOR, "channel_failed" to LogCategory.ORCHESTRATOR, "fallback" to LogCategory.ORCHESTRATOR, "flags_changed" to LogCategory.ORCHESTRATOR,
            "screen_open" to LogCategory.UI, "key_press" to LogCategory.UI, "settings_changed" to LogCategory.UI, "permission_result" to LogCategory.UI,
            "app_start" to LogCategory.SYSTEM, "crash" to LogCategory.SYSTEM, "trim_memory" to LogCategory.SYSTEM, "sesuatu_baru" to LogCategory.SYSTEM,
        )
        for ((event, cat) in expected) assertEquals(cat, LogCategory.of(event), event)
    }

    @Test fun filterCombinesLevelCategoryAndQuery() {
        val lines = listOf("1 INFO nsd_started type=x", "2 WARN nsd_resolve_none", "3 DEBUG hid_report id=1", "4 ERROR crash type=X", DiagLog.PREVIOUS_SESSION_MARKER, "5 INFO ir_send result=Sent")
        assertEquals(6, id.byremote.tv.controller.ui.LogView.filter(lines).size)
        assertEquals(listOf(lines[0], lines[1]), id.byremote.tv.controller.ui.LogView.filter(lines, category = LogCategory.NETWORK))
        assertEquals(listOf(lines[1]), id.byremote.tv.controller.ui.LogView.filter(lines, min = LogLevel.WARN, category = LogCategory.NETWORK))
        assertEquals(listOf(lines[5]), id.byremote.tv.controller.ui.LogView.filter(lines, query = "  RESULT=sent "))
        assertFalse(DiagLog.PREVIOUS_SESSION_MARKER in id.byremote.tv.controller.ui.LogView.filter(lines, category = LogCategory.IR)) // penanda tak punya kategori
        assertTrue(DiagLog.PREVIOUS_SESSION_MARKER in id.byremote.tv.controller.ui.LogView.filter(lines)) // hanya tanpa filter
    }

    @Test fun summaryCountsLevelsEventsAndComputesLatencyPercentiles() {
        val lines = ArrayList<String>()
        for (ms in listOf(10, 20, 30, 40, 50, 60, 70, 80, 90, 100)) lines += "1 DEBUG ctl_cmd cap=NAV channel=REMOTE_V2 result=Ok ms=$ms"
        lines += "2 DEBUG ctl_cmd cap=NAV channel=IR result=Ok ms=7"; lines += "3 WARN channel_failed channel=IR"; lines += "4 INFO app_start"; lines += "bukan log"
        val s = LogStats.summarize(lines)
        assertEquals(13, s.total); assertEquals(11, s.byLevel[LogLevel.DEBUG]); assertEquals(1, s.byLevel[LogLevel.WARN])
        assertEquals("ctl_cmd" to 11, s.topEvents.first())
        assertEquals(LatencyStats(10, 50, 100, 100), s.latencyByChannel["REMOTE_V2"]) // nearest-rank: p50 dari 10 data = data ke-5
        assertEquals(LatencyStats(1, 7, 7, 7), s.latencyByChannel["IR"])
    }

    @Test fun percentileIsNearestRankAndSafeForSingleValues() {
        assertEquals(3L, LogStats.percentile(listOf(1, 2, 3, 4, 5), 50)); assertEquals(5L, LogStats.percentile(listOf(1, 2, 3, 4, 5), 95))
        assertEquals(9L, LogStats.percentile(listOf(9), 50)); assertEquals(9L, LogStats.percentile(listOf(9), 95))
    }

    // Bagian tv_aktif: tampil bila ada, nilai disamarkan, dan tidak muncul bila kosong.
    @Test fun reportListsTheActiveTvSummaryWhenPresent() {
        val base = SystemInfo("1.0", "abc", 1, 34, "G", "P", "id", emptyMap(), true, true, true, emptyList(), emptyMap(), "x")
        assertFalse(SystemReport.render(base, 1L, emptyList()).contains("tv_aktif:"))
        val r = SystemReport.render(base.copy(tv = mapOf("tv_model" to "2K PA Smart TV", "tv_ip" to "192.168.10.188", "features_active" to "623")), 1L, emptyList())
        assertTrue(r.contains("tv_aktif:") && r.contains("tv_model=2K PA Smart TV") && r.contains("features_active=623"))
        assertFalse(r.contains("192.168.10.188"))
    }

    @Test fun reportShowsSummaryEnvironmentAndMasksEnvironmentValues() {
        val info = SystemInfo("1.0", "abc", 1, 34, "G", "P", "id", emptyMap(), true, true, true, emptyList(), emptyMap(), "x", mapOf("jaringan" to "WIFI validated=true dns=192.168.1.1", "abi" to "arm64-v8a"))
        val r = SystemReport.render(info, 1L, listOf("1 INFO app_start", "2 WARN nsd_resolve_none"))
        assertTrue(r.contains("lingkungan:") && r.contains("abi=arm64-v8a") && r.contains("ringkasan: baris=2") && r.contains("INFO=1") && r.contains("WARN=1"))
        assertFalse(r.contains("192.168.1.1")); assertTrue(r.contains("192.168.1.x"))
    }
}
