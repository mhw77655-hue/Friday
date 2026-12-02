package ai.friday.assistant.model

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Honest typed gap for Friday's human-side inference seam.
 *
 * This backend is intentionally model-free and offline. The machine-side
 * Strata backend is a separate resource and must never be injected into the
 * human conversation runtime. Replace this seam only with Friday's own
 * independently implemented native inference engine after it passes tests.
 */
class UnavailableModelBackend(
    private val reason: String = "Friday's offline human-side model runtime is not installed in this build. Local identity, memory, continuity and capabilities remain available."
) : ModelBackend {
    private val nextId = AtomicLong(1L)
    private val handles = ConcurrentHashMap<ModelHandle, Boolean>()

    override suspend fun loadModel(config: ModelBackendConfig): ModelHandle =
        ModelHandle(nextId.getAndIncrement(), config.modelId).also { handles[it] = false }

    override suspend fun generate(handle: ModelHandle, prompt: String): String {
        if (!handles.containsKey(handle)) throw IllegalStateException("Model handle is not loaded.")
        throw IllegalStateException(reason)
    }

    override suspend fun unloadModel(handle: ModelHandle) {
        handles.remove(handle)
    }

    override fun isLoaded(handle: ModelHandle): Boolean = handles.containsKey(handle)

    override fun isAvailable(handle: ModelHandle): Boolean = false
}
