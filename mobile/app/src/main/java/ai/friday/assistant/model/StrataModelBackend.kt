package ai.friday.assistant.model

import ai.friday.assistant.cloud.CloudResult
import ai.friday.assistant.cloud.StrataCloudProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * ModelBackend contract backed by Friday's configured Strata host. Model
 * weights and expert paging live on the cloud host; Android owns only opaque
 * turn handles and never loads the model into handset RAM.
 */
class StrataModelBackend(
    private val provider: StrataCloudProvider
) : ModelBackend {
    private val nextId = AtomicLong(1L)
    private val handles = ConcurrentHashMap<ModelHandle, Boolean>()

    val isConfigured: Boolean get() = provider.isConfigured

    override suspend fun loadModel(config: ModelBackendConfig): ModelHandle {
        val handle = ModelHandle(nextId.getAndIncrement(), config.modelId)
        val verified = withContext(Dispatchers.IO) { provider.verifyConnection() == null }
        handles[handle] = verified
        return handle
    }

    override suspend fun generate(handle: ModelHandle, prompt: String): String = withContext(Dispatchers.IO) {
        val available = handles[handle]
            ?: throw IllegalStateException("Strata model handle is not loaded.")
        if (!available) throw IllegalStateException("Strata cloud inference is not configured.")
        when (val result = provider.generate(prompt)) {
            is CloudResult.Success -> result.text
            is CloudResult.Failure -> throw IllegalStateException(result.reason)
        }
    }

    override suspend fun unloadModel(handle: ModelHandle) {
        handles.remove(handle)
    }

    override fun isLoaded(handle: ModelHandle): Boolean = handles.containsKey(handle)

    override fun isAvailable(handle: ModelHandle): Boolean = handles[handle] == true
}
