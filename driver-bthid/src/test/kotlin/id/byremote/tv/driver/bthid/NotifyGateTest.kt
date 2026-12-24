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

    @Test fun putusHostLainTidakMembuangAntreanTV() {
        box.submit("TV", ReportId.KEYBOARD, ByteArray(8)); box.submit("TV", ReportId.KEYBOARD, ByteArray(8))
        box.submit("X", ReportId.KEYBOARD, ByteArray(8))
        assertEquals(1, sent.size)
        box.clear("X")
        assertEquals(1, box.pending()) // hanya TV kedua yang menunggu; milik X dibuang
        assertTrue(gate.isHeld()) // notifikasi TV yang sedang berjalan tidak dibebaskan paksa
        box.onSent(); box.onSent()
        assertEquals(listOf("TV", "TV"), sent.map { it.address })
    }

    @Test fun putusHostYangSedangBerjalanMembebaskanGerbangDanMelanjutkan() {
        box.submit("X", ReportId.KEYBOARD, ByteArray(8)); box.submit("TV", ReportId.KEYBOARD, ByteArray(8))
        box.clear("X")
        assertEquals(listOf("X", "TV"), sent.map { it.address })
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

    @Test fun callbackTerlambatSetelahDipaksaLepasTidakMenjalankanDua() {
        repeat(3) { box.submit("A", ReportId.KEYBOARD, ByteArray(8)) }
        now = 1_500; box.tick() // #1 dianggap macet, #2 jalan
        assertEquals(2, sent.size)
        box.onSent() // callback #1 datang terlambat: #2 masih berjalan
        assertEquals(2, sent.size)
        box.onSent(); assertEquals(3, sent.size)
    }

    @Test fun callbackYangBenarBenarHilangTidakMelambatkanSeterusnya() {
        repeat(4) { box.submit("A", ReportId.KEYBOARD, ByteArray(8)) }
        now = 1_500; box.tick() // callback #1 hilang selamanya, #2 jalan
        box.onSent() // callback #2 (tak bisa dibedakan dari #1 yang terlambat)
        now = 3_000; box.tick() // paling buruk satu kali tunggu lagi
        assertEquals(3, sent.size)
        box.onSent(); assertEquals(4, sent.size) // sesudahnya normal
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

class RestoreGuardEdgeTest {
    private var now = 0L
    private val g = RestoreGuard(clock = { now })

    private fun cycle(a: String, lifeMs: Long) { g.connected(a); now += lifeMs; g.disconnected(a); now += 100 }

    @Test fun tepatDiBatasSingkatBukanSingkat() { repeat(5) { cycle("A", 3_000) }; assertTrue(g.allowRestore("A")) } // shortMs = 3000: hanya < 3000 dihitung
    @Test fun satuMsDiBawahBatasDihitung() { repeat(3) { cycle("A", 2_999) }; assertFalse(g.allowRestore("A")) }
    @Test fun perAlamatTerpisah() { repeat(3) { cycle("A", 500) }; assertFalse(g.allowRestore("A")); assertTrue(g.allowRestore("B")) }
    @Test fun tanpaCatatanAlamatBebas() { assertTrue(g.allowRestore("Z")); assertEquals(null, g.lastLifeMs("Z")); assertEquals(null, g.disconnected("Z")) }
    @Test fun clearMelupakanSemua() { repeat(3) { cycle("A", 500) }; g.clear(); assertTrue(g.allowRestore("A")); assertEquals(null, g.lastLifeMs("A")) }
    @Test fun jendelaGeserMembuangYangTerlama() {
        cycle("A", 500); cycle("A", 500); cycle("A", 500); assertFalse(g.allowRestore("A")) // t ~ 1.8 s
        now += 28_000; assertFalse(g.allowRestore("A"))  // semuanya masih dalam 30 s
        now += 1_000;  assertTrue(g.allowRestore("A"))   // yang terlama keluar jendela: 2 < 3
    }
}

class NotifyOutboxEdgeTest {
    private var now = 0L
    private val gate = NotifyGate(1_000L) { now }
    private val sent = mutableListOf<OutReport>()
    private val box = NotifyOutbox(gate, { sent += it; true }, maxQueue = 3)
    private fun mouse(dx: Int) = byteArrayOf(0, dx.toByte(), 0, 0, 0)

    @Test fun antreanPenuhMenolakTanpaMembuangYangAda() {
        val r = ByteArray(8)
        assertTrue(box.submit("A", ReportId.KEYBOARD, r)) // langsung terkirim, gerbang dipegang
        repeat(3) { assertTrue(box.submit("A", ReportId.KEYBOARD, r)) }
        assertFalse(box.submit("A", ReportId.KEYBOARD, r))
        assertEquals(3, box.pending())
    }

    @Test fun mouseAlamatBerbedaTidakDigabung() {
        box.submit("A", ReportId.MOUSE, mouse(1)) // terkirim
        box.submit("A", ReportId.MOUSE, mouse(2)) // menunggu di penggabung (A)
        box.submit("B", ReportId.MOUSE, mouse(4)) // alamat lain: A di-flush dulu, B tidak boleh menyatu dengan A
        repeat(2) { box.onSent() }
        assertEquals(listOf("A" to 1, "A" to 2, "B" to 4), sent.map { it.address to it.data[1].toInt() })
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
