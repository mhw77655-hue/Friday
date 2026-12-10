package ai.friday.assistant.model

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Test-only backend that preserves a typed loaded handle while explicitly
 * reporting that no model runtime is available. Production uses the isolated
 * Nano-aware AArch64 backend instead.
 */
internal class UnavailableModelBackend(
    private val unavailableReasonText: String? = null
) : ModelBackend {
    private val nextId = AtomicLong(0)
    private val loaded = ConcurrentHashMap.newKeySet<ModelHandle>()

    override suspend fun loadModel(config: ModelBackendConfig): ModelHandle =
        ModelHandle(nextId.incrementAndGet(), config.modelId).also { loaded += it }

    override suspend fun generate(handle: ModelHandle, prompt: String): String {
        throw IllegalStateException("The test backend has no available model runtime.")
    }

    override suspend fun unloadModel(handle: ModelHandle) {
        loaded.remove(handle)
    }

    override fun isLoaded(handle: ModelHandle): Boolean = handle in loaded

    override fun isAvailable(handle: ModelHandle): Boolean = false

    override fun unavailableReason(handle: ModelHandle): String? = unavailableReasonText
}
