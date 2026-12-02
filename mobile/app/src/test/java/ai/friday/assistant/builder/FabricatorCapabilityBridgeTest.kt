package ai.friday.assistant.builder

import ai.friday.assistant.genome.GenomeRegistry
import ai.friday.assistant.microsystem.MicroSystemRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FabricatorCapabilityBridgeTest {
    private val request = FabricationRequest(
        requestId = "gap-1",
        capability = "missing-capability",
        goal = "construct the missing capability",
        target = FabricationTarget.WASM_COMPONENT
    )

    @Test fun genuineCapabilityGapIsPassedToFabricator() = runBlocking {
        val engine = FabricatorEngine(
            backends = emptyList(),
            verifier = FabricationVerifier { _, _ -> error("No backend means verifier must not run") },
            store = object : FabricationArtifactStore {
                override suspend fun current(capability: String): FabricationCurrent? = null
                override suspend fun stage(request: FabricationRequest, artifact: FabricatedArtifact) =
                    error("No backend means no stage")
                override suspend fun promote(stage: FabricationStage, expectedCurrentVersion: String?) = false
                override suspend fun discard(stage: FabricationStage) = Unit
                override suspend fun rollback(capability: String, failedArtifactId: String) = false
            }
        )
        val bridge = FabricatorCapabilityBridge(
            systems = MicroSystemRegistry(),
            genomes = GenomeRegistry(),
            fabricator = engine
        )

        val outcome = bridge.fill(request)
        assertTrue(outcome is CapabilityFabricationOutcome.FabricationAttempt)
        assertEquals(
            FabricationStatus.NO_BACKEND,
            (outcome as CapabilityFabricationOutcome.FabricationAttempt).result.status
        )
        assertEquals("GAP", outcome.gap.status)
    }

    @Test fun blankCapabilityIsRejectedBeforeGapAnalysis() = runBlocking {
        val engine = FabricatorEngine(
            emptyList(),
            FabricationVerifier { _, _ -> error("not reached") },
            object : FabricationArtifactStore {
                override suspend fun current(capability: String): FabricationCurrent? = null
                override suspend fun stage(request: FabricationRequest, artifact: FabricatedArtifact) = error("not reached")
                override suspend fun promote(stage: FabricationStage, expectedCurrentVersion: String?) = false
                override suspend fun discard(stage: FabricationStage) = Unit
                override suspend fun rollback(capability: String, failedArtifactId: String) = false
            }
        )
        val bridge = FabricatorCapabilityBridge(MicroSystemRegistry(), GenomeRegistry(), fabricator = engine)
        try {
            bridge.fill(request.copy(capability = " "))
            fail("Blank capability must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }
}
