package ai.friday.assistant.process

import ai.friday.assistant.turn.TurnContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedProcessAlgorithmTest {

    @Test
    fun `offline human turn dynamically coordinates experience cognition expression and learning`() = runBlocking {
        val order = mutableListOf<String>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveProcess = { request ->
                order += "cognition"
                assertFalse("offline cognitive route must not wake a model", request.allowLocalModelWake)
            },
            experienceObserver = { order += "experience:$it" },
            localExpression = { order += "expression:$it"; "A locally composed reply." },
            outcomeObserver = { input, output -> order += "outcome:$input:$output" }
        )

        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "Hello Friday",
                sessionContext = TurnContext(),
                interlocutor = "owner",
                allowLocalModelWake = false,
                sendBlock = { throw AssertionError("offline cognitive route must not send to a model") }
            )
        )

        assertTrue(result.success)
        assertEquals("A locally composed reply.", result.replyText)
        assertEquals(
            listOf(
                "experience:Hello Friday",
                "cognition",
                "expression:Hello Friday",
                "outcome:Hello Friday:A locally composed reply."
            ),
            order
        )
        assertEquals(
            listOf("experience.capture", "cognition.integrator", "expression.local", "learning.outcome"),
            result.transitions.map { it.organId }
        )
    }

    @Test
    fun `offline neural route uses only supplied local sender and learns only delivered outcome`() = runBlocking {
        val order = mutableListOf<String>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveProcess = { request ->
                assertTrue(request.allowLocalModelWake)
                request.sendBlock("local-model-prompt")
                order += "cognition"
            },
            experienceObserver = { order += "experience" },
            localExpression = { throw AssertionError("neural route must not substitute heuristic expression") },
            outcomeObserver = { _, output -> order += "outcome:$output" }
        )
        val sent = mutableListOf<String>()

        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "Explain this",
                sessionContext = null,
                interlocutor = null,
                allowLocalModelWake = true,
                sendBlock = { sent += it }
            )
        )

        assertTrue(result.success)
        assertEquals(listOf("local-model-prompt"), sent)
        assertEquals(listOf("experience", "cognition"), order)
        algorithm.recordDeliveredOutcome("Explain this", "Verified local answer")
        assertEquals(listOf("experience", "cognition", "outcome:Verified local answer"), order)
    }

    @Test
    fun `organ registry supports replacement without changing the coordinator`() {
        val algorithm = UnifiedProcessAlgorithm(cognitiveProcess = {})
        val organ = object : UnifiedProcessAlgorithm.Organ {
            override val id = "test.replaceable"
            override val priority = 1.0
            override fun accepts(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = false
            override suspend fun execute(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = UnifiedProcessAlgorithm.OrganResult()
        }

        algorithm.register(organ)
        assertTrue(algorithm.registeredOrgans().contains(organ.id))
        assertTrue(algorithm.unregister(organ.id))
        assertFalse(algorithm.registeredOrgans().contains(organ.id))
    }
    @Test
    fun `organs can introduce and route a new event without changing the coordinator`() = runBlocking {
        val events = mutableListOf<String>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveProcess = {},
            experienceObserver = { events += "experience" }
        )
        algorithm.register(object : UnifiedProcessAlgorithm.Organ {
            override val id = "test.custom-cognition"
            override val priority = 110.0
            override fun accepts(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = event.type == UnifiedProcessAlgorithm.ProcessEvent.COGNITION_REQUIRED
            override suspend fun execute(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = UnifiedProcessAlgorithm.OrganResult(
                next = listOf(UnifiedProcessAlgorithm.ProcessEvent("test.new_event"))
            )
        })
        algorithm.register(object : UnifiedProcessAlgorithm.Organ {
            override val id = "test.new-event-handler"
            override val priority = 10.0
            override fun accepts(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = event.type == "test.new_event"
            override suspend fun execute(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ): UnifiedProcessAlgorithm.OrganResult {
                events += event.type
                return UnifiedProcessAlgorithm.OrganResult()
            }
        })

        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest("extend me", null, null, true, {})
        )

        assertTrue(result.success)
        assertEquals(listOf("experience", "test.new_event"), events)
        assertTrue(result.transitions.any { it.organId == "test.new-event-handler" })
    }

    @Test
    fun `transition budget rejects zero and unbounded configurations`() {
        try {
            UnifiedProcessAlgorithm(cognitiveProcess = {}, maxTransitions = 0)
            throw AssertionError("Zero transition budget must be rejected.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("transition budget"))
        }
        try {
            UnifiedProcessAlgorithm(cognitiveProcess = {}, maxTransitions = 129)
            throw AssertionError("Unbounded transition budget must be rejected.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("transition budget"))
        }
    }

}
