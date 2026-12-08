package ai.friday.assistant.symbiosis

/**
 * Friday's host-independent symbiotic bond.
 *
 * Friday's identity belongs to the entity, never to a device, OS, model or
 * runtime. A host is a replaceable execution body described only by its
 * capabilities and current resource envelope.
 */
enum class VenomHostPlatform { ANDROID, LINUX, WINDOWS, MACOS, OTHER }
enum class VenomAccelerator { CPU, NVIDIA_GPU, AMD_GPU, INTEL_GPU, NPU, TPU }

data class VenomHostProfile(
    /** Random, installation-scoped host session identifier; never a hardware serial. */
    val hostSessionId: String,
    val platform: VenomHostPlatform,
    val architecture: String,
    val logicalCpuCores: Int,
    val availableRamMb: Long,
    val availableStorageMb: Long,
    val accelerators: Set<VenomAccelerator> = setOf(VenomAccelerator.CPU),
    val executionTargets: Set<String> = emptySet(),
    val capabilities: Set<String> = emptySet(),
    val networkAvailable: Boolean = false,
    val estimatedHourlyCost: Double? = null,
    val observedAtEpochMs: Long
) {
    init {
        require(hostSessionId.isNotBlank())
        require(architecture.isNotBlank())
        require(logicalCpuCores > 0)
        require(availableRamMb >= 0 && availableStorageMb >= 0)
        require(estimatedHourlyCost == null || estimatedHourlyCost >= 0.0)
        require(observedAtEpochMs > 0)
    }
}

data class VenomWorkloadRequirements(
    val minimumRamMb: Long = 0,
    val minimumStorageMb: Long = 0,
    val requiresNetwork: Boolean = false,
    val requiredCapabilities: Set<String> = emptySet(),
    val preferredAccelerators: Set<VenomAccelerator> = emptySet(),
    val preferredExecutionTargets: Set<String> = emptySet(),
    val maximumHourlyCost: Double? = null
) {
    init {
        require(minimumRamMb >= 0 && minimumStorageMb >= 0)
        require(maximumHourlyCost == null || maximumHourlyCost >= 0.0)
    }
}

data class VenomHostAssessment(
    val host: VenomHostProfile,
    val eligible: Boolean,
    val score: Double,
    val reasons: List<String>
)

data class VenomContinuityCapsule(
    /** Durable task identifiers and checkpoint references, never raw secrets. */
    val activeTaskIds: Set<String> = emptySet(),
    val checkpointReferences: Map<String, String> = emptyMap(),
    val memoryRevision: Long = 0,
    val identityRevision: Long = 0
) {
    init {
        require(activeTaskIds.none { it.isBlank() })
        require(checkpointReferences.all { (k, v) -> k.isNotBlank() && v.isNotBlank() })
        require(memoryRevision >= 0 && identityRevision >= 0)
    }
}

data class VenomBondSnapshot(
    val entityId: String,
    val generation: Long,
    val host: VenomHostProfile?,
    val continuity: VenomContinuityCapsule,
    val attached: Boolean
)

data class VenomBindingResult(
    val accepted: Boolean,
    val previousHostSessionId: String?,
    val currentHostSessionId: String?,
    val generation: Long,
    val reason: String,
    /** Runtime caches are host-specific; durable Friday state is not. */
    val mustRebuildRuntimeCaches: Boolean,
    val continuity: VenomContinuityCapsule
)

/**
 * Coordinates the bond, not the host's OS process. Platform adapters perform
 * actual transport, checkpoint transfer and process lifecycle operations.
 */
class VenomSymbioticBond(
    entityId: String,
    initialContinuity: VenomContinuityCapsule = VenomContinuityCapsule()
) {
    private val stableEntityId = entityId.also { require(it.isNotBlank()) }
    private var generation = 0L
    private var host: VenomHostProfile? = null
    private var continuity = initialContinuity

    @Synchronized
    fun snapshot(): VenomBondSnapshot = VenomBondSnapshot(
        entityId = stableEntityId,
        generation = generation,
        host = host,
        continuity = continuity,
        attached = host != null
    )

    @Synchronized
    fun updateContinuity(next: VenomContinuityCapsule) {
        require(next.identityRevision >= continuity.identityRevision) {
            "Identity revision cannot move backwards during host adaptation"
        }
        require(next.memoryRevision >= continuity.memoryRevision) {
            "Memory revision cannot move backwards during host adaptation"
        }
        continuity = next
    }

    @Synchronized
    fun bind(
        candidate: VenomHostProfile,
        requirements: VenomWorkloadRequirements = VenomWorkloadRequirements()
    ): VenomBindingResult {
        val assessment = assess(candidate, requirements)
        val previous = host?.hostSessionId
        if (!assessment.eligible) {
            return VenomBindingResult(
                accepted = false,
                previousHostSessionId = previous,
                currentHostSessionId = previous,
                generation = generation,
                reason = assessment.reasons.joinToString("; "),
                mustRebuildRuntimeCaches = false,
                continuity = continuity
            )
        }
        if (host?.hostSessionId == candidate.hostSessionId) {
            host = candidate
            return VenomBindingResult(
                accepted = true, previousHostSessionId = previous,
                currentHostSessionId = candidate.hostSessionId, generation = generation,
                reason = "same host refreshed with current capability measurements",
                mustRebuildRuntimeCaches = false, continuity = continuity
            )
        }
        host = candidate
        generation++
        return VenomBindingResult(
            accepted = true,
            previousHostSessionId = previous,
            currentHostSessionId = candidate.hostSessionId,
            generation = generation,
            reason = if (previous == null) "Friday bonded to first eligible host"
                else "Friday rebound to a new host; durable identity and continuity retained",
            mustRebuildRuntimeCaches = true,
            continuity = continuity
        )
    }

    @Synchronized
    fun detach(): VenomBindingResult {
        val previous = host?.hostSessionId
        host = null
        generation++
        return VenomBindingResult(
            accepted = true,
            previousHostSessionId = previous,
            currentHostSessionId = null,
            generation = generation,
            reason = "host detached; Friday identity and durable continuity remain intact",
            mustRebuildRuntimeCaches = false,
            continuity = continuity
        )
    }

    companion object {
        fun assess(
            host: VenomHostProfile,
            requirements: VenomWorkloadRequirements
        ): VenomHostAssessment {
            val reasons = mutableListOf<String>()
            if (host.availableRamMb < requirements.minimumRamMb) reasons += "insufficient RAM"
            if (host.availableStorageMb < requirements.minimumStorageMb) reasons += "insufficient storage"
            if (requirements.requiresNetwork && !host.networkAvailable) reasons += "network unavailable"
            val missing = requirements.requiredCapabilities - host.capabilities
            if (missing.isNotEmpty()) reasons += "missing capabilities: ${missing.sorted().joinToString()}"
            if (requirements.maximumHourlyCost != null) {
                when {
                    host.estimatedHourlyCost == null ->
                        reasons += "hourly cost is unknown; cannot verify the workload cost limit"
                    host.estimatedHourlyCost > requirements.maximumHourlyCost ->
                        reasons += "host exceeds hourly cost limit"
                }
            }
            val eligible = reasons.isEmpty()
            if (!eligible) return VenomHostAssessment(host, false, Double.NEGATIVE_INFINITY, reasons)

            val ramFit = if (requirements.minimumRamMb == 0L) 1.0 else
                (host.availableRamMb.toDouble() / requirements.minimumRamMb).coerceAtMost(4.0) / 4.0
            val acceleratorFit = if (requirements.preferredAccelerators.isEmpty()) 0.5 else
                requirements.preferredAccelerators.intersect(host.accelerators).size.toDouble() /
                    requirements.preferredAccelerators.size
            val targetFit = if (requirements.preferredExecutionTargets.isEmpty()) 0.5 else
                requirements.preferredExecutionTargets.intersect(host.executionTargets).size.toDouble() /
                    requirements.preferredExecutionTargets.size
            val networkFit = if (requirements.requiresNetwork && host.networkAvailable) 1.0 else 0.5
            val costFit = when {
                host.estimatedHourlyCost == null -> 0.5
                host.estimatedHourlyCost == 0.0 -> 1.0
                else -> 1.0 / (1.0 + host.estimatedHourlyCost)
            }
            val score = 0.30 * ramFit + 0.30 * acceleratorFit +
                0.20 * targetFit + 0.10 * networkFit + 0.10 * costFit
            return VenomHostAssessment(host, true, score, listOf("all hard workload constraints satisfied"))
        }

        fun rankHosts(
            hosts: Collection<VenomHostProfile>,
            requirements: VenomWorkloadRequirements
        ): List<VenomHostAssessment> = hosts
            .map { assess(it, requirements) }
            .filter { it.eligible }
            .sortedByDescending { it.score }
    }
}
