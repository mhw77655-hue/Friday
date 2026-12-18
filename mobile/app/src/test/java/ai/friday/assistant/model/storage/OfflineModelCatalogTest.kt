package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineModelCatalogTest {
    @Test fun residentIsThePinnedQwen3ModelSupportedByTheSelectedEngine() {
        val model = OfflineModelCatalog.resident
        assertEquals("qwen3-0.6b", model.id)
        assertEquals("Qwen/Qwen3-0.6B-GGUF", model.repository)
        assertEquals("23749fefcc72300e3a2ad315e1317431b06b590a", model.revision)
        assertEquals("Qwen3-0.6B-Q8_0.gguf", model.filename)
        assertEquals(600L * 1024L * 1024L, model.expectedMinimumBytes)
        assertEquals(639_446_688L, model.expectedBytes)
        assertEquals("9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031", model.sha256)
        assertTrue(matchesPinnedModelSize(639_446_688L, model))
        assertFalse(matchesPinnedModelSize(639_446_687L, model))
        assertFalse(matchesPinnedModelSize(639_446_689L, model))
        assertEquals("Apache-2.0", model.license)
        assertTrue(model.resident)
    }

    @Test fun reasoningModelIsSeparateAndApacheLicensed() {
        val model = OfflineModelCatalog.reasoning
        assertEquals("qwen3.5-2b-uncensored", model.id)
        assertEquals("HauhauCS/Qwen3.5-2B-Uncensored-HauhauCS-Aggressive", model.repository)
        assertEquals("Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf", model.filename)
        assertEquals("Apache-2.0", model.license)
        assertTrue(model.revision.matches(Regex("[0-9a-f]{7,40}")))
        assertFalse(model.resident)
    }

    @Test fun activeCatalogOffersOnlyTheVerifiedResidentArtifact() {
        assertEquals(
            listOf(OfflineModelCatalog.resident.id),
            OfflineModelCatalog.all.map { it.id }
        )
        assertEquals(1, OfflineModelCatalog.all.map { it.id }.toSet().size)
        assertTrue(OfflineModelCatalog.all.all { it.sha256?.matches(Regex("[0-9a-f]{64}")) == true })
    }

    @Test fun bootstrapNeverOffersAnAssetThatHasNotBeenImportedLocally() {
        assertTrue(residentBootstrapCandidates(emptySet()).isEmpty())
        assertEquals(
            listOf(OfflineModelCatalog.resident.id),
            residentBootstrapCandidates(setOf(OfflineModelCatalog.resident.id)).map { it.id }
        )
        assertTrue(
            residentBootstrapCandidates(setOf(OfflineModelCatalog.reasoning.id)).isEmpty()
        )
    }

    @Test fun modelIdsMatchOnlySupportedPathResolverAliases() {
        val residentFile = "Qwen3-0.6B-Q4_K_M.gguf"
        val reasoningFile = "Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf"
        assertEquals(residentFile, ModelPathResolver.modelFileName(OfflineModelCatalog.resident.id))
        assertEquals(residentFile, ModelPathResolver.modelFileName("resident"))
        assertEquals(residentFile, ModelPathResolver.modelFileName("friday-resident:latest"))
        assertEquals(reasoningFile, ModelPathResolver.modelFileName(OfflineModelCatalog.reasoning.id))
        assertEquals(reasoningFile, ModelPathResolver.modelFileName("friday-reasoning:latest"))
        assertEquals("", ModelPathResolver.modelFileName("minicpm5-2b-heretic"))
        assertEquals("", ModelPathResolver.modelFileName("spark-x2.6-4b-abliterated"))
    }
}
