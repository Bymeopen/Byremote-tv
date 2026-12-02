package id.byremote.tv.driver.atv

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import remote.Remotemessage.RemoteKeyCode
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** TV tiruan yang berkali-kali memutus sambungan: loop sambung ulang harus pulih tiap kali dan tombol sesudahnya tetap sampai. */
class ReconnectChaosTest {
    private val tvId = TestPki.identity("tv")
    private val clientId = TestPki.identity("client")
    private val pin = fingerprintOf(tvId.certificate)
    private val tv = MockTv(tvId)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @AfterTest fun tearDown() { scope.coroutineContext[kotlinx.coroutines.Job]?.cancel(); tv.close() }

    private suspend fun waitFor(timeoutMs: Long = 10_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond()) { if (System.currentTimeMillis() > end) error("kondisi tidak tercapai dalam $timeoutMs ms"); delay(20) }
    }

    @Test fun reconnectsAfterEveryDropAndKeysStillArrive() = runBlocking(Dispatchers.Default) {
        withTimeout(90_000) {
            val ready = AtomicInteger(0)
            val current = java.util.concurrent.atomic.AtomicReference<ControlSession?>(null)
            val loop = scope.launch {
                Reconnector(BackoffPolicy(Random(1)), maxWaitMs = { 300 }).run {
                    val s = ControlSession(scope)
                    if (s.open("127.0.0.1", clientId, pin, tv.controlPort, 3_000) == LinkState.Ready) {
                        current.set(s); ready.incrementAndGet()
                        Attempt.Connected { ((s.link.first { it is LinkState.Closed }) as LinkState.Closed).cause }
                    } else Attempt.Failed(CloseCause.IO_ERROR)
                }
            }
            val rounds = 6
            repeat(rounds) { n ->
                waitFor { ready.get() == n + 1 }
                val s = assertNotNull(current.get())
                assertTrue(s.pressKey(RemoteKeyCode.KEYCODE_DPAD_UP), "tombol putaran $n tidak terkirim")
                val got = tv.keys.poll(5, TimeUnit.SECONDS)
                assertNotNull(got, "TV tidak menerima tombol putaran $n")
                assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP, got.first)
                tv.dropClient() // TV memutus
            }
            waitFor { ready.get() == rounds + 1 } // pulih sesudah putus terakhir
            loop.cancelAndJoin()
        }
    }
}
