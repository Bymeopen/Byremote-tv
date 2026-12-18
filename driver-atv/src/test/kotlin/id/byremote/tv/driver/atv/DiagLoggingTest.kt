package id.byremote.tv.driver.atv

import id.byremote.tv.controller.DiagLog
import id.byremote.tv.controller.LogLevel
import id.byremote.tv.protocol.PairingFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import remote.Remotemessage.RemoteKeyCode
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Log lintas lapisan jaringan: peristiwanya tercatat DAN data sensitif tidak bocor (kode pairing, teks, tautan, digit, IP penuh). */
class DiagLoggingTest {
    private val tvId = TestPki.identity("tv")
    private val clientId = TestPki.identity("client")
    private val pin = fingerprintOf(tvId.certificate)
    private val tv = MockTv(tvId)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val log = DiagLog().apply { minLevel = LogLevel.DEBUG }

    @AfterTest fun tearDown() { scope.coroutineContext[kotlinx.coroutines.Job]?.cancel(); tv.close() }

    private fun run(block: suspend () -> Unit) = runBlocking(Dispatchers.Default) { withTimeout(30_000) { block() } }
    private fun lines(event: String) = log.lines().filter { it.split(' ').getOrNull(2) == event }

    // Diagnosis jabat tangan: tiap variasi tercatat; varian dengan sertifikat klien berhasil, tanpa sertifikat ditolak (TV menuntutnya).
    // Pengamatan balasan IME: TV tiruan tidak menjawab teks, jadi `changed=false` tercatat dan tidak ada isi teks yang bocor.
    @Test fun imeTextSendIsObservedAndNeverLogsTheText() {
        tv.imeCounter = 3; tv.imeFieldCounter = 7
        run {
            val s = ControlSession(scope, log = log).also { it.open("127.0.0.1", clientId, pin, tv.controlPort) }
            assertTrue(s.typeLive("rahasia123"))
            kotlinx.coroutines.delay(ControlSession.IME_ACK_WINDOW_MS + 500)
            s.close()
        }
        val ack = lines("atv_ime_ack")
        assertEquals(1, ack.size, log.export())
        assertTrue(ack.single().contains("changed=") && ack.single().contains("counter_before=3") && ack.single().contains("field_before=7"))
        assertFalse(log.export().contains("rahasia123"))
    }

    @Test fun handshakeDiagnosisLogsEveryVariant() {
        run { TlsConnector.diagnose("127.0.0.1", tv.pairingPort, clientId, log) }
        val probes = lines("tls_probe")
        assertEquals(5, probes.size)
        for (v in listOf("default", "tls12", "tls12_narrow_ciphers")) assertTrue(probes.any { it.contains("variant=$v") && it.contains("result=ok") }, v)
        assertTrue(probes.any { it.contains("variant=tls12_no_client_cert") && it.contains("result=fail") })
        // TLS 1.3 tanpa sertifikat: klien selesai lebih dulu dan penolakan server datang sesudahnya, jadi hasilnya boleh ok atau fail.
        assertTrue(probes.any { it.contains("variant=default_no_client_cert") })
        assertFalse(log.export().contains("127.0.0.1"))
    }

    @Test fun pairingLogsPhasesAndOutcomeButNeverTheCode() {
        val outcome = run2 { PairingSession("Byremote TV", log).pair("127.0.0.1", clientId, tv.pairingPort) { tv.displayedCode } }
        assertTrue(outcome is PairingOutcome.Paired)
        val export = log.export()
        for (e in listOf("pair_start", "pair_phase", "pair_code_requested", "pair_code_sent", "pair_result", "tls_connected")) assertTrue(lines(e).isNotEmpty(), "peristiwa hilang: $e\n$export")
        assertTrue(lines("pair_result").single().contains("outcome=Paired"))
        assertTrue(lines("tls_connected").single().let { it.contains("protocol=TLSv1") && it.contains("trust=first_use") && it.contains("handshake_ms=") })
        assertFalse(export.contains(tv.displayedCode!!, ignoreCase = true), "kode pairing bocor ke log")
        assertFalse(export.contains("127.0.0.1")) // IP penuh disamarkan: 127.0.0.x
    }

    @Test fun locallyRejectedCodeIsLoggedWithItsReasonOnly() {
        var bad = ""
        var n = 0
        run2 {
            PairingSession("Byremote TV", log).pair("127.0.0.1", clientId, tv.pairingPort) {
                // Kode dipakai hanya setelah TV menampilkannya (displayedCode baru terisi saat sesi pairing berjalan).
                val real = tv.displayedCode!!
                if (n++ == 0) { bad = "%02x".format((real.substring(0, 2).toInt(16) + 1) and 0xFF) + real.substring(2); bad } else real
            }
        }
        assertTrue(lines("pair_code_rejected_locally").single().contains("reason=${PairingFailure.BAD_SECRET}"))
        assertEquals(2, lines("pair_code_requested").size)
        assertFalse(log.export().contains(bad, ignoreCase = true))
    }

    @Test fun pairingToAClosedPortLogsTheFailureStage() {
        val outcome = run2 { PairingSession("x", log).pair("127.0.0.1", clientId, 1) { null } }
        assertEquals(PairingOutcome.ConnectionLost(LostCause.CANNOT_CONNECT), outcome)
        assertTrue(lines("tls_failed").single().contains("phase=connect"))
        assertTrue(lines("pair_result").single().let { it.contains("outcome=ConnectionLost") && it.contains("stage=connect") && it.contains("cause=CANNOT_CONNECT") })
    }

    @Test fun nonLanTargetIsLoggedAsRejectedBeforeAnyConnection() {
        run { kotlin.runCatching { TlsConnector.connect("8.8.8.8", 6466, clientId, PinningTrustManager(null, true), 1000, log = log) } }
        assertEquals(1, lines("tls_rejected_non_lan").size)
    }

    @Test fun controlSessionLogsOpenReadyAndClosedWithCountersAndMasksTheHost() = run {
        val s = ControlSession(scope, log = log)
        s.open("127.0.0.1", clientId, pin, tv.controlPort)
        s.close()
        for (e in listOf("atv_open_start", "tls_connected", "atv_ready", "atv_closed")) assertTrue(lines(e).isNotEmpty(), "peristiwa hilang: $e\n${log.export()}")
        assertTrue(lines("tls_connected").single().contains("trust=pinned"))
        val closed = lines("atv_closed").single()
        assertTrue(closed.contains("cause=LOCAL_CLOSE") && Regex("""rx_frames=[1-9]""").containsMatchIn(closed) && Regex("""rx_bytes=[1-9]""").containsMatchIn(closed), closed)
        assertTrue(lines("atv_open_start").single().contains("host=127.0.0.x"))
        assertTrue(lines("atv_closed").single().let { it.contains(" INFO ") }) // penutupan lokal bukan peringatan
    }

    // Log dua arah: apa yang TV umumkan (konfigurasi, jenis pesan masuk) dan tombol yang kita kirim; digit tidak pernah tercatat.
    @Test fun inboundTvMessagesAndOutboundKeysAreLoggedWithoutDigits() = run {
        val s = ControlSession(scope, log = log)
        s.open("127.0.0.1", clientId, pin, tv.controlPort)
        s.pressKey(RemoteKeyCode.KEYCODE_VOLUME_UP); s.pressKey(RemoteKeyCode.KEYCODE_5)
        s.close()
        assertTrue(lines("atv_rx").any { it.contains("kind=configure") }, log.export())
        assertTrue(lines("atv_tv_config").single().let { it.contains("vendor=") && it.contains("tv_features=") && it.contains("active=") })
        val tx = lines("atv_tx")
        assertTrue(tx.any { it.contains("button=KEYCODE_VOLUME_UP") && it.contains("ok=true") })
        assertTrue(tx.any { it.contains("button=DIGIT") })
        assertFalse(log.export().contains("KEYCODE_5"))
    }

    // Regresi nyata: tombol suara dilepas saat menunggu TV membatalkan startVoice; flag tertinggal dan semua tekan berikutnya "Busy".
    @Test fun cancelledVoiceStartDoesNotLeaveTheSessionBusy() = run {
        val s = ControlSession.forApp(scope, log)
        s.open("127.0.0.1", clientId, pin, tv.controlPort)
        val first = scope.launch { s.startVoice(timeoutMs = 10_000) }
        kotlinx.coroutines.delay(150)
        first.cancelAndJoin()
        val second = s.startVoice(timeoutMs = 400)
        assertFalse(second is VoiceStart.Busy, "masih Busy: $second")
        assertTrue(lines("atv_voice_start").any { it.contains("result=Cancelled") })
        s.close()
    }

    @Test fun unexpectedCloseIsAWarningAndIdentityChangeIsAnError() = run {
        val s = ControlSession(scope, log = log)
        s.open("127.0.0.1", clientId, pin, tv.controlPort)
        tv.dropClient()
        withTimeout(5_000) { while (lines("atv_closed").isEmpty()) kotlinx.coroutines.delay(20) }
        assertTrue(lines("atv_closed").single().let { it.contains(" WARN ") && it.contains("cause=PEER_CLOSED") })
        val wrongPin = ControlSession(scope, log = log)
        wrongPin.open("127.0.0.1", clientId, "00".repeat(32), tv.controlPort)
        assertEquals(1, lines("atv_identity_changed").size)
        assertTrue(lines("atv_identity_changed").single().contains(" ERROR "))
    }

    @Test fun textLinkAndDigitsAreNeverLogged() = run {
        val s = ControlSession(scope, log = log)
        s.open("127.0.0.1", clientId, pin, tv.controlPort)
        s.sendText("rahasia-teks-123"); s.launchApp("https://rahasia.example/film")
        val job = scope.launch { s.holdKey(RemoteKeyCode.KEYCODE_5) { awaitCancellation() } }
        withTimeout(5_000) { while (lines("atv_hold_start").isEmpty()) kotlinx.coroutines.delay(20) }
        job.cancelAndJoin()
        val export = log.export()
        assertFalse(export.contains("rahasia"), export)
        assertTrue(lines("atv_text_send").single().contains("chars=16"))
        assertTrue(lines("atv_hold_start").single().contains("button=DIGIT")) // urutan digit bisa berupa PIN
        assertFalse(export.contains("KEYCODE_5"))
        assertTrue(lines("atv_hold_end").single().contains("button=DIGIT"))
        s.close()
    }

    @Test fun navigationKeysKeepTheirNamesInHoldLogs() = run {
        val s = ControlSession(scope, log = log)
        s.open("127.0.0.1", clientId, pin, tv.controlPort)
        val job = scope.launch { s.holdKey(RemoteKeyCode.KEYCODE_DPAD_UP) { awaitCancellation() } }
        withTimeout(5_000) { while (lines("atv_hold_start").isEmpty()) kotlinx.coroutines.delay(20) }
        job.cancelAndJoin()
        assertTrue(lines("atv_hold_start").single().contains("button=KEYCODE_DPAD_UP")); s.close()
    }

    @Test fun reconnectorLogsEveryStepWithBackoffAndCause() = run {
        val noJitter = object : kotlin.random.Random() { override fun nextBits(bitCount: Int) = 0; override fun nextDouble() = 0.5 } // jitter 0
        val r = Reconnector(policy = BackoffPolicy(noJitter), log = log)
        var n = 0
        val cause = r.run { if (++n < 3) Attempt.Failed(CloseCause.IO_ERROR) else Attempt.Failed(CloseCause.IDENTITY_CHANGED) }
        assertEquals(CloseCause.IDENTITY_CHANGED, cause)
        assertEquals(3, lines("reconnect_attempt").size)
        assertEquals(listOf("ms=1000", "ms=2000"), lines("reconnect_wait").map { l -> Regex("""ms=\d+""").find(l)!!.value })
        assertTrue(lines("reconnect_failed").last().contains("terminal=true"))
    }

    private fun <T> run2(block: suspend () -> T): T = runBlocking(Dispatchers.Default) { withTimeout(30_000) { block() } }
}
