package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResidentModelBootstrapPolicyTest {
    @Test
    fun residentBootstrapOnlyUsesThePinnedModelAlreadyImportedIntoPrivateStorage() {
        val resident = OfflineModelCatalog.resident
        assertTrue(residentBootstrapCandidates(emptySet()).isEmpty())
        assertEquals(
            listOf(resident.id),
            residentBootstrapCandidates(setOf(resident.id)).map { it.id }
        )
    }

    @Test
    fun reasoningTierIsNotAutomaticallyLoadedAsTheResidentModel() {
        val reasoning = OfflineModelCatalog.reasoning
        assertTrue(residentBootstrapCandidates(setOf(reasoning.id)).isEmpty())
    }

    @Test
    fun residentModelMustHavePinnedIntegrityMetadata() {
        val resident = OfflineModelCatalog.resident
        assertTrue(resident.sha256?.matches(Regex("[0-9a-f]{64}")) == true)
        assertTrue(resident.expectedMinimumBytes > 0L)
    }
}
