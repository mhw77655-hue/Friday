package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineModelCatalogTest {
    @Test fun residentIsThePinnedQwen35ModelSupportedByTheSelectedEngine() {
        val model = OfflineModelCatalog.resident
        assertEquals("qwen3.5-0.8b-abliterated", model.id)
        assertEquals("OpceanAI/Qwen3.5-0.8B-abliterated-GGUF", model.repository)
        assertEquals("8146c57", model.revision)
        assertEquals("Qwen3.5-0.8B-abliterated-Q4_K_M.gguf", model.filename)
        assertEquals(517L * 1024L * 1024L, model.expectedMinimumBytes)
        assertEquals("35a35d9f6baf63ef70b272b30ea920010ac2d585c439d7176f0f830dea58c9b3", model.sha256)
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

    @Test fun catalogContainsOnlyArchitecturesSupportedByTheActiveAssemblyEngine() {
        assertEquals(
            listOf(OfflineModelCatalog.resident.id, OfflineModelCatalog.reasoning.id),
            OfflineModelCatalog.all.map { it.id }
        )
        assertEquals(2, OfflineModelCatalog.all.map { it.id }.toSet().size)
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
        val residentFile = "Qwen3.5-0.8B-abliterated-Q4_K_M.gguf"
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
