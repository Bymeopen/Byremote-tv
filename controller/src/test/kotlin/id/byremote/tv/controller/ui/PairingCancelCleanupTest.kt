package id.byremote.tv.controller.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PairingCancelCleanupTest {
    @Test fun cancelledPairingRemovesItsHalfFinishedRow() = runBlocking {
        val forgotten = mutableListOf<Long>()
        val waiting = CompletableDeferred<Unit>()
        val job = async(start = CoroutineStart.UNDISPATCHED) {
            PairingRecovery.cleanupIfCancelled({ forgotten += 7L }) { waiting.await() }
        }
        job.cancelAndJoin()
        assertEquals(listOf(7L), forgotten)
        assertTrue(job.isCancelled)
    }

    @Test fun finishedPairingKeepsItsRow() = runBlocking {
        val forgotten = mutableListOf<Long>()
        val r = PairingRecovery.cleanupIfCancelled({ forgotten += 7L }) { "ok" }
        assertEquals("ok", r)
        assertTrue(forgotten.isEmpty())
    }
}
