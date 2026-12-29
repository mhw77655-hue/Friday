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
    RUNTIME_DIAGNOSTICS,
    PER_REQUEST_GENERATION_OPTIONS,
    POINT_EMBEDDINGS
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
data class ModelGenerationOptions(
    val maxTokens: Int? = null
) {
    init {
        require(maxTokens == null || maxTokens in 1..8192) {
            "maxTokens must be null or in 1..8192."
        }
    }

    companion object {
        val DEFAULT = ModelGenerationOptions()
    }
}

/** Optional streaming surface. Flow provides ordered, back-pressured delivery. */
interface StreamingModelBackend : ModelBackend, ModelBackendCapabilityProvider {
    fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent>

    /** Per-request overrides; legacy streaming backends retain their loaded defaults. */
    fun generateStream(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): Flow<GenerationEvent> = generateStream(handle, prompt)
}

/** Runtime state reported by the isolated inference process, not inferred from UI state. */
enum class ModelBackendRuntimeState { SERVICE_READY, SERVICE_DEGRADED, UNKNOWN }

/**
 * A point-in-time snapshot from the process that owns native handles.
 * A new processEpoch invalidates every handle from the previous service instance.
 */
data class ModelBackendRuntimeSnapshot(
    val backendId: String,
    val processEpoch: String,
    val activeModelCount: Int,
    val activeGenerationCount: Int,
    val capabilities: ModelBackendCapabilities,
    val state: ModelBackendRuntimeState,
    val capturedAtEpochMs: Long,
    /** Local-only explanation for a degraded or unreachable inference process. */
    val unavailableReason: String? = null,
    /** Native POINT requests currently executing in the isolated inference process. */
    val activePointEmbeddingCount: Int = 0,
    /** Real /proc measurements from the native worker child, when one is loaded. */
    val workerTelemetry: WorkerProcessTelemetrySnapshot? = null
) {
    init {
        require(backendId.matches(Regex("[a-z][a-z0-9._-]{0,63}")))
        require(processEpoch == "unknown" || processEpoch.matches(Regex("[A-Za-z0-9-]{16,64}")) )
        require(activeModelCount >= 0 && activeGenerationCount >= 0 && activePointEmbeddingCount >= 0)
        require(capturedAtEpochMs >= 0L)
        require(unavailableReason == null || unavailableReason.length <= 512)
    }
}

/** Optional diagnostics surface; callers must treat unavailable snapshots as UNKNOWN. */
interface ModelBackendRuntimeDiagnostics {
    suspend fun runtimeSnapshot(): ModelBackendRuntimeSnapshot
}

/**
 * Ordered events emitted by a streaming backend.
 *
 * sequence starts at zero for each generation and increases by one for every
 * event. Exactly one terminal event (Completed or Failed) ends a stream.
 * Completed is successful only when [ModelGenerationFinishReason.isSuccessful]
 * accepts its finishReason; cancellation and unknown worker stop codes are not
 * successful neural output. A thrown Flow exception remains available for
 * transport/runtime failures that prevent a terminal event from being delivered.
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


/**
 * Canonical successful terminal reasons emitted by Friday's pinned AArch64 worker.
 * Unknown stop codes and resource/runtime failures must never be counted as
 * successful inference or used to update the last-neural-model identity.
 */
object ModelGenerationFinishReason {
    const val EOS = "eos"
    const val MAX_TOKENS = "max_tokens"
    const val CONTEXT_FULL = "context_full"
    const val CANCELLED = "cancelled"

    fun isSuccessful(reason: String): Boolean =
        reason == EOS || reason == MAX_TOKENS || reason == CONTEXT_FULL
}
