package ai.friday.assistant.builder

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FileFabricationArtifactStoreTest {
    private fun artifact(version: String, body: String): FabricatedArtifact {
        val bytes = body.toByteArray()
        return FabricatedArtifact(
            artifactId = "candidate-$version",
            capability = "test-capability",
            target = FabricationTarget.WASM_COMPONENT,
            version = version,
            bytes = bytes,
            sha256 = FabricatorEngine.sha256(bytes)
        )
    }

    private val request = FabricationRequest(
        requestId = "store-test",
        capability = "test-capability",
        goal = "exercise durable promotion",
        target = FabricationTarget.WASM_COMPONENT
    )

    @Test fun promotesContentAddressedArtifactAndRestoresItFromDisk() = runBlocking {
        val dir = Files.createTempDirectory("fabricator-store").toFile()
        try {
            val first = artifact("1", "module-one")
            val store = FileFabricationArtifactStore(dir)
            val stage = store.stage(request, first).copy(qualityScore = 0.81)
            assertTrue(store.promote(stage, null))

            val restored = FileFabricationArtifactStore(dir).current(request.capability)
            assertNotNull(restored)
            assertEquals(stage.stageId, restored?.artifactId)
            assertEquals("1", restored?.version)
            assertEquals(0.81, restored?.qualityScore ?: 0.0, 0.00001)
        } finally { dir.deleteRecursively() }
    }

    @Test fun compareAndSwapRejectsStalePromotion() = runBlocking {
        val dir = Files.createTempDirectory("fabricator-cas").toFile()
        try {
            val store = FileFabricationArtifactStore(dir)
            val first = store.stage(request, artifact("1", "module-one")).copy(qualityScore = 0.7)
            assertTrue(store.promote(first, null))
            val second = store.stage(request, artifact("2", "module-two")).copy(qualityScore = 0.9)
            assertFalse(store.promote(second, "stale-version"))
            assertEquals("1", store.current(request.capability)?.version)
        } finally { dir.deleteRecursively() }
    }

    @Test fun rollbackRestoresPreviousVerifiedArtifactAndScore() = runBlocking {
        val dir = Files.createTempDirectory("fabricator-rollback").toFile()
        try {
            val store = FileFabricationArtifactStore(dir)
            val first = store.stage(request, artifact("1", "module-one")).copy(qualityScore = 0.75)
            assertTrue(store.promote(first, null))
            val second = store.stage(request, artifact("2", "module-two")).copy(qualityScore = 0.95)
            assertTrue(store.promote(second, "1"))

            assertTrue(store.rollback(request.capability, second.stageId))
            val restored = store.current(request.capability)
            assertEquals(first.stageId, restored?.artifactId)
            assertEquals("1", restored?.version)
            assertEquals(0.75, restored?.qualityScore ?: 0.0, 0.00001)
        } finally { dir.deleteRecursively() }
    }

    @Test fun refusesRollbackWhenRequestedArtifactIsNotCurrent() = runBlocking {
        val dir = Files.createTempDirectory("fabricator-rollback-guard").toFile()
        try {
            val store = FileFabricationArtifactStore(dir)
            val first = store.stage(request, artifact("1", "module-one")).copy(qualityScore = 0.75)
            assertTrue(store.promote(first, null))
            assertFalse(store.rollback(request.capability, "not-current"))
        } finally { dir.deleteRecursively() }
    }
}
