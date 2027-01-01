package ai.friday.assistant.cloud

import org.junit.Assert.*
import org.junit.Test

class BuilderCloudProviderPolicyTest {
    private class Credentials : OmniRouteCredentialSource {
        override fun readBaseUrl(): String = OmniRouteCredentialStore.DEFAULT_BASE_URL
        override fun readApiKey(): String? = "stored-but-configured-key"
    }

    private class FakeProvider : CloudProvider {
        override val id = "openai-chatgpt-plan"
        override val isAvailable = true
        override fun generate(prompt: String) = CloudResult.Success("ok", id)
    }

    @Test
    fun configuredOmniRouteCredentialRegistersOnlySubscriptionAdapter() {
        val providers = BuilderCloudProviderPolicy.configuredProviders(Credentials())

        assertEquals(1, providers.size)
        assertEquals("omniroute-subscription-builder", providers.single().id)
        assertTrue(providers.single().isAvailable)
    }

    @Test
    fun chatGptRequiresBothExplicitOwnerGatesAndIsTheOnlySelectedProvider() {
        val omniRoute = OmniRouteCloudProvider(Credentials())
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { true },
            planUsageAuthorized = { true },
            subscriptionProvider = omniRoute
        )

        assertEquals(listOf("openai-chatgpt-plan"), providers.map { it.id })
        assertTrue(providers.single().isAvailable)
    }

    @Test
    fun missingChatGptBackgroundConsentSelectsOmniRouteWithoutPooling() {
        val omniRoute = OmniRouteCloudProvider(Credentials())
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { false },
            planUsageAuthorized = { true },
            subscriptionProvider = omniRoute
        )

        assertEquals(listOf("omniroute-subscription-builder"), providers.map { it.id })
        assertTrue(providers.single().isAvailable)
    }

    @Test
    fun missingChatGptPlanScopeSelectsOmniRouteWithoutPooling() {
        val omniRoute = OmniRouteCloudProvider(Credentials())
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { true },
            planUsageAuthorized = { false },
            subscriptionProvider = omniRoute
        )

        assertEquals(listOf("omniroute-subscription-builder"), providers.map { it.id })
    }
}
