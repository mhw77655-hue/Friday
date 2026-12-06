package ai.friday.assistant.livecontrol

import ai.friday.assistant.env.ModelProviderType
import ai.friday.assistant.model.ModelTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandModelStatusTest {
    @Test
    fun loadRequestIsNotReportedAsLoadedWhenTheBackendDidNotCacheAnAvailableTier() {
        val result = FridayEngineeringCommandBridge.modelLoadResult(
            type = ModelProviderType.LLAMA_CPP,
            modelId = "friday-resident:latest",
            tier = ModelTier.ON_DEMAND_REASONING,
            tierLoaded = false
        )

        assertFalse(result.getBoolean("loaded"))
        assertTrue(result.getBoolean("model_artifact_required"))
        assertEquals("model_backend_unavailable", result.getString("error_code"))
        assertEquals("ON_DEMAND_REASONING", result.getString("tier"))
    }

    @Test
    fun successfulTierLoadIsReportedOnlyWhenTheTierIsActuallyAvailable() {
        val result = FridayEngineeringCommandBridge.modelLoadResult(
            type = ModelProviderType.LLAMA_CPP,
            modelId = "friday-resident:latest",
            tier = ModelTier.ON_DEMAND_REASONING,
            tierLoaded = true
        )

        assertTrue(result.getBoolean("loaded"))
        assertEquals(org.json.JSONObject.NULL, result.get("error_code"))
    }

    @Test
    fun heuristicFallbackDoesNotPretendToRequireASeparateModelArtifact() {
        val result = FridayEngineeringCommandBridge.modelLoadResult(
            type = ModelProviderType.HEURISTIC,
            modelId = "heuristic-fallback",
            tier = ModelTier.RESIDENT,
            tierLoaded = false
        )

        assertTrue(result.getBoolean("loaded"))
        assertFalse(result.getBoolean("model_artifact_required"))
    }

    @Test
    fun inAppTierSnapshotReportsEachTierIndependently() {
        val result = FridayEngineeringCommandBridge.summarizeInAppModelTiers(
            residentLoaded = false,
            reasoningLoaded = true,
            voiceLoaded = false,
            visionLoaded = true
        )

        assertFalse(result.getBoolean("resident_loaded"))
        assertTrue(result.getBoolean("reasoning_loaded"))
        assertFalse(result.getBoolean("voice_loaded"))
        assertTrue(result.getBoolean("vision_loaded"))
    }
}
