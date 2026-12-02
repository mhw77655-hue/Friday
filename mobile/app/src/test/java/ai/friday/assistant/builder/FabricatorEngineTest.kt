package ai.friday.assistant.builder

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FabricatorEngineTest {
    private class Backend(private val bytes: ByteArray = "verified-module".toByteArray()) : FabricationBackend {
        override val id = "test-compiler"
        override fun supports(target: FabricationTarget) = target == FabricationTarget.WASM_COMPONENT
        override suspend fun fabricate(request: FabricationRequest) = FabricatedArtifact(
            artifactId = "candidate-2", capability = request.capability,
            target = request.target, version = "2",
            bytes = bytes, sha256 = FabricatorEngine.sha256(bytes)
        )
    }

    private class Store(var incumbent: FabricationCurrent? = null) : FabricationArtifactStore {
        var staged: FabricationStage? = null
        var promoted = false
        var discarded = false
        var allowPromote = true
        override suspend fun current(capability: String) = incumbent
        override suspend fun stage(request: FabricationRequest, artifact: FabricatedArtifact) =
            FabricationStage("stage-1", artifact).also { staged = it }
        override suspend fun promote(stage: FabricationStage, expectedCurrentVersion: String?): Boolean {
            if (!allowPromote || incumbent?.version != expectedCurrentVersion) return false
            promoted = true
            incumbent = FabricationCurrent(stage.artifact.artifactId, stage.artifact.version, 0.95)
            return true
        }
        override suspend fun discard(stage: FabricationStage) { discarded = true; staged = null }
        override suspend fun rollback(capability: String, failedArtifactId: String) = true
    }

    private val request = FabricationRequest(
        requestId = "req-1", capability = "fast-matmul",
        goal = "Build a faster matrix kernel", target = FabricationTarget.WASM_COMPONENT
    )

    @Test fun onlyVerifiedImprovementIsPromoted() = runBlocking {
        val store = Store(FabricationCurrent("candidate-1", "1", 0.80))
        val engine = FabricatorEngine(
            listOf(Backend()),
            FabricationVerifier { _, _ -> FabricationVerification(true, 12, 0, 0.95) },
            store
        )
        val result = engine.fabricate(request)
        assertEquals(FabricationStatus.PROMOTED, result.status)
        assertTrue(store.promoted)
        assertEquals("candidate-2", store.incumbent?.artifactId)
    }

    @Test fun failedVerificationNeverTouchesLiveArtifact() = runBlocking {
        val store = Store(FabricationCurrent("candidate-1", "1", 0.80))
        val engine = FabricatorEngine(
            listOf(Backend()),
            FabricationVerifier { _, _ -> FabricationVerification(false, 3, 2, 0.99, failures = listOf("regression")) },
            store
        )
        val result = engine.fabricate(request)
        assertEquals(FabricationStatus.REJECTED_TESTS, result.status)
        assertFalse(store.promoted)
        assertNull(store.staged)
    }

    @Test fun candidateWithoutMeasuredImprovementIsRejected() = runBlocking {
        val store = Store(FabricationCurrent("candidate-1", "1", 0.90))
        val engine = FabricatorEngine(
            listOf(Backend()),
            FabricationVerifier { _, _ -> FabricationVerification(true, 5, 0, 0.905) },
            store
        )
        assertEquals(FabricationStatus.REJECTED_NO_IMPROVEMENT, engine.fabricate(request).status)
        assertFalse(store.promoted)
    }

    @Test fun concurrentLiveChangeDiscardsStagedCandidate() = runBlocking {
        val store = Store(FabricationCurrent("candidate-1", "1", 0.80)).apply { allowPromote = false }
        val engine = FabricatorEngine(
            listOf(Backend()),
            FabricationVerifier { _, _ -> FabricationVerification(true, 5, 0, 0.95) },
            store
        )
        assertEquals(FabricationStatus.CONCURRENT_UPDATE, engine.fabricate(request).status)
        assertTrue(store.discarded)
    }

    @Test fun rejectsArtifactWithIncorrectDigest() = runBlocking {
        val bad = object : FabricationBackend by Backend() {
            override suspend fun fabricate(request: FabricationRequest) =
                Backend().fabricate(request).copy(sha256 = "0".repeat(64))
        }
        val store = Store()
        val engine = FabricatorEngine(
            listOf(bad),
            FabricationVerifier { _, _ -> FabricationVerification(true, 1, 0, 1.0) },
            store
        )
        assertEquals(FabricationStatus.REJECTED_INVALID, engine.fabricate(request).status)
        assertFalse(store.promoted)
    }
}
