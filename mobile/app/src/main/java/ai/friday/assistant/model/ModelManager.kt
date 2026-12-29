package ai.friday.assistant.model

import android.content.Context
import ai.friday.assistant.env.EnvironmentProfile
import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.env.ModelSource
import ai.friday.assistant.model.adapters.HeuristicAdapter
import ai.friday.assistant.model.config.ProviderConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.collect

/**
 * Production model admission must use live Android resource telemetry. The
 * all-clear snapshot is retained only for context-free JVM construction.
 * Reuse one sampler so CPU deltas are meaningful across admission decisions.
 */
internal fun defaultModelResourceSnapshot(context: Context?): ResourceSnapshot =
    context?.let {
        val base = AndroidResourceSnapshot(it.applicationContext)
        val telemetry = ShizukuMemoryTelemetry.current()
        if (telemetry != null) ShizukuAugmentedResourceSnapshot(base, telemetry) else base
    } ?: ResourceSnapshot.alwaysHealthy()

private fun defaultModelResourceGovernor(context: Context?): ResourceGovernor {
    // Reuse one sampler so CPU deltas remain meaningful across admissions.
    val snapshot = defaultModelResourceSnapshot(context)
    return ResourceGovernor(snapshotProvider = { snapshot })
}

/** Explicit model selections fail closed rather than silently loading into a lower tier. */
class ModelAdmissionRejectedException(val reason: String) :
    IllegalStateException("model_admission_rejected: " + reason.take(512))

/**
 * ModelManager — owns the offline human-runtime model lifecycle.
 * Network inference is deliberately excluded; machine-side CloudModelRouter
 * consumers live outside this manager.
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
    // Optional Android fallback for legacy callers. The production
    // composition supplies ModelSelectionStore instead, keeping this
    // lifecycle authority independent of Android Context.
    private val context: Context?,
    private val scope: CoroutineScope,
    // The ONE model-loading contract. When absent, an AdapterModelBackend
    // bridges the pre-existing provider adapters — ModelManager never owns a
    // second, parallel loading path.
    private val backend: ModelBackend? = null,
    // Platform-owned imported-model selection/vault persistence. Production
    // injects this because the platform-free composition root intentionally
    // does not retain an Android Context.
    private val modelSelectionStore: ModelSelectionStore? = null,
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
    // Model endpoint availability is reported through the nervous system's one surface. When a load returns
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
) {
    // One down-episode, one entry: the flag is what makes "not one per retry"
    // true by construction rather than a property of the surface's dedupe.
    private val gapLock = Any()
    private var gapReported = false
    private var lastReportedGapSignature: String? = null
    // Human-runtime provider boundary: this manager is deliberately offline.
    // CloudModelRouter remains a separate machine-side resource and is never
    // injected here. Friday's model-independent cognitive core remains usable
    // while the future Friday-owned native inference engine is being completed.
    private val heuristicAdapter = HeuristicAdapter()

    private val providersByType: Map<ModelProviderType, ModelProvider> = mapOf(
        ModelProviderType.HEURISTIC to heuristicAdapter,
        ModelProviderType.NONE to heuristicAdapter
    )

    // All model loading/unloading in the app flows through this one backend.
    private val modelBackend: ModelBackend = backend ?: AdapterModelBackend(providersByType)

    /**
     * Read diagnostics from the process that owns the native inference handles.
     * A missing or disconnected diagnostics capability is UNKNOWN, never
     * inferred from the UI process' cached tier handles.
     */
    suspend fun runtimeDiagnosticsSnapshot(): ModelBackendRuntimeSnapshot? {
        val diagnostics = modelBackend as? ModelBackendRuntimeDiagnostics ?: return null
        return try {
            diagnostics.runtimeSnapshot()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A failed bind/IPC request is itself useful runtime evidence. Do not
            // collapse it to null: UNKNOWN plus a bounded reason distinguishes
            // "not inspected" from "inspection attempted and failed".
            ModelBackendRuntimeSnapshot(
                backendId = "unknown",
                processEpoch = "unknown",
                activeModelCount = 0,
                activeGenerationCount = 0,
                capabilities = ModelBackendCapabilities.LEGACY,
                state = ModelBackendRuntimeState.UNKNOWN,
                capturedAtEpochMs = clock().coerceAtLeast(0L),
                unavailableReason = (error.message ?: error.javaClass.simpleName).take(512)
            )
        }
    }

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
    /** The single worker session is serialized in the same order as conversation sends. */
    private val sendMutex = Mutex()
    /** Only the generation currently holding the single-slot worker may be cancelled by barge-in. */
    private val activeGenerationJob = java.util.concurrent.atomic.AtomicReference<Job?>(null)
    private val generationSequence = java.util.concurrent.atomic.AtomicLong(0L)

    // Available provider profiles for the Model Manager UI
    private val _availableProviders = MutableStateFlow<List<ModelProvider>>(
        listOf(heuristicAdapter)
    )
    val availableProviders = _availableProviders.asStateFlow()

    // Active provider state
    private val _activeProvider = MutableStateFlow<ModelProvider>(heuristicAdapter)
    val activeProvider = _activeProvider.asStateFlow()

    // Health aggregation
    private val _providerHealth = MutableStateFlow<ProviderHealth>(ProviderHealth(
        isHealthy = false,
        latencyMs = -1,
        modelLoaded = false,
        currentModel = null,
        // No health probe has run yet. Keep this state UNKNOWN rather than
        // presenting an architectural boundary as a failed provider check.
        error = null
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
            ModelProviderType.LLAMA_CPP, ModelProviderType.OLLAMA ->
                throw UnsupportedOperationException("Native offline inference is managed by Friday's isolated GGUF model lifecycle, not this legacy provider selector. Select an imported model through the offline model library.")
            ModelProviderType.REMOTE_FRIDAY, ModelProviderType.CLOUD ->
                throw UnsupportedOperationException(
                    "Network inference is outside Friday's human runtime. Use the separate machine-side CloudModelRouter."
                )
            ModelProviderType.HEURISTIC -> heuristicAdapter
            ModelProviderType.NONE -> heuristicAdapter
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
            ModelProviderType.LLAMA_CPP, ModelProviderType.OLLAMA -> return Result.failure(
                UnsupportedOperationException("Native offline inference is managed by Friday's isolated GGUF model lifecycle, not this legacy provider selector. Select an imported model through the offline model library.")
            )
            ModelProviderType.REMOTE_FRIDAY, ModelProviderType.CLOUD ->
                return Result.failure(UnsupportedOperationException(
                    "Network inference is outside Friday's human runtime."
                ))
            else -> return Result.failure(IllegalArgumentException("Provider $type is not configurable"))
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Load a model on the given provider (Model Manager UI). */
    suspend fun loadModel(type: ModelProviderType, modelId: String): Result<Unit> {
        if (type == ModelProviderType.LLAMA_CPP || type == ModelProviderType.OLLAMA) {
            return Result.failure(UnsupportedOperationException("Native offline inference is managed by Friday's isolated GGUF model lifecycle, not this legacy provider API. Select an imported model through the offline model library."))
        }
        if (type == ModelProviderType.CLOUD || type == ModelProviderType.REMOTE_FRIDAY) {
            return Result.failure(UnsupportedOperationException(
                "Network inference is outside Friday's human runtime."
            ))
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
        if (type == ModelProviderType.LLAMA_CPP || type == ModelProviderType.OLLAMA) {
            return Result.failure(UnsupportedOperationException("Native offline models are managed by Friday's isolated GGUF tier lifecycle, not this retired provider ID."))
        }
        if (type == ModelProviderType.CLOUD || type == ModelProviderType.REMOTE_FRIDAY) {
            return Result.failure(UnsupportedOperationException(
                "Network inference is outside Friday's human runtime."
            ))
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

    private fun defaultModelSource(type: ModelProviderType): ModelSource = ModelSource.None

    /** Generate (non-streaming) - delegates to active provider */
    suspend fun generate(request: GenerateRequest): GenerateResult {
        val provider = _activeProvider.value
        val result = provider.generate(request)
        return result
    }

    /**
     * Generate through a specific already-loaded in-app model tier. This is
     * the offline path used by Friday's own planner/builder: it talks to the
     * process-isolated ModelBackend, not the active HTTP/provider adapter.
     */
    suspend fun generateOnTier(
        tier: ModelTier,
        prompt: String,
        options: ModelGenerationOptions = ModelGenerationOptions.DEFAULT
    ): GenerateResult = ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
        "model.generate_on_tier",
        "model_manager",
        captureMemory = true
    ) {
        generateOnTierInternal(tier, prompt, options)
    }

    private suspend fun generateOnTierInternal(
        tier: ModelTier,
        prompt: String,
        options: ModelGenerationOptions
    ): GenerateResult {
        require(prompt.isNotBlank()) { "Local model prompt must not be blank." }
        // Resolve and pin under the SAME lock used by the pressure sweeper.
        // A separate lookup followed by pinning left a race where the sweeper
        // could detach the model between those two operations.
        val pinned = pinCachedTier(tier)
            ?: return GenerateResult("", finishReason = FinishReason.ERROR)
        return try {
            sendMutex.withLock {
                if (!modelBackend.isAvailable(pinned.handle)) {
                    reportGap(pinned.handle)
                    GenerateResult("", finishReason = FinishReason.ERROR, model = pinned.handle.modelId)
                } else {
                    val content = try {
                        generateBackendContent(pinned.handle, prompt, options = options)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        reportGenerationFailure(pinned.handle, failure)
                        return@withLock GenerateResult("", finishReason = FinishReason.ERROR, model = pinned.handle.modelId)
                    } catch (failure: LinkageError) {
                        reportGenerationFailure(pinned.handle, failure)
                        return@withLock GenerateResult("", finishReason = FinishReason.ERROR, model = pinned.handle.modelId)
                    }
                    if (content.isNotBlank()) {
                        GenerateResult(content = content, finishReason = FinishReason.STOP, model = pinned.handle.modelId)
                    } else {
                        reportGenerationFailure(
                            pinned.handle,
                            ModelGenerationFailure("empty_output", "The local backend returned no generated content.")
                        )
                        GenerateResult("", finishReason = FinishReason.ERROR, model = pinned.handle.modelId)
                    }
                }
            }
        } finally {
            unpin(pinned.tier)
        }
    }

    /**
     * Embed text with an already-loaded resident/reasoning model. This never
     * loads a second model: if no compatible local model is warm, callers get
     * a typed unavailable result and can retain lexical retrieval.
     */
    suspend fun embedWithActiveModel(texts: List<String>): ModelEmbeddingBatch =
        ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
            "memory.embed_points",
            "model_manager",
            captureMemory = true
        ) {
            embedWithActiveModelInternal(texts)
        }

    private suspend fun embedWithActiveModelInternal(texts: List<String>): ModelEmbeddingBatch {
        require(texts.isNotEmpty() && texts.size <= 128) {
            "A single memory embedding batch is limited to 128 texts."
        }
        val pointBackend = modelBackend as? PointEmbeddingModelBackend
            ?: throw ModelGenerationFailure(
                "POINT_EMBEDDINGS_UNAVAILABLE",
                "The active inference backend does not expose native hidden-state extraction."
            )
        val pinned = pinCachedTier(ModelTier.RESIDENT)
            ?: pinCachedTier(ModelTier.ON_DEMAND_REASONING)
            ?: throw ModelGenerationFailure(
                "NO_WARM_EMBEDDING_MODEL",
                "No resident or reasoning model is currently loaded; no additional model will be loaded for memory retrieval."
            )
        return try {
            sendMutex.withLock {
                if (!modelBackend.isAvailable(pinned.handle)) {
                    throw ModelGenerationFailure(
                        "EMBEDDING_MODEL_UNAVAILABLE",
                        "The pinned local model is no longer available."
                    )
                }
                val vectors = texts.chunked(
                    ai.friday.assistant.model.asm.AsmWorkerProtocol.MAX_POINT_TEXTS
                ).flatMap { chunk -> pointBackend.embedPoints(pinned.handle, chunk) }
                val modelId = modelBackend.resolvedModelId(pinned.handle)
                    ?: throw ModelGenerationFailure(
                        "EMBEDDING_MODEL_ID_UNAVAILABLE",
                        "The inference backend did not confirm the loaded model identity."
                    )
                require(vectors.size == texts.size && vectors.isNotEmpty()) {
                    "Native point embedding batch is incomplete."
                }
                val dimension = vectors.first().size
                require(dimension > 0 && vectors.all { it.size == dimension }) {
                    "Native point embedding dimensions are inconsistent."
                }
                ModelEmbeddingBatch(modelId, vectors)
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
     * Unavailable remote handles intentionally are not cached as warm tiers,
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
        ModelProviderType.HEURISTIC, ModelProviderType.NONE -> OrganRole.RESIDENT
        else -> OrganRole.REASONING
    }

    /**
     * REASONING-TIER-MODEL-GROUND-TRUTH-AND-WIRE: the ON_DEMAND_REASONING tier
     * always wakes the DISTINCT [TIER_MODEL_ID_REASONING] model — never the
     * active provider's resident modelId. The active-provider override applies
     * only to the resident tier. The reasoning tier has a distinct logical handle. If its artifact is not
     * supported or admitted, the cognitive path may fall back to the resident tier.
     */
    private fun defaultModelId(tier: ModelTier): String = when (tier) {
        ModelTier.ON_DEMAND_REASONING -> TIER_MODEL_ID_REASONING
        else ->
            _activeProvider.value.config?.modelId?.takeIf { it.isNotBlank() } ?: when (tier) {
                ModelTier.RESIDENT -> TIER_MODEL_ID_RESIDENT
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
        providerType: ModelProviderType? = null,
        modelPath: String? = null
    ): ModelHandle = wake(role, task, modelId, providerType, modelPath).handle

    /**
     * Load a user-imported model by its private-vault path through the same
     * resource admission and isolated backend as built-in tiers. A unique
     * logical ID replaces any previous model cached in the requested tier.
     */
    suspend fun loadImportedModel(
        importedId: String,
        privateModelPath: String,
        role: OrganRole = OrganRole.REASONING,
        allowTierFallback: Boolean = false
    ): ModelHandle {
        require(importedId.isNotBlank()) { "Imported model ID is required." }
        val file = java.io.File(privateModelPath).canonicalFile
        val privateRoot = modelSelectionStore?.importedModelVaultRoot()?.canonicalFile
            ?: context?.let { java.io.File(it.filesDir, "models/imported").canonicalFile }
            ?: throw IllegalStateException("Friday's imported-model storage port is not configured.")
        require(file.isFile && file.canRead() && file.path.startsWith(privateRoot.path + java.io.File.separator)) {
            "The selected model must be a readable file inside Friday's imported-model vault."
        }
        val handle = wake(
            role = role,
            task = "loadImportedModel",
            modelId = "imported:$importedId",
            modelPath = file.absolutePath,
            allowTierFallback = allowTierFallback
        ).handle
        if (modelBackend.isAvailable(handle)) {
            noteTurnServe(handle)
            val selection = ModelSelectionStore.Selection("imported:$importedId", file.absolutePath)
            val store = modelSelectionStore
            if (store != null) {
                store.writeSelection(role.tier, selection)
            } else {
                context?.getSharedPreferences("friday_model_selection", Context.MODE_PRIVATE)
                    ?.edit()
                    ?.putString("model_id_${role.tier.name}", selection.modelId)
                    ?.putString("model_path_${role.tier.name}", selection.absolutePath)
                    ?.apply()
            }
        }
        return handle
    }

    /**
     * Activate the primary model from an already-imported, independently trusted
     * multi-file bundle. The vault re-verifies every manifest-listed file before
     * the single existing ModelBackend load path is entered. Sidecar files remain
     * beside the primary weights for runtimes that consume them.
     *
     * The caller must name the manifest role explicitly: bundle roles are
     * metadata, not an implicit architecture convention. Exactly one file must
     * carry that role. The existing imported-model path policy still verifies
     * that the chosen file is inside Friday's app-private imported-model root,
     * and selection is persisted only after the backend reports it usable.
     */
    suspend fun loadVerifiedBundleModel(
        bundleVault: ai.friday.assistant.model.storage.ModelBundleVault,
        bundleId: String,
        trustedManifestSha256: String,
        primaryModelRole: String,
        role: OrganRole = OrganRole.REASONING
    ): ModelHandle {
        require(primaryModelRole.isNotBlank()) { "A primary model file role is required." }
        val verified = bundleVault.verifyRegistered(bundleId, trustedManifestSha256)
            ?: throw IllegalArgumentException("The requested model bundle is not registered in the private vault.")
        val primaryEntries = verified.validated.manifest.files.filter { it.role == primaryModelRole }
        require(primaryEntries.size == 1) {
            "A verified model bundle must contain exactly one file with role '$primaryModelRole'."
        }
        val primary = verified.files[primaryEntries.single().path]
            ?: throw IllegalStateException("The verified primary model file is missing from the bundle result.")
        return loadImportedModel(
            importedId = bundleId,
            privateModelPath = primary.absolutePath,
            role = role
        )
    }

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
    private fun resourceDowngradeReason(lowerTier: ModelTier?): String {
        val snapshot = resourceGovernor.currentSnapshot()
        val pressureLevel = snapshot.shizukuMemoryPressureLevel
        val primaryReason = when {
            snapshot.isLowMemory -> "Android reports system-wide low-memory pressure."
            pressureLevel != null && pressureLevel >= 2 -> "System memory pressure is critical."
            pressureLevel == 1 -> "System memory pressure is elevated."
            snapshot.recentOomKills > 0L -> "A recent low-memory process termination requires a recovery window."
            snapshot.availableMemoryMb < 512L -> "Available RAM is below the 512 MB wake reserve."
            snapshot.thermalLevel > 1 -> "Thermal pressure exceeds the reasoning-tier limit."
            snapshot.batteryPercent < 10 && !snapshot.isCharging -> "Battery is below 10% while the phone is not charging."
            else -> "Resource governor requires ${lowerTier?.name ?: "a lower tier"}; explicit model loads do not downgrade."
        }
        val cpu = if (snapshot.cpuLoadStatus == "available") {
            "${snapshot.cpuLoadPercent}%"
        } else {
            snapshot.cpuLoadStatus
        }
        return (primaryReason + " Measured admission snapshot: raw host-available RAM ${snapshot.rawAvailableMemoryMb} MB / " +
            "total ${snapshot.totalMemoryMb} MB; admission headroom ${snapshot.availableMemoryMb} MB; " +
            "Android low-memory threshold ${snapshot.memoryThresholdMb} MB; low-memory=${snapshot.isLowMemory}; " +
            "PSI level=${pressureLevel ?: "unknown"}; recent OOM kills=${snapshot.recentOomKills}; " +
            "thermal level=${snapshot.thermalLevel}; CPU load=$cpu; " +
            "battery=${snapshot.batteryPercent}%${if (snapshot.isCharging) " (charging)" else ""}.")
            .take(512)
    }

    suspend fun wake(
        role: OrganRole,
        task: String,
        modelId: String? = null,
        providerType: ModelProviderType? = null,
        modelPath: String? = null,
        allowTierFallback: Boolean = true
    ): WakeResult = ai.friday.assistant.diagnostics.FridayRuntimeTrace.traceSuspend(
        "model.wake",
        "model_manager",
        captureMemory = true
    ) {
        wakeInternal(role, task, modelId, providerType, modelPath, allowTierFallback)
    }

    private suspend fun wakeInternal(
        role: OrganRole,
        task: String,
        modelId: String? = null,
        providerType: ModelProviderType? = null,
        modelPath: String? = null,
        allowTierFallback: Boolean = true
    ): WakeResult {
        var tier = role.tier
        while (true) {
            val cached = synchronized(lifecycleLock) { cachedByTier[tier] }
            val savedSelection = readSavedSelection(tier)
            val builtInDefaultId = defaultModelId(tier)
            val degraded = tier != role.tier
            val useSavedSelection = savedSelection != null &&
                (degraded || modelId == null || modelId == builtInDefaultId || modelId == "friday-reasoning:latest")
            val requestedModelId = if (useSavedSelection) {
                savedSelection!!.first
            } else if (degraded) {
                builtInDefaultId
            } else {
                modelId ?: builtInDefaultId
            }
            val requestedModelPath = if (degraded && !useSavedSelection) {
                null
            } else {
                modelPath ?: if (useSavedSelection) savedSelection!!.second else null
            }
            if (cached != null && cached.modelId != requestedModelId) {
                val replaced = synchronized(lifecycleLock) {
                    if (cachedByTier[tier] == cached) {
                        cachedByTier.remove(tier)
                        lastUsedMs.remove(tier)
                        cached
                    } else null
                }
                if (replaced != null) modelBackend.unloadModel(replaced)
            }
            if (cached != null && cached.modelId == requestedModelId &&
                modelBackend.isLoaded(cached) && modelBackend.isAvailable(cached)) {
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
                val handle = loadOnce(tier, modelId = requestedModelId, providerType = providerType, modelPath = requestedModelPath)
                return WakeResult(handle = handle, requestedTier = role.tier, servedTier = tier)
            }
            when (val decision = resourceGovernor.admit(
                OrganWakeRequest(organRole = role.name, tier = tier, essential = true)
            )) {
                AdmissionDecision.ALLOW -> {
                    val handle = loadOnce(tier, modelId = requestedModelId, providerType = providerType, modelPath = requestedModelPath)
                    if (modelBackend.isAvailable(handle)) {
                        return WakeResult(handle = handle, requestedTier = role.tier, servedTier = tier)
                    }
                    if (!allowTierFallback) {
                        return WakeResult(handle = handle, requestedTier = role.tier, servedTier = tier)
                    }
                    val lowerTier = tier.lowerTier
                        ?: return WakeResult(handle = handle, requestedTier = role.tier, servedTier = tier)
                    // A typed backend rejection (for example, an unsupported GGUF
                    // chat-template fingerprint) is not a loaded model. Release its
                    // unavailable handle before trying the resident tier.
                    try {
                        modelBackend.unloadModel(handle)
                    } catch (_: Exception) {
                        // Continue with the safe lower tier; no active model was admitted.
                    }
                    tier = lowerTier
                }
                AdmissionDecision.DENY -> {
                    if (!allowTierFallback) {
                        throw ModelAdmissionRejectedException(resourceDowngradeReason(null))
                    }
                    tier = tier.lowerTier
                        ?: throw IllegalStateException("No lower tier available for ${role.name}")
                }
                is AdmissionDecision.DEGRADE_TO -> {
                    if (!allowTierFallback) {
                        throw ModelAdmissionRejectedException(resourceDowngradeReason(decision.lowerTier))
                    }
                    tier = decision.lowerTier
                }
            }
        }
    }

    /**
     * True when Friday has a real local model selected for a conversational
     * tier, either already loaded or durably selected for lazy wake. This is
     * intentionally independent of activeProvider: the human runtime uses the
     * isolated local backend, not the legacy provider-profile selector.
     */
    fun hasSelectedLocalModel(): Boolean {
        if (isTierAvailable(ModelTier.RESIDENT) || isTierAvailable(ModelTier.ON_DEMAND_REASONING)) return true
        val root = modelSelectionStore?.importedModelVaultRoot()?.canonicalFile
            ?: context?.let { java.io.File(it.filesDir, "models/imported").canonicalFile }
            ?: return false
        return listOf(ModelTier.RESIDENT, ModelTier.ON_DEMAND_REASONING).any { tier ->
            val selection = readSavedSelection(tier) ?: return@any false
            if (!selection.first.startsWith("imported:")) return@any false
            val file = runCatching { java.io.File(selection.second).canonicalFile }.getOrNull()
                ?: return@any false
            file.isFile && file.canRead() && file.path.startsWith(root.path + java.io.File.separator)
        }
    }

    private fun readSavedSelection(tier: ModelTier): Pair<String, String>? {
        modelSelectionStore?.readSelection(tier)?.let { return it.modelId to it.absolutePath }
        return context?.getSharedPreferences("friday_model_selection", Context.MODE_PRIVATE)?.let { prefs ->
            val id = prefs.getString("model_id_${tier.name}", null)
            val path = prefs.getString("model_path_${tier.name}", null)
            if (id != null && path != null) id to path else null
        }
    }

    /**
     * Whether [tier] has a cached lifecycle handle. This is a cache fact only:
     * an isolated inference process may die while the main-process handle
     * remains cached. Use [isTierAvailable] for runtime readiness.
     */
    /** Current live resource telemetry used by the same admission governor as model loads. */
    fun currentResourceSnapshot(): ResourceSnapshot = resourceGovernor.currentSnapshot()

    fun isTierLoaded(tier: ModelTier): Boolean =
        synchronized(lifecycleLock) { cachedByTier.containsKey(tier) }

    /** True only when the active backend implements bounded per-request output budgets. */
    fun supportsPerRequestGenerationOptions(): Boolean =
        (modelBackend as? ModelBackendCapabilityProvider)
            ?.capabilities()
            ?.supports(ModelBackendCapability.PER_REQUEST_GENERATION_OPTIONS) == true

    /**
     * Whether the cached tier is still backed by a live, usable model in the
     * backend. A process-isolated backend can lose its service and invalidate
     * handles without the manager's cache being synchronously notified.
     */
    fun isTierAvailable(tier: ModelTier): Boolean {
        val handle = synchronized(lifecycleLock) { cachedByTier[tier] } ?: return false
        return modelBackend.isLoaded(handle) && modelBackend.isAvailable(handle)
    }

    /** Exact model identity for a tier, returned only while its backend handle is usable. */
    fun loadedModelId(tier: ModelTier): String? {
        val handle = synchronized(lifecycleLock) { cachedByTier[tier] } ?: return null
        if (!modelBackend.isLoaded(handle) || !modelBackend.isAvailable(handle)) return null
        return modelBackend.resolvedModelId(handle)
    }

    /** Check the exact imported handle, including when admission served a lower tier. */
    fun isHandleAvailable(handle: ModelHandle): Boolean =
        modelBackend.isLoaded(handle) && modelBackend.isAvailable(handle)

    /** Exact backend explanation for a selected model that failed to become usable. */
    fun unavailableReason(handle: ModelHandle): String? = modelBackend.unavailableReason(handle)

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
        // availableMemoryMb is reserve-adjusted admission headroom in the
        // production Nano composition. A loaded resident model can consume
        // that headroom without putting Android under actual memory pressure.
        // Reclaim against raw host RAM and independent OS/kernel pressure signals.
        val rawReclaimFloorMb = memory?.memoryThresholdMb?.coerceAtLeast(384L) ?: 384L
        val underPressure = memory?.isLowMemory == true ||
            (memory != null && memory.rawAvailableMemoryMb < rawReclaimFloorMb) ||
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
     * Report one occurrence per distinct unavailable cause. Identical retries
     * stay quiet; if the backend later reveals a more specific cause, refresh
     * the same failure aggregate instead of preserving the stale diagnosis.
     */
    private fun reportGap(handle: ModelHandle) {
        val surface = failureSurface ?: return
        val reason = modelBackend.unavailableReason(handle)?.trim()?.take(512)
        val failureCause = unavailableModelFailureCause(reason)
        val isDependencyFailure =
            failureCause == ai.friday.assistant.failure.FailureCause.DEPENDENCY_FAILURE
        val isMissingModelArtifact = isDependencyFailure && (
            reason?.contains("GGUF", ignoreCase = true) == true ||
                reason?.contains("model file", ignoreCase = true) == true ||
                reason?.contains("model weights", ignoreCase = true) == true
            )
        val dependency = when {
            !isDependencyFailure -> null
            isMissingModelArtifact -> "offline-model-artifact"
            else -> "friday-native-offline-inference"
        }
        val state = when {
            failureCause == ai.friday.assistant.failure.FailureCause.RESOURCE_EXHAUSTION ->
                "offline_model_resource_admission_blocked"
            failureCause == ai.friday.assistant.failure.FailureCause.UNSUPPORTED ->
                "offline_model_artifact_unsupported"
            isMissingModelArtifact -> "offline_model_artifact_missing"
            else -> "offline_model_runtime_unavailable"
        }
        // Ignore changing byte/MB figures within the same failure class so
        // repeated turns do not spam the ledger; a changed class/dependency
        // still refreshes the aggregate with its newer actionable reason.
        val signature = listOf(
            failureCause.name,
            dependency.orEmpty(),
            state
        ).joinToString("|")
        synchronized(gapLock) {
            gapReported = true
            if (lastReportedGapSignature == signature) return
            lastReportedGapSignature = signature
        }
        surface.report(
            ai.friday.assistant.failure.FailureReport(
                subsystem = MODEL_SUBSYSTEM,
                operation = MODEL_LOAD_OPERATION,
                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                category = ai.friday.assistant.failure.FailureCategory.MODEL,
                message = MODEL_GAP_MESSAGE,
                source = "ModelManager",
                cause = reason ?: "The Friday-owned offline model runtime is not installed or unavailable.",
                dependency = dependency,
                recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY,
                failureCause = failureCause,
                state = state,
                userMessage = unavailableModelReply(handle)
            )
        )
    }

    /**
     * Publish a privacy-bounded failure for the local Builder/planner generation
     * path. The prompt and generated text are deliberately never copied into
     * FailureSurface; only model/backend/process identity and resource state are.
     */
    private suspend fun reportGenerationFailure(handle: ModelHandle, failure: Throwable) {
        val surface = failureSurface ?: return
        val runtime = runtimeDiagnosticsSnapshot()
        val resources = runCatching { resourceGovernor.currentSnapshot() }.getOrNull()
        val cause = when {
            failure is ModelGenerationFailure && failure.code.contains("timeout", ignoreCase = true) ->
                ai.friday.assistant.failure.FailureCause.TIMEOUT
            failure is ModelGenerationFailure && failure.code.contains("resource", ignoreCase = true) ->
                ai.friday.assistant.failure.FailureCause.RESOURCE_EXHAUSTION
            failure is ModelGenerationFailure && failure.code.contains("unsupported", ignoreCase = true) ->
                ai.friday.assistant.failure.FailureCause.UNSUPPORTED
            failure is LinkageError -> ai.friday.assistant.failure.FailureCause.NATIVE_FAILURE
            else -> ai.friday.assistant.failure.FailureCause.PROCESS_FAILURE
        }
        val resourceState = resources?.let {
            listOf(
                "availableMemoryMb=${it.availableMemoryMb}",
                "cpuLoadPercent=${it.cpuLoadPercent}",
                "thermalLevel=${it.thermalLevel}",
                "batteryPercent=${it.batteryPercent}",
                "charging=${it.isCharging}",
                "lowMemory=${it.isLowMemory}",
                "recentOomKills=${it.recentOomKills}",
                "psiLevel=${it.shizukuMemoryPressureLevel ?: "unknown"}"
            ).joinToString(";")
        }
        surface.report(
            ai.friday.assistant.failure.FailureReport(
                subsystem = MODEL_SUBSYSTEM,
                operation = "generate_on_tier",
                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                category = ai.friday.assistant.failure.FailureCategory.MODEL,
                message = "Local model generation failed before a validated response was produced.",
                source = "ModelManager",
                cause = if (failure is ModelGenerationFailure) failure.code.take(64) else failure.javaClass.simpleName,
                state = runtime?.state?.name ?: "UNKNOWN",
                dependency = runtime?.backendId,
                recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY,
                metadata = mapOf(
                    "model_id" to handle.modelId.take(128),
                    "backend_id" to (runtime?.backendId ?: "unknown"),
                    "process_epoch" to (runtime?.processEpoch ?: "unknown"),
                    "runtime_state" to (runtime?.state?.name ?: "UNKNOWN"),
                    "active_model_count" to (runtime?.activeModelCount?.toString() ?: "unknown"),
                    "active_generation_count" to (runtime?.activeGenerationCount?.toString() ?: "unknown")
                ),
                failureCause = cause,
                environment = "isolated_inference_process",
                rootCauseHypothesis = "The local inference backend failed during generation; inspect this process-epoch and resource snapshot.",
                resourceState = resourceState
            )
        )
    }

    private fun unavailableModelFailureCause(reason: String?): ai.friday.assistant.failure.FailureCause {
        val detail = reason.orEmpty()
        return when {
            detail.contains("available RAM", ignoreCase = true) ||
                detail.contains("memory budget", ignoreCase = true) ||
                detail.contains("Nano budget", ignoreCase = true) ||
                detail.contains("resource admission", ignoreCase = true) ||
                detail.contains("resource budget", ignoreCase = true) ->
                ai.friday.assistant.failure.FailureCause.RESOURCE_EXHAUSTION
            detail.contains("unsupported", ignoreCase = true) ||
                detail.contains("incompatible", ignoreCase = true) ||
                detail.contains("fingerprint", ignoreCase = true) ||
                detail.contains("does not support", ignoreCase = true) ||
                detail.contains("does not execute", ignoreCase = true) ||
                detail.contains("cannot execute", ignoreCase = true) ||
                detail.contains("requires the dot-product", ignoreCase = true) ->
                ai.friday.assistant.failure.FailureCause.UNSUPPORTED
            else -> ai.friday.assistant.failure.FailureCause.DEPENDENCY_FAILURE
        }
    }

    private fun unavailableModelReply(handle: ModelHandle): String {
        val reason = modelBackend.unavailableReason(handle)?.trim()?.take(512)
        return if (reason.isNullOrBlank()) {
            MODEL_SERVER_UNREACHABLE_REPLY
        } else {
            "I couldn't load my offline model: " + reason
        }
    }

    /** Record that the dependency answered again, once, after a real gap. */
    private fun reportRecovered() {
        val surface = failureSurface ?: return
        val wasGap = synchronized(gapLock) {
            if (!gapReported) return
            gapReported = false
            lastReportedGapSignature = null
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
        providerType: ModelProviderType?,
        modelPath: String? = null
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
                            modelPath = modelPath,
                            providerType = providerType ?: _activeProvider.value.providerType,
                            tier = tier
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

    /** Updated only after a successful response generated by a real neural ModelHandle. */
    private val _lastNeuralModelId = MutableStateFlow<String?>(null)
    val lastNeuralModelId: StateFlow<String?> = _lastNeuralModelId.asStateFlow()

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
        // A typed gap handle is loaded as a lifecycle token but is not a
        // usable inference model. Never pin it to a turn; send() will then
        // use the explicit offline heuristic provider instead.
        if (modelBackend.isLoaded(handle) && modelBackend.isAvailable(handle)) {
            turnServeHandle.set(handle)
        }
    }

    /** Release the per-turn booking — send() already consumes it at call time. */
    internal fun clearTurnServe(handle: ModelHandle?) {
        if (handle != null) turnServeHandle.compareAndSet(handle, null)
    }

    /** Fire-and-forget conversation send against the active provider. */
    fun send(message: String, listener: ModelGenerationListener? = null) {
        // Consume and pin a turn-booked model synchronously, before the
        // coroutine is scheduled. Otherwise a pressure sweep could unload it
        // in the gap between booking and the first inference instruction.
        val pinned = turnServeHandle.getAndSet(null)?.let(::pinBookedHandle)
        val generationId = generationSequence.incrementAndGet()
        scope.launch {
            val generationJob = currentCoroutineContext().job
            var locked = false
            try {
                sendMutex.lock()
                locked = true
                activeGenerationJob.set(generationJob)
                attemptSend(
                    message,
                    attempt = 0,
                    pinnedHandle = pinned,
                    generationId = generationId,
                    listener = listener
                )
            } finally {
                if (locked) {
                    activeGenerationJob.compareAndSet(generationJob, null)
                    sendMutex.unlock()
                }
                pinned?.let { unpin(it.tier) }
            }
        }
    }

    /** Stop only the generation currently occupying the native single-slot worker. */
    fun cancelCurrentGeneration() {
        activeGenerationJob.get()?.cancel(
            CancellationException("The owner interrupted Friday's current response.")
        )
    }

    private suspend fun generateBackendContent(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions = ModelGenerationOptions.DEFAULT,
        onTextDelta: ((String) -> Unit)? = null
    ): String {
        val streaming = modelBackend as? StreamingModelBackend
            ?: return modelBackend.generate(handle, prompt, options).also { content ->
                if (content.isNotEmpty()) onTextDelta?.invoke(content)
            }
        val generated = StringBuilder()
        var expectedSequence = 0L
        var completed = false
        streaming.generateStream(handle, prompt, options).collect { event ->
            require(event.sequence == expectedSequence) {
                "Inference stream sequence gap: expected $expectedSequence, received ${event.sequence}."
            }
            expectedSequence++
            when (event) {
                is GenerationEvent.TextDelta -> {
                    generated.append(event.text)
                    if (event.text.isNotEmpty()) onTextDelta?.invoke(event.text)
                }
                is GenerationEvent.ReasoningDelta -> Unit
                is GenerationEvent.ToolCall -> throw IllegalStateException(
                    "Conversation stream returned an unhandled tool call."
                )
                is GenerationEvent.Completed -> {
                    if (event.finishReason == ModelGenerationFinishReason.CANCELLED) {
                        throw CancellationException("Local inference was cancelled.")
                    }
                    if (!ModelGenerationFinishReason.isSuccessful(event.finishReason)) {
                        throw ModelGenerationFailure(
                            code = "UNSUCCESSFUL_FINISH_REASON",
                            message = "Local inference ended without successful neural output: ${event.finishReason}"
                        )
                    }
                    completed = true
                }
                is GenerationEvent.Failed -> throw ModelGenerationFailure(
                    code = event.code,
                    message = event.message,
                    retryable = event.retryable
                )
            }
        }
        check(completed) { "Inference stream ended without a terminal completion event." }
        return generated.toString()
    }

    private inline fun notifyGeneration(block: () -> Unit) {
        // Observer failures must never corrupt or cancel the model generation.
        runCatching(block)
    }

    /** Publish a bounded user reply and its diagnostic before the terminal failure status. */
    private fun publishGenerationFailure(operation: String, failure: Throwable): String {
        reportGenerationFailure(operation, failure)
        _lastReply.value = MODEL_SERVER_UNREACHABLE_REPLY
        val detail = (failure as? ModelGenerationFailure)?.code ?: failure.javaClass.simpleName
        _status.value = "generation failed ($detail)"
        return MODEL_SERVER_UNREACHABLE_REPLY
    }

    /** Preserve actionable failure identity without copying exception messages that may contain user data. */
    private fun reportGenerationFailure(operation: String, failure: Throwable) {
        val stack = failure.stackTrace.take(8).joinToString("\n") {
            "${it.className}.${it.methodName}(${it.fileName ?: "Unknown"}:${it.lineNumber})"
        }.take(1600)
        failureSurface?.report(
            ai.friday.assistant.failure.FailureReport(
                subsystem = "MODEL",
                operation = operation,
                severity = ai.friday.assistant.failure.FailureSeverity.ERROR,
                category = ai.friday.assistant.failure.FailureCategory.MODEL,
                message = "Model generation failed (${failure.javaClass.name}).",
                source = "ModelManager.$operation",
                cause = failure.javaClass.name,
                metadata = mapOf("stack" to stack),
                recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
            )
        )
    }

    private suspend fun attemptSend(
        message: String,
        attempt: Int,
        pinnedHandle: PinnedHandle? = null,
        generationId: Long,
        listener: ModelGenerationListener?
    ) {
        notifyGeneration { listener?.onAttemptStarted(generationId, attempt) }
        // A missing pinned model handle means this request is served by the
        // deterministic local heuristic, not by neural inference. Keep that
        // distinction visible in the status surface; lastNeuralModelId is
        // intentionally left unchanged on this path.
        val providerLabel = if (pinnedHandle == null) "heuristic fallback" else "offline"
        // This manager serves only the offline human runtime. Machine-side
        // cloud retries belong to CloudModelRouter and never pass through here.
        val maxRetries = MAX_RETRIES
        _status.value =
            if (attempt == 0) "sending ($providerLabel)" else "retrying $providerLabel (attempt ${attempt + 1})"
        try {
            val result = if (pinnedHandle != null) {
                val content = generateBackendContent(pinnedHandle.handle, message) { delta ->
                    notifyGeneration { listener?.onTextDelta(generationId, attempt, delta) }
                }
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
                ).also { generated ->
                    if (generated.content.isNotEmpty()) {
                        notifyGeneration { listener?.onTextDelta(generationId, attempt, generated.content) }
                    }
                }
            }
            val content = result.content
            if (content.isNotBlank() && result.finishReason != FinishReason.ERROR) {
                if (pinnedHandle != null) {
                    _lastNeuralModelId.value =
                        modelBackend.resolvedModelId(pinnedHandle.handle) ?: pinnedHandle.handle.modelId
                }
                // Publish success status before the reply so downstream
                // observers can classify the reply using the same generation.
                _status.value = "ok ($providerLabel)"
                _lastReply.value = content
                notifyGeneration { listener?.onCompleted(generationId, attempt, content) }
            } else {
                if (attempt < maxRetries) {
                    delay(RETRY_DELAYS_MS.getOrElse(attempt) { RETRY_DELAYS_MS.last() })
                    attemptSend(message, attempt + 1, pinnedHandle, generationId, listener)
                } else {
                    // Make the user-visible fallback authoritative before
                    // publishing failure to status observers or listeners.
                    _lastReply.value = MODEL_SERVER_UNREACHABLE_REPLY
                    notifyGeneration {
                        listener?.onFailed(generationId, attempt, MODEL_SERVER_UNREACHABLE_REPLY)
                    }
                    _status.value = "$providerLabel brain unreachable after ${attempt + 1} attempts"
                }
            }
        } catch (cancelled: CancellationException) {
            _status.value = "cancelled"
            notifyGeneration { listener?.onCancelled(generationId, attempt) }
            throw cancelled
        } catch (failure: ModelGenerationFailure) {
            if (failure.retryable && attempt < maxRetries) {
                delay(RETRY_DELAYS_MS.getOrElse(attempt) { RETRY_DELAYS_MS.last() })
                attemptSend(message, attempt + 1, pinnedHandle, generationId, listener)
            } else {
                reportGenerationFailure("attempt_send", failure)
                _lastReply.value = MODEL_SERVER_UNREACHABLE_REPLY
                notifyGeneration {
                    listener?.onFailed(generationId, attempt, failure.code)
                }
                _status.value = "$providerLabel inference rejected (${failure.code})"
            }
        } catch (e: Exception) {
            if (attempt < maxRetries) {
                delay(RETRY_DELAYS_MS.getOrElse(attempt) { RETRY_DELAYS_MS.last() })
                attemptSend(message, attempt + 1, pinnedHandle, generationId, listener)
            } else {
                reportGenerationFailure("attempt_send", e)
                _lastReply.value = MODEL_SERVER_UNREACHABLE_REPLY
                notifyGeneration {
                    listener?.onFailed(generationId, attempt, e.javaClass.simpleName)
                }
                _status.value =
                    "$providerLabel brain unreachable after ${attempt + 1} attempts (${e.javaClass.simpleName})"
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
     * Suspending production conversation path. It consumes the exact model
     * handle selected for this turn and prefers the backend's real token stream.
     * Legacy/non-streaming backends retain their unary compatibility path.
     */
    suspend fun sendWithContextAsync(
        message: String,
        memoryItems: List<ai.friday.assistant.body.MemoryItem>,
        servingHandle: ModelHandle? = null
    ): String {
        val contextText = if (memoryItems.isNotEmpty()) {
            "\n\n[Context from memory]:\n" + memoryItems.map { "- ${it.content}" }.joinToString("\n")
        } else {
            ""
        }
        val fullMessage = message + contextText
        if (servingHandle != null) turnServeHandle.compareAndSet(servingHandle, null)
        val pinned = servingHandle?.let(::pinBookedHandle)
            ?: return sendWithContext(message, memoryItems)

        return try {
            sendMutex.withLock {
                val generationJob = currentCoroutineContext().job
                activeGenerationJob.set(generationJob)
                try {
                    val unavailable = if (!modelBackend.isAvailable(pinned.handle)) {
                        ModelGenerationFailure(
                            code = "MODEL_UNAVAILABLE",
                            message = "The selected model handle is no longer available for this turn."
                        )
                    } else null
                    if (unavailable != null) {
                        publishGenerationFailure("send_with_context_async", unavailable)
                    } else {
                        val content = generateBackendContent(pinned.handle, fullMessage)
                        if (content.isBlank()) {
                            publishGenerationFailure(
                                "send_with_context_async",
                                ModelGenerationFailure(
                                    code = "EMPTY_GENERATION",
                                    message = "The model stream completed without user-visible text."
                                )
                            )
                        } else {
                            _lastNeuralModelId.value =
                                modelBackend.resolvedModelId(pinned.handle) ?: pinned.handle.modelId
                            _status.value = "ok (offline)"
                            _lastReply.value = content
                            content
                        }
                    }
                } finally {
                    activeGenerationJob.compareAndSet(generationJob, null)
                }
            }
        } catch (cancelled: CancellationException) {
            _status.value = "cancelled"
            throw cancelled
        } catch (failure: Exception) {
            publishGenerationFailure("send_with_context_async", failure)
        } finally {
            unpin(pinned.tier)
        }
    }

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
        ) ?: "Friday's local neural model is unavailable right now; the local fallback is still active."
    }

    internal companion object {
        /** Pressure-aware sweep cadence and idle reclamation grace. */
        const val SWEEP_INTERVAL_MS = 10_000L
        const val PRESSURE_RECLAIM_GRACE_MS = 20_000L
        /**
         * REASONING-TIER-MODEL-GROUND-TRUTH-AND-WIRE: the ON_DEMAND_REASONING
         * tier always wakes the distinct logical reasoning handle rather than
         * reusing the resident handle. The backend resolves this logical handle to the actual on-device artifact;
         * the handle alone never proves that model weights are resident.
         */
        internal const val TIER_MODEL_ID_REASONING = "friday-reasoning:latest"
        internal const val TIER_MODEL_ID_RESIDENT = "friday-resident:latest"

        // The failure-surface vocabulary for a dependency that is absent. The
        // message is a constant so the aggregate key (subsystem|operation|
        // message) is stable across retries and a recovery can find it.
        internal const val MODEL_SUBSYSTEM = "MODEL"
        internal const val MODEL_LOAD_OPERATION = "load"
        internal const val MODEL_GAP_MESSAGE =
            "Friday's local neural model runtime is unavailable or not configured."
        internal const val MODEL_GAP_KEY = "$MODEL_SUBSYSTEM|$MODEL_LOAD_OPERATION|$MODEL_GAP_MESSAGE"

        const val MAX_RETRIES = 2
        val RETRY_DELAYS_MS = longArrayOf(1000L, 2000L)
    }

    private val healthCheckLock = Any()
    @Volatile private var healthCheckJob: Job? = null

    /** Start one cancellable periodic health-check loop. Repeated starts are idempotent. */
    fun startHealthChecks(intervalMs: Long = 30_000) {
        require(intervalMs > 0) { "Health-check interval must be positive." }
        synchronized(healthCheckLock) {
            if (healthCheckJob?.isActive == true) return
            healthCheckJob = scope.launch {
                while (true) {
                    kotlinx.coroutines.delay(intervalMs)
                    try {
                        health()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        failureSurface?.report(
                            ai.friday.assistant.failure.FailureReport(
                                subsystem = "MODEL",
                                operation = "health_check",
                                severity = ai.friday.assistant.failure.FailureSeverity.WARNING,
                                category = ai.friday.assistant.failure.FailureCategory.MODEL,
                                message = "Model health check failed: ${failure.javaClass.simpleName}",
                                source = "ModelManager.startHealthChecks",
                                cause = failure.javaClass.name,
                                recoverability = ai.friday.assistant.failure.Recoverability.RETRYABLE,
                                recoveryAction = ai.friday.assistant.failure.RecoveryAction.RETRY
                            )
                        )
                    }
                }
            }
        }
    }

    /** Stop the periodic health-check loop when its owning runtime is stopped. */
    fun stopHealthChecks() {
        synchronized(healthCheckLock) {
            healthCheckJob?.cancel()
            healthCheckJob = null
        }
    }
}