package ai.friday.assistant.bootstrap.plan

import ai.friday.assistant.aiworkforce.table.IntelligenceSeat
import ai.friday.assistant.aiworkforce.table.SeatDataClass
import ai.friday.assistant.aiworkforce.table.SeatPresence
import ai.friday.assistant.aiworkforce.table.SeatReply
import ai.friday.assistant.aiworkforce.table.SeatRequest
import ai.friday.assistant.aiworkforce.table.SeatRoleCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiOnlyReviewRoutingTest {
    private val request = SeatRequest(
        turnId = "candidate-review",
        digest = "public exact commit diff",
        delta = "Review the exact diff",
        roleCard = SeatRoleCard("independent reviewer", "Find concrete defects."),
        dataClass = SeatDataClass.PUBLIC,
        externallyShareable = true
    )

    @Test
    fun missingExplicitlyConsentedChatGptSeatDoesNotPassReview() = runBlocking {
        val result = consultOpenAiOnlyReview(request, null)
        assertEquals("chatgpt-plan", result.seatId)
        assertEquals(SeatPresence.DISABLED, result.presence)
        assertFalse(result.passed)
        assertNull(result.utterance)
        assertEquals("not-sent-no-consent", result.transport)
    }

    @Test
    fun usesOnlyTheAvailableOpenAiSeat() = runBlocking {
        val seat = FakeSeat(SeatPresence.HERE, "No blocking defect.")
        val result = consultOpenAiOnlyReview(request, seat)
        assertEquals("chatgpt-plan", result.seatId)
        assertEquals("No blocking defect.", result.utterance)
        assertTrue(result.passed)
        assertEquals(1, seat.calls)
    }

    @Test
    fun unavailableOpenAiSeatCannotBecomeAnImplicitPass() = runBlocking {
        val seat = FakeSeat(SeatPresence.RATE_LIMITED, "stale response")
        val result = consultOpenAiOnlyReview(request, seat)
        assertEquals(SeatPresence.RATE_LIMITED, result.presence)
        assertFalse(result.passed)
        assertNull(result.utterance)
        assertEquals(1, seat.calls)
    }

    @Test
    fun providerFailureFailsClosedWithoutFallback() = runBlocking {
        val seat = FakeSeat(failure = IllegalStateException("offline"))
        val result = consultOpenAiOnlyReview(request, seat)
        assertEquals(SeatPresence.AWAY, result.presence)
        assertFalse(result.passed)
        assertNull(result.utterance)
        assertEquals("chatgpt-plan-failed", result.transport)
    }

    @Test
    fun cancellationIsNeverConvertedIntoProviderFailure() {
        val seat = FakeSeat(failure = CancellationException("cancelled"))
        assertThrows(CancellationException::class.java) {
            runBlocking { consultOpenAiOnlyReview(request, seat) }
        }
    }

    private class FakeSeat(
        private val presenceValue: SeatPresence = SeatPresence.AWAY,
        private val utterance: String? = null,
        private val failure: Exception? = null
    ) : IntelligenceSeat {
        override val id: String = "chatgpt-plan"
        var calls: Int = 0
            private set

        override suspend fun presence(): SeatPresence = presenceValue

        override suspend fun speak(request: SeatRequest): SeatReply {
            calls += 1
            failure?.let { throw it }
            return SeatReply(
                seatId = id,
                provider = "OpenAI ChatGPT Plan",
                model = "test",
                utterance = utterance,
                passed = true,
                presence = presenceValue,
                transport = "test",
                receivedAtEpochMs = 1L
            )
        }
    }
}
