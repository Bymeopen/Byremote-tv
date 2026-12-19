package id.byremote.tv.driver.bthid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotifyGateTest {
    private var now = 0L
    private val gate = NotifyGate(1_000L) { now }

    @Test fun tidakPernahLebihDariSatuIzin() {
        assertTrue(gate.tryAcquire()); assertFalse(gate.tryAcquire())
        assertTrue(gate.release()); assertFalse(gate.release()); assertFalse(gate.release()) // release ganda tidak menambah izin
        assertTrue(gate.tryAcquire()); assertFalse(gate.tryAcquire())
    }

    @Test fun drainMembebaskan() { gate.tryAcquire(); gate.drain(); assertFalse(gate.isHeld()); assertTrue(gate.tryAcquire()) }

    @Test fun macetDilepasPaksaSetelahBatas() {
        gate.tryAcquire()
        now = 999; assertFalse(gate.expireIfStuck()); assertTrue(gate.isHeld())
        now = 1_000; assertTrue(gate.expireIfStuck()); assertFalse(gate.isHeld())
        assertFalse(gate.expireIfStuck())
    }

    @Test fun tidakMacetBilaTidakDipegang() { now = 10_000; assertFalse(gate.expireIfStuck()) }
}

class NotifyOutboxTest {
    private var now = 0L
    private val gate = NotifyGate(1_000L) { now }
    private val sent = mutableListOf<OutReport>()
    private var failNext = false
    private var stuck = 0
    private val box = NotifyOutbox(gate, { if (failNext) { failNext = false; false } else { sent += it; true } }, onStuck = { stuck++ })
    private fun mouse(b: Int, dx: Int = 0) = byteArrayOf(b.toByte(), dx.toByte(), 0, 0, 0)

    @Test fun urutanTekanLepasTerjagaDanTidakDibuang() {
        val press = byteArrayOf(1, 0, 4, 0, 0, 0, 0, 0); val release = ByteArray(8)
        for (i in 0 until 5) { box.submit("A", ReportId.KEYBOARD, press); box.submit("A", ReportId.KEYBOARD, release) } // tanpa onSent: gerbang sibuk
        assertEquals(1, sent.size)
        repeat(9) { box.onSent() }
        assertEquals(10, sent.size)
        assertEquals(List(5) { listOf(1, 0) }.flatten(), sent.map { it.data[0].toInt() })
    }

    @Test fun gerakMouseDigabungDanTidakMendahuluiTombol() {
        box.submit("A", ReportId.MOUSE, mouse(0, 1))   // langsung terkirim
        box.submit("A", ReportId.MOUSE, mouse(0, 2)); box.submit("A", ReportId.MOUSE, mouse(0, 3)) // digabung = 5
        box.submit("A", ReportId.MOUSE, mouse(1))      // tekan tombol: gerak 5 harus lebih dulu
        box.submit("A", ReportId.MOUSE, mouse(0))      // lepas
        repeat(4) { box.onSent() }
        assertEquals(listOf(0 to 1, 0 to 5, 1 to 0, 0 to 0), sent.map { it.data[0].toInt() to it.data[1].toInt() })
    }

    @Test fun izinTerlambatTidakMenggandakanKirim() {
        box.submit("A", ReportId.KEYBOARD, ByteArray(8)); box.submit("A", ReportId.KEYBOARD, ByteArray(8))
        assertEquals(1, sent.size)
        box.onSent(); assertEquals(2, sent.size)
        box.onSent(); box.onSent() // terlambat/ganda
        box.submit("A", ReportId.KEYBOARD, ByteArray(8)); box.submit("A", ReportId.KEYBOARD, ByteArray(8))
        assertEquals(3, sent.size) // hanya satu yang jalan, satu menunggu
    }

    @Test fun watchdogMelepasLaluMelanjutkan() {
        box.submit("A", ReportId.KEYBOARD, ByteArray(8)); box.submit("A", ReportId.KEYBOARD, ByteArray(8))
        now = 1_500; box.tick()
        assertEquals(1, stuck); assertEquals(2, sent.size)
    }

    @Test fun kegagalanKirimTidakMengunciGerbang() {
        failNext = true
        box.submit("A", ReportId.KEYBOARD, ByteArray(8))
        assertFalse(gate.isHeld())
        box.submit("A", ReportId.KEYBOARD, ByteArray(8)); assertEquals(1, sent.size)
    }

    @Test fun clearMengosongkanDanMembebaskan() {
        box.submit("A", ReportId.KEYBOARD, ByteArray(8)); box.submit("A", ReportId.KEYBOARD, ByteArray(8))
        box.clear(); assertEquals(0, box.pending()); assertFalse(gate.isHeld())
    }
}

class RestoreGuardTest {
    private var now = 0L
    private val g = RestoreGuard(clock = { now })

    private fun shortCycle() { g.connected("A"); now += 1_400; g.disconnected("A"); now += 500 }

    @Test fun tigaPutusCepatMenekanPemulihan() {
        repeat(2) { shortCycle() }; assertTrue(g.allowRestore("A"))
        shortCycle(); assertFalse(g.allowRestore("A"))
    }

    @Test fun cccdNyataMengembalikanPemulihan() { repeat(3) { shortCycle() }; g.realCccd("A"); assertTrue(g.allowRestore("A")) }

    @Test fun jendelaBerlalu() { repeat(3) { shortCycle() }; now += 31_000; assertTrue(g.allowRestore("A")) }

    @Test fun sambunganPanjangTidakDihitungDanUmurTercatat() {
        g.connected("A"); now += 10_000; assertEquals(10_000L, g.disconnected("A")); assertEquals(10_000L, g.lastLifeMs("A"))
        repeat(2) { shortCycle() }; assertTrue(g.allowRestore("A"))
    }
}

class TxSummaryTest {
    private var now = 0L
    private val s = TxSummary(5_000L) { now }

    @Test fun ringkasanSetelahJendela() {
        s.sent(1); s.sent(1); s.failed(2); s.status(1, 0)
        now = 4_999; assertEquals(null, s.poll())
        now = 5_000
        val rows = s.poll()!!
        assertEquals(listOf(1, 2), rows.map { it.reportId })
        assertEquals(2, rows[0].sent); assertEquals(0, rows[0].lastStatus); assertEquals(1, rows[1].failed)
        assertEquals(null, s.poll()) // jendela direset, kosong
    }
}
