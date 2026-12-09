package ai.friday.assistant.livecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandBridgeBuilderReadinessTest {
    @Test
    fun freeBuilderPoolMakesCloudReadyWithoutChatGptConsent() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("kilo-anonymous-free")
        )

        assertTrue(result.getBoolean("execution_ready"))
        assertTrue(result.getBoolean("cloud_execution_authorized"))
        assertTrue(result.getBoolean("candidate_publication_ready"))
        assertTrue(result.getString("builder_cloud_resource_cost_policy") == "NO_ADDITIONAL_PAYMENT")
        assertFalse(result.getJSONArray("blockers").toString().contains("chatgpt"))
    }

    @Test
    fun freeResourceWithoutRepositoryCredentialIsNotDispatchReady() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = false,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("kilo-anonymous-free")
        )
        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("cloud_execution_authorized"))
        assertFalse(result.getBoolean("source_synthesis_ready"))
        assertFalse(result.getBoolean("candidate_publication_ready"))
        assertTrue(result.getJSONArray("blockers").toString().contains("github_repository_credential_missing"))
        assertFalse(result.getJSONArray("blockers").toString().contains("no_no_additional_payment_builder_resource_available"))
        assertTrue(result.getBoolean("repository_visibility_verification_required"))
    }

    @Test
    fun noFreeResourceBlocksCloudButDoesNotMislabelChatGptAsRequired() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = emptyList()
        )

        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("cloud_execution_authorized"))
        assertTrue(result.getJSONArray("blockers").toString().contains("no_no_additional_payment_builder_resource_available"))
        assertFalse(result.getJSONArray("blockers").toString().contains("chatgpt"))
    }

    @Test
    fun residentModelSupportsInvestigationButCannotSynthesizeSourceWithoutCloudResources() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = false,
            residentModelAvailable = true,
            initialWorkStates = listOf("ENQUEUED"),
            periodicWorkStates = emptyList()
        )

        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("cloud_execution_authorized"))
        assertTrue(result.getBoolean("local_investigation_available"))
        assertFalse(result.getBoolean("local_source_synthesis_enabled"))
        assertEquals("CLOUD_ONLY", result.getString("source_synthesis_environment"))
        assertFalse(result.getBoolean("candidate_publication_ready"))
        assertTrue(result.getJSONArray("blockers").toString().contains("github_repository_credential_missing"))
    }
}
