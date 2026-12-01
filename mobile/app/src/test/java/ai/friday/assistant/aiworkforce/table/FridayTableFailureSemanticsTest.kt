package ai.friday.assistant.aiworkforce.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FridayTableFailureSemanticsTest {
    @Test
    fun failedExternalSeatIsNeverRecordedAsAnApprovalPass() {
        val reply = failedSeatReply("chatgpt-plan", IllegalStateException("offline"))

        assertEquals("chatgpt-plan", reply.seatId)
        assertEquals(SeatPresence.AWAY, reply.presence)
        assertEquals("seat-error", reply.transport)
        assertFalse(reply.passed)
        assertNull(reply.utterance)
    }

    @Test
    fun seatFailureWithoutMessageStillFailsClosed() {
        val reply = failedSeatReply("chatgpt-plan", IllegalStateException())

        assertEquals(SeatPresence.AWAY, reply.presence)
        assertFalse(reply.passed)
        assertNull(reply.utterance)
        assertEquals("Seat request failed.", reply.error)
    }
}
