package ai.friday.assistant.symbiosis

/**
 * Physical tier used for a Friday working-set object. SSD and remote storage
 * are backing tiers, never represented as RAM or GPU memory.
 */
enum class StorageTier(val speedRank: Int, val persistent: Boolean) {
    GPU_VRAM(0, false),
    SYSTEM_RAM(1, false),
    LOCAL_NVME(2, true),
    REMOTE_OBJECT(3, true)
}

/** Access pattern and retention requirements for one model/data/cache object. */
data class MemoryObjectProfile(
    val id: String,
    val sizeMb: Long,
    val accessFrequencyPerMinute: Double = 0.0,
    val recencyMs: Long = Long.MAX_VALUE,
    val predictedReuseProbability: Double = 0.0,
    val probabilityNeededSoon: Double = 0.0,
    val reloadCostMs: Long = 0L,
    val latencyBudgetMs: Long = 5_000L,
    val critical: Boolean = false,
    val requiresDurability: Boolean = false
) {
    init {
        require(id.isNotBlank())
        require(sizeMb >= 0L)
        require(accessFrequencyPerMinute.isFinite() && accessFrequencyPerMinute >= 0.0)
        require(recencyMs >= 0L)
        require(predictedReuseProbability.isFinite() && predictedReuseProbability in 0.0..1.0)
        require(probabilityNeededSoon.isFinite() && probabilityNeededSoon in 0.0..1.0)
        require(reloadCostMs >= 0L)
        require(latencyBudgetMs > 0L)
    }
}

/** A measured capacity/latency advertisement from a local or remote host. */
data class StorageTierResource(
    val id: String,
    val tier: StorageTier,
    val availableCapacityMb: Long,
    val fixedReadLatencyMs: Double,
    val randomReadLatencyMs: Double,
    val sequentialReadMbPerSecond: Double,
    val networkAvailable: Boolean = false,
    val reliability: Double = 0.95
) {
    init {
        require(id.isNotBlank())
        require(availableCapacityMb >= 0L)
        require(fixedReadLatencyMs.isFinite() && fixedReadLatencyMs >= 0.0)
        require(randomReadLatencyMs.isFinite() && randomReadLatencyMs >= 0.0)
        require(sequentialReadMbPerSecond.isFinite() && sequentialReadMbPerSecond >= 0.0)
        require(reliability.isFinite() && reliability in 0.0..1.0)
    }
}

data class MemoryPlacementDecision(
    val objectId: String,
    val resourceId: String?,
    val tier: StorageTier?,
    val feasible: Boolean,
    val estimatedReadLatencyMs: Double?,
    val score: Double?,
    val reason: String
)

/**
 * Predictive working-set placement. Hot/reused objects are kept near compute;
 * cold durable objects can live on NVMe or remote object storage. Selection is
 * based on measured transfer cost and constraints, not the fiction that SSD is
 * equivalent to RAM.
 */
class AdaptiveMemoryPlanner {
    fun plan(
        profile: MemoryObjectProfile,
        candidates: List<StorageTierResource>
    ): MemoryPlacementDecision {
        val ranked = candidates.mapNotNull { resource ->
            val rejection = when {
                resource.availableCapacityMb < profile.sizeMb -> "insufficient capacity"
                resource.sequentialReadMbPerSecond <= 0.0 && profile.sizeMb > 0L ->
                    "read bandwidth is unavailable"
                resource.tier == StorageTier.REMOTE_OBJECT && !resource.networkAvailable ->
                    "remote storage is unreachable"
                profile.requiresDurability && !resource.tier.persistent ->
                    "object requires a persistent storage tier"
                profile.critical && resource.tier == StorageTier.REMOTE_OBJECT ->
                    "critical working data cannot depend on remote storage"
                else -> null
            }
            if (rejection != null) return@mapNotNull null

            val transferMs = if (profile.sizeMb == 0L) 0.0 else
                profile.sizeMb.toDouble() / resource.sequentialReadMbPerSecond * 1_000.0
            val readLatency = resource.fixedReadLatencyMs + resource.randomReadLatencyMs + transferMs
            val latencyRatio = (readLatency / profile.latencyBudgetMs).coerceIn(0.0, 10.0)
            // Recency is an explicit hotness signal, with a five-minute half-life.
            // A recently used object is more likely to remain in the active working set;
            // old objects cool down unless frequency or prediction says otherwise.
            val recencySignal = kotlin.math.exp(-profile.recencyMs.toDouble() / 300_000.0)
            val hotness = (
                profile.accessFrequencyPerMinute / (profile.accessFrequencyPerMinute + 1.0) * 0.30 +
                    profile.predictedReuseProbability * 0.25 +
                    profile.probabilityNeededSoon * 0.25 +
                    recencySignal * 0.20
                ).coerceIn(0.0, 1.0)
            val proximityPenalty = when (resource.tier) {
                StorageTier.GPU_VRAM -> 0.00
                StorageTier.SYSTEM_RAM -> 0.08
                StorageTier.LOCAL_NVME -> 0.20
                StorageTier.REMOTE_OBJECT -> 0.32
            }
            val urgencyWeight = 0.25 + hotness * 0.65
            val reloadPenalty = if (profile.reloadCostMs == 0L) 0.0 else
                (profile.reloadCostMs.toDouble() / profile.latencyBudgetMs).coerceIn(0.0, 2.0)
            val score = urgencyWeight * latencyRatio +
                (1.0 - urgencyWeight) * proximityPenalty +
                (1.0 - resource.reliability) * 0.5 +
                reloadPenalty * hotness * 0.15
            if (readLatency > profile.latencyBudgetMs && hotness >= 0.65) {
                return@mapNotNull null
            }
            Triple(resource, readLatency, score)
        }

        val best = ranked.minWithOrNull(
            compareBy<Triple<StorageTierResource, Double, Double>> { it.third }
                .thenBy { it.first.tier.speedRank }
                .thenBy { it.first.id }
        ) ?: return MemoryPlacementDecision(
            objectId = profile.id,
            resourceId = null,
            tier = null,
            feasible = false,
            estimatedReadLatencyMs = null,
            score = null,
            reason = "No storage tier satisfies capacity, durability, connectivity and latency constraints."
        )

        return MemoryPlacementDecision(
            objectId = profile.id,
            resourceId = best.first.id,
            tier = best.first.tier,
            feasible = true,
            estimatedReadLatencyMs = best.second,
            score = best.third,
            reason = when (best.first.tier) {
                StorageTier.GPU_VRAM -> "Kept in GPU memory for the active compute working set."
                StorageTier.SYSTEM_RAM -> "Kept resident in RAM because reuse and access latency justify it."
                StorageTier.LOCAL_NVME -> "Backed by local NVMe; page or stream into RAM only when needed."
                StorageTier.REMOTE_OBJECT -> "Stored remotely as a durable cold object; fetch on demand when connected."
            }
        )
    }
}
