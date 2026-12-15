package id.byremote.tv.ui

import id.byremote.tv.ui.screens.PointerMotion
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class PointerMotionTest {
    @Test fun slowMovementIsNotLostToTruncation() {
        val m = PointerMotion(1f)
        var sum = 0
        repeat(100) { sum += m.move(0.3f, 0f, 16).dx } // 0,3 dp per 16 ms: dulu selalu 0
        assertTrue("jumlah=$sum", sum in 29..33)
    }
    @Test fun fastMovementIsAcceleratedButCapped() {
        val m = PointerMotion(1f)
        val s = m.move(100f, 0f, 1)
        assertEquals((100 * PointerMotion.MAX_GAIN).toInt(), s.dx)
    }
    @Test fun zeroElapsedTimeDoesNotDivideByZero() {
        assertTrue(PointerMotion(1f).move(5f, 5f, 0).dx > 0)
    }
    @Test fun resetDropsTheRemainder() {
        val m = PointerMotion(1f); m.move(0.9f, 0f, 16); m.reset()
        assertEquals(0, m.move(0.05f, 0f, 16).dx)
    }
}
