package ai.friday.assistant.model

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Honest typed gap for an on-device model. Friday's selected large-model
 * execution is hosted by Strata; this backend keeps the lifecycle contract
 * intact without pretending the handset has a resident inference engine.
 */
class UnavailableModelBackend(
    private val reason: String = "No on-device model runtime is configured. Use Friday's authenticated Strata host for model inference."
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
