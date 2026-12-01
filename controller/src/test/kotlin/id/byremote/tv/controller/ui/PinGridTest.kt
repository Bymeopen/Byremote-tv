package id.byremote.tv.controller.ui

import id.byremote.tv.controller.RemoteKey.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PinGridTest {
    @Test fun firstPlanSyncsToCornerThenMoves() {
        val p = PinGrid.planDigit(null, 5)!!
        assertEquals(listOf(UP, UP, UP, LEFT, LEFT, RIGHT, DOWN, OK), p.keys)
        assertEquals(PinGrid.Cell(1, 1), p.endsAt)
    }
    @Test fun knownPositionNeedsNoSync() {
        assertEquals(listOf(RIGHT, RIGHT, OK), PinGrid.planDigit(PinGrid.Cell(0, 0), 3)!!.keys)
        assertEquals(listOf(OK), PinGrid.planDigit(PinGrid.Cell(1, 1), 5)!!.keys)
    }
    @Test fun zeroIsBottomLeftAndLeavesColumnBeforeGoingDown() {
        assertEquals(listOf(LEFT, LEFT, DOWN, DOWN, DOWN, OK), PinGrid.planDigit(PinGrid.Cell(0, 2), 0)!!.keys)
    }
    @Test fun fromBottomRowGoesUpBeforeSideways() {
        assertEquals(listOf(UP, UP, UP, RIGHT, OK), PinGrid.planDigit(PinGrid.Cell(3, 0), 2)!!.keys)
    }
    @Test fun backspaceEndsUnknownAndInvalidDigitIsRejected() {
        assertNull(PinGrid.planBackspace(PinGrid.Cell(2, 2)).endsAt)
        assertNull(PinGrid.planDigit(null, 10))
    }
}
