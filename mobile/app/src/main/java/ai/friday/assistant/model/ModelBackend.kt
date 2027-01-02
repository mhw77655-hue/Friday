package ai.friday.assistant.model

import ai.friday.assistant.env.ModelProviderType

/**
 * ModelBackend — the load/generate/unload contract that every inference
 * backend must implement.
 *
 * This is THE single model-loading mechanism in the app. ModelManager owns
 * model lifecycle on top of it and never owns a parallel loader. The selected
 * offline AArch64 assembly worker and the in-memory test double satisfy the
 * same [ModelBackendContractTest] suite, unmodified.
 *
 * Contract axioms (all enforced by [ModelBackendContractTest]):
 *  - [loadModel] returns a fresh, distinct [ModelHandle] per successful call
 *  - [generate] on a handle that is not currently loaded THROWS and never
 *    silently succeeds
 *  - [unloadModel] invalidates the handle: `isLoaded(handle)` is false after
 */
/**
 * Optional identity and process-lifecycle hooks for a backend hosted by
 * InferenceService. The service depends on these small contracts, never on a
 * concrete engine implementation.
 */
interface ModelBackendIdentity {
    val backendId: String
}

interface ModelBackendLifecycle {
    /** Release all native handles/processes owned by this backend instance. */
    fun closeAll()
}

interface ModelBackend {

    /** Load a whole model context and return its handle. */
    suspend fun loadModel(config: ModelBackendConfig): ModelHandle

    /** Generate a single completion for [prompt] against a loaded handle. */
    suspend fun generate(handle: ModelHandle, prompt: String): String

    /** Per-request generation options; legacy backends safely retain their defaults. */
    suspend fun generate(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): String = generate(handle, prompt)

    /** Free the model context behind [handle]; afterwards the handle is dead. */
    suspend fun unloadModel(handle: ModelHandle)

    /** Whether [handle] is currently loaded by this backend. */
    fun isLoaded(handle: ModelHandle): Boolean

    /**
     * Whether [handle] names a REAL, usable model rather than a typed gap for
     * an absent dependency.
     *
     * A backend whose dependency is down does not throw out of [loadModel]: the
     * absence is DATA, carried by a handle that names the gap. Such a handle is
     * still "loaded" (so a booked turn can be answered with a plain-language
     * line) but is NOT available, so the lifecycle authority never caches it as
     * a warm tier and the next request tries again. Backends with no gap state
     * keep the default: every handle they return is available.
     */
    fun isAvailable(handle: ModelHandle): Boolean = true

    /**
     * Return the backend-resolved identity, not merely the caller's logical alias.
     * Backends that resolve aliases or imported handles should override this.
     */
    fun resolvedModelId(handle: ModelHandle): String? =
        handle.modelId.takeIf { isLoaded(handle) && isAvailable(handle) }

    /** A privacy-bounded explanation when a typed handle is loaded but not usable. */
    fun unavailableReason(handle: ModelHandle): String? = null
}

/**
 * Optional capability for native model backends that can return final-normalised
 * hidden states without generating tokens. Callers must not assume every backend
 * supports this capability.
 */
interface PointEmbeddingModelBackend {
    suspend fun embedPoints(handle: ModelHandle, texts: List<String>): List<FloatArray>
}

data class ModelEmbeddingBatch(
    val modelId: String,
    val vectors: List<FloatArray>
)

/**
 * The ordinary answer a turn gets when the local model runtime is unavailable.
 *
 * This is deliberately a sentence, not an exception or silence: a dependency
 * that is down is data, and the person on the phone is owed plain words about
 * what cannot happen yet and why.
 */
const val MODEL_SERVER_UNREACHABLE_REPLY: String =
    "My offline model runtime is unavailable or a supported resident model is not installed. I am still here; " +
        "import a GGUF supported by Friday's bundled offline inference runtime and I can retry."

/**
 * Configuration for a model load. [modelPath] is the on-device model file the
 * offline backend will load. [providerType] remains for compatibility with
 * non-human/machine-side adapters; the Friday human runtime does not route
 * conversation through remote providers.
 */
data class ModelBackendConfig(
    val modelId: String,
    val modelPath: String? = null,
    val providerType: ModelProviderType? = null,
    val params: Map<String, String> = emptyMap(),
    /** The lifecycle tier requesting this load; model IDs alone cannot reveal it for imported GGUFs. */
    val tier: ModelTier? = null
)

/**
 * Opaque handle to a loaded model context. [id] is unique per [ModelBackend.loadModel]
 * call; [modelId] is the logical model identifier it was loaded for.
 */
data class ModelHandle(
    val id: Long,
    val modelId: String
)

/**
 * A typed local-inference failure. Non-retryable admission/runtime failures
 * must not be retried repeatedly or represented as generated neural text.
 */
class ModelGenerationFailure(
    val code: String,
    message: String,
    val retryable: Boolean = false,
    cause: Throwable? = null
) : IllegalStateException(message, cause)
