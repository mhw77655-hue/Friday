package ai.friday.assistant.env

import android.content.Context
import ai.friday.assistant.humancore.store.FileStorage
import ai.friday.assistant.model.ModelManager
import ai.friday.assistant.runtime.RuntimeBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * LiquidEnvironmentManager — authoritative owner of the currently active environment.
 *
 * Responsibilities:
 * - Register, load, persist environments
 * - Validate environments
 * - Activate/deactivate environments
 * - Switch environments without app restart
 * - Expose active environment state
 * - Create isolated runtime context
 * - Coordinate ModelManager, RuntimeBinder, permissions, tools, memory, network, sync, latency, offline, UI, safety
 * - Emit environment lifecycle events
 *
 * The UI must NEVER directly manipulate environment configuration.
 * Uses repository/domain architecture with single source of truth.
 */
class LiquidEnvironmentManager(
    private val context: Context,
    private val fileStorage: FileStorage,
    private val modelManager: ModelManager,
    private val runtimeBinder: RuntimeBinder,
    private val scope: CoroutineScope
) {
    private val repository = EnvironmentRepository(fileStorage)

    // Active environment state
    private val _activeEnvironment = MutableStateFlow<EnvironmentProfile?>(null)
    val activeEnvironment = _activeEnvironment.asStateFlow()

    // All available environments
    private val _availableEnvironments = MutableStateFlow<List<EnvironmentProfile>>(emptyList())
    val availableEnvironments = _availableEnvironments.asStateFlow()

    // Lifecycle events for UI/reactivity
    private val _lifecycleEvents = MutableSharedFlow<EnvironmentLifecycleEvent>(extraBufferCapacity = 10)
    val lifecycleEvents = _lifecycleEvents.asSharedFlow()

    // Current activation job (for cancellation)
    private var activationJob: kotlinx.coroutines.Job? = null

    /** Initialize: load profiles, restore last active, apply it */
    suspend fun initialize() {
        val allProfiles = repository.loadProfiles()
        val profiles = humanRuntimeProfiles(allProfiles)
        _availableEnvironments.value = profiles

        val storedActiveId = repository.loadActiveProfileId()
        val storedProfile = allProfiles.firstOrNull { it.id == storedActiveId }
        // Friday's human runtime never selects a network-backed model. If an
        // older install persisted a cloud/remote conversation environment, move
        // the human runtime back to its local profile; network services remain
        // available only through the separate machine-side engineering layer.
        val activeId = resolveInitialEnvironmentId(storedActiveId, storedProfile)
        val targetProfile = profiles.find { it.id == activeId }
            ?: profiles.first { it.id == "local-on-device" }

        activate(targetProfile)
    }

    /** Register a new custom profile */
    suspend fun register(profile: EnvironmentProfile): Result<Unit> {
        if (!isHumanRuntimeProfile(profile)) {
            return Result.failure(
                UnsupportedOperationException(
                    "Network-backed environments cannot be registered as part of Friday's human runtime."
                )
            )
        }
        return try {
        validate(profile)
        val current = _availableEnvironments.value
        val updated = current.filter { it.id != profile.id } + profile
        _availableEnvironments.value = updated
        repository.saveProfiles(updated)
        Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Activate an environment by profile */
    suspend fun activate(profile: EnvironmentProfile): Result<Unit> {
        // Human Friday is network-independent. Cloud and remote-Friday models
        // are not valid providers for this runtime; engineering uses its own
        // explicitly networked research/build router.
        if (!isHumanRuntimeProvider(profile.provider)) {
            return Result.failure(
                UnsupportedOperationException(
                    "Network-backed models belong to Friday's machine-side engineering layer, not her human runtime."
                )
            )
        }
        // Cancel any in-flight activation
        activationJob?.cancel()

        activationJob = scope.launch {
            _lifecycleEvents.emit(EnvironmentLifecycleEvent.Activating(profile.id))

            try {
                // 1. Deactivate current if different
                _activeEnvironment.value?.let { current ->
                    if (current.id != profile.id) {
                        deactivateInternal(current)
                    }
                }

                // 2. Validate profile is available
                val available = _availableEnvironments.value
                val target = available.find { it.id == profile.id }
                    ?: throw IllegalStateException("Profile ${profile.id} not registered")

                // 3. Apply the environment
                val result = applyEnvironment(target)

                if (result.isSuccess) {
                    _activeEnvironment.value = target
                    repository.saveActiveProfileId(target.id)
                    _lifecycleEvents.emit(EnvironmentLifecycleEvent.Active(target))
                } else {
                    throw result.exceptionOrNull() ?: IllegalStateException("Activation failed")
                }
            } catch (e: Exception) {
                _lifecycleEvents.emit(EnvironmentLifecycleEvent.Failed(profile.id, e))
                // Try to restore previous
                _activeEnvironment.value?.let { restore(it) }
            }
        }

        activationJob?.join()
        return Result.success(Unit)
    }

    /** Delete a custom profile (built-ins are immutable) */
    suspend fun delete(profileId: String): Result<Unit> = try {
        val profile = _availableEnvironments.value.find { it.id == profileId }
            ?: return Result.failure(IllegalArgumentException("Profile not found: $profileId"))
        if (profile.isBuiltIn) return Result.failure(IllegalArgumentException("Built-in profiles cannot be deleted"))
        if (_activeEnvironment.value?.id == profileId) {
            // Fall back to the safe built-in before removing the active profile
            activate("safe")
        }
        val updated = _availableEnvironments.value.filterNot { it.id == profileId }
        _availableEnvironments.value = updated
        repository.saveProfiles(updated)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Activate by ID */
    suspend fun activate(profileId: String): Result<Unit> {
        val profile = _availableEnvironments.value.find { it.id == profileId }
            ?: return Result.failure(IllegalArgumentException("Profile not found: $profileId"))
        return activate(profile)
    }

    /** Deactivate current environment */
    suspend fun deactivate() {
        _activeEnvironment.value?.let { deactivateInternal(it) }
        _activeEnvironment.value = null
        _lifecycleEvents.emit(EnvironmentLifecycleEvent.Deactivated)
    }

    /** Switch to next environment in list (for quick cycling) */
    suspend fun cycleNext(): Result<Unit> {
        val current = _activeEnvironment.value
        val available = _availableEnvironments.value
        val currentIndex = available.indexOfFirst { it.id == current?.id }
        val nextIndex = if (currentIndex >= 0) (currentIndex + 1) % available.size else 0
        return activate(available[nextIndex])
    }

    private suspend fun applyEnvironment(profile: EnvironmentProfile): Result<Unit> = try {
        // 1. Switch ModelManager provider
        modelManager.switchProvider(profile.provider, profile.modelSource)

        // 2. Attach RuntimeBinder to appropriate runtime
        when (profile.provider) {
            ModelProviderType.REMOTE_FRIDAY -> {
                runtimeBinder.attachToRemote(profile.modelSource)
            }
            ModelProviderType.LLAMA_CPP, ModelProviderType.OLLAMA -> {
                runtimeBinder.attachLocal(profile.modelSource)
            }
            else -> {
                runtimeBinder.detach()
            }
        }

        // 3. Retain Friday's independent memory policy
        // Friday's cognitive composition owns memory policy independently of provider switches.

        // 4. Apply permission policy (affects DecisionGate)
        // This is a conceptual hook - DecisionGate reads from environment
        // Friday's permission gate consumes the active profile.

        // 5. Configure available tools
        // Capability availability is evaluated by Friday's capability fabric.

        // 6. Apply sync behavior (affects ObsidianSync)
        // Sync policy is handled by the repository/continuity layer.

        // 7. Apply latency preference (affects LatencyLayer)
        // latencyLayer.setLatencyPreference(profile.latencyPreference)

        // 8. Apply offline behavior
        // Offline behaviour belongs to Friday's host/resource policy.

        // 9. Apply UI behavior (emitted via lifecycle event for UI to react)

        // 10. Apply safety restrictions
        // Safety restrictions remain in the local authorization path.

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun deactivateInternal(profile: EnvironmentProfile) {
        // Cleanup: detach runtime, flush pending sync, etc.
        runtimeBinder.detach()
    }

    private fun restore(profile: EnvironmentProfile) {
        scope.launch { applyEnvironment(profile) }
    }

    private fun validate(profile: EnvironmentProfile) {
        require(profile.id.isNotBlank()) { "Profile ID cannot be blank" }
        require(profile.label.isNotBlank()) { "Profile label cannot be blank" }
        if (profile.provider != ModelProviderType.NONE && profile.provider != ModelProviderType.HEURISTIC) {
            require(profile.modelSource is ModelSource.Remote || profile.modelSource is ModelSource.Local) {
                "Model source required for provider ${profile.provider}"
            }
        }
    }
}

/** Environment lifecycle events */
sealed interface EnvironmentLifecycleEvent {
    data class Activating(val profileId: String) : EnvironmentLifecycleEvent
    data class Active(val profile: EnvironmentProfile) : EnvironmentLifecycleEvent
    data class Deactivating(val profileId: String) : EnvironmentLifecycleEvent
    object Deactivated : EnvironmentLifecycleEvent
    data class Failed(val profileId: String, val error: Throwable) : EnvironmentLifecycleEvent
}

/**
 * Network-backed model providers are reserved for Friday's machine-side
 * engineering layer. The human environment manager exposes only local organs.
 */
internal fun isHumanRuntimeProvider(provider: ModelProviderType): Boolean =
    provider != ModelProviderType.CLOUD && provider != ModelProviderType.REMOTE_FRIDAY

/**
 * The human runtime accepts only local model sources. A provider label alone
 * is insufficient: Ollama and llama-server can both be pointed at remote hosts.
 */
internal fun isHumanRuntimeModelSource(provider: ModelProviderType, source: ModelSource): Boolean =
    when (provider) {
        ModelProviderType.CLOUD, ModelProviderType.REMOTE_FRIDAY -> false
        ModelProviderType.HEURISTIC, ModelProviderType.NONE -> source is ModelSource.None
        ModelProviderType.LLAMA_CPP, ModelProviderType.OLLAMA ->
            source is ModelSource.Local && isLoopbackOrFilePath(source.path)
    }

internal fun isHumanRuntimeProfile(profile: EnvironmentProfile): Boolean =
    isHumanRuntimeProvider(profile.provider) &&
        isHumanRuntimeModelSource(profile.provider, profile.modelSource)

internal fun humanRuntimeProfiles(profiles: List<EnvironmentProfile>): List<EnvironmentProfile> =
    profiles.filter(::isHumanRuntimeProfile)

private fun isLoopbackOrFilePath(path: String): Boolean {
    val value = path.trim()
    if (value.isEmpty()) return false
    if (value.startsWith("/") || value.startsWith("./") || value.startsWith("../") ||
        value.startsWith("file:", ignoreCase = true)
    ) return true

    val uri = runCatching {
        java.net.URI(if (value.contains("://")) value else "http://$value")
    }.getOrNull() ?: return false
    val host = uri.host?.removeSurrounding("[", "]") ?: return false
    return host.equals("localhost", ignoreCase = true) ||
        host == "127.0.0.1" ||
        host == "::1"
}

/**
 * Resolve the human runtime's persisted environment. Explicit local profiles
 * survive restart; legacy cloud/remote selections are migrated to the local
 * human runtime because external network intelligence is machine-side only.
 */
internal fun resolveInitialEnvironmentId(
    storedActiveId: String?,
    storedProfile: EnvironmentProfile?
): String = when {
    storedProfile != null && !isHumanRuntimeProfile(storedProfile) -> "local-on-device"
    storedActiveId != null -> storedActiveId
    else -> "local-on-device"
}
