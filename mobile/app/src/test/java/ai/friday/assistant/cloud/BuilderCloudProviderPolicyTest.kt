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
    fun chatGptRequiresBothExplicitBackgroundConsentAndPlanUsageScope() {
        val omniRoute = OmniRouteCloudProvider(Credentials())
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { false },
            planUsageAuthorized = { true },
            subscriptionProvider = omniRoute
        )

        assertEquals(
            listOf("openai-chatgpt-plan", "omniroute-subscription-builder"),
            providers.map { it.id }
        )
        assertFalse(providers.first().isAvailable)
        assertTrue(providers.last().isAvailable)
    }

    @Test
    fun chatGptIsAdmittedOnlyWhenBothOwnerGatesPass() {
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { true },
            planUsageAuthorized = { true },
            subscriptionProvider = OmniRouteCloudProvider(Credentials())
        )

        assertTrue(providers.first().isAvailable)
        assertTrue(providers.last().isAvailable)
    }

    @Test
    fun chatGptRemainsUnavailableWithoutPlanUsageScopeEvenWithBackgroundConsent() {
        val providers = BuilderCloudProviderPolicy.composeProviders(
            chatGptProvider = FakeProvider(),
            backgroundConsentEnabled = { true },
            planUsageAuthorized = { false },
            subscriptionProvider = OmniRouteCloudProvider(Credentials())
        )

        assertFalse(providers.first().isAvailable)
    }
}
