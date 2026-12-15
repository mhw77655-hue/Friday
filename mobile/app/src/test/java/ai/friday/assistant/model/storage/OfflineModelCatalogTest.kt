package ai.friday.assistant.model.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineModelCatalogTest {
    @Test fun residentIsThePinnedQwen3ModelSupportedByTheSelectedEngine() {
        val model = OfflineModelCatalog.resident
        assertEquals("qwen3-0.6b", model.id)
        assertEquals("wuliao00/PriceLens", model.repository)
        assertEquals("4404b5006ee8120e5fefb53d8a6895d04d014692", model.revision)
        assertEquals("Qwen3-0.6B-Q4_K_M.gguf", model.filename)
        assertEquals(360L * 1024L * 1024L, model.expectedMinimumBytes)
        assertEquals(396_705_472L, model.expectedBytes)
        assertEquals("ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a", model.sha256)
        assertTrue(matchesPinnedModelSize(396_705_472L, model))
        assertFalse(matchesPinnedModelSize(396_705_471L, model))
        assertFalse(matchesPinnedModelSize(396_705_473L, model))
        assertEquals("Apache-2.0 (upstream Qwen3 weights)", model.license)
        assertTrue(model.resident)
        assertEquals("model-qwen3-0.6b-q4km-v1", model.githubReleaseTag)
        assertEquals(609661144L, model.githubReleaseAssetId)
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
