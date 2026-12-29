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
    fun `trace correlation id is preserved through the process request`() = runBlocking {
        val observed = mutableListOf<String?>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveProcess = { request -> observed += request.traceCorrelationId }
        )

        algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "trace this turn",
                sessionContext = null,
                interlocutor = null,
                allowLocalModelWake = true,
                sendBlock = {},
                traceCorrelationId = "session-7-exchange-4"
            )
        )

        assertEquals(listOf("session-7-exchange-4"), observed)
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
    fun `completed local action result flows through the shared outcome path`() = runBlocking {
        val events = mutableListOf<String>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveReply = { "Action completed and verified." },
            experienceObserver = { events += "experience" },
            outcomeObserver = { input, output -> events += "outcome:$input:$output" }
        )

        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest("Do the requested task", null, null, true, {})
        )

        assertTrue(result.success)
        assertEquals("Action completed and verified.", result.replyText)
        assertEquals(listOf("experience", "outcome:Do the requested task:Action completed and verified."), events)
        assertTrue(result.transitions.any { it.organId == "cognition.integrator" })
    }

    @Test
    fun `cognitive integrator failure falls back to local expression with safe evidence`() = runBlocking {
        val observedTransitions = mutableListOf<UnifiedProcessAlgorithm.Transition>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveReply = { throw IllegalStateException("private exception text must not be recorded") },
            localExpression = { "Safe local fallback." },
            transitionObserver = { observedTransitions += it }
        )
        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "Continue safely",
                sessionContext = null,
                interlocutor = null,
                allowLocalModelWake = true,
                sendBlock = {}
            )
        )

        assertFalse("A local fallback must not disguise the failed neural path as success.", result.success)
        assertTrue(result.degraded)
        assertEquals("Safe local fallback.", result.replyText)
        assertTrue(result.failure.orEmpty().contains("local fallback was used"))
        val failed = result.transitions.first { it.organId == "cognition.integrator" }
        assertFalse(failed.success)
        assertEquals("ILLEGAL_STATE", failed.evidence["failure_code"])
        assertEquals("java.lang.IllegalStateException", failed.failureClass)
        assertEquals("[REDACTED]", failed.evidence["failure_message"])
        assertTrue("The diagnostic must retain safe stack coordinates.", failed.failureStack.isNotEmpty())
        assertFalse(failed.failureStack.any { it.contains("private exception text must not be recorded") })
        assertEquals(UnifiedProcessAlgorithm.ProcessEvent.LOCAL_EXPRESSION_REQUIRED, failed.evidence["fallback"])
        assertTrue(result.transitions.any { it.organId == "expression.local" && it.success })
        val observedFailure = observedTransitions.first { it.organId == "cognition.integrator" && !it.success }
        assertEquals("ILLEGAL_STATE", observedFailure.evidence["failure_code"])
        assertFalse(observedFailure.evidence.values.any { it.contains("private exception text") })
        assertFalse(result.transitions.any { transition ->
            transition.evidence.values.any { it.contains("private exception text must not be recorded") }
        })
    }

    @Test
    fun `model-free cognition failure may use the explicit local expression fallback`() = runBlocking {
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveReply = { throw IllegalStateException("private exception text") },
            localExpression = { "Safe local expression." }
        )
        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "Continue under resource limits",
                sessionContext = null,
                interlocutor = null,
                allowLocalModelWake = false,
                sendBlock = {}
            )
        )

        assertFalse("A local expression after cognition failure is a degraded turn.", result.success)
        assertTrue(result.degraded)
        assertEquals("Safe local expression.", result.replyText)
        assertTrue(result.failure.orEmpty().contains("local fallback was used"))
        assertTrue(result.transitions.any { it.organId == "expression.local" && it.success })
    }

    @Test
    fun `terminal process failure summary redacts exception messages`() = runBlocking {
        val algorithm = UnifiedProcessAlgorithm()
        algorithm.register(object : UnifiedProcessAlgorithm.Organ {
            override val id = "test.terminal_failure"
            override val priority = 10_000.0
            override fun accepts(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = event.type == UnifiedProcessAlgorithm.ProcessEvent.COGNITION_REQUIRED
            override suspend fun execute(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ): UnifiedProcessAlgorithm.OrganResult {
                throw IllegalStateException("private exception text must not escape")
            }
        })
        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest("trigger terminal failure", null, null, true, {})
        )
        assertFalse(result.success)
        assertTrue(result.failure.orEmpty().contains("ILLEGAL_STATE"))
        assertFalse(result.failure.orEmpty().contains("private exception text"))
        val failed = result.transitions.first { it.organId == "test.terminal_failure" }
        assertEquals(IllegalStateException::class.java.name, failed.evidence["failure_class"])
        assertEquals("[REDACTED]", failed.evidence["failure_message"])
        assertFalse(failed.evidence["failure_stack"].isNullOrBlank())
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
    @Test
    fun `critical host pressure selects local cognitive route and reports outcome to Nano`() = runBlocking {
        val snapshot = object : ai.friday.assistant.model.ResourceSnapshot {
            override val availableMemoryMb = 128L
            override val cpuLoadPercent = 90.0
            override val thermalLevel = 2
            override val batteryPercent = 35
            override val isCharging = false
            override val isLowMemory = true
        }
        val recorded = mutableListOf<Triple<String, Boolean, Long>>()
        val algorithm = UnifiedProcessAlgorithm(
            cognitiveProcess = { request ->
                assertFalse("critical host pressure must not wake the neural backend", request.allowLocalModelWake)
            },
            localExpression = { "Resource-safe local reply." },
            resourceSnapshotProvider = { snapshot },
            workloadOutcomeRecorder = { organ, success, latency -> recorded += Triple(organ, success, latency) }
        )

        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest(
                text = "Keep talking while memory is low",
                sessionContext = null,
                interlocutor = null,
                allowLocalModelWake = true,
                sendBlock = { throw AssertionError("critical pressure route must not send to the model") }
            )
        )

        assertTrue(result.success)
        assertEquals("Resource-safe local reply.", result.replyText)
        assertTrue(result.transitions.any { it.organId == "cognition.resource_conservative" })
        assertTrue(recorded.any { it.first == "cognition.resource_conservative" && it.second })
    }


    @Test
    fun `repeated event types are allowed while the transition budget bounds loops`() = runBlocking {
        var repetitions = 0
        val algorithm = UnifiedProcessAlgorithm(cognitiveProcess = {})
        algorithm.register(object : UnifiedProcessAlgorithm.Organ {
            override val id = "test.repeat-entry"
            override val priority = 200.0
            override fun accepts(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = event.type == UnifiedProcessAlgorithm.ProcessEvent.COGNITION_REQUIRED
            override suspend fun execute(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = UnifiedProcessAlgorithm.OrganResult(
                next = listOf(UnifiedProcessAlgorithm.ProcessEvent("test.repeat"))
            )
        })
        algorithm.register(object : UnifiedProcessAlgorithm.Organ {
            override val id = "test.repeat-handler"
            override val priority = 10.0
            override fun accepts(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ) = event.type == "test.repeat"
            override suspend fun execute(
                event: UnifiedProcessAlgorithm.ProcessEvent,
                context: UnifiedProcessAlgorithm.ProcessContext
            ): UnifiedProcessAlgorithm.OrganResult {
                repetitions++
                return UnifiedProcessAlgorithm.OrganResult(
                    next = if (repetitions < 3) listOf(event) else emptyList()
                )
            }
        })

        val result = algorithm.processTurn(
            UnifiedProcessAlgorithm.TurnRequest("iterate", null, null, true, {})
        )

        assertTrue(result.success)
        assertEquals(3, repetitions)
        assertEquals(3, result.transitions.count { it.event == "test.repeat" })
    }
}
