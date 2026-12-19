package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals

class TypeFeedbackTest {
    @Test fun distinguishesDisconnectedFromRejectedReport() {
        assertEquals(TypeOutcome.NOT_CONNECTED, TypeFeedback.classify(CommandResult.Failed(FailReasons.NOT_CONNECTED)))
        assertEquals(TypeOutcome.REPORT_REJECTED, TypeFeedback.classify(CommandResult.Failed(FailReasons.REPORT_REJECTED)))
        assertEquals(TypeOutcome.OTHER_FAILURE, TypeFeedback.classify(CommandResult.Failed("lain")))
    }

    @Test fun otherOutcomes() {
        assertEquals(TypeOutcome.OK, TypeFeedback.classify(CommandResult.Ok))
        assertEquals(TypeOutcome.TIMEOUT, TypeFeedback.classify(CommandResult.Timeout))
        assertEquals(TypeOutcome.UNSUPPORTED, TypeFeedback.classify(CommandResult.Unsupported))
        assertEquals(TypeOutcome.NO_CONTROLLER, TypeFeedback.classify(null))
    }
}
