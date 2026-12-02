package ai.friday.assistant.symbiosis

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * A resource that is currently available to execute work.
 *
 * A resource is an observed capability, not a permanent Friday subsystem.
 * Remote resources must advertise networkAvailable=true; the planner never
 * assumes that a provider or cloud VM exists merely because it was configured.
 */
data class ExecutionResource(
    val id: String,
    val isLocal: Boolean,
    val networkAvailable: Boolean,
    val availableMemoryMb: Long,
    val availableStorageMb: Long,
    val computeCapacity: Double,
    val estimatedLatencyMs: Long,
    /** Normalized cost in [0, 1], where 1 is expensive. */
    val energyCost: Double = 0.5,
    /** Normalized thermal pressure in [0, 1]. */
    val thermalPressure: Double = 0.0,
    /** Measured or conservatively assigned availability prior in [0, 1]. */
    val reliability: Double = 0.9
) {
    init {
        require(id.isNotBlank())
        require(availableMemoryMb >= 0L && availableStorageMb >= 0L)
        require(computeCapacity.isFinite() && computeCapacity >= 0.0)
        require(estimatedLatencyMs >= 0L)
        require(energyCost.isFinite() && energyCost in 0.0..1.0)
        require(thermalPressure.isFinite() && thermalPressure in 0.0..1.0)
        require(reliability.isFinite() && reliability in 0.0..1.0)
    }
}

/**
 * Outcome-level workload requirements. workloadId is deliberately open-ended:
 * callers can introduce new kinds of work without changing a closed enum.
 */
data class WorkloadDemand(
    val workloadId: String,
    val requiredMemoryMb: Long = 0L,
    val requiredStorageMb: Long = 0L,
    val computeUnits: Double = 0.0,
    val maximumLatencyMs: Long = 5_000L,
    val networkRequired: Boolean = false,
    /** Enforces network-independent human-side execution. */
    val localOnly: Boolean = false,
    val minimumReliability: Double = 0.5,
    /** Higher values favor time-to-result over energy and resource efficiency. */
    val urgency: Double = 0.5
) {
    init {
        require(workloadId.isNotBlank())
        require(requiredMemoryMb >= 0L && requiredStorageMb >= 0L)
        require(computeUnits.isFinite() && computeUnits >= 0.0)
        require(maximumLatencyMs > 0L)
        require(minimumReliability.isFinite() && minimumReliability in 0.0..1.0)
        require(urgency.isFinite() && urgency in 0.0..1.0)
    }
}

data class WorkloadPlacement(
    val resourceId: String?,
    val feasible: Boolean,
    val score: Double?,
    val predictedLatencyMs: Double?,
    val predictedReliability: Double?,
    val reason: String
)

data class WorkloadEvidenceKey(val workloadId: String, val resourceId: String)

data class WorkloadPlacementEvidence(
    val samples: Long = 0L,
    val successes: Long = 0L,
    val failureStreak: Int = 0,
    val latencyEmaMs: Double = 0.0
)

/**
 * Nano Algorithm Environment's generic placement primitive.
 *
 * It combines hard safety/availability constraints with a measured cost model.
 * The same algorithm can place reasoning, indexing, synthesis, engineering or
 * other work without assigning those activities permanent architectural roles.
 * Evidence is aggregate-only and keyed by workload/resource identifiers.
 */
class NanoWorkloadPlanner {
    private val outcomes = ConcurrentHashMap<WorkloadEvidenceKey, WorkloadPlacementEvidence>()

    fun plan(
        demand: WorkloadDemand,
        candidates: List<ExecutionResource>
    ): WorkloadPlacement {
        val feasible = candidates.mapNotNull { resource ->
            val evidence = outcomes[evidenceKey(demand.workloadId, resource.id)]
                ?: WorkloadPlacementEvidence()
            val predictedLatency = if (evidence.samples == 0L) {
                resource.estimatedLatencyMs.toDouble()
            } else {
                resource.estimatedLatencyMs * 0.25 + evidence.latencyEmaMs * 0.75
            }
            // A small Beta prior prevents one early failure/success from making
            // a resource look perfectly reliable or permanently unusable.
            val learnedReliability = (evidence.successes + 2.0) / (evidence.samples + 2.0)
            val predictedReliability = resource.reliability * learnedReliability

            val rejection = when {
                demand.localOnly && !resource.isLocal ->
                    "workload requires local execution"
                demand.networkRequired && !resource.networkAvailable ->
                    "required network path is unavailable"
                !resource.isLocal && !resource.networkAvailable ->
                    "remote resource is unreachable"
                resource.availableMemoryMb < demand.requiredMemoryMb ->
                    "insufficient available memory"
                resource.availableStorageMb < demand.requiredStorageMb ->
                    "insufficient available storage"
                resource.computeCapacity < demand.computeUnits ->
                    "insufficient compute capacity"
                resource.thermalPressure >= 0.95 ->
                    "resource is thermally unavailable"
                predictedReliability < demand.minimumReliability ->
                    "predicted reliability is below the workload requirement"
                predictedLatency > demand.maximumLatencyMs ->
                    "predicted latency exceeds the workload limit"
                else -> null
            }
            if (rejection != null) return@mapNotNull null

            val latencyCost = (predictedLatency / demand.maximumLatencyMs).coerceIn(0.0, 2.0)
            val memoryCost = if (demand.requiredMemoryMb == 0L) 0.0 else
                (demand.requiredMemoryMb.toDouble() / max(1L, resource.availableMemoryMb)).coerceIn(0.0, 1.0)
            val storageCost = if (demand.requiredStorageMb == 0L) 0.0 else
                (demand.requiredStorageMb.toDouble() / max(1L, resource.availableStorageMb)).coerceIn(0.0, 1.0)
            val computeCost = if (demand.computeUnits == 0.0) 0.0 else
                (demand.computeUnits / max(0.0001, resource.computeCapacity)).coerceIn(0.0, 1.0)
            val urgencyWeight = 0.20 + 0.35 * demand.urgency
            val remainingWeight = 1.0 - urgencyWeight
            val score = urgencyWeight * latencyCost +
                remainingWeight * (
                    0.25 * memoryCost +
                    0.10 * storageCost +
                    0.25 * computeCost +
                    0.15 * resource.energyCost +
                    0.10 * resource.thermalPressure +
                    0.15 * (1.0 - predictedReliability)
                )
            Triple(resource, predictedLatency, predictedReliability).let {
                ScoredResource(it.first, it.second, it.third, score)
            }
        }

        val best = feasible.minWithOrNull(
            compareBy<ScoredResource> { it.score }.thenBy { it.resource.id }
        ) ?: return WorkloadPlacement(
            resourceId = null,
            feasible = false,
            score = null,
            predictedLatencyMs = null,
            predictedReliability = null,
            reason = "No advertised resource satisfies this workload's constraints."
        )

        return WorkloadPlacement(
            resourceId = best.resource.id,
            feasible = true,
            score = best.score,
            predictedLatencyMs = best.latencyMs,
            predictedReliability = best.reliability,
            reason = if (demand.localOnly) {
                "Selected an eligible local resource; network independence is preserved."
            } else {
                "Selected the lowest-cost feasible resource using current capacity and learned outcomes."
            }
        )
    }

    fun recordOutcome(
        workloadId: String,
        resourceId: String,
        succeeded: Boolean,
        latencyMs: Long
    ) {
        require(workloadId.isNotBlank() && resourceId.isNotBlank())
        val key = evidenceKey(workloadId, resourceId)
        outcomes.compute(key) { _, old ->
            val prior = old ?: WorkloadPlacementEvidence()
            val latency = latencyMs.coerceAtLeast(0L).toDouble()
            WorkloadPlacementEvidence(
                samples = prior.samples + 1L,
                successes = prior.successes + if (succeeded) 1L else 0L,
                failureStreak = if (succeeded) 0 else prior.failureStreak + 1,
                latencyEmaMs = if (prior.samples == 0L) latency
                    else prior.latencyEmaMs * 0.8 + latency * 0.2
            )
        }
    }

    fun allEvidence(): Map<WorkloadEvidenceKey, WorkloadPlacementEvidence> = outcomes.toMap()

    fun restoreEvidence(records: Map<WorkloadEvidenceKey, WorkloadPlacementEvidence>) {
        outcomes.clear()
        records.forEach { (key, value) ->
            if (key.workloadId.isNotBlank() && key.resourceId.isNotBlank() &&
                value.samples >= 0L && value.successes in 0L..value.samples &&
                value.failureStreak >= 0 && value.latencyEmaMs.isFinite() && value.latencyEmaMs >= 0.0
            ) {
                outcomes[evidenceKey(key.workloadId, key.resourceId)] = value
            }
        }
    }

    private fun evidenceKey(workloadId: String, resourceId: String): WorkloadEvidenceKey =
        WorkloadEvidenceKey(workloadId.trim().lowercase(), resourceId.trim().lowercase())

    private data class ScoredResource(
        val resource: ExecutionResource,
        val latencyMs: Double,
        val reliability: Double,
        val score: Double
    )
}
