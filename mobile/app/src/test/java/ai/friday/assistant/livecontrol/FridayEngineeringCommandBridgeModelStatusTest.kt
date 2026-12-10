package ai.friday.assistant.livecontrol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class FridayEngineeringCommandBridgeModelStatusTest {
    @Test
    fun cachedUnavailableResidentHandleIsNotReportedAsLoaded() {
        val result = FridayEngineeringCommandBridge.summarizeInAppModelTiers(
            residentLoaded = false,
            reasoningLoaded = false,
            voiceLoaded = false,
            visionLoaded = false,
            residentHandleCached = true
        )

        assertFalse(result.getBoolean("resident_loaded"))
        assertTrue(result.getBoolean("resident_handle_cached"))
        assertEquals("backend_handle_loaded_and_available", result.getString("loaded_semantics"))
    }

    @Test
    fun availableResidentModelIsReportedAsLoaded() {
        val result = FridayEngineeringCommandBridge.summarizeInAppModelTiers(
            residentLoaded = true,
            reasoningLoaded = false,
            voiceLoaded = false,
            visionLoaded = false,
            residentHandleCached = true
        )

        assertTrue(result.getBoolean("resident_loaded"))
        assertTrue(result.getBoolean("resident_handle_cached"))
    }
}
