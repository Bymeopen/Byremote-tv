package id.byremote.tv.driver.bthid

import id.byremote.tv.controller.DiagLog
import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformWrapperTest {
    // Regresi log build 111: pembungkus tidak meneruskan nomor percobaan, jadi percobaan ulang selalu memakai parameter percobaan pertama.
    @Test fun loggingWrapperForwardsTheRegisterAttemptToTheRealPlatform() {
        val inner = FakeHidPlatform()
        val wrapped = LoggingHidPlatform(inner, DiagLog())
        wrapped.registerAttempt = 2
        assertEquals(2, inner.registerAttempt)
        wrapped.register(1, byteArrayOf(1))
        assertEquals(listOf(2), inner.attempts)
    }
}
