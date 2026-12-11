package ai.friday.assistant.model

import java.util.concurrent.ConcurrentHashMap

/**
 * Carries the concrete backend-resolved model identity across the process
 * boundary without replacing ModelHandle.modelId, which remains the caller's
 * logical alias.
 */
internal class ResolvedModelIdentityStore {
    private val identities = ConcurrentHashMap<ModelHandle, String>()

    fun record(handle: ModelHandle, resolvedModelId: String?): Boolean {
        val identity = resolvedModelId?.takeIf { it.isNotBlank() }
        if (identity == null) {
            identities.remove(handle)
            return false
        }
        identities[handle] = identity
        return true
    }

    fun resolve(handle: ModelHandle): String? = identities[handle]

    fun remove(handle: ModelHandle) {
        identities.remove(handle)
    }

    fun clear() {
        identities.clear()
    }
}
