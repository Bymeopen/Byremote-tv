package id.byremote.tv.android

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitReasonsTest {
    @Test fun importantReasonsHaveStableNames() {
        assertEquals("anr", ExitReasons.name(ApplicationExitInfo.REASON_ANR))
        assertEquals("crash", ExitReasons.name(ApplicationExitInfo.REASON_CRASH))
        assertEquals("low_memory", ExitReasons.name(ApplicationExitInfo.REASON_LOW_MEMORY))
        assertEquals("user_stopped", ExitReasons.name(ApplicationExitInfo.REASON_USER_STOPPED))
        assertEquals("signaled", ExitReasons.name(ApplicationExitInfo.REASON_SIGNALED)) // sinyal kill: tanda khas dimatikan penghemat baterai OEM
    }

    // Regresi dari log perangkat nyata: other_16 sebenarnya pembaruan aplikasi.
    @Test fun packageUpdateReasonsHaveNames() {
        assertEquals("package_updated", ExitReasons.name(16)); assertEquals("package_state_change", ExitReasons.name(15))
    }

    @Test fun unknownReasonKeepsTheNumber() = assertEquals("other_9999", ExitReasons.name(9999))

    @Test fun everyNameIsAValidLogValue() {
        for (r in 0..30) assertTrue(Regex("[a-z][a-z0-9_]*").matches(ExitReasons.name(r)))
    }
}
