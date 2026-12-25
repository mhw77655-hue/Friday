package ai.friday.assistant.symbiosis

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import ai.friday.assistant.model.ResourceSnapshot

/** A point-in-time view of the host, deliberately independent of Android APIs. */
data class HostResourceState(
    val availableMemoryMb: Long,
    val cpuLoadPercent: Double,
    val thermalLevel: Int,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val availableStorageMb: Long = -1L,
    /** Android's LMK pressure signal, stronger than a free-RAM estimate. */
    val lowMemory: Boolean = false,
    /** Fresh Shizuku PSI assessment: null unavailable, 0 normal, 1 elevated, 2 severe. */
    val systemMemoryPressureLevel: Int? = null,
    /** Recent Android LOW_MEMORY exits and/or kernel OOM-kill delta; zero when neither source observes one. */
    val recentOomKills: Long = 0L,
    /** LOW_MEMORY and EXCESSIVE_RESOURCE exits for Friday's processes in the rolling 24-hour window. */
    val recentResourceExitCount: Long = 0L,
    /** CPU utilization provenance; unknown/stale samples must not trigger ECO mode. */
    val cpuLoadStatus: String = "available",
    /** Independent ActivityManager reading, retained for diagnostics and source comparison. */
    val androidAvailableMemoryMb: Long = availableMemoryMb,
    /** Independent kernel MemAvailable reading; null means Shizuku telemetry unavailable. */
    val kernelAvailableMemoryMb: Long? = null,
    /** Which sources contributed to the conservative available-memory decision. */
    val memoryReadingStatus: String = "android_activity_manager",
    /** Total physical RAM, used to scale the OS headroom reserved before a new model load. */
    val totalMemoryMb: Long = 0L,
    /** Android's low-memory threshold; admission keeps additional headroom above it. */
    val memoryThresholdMb: Long = 0L
)

/**
 * The model gate combines overlapping safety signals by taking their maximum,
 * not their sum. Nano's adaptive reserve, host-study reserve, Liquid reserve,
 * and the Android floor all protect the same free-memory pool; subtracting
 * them additively double-counts that protection and can starve model loading.
 */
internal fun effectiveModelAdmissionReserveMb(
    adaptiveReserveMb: Long,
    hostStudyReserveMb: Long,
    learnedReasoningReserveMb: Long,
    totalMemoryMb: Long = 0L,
    memoryThresholdMb: Long = 0L
): Long {
    // A 512–768 MB reserve proved too small on the 7.23 GiB test handset:
    // system apps were killed with MemFree ~170 MiB and MemAvailable ~1.86 GiB.
    // Keep at least 1.5 GiB for Android and scale upward on larger devices.
    val proportionalOsReserve = totalMemoryMb.coerceAtLeast(0L) / 5L
    val thresholdReserve = if (memoryThresholdMb > 0L) memoryThresholdMb + 512L else 0L
    return maxOf(
        1_536L,
        proportionalOsReserve,
        thresholdReserve,
        adaptiveReserveMb.coerceAtLeast(0L),
        hostStudyReserveMb.coerceAtLeast(0L),
        learnedReasoningReserveMb.coerceAtLeast(0L)
    )
}

internal const val DEFAULT_CONTEXT_BYTES_PER_TOKEN = 229_376L
private const val LEGACY_CONTEXT_BYTES_PER_TOKEN = 62_915L
private const val BYTES_PER_MIB = 1024L * 1024L

internal fun contextMemoryMb(contextTokens: Int, bytesPerToken: Long): Long {
    require(contextTokens >= 0 && bytesPerToken > 0L)
    val bytes = Math.multiplyExact(contextTokens.toLong(), bytesPerToken)
    return if (bytes == 0L) 0L else Math.addExact(bytes, BYTES_PER_MIB - 1L) / BYTES_PER_MIB
}

internal const val MODEL_LOAD_RUNTIME_OVERHEAD_MB = 512L
/** Additional non-model process allowance for Sherpa/ONNX voice inference. */
internal const val VOICE_MODEL_RUNTIME_OVERHEAD_MB = 192L

/** Headroom available to a new model after OS reserve and native-worker allowance. */
internal fun effectiveModelAdmissionHeadroomMb(
    rawAvailableMemoryMb: Long,
    adaptiveReserveMb: Long,
    hostStudyReserveMb: Long,
    learnedReasoningReserveMb: Long,
    totalMemoryMb: Long = 0L,
    memoryThresholdMb: Long = 0L
): Long = (
    rawAvailableMemoryMb.coerceAtLeast(0L) -
        effectiveModelAdmissionReserveMb(
            adaptiveReserveMb,
            hostStudyReserveMb,
            learnedReasoningReserveMb,
            totalMemoryMb,
            memoryThresholdMb
        ) - MODEL_LOAD_RUNTIME_OVERHEAD_MB
    ).coerceAtLeast(0L)

enum class SymbioticMode { CRITICAL, ECO, BALANCED, PERFORMANCE }

/** The current workload envelope NAE recommends for Friday's own organs. */
data class SymbioticPlan(
    val mode: SymbioticMode,
    val contextTokenBudget: Int,
    val maxConcurrentExpensiveTasks: Int,
    val allowBackgroundConsolidation: Boolean,
    val memoryReserveMb: Long,
    val reason: String
)

data class WorkloadEvidence(
    val samples: Int = 0,
    val successes: Int = 0,
    val failureStreak: Int = 0,
    val latencyEmaMs: Double = 0.0,
    val peakMemoryMb: Long = 0L
) {
    val successRate: Double
        get() = if (samples == 0) 1.0 else successes.toDouble() / samples
}

data class ModelWorkingSetEstimate(
    val modelFileBytes: Long,
    val directWeightBytes: Long,
    val convertedWeightBytes: Long,
    val auxiliaryBytes: Long,
    val complete: Boolean,
    /** Subset of weights mapped read-only from a verified native artifact. */
    val fileBackedWeightBytes: Long = 0L,
    /** Unforgeable-by-call-site proof returned by OfflineModelLibrary after digest verification. */
    val nativeArtifactProof: ai.friday.assistant.model.storage.VerifiedNativeModelArtifact? = null,
    /** Native K+V cache bytes per token, derived from GGUF architecture metadata. */
    val contextBytesPerToken: Long? = null
) {
    init {
        require(modelFileBytes > 0L)
        require(directWeightBytes >= 0L && convertedWeightBytes >= 0L && auxiliaryBytes >= 0L)
        Math.addExact(
            Math.addExact(directWeightBytes, convertedWeightBytes),
            auxiliaryBytes
        )
        require(fileBackedWeightBytes >= 0L &&
            fileBackedWeightBytes <= directWeightBytes + convertedWeightBytes)
        require(fileBackedWeightBytes == 0L ||
            nativeArtifactProof?.mappedWeightBytes == fileBackedWeightBytes) {
            "File-backed weight credit requires the exact verified native artifact proof."
        }
        require(nativeArtifactProof == null || (
            nativeArtifactProof.file.isFile &&
                nativeArtifactProof.file.length() == nativeArtifactProof.bytes
        )) { "The verified native artifact proof no longer points to the expected file." }
        require(contextBytesPerToken == null || contextBytesPerToken > 0L)
        require(!complete || contextBytesPerToken != null) {
            "A complete GGUF working-set estimate must include native K/V cache geometry."
        }
    }
}

data class ModelAdmission(
    val allowed: Boolean,
    val contextTokens: Int,
    val requiredMemoryMb: Long,
    val reason: String,
    val plan: SymbioticPlan,
    /** Anonymous portion of the model weights; mapped pages are reported separately. */
    val estimatedResidentWeightMb: Long = 0L,
    /** Full initial-load weight budget, including every file-backed tensor page. */
    val estimatedWeightWorkingSetMb: Long = 0L,
    val directWeightMb: Long = 0L,
    val convertedWeightMb: Long = 0L,
    val auxiliaryMemoryMb: Long = 0L,
    /** Read-only file-backed tensor bytes; reclaimable by the OS, not anonymous worker allocation. */
    val fileBackedWeightMb: Long = 0L,
    /** Conservative K+V cache reservation for the selected context. */
    val estimatedContextMemoryMb: Long = 0L,
    val contextBytesPerToken: Long = 0L,
    /** True when this admission covers a turn using weights already resident in the worker. */
    val residentWeightsAlreadyLoaded: Boolean = false,
    /** Reclaim the resident worker only for genuine host-pressure blockers, not a small turn budget. */
    val shouldUnloadResidentModel: Boolean = false
)

/**
 * NAE's first adaptive policy.
 *
 * It learns from measured workload outcomes, not from arbitrary self-modifying
 * code. The policy can change its own operating envelope; it cannot change
 * Android settings, kill other apps, or rewrite Friday. Those powers require
 * separate explicit capabilities and approval.
 */
class NanoSymbioticPolicy {
    private val evidence = ConcurrentHashMap<String, WorkloadEvidence>()

    fun recordOutcome(
        organ: String,
        succeeded: Boolean,
        latencyMs: Long,
        peakMemoryMb: Long = 0L
    ) {
        require(organ.isNotBlank())
        val key = organ.trim().lowercase()
        evidence.compute(key) { _, old ->
            val prior = old ?: WorkloadEvidence()
            val nextSamples = prior.samples + 1
            val latency = if (prior.samples == 0) latencyMs.toDouble()
                else prior.latencyEmaMs * 0.8 + latencyMs.coerceAtLeast(0).toDouble() * 0.2
            WorkloadEvidence(
                samples = nextSamples,
                successes = prior.successes + if (succeeded) 1 else 0,
                failureStreak = if (succeeded) 0 else prior.failureStreak + 1,
                latencyEmaMs = latency,
                peakMemoryMb = max(prior.peakMemoryMb, peakMemoryMb)
            )
        }
    }

    fun evidenceFor(organ: String): WorkloadEvidence =
        evidence[organ.trim().lowercase()] ?: WorkloadEvidence()

    fun allEvidence(): Map<String, WorkloadEvidence> = evidence.toMap()

    /** Stable, small persistence representation; no conversation or user content. */
    fun restore(records: Map<String, WorkloadEvidence>) {
        evidence.clear()
        records.forEach { (key, value) ->
            if (key.isNotBlank()) evidence[key.lowercase()] = value
        }
    }

    /**
     * Admit an actual GGUF load against current host measurements and NAE's
     * learned operating envelope. Weight size is not treated as runtime RAM.
     */
    fun admitModel(
        host: HostResourceState,
        modelBytes: Long,
        requestedContextTokens: Int,
        additionalReserveMb: Long = 0L,
        runtimeOverheadMb: Long = MODEL_LOAD_RUNTIME_OVERHEAD_MB
    ): ModelAdmission {
        val legacyWeightWorkingSetMb =
            ceil(modelBytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0) * 1.08).toLong()
        return admitModelInternal(
            host = host,
            modelBytes = modelBytes,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = additionalReserveMb,
            runtimeOverheadMb = runtimeOverheadMb,
            residentWeightMb = legacyWeightWorkingSetMb,
            weightWorkingSetMb = legacyWeightWorkingSetMb,
            directWeightMb = 0L,
            convertedWeightMb = 0L,
            auxiliaryMemoryMb = 0L,
            contextBytesPerToken = LEGACY_CONTEXT_BYTES_PER_TOKEN,
            estimateDescription = "conservative full-file"
        )
    }

    /**
     * Admission for the pinned loader. Raw GGUF matrix bytes are never treated
     * as file-backed. Until a verifier-backed native artifact type is added,
     * every model weight byte is charged as anonymous memory.
     */
    fun admitModel(
        host: HostResourceState,
        workingSet: ModelWorkingSetEstimate,
        requestedContextTokens: Int,
        additionalReserveMb: Long = 0L
    ): ModelAdmission {
        if (!workingSet.complete || workingSet.contextBytesPerToken == null) {
            return ModelAdmission(
                allowed = false,
                contextTokens = 0,
                requiredMemoryMb = Long.MAX_VALUE,
                reason = "GGUF resident-memory profile or native K/V cache geometry is incomplete; refusing model load rather than guessing allocations.",
                plan = plan(host)
            )
        }
        val allWeightBytes = Math.addExact(
            Math.addExact(workingSet.directWeightBytes, workingSet.convertedWeightBytes),
            workingSet.auxiliaryBytes
        )
        // ModelWorkingSetEstimate accepts file-backed credit only when its verified-native-artifact flag is true.
        val anonymousWeightBytes = Math.subtractExact(allWeightBytes, workingSet.fileBackedWeightBytes)
        val residentWeightMb = ceil(anonymousWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val weightWorkingSetMb = ceil(allWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val directWeightMb = ceil(workingSet.directWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val convertedWeightMb = ceil(workingSet.convertedWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val auxiliaryMemoryMb = ceil(workingSet.auxiliaryBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        return admitModelInternal(
            host = host,
            modelBytes = workingSet.modelFileBytes,
            requestedContextTokens = requestedContextTokens,
            additionalReserveMb = additionalReserveMb,
            runtimeOverheadMb = MODEL_LOAD_RUNTIME_OVERHEAD_MB,
            residentWeightMb = residentWeightMb,
            weightWorkingSetMb = weightWorkingSetMb,
            directWeightMb = directWeightMb,
            convertedWeightMb = convertedWeightMb,
            auxiliaryMemoryMb = auxiliaryMemoryMb,
            fileBackedWeightMb = ceil(workingSet.fileBackedWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong(),
            contextBytesPerToken = requireNotNull(workingSet.contextBytesPerToken),
            estimateDescription = "GGUF resident"
        )
    }

    /**
     * Admit another inference turn for a model whose weights are already resident.
     * The OS free-memory reading already accounts for those weights; counting them
     * again here double-charges the same allocation and can make a loaded model
     * impossible to use. Keep the full model-load gate unchanged.
     */
    fun admitLoadedModelTurn(
        host: HostResourceState,
        workingSet: ModelWorkingSetEstimate,
        requestedContextTokens: Int,
        additionalReserveMb: Long = 0L
    ): ModelAdmission {
        val currentPlan = plan(host)
        if (!workingSet.complete || workingSet.contextBytesPerToken == null) {
            return ModelAdmission(
                allowed = false,
                contextTokens = 0,
                requiredMemoryMb = Long.MAX_VALUE,
                reason = "Loaded GGUF memory profile or native K/V cache geometry is incomplete; refusing another inference turn rather than guessing scratch requirements.",
                plan = currentPlan,
                residentWeightsAlreadyLoaded = true
            )
        }
        // MemAvailable is sampled after the worker has loaded the mapped model.
        // File-backed pages currently resident are already reflected in that
        // host measurement; charging the full mapped tensor range again would
        // double-count it. Converted and auxiliary allocations remain anonymous.
        val residentBytes = Math.subtractExact(
            Math.addExact(Math.addExact(workingSet.directWeightBytes, workingSet.convertedWeightBytes), workingSet.auxiliaryBytes),
            workingSet.fileBackedWeightBytes
        )
        val residentWeightMb = ceil(residentBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val directWeightMb = ceil(workingSet.directWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val convertedWeightMb = ceil(workingSet.convertedWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong()
        val auxiliaryMemoryMb = ceil(workingSet.auxiliaryBytes.toDouble() / (1024.0 * 1024.0)).toLong()

        val blockedReason = when {
            host.lowMemory || host.systemMemoryPressureLevel == 2 || host.recentOomKills > 0L ->
                "Android reports severe system-wide memory pressure or recent OOM kills."
            host.thermalLevel >= 2 -> "Thermal pressure is high; wait for the phone to cool."
            else -> null
        }
        val baseContext = min(requestedContextTokens.coerceAtLeast(512), currentPlan.contextTokenBudget)
        val contexts = listOf(
            baseContext,
            min(baseContext, 2048),
            min(baseContext, 1024),
            min(baseContext, 768),
            512
        ).distinct().filter { it > 0 }.sortedDescending()
        // Model weights are already resident and reflected in MemAvailable.
        // Reserve the architecture-derived K/V cache for this turn plus scratch,
        // but do not charge the mapped weight range a second time.
        val reserveMb = max(512L, max(currentPlan.memoryReserveMb, additionalReserveMb.coerceAtLeast(0L)))
        fun required(context: Int): Long =
            contextMemoryMb(context, requireNotNull(workingSet.contextBytesPerToken)) + 192L + reserveMb

        val selectedContext = if (blockedReason == null) {
            contexts.firstOrNull { host.availableMemoryMb >= required(it) }
        } else null
        val contextForEstimate = selectedContext ?: contexts.lastOrNull() ?: 0
        val requiredMb = selectedContext?.let(::required)
            ?: contexts.lastOrNull()?.let(::required)
            ?: Long.MAX_VALUE
        val reason = when {
            blockedReason != null -> blockedReason
            selectedContext != null && selectedContext < requestedContextTokens ->
                "Admitted with a reduced incremental inference context of $selectedContext tokens."
            selectedContext != null ->
                "Admitted architecture-sized K/V cache and inference scratch; resident model weights are already allocated."
            else ->
                "Architecture-sized K/V cache and inference scratch plus Android reserve exceed available RAM."
        }
        return ModelAdmission(
            allowed = selectedContext != null,
            contextTokens = selectedContext ?: 0,
            requiredMemoryMb = requiredMb,
            reason = reason,
            plan = currentPlan,
            estimatedResidentWeightMb = residentWeightMb,
            directWeightMb = directWeightMb,
            convertedWeightMb = convertedWeightMb,
            auxiliaryMemoryMb = auxiliaryMemoryMb,
            fileBackedWeightMb = ceil(workingSet.fileBackedWeightBytes.toDouble() / (1024.0 * 1024.0)).toLong(),
            estimatedContextMemoryMb = contextMemoryMb(contextForEstimate, requireNotNull(workingSet.contextBytesPerToken)),
            contextBytesPerToken = requireNotNull(workingSet.contextBytesPerToken),
            residentWeightsAlreadyLoaded = true,
            shouldUnloadResidentModel = blockedReason != null
        )
    }

    private fun admitModelInternal(
        host: HostResourceState,
        modelBytes: Long,
        requestedContextTokens: Int,
        additionalReserveMb: Long,
        runtimeOverheadMb: Long,
        residentWeightMb: Long,
        weightWorkingSetMb: Long,
        directWeightMb: Long,
        convertedWeightMb: Long,
        auxiliaryMemoryMb: Long,
        fileBackedWeightMb: Long = 0L,
        contextBytesPerToken: Long,
        estimateDescription: String
    ): ModelAdmission {
        val currentPlan = plan(host)
        val blockedReason = when {
            modelBytes <= 0L -> "Model file size is invalid."
            host.lowMemory || host.systemMemoryPressureLevel == 2 || host.recentOomKills > 0L ->
                "Android reports severe system-wide memory pressure or recent OOM kills."
            host.thermalLevel >= 2 -> "Thermal pressure is high; wait for the phone to cool."
            host.availableMemoryMb < 650L -> "Available RAM is critically low."
            host.availableStorageMb in 0L..255L -> "Free storage is too low to preserve a safe reserve."
            else -> null
        }
        val baseContext = min(requestedContextTokens.coerceAtLeast(512), currentPlan.contextTokenBudget)
        val contexts = listOf(baseContext, min(baseContext, 2048), min(baseContext, 1024), min(baseContext, 768), 512)
            .distinct().filter { it > 0 }.sortedDescending()
        // Model-load admission reserves OS headroom plus a runtime-specific
        // measured/declared allowance. The default is the llm.asm worker budget;
        // isolated hosts may supply their own bounded allowance. This is separate
        // from incremental inference scratch in admitLoadedModelTurn().
        val reserveMb = effectiveModelAdmissionReserveMb(
            adaptiveReserveMb = currentPlan.memoryReserveMb,
            hostStudyReserveMb = additionalReserveMb,
            learnedReasoningReserveMb = 0L,
            totalMemoryMb = host.totalMemoryMb,
            memoryThresholdMb = host.memoryThresholdMb
        )
        val runtimeAllowanceMb = runtimeOverheadMb.coerceAtLeast(0L)
        fun required(context: Int): Long =
            residentWeightMb + contextMemoryMb(context, contextBytesPerToken) + runtimeAllowanceMb + reserveMb

        val selectedContext = if (blockedReason == null) {
            contexts.firstOrNull { host.availableMemoryMb >= required(it) }
        } else null
        val allowed = selectedContext != null
        val contextForEstimate = selectedContext ?: contexts.lastOrNull() ?: 0
        val requiredMb = if (selectedContext != null) required(selectedContext)
            else contexts.lastOrNull()?.let { required(it) } ?: Long.MAX_VALUE
        val reason = when {
            blockedReason != null -> blockedReason
            selectedContext != null && host.cpuLoadStatus == "available" && host.cpuLoadPercent >= 92.0 ->
                "Admitted in ECO at $selectedContext tokens despite high device CPU load."
            selectedContext != null && selectedContext < requestedContextTokens ->
                "Admitted with a reduced context of $selectedContext tokens to protect phone headroom."
            allowed -> "Admitted within NAE's current ${currentPlan.mode} resource envelope."
            else -> "The model working set, runtime allowance and Android reserve exceed available RAM."
        }
        val detailedReason = if (allowed && estimateDescription == "GGUF resident") {
            "$reason GGUF anonymous weight budget $residentWeightMb MB (total weights $weightWorkingSetMb, direct $directWeightMb, file-backed $fileBackedWeightMb, Q8_0 $convertedWeightMb, auxiliary $auxiliaryMemoryMb); context cache ${contextMemoryMb(selectedContext ?: 0, contextBytesPerToken)} MB at $contextBytesPerToken bytes/token; needs $requiredMb MB incl. $runtimeAllowanceMb MB runtime allowance and $reserveMb MB Android reserve, host has ${host.availableMemoryMb} MB. File-backed bytes are excluded only when a pinned native artifact token verifies the exact digest, length and loader path."
        } else if (!allowed && estimateDescription == "GGUF resident") {
            "$reason GGUF anonymous weight budget $residentWeightMb MB (total weights $weightWorkingSetMb, direct $directWeightMb, file-backed $fileBackedWeightMb, Q8_0 $convertedWeightMb, auxiliary $auxiliaryMemoryMb); context cache ${contextMemoryMb(contextForEstimate, contextBytesPerToken)} MB at $contextBytesPerToken bytes/token; needs $requiredMb MB incl. $MODEL_LOAD_RUNTIME_OVERHEAD_MB MB worker allowance and $reserveMb MB Android reserve, host has ${host.availableMemoryMb} MB. File-backed bytes are excluded only for an integrity-verified native-layout artifact; their resident pages remain reclaimable and observable."
        } else reason
        return ModelAdmission(
            allowed = allowed,
            contextTokens = selectedContext ?: 0,
            requiredMemoryMb = requiredMb,
            reason = detailedReason,
            plan = currentPlan,
            estimatedResidentWeightMb = residentWeightMb,
            estimatedWeightWorkingSetMb = weightWorkingSetMb,
            directWeightMb = directWeightMb,
            convertedWeightMb = convertedWeightMb,
            auxiliaryMemoryMb = auxiliaryMemoryMb,
            fileBackedWeightMb = fileBackedWeightMb,
            estimatedContextMemoryMb = contextMemoryMb(contextForEstimate, contextBytesPerToken),
            contextBytesPerToken = contextBytesPerToken
        )
    }

    fun plan(host: HostResourceState): SymbioticPlan {
        val worstFailureStreak = evidence.values.maxOfOrNull { it.failureStreak } ?: 0
        val learnedPeak = evidence.values.maxOfOrNull { it.peakMemoryMb } ?: 0L
        val reserve = (192L + learnedPeak / 8L + worstFailureStreak * 64L)
            .coerceIn(192L, 768L)

        val mode = when {
            host.lowMemory || host.systemMemoryPressureLevel == 2 || host.recentOomKills > 0L ||
                host.thermalLevel >= 2 || host.availableMemoryMb < 650L -> SymbioticMode.CRITICAL
            host.systemMemoryPressureLevel == 1 || host.recentResourceExitCount >= 2L ||
                (!host.isCharging && host.batteryPercent in 0..19) ||
                (host.cpuLoadStatus == "available" && host.cpuLoadPercent >= 75.0) -> SymbioticMode.ECO
            host.isCharging && host.batteryPercent >= 60 &&
                host.availableMemoryMb >= 3000L && host.thermalLevel == 0 ->
                SymbioticMode.PERFORMANCE
            else -> SymbioticMode.BALANCED
        }

        // Repeated failures teach NAE to back off. Sustained success permits
        // a slightly larger working set only when the host independently has headroom.
        val reliabilityPenalty = if (worstFailureStreak >= 2) 512 else 0
        val context = when (mode) {
            SymbioticMode.CRITICAL -> 768
            SymbioticMode.ECO -> 1024
            SymbioticMode.BALANCED -> 2048
            SymbioticMode.PERFORMANCE -> 4096
        }.minus(reliabilityPenalty).coerceAtLeast(512)

        val backgroundAllowed = mode == SymbioticMode.PERFORMANCE &&
            host.availableStorageMb >= 512L && worstFailureStreak == 0

        val reason = when (mode) {
            SymbioticMode.CRITICAL -> "Protecting responsiveness: memory or thermal pressure is high."
            SymbioticMode.ECO -> if (host.recentResourceExitCount >= 2L) {
                "Reducing work after repeated Android low-memory or excessive-resource process exits."
            } else "Reducing work to protect battery or CPU headroom."
            SymbioticMode.BALANCED -> "Balancing response quality with available phone resources."
            SymbioticMode.PERFORMANCE -> "The phone currently has headroom for deeper work."
        }
        val finalReason = reason +
            (if (host.cpuLoadStatus == "available" && host.cpuLoadPercent >= 92.0 && mode == SymbioticMode.ECO) {
                " Device CPU is heavily loaded; Friday will use one expensive worker and avoid background consolidation."
            } else "") +
            (if (reliabilityPenalty > 0) " Recent workload failures reduced the working context." else "")

        return SymbioticPlan(
            mode = mode,
            contextTokenBudget = context,
            maxConcurrentExpensiveTasks = if (mode == SymbioticMode.PERFORMANCE) 2 else 1,
            allowBackgroundConsolidation = backgroundAllowed,
            memoryReserveMb = reserve,
            reason = finalReason
        )
    }
}


/** Preserve measurement provenance when a host adapter adjusts admission values. */
internal fun ResourceSnapshot.withMeasurementProvenanceFrom(source: ResourceSnapshot): ResourceSnapshot =
    object : ResourceSnapshot by this {
        override val cpuLoadStatus: String = source.cpuLoadStatus
        override val thermalStatus: String = source.thermalStatus
    }
