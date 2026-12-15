package id.byremote.tv.driver.atv

import id.byremote.tv.protocol.RemoteEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ControlSessionTest {
    private val tvId = TestPki.identity("tv")
    private val clientId = TestPki.identity("client")
    private val pin = fingerprintOf(tvId.certificate)
    private val tv = MockTv(tvId)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @AfterTest fun tearDown() { scope.coroutineContext[kotlinx.coroutines.Job]?.cancel(); tv.close() }

    private fun session(voice: Boolean = false) = ControlSession(scope, enableVoice = voice)
    private suspend fun ControlSession.connect(startTimeoutMs: Long = 5_000) = open("127.0.0.1", clientId, pin, tv.controlPort, startTimeoutMs)
    private fun run(block: suspend () -> Unit) = runBlocking(Dispatchers.Default) { withTimeout(30_000) { block() } }

    @Test fun handshakeReachesReadyAndPublishesTvState() = run {
        val s = session()
        assertEquals(LinkState.Ready, s.connect())
        assertTrue(s.remote.value.started)
        assertTrue(s.remote.value.isOn)
        assertEquals("Mock", s.remote.value.deviceInfo?.vendor)
        s.close()
    }

    // FR-SEC-002 / S-02 versi mock: sertifikat TV tidak cocok dengan pin → ditolak.
    @Test fun changedTvCertificateIsRejected() = run {
        val s = session()
        val state = s.open("127.0.0.1", clientId, "ab".repeat(32), tv.controlPort)
        assertEquals(LinkState.Closed(CloseCause.IDENTITY_CHANGED), state)
        assertTrue(CloseCause.IDENTITY_CHANGED.isTerminal)
    }

    @Test fun handshakeTimeoutWhenTvNeverStarts() = run {
        tv.sendStart = false
        val s = session()
        assertEquals(LinkState.Closed(CloseCause.HANDSHAKE_TIMEOUT), s.connect(startTimeoutMs = 400))
    }

    @Test fun pressKeySendsOneShortEvent() = run {
        val s = session().also { it.connect() }
        assertTrue(s.pressKey(RemoteKeyCode.KEYCODE_HOME))
        assertEquals(RemoteKeyCode.KEYCODE_HOME to RemoteDirection.SHORT, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        assertTrue(tv.barrier()); assertTrue(tv.keys.isEmpty()) // tepat satu event; penghalang menggantikan tunggu waktu nyata
        s.close()
    }

    @Test fun holdKeySendsStartThenEnd() = run {
        val s = session().also { it.connect() }
        s.holdKey(RemoteKeyCode.KEYCODE_VOLUME_UP) { kotlinx.coroutines.delay(100) }
        assertEquals(RemoteKeyCode.KEYCODE_VOLUME_UP to RemoteDirection.START_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals(RemoteKeyCode.KEYCODE_VOLUME_UP to RemoteDirection.END_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        s.close()
    }

    // FR-NET-002: pembatalan tidak boleh meninggalkan tombol tertekan di TV.
    @Test fun cancellingWhileHeldStillSendsKeyUp() = run {
        val s = session().also { it.connect() }
        val job = scope.launch { s.holdKey(RemoteKeyCode.KEYCODE_DPAD_CENTER) { awaitCancellation() } }
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_CENTER to RemoteDirection.START_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        job.cancelAndJoin()
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_CENTER to RemoteDirection.END_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        s.close()
    }

    // Regresi P-01: tulis START_LONG sampai ke TV tetapi coroutine dibatalkan tepat setelahnya (withContext melempar CancellationException):
    // END_LONG tetap harus terkirim. Pengirim disuntikkan agar kasus ini deterministik.
    @Test fun cancellationRightAfterStartLongWasDeliveredStillSendsKeyUp() = run {
        val s = session().also { it.connect() }
        val job = scope.launch {
            s.holdKey(RemoteKeyCode.KEYCODE_DPAD_UP, { awaitCancellation() }) { msg ->
                val ok = s.send(msg)
                if (msg.remoteKeyInject.direction == RemoteDirection.START_LONG) throw kotlinx.coroutines.CancellationException("dibatalkan tepat setelah terkirim")
                ok
            }
        }
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP to RemoteDirection.START_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP to RemoteDirection.END_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        job.join(); s.close()
    }

    @Test fun holdKeyDoesNotSendKeyUpWhenStartLongWasNeverSent() = run {
        val s = session().also { it.connect() }
        s.holdKey(RemoteKeyCode.KEYCODE_DPAD_UP, { error("tidak boleh dijalankan") }) { false } // pengirim menolak: tidak terkirim
        assertEquals(null, tv.keys.poll(300, java.util.concurrent.TimeUnit.MILLISECONDS))
        s.close()
    }

    // FR-NET-002 tepi: sesi putus saat ditahan → keyup dibuang tanpa melempar, status menunjukkan putus.
    @Test fun sessionLostWhileHeldDropsKeyUpWithoutThrowing() = run {
        val s = session().also { it.connect() }
        val job = scope.launch { s.holdKey(RemoteKeyCode.KEYCODE_BACK) { awaitCancellation() } }
        assertEquals(RemoteDirection.START_LONG, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS)?.second)
        tv.dropClient()
        val closed = s.link.first { it is LinkState.Closed }
        assertIs<LinkState.Closed>(closed)
        assertFalse((closed as LinkState.Closed).cause.isTerminal)
        job.cancelAndJoin()
        assertTrue(tv.keys.isEmpty()) // link sudah Closed: send() kembali false tanpa menulis, jadi tidak ada END_LONG yang bisa datang
        assertFalse(s.pressKey(RemoteKeyCode.KEYCODE_HOME))
    }

    @Test fun peerCloseIsReportedAsNonTerminal() = run {
        val s = session().also { it.connect() }
        tv.dropClient()
        val closed = s.link.first { it is LinkState.Closed } as LinkState.Closed
        assertNotEquals(CloseCause.LOCAL_CLOSE, closed.cause)
        assertFalse(closed.cause.isTerminal)
    }

    @Test fun localCloseIsTerminal() = run {
        val s = session().also { it.connect() }
        assertEquals(LinkState.Closed(CloseCause.LOCAL_CLOSE), s.close())
        assertTrue(CloseCause.LOCAL_CLOSE.isTerminal)
    }

    // FR-KBD-002: teks memakai counter terbaru yang dikirim TV.
    @Test fun sendTextUsesCountersAnnouncedByTv() = run {
        tv.imeCounter = 5; tv.imeFieldCounter = 9
        val s = session().also { it.connect() }
        assertTrue(s.sendText("halo"))
        assertEquals(Triple("halo", 5, 9), tv.texts.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        s.close()
    }

    // Log 16 Des: huruf lewat kode tombol tidak muncul di kolom pencarian TV; dengan kolom aktif, ketik langsung harus lewat IME.
    @Test fun typeLiveUsesImeWhenTvAnnouncedAField() = run {
        tv.imeCounter = 3; tv.imeFieldCounter = 7
        val s = session().also { it.connect() }
        assertTrue(s.typeLive("a"))
        assertEquals(Triple("a", 3, 7), tv.texts.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        s.close()
    }

    // Log 16 Des: TV tidak mengirim ping saat perintah mengalir; rentetan tombol lalu jeda tidak boleh dihitung idle.
    @Test fun clientActivityKeepsTheSessionAliveWhileTheTvIsSilent() = run {
        val s = ControlSession(scope, idleLimitMs = 700, pollMs = 100).also { it.connect() }
        repeat(12) { s.pressKey(remote.Remotemessage.RemoteKeyCode.KEYCODE_DPAD_RIGHT); kotlinx.coroutines.delay(150) } // 1,8 dtk ≫ batas 0,7 dtk
        assertEquals(LinkState.Ready, s.link.value)
        s.close()
    }

    @Test fun silenceInBothDirectionsClosesAsIdle() = run {
        val s = ControlSession(scope, idleLimitMs = 600, pollMs = 100).also { it.connect() }
        val closed = withTimeout(5_000) { s.link.first { it is LinkState.Closed } }
        assertEquals(LinkState.Closed(CloseCause.IDLE_TIMEOUT), closed)
    }

    @Test fun volumeAndAppEventsReachCollectors() = run {
        tv.imeCounter = 1; tv.imeFieldCounter = 1
        val s = session()
        val first = scope.launch { s.events.first { it is RemoteEvent.AppChanged } }
        s.connect()
        first.join()
        assertEquals("com.mock", s.remote.value.currentApp)
    }

    // FR-PWR-001
    @Test fun wakeDoesNothingWhenTvIsAlreadyOn() = run {
        val s = session().also { it.connect() }
        assertEquals(PowerResult.AlreadyOn, s.wake())
        assertTrue(tv.barrier()); assertTrue(tv.keys.isEmpty())
        s.close()
    }

    @Test fun wakeSendsPowerWhenTvIsAsleep() = run {
        tv.startOn = false
        val s = session().also { it.connect() }
        assertEquals(PowerResult.Sent, s.wake())
        assertEquals(RemoteKeyCode.KEYCODE_POWER to RemoteDirection.SHORT, tv.keys.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        s.close()
    }

    @Test fun wakeWhenNotConnected() = run {
        assertEquals(PowerResult.NotConnected, session().wake())
    }

    // FR-VOI-001
    @Test fun voiceSessionBeginPayloadEnd() = run {
        tv.voiceSessionId = 77
        val s = session(voice = true).also { it.connect() }
        val started = assertIs<VoiceStart.Started>(s.startVoice())
        assertEquals(77, started.session.id)
        assertTrue(started.session.sendPcm(ByteArray(100)))
        started.session.end()
        val events = generateSequence { tv.voiceEvents.poll(2, java.util.concurrent.TimeUnit.SECONDS) }.take(3).toList()
        assertEquals(listOf("begin:77", "payload:77:8192", "end:77"), events)
        s.close()
    }

    // Regresi: aplikasi membuat sesi tanpa enableVoice sehingga suara lewat Remote v2 tidak pernah dinegosiasikan (startVoice selalu NoAssistant).
    @Test fun theAppsSessionFactoryNegotiatesVoice() = run {
        tv.voiceSessionId = 9
        val s = ControlSession.forApp(scope).also { it.connect() }
        assertEquals(9, assertIs<VoiceStart.Started>(s.startVoice()).session.id)
        s.close()
    }

    @Test fun onlyOneVoiceSessionAtATime() = run {
        tv.voiceSessionId = 1
        val s = session(voice = true).also { it.connect() }
        val first = assertIs<VoiceStart.Started>(s.startVoice())
        assertEquals(VoiceStart.Busy, s.startVoice())
        first.session.end()
        assertIs<VoiceStart.Started>(s.startVoice())
        s.close()
    }

    @Test fun voiceWithoutAssistantTimesOutAndReleasesTheSlot() = run {
        val s = session(voice = true).also { it.connect() }
        assertEquals(VoiceStart.NoAssistant, s.startVoice(timeoutMs = 300))
        tv.voiceSessionId = 2
        assertIs<VoiceStart.Started>(s.startVoice())
        s.close()
    }

    // FR-NET-001: ping dari TV dijawab dengan nilai yang sama lewat kabel (bukan hanya di mesin).
    @Test fun pingFromTvIsAnsweredOverTheWire() = run {
        val s = session().also { it.connect() }
        tv.ping(42)
        assertEquals(42, tv.pongs.poll(3, java.util.concurrent.TimeUnit.SECONDS))
        s.close()
    }

    // Regresi (review): pembatalan scope meninggalkan soket TLS terbuka.
    @Test fun cancellingTheOwningScopeClosesTheSocket() = run {
        session().also { it.connect() }
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        assertTrue(tv.clientClosed.await(5, java.util.concurrent.TimeUnit.SECONDS), "soket klien tidak ditutup setelah scope dibatalkan")
    }

    // Regresi (review): tulis ke TV yang macet memblokir selamanya sambil memegang kunci tulis.
    @Test fun stalledTvIsCutOffByTheWriteTimeout() = run {
        val s = ControlSession(scope, writeTimeoutMs = 500).also { it.connect() }
        tv.stallReads = true
        val big = "a".repeat(900_000)
        var failed = false
        repeat(80) { if (!failed && !s.sendText(big)) failed = true }
        tv.stallReads = false
        assertTrue(failed, "tulis tidak pernah gagal pada TV yang macet")
        assertEquals(LinkState.Closed(CloseCause.IO_ERROR), s.link.value)
    }

    // Regresi (review): end() ganda / sesi basi tidak boleh melepas slot suara sesi lain.
    @Test fun voiceEndIsIdempotentAndStaleEndDoesNotFreeTheSlot() = run {
        tv.voiceSessionId = 5
        val s = session(voice = true).also { it.connect() }
        val first = assertIs<VoiceStart.Started>(s.startVoice()).session
        first.end()
        val second = assertIs<VoiceStart.Started>(s.startVoice()).session
        first.end() // basi: tidak boleh melepas slot milik sesi kedua
        assertEquals(VoiceStart.Busy, s.startVoice())
        assertEquals(false, first.sendPcm(ByteArray(10)))
        second.end()
        assertTrue(tv.barrier())
        val ends = generateSequence { tv.voiceEvents.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS) }.filter { it.startsWith("end:") }.toList()
        assertEquals(2, ends.size) // satu per sesi, bukan tiga
        s.close()
    }

    @Test fun voiceWithoutVoiceFeatureDoesNotPressSearchOnTheTv() = run {
        tv.voiceSessionId = 9
        val s = session(voice = false).also { it.connect() }
        assertEquals(VoiceStart.NoAssistant, s.startVoice())
        assertTrue(tv.barrier()); assertTrue(tv.keys.isEmpty())
        s.close()
    }

    // Regresi (review): close() saat connect masih berjalan tidak boleh meninggalkan soket dan pembaca hidup.
    @Test fun closeWhileOpenIsStillConnectingClosesTheLateSocket() = run {
        tv.handshakeDelayMs = 700
        val s = session()
        val opening = scope.launch { s.connect() }
        kotlinx.coroutines.delay(250)
        assertEquals(LinkState.Closed(CloseCause.LOCAL_CLOSE), s.close())
        opening.join()
        assertEquals(LinkState.Closed(CloseCause.LOCAL_CLOSE), s.link.value)
        assertTrue(tv.clientClosed.await(5, java.util.concurrent.TimeUnit.SECONDS), "soket yang selesai terhubung setelah close() tidak ditutup")
    }
}
