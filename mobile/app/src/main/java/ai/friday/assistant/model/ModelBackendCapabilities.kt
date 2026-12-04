package ai.friday.assistant.model

import kotlinx.coroutines.flow.Flow

/**
 * Versioned, evidence-backed capabilities exposed by an inference backend.
 *
 * The descriptor is deliberately orthogonal: streaming does not imply native
 * cancellation, structured tool events, session reuse, or memory controls.
 * Backends must advertise only features they implement and can verify.
 */
data class ModelBackendCapabilities(
    val contractVersion: Int = CURRENT_CONTRACT_VERSION,
    val supported: Set<ModelBackendCapability> = emptySet()
) {
    init {
        require(contractVersion > 0) { "Capability contract version must be positive." }
    }

    fun supports(capability: ModelBackendCapability): Boolean =
        capability in supported

    companion object {
        const val CURRENT_CONTRACT_VERSION: Int = 1

        /** Honest descriptor for legacy backends with no negotiated extensions. */
        val LEGACY: ModelBackendCapabilities =
            ModelBackendCapabilities(supported = emptySet())
    }
}

/** Capabilities are independent; a backend reports only the ones it truly supports. */
enum class ModelBackendCapability {
    STREAMING,
    NATIVE_CANCELLATION,
    SESSION_REUSE,
    STRUCTURED_REASONING_EVENTS,
    TOOL_CALL_EVENTS,
    MODEL_INTROSPECTION,
    MEMORY_BUDGET_CONTROL,
    RUNTIME_DIAGNOSTICS
}

/** Optional capability discovery; existing ModelBackend implementations remain source-compatible. */
interface ModelBackendCapabilityProvider {
    fun capabilities(): ModelBackendCapabilities
}

/**
 * Optional streaming surface. Flow provides ordered, back-pressured delivery.
 *
 * Cancelling collection always cancels the caller's collection. The backend may
 * advertise NATIVE_CANCELLATION only when that cancellation also stops the
 * underlying native generation rather than merely abandoning its output.
 */
interface StreamingModelBackend : ModelBackend, ModelBackendCapabilityProvider {
    fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent>
}

/**
 * Ordered events emitted by a streaming backend.
 *
 * sequence starts at zero for each generation and increases by one for every
 * event. Exactly one terminal event (Completed or Failed) ends a successful
 * stream; a thrown Flow exception remains available for transport/runtime
 * failures that prevent a terminal event from being delivered.
 */
sealed interface GenerationEvent {
    val sequence: Long

    data class TextDelta(
        override val sequence: Long,
        val text: String
    ) : GenerationEvent

    data class ReasoningDelta(
        override val sequence: Long,
        val text: String
    ) : GenerationEvent

    data class ToolCall(
        override val sequence: Long,
        val callId: String,
        val name: String,
        /** Complete JSON argument payload; consumers must not execute partial JSON. */
        val argumentsJson: String
    ) : GenerationEvent

    data class Completed(
        override val sequence: Long,
        val finishReason: String
    ) : GenerationEvent

    data class Failed(
        override val sequence: Long,
        val code: String,
        val message: String,
        val retryable: Boolean = false
    ) : GenerationEvent
}
