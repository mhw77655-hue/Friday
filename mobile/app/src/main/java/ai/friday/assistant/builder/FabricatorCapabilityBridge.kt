package ai.friday.assistant.builder

import ai.friday.assistant.genome.GenomeRegistry
import ai.friday.assistant.microsystem.MicroSystemRegistry
import ai.friday.assistant.nervous.CapabilityRouter

sealed interface CapabilityFabricationOutcome {
    data class AlreadyAvailable(val providerId: String) : CapabilityFabricationOutcome
    data class RecoveryRequired(val genomeId: String) : CapabilityFabricationOutcome
    data class FabricationAttempt(val gap: GapAnalysis, val result: FabricationResult) : CapabilityFabricationOutcome
}

/**
 * Connects Friday's live capability-gap detector to Fabricator.
 *
 * Existing callable organs always win. A known-good genome with a missing
 * executable is routed to recovery rather than needlessly regenerated.
 * Only a genuine, currently-unprovided gap reaches the synthesis backend.
 */
class FabricatorCapabilityBridge(
    systems: MicroSystemRegistry,
    genomes: GenomeRegistry,
    router: CapabilityRouter? = null,
    private val fabricator: FabricatorEngine
) {
    private val detector = CapabilityGapDetector(systems, genomes, router)

    suspend fun fill(request: FabricationRequest): CapabilityFabricationOutcome {
        val gap = detector.detect(request.capability)
        if (!gap.gap) {
            return CapabilityFabricationOutcome.AlreadyAvailable(
                providerId = gap.providerId ?: "registered-capability"
            )
        }
        if (gap.status == "KNOWN_GOOD_ARTIFACT_MISSING") {
            return CapabilityFabricationOutcome.RecoveryRequired(
                genomeId = checkNotNull(gap.genomeId)
            )
        }
        return CapabilityFabricationOutcome.FabricationAttempt(
            gap = gap,
            result = fabricator.fabricate(request)
        )
    }
}
