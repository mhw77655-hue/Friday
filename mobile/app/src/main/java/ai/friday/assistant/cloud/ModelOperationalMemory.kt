package ai.friday.assistant.cloud

import kotlin.math.max
import kotlin.math.min

/**
 * Learns how to operate the available models and when not to invoke one.
 *
 * This component never calls a model. It learns only from measured execution
 * records and verified outcomes, so its own routing decision is deterministic,
 * cheap and available even when every model is offline.
 */
enum class ModelSkill {
    REASONING, CODING, TOOL_USE, LONG_CONTEXT, VISION, AUDIO, STRUCTURED_OUTPUT,
    MULTILINGUAL, FAST_RESPONSE, SUMMARIZATION
}

enum class ExecutionStrategy {
    MODEL, CACHED_PROCEDURE, DETERMINISTIC_TOOL, MEMORY_RETRIEVAL, DEFER
}

enum class EvidenceQuality { UNVERIFIED, SYSTEM_VERIFIED, USER_CONFIRMED, REGRESSION_VERIFIED }

data class ModelProfile(
    val modelId: String,
    val providerId: String,
    val skills: Set<ModelSkill>,
    val contextTokens: Int,
    val supportsStreaming: Boolean = false,
    val estimatedCostPerThousandTokens: Double = 0.0,
    val privacyTier: Int = 0
) {
    init {
        require(modelId.isNotBlank() && providerId.isNotBlank())
        require(contextTokens > 0 && estimatedCostPerThousandTokens >= 0.0)
        require(privacyTier in 0..3)
    }
}

data class OperationalTask(
    val category: String,
    val requiredSkills: Set<ModelSkill>,
    val estimatedInputTokens: Int = 0,
    val estimatedOutputTokens: Int = 0,
    val latencyBudgetMs: Long = 30_000,
    val maximumPrivacyTier: Int = 3,
    val qualityFloor: Double = 0.75
) {
    init {
        require(category.isNotBlank())
        require(estimatedInputTokens >= 0 && estimatedOutputTokens >= 0)
        require(latencyBudgetMs > 0 && maximumPrivacyTier in 0..3)
        require(qualityFloor in 0.0..1.0)
    }
}

/** A completed observation; no observation is treated as proof without evidence. */
data class ModelOperationObservation(
    val taskCategory: String,
    val strategy: ExecutionStrategy,
    val modelId: String? = null,
    val providerId: String? = null,
    val exercisedSkills: Set<ModelSkill> = emptySet(),
    val success: Boolean,
    val quality: Double,
    val latencyMs: Long,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val estimatedCost: Double = 0.0,
    val evidenceQuality: EvidenceQuality = EvidenceQuality.UNVERIFIED,
    val userCorrection: Boolean = false,
    val timestampMs: Long = 0L
) {
    init {
        require(taskCategory.isNotBlank())
        require(quality in 0.0..1.0 && latencyMs >= 0)
        require(inputTokens >= 0 && outputTokens >= 0 && estimatedCost >= 0.0)
        require(modelId == null || modelId.isNotBlank())
        require(providerId == null || providerId.isNotBlank())
        require(strategy == ExecutionStrategy.MODEL || (modelId == null && providerId == null)) {
            "Non-model strategies cannot claim a model invocation"
        }
    }
}

data class LearnedPerformance(
    val attempts: Long,
    val successes: Long,
    val qualityEwma: Double,
    val latencyEwmaMs: Double,
    val costEwma: Double,
    val verifiedAttempts: Long,
    val lastObservedAtMs: Long
) {
    /** Beta(1,1) prior prevents one lucky sample from creating false certainty. */
    val successProbability: Double
        get() = (successes + 1.0) / (verifiedAttempts + 2.0)

    val evidenceConfidence: Double
        get() = min(1.0, verifiedAttempts / 12.0)
}

data class ModelOperationalSnapshot(
    val profiles: List<ModelProfile>,
    val performance: Map<String, LearnedPerformance>,
    val skillEvidence: Map<String, LearnedPerformance>,
    val observationsSeen: Long,
    val updatedAtMs: Long
)

data class ModelOperationRecommendation(
    val strategy: ExecutionStrategy,
    val modelId: String?,
    val expectedQuality: Double,
    val expectedLatencyMs: Long,
    val expectedCost: Double,
    val confidence: Double,
    val reasons: List<String>,
    /** False until enough verified evidence exists; callers must remain shadow-only. */
    val eligibleForAutomaticUse: Boolean
)

/**
 * Persistent-state-ready learning core. The host persists snapshot() and passes
 * it to restore(); the core itself does not depend on Android or any model API.
 */
class ModelOperationalMemory(
    private val minimumVerifiedSamples: Long = 8,
    private val ewmaAlpha: Double = 0.25,
    private val maximumProfiles: Int = 64,
    private val maximumPerformanceKeys: Int = 4096
) {
    private val profiles = linkedMapOf<String, ModelProfile>()
    private val performance = linkedMapOf<String, MutableStats>()
    private val skillEvidence = linkedMapOf<String, MutableStats>()
    private var observationsSeen = 0L
    private var updatedAtMs = 0L

    private data class MutableStats(
        var attempts: Long = 0,
        var successes: Long = 0,
        var quality: Double = 0.5,
        var latency: Double = 0.0,
        var cost: Double = 0.0,
        var verified: Long = 0,
        var lastObserved: Long = 0
    ) {
        fun observe(item: ModelOperationObservation, alpha: Double, verified: Boolean) {
            attempts++
            // Latency and cost are observable even when answer quality is not.
            // Quality and success probability must use verified outcomes only.
            latency = if (attempts == 1L) item.latencyMs.toDouble() else alpha * item.latencyMs + (1 - alpha) * latency
            cost = if (attempts == 1L) item.estimatedCost else alpha * item.estimatedCost + (1 - alpha) * cost
            if (verified) {
                if (item.success) successes++
                quality = if (this.verified == 0L) item.quality else alpha * item.quality + (1 - alpha) * quality
                this.verified++
            }
            lastObserved = max(lastObserved, item.timestampMs)
        }
        fun freeze() = LearnedPerformance(attempts, successes, quality, latency, cost, verified, lastObserved)
    }

    @Synchronized
    fun register(profile: ModelProfile) {
        require(profiles.containsKey(profile.modelId) || profiles.size < maximumProfiles) {
            "model profile limit reached"
        }
        profiles[profile.modelId] = profile
    }

    /**
     * Records model use OR a successful no-model route. User corrections count
     * as negative evidence even if the executor marked the attempt successful.
     */
    @Synchronized
    fun observe(item: ModelOperationObservation) {
        observationsSeen++
        updatedAtMs = max(updatedAtMs, item.timestampMs)
        val verified = item.evidenceQuality != EvidenceQuality.UNVERIFIED
        val effective = if (item.userCorrection) item.copy(success = false, quality = min(item.quality, 0.25)) else item
        val key = taskKey(item.taskCategory, item.strategy, item.modelId ?: item.providerId)
        statsFor(performance, key).observe(effective, ewmaAlpha, verified)
        if (item.strategy == ExecutionStrategy.MODEL && item.modelId != null) {
            item.exercisedSkills.forEach { skill ->
                statsFor(skillEvidence, skillKey(item.modelId, skill))
                    .observe(effective, ewmaAlpha, verified)
            }
        }
    }

    /**
     * A deterministic policy selects the best evidenced path. It never asks a
     * model to decide whether another model should be invoked.
     */
    @Synchronized
    fun recommend(task: OperationalTask, allowAutomaticControl: Boolean = false): ModelOperationRecommendation {
        data class Candidate(
            val strategy: ExecutionStrategy,
            val modelId: String?,
            val stats: LearnedPerformance?,
            val priorQuality: Double,
            val latency: Long,
            val cost: Double,
            val confidence: Double,
            val score: Double,
            val reasons: List<String>
        )

        val candidates = mutableListOf<Candidate>()
        // The configured sample floor is authoritative; confidence scales with it.
        // Keep the default policy at 0.5 while allowing deliberately smaller test/deployment floors.
        val requiredConfidence = min(0.5, minimumVerifiedSamples / 12.0)
        val noModelStrategies = listOf(
            ExecutionStrategy.CACHED_PROCEDURE,
            ExecutionStrategy.DETERMINISTIC_TOOL,
            ExecutionStrategy.MEMORY_RETRIEVAL
        )
        for (strategy in noModelStrategies) {
            val stats = performance[taskKey(task.category, strategy, null)]?.freeze()
            val quality = stats?.qualityEwma ?: 0.0
            val confidence = stats?.evidenceConfidence ?: 0.0
            val usable = stats != null && stats.verifiedAttempts >= minimumVerifiedSamples &&
                stats.successProbability >= task.qualityFloor && quality >= task.qualityFloor
            if (usable) {
                candidates += Candidate(
                    strategy, null, stats, quality, stats.latencyEwmaMs.toLong(),
                    stats.costEwma, confidence,
                    score(quality, stats.latencyEwmaMs, stats.costEwma, task),
                    listOf("Verified history supports this model-free route", "No model invocation required")
                )
            }
        }

        for (profile in profiles.values) {
            if (!profile.skills.containsAll(task.requiredSkills)) continue
            if (profile.privacyTier > task.maximumPrivacyTier) continue
            if (task.estimatedInputTokens + task.estimatedOutputTokens > profile.contextTokens) continue
            val stats = performance[taskKey(task.category, ExecutionStrategy.MODEL, profile.modelId)]?.freeze()
            val skillConfidence = if (task.requiredSkills.isEmpty()) 1.0 else {
                task.requiredSkills.map { requiredSkill -> skillEvidence[skillKey(profile.modelId, requiredSkill)]?.freeze() }
                    .filterNotNull().minOfOrNull { it.evidenceConfidence } ?: 0.0
            }
            val confidence = min(stats?.evidenceConfidence ?: 0.0, skillConfidence)
            val quality = stats?.qualityEwma ?: 0.5
            val latency = stats?.latencyEwmaMs ?: 0.0
            val cost = stats?.costEwma ?: profile.estimatedCostPerThousandTokens *
                (task.estimatedInputTokens + task.estimatedOutputTokens) / 1000.0
            val successProbability = stats?.successProbability ?: 0.5
            val expectedQuality = quality * successProbability + 0.5 * (1.0 - successProbability)
            val reasons = buildList {
                add("Profile declares required skills: ${task.requiredSkills.joinToString()}")
                if (stats == null) add("Cold start: no task-specific execution history")
                if (confidence < 0.5) add("Capability evidence is still weak")
            }
            candidates += Candidate(
                ExecutionStrategy.MODEL, profile.modelId, stats, expectedQuality,
                latency.toLong(), cost, confidence,
                score(expectedQuality, latency, cost, task),
                reasons
            )
        }

        val best = candidates.maxByOrNull { it.score }
            ?: return ModelOperationRecommendation(
                ExecutionStrategy.DEFER, null, 0.0, task.latencyBudgetMs,
                0.0, 0.0, listOf("No model or model-free route has a compatible verified capability profile"),
                false
            )

        val enoughEvidence = best.stats != null &&
            best.stats.verifiedAttempts >= minimumVerifiedSamples &&
            best.confidence >= requiredConfidence &&
            best.priorQuality >= task.qualityFloor
        val automatic = allowAutomaticControl && enoughEvidence
        return ModelOperationRecommendation(
            best.strategy, best.modelId, best.priorQuality, best.latency,
            best.cost, best.confidence, best.reasons +
                if (enoughEvidence) listOf("Evidence threshold met") else listOf("Shadow recommendation only; more verified experience required"),
            automatic
        )
    }

    @Synchronized
    fun snapshot(): ModelOperationalSnapshot = ModelOperationalSnapshot(
        profiles.values.toList(),
        performance.mapValues { it.value.freeze() },
        skillEvidence.mapValues { it.value.freeze() },
        observationsSeen,
        updatedAtMs
    )

    @Synchronized
    fun restore(snapshot: ModelOperationalSnapshot) {
        require(snapshot.profiles.size <= maximumProfiles)
        require(snapshot.performance.size <= maximumPerformanceKeys)
        require(snapshot.skillEvidence.size <= maximumPerformanceKeys)
        profiles.clear()
        snapshot.profiles.forEach { profiles[it.modelId] = it }
        performance.clear()
        snapshot.performance.forEach { (key, value) -> performance[key] = value.toMutable() }
        skillEvidence.clear()
        snapshot.skillEvidence.forEach { (key, value) -> skillEvidence[key] = value.toMutable() }
        observationsSeen = snapshot.observationsSeen.coerceAtLeast(0)
        updatedAtMs = snapshot.updatedAtMs.coerceAtLeast(0)
    }

    private fun statsFor(map: MutableMap<String, MutableStats>, key: String): MutableStats {
        return map.getOrPut(key) {
            require(map.size < maximumPerformanceKeys) { "operational memory capacity reached" }
            MutableStats()
        }
    }

    private fun taskKey(category: String, strategy: ExecutionStrategy, modelId: String?) =
        "${category.lowercase()}|${strategy.name}|${modelId ?: "-"}"

    private fun skillKey(modelId: String, skill: ModelSkill) = "${modelId.lowercase()}|${skill.name}"

    private fun score(quality: Double, latencyMs: Double, cost: Double, task: OperationalTask): Double {
        val latencyPenalty = min(1.0, latencyMs / task.latencyBudgetMs.toDouble())
        val costPenalty = min(1.0, cost)
        return quality * 0.75 + (1.0 - latencyPenalty) * 0.15 + (1.0 - costPenalty) * 0.10
    }

    private fun LearnedPerformance.toMutable() = MutableStats(
        attempts, successes, qualityEwma, latencyEwmaMs, costEwma, verifiedAttempts, lastObservedAtMs
    )
}
