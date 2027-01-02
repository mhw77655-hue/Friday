package ai.friday.assistant.model.asm

import android.content.Context
import ai.friday.assistant.model.ModelBackend
import ai.friday.assistant.model.ModelBackendIdentity
import ai.friday.assistant.model.ModelBackendLifecycle
import ai.friday.assistant.model.ModelBackendCapability
import ai.friday.assistant.model.ModelBackendCapabilities
import ai.friday.assistant.model.GenerationEvent
import ai.friday.assistant.model.StreamingModelBackend
import ai.friday.assistant.model.PointEmbeddingModelBackend
import ai.friday.assistant.model.ModelBackendWorkerTelemetry
import ai.friday.assistant.model.WorkerProcessTelemetrySnapshot
import ai.friday.assistant.model.ModelGenerationOptions
import ai.friday.assistant.model.ModelGenerationFailure
import ai.friday.assistant.model.ModelGenerationFinishReason
import ai.friday.assistant.model.ModelBackendConfig
import ai.friday.assistant.model.ModelHandle
import ai.friday.assistant.model.storage.OfflineModelLibrary
import ai.friday.assistant.model.storage.OfflineModelCatalog
import ai.friday.assistant.model.storage.GgufInspector
import ai.friday.assistant.model.storage.Aarch64GgufRuntimeCapabilities
import ai.friday.assistant.model.storage.UniversalGgufImporter
import ai.friday.assistant.symbiosis.ModelAdmission
import ai.friday.assistant.symbiosis.ModelWorkingSetEstimate
import ai.friday.assistant.symbiosis.NanoSymbioticController
import ai.friday.assistant.symbiosis.SymbioticMode
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

/**
 * Convert the inspector's tensor-level profile into the exact admission input
 * used by both imported and pinned catalog models. Incomplete estimates remain
 * incomplete so Nano fails closed rather than treating file size as RAM usage.
 */
internal fun modelWorkingSetEstimate(
    fileBytes: Long,
    profile: ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
): ModelWorkingSetEstimate = ModelWorkingSetEstimate(
    modelFileBytes = fileBytes,
    directWeightBytes = profile.directWeightBytes,
    convertedWeightBytes = profile.convertedWeightBytes,
    auxiliaryBytes = profile.auxiliaryBytes,
    complete = profile.hasCompleteEstimate,
    // Raw GGUF stays anonymous. Only OfflineModelLibrary's verified ASMBIN
    // profile may carry a file-backed subset into Nano admission.
    fileBackedWeightBytes = profile.fileBackedWeightBytes,
    nativeArtifactProof = profile.nativeArtifactProof,
    contextBytesPerToken = profile.contextBytesPerToken
)

/**
 * Friday-owned offline model policy around the llm.asm AArch64 worker.
 *
 * It preserves the app-private model vault and Nano admission/re-admission.
 * Built-in Qwen profiles remain optional presets. User-imported GGUF files
 * are resolved by registry ID and admitted by parsed architecture, not by
 * model filename or a pinned upstream checksum. The packaged worker currently
 * executes the qwen3 and qwen35 GGUF architectures only.
 */
class NanoAwareAarch64AsmBackend(
    context: Context,
    workerExecutable: File,
    private val workerSupportsQ4K: Boolean = true
) : StreamingModelBackend, PointEmbeddingModelBackend, ModelBackendWorkerTelemetry, ModelBackendIdentity, ModelBackendLifecycle {
    override val backendId: String = "aarch64.asm.nano"

    private data class ActiveModel(
        val innerHandle: ModelHandle,
        val file: File,
        val selectedModelId: String,
        val requestedContext: Int,
        val effectiveConfig: ModelBackendConfig,
        val workingSet: ModelWorkingSetEstimate
    )

    private val appContext = context.applicationContext
    private val modelLibrary = OfflineModelLibrary.shared(appContext)
    private val worker = Aarch64AsmModelBackend(workerExecutable)
    private val nextHandle = AtomicLong(0)
    private val active = ConcurrentHashMap<ModelHandle, ActiveModel>()
    private val unavailable = ConcurrentHashMap<ModelHandle, String>()

    @Volatile private var nano: NanoSymbioticController? = null

    fun attachNanoSymbiosis(controller: NanoSymbioticController) {
        nano = controller
    }

    override suspend fun loadModel(config: ModelBackendConfig): ModelHandle {
        val handle = ModelHandle(nextHandle.incrementAndGet(), config.modelId)
        val controller = nano
        if (controller == null) {
            unavailable[handle] = "Nano has not measured this phone; offline model loading was deferred."
            return handle
        }

        val reasoningAlias = config.modelPath.isNullOrBlank() && (
            config.modelId.equals("friday-reasoning:latest", ignoreCase = true) ||
                config.modelId.equals("reasoning", ignoreCase = true) ||
                config.modelId.equals("advanced", ignoreCase = true)
            )
        val residentAlias = config.modelPath.isNullOrBlank() && (
            config.modelId.equals("friday-resident:latest", ignoreCase = true) ||
                config.modelId.equals("resident", ignoreCase = true)
            )

        val candidateIds = when {
            reasoningAlias -> listOf(OfflineModelCatalog.reasoning.id)
            residentAlias -> listOf(OfflineModelCatalog.resident.id)
            else -> listOf(config.modelId)
        }
        // Imported IDs (imported:<uuid>) carry no tier semantics. Use the
        // ModelManager's explicit lifecycle tier, or a validated per-load
        // override, rather than silently assigning every imported resident a
        // 4096-token reasoning context. This materially changes KV/workspace
        // admission on constrained phones.
        val requestedContext = requestedContextTokens(config)
        var selectedFile: File? = null
        var selectedId = config.modelId
        var admission: ModelAdmission? = null
        var selectedWorkingSet: ModelWorkingSetEstimate? = null
        var lastReason = "No compatible local GGUF model is selected."
        val importedRequest = config.modelId.startsWith("imported:") && !config.modelPath.isNullOrBlank()

        if (importedRequest) {
            val importedId = config.modelId.removePrefix("imported:")
            val file = runCatching { File(config.modelPath!!).canonicalFile }.getOrNull()
            val importedRoot = File(appContext.filesDir, "models/imported").canonicalFile
            if (file == null || !file.path.startsWith(importedRoot.path + File.separator)) {
                lastReason = "Imported model path is outside Friday's private GGUF vault."
            } else {
                val registered = try {
                    UniversalGgufImporter(appContext).verifyRegistered(importedId, file)
                } catch (error: Exception) {
                    null
                }
                if (registered == null) {
                    lastReason = "Imported model registry or SHA-256 verification failed."
                } else {
                    val inspection = try {
                        GgufInspector.inspect(file)
                    } catch (error: Exception) {
                        lastReason = error.message ?: "Imported GGUF structure is invalid."
                        null
                    }
                    if (inspection != null) {
                        val incompatibility = Aarch64GgufRuntimeCapabilities.rejectionReason(inspection, workerSupportsQ4K)
                        if (incompatibility != null) {
                            lastReason = incompatibility
                        } else {
                            val workingSet = modelWorkingSetEstimate(
                                fileBytes = file.length(),
                                profile = inspection.runtimeMemoryProfile
                            )
                            val gate = controller.admitModel(workingSet, requestedContext)
                            if (gate.allowed) {
                                selectedFile = file
                                selectedId = config.modelId
                                admission = gate
                                selectedWorkingSet = workingSet
                            } else {
                                lastReason = gate.reason
                            }
                        }
                    }
                }
            }
        } else for (candidateId in candidateIds) {
            val asset = OfflineModelCatalog.all.firstOrNull { it.id == candidateId } ?: continue
            val sourceFile = modelLibrary.installedFile(asset)
            val configuredFile = config.modelPath?.let(::File)
            val hasPinnedNativeArtifact = asset.nativeArtifactSha256 != null &&
                (asset.nativeArtifactBytes ?: 0L) > 0L
            val nativeFile = modelLibrary.nativeArtifactFile(asset)
            if (configuredFile != null &&
                configuredFile.canonicalFile != sourceFile.canonicalFile &&
                (!hasPinnedNativeArtifact || configuredFile.canonicalFile != nativeFile.canonicalFile)) continue
            if (!modelLibrary.isVerifiedInstalled(asset)) continue
            val inspection = try {
                GgufInspector.inspect(sourceFile)
            } catch (error: Exception) {
                lastReason = error.message ?: "Pinned catalog GGUF structure is invalid."
                continue
            }
            val incompatibility = Aarch64GgufRuntimeCapabilities.rejectionReason(
                inspection,
                workerSupportsQ4K
            )
            if (incompatibility != null) {
                lastReason = incompatibility
                continue
            }
            val selectedArtifactFile: File
            val profileForAdmission: ai.friday.assistant.model.storage.GgufRuntimeMemoryProfile
            if (hasPinnedNativeArtifact) {
                // Only the pinned Q8_0 resident model has an independently
                // verified ASMBIN conversion. Other catalog GGUFs remain fully
                // anonymous and receive no file-backed memory credit.
                val convertedArtifact = try {
                    modelLibrary.ensureNativeArtifact(asset)
                } catch (error: Exception) {
                    lastReason = error.message ?: "Pinned native ASMBIN conversion failed."
                    continue
                }
                if (!modelLibrary.isVerifiedNativeArtifact(asset) || !convertedArtifact.file.isFile) {
                    lastReason = "Pinned native ASMBIN verification marker is missing."
                    continue
                }
                selectedArtifactFile = convertedArtifact.file
                profileForAdmission = try {
                    inspection.runtimeMemoryProfile.withVerifiedNativeAsmbin(convertedArtifact)
                } catch (error: Exception) {
                    lastReason = error.message ?: "Pinned native memory profile is not eligible for file-backed accounting."
                    continue
                }
            } else {
                selectedArtifactFile = sourceFile
                profileForAdmission = inspection.runtimeMemoryProfile
            }
            val workingSet = modelWorkingSetEstimate(
                fileBytes = sourceFile.length(),
                profile = profileForAdmission
            )
            val gate = controller.admitModel(workingSet, requestedContext)
            if (!gate.allowed) {
                lastReason = gate.reason
                continue
            }
            selectedFile = selectedArtifactFile
            selectedId = asset.id
            admission = gate
            selectedWorkingSet = workingSet
            break
        }

        if (selectedFile == null || admission == null) {
            // Preserve the actual rejection reason. A missing model, an
            // incompatible GGUF, and a RAM-admission denial are different
            // failures and must not be collapsed into a generic Nano-budget error.
            unavailable[handle] = lastReason
            return handle
        }

        val file = selectedFile
        val gate = admission
        val workingSet = selectedWorkingSet ?: run {
            unavailable[handle] = "GGUF resident-memory profile is unavailable; refusing model load rather than falling back to a file-size estimate."
            return handle
        }
        val effective = withAdmission(config.copy(modelId = selectedId, modelPath = file.absolutePath), gate)
        val startedAt = System.nanoTime()
        return try {
            val inner = worker.loadModel(effective)
            active[handle] = ActiveModel(
                innerHandle = inner,
                file = file,
                selectedModelId = selectedId,
                requestedContext = gate.contextTokens,
                effectiveConfig = effective,
                workingSet = workingSet
            )
            controller.recordOutcome("model_load:$selectedId", true, elapsedMs(startedAt))
            handle
        } catch (error: Exception) {
            controller.recordOutcome("model_load:$selectedId", false, elapsedMs(startedAt))
            unavailable[handle] = error.message ?: "The local AArch64 assembly worker could not load the model."
            handle
        }
    }

    override suspend fun generate(handle: ModelHandle, prompt: String): String =
        generate(handle, prompt, ModelGenerationOptions.DEFAULT)

    override suspend fun generate(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): String {
        unavailable[handle]?.let { reason ->
            throw ModelGenerationFailure("MODEL_UNAVAILABLE", reason)
        }
        var model = active[handle]
            ?: throw IllegalStateException("The requested offline AArch64 model handle is not loaded.")
        val controller = nano
            ?: throw ModelGenerationFailure(
                "RESOURCE_GOVERNOR_UNAVAILABLE",
                "Nano's phone resource governor is unavailable."
            )

        val gate = controller.admitLoadedModelTurn(model.workingSet, model.requestedContext)
        if (!gate.allowed) {
            if (gate.shouldUnloadResidentModel) {
                worker.unloadModel(model.innerHandle)
                active.remove(handle)
                unavailable[handle] = modelAdmissionPauseDetail(gate.reason)
            }
            // A turn that cannot fit its incremental scratch/KV budget is
            // deferred without evicting a healthy resident model. Genuine
            // Android/kernel/thermal pressure still reclaims it above.
            throw ModelGenerationFailure(
                "RESOURCE_ADMISSION_DENIED",
                modelAdmissionPauseMessage(gate.reason)
            )
        }

        // The worker's thread pool and KV allocation are fixed at process load.
        // If the selected context/threads changed, unload first, then run the
        // full model-load admission against the newly freed host memory.
        val revisedConfig = withAdmission(model.effectiveConfig, gate)
        val runtimeBudgetChanged =
            revisedConfig.params["context_window"] != model.effectiveConfig.params["context_window"] ||
                revisedConfig.params["threads"] != model.effectiveConfig.params["threads"]
        if (runtimeBudgetChanged) {
            worker.unloadModel(model.innerHandle)
            val reloadGate = controller.admitModel(model.workingSet, gate.contextTokens)
            if (!reloadGate.allowed) {
                active.remove(handle)
                unavailable[handle] = modelAdmissionPauseDetail(reloadGate.reason)
                throw ModelGenerationFailure(
                    "RESOURCE_BUDGET_RELOAD_FAILED",
                    modelAdmissionPauseMessage(reloadGate.reason)
                )
            }
            val reloadConfig = withAdmission(model.effectiveConfig, reloadGate)
            val reloaded = try {
                worker.loadModel(reloadConfig)
            } catch (error: Exception) {
                active.remove(handle)
                unavailable[handle] = error.message ?: "Could not reload under the updated Nano budget."
                throw ModelGenerationFailure(
                    "RESOURCE_BUDGET_RELOAD_FAILED",
                    error.message ?: "Could not reload under the updated Nano budget.",
                    cause = error
                )
            }
            model = model.copy(
                innerHandle = reloaded,
                requestedContext = reloadGate.contextTokens,
                effectiveConfig = reloadConfig
            )
            active[handle] = model
        }

        val startedAt = System.nanoTime()
        return try {
            val text = worker.generate(model.innerHandle, prompt, options)
            controller.recordOutcome(modelInferenceOutcomeKey(model.selectedModelId), text.isNotBlank(), elapsedMs(startedAt))
            if (text.isBlank()) throw IllegalStateException("The local AArch64 worker returned an empty response.")
            text
        } catch (error: Exception) {
            controller.recordOutcome(modelInferenceOutcomeKey(model.selectedModelId), false, elapsedMs(startedAt))
            throw error
        }
    }

    override suspend fun embedPoints(handle: ModelHandle, texts: List<String>): List<FloatArray> {
        unavailable[handle]?.let { reason ->
            throw ModelGenerationFailure("MODEL_UNAVAILABLE", reason)
        }
        val model = active[handle]
            ?: throw IllegalStateException("The requested offline AArch64 model handle is not loaded.")
        val controller = nano
            ?: throw ModelGenerationFailure(
                "RESOURCE_GOVERNOR_UNAVAILABLE",
                "Nano's phone resource governor is unavailable."
            )
        val gate = controller.admitLoadedModelTurn(model.workingSet, model.requestedContext)
        if (!gate.allowed) {
            if (gate.shouldUnloadResidentModel) {
                worker.unloadModel(model.innerHandle)
                active.remove(handle)
                unavailable[handle] = modelAdmissionPauseDetail(gate.reason)
            }
            throw ModelGenerationFailure(
                "RESOURCE_ADMISSION_DENIED",
                modelAdmissionPauseMessage(gate.reason)
            )
        }
        if (gate.contextTokens < model.requestedContext) {
            throw ModelGenerationFailure(
                "RESOURCE_BUDGET_CHANGED",
                "The loaded model context exceeds current Nano admission; point embeddings are deferred until the model is safely reloaded."
            )
        }

        val startedAt = System.nanoTime()
        return try {
            val vectors = worker.embedPoints(model.innerHandle, texts)
            controller.recordOutcome(
                "model_embedding:${model.selectedModelId}",
                vectors.size == texts.size,
                elapsedMs(startedAt)
            )
            vectors
        } catch (cancelled: CancellationException) {
            controller.recordOutcome(
                "model_embedding:${model.selectedModelId}", false, elapsedMs(startedAt)
            )
            throw cancelled
        } catch (error: Exception) {
            controller.recordOutcome(
                "model_embedding:${model.selectedModelId}", false, elapsedMs(startedAt)
            )
            throw error
        }
    }

    override fun capabilities(): ModelBackendCapabilities = worker.capabilities()

    override fun workerTelemetrySnapshot(): WorkerProcessTelemetrySnapshot? =
        worker.workerTelemetrySnapshot()

    /** Preserve Nano admission while exposing the worker's real token stream. */
    override fun generateStream(handle: ModelHandle, prompt: String): Flow<GenerationEvent> =
        generateStream(handle, prompt, ModelGenerationOptions.DEFAULT)

    override fun generateStream(
        handle: ModelHandle,
        prompt: String,
        options: ModelGenerationOptions
    ): Flow<GenerationEvent> = flow {
        unavailable[handle]?.let { reason ->
            emit(GenerationEvent.Failed(0, "MODEL_UNAVAILABLE", reason))
            return@flow
        }
        var model = active[handle]
            ?: throw IllegalStateException("The requested offline AArch64 model handle is not loaded.")
        val controller = nano
        if (controller == null) {
            emit(
                GenerationEvent.Failed(
                    0,
                    "RESOURCE_GOVERNOR_UNAVAILABLE",
                    "Nano's phone resource governor is unavailable."
                )
            )
            return@flow
        }

        val gate = controller.admitLoadedModelTurn(model.workingSet, model.requestedContext)
        if (!gate.allowed) {
            if (gate.shouldUnloadResidentModel) {
                worker.unloadModel(model.innerHandle)
                active.remove(handle)
                unavailable[handle] = modelAdmissionPauseDetail(gate.reason)
            }
            emit(
                GenerationEvent.Failed(
                    0,
                    "RESOURCE_ADMISSION_DENIED",
                    modelAdmissionPauseMessage(gate.reason)
                )
            )
            return@flow
        }

        val revisedConfig = withAdmission(model.effectiveConfig, gate)
        val runtimeBudgetChanged =
            revisedConfig.params["context_window"] != model.effectiveConfig.params["context_window"] ||
                revisedConfig.params["threads"] != model.effectiveConfig.params["threads"]
        if (runtimeBudgetChanged) {
            worker.unloadModel(model.innerHandle)
            val reloadGate = controller.admitModel(model.workingSet, gate.contextTokens)
            if (!reloadGate.allowed) {
                active.remove(handle)
                unavailable[handle] = modelAdmissionPauseDetail(reloadGate.reason)
                emit(
                    GenerationEvent.Failed(
                        0,
                        "RESOURCE_BUDGET_RELOAD_FAILED",
                        modelAdmissionPauseMessage(reloadGate.reason)
                    )
                )
                return@flow
            }
            val reloadConfig = withAdmission(model.effectiveConfig, reloadGate)
            val reloaded = try {
                worker.loadModel(reloadConfig)
            } catch (error: Exception) {
                active.remove(handle)
                unavailable[handle] = error.message ?: "Could not reload under the updated Nano budget."
                emit(
                    GenerationEvent.Failed(
                        0,
                        "RESOURCE_BUDGET_RELOAD_FAILED",
                        error.message ?: "Could not reload under the updated Nano budget."
                    )
                )
                return@flow
            }
            model = model.copy(
                innerHandle = reloaded,
                requestedContext = reloadGate.contextTokens,
                effectiveConfig = reloadConfig
            )
            active[handle] = model
        }

        val startedAt = System.nanoTime()
        var sequence = 0L
        var producedText = false
        var successful = false
        try {
            worker.generateStream(model.innerHandle, prompt, options).collect { event ->
                sequence = maxOf(sequence, event.sequence + 1)
                when (event) {
                    is GenerationEvent.TextDelta -> if (event.text.isNotEmpty()) producedText = true
                    is GenerationEvent.Completed -> successful =
                        producedText && ModelGenerationFinishReason.isSuccessful(event.finishReason)
                    is GenerationEvent.Failed -> successful = false
                    else -> Unit
                }
                emit(event)
            }
            controller.recordOutcome(
                modelInferenceOutcomeKey(model.selectedModelId),
                successful,
                elapsedMs(startedAt)
            )
        } catch (cancelled: CancellationException) {
            controller.recordOutcome(
                modelInferenceOutcomeKey(model.selectedModelId),
                false,
                elapsedMs(startedAt)
            )
            throw cancelled
        } catch (error: Exception) {
            controller.recordOutcome(
                modelInferenceOutcomeKey(model.selectedModelId),
                false,
                elapsedMs(startedAt)
            )
            emit(GenerationEvent.Failed(
                sequence,
                "LOCAL_INFERENCE_FAILED",
                error.message ?: "The local inference worker failed."
            ))
        }
    }

    override suspend fun unloadModel(handle: ModelHandle) {
        unavailable.remove(handle)
        active.remove(handle)?.let { worker.unloadModel(it.innerHandle) }
    }

    override fun isLoaded(handle: ModelHandle): Boolean =
        active.containsKey(handle) || unavailable.containsKey(handle)

    override fun isAvailable(handle: ModelHandle): Boolean {
        val model = active[handle] ?: return false
        return worker.isAvailable(model.innerHandle)
    }

    override fun resolvedModelId(handle: ModelHandle): String? =
        active[handle]?.takeIf { worker.isAvailable(it.innerHandle) }?.selectedModelId

    override fun unavailableReason(handle: ModelHandle): String? = unavailable[handle]

    /** Release every isolated worker if Android tears down the inference service. */
    override fun closeAll() {
        active.clear()
        unavailable.clear()
        worker.closeAll()
    }

    private fun withAdmission(
        config: ModelBackendConfig,
        admission: ModelAdmission
    ): ModelBackendConfig {
        val threads = when (admission.plan.mode) {
            SymbioticMode.CRITICAL, SymbioticMode.ECO -> 1
            SymbioticMode.BALANCED -> 2
            SymbioticMode.PERFORMANCE -> Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        }
        return config.copy(
            params = config.params + mapOf(
                "context_window" to admission.contextTokens.toString(),
                "threads" to threads.toString()
            )
        )
    }

    private fun elapsedMs(startedAtNs: Long): Long =
        ((System.nanoTime() - startedAtNs) / 1_000_000L).coerceAtLeast(0L)

    internal companion object {
        /** Keep context admission aligned with the tier ModelManager actually requested. */
        fun requestedContextTokens(config: ModelBackendConfig): Int =
            config.params["context_window"]?.toIntOrNull()?.coerceIn(512, 8192)
                ?: when (config.tier) {
                    ai.friday.assistant.model.ModelTier.RESIDENT -> 512
                    ai.friday.assistant.model.ModelTier.ON_DEMAND_REASONING -> 4096
                    else -> {
                        val residentAlias =
                            config.modelId.equals(OfflineModelCatalog.resident.id, ignoreCase = true) ||
                                (config.modelPath.isNullOrBlank() && (
                                    config.modelId.equals("friday-resident:latest", ignoreCase = true) ||
                                        config.modelId.equals("resident", ignoreCase = true)
                                    ))
                        if (residentAlias) 512 else 4096
                    }
                }
    }
}
