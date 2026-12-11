package ai.friday.assistant.livecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayEngineeringCommandBridgeBuilderReadinessTest {
    @Test
    fun explicitKickReplacesOnlyObservableNonRunningWork() {
        assertTrue(FridayEngineeringCommandBridge.shouldKickBuilder(
            workStatusAvailable = true,
            workerActive = false
        ))
        assertFalse(FridayEngineeringCommandBridge.shouldKickBuilder(
            workStatusAvailable = true,
            workerActive = true
        ))
        assertFalse(FridayEngineeringCommandBridge.shouldKickBuilder(
            workStatusAvailable = false,
            workerActive = false
        ))
    }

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
        assertEquals("CLOUD_ONLY", result.getString("source_synthesis_environment"))
        assertTrue(result.getBoolean("source_synthesis_ready"))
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
        assertFalse(result.getJSONArray("blockers").toString().contains("no_cloud_builder_resource_available"))
        assertFalse(result.getBoolean("repository_visibility_verification_required"))
        assertEquals("NOT_CHECKED", result.getString("repository_visibility_state"))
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
        assertTrue(result.getJSONArray("blockers").toString().contains("no_local_or_no_additional_payment_builder_resource_available"))
        assertFalse(result.getJSONArray("blockers").toString().contains("chatgpt"))
    }

    @Test
    fun loadedResidentModelDoesNotEnableBuilderWhenCloudResourcesAreMissing() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = false,
            residentModelAvailable = true,
            initialWorkStates = listOf("ENQUEUED"),
            periodicWorkStates = emptyList()
        )

        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("planning_ready"))
        assertFalse(result.getBoolean("cloud_execution_authorized"))
        assertTrue(result.getBoolean("local_investigation_available"))
        assertFalse(result.getBoolean("local_execution_authorized"))
        assertFalse(result.getBoolean("local_source_synthesis_enabled"))
        assertTrue(result.getBoolean("local_private_source_synthesis_available"))
        assertEquals("WAITING_FOR_CLOUD_RESOURCE", result.getString("source_synthesis_environment"))
        assertFalse(result.getBoolean("candidate_publication_ready"))
        assertTrue(result.getJSONArray("blockers").toString().contains("github_repository_credential_missing"))
    }

    @Test
    fun localReasoningModelAndRepositoryCredentialCannotReplaceCloudBuilder() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            reasoningModelAvailable = true
        )

        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("local_execution_authorized"))
        assertFalse(result.getBoolean("local_source_synthesis_enabled"))
        assertFalse(result.getBoolean("cloud_execution_authorized"))
        assertEquals("WAITING_FOR_CLOUD_RESOURCE", result.getString("source_synthesis_environment"))
        assertFalse(result.getBoolean("repository_visibility_verification_required"))
    }

    @Test
    fun cloudIsAlwaysTheBuilderExecutionPathEvenWhenLocalModelsAreLoaded() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = true,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("ovh-free-olala-builder")
        )

        assertTrue(result.getBoolean("execution_ready"))
        assertEquals("CLOUD_ONLY", result.getString("source_synthesis_environment"))
        assertEquals("CLOUD_ONLY", result.getString("planning_mode"))
        assertTrue(result.getBoolean("cloud_execution_authorized"))
        assertFalse(result.getBoolean("local_execution_authorized"))
        assertFalse(result.getBoolean("local_source_synthesis_enabled"))
        assertTrue(result.getBoolean("repository_visibility_verification_required"))
    }

    @Test
    fun loadedModelWithoutPerRequestBudgetDoesNotEnableLocalSourceSynthesis() {
        val result = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = true,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            localGenerationOptionsAvailable = false
        )

        assertFalse(result.getBoolean("local_source_synthesis_enabled"))
        assertTrue(result.getBoolean("local_investigation_available"))
        assertFalse(result.getBoolean("execution_ready"))
        assertFalse(result.getBoolean("local_generation_options_available"))
    }

    @Test
    fun cloudDecompositionWorkerIsIncludedInBuilderExecutionState() {
        val running = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("ovh-free-olala-builder"),
            cloudDecompositionWorkStates = listOf("RUNNING")
        )

        assertTrue(running.getBoolean("worker_active"))
        assertTrue(running.getBoolean("cloud_decomposition_worker_active"))
        assertEquals("RUNNING", running.getString("execution_state"))
        assertEquals("RUNNING", running.getJSONArray("cloud_decomposition_work_states").getString(0))

        val queued = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("ovh-free-olala-builder"),
            cloudDecompositionWorkStates = listOf("ENQUEUED")
        )
        assertFalse(queued.getBoolean("worker_active"))
        assertTrue(queued.getBoolean("worker_scheduled"))
        assertEquals("SCHEDULED_NOT_RUNNING", queued.getString("execution_state"))
    }


    @Test
    fun followUpExecutionWorkerIsIncludedInBuilderExecutionState() {
        val running = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("ovh-free-olala-builder"),
            followUpWorkStates = listOf("RUNNING")
        )
        assertTrue(running.getBoolean("worker_active"))
        assertTrue(running.getBoolean("follow_up_worker_active"))
        assertEquals("RUNNING", running.getJSONArray("follow_up_work_states").getString(0))

        val queued = FridayEngineeringCommandBridge.summarizeBuilderReadiness(
            chatGptConsentEnabled = false,
            chatGptConnected = false,
            githubCredentialConfigured = true,
            residentModelAvailable = false,
            initialWorkStates = emptyList(),
            periodicWorkStates = emptyList(),
            builderCloudResources = listOf("ovh-free-olala-builder"),
            followUpWorkStates = listOf("ENQUEUED")
        )
        assertFalse(queued.getBoolean("worker_active"))
        assertTrue(queued.getBoolean("worker_scheduled"))
        assertEquals("SCHEDULED_NOT_RUNNING", queued.getString("execution_state"))
    }

}