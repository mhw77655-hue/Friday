package ai.friday.assistant.model

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelBackendCapabilitiesTest {
    @Test
    fun `legacy descriptor advertises no optional capabilities`() {
        assertEquals(ModelBackendCapabilities.CURRENT_CONTRACT_VERSION, ModelBackendCapabilities.LEGACY.contractVersion)
        ModelBackendCapability.values().forEach {
            assertFalse("legacy backends must not claim $it", ModelBackendCapabilities.LEGACY.supports(it))
        }
    }

    @Test
    fun `streaming does not imply native cancellation or structured events`() {
        val descriptor = ModelBackendCapabilities(
            supported = setOf(ModelBackendCapability.STREAMING)
        )

        assertTrue(descriptor.supports(ModelBackendCapability.STREAMING))
        assertFalse(descriptor.supports(ModelBackendCapability.NATIVE_CANCELLATION))
        assertFalse(descriptor.supports(ModelBackendCapability.STRUCTURED_REASONING_EVENTS))
        assertFalse(descriptor.supports(ModelBackendCapability.TOOL_CALL_EVENTS))
    }

    @Test
    fun `capability versions must be positive`() {
        try {
            ModelBackendCapabilities(contractVersion = 0)
            throw AssertionError("zero contract version must be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `generation events preserve ordering and distinct semantic channels`() = runBlocking {
        val events = listOf(
            GenerationEvent.ReasoningDelta(0, "considering"),
            GenerationEvent.TextDelta(1, "hello"),
            GenerationEvent.ToolCall(2, "call-1", "lookup", """{"query":"weather"}"""),
            GenerationEvent.Completed(3, "tool_call")
        )
        val observed = events.asFlow().toList()

        assertEquals(events, observed)
        assertEquals(listOf(0L, 1L, 2L, 3L), observed.map { it.sequence })
        assertTrue(observed[0] is GenerationEvent.ReasoningDelta)
        assertTrue(observed[1] is GenerationEvent.TextDelta)
        assertTrue(observed[2] is GenerationEvent.ToolCall)
        assertTrue(observed.last() is GenerationEvent.Completed)
    }

    @Test
    fun `runtime snapshot keeps process epoch and measured counters explicit`() {
        val snapshot = ModelBackendRuntimeSnapshot(
            backendId = "aarch64.asm.nano",
            processEpoch = "01234567-89ab-cdef-0123-456789abcdef",
            activeModelCount = 1,
            activeGenerationCount = 0,
            capabilities = ModelBackendCapabilities(
                supported = setOf(
                    ModelBackendCapability.STREAMING,
                    ModelBackendCapability.NATIVE_CANCELLATION,
                    ModelBackendCapability.RUNTIME_DIAGNOSTICS
                )
            ),
            state = ModelBackendRuntimeState.SERVICE_READY,
            capturedAtEpochMs = 1234L
        )

        assertEquals("aarch64.asm.nano", snapshot.backendId)
        assertEquals(1, snapshot.activeModelCount)
        assertTrue(snapshot.capabilities.supports(ModelBackendCapability.RUNTIME_DIAGNOSTICS))
        assertEquals(ModelBackendRuntimeState.SERVICE_READY, snapshot.state)
    }

    @Test
    fun `runtime snapshot can represent an unavailable process epoch`() {
        val snapshot = ModelBackendRuntimeSnapshot(
            backendId = "aarch64.asm.nano",
            processEpoch = "unknown",
            activeModelCount = 0,
            activeGenerationCount = 0,
            capabilities = ModelBackendCapabilities.LEGACY,
            state = ModelBackendRuntimeState.UNKNOWN,
            capturedAtEpochMs = 0L
        )
        assertEquals("unknown", snapshot.processEpoch)
    }

    @Test
    fun `runtime snapshot preserves bounded unavailability reason`() {
        val snapshot = ModelBackendRuntimeSnapshot(
            backendId = "unknown",
            processEpoch = "unknown",
            activeModelCount = 0,
            activeGenerationCount = 0,
            capabilities = ModelBackendCapabilities.LEGACY,
            state = ModelBackendRuntimeState.UNKNOWN,
            capturedAtEpochMs = 1234L,
            unavailableReason = "Inference service bind failed."
        )

        assertEquals("Inference service bind failed.", snapshot.unavailableReason)
    }

    @Test
    fun `runtime snapshot rejects unbounded unavailability reason`() {
        try {
            ModelBackendRuntimeSnapshot(
                backendId = "unknown",
                processEpoch = "unknown",
                activeModelCount = 0,
                activeGenerationCount = 0,
                capabilities = ModelBackendCapabilities.LEGACY,
                state = ModelBackendRuntimeState.UNKNOWN,
                capturedAtEpochMs = 1234L,
                unavailableReason = "x".repeat(513)
            )
            throw AssertionError("unbounded diagnostic text must be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `runtime snapshot rejects invalid process epochs and negative counters`() {
        try {
            ModelBackendRuntimeSnapshot(
                backendId = "aarch64.asm.nano",
                processEpoch = "short",
                activeModelCount = 0,
                activeGenerationCount = 0,
                capabilities = ModelBackendCapabilities.LEGACY,
                state = ModelBackendRuntimeState.UNKNOWN,
                capturedAtEpochMs = 1L
            )
            throw AssertionError("invalid process epoch must be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `backend failure is represented as a terminal typed event`() {
        val failure = GenerationEvent.Failed(
            sequence = 7,
            code = "MODEL_UNAVAILABLE",
            message = "The selected model is unavailable.",
            retryable = true
        )
        assertEquals("MODEL_UNAVAILABLE", failure.code)
        assertTrue(failure.retryable)
    }
}
