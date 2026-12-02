package ai.friday.assistant.model

import android.content.Context
import ai.friday.assistant.env.EnvironmentProfile
import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.env.ModelSource
import ai.friday.assistant.model.adapters.HeuristicAdapter
import ai.friday.assistant.model.adapters.LlamaCppAdapter
import ai.friday.assistant.model.adapters.OllamaAdapter
import ai.friday.assistant.model.adapters.RemoteFridayAdapter
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Production model admission must use live Android resource telemetry. The
 * all-clear snapshot is retained only for context-free JVM construction.
 * Reuse one sampler so CPU deltas are meaningful across admission decisions.
 */
internal fun defaultModelResourceSnapshot(context: Context?): ResourceSnapshot =
    context?.let { AndroidResourceSnapshot(it.applicationContext) }
        ?: ResourceSnapshot.alwaysHealthy()

private fun defaultModelResourceGovernor(context: Context?): ResourceGovernor {
    // Reuse one sampler so CPU deltas remain meaningful across admissions.
    val snapshot = defaultModelResourceSnapshot(context)
    return ResourceGovernor(snapshotProvider = { snapshot })
}

/**
 * ModelManager — orchestrates model providers and delegates to the active adapter.
 * Provider-agnostic: HumanCore, LatencyLayer, and UI only talk to ModelManager.
 *
 * Since Stage 04 ModelManager is the SINGLE load/unload authority over the one
 * [ModelBackend], gated by the [ResourceGovernor]. [request] wakes an organ in
 * its tier (degrading down the ladder on DENY/DEGRADE_TO), [release] starts a
 * per-tier cooldown, and the auto-sweep unloads idle on-demand organs. The
 * legacy provider-profile API (load/unload envelopes, switch/configure) is
 * preserved for the Model Manager UI and env switching — the loading envelopes
 * delegate to the tiered path; they are NOT a parallel loading mechanism.
 */
class ModelManager(
    // Currently unused by every adapter (they derive their base URL from the
    // model source at configure time) — nullable so JVM tests can construct
    // the manager without an Android environment.
    private val context: Context?,
    private val scope: CoroutineScope,
    // The ONE model-loading contract. When absent, an AdapterModelBackend
    // bridges the pre-existing provider adapters — ModelManager never owns a
    // second, parallel loading path.
    private val backend: ModelBackend? = null,
    // Admission authority for every non-resident organ wake.
    private val resourceGovernor: ResourceGovernor = defaultModelResourceGovernor(context),
    // Idle time after release() before the sweep unloads an on-demand organ.
    private val cooldownMs: Long = 60_000L,
    // ADAPTER-MANIFEST: the load-time authority for adapter bytes. Consulted at
    // the single point every model load funnels through, so no load path can
    // bypass it; null keeps the pre-ADAPTER-MANIFEST behaviour byte-for-byte.
    private val adapterLoadGate: ai.friday.assistant.memory.provenance.AdapterLoadGate? = null,
    // Injected clock — deterministic cooldown tests advance it by hand.
    private val clock: () -> Long = { System.currentTimeMillis() },
    // LAUNCH-OLLAMA-DOWN: the nervous system's one surface. When a load returns
    // a typed gap (a dependency that is absent), the gap is reported HERE
    // exactly once per down-episode — not once per anchor retry — and the
    // recovery is recorded when a later load reaches the dependency. Null keeps
    // the pre-story behaviour: the typed gap still completes, it just is not
    // announced to a surface this manager does not own.
    private val failureSurface: ai.friday.assistant.failure.FailureSurface? = null,
    // Launch the background cooldown sweep on this manager's scope. Tests run
    // sweeps manually (autoSweep = false) to stay deterministic.
    private val autoSweep: Boolean = true,
    // NAE learns from real model-load outcomes; this callback stores aggregate
    // evidence only and cannot influence the current load's result.
    private val workloadOutcomeRecorder: ((String, Boolean, Long, Long) -> Unit)? = null,
    /** Optional authenticated cloud conversation provider; absent means CLOUD is unavailable. */
    private val cloudAdapter: ModelProvider? = null
) {
    // One down-episode, one entry: the flag is what makes "not one per retry"
    // true by construction rather than a property of the surface's dedupe.
    private val gapLock = Any()
    private var gapReported = false
    // Provider adapters
    private val llamaCppAdapter = LlamaCppAdapter(context)
    private val ollamaAdapter = OllamaAdapter(context)
    private val remoteFridayAdapter = RemoteFridayAdapter(context)
    private val heuristicAdapter = HeuristicAdapter()

    // All provider profiles known to the manager (one per adapter).
    private val providersByType: Map<ModelProviderType, ModelProvider> = mapOf(
        ModelProviderType.LLAMA_CPP to llamaCppAdapter,
        ModelProviderType.OLLAMA to ollamaAdapter,
        ModelProviderType.REMOTE_FRIDAY to remoteFridayAdapter,
        ModelProviderType.HEURISTIC to heuristicAdapter,
        ModelProviderType.NONE to heuristicAdapter
    ) + (cloudAdapter?.let { mapOf(ModelProviderType.CLOUD to it) } ?: emptyMap())

    // All model loading/unloading in the app flows through this one backend.
    private val modelBackend: ModelBackend = backend ?: AdapterModelBackend(providersByType)

    // ---------------------------------------------------------------------
    // Tiered lifecycle state (Stage 04): one loaded handle per cached tier,
    // a last-used stamp per tier for the cooldown sweep, and a single-flight
    // map so concurrent requests for the same tier share ONE in-flight load.
    // All access is guarded by lifecycleLock — critical sections are tiny and
    // non-suspending, so the sweep and concurrent requests stay race-free.
    // ---------------------------------------------------------------------
    private val cachedByTier = mutableMapOf<ModelTier, ModelHandle>()
    private val lastUsedMs = mutableMapOf<ModelTier, Long>()
    private val inflight = mutableMapOf<ModelTier, CompletableDeferred<ModelHandle>>()
    /** Active backend generations pin their model handle against reclamation. */
    private val activeGenerations = mutableMapOf<ModelTier, Int>()
    private val lifecycleLock = Any()

    // Available provider profiles for the Model Manager UI
    private val _availableProviders = MutableStateFlow<List<ModelProvider>>(
        listOfNotNull(llamaCppAdapter, ollamaAdapter, remoteFridayAdapter, cloudAdapter, heuristicAdapter)
    )
    val availableProviders = _availableProviders.asStateFlow()

    // Active provider state
    private val _activeProvider = MutableStateFlow<ModelProvider>(cloudAdapter ?: heuristicAdapter)
    val activeProvider = _activeProvider.asStateFlow()

    // Health aggregation
    private val _providerHealth = MutableStateFlow<ProviderHealth>(ProviderHealth(
        isHealthy = false,
        latencyMs = -1,
        modelLoaded = false,
        currentModel = if (cloudAdapter != null) "cloud-router (configured; unverified)" else null,
        error = if (cloudAdapter != null) "Cloud provider is configured; live connectivity has not yet been verified." else null
    ))
    val providerHealth = _providerHealth.asStateFlow()

    // Per-provider health (for the Model Manager list), refreshed via refreshHealth()
    private val _providerHealths = MutableStateFlow<Map<ModelProviderType, ProviderHealth>>(emptyMap())
    val providerHealths = _providerHealths.asStateFlow()

    // True while a health sweep is running
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    // Health check events
    private val _healthEvents = MutableSharedFlow<ProviderHealth>(extraBufferCapacity = 10)
    val healthEvents = _healthEvents.asSharedFlow()

    /** Switch active provider - called by EnvironmentManager on env switch */
    suspend fun switchProvider(
        type: ModelProviderType,
        modelSource: ModelSource,
        config: ProviderConfig = ProviderConfig.Default
    ): Result<Unit> = try {
        val newProvider = when (type) {
            ModelProviderType.LLAMA_CPP -> {
                llamaCppAdapter.configure(modelSource, config)
                llamaCppAdapter
            }
            ModelProviderType.OLLAMA -> {
                ollamaAdapter.configure(modelSource, config)
                ollamaAdapter
            }
            ModelProviderType.REMOTE_FRIDAY -> {
                remoteFridayAdapter.configure(modelSource, config)
                remoteFridayAdapter
            }
            ModelProviderType.HEURISTIC -> heuristicAdapter
            ModelProviderType.NONE -> heuristicAdapter
            ModelProviderType.CLOUD -> cloudAdapter ?: return Result.failure(
                UnsupportedOperationException("No authenticated cloud conversation provider is configured.")
            )
        }

        // Health check new provider before switching
        val health = newProvider.health()
        if (!health.isHealthy && type != ModelProviderType.HEURISTIC && type != ModelProviderType.NONE) {
            // Still switch but emit warning health
        }

        _activeProvider.value = newProvider
        _providerHealth.value = health
        _healthEvents.emit(health)

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Activate a provider by type (Model Manager UI) — keeps its last config. */
    suspend fun setActiveProvider(type: ModelProviderType): Result<Unit> {
        val provider = providersByType[type]
            ?: return Result.failure(IllegalArgumentException("Unknown provider: $type"))
        val config = provider.config ?: ProviderConfig.Default
        return switchProvider(type, defaultModelSource(type), config)
    }

    /** Reconfigure a provider without switching to it (Model Manager UI). */
    suspend fun configureProvider(type: ModelProviderType, config: ProviderConfig): Result<Unit> = try {
        when (type) {
            ModelProviderType.LLAMA_CPP -> llamaCppAdapter.configure(defaultModelSource(type), config)
            ModelProviderType.OLLAMA -> ollamaAdapter.configure(defaultModelSource(type), config)
            ModelProviderType.REMOTE_FRIDAY -> remoteFridayAdapter.configure(defaultModelSource(type), config)
            ModelProviderType.CLOUD -> return Result.failure(
                UnsupportedOperationException("Cloud credentials and model selection are managed in Friday Settings.")
            )
            else -> return Result.failure(IllegalArgumentException("Provider $type is not configurable"))
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Load a model on the given provider (Model Manager UI). */
    suspend fun loadModel(type: ModelProviderType, modelId: String): Result<Unit> {
        if (type == ModelProviderType.CLOUD) {
            val provider = cloudAdapter ?: return Result.failure(UnsupportedOperationException("No cloud provider is configured."))
            val loaded = provider.load(LoadRequest(modelId))
            return if (loaded.success) Result.success(Unit) else Result.failure(IllegalStateException(loaded.error ?: "Cloud provider is unavailable."))
        }
        if (type == ModelProviderType.HEURISTIC || type == ModelProviderType.NONE) {
            return Result.success(Unit) // the explicit local heuristic fallback has no model artifact
        }
        return try {
            request(roleForProvider(type), task = "loadModel", modelId = modelId, providerType = type)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Failed to load model"))
        }
    }

    /** Unload a model from the given provider (Model Manager UI). */
    suspend fun unloadModel(type: ModelProviderType): Result<Unit> {
        if (type == ModelProviderType.CLOUD) {
            return if (cloudAdapter != null) Result.success(Unit)
            else Result.failure(UnsupportedOperationException("No cloud provider is configured."))
        }
        // The manager now owns idle-unload: release starts the per-tier
        // cooldown and the sweep unloads from memory. Nothing to unload for
        // the explicit local heuristic fallback.
        release(roleForProvider(type))
        return Result.success(Unit)
    }

    /** Fire-and-forget health sweep across every provider profile. */
    fun refreshHealth() {
        scope.launch {
            _isLoading.value = true
            try {
                providersByType.forEach { (type, provider) ->
                    val health = try {
                        withTimeout(8_000) { provider.health() }
                    } catch (e: Exception) {
                        ProviderHealth(isHealthy = false, latencyMs = -1, modelLoaded = false, currentModel = null, error = e.message)
                    }
                    _providerHealths.update { it + (type to health) }
                    if (type == _activeProvider.value.providerType) {
                        _providerHealth.value = health
                        _healthEvents.emit(health)
                    }
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun defaultModelSource(type: ModelProviderType): ModelSource = when (type) {
        ModelProviderType.OLLAMA -> ModelSource.Local("127.0.0.1:11434")
        ModelProviderType.REMOTE_FRIDAY -> ModelSource.Remote("auto-discover")
        ModelProviderType.CLOUD -> ModelSource.Remote("auto-discover")
        else -> ModelSource.Local("127.0.0.1:8080") // LLAMA_CPP / HEURISTIC / NONE
    }

    /** Generate (non-streaming) - delegates to active provider */
    suspend fun generate(request: GenerateRequest): GenerateResult {
        val provider = _activeProvider.value
        val result = provider.generate(request)
        if (provider.providerType == ModelProviderType.CLOUD) {
            // A real turn, not credential presence, is the cloud health probe.
            val health = provider.health()
            _providerHealth.value = health
            _providerHealths.update { it + (ModelProviderType.CLOUD to health) }
            _healthEvents.emit(health)
        }
        return result
    }

    /**
     * Generate through a specific already-loaded in-app model tier. This is
     * the offline path used by Friday's own planner/builder: it talks to the
     * process-isolated ModelBackend, not the active HTTP/provider adapter.
     */
    suspend fun generateOnTier(tier: ModelTier, prompt: String): GenerateResult {
        require(prompt.isNotBlank()) { "Local model prompt must not be blank." }
        // Resolve and pin under the SAME lock used by the pressure sweeper.
        // A separate lookup followed by pinning left a race where the sweeper
        // could detach the model between those two operations.
        val pinned = pinCachedTier(tier)
            ?: return GenerateResult("", finishReason = FinishReason.ERROR)
        return try {
            if (!modelBackend.isAvailable(pinned.handle)) {
                GenerateResult("", finishReason = FinishReason.ERROR, model = pinned.handle.modelId)
            } else {
                val content = modelBackend.generate(pinned.handle, prompt)
                if (content.isNotBlank()) {
                    GenerateResult(content = content, finishReason = FinishReason.STOP, model = pinned.handle.modelId)
                } else {
                    GenerateResult("", finishReason = FinishReason.ERROR, model = pinned.handle.modelId)
                }
            }
        } finally {
            unpin(pinned.tier)
        }
    }

    private data class PinnedHandle(val tier: ModelTier?, val handle: ModelHandle)

    /** Atomically resolve a tier's current handle and protect it from reclamation. */
    private fun pinCachedTier(tier: ModelTier): PinnedHandle? = synchronized(lifecycleLock) {
        val handle = cachedByTier[tier] ?: return@synchronized null
        activeGenerations[tier] = (activeGenerations[tier] ?: 0) + 1
        lastUsedMs[tier] = clock()
        PinnedHandle(tier, handle)
    }

    /**
     * Pin a booked cached handle, or preserve a loaded typed-gap handle.
     * Unavailable Ollama handles intentionally are not cached as warm tiers,
     * but must still reach the backend so the user receives the truthful
     * offline reply instead of silently falling through to the heuristic adapter.
     */
    private fun pinBookedHandle(handle: ModelHandle): PinnedHandle? = synchronized(lifecycleLock) {
        val tier = cachedByTier.entries.firstOrNull { it.value == handle }?.key
        if (tier == null) {
            return@synchronized if (modelBackend.isLoaded(handle)) PinnedHandle(null, handle) else null
        }
        if (!modelBackend.isLoaded(handle)) return@synchronized null
        activeGenerations[tier] = (activeGenerations[tier] ?: 0) + 1
        lastUsedMs[tier] = clock()
        PinnedHandle(tier, handle)
    }

    private fun unpin(tier: ModelTier?) {
        if (tier == null) return
        synchronized(lifecycleLock) {
            val remaining = (activeGenerations[tier] ?: 1) - 1
            if (remaining <= 0) activeGenerations.remove(tier)
            else activeGenerations[tier] = remaining
            lastUsedMs[tier] = clock()
        }
    }

    /** Stream generation - delegates to active provider */
    fun stream(request: GenerateRequest) = _activeProvider.value.stream(request)

    /** Health check active provider */
    suspend fun health(): ProviderHealth {
        val health = _activeProvider.value.health()
        _providerHealth.value = health
        _healthEvents.emit(health)
        return health
    }

    /** Load model on active provider */
    suspend fun load(request: LoadRequest): LoadResult {
        val type = _activeProvider.value.providerType
        return try {
            request(roleForProvider(type), task = "load", modelId = request.modelId, providerType = type)
            LoadResult(success = true, modelId = request.modelId)
        } catch (e: Exception) {
            LoadResult(success = false, modelId = request.modelId, error = e.message)
        }
    }

    /** Unload model on active provider */
    suspend fun unload(request: UnloadRequest): UnloadResult {
        release(roleForProvider(_activeProvider.value.providerType))
        return UnloadResult(success = true, modelId = request.modelId)
    }

    // ---------------------------------------------------------------------
    // Stage 04 tiered model-lifecycle authority. request/release/cooldown over
    // the single backend, gated by the resource governor.
    // ---------------------------------------------------------------------

    private fun roleForProvider(type: ModelProviderType): OrganRole = when (type) {
        ModelProviderType.HEURISTIC, ModelProviderType.NONE, ModelProviderType.CLOUD -> OrganRole.RESIDENT
        else -> OrganRole.REASONING
    }

    /**
     * REASONING-TIER-MODEL-GROUND-TRUTH-AND-WIRE: the ON_DEMAND_REASONING tier
     * always wakes the DISTINCT [TIER_MODEL_ID_REASONING] model — never the
     * active provider's resident modelId. The active-provider override applies
     * only to the resident tier (FridayEngine.init configures OllamaAdapter with
     * OLLAMA_RESIDENT_MODEL = "friday-resident:latest"). Loaded handles carry
     * this modelId, and tier-served generation (send through the booked
     * reasoning handle) routes /api/chat to it via GenerateRequest.modelId.
     */
    private fun defaultModelId(tier: ModelTier): String = when (tier) {
        ModelTier.ON_DEMAND_REASONING -> TIER_MODEL_ID_REASONING
        else ->
            _activeProvider.value.config?.modelId?.takeIf { it.isNotBlank() } ?: when (tier) {
                ModelTier.RESIDENT -> "resident"
                ModelTier.VOICE -> "voice"
                ModelTier.VISION -> "vision"
                ModelTier.ON_DEMAND_REASONING -> TIER_MODEL_ID_REASONING
            }
    }

    /**
     * Wake an organ of this model in [role]'s tier and return its loaded
     * handle. This is the ONE loading path in the app — the tiered
     * [wake] result, reduced to the handle.
     */
    suspend fun request(
        role: OrganRole,
        task: String,
        modelId: String? = null,
        providerType: ModelProviderType? = null
    ): ModelHandle = wake(role, task, modelId, providerType).handle

    /**
     * Wake an organ and report which tier actually served it. The decision
     * ladder: an already-cached handle is returned directly; otherwise the
     * [ResourceGovernor] admits the wake ([AdmissionDecision.ALLOW] loads at
     * the requested tier, [AdmissionDecision.DENY]/[AdmissionDecision.DEGRADE_TO]
     * fall down the ladder and retry), and when the serve lands below the
     * requested tier [WakeResult.degraded] is true — the caller serves from
     * [WakeResult.servedTier] instead of throwing or hanging. The resident
     * tier is always allowed.
     */
    suspend fun wake(
        role: OrganRole,
        task: String,
        modelId: String? = null,
        providerType: ModelProviderType? = null
    ): WakeResult {
        var tier = role.tier
        while (true) {
            val cached = synchronized(lifecycleLock) { cachedByTier[tier] }
            if (cached != null && modelBackend.isLoaded(cached) && modelBackend.isAvailable(cached)) {
                synchronized(lifecycleLock) {
                    if (cachedByTier[tier] == cached) lastUsedMs[tier] = clock()
                }
                return WakeResult(handle = cached, requestedTier = role.tier, servedTier = tier)
            }
            if (cached != null) {
                // The backend may independently unload a model after its own
                // per-turn NAE admission check. Do not keep returning that
                // stale handle forever; evict it and let the normal wake gate
                // make a fresh, resource-aware load decision.
                synchronized(lifecycleLock) {
                    if (cachedByTier[tier] == cached) {
                        cachedByTier.remove(tier)
                        lastUsedMs.remove(tier)
                    }
                }
            }
            if (tier == ModelTier.RESIDENT) {
                val handle = loadOnce(tier, modelId = modelId ?: defaultModelId(tier), providerType = providerType)
                return WakeResult(handle = handle, requestedTier = role.tier, servedTier = tier)
            }
            when (val decision = resourceGovernor.admit(
                OrganWakeRequest(organRole = role.name, tier = tier, essential = true)
            )) {
                AdmissionDecision.ALLOW -> {
                    val handle = loadOnce(tier, modelId = modelId ?: defaultModelId(tier), providerType = providerType)
                    return WakeResult(handle = handle, requestedTier = role.tier, servedTier = tier)
                }
                AdmissionDecision.DENY ->
                    tier = tier.lowerTier
                        ?: throw IllegalStateException("No lower tier available for ${role.name}")
                is AdmissionDecision.DEGRADE_TO -> tier = decision.lowerTier
            }
        }
    }

    /**
     * Whether [tier] has a cached lifecycle handle. This is a cache fact only:
     * an isolated inference process may die while the main-process handle
     * remains cached. Use [isTierAvailable] for runtime readiness.
     */
    fun isTierLoaded(tier: ModelTier): Boolean =
        synchronized(lifecycleLock) { cachedByTier.containsKey(tier) }

    /**
     * Whether the cached tier is still backed by a live, usable model in the
     * backend. A process-isolated backend can lose its service and invalidate
     * handles without the manager's cache being synchronously notified.
     */
    fun isTierAvailable(tier: ModelTier): Boolean {
        val handle = synchronized(lifecycleLock) { cachedByTier[tier] } ?: return false
        return modelBackend.isLoaded(handle) && modelBackend.isAvailable(handle)
    }

    /**
     * Release an organ: stamp [role]'s tier as last-used *now*, starting its
     * cooldown. The cooldown sweep automatically unloads the tier's model once
     * [cooldownMs] pass with no new [request]. The resident tier is never
     * auto-unloaded. Returns immediately; the actual unload is asynchronous.
     */
    fun release(role: OrganRole) {
        val tier = role.tier
        if (tier == ModelTier.RESIDENT) return
        synchronized(lifecycleLock) { lastUsedMs[tier] = clock() }
    }

    /**
     * Unload idle on-demand tiers after [cooldownMs]. Under real Android
     * memory pressure, the resident LLM is also reclaimable after a short idle
     * grace; the lightweight identity/continuity kernel is separate. Active
     * generations and in-flight loads are always protected.
     */
    internal suspend fun runCooldownSweep() {
        val now = clock()
        val memory = runCatching { resourceGovernor.currentSnapshot() }.getOrNull()
        val underPressure = memory?.isLowMemory == true ||
            (memory != null && memory.availableMemoryMb < 384L) ||
            memory?.shizukuMemoryPressureLevel == 2 ||
            (memory?.recentOomKills ?: 0L) > 0L
        val reclaimGraceMs = if (underPressure) PRESSURE_RECLAIM_GRACE_MS else cooldownMs
        val candidates = synchronized(lifecycleLock) {
            cachedByTier.keys.filter { tier ->
                (tier != ModelTier.RESIDENT || underPressure) &&
                    tier !in inflight &&
                    (activeGenerations[tier] ?: 0) == 0 &&
                    (now - (lastUsedMs[tier] ?: 0L)) >= reclaimGraceMs
            }
        }
        for (tier in candidates) {
            // Recheck and detach atomically: a concurrent wake/generation may
            // have refreshed the handle after the candidate snapshot.
            val handle = synchronized(lifecycleLock) {
                val current = cachedByTier[tier] ?: return@synchronized null
                val idleFor = now - (lastUsedMs[tier] ?: now)
                val stillUnderPressure = underPressure || tier != ModelTier.RESIDENT
                if (!stillUnderPressure || tier in inflight ||
                    (activeGenerations[tier] ?: 0) > 0 || idleFor < reclaimGraceMs
                ) return@synchronized null
                cachedByTier.remove(tier)
                lastUsedMs.remove(tier)
                current
            } ?: continue
            try {
                modelBackend.unloadModel(handle)
            } catch (e: Exception) {
                synchronized(lifecycleLock) {
                    // Do not overwrite a newer handle loaded after detachment.
                    if (cachedByTier[tier] == null) {
                        cachedByTier[tier] = handle
                        lastUsedMs[tier] = clock()
                    }
                }
            }
        }
    }

    private fun beginLoad(tier: ModelTier): LoadOutcome = synchronized(lifecycleLock) {
        cachedByTier[tier]?.let { LoadOutcome.Cached(it) }
            ?: inflight[tier]?.let { LoadOutcome.InFlight(it) }
            ?: LoadOutcome.Lead(CompletableDeferred<ModelHandle>()).also { inflight[tier] = it.deferred }
    }

    /**
     * Report one down-episode to the failure surface. Idempotent until a load
     * succeeds again: retries while the dependency is absent add no entries.
     */
    private fun reportGap(handle: ModelHandle) {
        val surface = failureSurface ?: return
        synchronized(gapLock) {
            if (gapReported) return
            gapReported = true
        }
        surface.report(
            ai.friday.assistant.failure.FailureReport(
                subsystem = MODEL_SUBSYSTEM,
                operation = MODEL_LOAD_OPERATION,
                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                category = ai.friday.assistant.failure.FailureCategory.MODEL,
                message = MODEL_GAP_MESSAGE,
                source = "ModelManager",
                cause = "model '${handle.modelId}' could not be loaded by Friday's in-app runtime; its weights may be missing or the native engine may have failed",
                dependency = "offline-model-runtime",
                recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY,
                userMessage = MODEL_SERVER_UNREACHABLE_REPLY
            )
        )
    }

    /** Record that the dependency answered again, once, after a real gap. */
    private fun reportRecovered() {
        val surface = failureSurface ?: return
        val wasGap = synchronized(gapLock) {
            if (!gapReported) return
            gapReported = false
            true
        }
        if (!wasGap) return
        surface.recover(
            aggregateKey = MODEL_GAP_KEY,
            result = ai.friday.assistant.failure.RecoveryResult.SUCCESS,
            message = "Friday's in-app model runtime is available again",
            action = ai.friday.assistant.failure.RecoveryAction.RETRY
        )
    }

    private suspend fun loadOnce(
        tier: ModelTier,
        modelId: String,
        providerType: ModelProviderType?
    ): ModelHandle {
        // ADAPTER-MANIFEST: an adapter whose training sources include a forgotten
        // memory must not enter memory at all. The check sits BEFORE any load
        // state is claimed, so a refused adapter consumes no cache slot and
        // cannot slip in through the single-flight path either.
        val gate = adapterLoadGate
        if (gate != null && !gate.mayLoad(modelId)) {
            throw ai.friday.assistant.memory.provenance.TaintedAdapterRefused(modelId)
        }
        when (val outcome = beginLoad(tier)) {
            is LoadOutcome.Cached -> {
                synchronized(lifecycleLock) { lastUsedMs[tier] = clock() }
                return outcome.handle
            }
            is LoadOutcome.InFlight -> return outcome.deferred.await()
            is LoadOutcome.Lead -> {
                val loadStartedAt = clock()
                val handle = try {
                    modelBackend.loadModel(
                        ModelBackendConfig(
                            modelId = modelId,
                            providerType = providerType ?: _activeProvider.value.providerType
                        )
                    )
                } catch (e: Exception) {
                    workloadOutcomeRecorder?.invoke(tier.name, false, (clock() - loadStartedAt).coerceAtLeast(0L), 0L)
                    synchronized(lifecycleLock) { inflight.remove(tier) }
                    outcome.deferred.completeExceptionally(e)
                    throw e
                }
                if (!modelBackend.isAvailable(handle)) {
                    workloadOutcomeRecorder?.invoke(tier.name, false, (clock() - loadStartedAt).coerceAtLeast(0L), 0L)
                    // A typed gap, not a warm tier: announce it once and do NOT
                    // cache it, so the next request genuinely retries and the
                    // anchor reports honestly that it is not held.
                    reportGap(handle)
                    synchronized(lifecycleLock) { inflight.remove(tier) }
                    outcome.deferred.complete(handle)
                    return handle
                }
                workloadOutcomeRecorder?.invoke(tier.name, true, (clock() - loadStartedAt).coerceAtLeast(0L), 0L)
                reportRecovered()
                synchronized(lifecycleLock) {
                    cachedByTier[tier] = handle
                    lastUsedMs[tier] = clock()
                    inflight.remove(tier)
                }
                outcome.deferred.complete(handle)
                return handle
            }
        }
    }

    private sealed interface LoadOutcome {
        data class Cached(val handle: ModelHandle) : LoadOutcome
        data class InFlight(val deferred: CompletableDeferred<ModelHandle>) : LoadOutcome
        data class Lead(val deferred: CompletableDeferred<ModelHandle>) : LoadOutcome
    }

    // Start the background cooldown sweep (unless tests inject a manual clock).
    init {
        if (autoSweep) {
            scope.launch {
                while (true) {
                    delay(SWEEP_INTERVAL_MS)
                    try {
                        runCooldownSweep()
                    } catch (e: Exception) {
                        // Sweep is best-effort; keep the loop alive for the next pass.
                    }
                }
            }
        }
    }

    /** Get model info from active provider */
    suspend fun modelInfo(): ModelInfo {
        return _activeProvider.value.modelInfo()
    }

    /** Get token usage from active provider */
    suspend fun tokenUsage(): TokenUsage {
        return _activeProvider.value.tokenUsage()
    }

    // ---------------------------------------------------------------------
    // Conversation authority surface. ModelManager is the SOLE model
    // authority for the whole organism: the latency layer, the Human Core
    // model port, the orb binding and the warmup engine all read these
    // flows instead of the retired FridayBrainBridge.
    //
    // The status vocabulary is preserved exactly so the existing classifiers
    // keep working: BridgeStatusClassifier (SENDING/OK/ERROR), WarmupEngine
    // isFailure, SystemScreen's status dot.
    // ---------------------------------------------------------------------
    private val _status = MutableStateFlow("idle")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _lastReply = MutableStateFlow("")
    val lastReply: StateFlow<String> = _lastReply.asStateFlow()

    /**
     * REASONING-TIER-MODEL-GROUND-TRUTH-AND-WIRE: turn-scoped booking of the
     * model that must answer the CURRENT turn's send(). When the CognitiveEngine
     * FEP gate admitted the ON_DEMAND_REASONING tier (non-degraded), it books
     * the woken reasoning handle here; the next [send] consumes the booking
     * synchronously ([AtomicReference.getAndSet]) and generates from that
     * handle (backend.generate -> its distinct modelId) instead of the active
     * resident provider. Because send() consumes at call time and the turn
     * teardown clears the booking, the booking never spans turns or leaks into
     * a non-send generation path.
     */
    private val turnServeHandle = java.util.concurrent.atomic.AtomicReference<ModelHandle?>(null)

    /** Book [handle] as the serving model for the current turn's send(). */
    fun noteTurnServe(handle: ModelHandle) {
        turnServeHandle.set(handle)
    }

    /** Release the per-turn booking — send() already consumes it at call time. */
    internal fun clearTurnServe() {
        turnServeHandle.set(null)
    }

    /** Fire-and-forget conversation send against the active provider. */
    fun send(message: String) {
        // Consume and pin a turn-booked model synchronously, before the
        // coroutine is scheduled. Otherwise a pressure sweep could unload it
        // in the gap between booking and the first inference instruction.
        val pinned = turnServeHandle.getAndSet(null)?.let(::pinBookedHandle)
        scope.launch {
            try {
                attemptSend(message, attempt = 0, pinnedHandle = pinned)
            } finally {
                pinned?.let { unpin(it.tier) }
            }
        }
    }

    private suspend fun attemptSend(
        message: String,
        attempt: Int,
        pinnedHandle: PinnedHandle? = null
    ) {
        val providerLabel = if (pinnedHandle == null && _activeProvider.value.providerType == ModelProviderType.CLOUD) "cloud" else "local"
        // The cloud router owns provider failover and consent-aware routing.
        // Retrying here could repeat a subscription-limited request or silently
        // incur another provider's cost. Local runtime retains bounded retries.
        val maxRetries = if (providerLabel == "cloud") 0 else MAX_RETRIES
        _status.value =
            if (attempt == 0) "sending ($providerLabel)" else "retrying $providerLabel (attempt ${attempt + 1})"
        try {
            val result = if (pinnedHandle != null) {
                val content = modelBackend.generate(pinnedHandle.handle, message)
                if (content.isNotBlank()) {
                    GenerateResult(content = content, finishReason = FinishReason.STOP)
                } else {
                    GenerateResult("", finishReason = FinishReason.ERROR)
                }
            } else {
                generate(
                    GenerateRequest(
                        messages = listOf(Message(MessageRole.USER, message)),
                        maxTokens = 200
                    )
                )
            }
            val content = result.content
            if (content.isNotBlank() && result.finishReason != FinishReason.ERROR) {
                _status.value = "ok ($providerLabel)"
                _lastReply.value = content
            } else {
                if (attempt < maxRetries) {
                    delay(RETRY_DELAYS_MS.getOrElse(attempt) { RETRY_DELAYS_MS.last() })
                    attemptSend(message, attempt + 1, pinnedHandle)
                } else {
                    _status.value = "$providerLabel brain unreachable after ${attempt + 1} attempts"
                    _lastReply.value = if (providerLabel == "cloud") {
                        "My configured cloud intelligence providers are unavailable. I couldn't generate an answer; your conversation remains here, and you can retry when a provider is reachable."
                    } else MODEL_SERVER_UNREACHABLE_REPLY
                }
            }
        } catch (e: Exception) {
            if (attempt < maxRetries) {
                delay(RETRY_DELAYS_MS.getOrElse(attempt) { RETRY_DELAYS_MS.last() })
                attemptSend(message, attempt + 1, pinnedHandle)
            } else {
                _status.value =
                    "$providerLabel brain unreachable after ${attempt + 1} attempts (${e.message})"
                _lastReply.value = if (providerLabel == "cloud") {
                    "My configured cloud intelligence providers are unavailable. I couldn't generate an answer; your conversation remains here, and you can retry when a provider is reachable."
                } else MODEL_SERVER_UNREACHABLE_REPLY
            }
        }
    }

    /**
     * Synchronous, short-timeout chat for the Human Core model port. Off-main
     * thread only; bounded by [timeoutMs]. Returns null when the active
     * provider cannot serve a short chat (heuristic/none, or unreachable) —
     * callers MUST fall back (§0.15 model port contract).
     */
    fun requestChat(
        messages: List<Pair<String, String>>,
        maxTokens: Int = 120,
        timeoutMs: Long = 5_000L
    ): String? = _activeProvider.value.requestChat(messages, maxTokens, timeoutMs)

    /**
     * Synchronous generation with memory context for the BodyCoordinator.
     * Includes retrieved memory items in the prompt for context-aware responses.
     */
    fun sendWithContext(message: String, memoryItems: List<ai.friday.assistant.body.MemoryItem>): String {
        val contextText = if (memoryItems.isNotEmpty()) {
            "\n\n[Context from memory]:\n" + memoryItems.map { "- ${it.content}" }.joinToString("\n")
        } else {
            ""
        }
        val fullMessage = message + contextText

        // Use the synchronous requestChat path with a longer timeout
        return requestChat(
            messages = listOf(Pair("user", fullMessage)),
            maxTokens = 200,
            timeoutMs = 10_000L
        ) ?: "I'm having trouble thinking right now. Could you try again?"
    }

    internal companion object {
        /** Pressure-aware sweep cadence and idle reclamation grace. */
        const val SWEEP_INTERVAL_MS = 10_000L
        const val PRESSURE_RECLAIM_GRACE_MS = 20_000L
        /**
         * REASONING-TIER-MODEL-GROUND-TRUTH-AND-WIRE: the ON_DEMAND_REASONING
         * tier always wakes the DISTINCT friday-reasoning model — never the
         * active provider's resident modelId. The active-provider override
         * applies only to the resident tier (FridayEngine.init configures
         * OllamaAdapter with OLLAMA_RESIDENT_MODEL = "friday-resident:latest").
         * Loaded handles carry this modelId, and tier-served generation (send
         * through the booked reasoning handle) routes /api/chat to it via
         * GenerateRequest.modelId.
         */
        internal const val TIER_MODEL_ID_REASONING = "friday-reasoning:latest"

        // The failure-surface vocabulary for a dependency that is absent. The
        // message is a constant so the aggregate key (subsystem|operation|
        // message) is stable across retries and a recovery can find it.
        internal const val MODEL_SUBSYSTEM = "MODEL"
        internal const val MODEL_LOAD_OPERATION = "load"
        internal const val MODEL_GAP_MESSAGE =
            "Friday's offline model is missing or the in-app inference runtime is unavailable."
        internal const val MODEL_GAP_KEY = "$MODEL_SUBSYSTEM|$MODEL_LOAD_OPERATION|$MODEL_GAP_MESSAGE"

        const val MAX_RETRIES = 2
        val RETRY_DELAYS_MS = longArrayOf(1000L, 2000L)
    }

    /** Start periodic health checks */
    fun startHealthChecks(intervalMs: Long = 30_000) {
        scope.launch {
            while (true) {
                kotlinx.coroutines.delay(intervalMs)
                try {
                    health()
                } catch (e: Exception) {
                    // Health check failed - provider likely down
                    _providerHealth.value = ProviderHealth(
                        isHealthy = false,
                        latencyMs = -1,
                        modelLoaded = false,
                        currentModel = null,
                        error = e.message
                    )
                }
            }
        }
    }
}