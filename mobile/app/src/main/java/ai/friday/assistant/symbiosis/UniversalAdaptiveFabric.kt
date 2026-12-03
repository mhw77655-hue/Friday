package ai.friday.assistant.symbiosis

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Model-, workload- and host-independent planning fabric.
 *
 * It generalizes the project examples (expert streaming, GTA-style working-set
 * streaming/culling, predictive loading, adaptive transfer granularity,
 * precision selection and outcome-driven strategy selection) into one reusable
 * policy surface. It plans; platform adapters perform I/O, execution and
 * rendering and must report measured outcomes.
 */
data class AdaptiveAsset(
    val id: String,
    val kind: String,
    val sizeBytes: Long,
    val relevance: Double = 0.5,
    val reliability: Double = 1.0,
    val recencyMs: Long = Long.MAX_VALUE,
    val accessFrequencyPerMinute: Double = 0.0,
    val reuseProbability: Double = 0.0,
    val neededSoonProbability: Double = 0.0,
    val expectedValue: Double = 0.5,
    val critical: Boolean = false,
    val dependencies: Set<String> = emptySet(),
    val region: String? = null
) {
    init {
        require(id.isNotBlank() && kind.isNotBlank())
        require(sizeBytes >= 0L && recencyMs >= 0L)
        listOf(relevance, reliability, reuseProbability, neededSoonProbability, expectedValue)
            .forEach { require(it.isFinite() && it in 0.0..1.0) }
        require(accessFrequencyPerMinute.isFinite() && accessFrequencyPerMinute >= 0.0)
    }
}

data class AdaptiveWorkingSetRequest(
    val objectiveId: String,
    val byteBudget: Long,
    val maxItems: Int = Int.MAX_VALUE,
    val requiredAssetIds: Set<String> = emptySet(),
    val activeRegions: Set<String> = emptySet(),
    val minReliability: Double = 0.0,
    val minRelevance: Double = 0.0,
    val prefetchBudgetBytes: Long = 0L,
    val maxPrefetchItems: Int = 0
) {
    init {
        require(objectiveId.isNotBlank() && byteBudget >= 0L && maxItems >= 0)
        require(minReliability.isFinite() && minReliability in 0.0..1.0)
        require(minRelevance.isFinite() && minRelevance in 0.0..1.0)
        require(prefetchBudgetBytes >= 0L && maxPrefetchItems >= 0)
    }
}

data class AdaptiveWorkingSetPlan(
    val feasible: Boolean,
    val selected: List<AdaptiveAsset>,
    val deferred: List<AdaptiveAsset>,
    val prefetched: List<AdaptiveAsset>,
    val residentBytes: Long,
    val prefetchBytes: Long,
    val reason: String
)

/** Observed access locality drives page-, object- or stream-granularity I/O. */
data class AccessLocality(
    val sequentialRatio: Double,
    val randomRatio: Double,
    val averageObjectBytes: Long,
    val pageBytes: Long,
    val pageFaultLatencyMs: Double,
    val objectMetadataOverheadMs: Double,
    val estimatedPageIoAmplification: Double
) {
    init {
        listOf(sequentialRatio, randomRatio).forEach {
            require(it.isFinite() && it in 0.0..1.0)
        }
        require(averageObjectBytes >= 0L && pageBytes > 0L)
        require(pageFaultLatencyMs.isFinite() && pageFaultLatencyMs >= 0.0)
        require(objectMetadataOverheadMs.isFinite() && objectMetadataOverheadMs >= 0.0)
        require(estimatedPageIoAmplification.isFinite() && estimatedPageIoAmplification >= 1.0)
    }
}

enum class TransferGranularity { PAGE, OBJECT, SEQUENTIAL_STREAM }

/** A candidate implementation/algorithm, not a permanent subsystem. */
data class AdaptiveMechanism(
    val id: String,
    val capabilities: Set<String>,
    val architectureTags: Set<String> = emptySet(),
    val estimatedLatencyMs: Double,
    val peakMemoryBytes: Long,
    val energyCost: Double,
    val qualityRetention: Double,
    val reliability: Double,
    val requiresNetwork: Boolean = false
) {
    init {
        require(id.isNotBlank() && capabilities.isNotEmpty())
        require(estimatedLatencyMs.isFinite() && estimatedLatencyMs >= 0.0)
        require(peakMemoryBytes >= 0L)
        listOf(energyCost, qualityRetention, reliability).forEach {
            require(it.isFinite() && it in 0.0..1.0)
        }
    }
}

data class MechanismRequest(
    val requiredCapabilities: Set<String>,
    val architectureTags: Set<String> = emptySet(),
    val localOnly: Boolean = false,
    val networkAvailable: Boolean = false,
    val maxLatencyMs: Double,
    val maxMemoryBytes: Long,
    val maxEnergyCost: Double = 1.0,
    val minQualityRetention: Double = 0.95,
    val minReliability: Double = 0.5,
    val urgency: Double = 0.5
) {
    init {
        require(requiredCapabilities.isNotEmpty())
        require(maxLatencyMs.isFinite() && maxLatencyMs > 0.0 && maxMemoryBytes >= 0L)
        listOf(maxEnergyCost, minQualityRetention, minReliability, urgency).forEach {
            require(it.isFinite() && it in 0.0..1.0)
        }
    }
}

data class MechanismEvidence(
    val samples: Long = 0L,
    val successes: Long = 0L,
    val latencyEmaMs: Double = 0.0
)

data class MechanismChoice(
    val mechanismId: String?,
    val feasible: Boolean,
    val score: Double?,
    val reason: String
)

/** Precision/quality options are supplied by a model-specific adapter. */
data class PrecisionOption(
    val id: String,
    val bits: Int,
    val memoryBytes: Long,
    val estimatedQualityRetention: Double,
    val computeCost: Double
) {
    init {
        require(id.isNotBlank() && bits > 0 && memoryBytes >= 0L)
        require(estimatedQualityRetention.isFinite() && estimatedQualityRetention in 0.0..1.0)
        require(computeCost.isFinite() && computeCost in 0.0..1.0)
    }
}

class UniversalAdaptiveFabric {
    private val mechanismEvidence = ConcurrentHashMap<String, MechanismEvidence>()

    /**
     * Select only the task's relevant working set. Dependencies are closed
     * transitively; critical/required assets are never silently culled.
     */
    fun planWorkingSet(
        request: AdaptiveWorkingSetRequest,
        assets: List<AdaptiveAsset>
    ): AdaptiveWorkingSetPlan {
        val byId = assets.associateBy { it.id }
        if (byId.size != assets.size) return failed("Asset identifiers must be unique.")
        val mandatory = linkedSetOf<String>()

        fun includeClosure(id: String): Boolean {
            val asset = byId[id] ?: return false
            if (!mandatory.add(id)) return true
            return asset.dependencies.all(::includeClosure)
        }

        val required = request.requiredAssetIds + assets.filter { it.critical }.map { it.id }
        if (required.any { !includeClosure(it) }) {
            return failed("A required or critical asset is missing, or has an unresolved dependency.")
        }

        val mandatoryAssets = mandatory.map { byId.getValue(it) }
        val mandatoryBytes = mandatoryAssets.sumOf { it.sizeBytes }
        if (mandatoryAssets.size > request.maxItems || mandatoryBytes > request.byteBudget) {
            return failed("Required working set exceeds the item or memory budget; critical data was not discarded.")
        }

        val selectedIds = mandatory.toMutableSet()
        var usedBytes = mandatoryBytes
        val eligible = assets.asSequence()
            .filter { it.id !in selectedIds }
            .filter { it.reliability >= request.minReliability && it.relevance >= request.minRelevance }
            .filter { it.dependencies.all { dependency -> byId.containsKey(dependency) } }
            .sortedWith(
                compareByDescending<AdaptiveAsset> { utility(it, request.activeRegions) / sqrt((it.sizeBytes + 1L).toDouble()) }
                    .thenByDescending { utility(it, request.activeRegions) }
                    .thenBy { it.id }
            )

        for (asset in eligible) {
            if (selectedIds.size >= request.maxItems) break
            val closure = linkedSetOf<String>()
            fun collect(id: String): Boolean {
                if (id in selectedIds || !closure.add(id)) return true
                val dependency = byId[id] ?: return false
                return dependency.dependencies.all(::collect)
            }
            if (!collect(asset.id)) continue
            val newAssets = closure.filter { it !in selectedIds }.map { byId.getValue(it) }
            val bytes = newAssets.sumOf { it.sizeBytes }
            if (selectedIds.size + newAssets.size <= request.maxItems && usedBytes + bytes <= request.byteBudget) {
                selectedIds.addAll(closure)
                usedBytes += bytes
            }
        }

        val selected = assets.filter { it.id in selectedIds }
        val deferred = assets.filter { it.id !in selectedIds }
        // Prefetch is also dependency-closed: never stage an expert/object without
        // the metadata and prerequisite assets required to consume it.
        val prefetchCandidates = deferred.asSequence()
            .filter { it.neededSoonProbability >= 0.65 && it.reliability >= request.minReliability }
            .sortedWith(compareByDescending<AdaptiveAsset> { it.neededSoonProbability * utility(it, request.activeRegions) }
                .thenBy { it.id })
        val prefetchedIds = linkedSetOf<String>()
        var prefetchBytes = 0L
        for (candidate in prefetchCandidates) {
            if (prefetchedIds.size >= request.maxPrefetchItems) break
            val closure = linkedSetOf<String>()
            fun collectPrefetch(id: String): Boolean {
                if (id in selectedIds || id in prefetchedIds || id in closure) return true
                val dependency = byId[id] ?: return false
                if (!dependency.dependencies.all(::collectPrefetch)) return false
                closure.add(id)
                return true
            }
            if (!collectPrefetch(candidate.id)) continue
            val additional = closure.filter { it !in selectedIds && it !in prefetchedIds }
                .map { byId.getValue(it) }
            val additionalBytes = additional.sumOf { it.sizeBytes }
            if (prefetchedIds.size + additional.size <= request.maxPrefetchItems &&
                prefetchBytes + additionalBytes <= request.prefetchBudgetBytes) {
                prefetchedIds.addAll(additional.map { it.id })
                prefetchBytes += additionalBytes
            }
        }
        val prefetched = assets.filter { it.id in prefetchedIds }

        return AdaptiveWorkingSetPlan(
            feasible = true,
            selected = selected,
            deferred = deferred,
            prefetched = prefetched.first,
            residentBytes = usedBytes,
            prefetchBytes = prefetchBytes,
            reason = "Selected a dependency-complete working set by relevance, reuse, locality and value; deferred nonessential assets."
        )
    }

    fun chooseTransferGranularity(locality: AccessLocality): TransferGranularity = when {
        locality.sequentialRatio >= 0.75 -> TransferGranularity.SEQUENTIAL_STREAM
        locality.randomRatio >= 0.60 || locality.estimatedPageIoAmplification >= 2.0 -> {
            if (locality.objectMetadataOverheadMs < locality.pageFaultLatencyMs *
                locality.estimatedPageIoAmplification) TransferGranularity.OBJECT else TransferGranularity.PAGE
        }
        else -> TransferGranularity.PAGE
    }

    /** Pick the lowest-cost precision that satisfies quality and memory constraints. */
    fun choosePrecision(
        options: List<PrecisionOption>,
        memoryBudgetBytes: Long,
        minimumQualityRetention: Double
    ): PrecisionOption? {
        require(memoryBudgetBytes >= 0L)
        require(minimumQualityRetention.isFinite() && minimumQualityRetention in 0.0..1.0)
        return options.asSequence()
            .filter { it.memoryBytes <= memoryBudgetBytes && it.estimatedQualityRetention >= minimumQualityRetention }
            .minWithOrNull(compareBy<PrecisionOption> { it.computeCost }.thenBy { it.memoryBytes }.thenByDescending { it.bits })
    }

    /** Capability/architecture negotiation plus learned, measured outcomes. */
    fun chooseMechanism(
        request: MechanismRequest,
        candidates: List<AdaptiveMechanism>
    ): MechanismChoice {
        val scored = candidates.mapNotNull { candidate ->
            if (!candidate.capabilities.containsAll(request.requiredCapabilities)) return@mapNotNull null
            if (request.architectureTags.isNotEmpty() &&
                !candidate.architectureTags.containsAll(request.architectureTags)) return@mapNotNull null
            if (request.localOnly && candidate.requiresNetwork) return@mapNotNull null
            if (candidate.requiresNetwork && !request.networkAvailable) return@mapNotNull null
            if (candidate.estimatedLatencyMs > request.maxLatencyMs ||
                candidate.peakMemoryBytes > request.maxMemoryBytes ||
                candidate.energyCost > request.maxEnergyCost ||
                candidate.qualityRetention < request.minQualityRetention ||
                candidate.reliability < request.minReliability) return@mapNotNull null

            val evidence = mechanismEvidence[candidate.id] ?: MechanismEvidence()
            val learnedLatency = if (evidence.samples == 0L) candidate.estimatedLatencyMs
                else candidate.estimatedLatencyMs * 0.25 + evidence.latencyEmaMs * 0.75
            val learnedReliability = if (evidence.samples == 0L) candidate.reliability
                else candidate.reliability * ((evidence.successes + 2.0) / (evidence.samples + 2.0))
            if (learnedLatency > request.maxLatencyMs || learnedReliability < request.minReliability) {
                return@mapNotNull null
            }
            val latencyCost = learnedLatency / request.maxLatencyMs
            val qualityCost = 1.0 - candidate.qualityRetention
            val urgencyWeight = 0.25 + request.urgency * 0.45
            val score = urgencyWeight * latencyCost + (1.0 - urgencyWeight) *
                (0.30 * candidate.energyCost + 0.35 * qualityCost + 0.35 * (1.0 - learnedReliability))
            candidate to score
        }
        val best = scored.minWithOrNull(compareBy<Pair<AdaptiveMechanism, Double>> { it.second }.thenBy { it.first.id })
            ?: return MechanismChoice(null, false, null, "No mechanism meets capability, architecture, quality, resource and locality constraints.")
        return MechanismChoice(best.first.id, true, best.second, "Selected the best feasible mechanism using current constraints and measured outcomes.")
    }

    fun recordMechanismOutcome(mechanismId: String, succeeded: Boolean, latencyMs: Long) {
        require(mechanismId.isNotBlank() && latencyMs >= 0L)
        mechanismEvidence.compute(mechanismId) { _, old ->
            val prior = old ?: MechanismEvidence()
            MechanismEvidence(
                samples = prior.samples + 1L,
                successes = prior.successes + if (succeeded) 1L else 0L,
                latencyEmaMs = if (prior.samples == 0L) latencyMs.toDouble()
                    else prior.latencyEmaMs * 0.8 + latencyMs * 0.2
            )
        }
    }

    fun evidenceSnapshot(): Map<String, MechanismEvidence> = mechanismEvidence.toMap()

    fun restoreEvidence(snapshot: Map<String, MechanismEvidence>) {
        mechanismEvidence.clear()
        snapshot.forEach { (id, evidence) ->
            if (id.isNotBlank() && evidence.samples >= 0L &&
                evidence.successes in 0L..evidence.samples &&
                evidence.latencyEmaMs.isFinite() && evidence.latencyEmaMs >= 0.0
            ) mechanismEvidence[id] = evidence
        }
    }

    private fun utility(asset: AdaptiveAsset, activeRegions: Set<String>): Double {
        val recency = if (asset.recencyMs == Long.MAX_VALUE) 0.0 else exp(-asset.recencyMs / 300_000.0)
        val frequency = asset.accessFrequencyPerMinute / (asset.accessFrequencyPerMinute + 1.0)
        val locality = if (asset.region != null && asset.region in activeRegions) 1.0 else 0.0
        return (0.27 * asset.relevance + 0.16 * asset.reliability +
            0.14 * asset.reuseProbability + 0.14 * asset.neededSoonProbability +
            0.10 * recency + 0.08 * frequency + 0.06 * asset.expectedValue +
            0.05 * locality).coerceIn(0.0, 1.0)
    }

    private fun failed(reason: String) = AdaptiveWorkingSetPlan(
        feasible = false, selected = emptyList(), deferred = emptyList(), prefetched = emptyList(),
        residentBytes = 0L, prefetchBytes = 0L, reason = reason
    )
}
