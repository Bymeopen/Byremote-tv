package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import id.byremote.tv.controller.SttPolicy.Decision
import id.byremote.tv.controller.SttPolicy.Failure

class SttPolicyTest {
    private fun f(error: Int = 7, ready: Boolean = false, ms: Long = 200, partial: String? = null, attempt: Int = 0, streak: Int = 1, google: Boolean = false) =
        Failure(error, ready, ms, partial, attempt, streak, google)

    @Test fun instantNoMatchWithoutReadyRetriesOnce() {
        assertEquals(Decision.Retry(false), SttPolicy.decide(f()))
    }

    @Test fun secondInstantFailureTriesExplicitGoogleOnlyWhenAvailable() {
        assertEquals(Decision.Retry(true), SttPolicy.decide(f(attempt = 1, google = true)))
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(attempt = 1, google = false)))
    }

    @Test fun afterExplicitGoogleFailsFallsBackToKeyboard() {
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(attempt = 2, google = false)))
    }

    @Test fun partialIsUsedInsteadOfDiscardingSpeech() {
        assertEquals(Decision.UsePartial("halo"), SttPolicy.decide(f(ready = true, ms = 4000, partial = "halo")))
        assertEquals(Decision.UsePartial("halo"), SttPolicy.decide(f(error = 6, ready = true, ms = 4000, partial = "halo")))
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(ready = true, ms = 4000, partial = "  ", streak = 2)))
    }

    @Test fun permissionErrorIsNeverRetriedNorFallback() {
        assertEquals(Decision.Show(SttPolicy.Message.PERMISSION), SttPolicy.decide(f(error = 9)))
    }

    @Test fun unrecognisedAfterReadyOnlyMessageThenFallbackWhenRepeated() {
        assertEquals(Decision.Show(SttPolicy.Message.NOT_RECOGNISED), SttPolicy.decide(f(ready = true, ms = 5000, streak = 1)))
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(ready = true, ms = 5000, streak = 2)))
    }

    @Test fun serviceErrorsAfterReadyGoToKeyboard() {
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(error = 2, ready = true, ms = 3000)))
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(error = 3, ready = true, ms = 3000)))
    }

    @Test fun slowFailureWithoutReadyIsNotTreatedAsInstant() {
        assertEquals(Decision.FallbackKeyboard, SttPolicy.decide(f(ms = 3000)))
    }

    @Test fun busyAndServerDisconnectedRetry() {
        assertEquals(Decision.Retry(false), SttPolicy.decide(f(error = 8)))
        assertEquals(Decision.Retry(false), SttPolicy.decide(f(error = 11)))
    }

    @Test fun messageWithoutFallback() {
        assertEquals(SttPolicy.Message.NOT_RECOGNISED, SttPolicy.messageWithoutFallback(f(ready = true, ms = 5000)))
        assertEquals(SttPolicy.Message.UNAVAILABLE, SttPolicy.messageWithoutFallback(f()))
    }

    @Test fun shortTapOrNotReadyLatchesLongHoldStops() {
        assertEquals(SttPolicy.Release.Latch, SttPolicy.onRelease(readySeen = false, heldMs = 100))
        assertEquals(SttPolicy.Release.Latch, SttPolicy.onRelease(readySeen = true, heldMs = 300))
        assertEquals(SttPolicy.Release.Latch, SttPolicy.onRelease(readySeen = false, heldMs = 5000))
        assertEquals(SttPolicy.Release.StopListening, SttPolicy.onRelease(readySeen = true, heldMs = 2500))
    }

    @Test fun googleServiceDetectionUsesPackageOnly() {
        assertTrue(SttPolicy.isGoogleService("com.google.android.googlequicksearchbox/com.google.android.voicesearch.serviceapi.GoogleRecognitionService"))
        assertEquals(false, SttPolicy.isGoogleService(""))
        assertEquals(false, SttPolicy.isGoogleService(null))
        assertEquals(false, SttPolicy.isGoogleService("com.xiaomi.mibrain.speech/com.xiaomi.mibrain.speech.asr.AsrService"))
    }
}
